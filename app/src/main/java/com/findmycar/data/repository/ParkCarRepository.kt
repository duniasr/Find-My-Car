package com.findmycar.data.repository

import com.findmycar.data.local.ParkedCarEntity
import com.findmycar.data.local.dao.ParkedCarDao
import kotlinx.coroutines.flow.Flow

class ParkCarRepository(private val parkedCarDao: ParkedCarDao) {

    suspend fun saveParkedCar(
        carName: String,
        latitude: Double,
        longitude: Double,
        photoUri: String?,
        notes: String,
        parkingMeterDurationMinutes: Int? = null,
        parkingMeterExpiryTimestamp: Long? = null
    ): Long {
        val parkedCar = ParkedCarEntity(
            carName = carName,
            latitude = latitude,
            longitude = longitude,
            photoUri = photoUri,
            notes = notes,
            timestamp = System.currentTimeMillis(),
            parkingMeterDurationMinutes = parkingMeterDurationMinutes,
            parkingMeterExpiryTimestamp = parkingMeterExpiryTimestamp
        )
        return parkedCarDao.insertParkedCar(parkedCar)
    }

    fun getAllParkedCars(): Flow<List<ParkedCarEntity>> {
        return parkedCarDao.getAllParkedCars()
    }

    suspend fun deleteParkedCar(id: Int) {
        parkedCarDao.deleteParkedCar(id)
    }

    /**
     * Restaura un vehículo aparcado previamente eliminado (por ejemplo, al pulsar "Deshacer").
     */
    suspend fun restoreParkedCar(parkedCar: ParkedCarEntity): Long {
        return parkedCarDao.insertParkedCar(parkedCar)
    }
}
