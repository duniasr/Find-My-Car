package com.findmycar.data.local

import com.findmycar.data.local.dao.ParkedCarDao
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class FakeParkedCarDao : ParkedCarDao {
    val savedCars = mutableListOf<ParkedCarEntity>()
    private val _carsFlow = MutableStateFlow<List<ParkedCarEntity>>(emptyList())
    private var nextId = 1

    override suspend fun insertParkedCar(parkedCar: ParkedCarEntity): Long {
        val carWithId = if (parkedCar.id == 0) parkedCar.copy(id = nextId++) else parkedCar
        savedCars.add(carWithId)
        _carsFlow.value = savedCars.toList()
        return carWithId.id.toLong()
    }

    override fun getAllParkedCars(): Flow<List<ParkedCarEntity>> {
        return _carsFlow.asStateFlow()
    }

    override suspend fun deleteParkedCar(id: Int) {
        savedCars.removeAll { it.id == id }
        _carsFlow.value = savedCars.toList()
    }
}
