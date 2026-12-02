package com.findmycar.data.remote

import com.findmycar.data.model.ParkedCar
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class FakeParkedCarDataSource : ParkedCarDataSource {
    val savedCars = mutableListOf<ParkedCar>()
    private val _carsFlow = MutableStateFlow<List<ParkedCar>>(emptyList())
    private var nextId = 1

    override suspend fun insertParkedCar(parkedCar: ParkedCar): String {
        val carWithId = if (parkedCar.id.isBlank()) {
            parkedCar.copy(id = "spot_${nextId++}")
        } else {
            parkedCar
        }
        savedCars.removeAll { it.id == carWithId.id }
        savedCars.add(carWithId)
        _carsFlow.value = savedCars.toList()
        return carWithId.id
    }

    override fun getAllParkedCars(): Flow<List<ParkedCar>> {
        return _carsFlow.asStateFlow()
    }

    override suspend fun deleteParkedCar(id: String) {
        savedCars.removeAll { it.id == id }
        _carsFlow.value = savedCars.toList()
    }
}
