package com.findmycar.ui.vehicles

import com.findmycar.data.model.Vehicle
import com.findmycar.data.model.VehicleType

/**
 * Estado inmutable de la pantalla «Mis vehículos».
 */
data class VehiclesUiState(
    val isLoading: Boolean = true,
    val vehicles: List<Vehicle> = emptyList(),
    val isFormDialogVisible: Boolean = false,
    val editingVehicleId: String? = null,
    val editingCreatedAt: Long? = null,
    val plateInput: String = "",
    val plateError: String? = null,
    val aliasInput: String = "",
    val selectedType: VehicleType = VehicleType.CAR,
    val colorInput: String = "",
    val isSaving: Boolean = false,
    val vehicleToDelete: Vehicle? = null,
    val lastDeletedVehicle: Vehicle? = null,
    val userMessage: String? = null
)
