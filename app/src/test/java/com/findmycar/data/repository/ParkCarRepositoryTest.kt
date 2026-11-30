package com.findmycar.data.repository

import com.findmycar.data.local.FakeParkedCarDao
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test


class ParkCarRepositoryTest {

    private lateinit var fakeDao: FakeParkedCarDao
    private lateinit var repository: ParkCarRepository

    @Before
    fun setUp() {
        fakeDao = FakeParkedCarDao()
        repository = ParkCarRepository(fakeDao)
    }

    @Test
    fun saveParkedCar_insertsEntityIntoDaoWithTimestamp() = runTest {
        val beforeTime = System.currentTimeMillis()
        repository.saveParkedCar(
            carName = "Toyota Yaris",
            latitude = 40.4168,
            longitude = -3.7038,
            photoUri = "content://photo.jpg",
            notes = "Plaza 10"
        )
        val afterTime = System.currentTimeMillis()

        assertEquals(1, fakeDao.savedCars.size)
        val car = fakeDao.savedCars.first()
        assertEquals("Toyota Yaris", car.carName)
        assertEquals(40.4168, car.latitude, 0.0001)
        assertEquals(-3.7038, car.longitude, 0.0001)
        assertEquals("content://photo.jpg", car.photoUri)
        assertEquals("Plaza 10", car.notes)
        assertTrue(car.timestamp in beforeTime..afterTime)
    }

    @Test
    fun getAllParkedCars_returnsEmittedListFromDao() = runTest {
        repository.saveParkedCar("Coche 1", 40.0, -3.0, null, "")
        repository.saveParkedCar("Coche 2", 41.0, -4.0, null, "")

        val list = repository.getAllParkedCars().first()
        assertEquals(2, list.size)
        assertEquals("Coche 1", list[0].carName)
        assertEquals("Coche 2", list[1].carName)
    }

    @Test
    fun deleteParkedCar_callsDaoDelete() = runTest {
        repository.saveParkedCar("Coche 1", 40.0, -3.0, null, "")
        val carId = fakeDao.savedCars.first().id
        repository.deleteParkedCar(carId)

        val list = repository.getAllParkedCars().first()
        assertEquals(0, list.size)
    }

    @Test
    fun saveParkedCar_withParkingMeter_persistsMeterInfoAndReturnsId() = runTest {
        val expiry = System.currentTimeMillis() + 3600_000L
        val id = repository.saveParkedCar(
            carName = "1234BCD",
            latitude = 40.4168,
            longitude = -3.7038,
            photoUri = null,
            notes = "Zona azul",
            parkingMeterDurationMinutes = 60,
            parkingMeterExpiryTimestamp = expiry
        )

        assertEquals(1L, id)
        val car = fakeDao.savedCars.first()
        assertEquals(60, car.parkingMeterDurationMinutes)
        assertEquals(expiry, car.parkingMeterExpiryTimestamp)
    }
}
