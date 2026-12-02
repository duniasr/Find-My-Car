package com.findmycar.ui.vehicles

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.findmycar.data.model.Vehicle
import com.findmycar.data.model.VehicleType
import com.findmycar.data.remote.FirestoreVehicleDataSource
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

/**
 * ViewModel para gestionar la lista de vehículos del usuario en Cloud Firestore.
 */
class VehiclesViewModel(
    private val repository: VehicleRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(VehiclesUiState())
    val uiState: StateFlow<VehiclesUiState> = _uiState.asStateFlow()

    init {
        observeVehicles()
    }

    private fun observeVehicles() {
        viewModelScope.launch {
            repository.getAllVehicles()
                .retryWhen { _, attempt ->
                    if (attempt < 5) {
                        delay(1500L * (attempt + 1))
                        true
                    } else {
                        false
                    }
                }
                .catch {
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            userMessage = "Error al consultar tus vehículos guardados"
                        )
                    }
                }
                .collect { vehicles ->
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            vehicles = vehicles
                        )
                    }
                }
        }
    }

    fun onAddVehicleClick() {
        _uiState.update {
            it.copy(
                isFormDialogVisible = true,
                editingVehicleId = null,
                editingCreatedAt = null,
                plateInput = "",
                plateError = null,
                aliasInput = "",
                selectedType = VehicleType.CAR,
                colorInput = ""
            )
        }
    }

    fun onEditVehicleClick(vehicle: Vehicle) {
        _uiState.update {
            it.copy(
                isFormDialogVisible = true,
                editingVehicleId = vehicle.id,
                editingCreatedAt = vehicle.createdAt,
                plateInput = vehicle.plate,
                plateError = null,
                aliasInput = vehicle.alias,
                selectedType = vehicle.resolvedType(),
                colorInput = vehicle.color
            )
        }
    }

    fun onDismissFormDialog() {
        if (_uiState.value.isSaving) return
        _uiState.update {
            it.copy(
                isFormDialogVisible = false,
                editingVehicleId = null,
                editingCreatedAt = null,
                plateError = null
            )
        }
    }

    fun updatePlateInput(input: String) {
        val normalized = LicensePlateValidator.normalize(input)
        val error = if (normalized.isEmpty()) null else LicensePlateValidator.getValidationError(normalized)
        _uiState.update {
            it.copy(
                plateInput = normalized,
                plateError = error
            )
        }
    }

    fun updateAliasInput(input: String) {
        _uiState.update { it.copy(aliasInput = input) }
    }

    fun updateVehicleType(type: VehicleType) {
        _uiState.update { it.copy(selectedType = type) }
    }

    fun updateColorInput(input: String) {
        _uiState.update { it.copy(colorInput = input) }
    }

    fun saveVehicle() {
        val state = _uiState.value
        if (state.isSaving) return

        val normalizedPlate = LicensePlateValidator.normalize(state.plateInput)
        val plateValidationError = LicensePlateValidator.getValidationError(normalizedPlate)
        if (plateValidationError != null) {
            _uiState.update { it.copy(plateError = plateValidationError) }
            return
        }

        val duplicateExists = state.vehicles.any { existing ->
            existing.plate.equals(normalizedPlate, ignoreCase = true) &&
                existing.id != state.editingVehicleId
        }
        if (duplicateExists) {
            _uiState.update {
                it.copy(plateError = "Ya tienes un vehículo registrado con la matrícula $normalizedPlate")
            }
            return
        }

        val isEditing = state.editingVehicleId != null
        _uiState.update { it.copy(isSaving = true, plateError = null) }

        viewModelScope.launch {
            try {
                val createdAt = state.editingCreatedAt ?: System.currentTimeMillis()
                val savedId = repository.saveVehicle(
                    id = state.editingVehicleId.orEmpty(),
                    plate = normalizedPlate,
                    alias = state.aliasInput,
                    type = state.selectedType,
                    color = state.colorInput,
                    createdAt = createdAt
                )
                val savedVehicle = Vehicle(
                    id = savedId,
                    plate = normalizedPlate,
                    alias = state.aliasInput.trim(),
                    type = state.selectedType.name,
                    color = state.colorInput.trim(),
                    createdAt = createdAt
                )
                _uiState.update { current ->
                    val updatedList = (current.vehicles.filterNot { it.id == savedId } + savedVehicle)
                        .sortedByDescending { it.createdAt }
                    current.copy(
                        isSaving = false,
                        isFormDialogVisible = false,
                        editingVehicleId = null,
                        editingCreatedAt = null,
                        vehicles = updatedList,
                        userMessage = if (isEditing) {
                            "Vehículo $normalizedPlate actualizado"
                        } else {
                            "Vehículo $normalizedPlate añadido"
                        }
                    )
                }
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        userMessage = "No se pudo guardar el vehículo. Inténtalo de nuevo."
                    )
                }
            }
        }
    }

    fun onDeleteVehicleRequested(vehicle: Vehicle) {
        _uiState.update { it.copy(vehicleToDelete = vehicle) }
    }

    fun onDismissDeleteDialog() {
        _uiState.update { it.copy(vehicleToDelete = null) }
    }

    fun onConfirmDeleteVehicle() {
        val vehicle = _uiState.value.vehicleToDelete ?: return
        _uiState.update { state ->
            state.copy(
                vehicleToDelete = null,
                vehicles = state.vehicles.filterNot { it.id == vehicle.id }
            )
        }
        viewModelScope.launch {
            try {
                repository.deleteVehicle(vehicle.id)
                _uiState.update { state ->
                    state.copy(
                        vehicles = state.vehicles.filterNot { it.id == vehicle.id },
                        lastDeletedVehicle = vehicle,
                        userMessage = "Vehículo \"${vehicle.plate}\" eliminado"
                    )
                }
            } catch (_: Exception) {
                _uiState.update { state ->
                    val restored = (state.vehicles + vehicle)
                        .distinctBy { it.id }
                        .sortedByDescending { it.createdAt }
                    state.copy(
                        vehicles = restored,
                        vehicleToDelete = null,
                        lastDeletedVehicle = null,
                        userMessage = "No se pudo eliminar el vehículo. Inténtalo de nuevo."
                    )
                }
            }
        }
    }

    fun onUndoDeleteVehicle() {
        val vehicleToRestore = _uiState.value.lastDeletedVehicle ?: return
        viewModelScope.launch {
            try {
                repository.restoreVehicle(vehicleToRestore)
                _uiState.update { state ->
                    val restored = (state.vehicles + vehicleToRestore)
                        .distinctBy { it.id }
                        .sortedByDescending { it.createdAt }
                    state.copy(
                        vehicles = restored,
                        lastDeletedVehicle = null,
                        userMessage = "Vehículo \"${vehicleToRestore.plate}\" restaurado"
                    )
                }
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        lastDeletedVehicle = null,
                        userMessage = "No se pudo restaurar el vehículo"
                    )
                }
            }
        }
    }

    fun onUserMessageShown() {
        _uiState.update { it.copy(userMessage = null, lastDeletedVehicle = null) }
    }

    companion object {
        fun provideFactory(userId: String): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val repository = VehicleRepository(FirestoreVehicleDataSource(userId))
                return VehiclesViewModel(repository) as T
            }
        }
    }
}
