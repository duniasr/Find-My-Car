package com.findmycar.ui.vehicles

import com.findmycar.data.model.VehicleType
import com.findmycar.data.remote.FakeVehicleDataSource
import com.findmycar.data.repository.VehicleRepository
import com.findmycar.ui.park.MainDispatcherRule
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
class VehiclesViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var fakeDataSource: FakeVehicleDataSource
    private lateinit var repository: VehicleRepository
    private lateinit var viewModel: VehiclesViewModel

    @Before
    fun setUp() {
        fakeDataSource = FakeVehicleDataSource()
        repository = VehicleRepository(fakeDataSource)
        viewModel = VehiclesViewModel(repository)
    }

    @Test
    fun saveVehicle_withValidPlate_persistsAndClosesDialog() = runTest {
        viewModel.onAddVehicleClick()
        viewModel.updatePlateInput("1234bcd")
        viewModel.updateAliasInput("Seat Ibiza")
        viewModel.updateVehicleType(VehicleType.CAR)
        viewModel.updateColorInput("Blanco")

        viewModel.saveVehicle()

        assertEquals(1, fakeDataSource.savedVehicles.size)
        val saved = fakeDataSource.savedVehicles.first()
        assertEquals("1234BCD", saved.plate)
        assertEquals("Seat Ibiza", saved.alias)
        assertEquals(VehicleType.CAR.name, saved.type)
        assertEquals("Blanco", saved.color)
        assertFalse(viewModel.uiState.value.isFormDialogVisible)
        assertNotNull(viewModel.uiState.value.userMessage)
    }

    @Test
    fun saveVehicle_duplicatePlate_setsPlateErrorAndDoesNotDuplicate() = runTest {
        viewModel.onAddVehicleClick()
        viewModel.updatePlateInput("1234BCD")
        viewModel.saveVehicle()

        viewModel.onAddVehicleClick()
        viewModel.updatePlateInput("1234BCD")
        viewModel.saveVehicle()

        assertEquals(1, fakeDataSource.savedVehicles.size)
        assertNotNull(viewModel.uiState.value.plateError)
        assertTrue(viewModel.uiState.value.isFormDialogVisible)
    }

    @Test
    fun deleteAndUndoVehicle_removesImmediatelyAndRestoresOnUndo() = runTest {
        viewModel.onAddVehicleClick()
        viewModel.updatePlateInput("GC1234BC")
        viewModel.updateVehicleType(VehicleType.MOTORCYCLE)
        viewModel.saveVehicle()

        val vehicle = fakeDataSource.savedVehicles.first()
        viewModel.onDeleteVehicleRequested(vehicle)
        viewModel.onConfirmDeleteVehicle()

        assertEquals(0, fakeDataSource.savedVehicles.size)
        assertEquals(0, viewModel.uiState.value.vehicles.size)
        assertEquals(vehicle.id, viewModel.uiState.value.lastDeletedVehicle?.id)

        viewModel.onUndoDeleteVehicle()

        assertEquals(1, fakeDataSource.savedVehicles.size)
        assertEquals(1, viewModel.uiState.value.vehicles.size)
        assertNull(viewModel.uiState.value.lastDeletedVehicle)
    }
}
