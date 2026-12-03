package com.findmycar.data.repository

import com.findmycar.data.model.ParkedCar
import com.findmycar.data.remote.ParkedCarDataSource
import kotlinx.coroutines.flow.Flow

/**
 * Repositorio para gestionar las plazas aparcadas del usuario autenticado.
 */
class ParkCarRepository(private val dataSource: ParkedCarDataSource) {

    suspend fun saveParkedCar(
        carName: String,
        latitude: Double,
        longitude: Double,
        photoUri: String?,
        notes: String,
        parkingMeterDurationMinutes: Int? = null,
        parkingMeterExpiryTimestamp: Long? = null,
        vehicleId: String? = null,
        vehicleAlias: String = "",
        vehicleType: String = "",
        photoBase64: String? = null
    ): String {
        val parkedCar = ParkedCar(
            carName = carName,
            vehicleId = vehicleId,
            vehicleAlias = vehicleAlias.trim(),
            vehicleType = vehicleType,
            latitude = latitude,
            longitude = longitude,
            photoUri = photoUri,
            photoBase64 = photoBase64,
            notes = notes,
            timestamp = System.currentTimeMillis(),
            parkingMeterDurationMinutes = parkingMeterDurationMinutes,
            parkingMeterExpiryTimestamp = parkingMeterExpiryTimestamp
        )
        return dataSource.insertParkedCar(parkedCar)
    }

    fun getAllParkedCars(): Flow<List<ParkedCar>> {
        return dataSource.getAllParkedCars()
    }

    suspend fun deleteParkedCar(id: String) {
        dataSource.deleteParkedCar(id)
    }

    /**
     * Restaura una plaza previamente liberada (por ejemplo, al pulsar «Deshacer»).
     */
    suspend fun restoreParkedCar(parkedCar: ParkedCar): String {
        return dataSource.insertParkedCar(parkedCar)
    }
}
