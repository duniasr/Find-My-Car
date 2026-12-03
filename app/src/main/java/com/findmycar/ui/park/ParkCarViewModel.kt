package com.findmycar.ui.park

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.findmycar.data.model.Vehicle
import com.findmycar.data.remote.FirestoreParkedCarDataSource
import com.findmycar.data.remote.FirestoreVehicleDataSource
import com.findmycar.data.repository.ParkCarRepository
import com.findmycar.data.repository.VehicleRepository
import com.findmycar.utils.LicensePlateValidator
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

data class ParkCarUiState(
    val savedVehicles: List<Vehicle> = emptyList(),
    val selectedVehicleId: String? = null,
    val isOtherVehicleSelected: Boolean = false,
    val carName: String = "",
    val isLicensePlateValid: Boolean = false,
    val licensePlateError: String? = null,
    val recentPlates: List<String> = emptyList(),
    val latitude: Double? = null,
    val longitude: Double? = null,
    val isFetchingLocation: Boolean = false,
    val photoUri: String? = null,
    val photoBase64: String? = null,
    val isProcessingPhoto: Boolean = false,
    val notes: String = "",
    val hasParkingMeter: Boolean = false,
    val parkingDurationMinutes: Int = 60,
    val advanceNoticeMinutes: Int = 15,
    val isSaving: Boolean = false,
    val userMessage: String? = null
) {
    val selectedVehicle: Vehicle?
        get() = savedVehicles.firstOrNull { it.id == selectedVehicleId }

    val showManualPlateInput: Boolean
        get() = savedVehicles.isEmpty() || isOtherVehicleSelected

    val otherRecentPlates: List<String>
        get() {
            val savedPlates = savedVehicles.map { LicensePlateValidator.normalize(it.plate) }.toSet()
            return recentPlates.filterNot { it in savedPlates }
        }
}

class ParkCarViewModel(
    private val repository: ParkCarRepository,
    private val vehicleRepository: VehicleRepository? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(ParkCarUiState())
    val uiState: StateFlow<ParkCarUiState> = _uiState.asStateFlow()

    init {
        observeRecentPlates()
        observeSavedVehicles()
    }

    private fun observeRecentPlates() {
        viewModelScope.launch {
            repository.getAllParkedCars()
                .retryWhen { _, attempt ->
                    if (attempt < 5) {
                        delay((1500L * (attempt + 1)).milliseconds)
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

    private fun observeSavedVehicles() {
        val repo = vehicleRepository ?: return
        viewModelScope.launch {
            repo.getAllVehicles()
                .retryWhen { _, attempt ->
                    if (attempt < 5) {
                        delay((1500L * (attempt + 1)).milliseconds)
                        true
                    } else {
                        false
                    }
                }
                .catch { }
                .collect { vehicles ->
                    _uiState.update { state ->
                        val currentSelectedId = state.selectedVehicleId
                        when {
                            currentSelectedId != null -> {
                                val updatedVehicle = vehicles.firstOrNull { it.id == currentSelectedId }
                                if (updatedVehicle != null) {
                                    val normalized = LicensePlateValidator.normalize(updatedVehicle.plate)
                                    state.copy(
                                        savedVehicles = vehicles,
                                        carName = normalized,
                                        isLicensePlateValid = LicensePlateValidator.isValid(normalized),
                                        licensePlateError = LicensePlateValidator.getValidationError(normalized)
                                    )
                                } else {
                                    state.copy(
                                        savedVehicles = vehicles,
                                        selectedVehicleId = null,
                                        carName = "",
                                        isLicensePlateValid = false,
                                        licensePlateError = null
                                    )
                                }
                            }

                            !state.isOtherVehicleSelected && state.carName.isEmpty() && vehicles.size == 1 -> {
                                val onlyVehicle = vehicles.first()
                                val normalized = LicensePlateValidator.normalize(onlyVehicle.plate)
                                state.copy(
                                    savedVehicles = vehicles,
                                    selectedVehicleId = onlyVehicle.id,
                                    isOtherVehicleSelected = false,
                                    carName = normalized,
                                    isLicensePlateValid = LicensePlateValidator.isValid(normalized),
                                    licensePlateError = LicensePlateValidator.getValidationError(normalized)
                                )
                            }

                            else -> state.copy(savedVehicles = vehicles)
                        }
                    }
                }
        }
    }

    fun selectSavedVehicle(vehicle: Vehicle) {
        val normalized = LicensePlateValidator.normalize(vehicle.plate)
        val isValid = LicensePlateValidator.isValid(normalized)
        val error = if (normalized.isEmpty()) {
            null
        } else {
            LicensePlateValidator.getValidationError(normalized)
        }
        _uiState.update {
            it.copy(
                selectedVehicleId = vehicle.id,
                isOtherVehicleSelected = false,
                carName = normalized,
                isLicensePlateValid = isValid,
                licensePlateError = error
            )
        }
    }

    fun selectOtherVehicle() {
        _uiState.update { state ->
            val cameFromSavedVehicle = state.selectedVehicleId != null
            state.copy(
                selectedVehicleId = null,
                isOtherVehicleSelected = true,
                carName = if (cameFromSavedVehicle) "" else state.carName,
                isLicensePlateValid = !cameFromSavedVehicle && state.isLicensePlateValid,
                licensePlateError = if (cameFromSavedVehicle) null else state.licensePlateError
            )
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
                selectedVehicleId = null,
                isOtherVehicleSelected = it.savedVehicles.isNotEmpty() || it.isOtherVehicleSelected,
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
        _uiState.update { it.copy(photoUri = uri, isProcessingPhoto = false) }
    }

    fun updatePhoto(uri: String?, base64: String?) {
        _uiState.update {
            it.copy(
                photoUri = uri,
                photoBase64 = base64,
                isProcessingPhoto = false
            )
        }
    }

    fun setProcessingPhoto(processing: Boolean) {
        _uiState.update { it.copy(isProcessingPhoto = processing) }
    }

    fun clearPhoto() {
        _uiState.update {
            it.copy(
                photoUri = null,
                photoBase64 = null,
                isProcessingPhoto = false
            )
        }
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
                val selectedVehicle = currentState.selectedVehicle
                val displayName = selectedVehicle?.alias
                    ?.takeIf { it.isNotBlank() }
                    ?.let { "$it ($normalizedName)" }
                    ?: normalizedName

                val spotId = repository.saveParkedCar(
                    carName = normalizedName,
                    latitude = currentState.latitude,
                    longitude = currentState.longitude,
                    photoUri = currentState.photoUri,
                    notes = currentState.notes,
                    parkingMeterDurationMinutes = if (currentState.hasParkingMeter) currentState.parkingDurationMinutes else null,
                    parkingMeterExpiryTimestamp = expiryTimestamp,
                    vehicleId = selectedVehicle?.id,
                    vehicleAlias = selectedVehicle?.alias.orEmpty(),
                    vehicleType = selectedVehicle?.type.orEmpty(),
                    photoBase64 = currentState.photoBase64
                )

                if (currentState.hasParkingMeter) {
                    onCarSaved?.invoke(
                        spotId,
                        displayName,
                        expiryTimestamp,
                        currentState.advanceNoticeMinutes
                    )
                }

                _uiState.update {
                    it.copy(
                        isSaving = false,
                        userMessage = "¡Aparcamiento registrado con éxito!",
                        selectedVehicleId = null,
                        isOtherVehicleSelected = false,
                        carName = "",
                        isLicensePlateValid = false,
                        licensePlateError = null,
                        photoUri = null,
                        photoBase64 = null,
                        isProcessingPhoto = false,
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
                val vehicleRepository = VehicleRepository(FirestoreVehicleDataSource(userId))
                return ParkCarViewModel(repository, vehicleRepository) as T
            }
        }
    }
}
