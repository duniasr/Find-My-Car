package com.findmycar.data.model

data class
ParkedCar(
    val id: String = "",
    val carName: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val photoUri: String? = null,
    val notes: String = "",
    val timestamp: Long = 0L,
    val parkingMeterDurationMinutes: Int? = null,
    val parkingMeterExpiryTimestamp: Long? = null
) {
    fun alarmRequestCode(): Int = id.hashCode()
}
