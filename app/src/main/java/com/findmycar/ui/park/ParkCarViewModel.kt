package com.findmycar.ui.park

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.findmycar.data.remote.FirestoreParkedCarDataSource
import com.findmycar.data.repository.ParkCarRepository
import com.findmycar.utils.LicensePlateValidator
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.retryWhen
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
    val hasParkingMeter: Boolean = false,
    val parkingDurationMinutes: Int = 60,
    val advanceNoticeMinutes: Int = 15,
    val isSaving: Boolean = false,
    val userMessage: String? = null
)

class ParkCarViewModel(private val repository: ParkCarRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(ParkCarUiState())
    val uiState: StateFlow<ParkCarUiState> = _uiState.asStateFlow()

    init {
        observeRecentPlates()
    }

    private fun observeRecentPlates() {
        viewModelScope.launch {
            repository.getAllParkedCars()
                .retryWhen { _, attempt ->
                    if (attempt < 5) {
                        delay(1500L * (attempt + 1))
                        true
                    } else {
                        false
                    }
                }
                .catch { }
                .collect { cars ->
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

    fun updateHasParkingMeter(enabled: Boolean) {
        _uiState.update { it.copy(hasParkingMeter = enabled) }
    }

    fun updateParkingDurationMinutes(minutes: Int) {
        _uiState.update { it.copy(parkingDurationMinutes = minutes) }
    }

    fun updateAdvanceNoticeMinutes(minutes: Int) {
        _uiState.update { it.copy(advanceNoticeMinutes = minutes) }
    }

    fun saveParkedCar(
        onCarSaved: ((spotId: String, carName: String, expiryTimestamp: Long?, advanceMinutes: Int) -> Unit)? = null
    ) {
        val currentState = _uiState.value
        if (currentState.isSaving) return

        if (!LicensePlateValidator.isValid(currentState.carName) || currentState.latitude == null || currentState.longitude == null) {
            _uiState.update {
                it.copy(licensePlateError = LicensePlateValidator.getValidationError(currentState.carName))
            }
            return
        }

        _uiState.update { it.copy(isSaving = true) }

        viewModelScope.launch {
            try {
                val now = System.currentTimeMillis()
                val expiryTimestamp = if (currentState.hasParkingMeter) {
                    now + (currentState.parkingDurationMinutes * 60 * 1000L)
                } else {
                    null
                }

                val normalizedName = LicensePlateValidator.normalize(currentState.carName)

                val spotId = repository.saveParkedCar(
                    carName = normalizedName,
                    latitude = currentState.latitude,
                    longitude = currentState.longitude,
                    photoUri = currentState.photoUri,
                    notes = currentState.notes,
                    parkingMeterDurationMinutes = if (currentState.hasParkingMeter) currentState.parkingDurationMinutes else null,
                    parkingMeterExpiryTimestamp = expiryTimestamp
                )

                if (currentState.hasParkingMeter) {
                    onCarSaved?.invoke(
                        spotId,
                        normalizedName,
                        expiryTimestamp,
                        currentState.advanceNoticeMinutes
                    )
                }

                _uiState.update {
                    it.copy(
                        isSaving = false,
                        userMessage = "¡Aparcamiento registrado con éxito!",
                        carName = "",
                        isLicensePlateValid = false,
                        licensePlateError = null,
                        photoUri = null,
                        notes = "",
                        hasParkingMeter = false,
                        parkingDurationMinutes = 60,
                        advanceNoticeMinutes = 15
                    )
                }
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        userMessage = "No se pudo guardar la plaza en la nube. Inténtalo de nuevo."
                    )
                }
            }
        }
    }

    fun showMessage(message: String) {
        _uiState.update { it.copy(userMessage = message) }
    }

    fun onUserMessageShown() {
        _uiState.update { it.copy(userMessage = null) }
    }

    companion object {
        fun provideFactory(userId: String): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val repository = ParkCarRepository(FirestoreParkedCarDataSource(userId))
                return ParkCarViewModel(repository) as T
            }
        }
    }
}
