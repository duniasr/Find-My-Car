package com.findmycar.data.remote

import com.findmycar.data.model.ParkedCar
import kotlinx.coroutines.flow.Flow

interface ParkedCarDataSource {
    suspend fun insertParkedCar(parkedCar: ParkedCar): String
    fun getAllParkedCars(): Flow<List<ParkedCar>>
    suspend fun deleteParkedCar(id: String)
}
