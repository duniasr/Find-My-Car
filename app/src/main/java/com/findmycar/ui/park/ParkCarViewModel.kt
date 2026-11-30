package com.findmycar.ui.park

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.findmycar.data.local.AppDatabase
import com.findmycar.data.repository.ParkCarRepository
import com.findmycar.utils.LicensePlateValidator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ParkCarUiState(
    val carName: String = "",
    val isLicensePlateValid: Boolean = false,
    val licensePlateError: String? = null,
    val recentPlates: List<String> = emptyList(),
    val latitude: Double? = null,
    val longitude: Double? = null,
    val isFetchingLocation: Boolean = false,
    val photoUri: String? = null,
    val notes: String = "",
    val isSaving: Boolean = false,
    val saveSuccess: Boolean = false
)

class ParkCarViewModel(private val repository: ParkCarRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(ParkCarUiState())
    val uiState: StateFlow<ParkCarUiState> = _uiState.asStateFlow()

    init {
        observeRecentPlates()
    }

    /**
     * Carga las matrículas recientes para ofrecer atajos rápidos al usuario (Reglas 2 y 8).
     */
    private fun observeRecentPlates() {
        viewModelScope.launch {
            repository.getAllParkedCars().collect { cars ->
                val plates = cars
                    .map { LicensePlateValidator.normalize(it.carName) }
                    .filter { LicensePlateValidator.isValid(it) }
                    .distinct()
                    .take(5)
                _uiState.update { it.copy(recentPlates = plates) }
            }
        }
    }

    fun updateCarName(name: String) {
        val normalized = LicensePlateValidator.normalize(name)
        val isValid = LicensePlateValidator.isValid(normalized)
        val error = if (normalized.isEmpty()) {
            null
        } else {
            LicensePlateValidator.getValidationError(normalized)
        }
        _uiState.update {
            it.copy(
                carName = normalized,
                isLicensePlateValid = isValid,
                licensePlateError = error
            )
        }
    }

    fun setFetchingLocation(fetching: Boolean) {
        _uiState.update { it.copy(isFetchingLocation = fetching) }
    }

    fun updateLocation(lat: Double, lng: Double) {
        _uiState.update {
            it.copy(
                latitude = lat,
                longitude = lng,
                isFetchingLocation = false
            )
        }
    }

    fun updatePhotoUri(uri: String?) {
        _uiState.update { it.copy(photoUri = uri) }
    }

    fun updateNotes(notes: String) {
        _uiState.update { it.copy(notes = notes) }
    }

    fun saveParkedCar() {
        val currentState = _uiState.value

        if (!LicensePlateValidator.isValid(currentState.carName) || currentState.latitude == null || currentState.longitude == null) {
            _uiState.update {
                it.copy(licensePlateError = LicensePlateValidator.getValidationError(currentState.carName))
            }
            return
        }

        _uiState.update { it.copy(isSaving = true) }

        viewModelScope.launch {
            repository.saveParkedCar(
                carName = LicensePlateValidator.normalize(currentState.carName),
                latitude = currentState.latitude,
                longitude = currentState.longitude,
                photoUri = currentState.photoUri,
                notes = currentState.notes
            )

            _uiState.update {
                it.copy(
                    isSaving = false,
                    saveSuccess = true,
                    carName = "",
                    isLicensePlateValid = false,
                    licensePlateError = null,
                    photoUri = null,
                    notes = ""
                )
            }
        }
    }

    fun resetSaveSuccess() {
        _uiState.update { it.copy(saveSuccess = false) }
    }

    companion object {
        fun provideFactory(context: Context): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val db = AppDatabase.getInstance(context)
                val repository = ParkCarRepository(db.parkedCarDao())
                return ParkCarViewModel(repository) as T
            }
        }
    }
}
