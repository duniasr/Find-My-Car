package com.findmycar.ui.park

import com.findmycar.data.model.Vehicle
import com.findmycar.data.model.VehicleType
import com.findmycar.data.remote.FakeParkedCarDataSource
import com.findmycar.data.remote.FakeVehicleDataSource
import com.findmycar.data.repository.ParkCarRepository
import com.findmycar.data.repository.VehicleRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ParkCarViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var fakeDataSource: FakeParkedCarDataSource
    private lateinit var fakeVehicleDataSource: FakeVehicleDataSource
    private lateinit var repository: ParkCarRepository
    private lateinit var vehicleRepository: VehicleRepository
    private lateinit var viewModel: ParkCarViewModel

    @Before
    fun setUp() {
        fakeDataSource = FakeParkedCarDataSource()
        fakeVehicleDataSource = FakeVehicleDataSource()
        repository = ParkCarRepository(fakeDataSource)
        vehicleRepository = VehicleRepository(fakeVehicleDataSource)
        viewModel = ParkCarViewModel(repository, vehicleRepository)
    }

    @Test
    fun initialState_hasDefaultValues() {
        val state = viewModel.uiState.value

        assertEquals("", state.carName)
        assertNull(state.latitude)
        assertNull(state.longitude)
        assertNull(state.photoUri)
        assertEquals("", state.notes)
        assertFalse(state.hasParkingMeter)
        assertEquals(60, state.parkingDurationMinutes)
        assertEquals(15, state.advanceNoticeMinutes)
        assertFalse(state.isSaving)
        assertNull(state.userMessage)
    }

    @Test
    fun updateCarName_updatesStateCorrectly() {
        viewModel.updateCarName("1234BCD")

        assertEquals("1234BCD", viewModel.uiState.value.carName)
        assertTrue(viewModel.uiState.value.isLicensePlateValid)
    }

    @Test
    fun updateParkingMeter_updatesStateCorrectly() {
        viewModel.updateHasParkingMeter(true)
        viewModel.updateParkingDurationMinutes(120)
        viewModel.updateAdvanceNoticeMinutes(10)

        val state = viewModel.uiState.value
        assertTrue(state.hasParkingMeter)
        assertEquals(120, state.parkingDurationMinutes)
        assertEquals(10, state.advanceNoticeMinutes)
    }

    @Test
    fun updateLocation_updatesLatitudeAndLongitude() {
        viewModel.updateLocation(40.416775, -3.703790)

        assertEquals(40.416775, viewModel.uiState.value.latitude)
        assertEquals(-3.703790, viewModel.uiState.value.longitude)
    }

    @Test
    fun updatePhotoUri_updatesPhotoUriInState() {
        val testUri = "content://com.findmycar.fileprovider/pictures/car.jpg"
        viewModel.updatePhotoUri(testUri)

        assertEquals(testUri, viewModel.uiState.value.photoUri)
    }

    @Test
    fun updatePhotoAndClearPhoto_managesBase64AndReset() = runTest {
        val sampleBase64 = "aGVsbG8="
        viewModel.setProcessingPhoto(true)
        assertTrue(viewModel.uiState.value.isProcessingPhoto)

        viewModel.updatePhoto(uri = null, base64 = sampleBase64)
        assertEquals(sampleBase64, viewModel.uiState.value.photoBase64)
        assertNull(viewModel.uiState.value.photoUri)
        assertFalse(viewModel.uiState.value.isProcessingPhoto)

        viewModel.clearPhoto()
        assertNull(viewModel.uiState.value.photoBase64)
        assertNull(viewModel.uiState.value.photoUri)

        viewModel.updatePhoto(uri = null, base64 = sampleBase64)
        viewModel.updateCarName("1234BCD")
        viewModel.updateLocation(28.1234, -15.4321)
        viewModel.saveParkedCar()

        val saved = fakeDataSource.savedCars.first()
        assertEquals(sampleBase64, saved.photoBase64)
        assertNull(viewModel.uiState.value.photoBase64)
    }

    @Test
    fun updateNotes_updatesNotesInState() {
        viewModel.updateNotes("Planta -1, Plaza 24 cerca de la columna C")

        assertEquals("Planta -1, Plaza 24 cerca de la columna C", viewModel.uiState.value.notes)
    }

    @Test
    fun saveParkedCar_whenCarNameIsBlank_doesNotSave() = runTest {
        viewModel.updateLocation(40.416775, -3.703790)
        viewModel.updateCarName("   ")

        viewModel.saveParkedCar()

        assertEquals(0, fakeDataSource.savedCars.size)
        assertNull(viewModel.uiState.value.userMessage)
        assertFalse(viewModel.uiState.value.isSaving)
    }

    @Test
    fun saveParkedCar_whenLatitudeIsNull_doesNotSave() = runTest {
        viewModel.updateCarName("1234BCD")

        viewModel.saveParkedCar()

        assertEquals(0, fakeDataSource.savedCars.size)
        assertNull(viewModel.uiState.value.userMessage)
        assertFalse(viewModel.uiState.value.isSaving)
    }

    @Test
    fun saveParkedCar_withValidData_persistsCarAndUpdatesStateToSuccess() = runTest {
        val carName = "1234BCD"
        val lat = 40.416775
        val lng = -3.703790
        val photoUri = "content://com.findmycar.fileprovider/pictures/car_preview.jpg"
        val notes = "Frente a la salida del ascensor"

        viewModel.updateCarName(carName)
        viewModel.updateLocation(lat, lng)
        viewModel.updatePhotoUri(photoUri)
        viewModel.updateNotes(notes)

        viewModel.saveParkedCar()

        assertEquals(1, fakeDataSource.savedCars.size)
        val saved = fakeDataSource.savedCars.first()
        assertEquals(carName, saved.carName)
        assertEquals(lat, saved.latitude, 0.0001)
        assertEquals(lng, saved.longitude, 0.0001)
        assertEquals(photoUri, saved.photoUri)
        assertEquals(notes, saved.notes)
        assertNull(saved.parkingMeterExpiryTimestamp)

        val state = viewModel.uiState.value
        assertNotNull(state.userMessage)
        assertFalse(state.isSaving)
        assertEquals("", state.carName)
        assertNull(state.photoUri)
        assertEquals("", state.notes)
    }

    @Test
    fun saveParkedCar_withParkingMeter_invokesCallbackAndPersistsTimestamps() = runTest {
        val carName = "GC1234BC"
        val lat = 28.1234
        val lng = -15.4321

        viewModel.updateCarName(carName)
        viewModel.updateLocation(lat, lng)
        viewModel.updateHasParkingMeter(true)
        viewModel.updateParkingDurationMinutes(90)
        viewModel.updateAdvanceNoticeMinutes(10)

        var callbackFired = false
        var savedSpotId = ""
        var savedExpiry: Long? = null
        var savedAdvance = 0

        viewModel.saveParkedCar { id, _, expiry, advance ->
            callbackFired = true
            savedSpotId = id
            savedExpiry = expiry
            savedAdvance = advance
        }

        assertTrue(callbackFired)
        assertEquals("spot_1", savedSpotId)
        assertEquals(10, savedAdvance)
        assertNotNull(savedExpiry)

        val saved = fakeDataSource.savedCars.first()
        assertEquals(90, saved.parkingMeterDurationMinutes)
        assertEquals(savedExpiry, saved.parkingMeterExpiryTimestamp)
    }

    @Test
    fun onUserMessageShown_resetsMessageToNull() = runTest {
        viewModel.updateCarName("1234BCD")
        viewModel.updateLocation(40.416775, -3.703790)
        viewModel.saveParkedCar()

        assertNotNull(viewModel.uiState.value.userMessage)

        viewModel.onUserMessageShown()

        assertNull(viewModel.uiState.value.userMessage)
    }

    @Test
    fun singleSavedVehicle_isAutoSelectedAndHidesManualInput() = runTest {
        val id = vehicleRepository.saveVehicle(
            plate = "1234BCD",
            alias = "Seat Ibiza",
            type = VehicleType.CAR,
            color = "Rojo"
        )

        val state = viewModel.uiState.value
        assertEquals(1, state.savedVehicles.size)
        assertEquals(id, state.selectedVehicleId)
        assertEquals("1234BCD", state.carName)
        assertTrue(state.isLicensePlateValid)
        assertFalse(state.showManualPlateInput)
    }

    @Test
    fun selectSavedVehicle_andSave_persistsVehicleMetadataAndAliasInAlarmCallback() = runTest {
        val motoId = vehicleRepository.saveVehicle(
            plate = "5678FGH",
            alias = "Yamaha MT-07",
            type = VehicleType.MOTORCYCLE,
            color = "Azul"
        )
        vehicleRepository.saveVehicle(
            plate = "1234BCD",
            alias = "Seat Ibiza",
            type = VehicleType.CAR,
            color = "Blanco"
        )

        val moto = viewModel.uiState.value.savedVehicles.first { it.id == motoId }
        viewModel.selectSavedVehicle(moto)
        viewModel.updateLocation(28.1234, -15.4321)
        viewModel.updateHasParkingMeter(true)

        var callbackCarName = ""
        viewModel.saveParkedCar { _, name, _, _ ->
            callbackCarName = name
        }

        val saved = fakeDataSource.savedCars.first()
        assertEquals("5678FGH", saved.carName)
        assertEquals(motoId, saved.vehicleId)
        assertEquals("Yamaha MT-07", saved.vehicleAlias)
        assertEquals(VehicleType.MOTORCYCLE.name, saved.vehicleType)
        assertEquals("Yamaha MT-07 (5678FGH)", callbackCarName)
    }

    @Test
    fun selectOtherVehicle_clearsSavedSelectionAndAllowsManualPlate() = runTest {
        vehicleRepository.saveVehicle(
            plate = "1234BCD",
            alias = "Seat Ibiza",
            type = VehicleType.CAR,
            color = "Blanco"
        )

        // El único vehículo se autoselecciona primero
        assertNotNull(viewModel.uiState.value.selectedVehicleId)

        viewModel.selectOtherVehicle()

        val afterOther = viewModel.uiState.value
        assertNull(afterOther.selectedVehicleId)
        assertTrue(afterOther.isOtherVehicleSelected)
        assertTrue(afterOther.showManualPlateInput)
        assertEquals("", afterOther.carName)
        assertFalse(afterOther.isLicensePlateValid)

        viewModel.updateCarName("9876KLM")
        viewModel.updateLocation(28.1234, -15.4321)
        viewModel.saveParkedCar()

        val saved = fakeDataSource.savedCars.first()
        assertEquals("9876KLM", saved.carName)
        assertNull(saved.vehicleId)
        assertEquals("", saved.vehicleAlias)
    }

    @Test
    fun otherRecentPlates_excludesPlatesAlreadyInSavedVehicles() = runTest {
        repository.saveParkedCar("1234BCD", 28.1, -15.4, null, "")
        repository.saveParkedCar("9876KLM", 28.2, -15.5, null, "")
        vehicleRepository.saveVehicle(
            plate = "1234BCD",
            alias = "Mi coche",
            type = VehicleType.CAR,
            color = ""
        )

        val state = viewModel.uiState.value
        assertEquals(listOf("9876KLM"), state.otherRecentPlates)
    }

    @Test
    fun deletingSelectedSavedVehicle_clearsSelection() = runTest {
        val vehicleId = vehicleRepository.saveVehicle(
            plate = "1234BCD",
            alias = "Mi turismo",
            type = VehicleType.CAR,
            color = "Gris"
        )
        assertEquals(vehicleId, viewModel.uiState.value.selectedVehicleId)

        vehicleRepository.deleteVehicle(vehicleId)

        val state = viewModel.uiState.value
        assertTrue(state.savedVehicles.isEmpty())
        assertNull(state.selectedVehicleId)
        assertEquals("", state.carName)
        assertFalse(state.isLicensePlateValid)
        assertTrue(state.showManualPlateInput)
    }

    @Test
    fun updatingSelectedSavedVehiclePlate_syncsCarName() = runTest {
        val vehicleId = vehicleRepository.saveVehicle(
            plate = "1234BCD",
            alias = "Mi turismo",
            type = VehicleType.CAR,
            color = "Gris"
        )

        fakeVehicleDataSource.saveVehicle(
            Vehicle(
                id = vehicleId,
                plate = "4321FGH",
                alias = "Mi turismo",
                type = VehicleType.CAR.name,
                color = "Gris"
            )
        )

        val state = viewModel.uiState.value
        assertEquals(vehicleId, state.selectedVehicleId)
        assertEquals("4321FGH", state.carName)
        assertTrue(state.isLicensePlateValid)
    }
}
