package com.findmycar.data.model

enum class VehicleType(val label: String) {
    CAR("Turismo"),
    MOTORCYCLE("Moto"),
    VAN("Furgoneta"),
    OTHER("Otro")
}

data class Vehicle(
    val id: String = "",
    val plate: String = "",
    val alias: String = "",
    val type: String = VehicleType.CAR.name,
    val color: String = "",
    val createdAt: Long = System.currentTimeMillis()
) {
    fun resolvedType(): VehicleType =
        VehicleType.entries.firstOrNull { it.name == type } ?: VehicleType.CAR
}
