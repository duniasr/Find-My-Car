package com.findmycar.data.repository

import com.findmycar.data.model.Vehicle
import com.findmycar.data.model.VehicleType
import com.findmycar.data.remote.VehicleDataSource
import com.findmycar.utils.LicensePlateValidator
import kotlinx.coroutines.flow.Flow

class VehicleRepository(private val dataSource: VehicleDataSource) {

    fun getAllVehicles(): Flow<List<Vehicle>> = dataSource.getAllVehicles()

    suspend fun saveVehicle(
        id: String = "",
        plate: String,
        alias: String,
        type: VehicleType,
        color: String,
        createdAt: Long = System.currentTimeMillis()
    ): String {
        val normalizedPlate = LicensePlateValidator.normalize(plate)
        val vehicle = Vehicle(
            id = id,
            plate = normalizedPlate,
            alias = alias.trim(),
            type = type.name,
            color = color.trim(),
            createdAt = createdAt
        )
        return dataSource.saveVehicle(vehicle)
    }

    suspend fun deleteVehicle(id: String) {
        dataSource.deleteVehicle(id)
    }

    suspend fun restoreVehicle(vehicle: Vehicle): String {
        return dataSource.saveVehicle(vehicle)
    }
}
