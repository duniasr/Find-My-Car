package com.findmycar.data.model

data class ParkedCar(
    val id: String = "",
    val carName: String = "",
    val vehicleId: String? = null,
    val vehicleAlias: String = "",
    val vehicleType: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val photoUri: String? = null,
    val photoBase64: String? = null,
    val notes: String = "",
    val timestamp: Long = 0L,
    val parkingMeterDurationMinutes: Int? = null,
    val parkingMeterExpiryTimestamp: Long? = null
) {
    fun alarmRequestCode(): Int = id.hashCode()

    fun hasPhoto(): Boolean = !photoBase64.isNullOrBlank() || !photoUri.isNullOrBlank()

    fun displayTitle(): String =
        if (vehicleAlias.isNotBlank()) "$vehicleAlias ($carName)" else carName

    fun resolvedVehicleType(): VehicleType? =
        VehicleType.entries.firstOrNull { it.name == vehicleType }
}
