package com.findmycar.data.remote

import com.findmycar.data.model.Vehicle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Doble de prueba en memoria para [VehicleDataSource].
 */
class FakeVehicleDataSource : VehicleDataSource {
    val savedVehicles = mutableListOf<Vehicle>()
    private val _vehiclesFlow = MutableStateFlow<List<Vehicle>>(emptyList())
    private var nextId = 1

    override fun getAllVehicles(): Flow<List<Vehicle>> = _vehiclesFlow.asStateFlow()

    override suspend fun saveVehicle(vehicle: Vehicle): String {
        val withId = if (vehicle.id.isBlank()) {
            vehicle.copy(id = "veh_${nextId++}")
        } else {
            vehicle
        }
        savedVehicles.removeAll { it.id == withId.id }
        savedVehicles.add(withId)
        _vehiclesFlow.value = savedVehicles.sortedByDescending { it.createdAt }
        return withId.id
    }

    override suspend fun deleteVehicle(id: String) {
        savedVehicles.removeAll { it.id == id }
        _vehiclesFlow.value = savedVehicles.sortedByDescending { it.createdAt }
    }
}
