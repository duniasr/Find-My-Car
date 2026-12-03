package com.findmycar.ui.park

import com.findmycar.data.model.Vehicle
import com.findmycar.utils.LicensePlateValidator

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
