package com.findmycar.data.remote

import com.findmycar.data.model.Vehicle
import kotlinx.coroutines.flow.Flow


interface VehicleDataSource {
    fun getAllVehicles(): Flow<List<Vehicle>>
    suspend fun saveVehicle(vehicle: Vehicle): String
    suspend fun deleteVehicle(id: String)
}
