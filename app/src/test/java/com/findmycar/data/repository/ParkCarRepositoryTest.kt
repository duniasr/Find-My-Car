package com.findmycar.data.repository

import com.findmycar.data.remote.FakeParkedCarDataSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ParkCarRepositoryTest {

    private lateinit var fakeDataSource: FakeParkedCarDataSource
    private lateinit var repository: ParkCarRepository

    @Before
    fun setUp() {
        fakeDataSource = FakeParkedCarDataSource()
        repository = ParkCarRepository(fakeDataSource)
    }

    @Test
    fun saveParkedCar_insertsSpotIntoDataSourceWithTimestamp() = runTest {
        val beforeTime = System.currentTimeMillis()
        val id = repository.saveParkedCar(
            carName = "1234BCD",
            latitude = 40.4168,
            longitude = -3.7038,
            photoUri = "content://photo.jpg",
            notes = "Plaza 10"
        )
        val afterTime = System.currentTimeMillis()

        assertEquals("spot_1", id)
        assertEquals(1, fakeDataSource.savedCars.size)
        val car = fakeDataSource.savedCars.first()
        assertEquals("1234BCD", car.carName)
        assertEquals(40.4168, car.latitude, 0.0001)
        assertEquals(-3.7038, car.longitude, 0.0001)
        assertEquals("content://photo.jpg", car.photoUri)
        assertEquals("Plaza 10", car.notes)
        assertTrue(car.timestamp in beforeTime..afterTime)
    }

    @Test
    fun getAllParkedCars_returnsEmittedListFromDataSource() = runTest {
        repository.saveParkedCar("1234BCD", 40.0, -3.0, null, "")
        repository.saveParkedCar("5678FGH", 41.0, -4.0, null, "")

        val list = repository.getAllParkedCars().first()
        assertEquals(2, list.size)
        assertEquals("1234BCD", list[0].carName)
        assertEquals("5678FGH", list[1].carName)
    }

    @Test
    fun deleteAndRestoreParkedCar_worksWithSameId() = runTest {
        repository.saveParkedCar("1234BCD", 40.0, -3.0, null, "")
        val saved = fakeDataSource.savedCars.first()
        repository.deleteParkedCar(saved.id)

        assertEquals(0, repository.getAllParkedCars().first().size)

        repository.restoreParkedCar(saved)
        val restoredList = repository.getAllParkedCars().first()
        assertEquals(1, restoredList.size)
        assertEquals(saved.id, restoredList.first().id)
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

        assertEquals("spot_1", id)
        val car = fakeDataSource.savedCars.first()
        assertEquals(60, car.parkingMeterDurationMinutes)
        assertEquals(expiry, car.parkingMeterExpiryTimestamp)
    }

    @Test
    fun saveParkedCar_withPhotoBase64_persistsBase64InDataSource() = runTest {
        val base64 = "/9j/4AAQSkZJRgABAQEASABIAAD"
        repository.saveParkedCar(
            carName = "1234BCD",
            latitude = 40.4168,
            longitude = -3.7038,
            photoUri = null,
            notes = "Con foto en Firestore",
            photoBase64 = base64
        )

        val saved = fakeDataSource.savedCars.first()
        assertEquals(base64, saved.photoBase64)
        assertTrue(saved.hasPhoto())
    }
}
