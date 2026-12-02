package com.findmycar.ui.mycars

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.findmycar.data.model.ParkedCar
import com.findmycar.data.remote.FirestoreParkedCarDataSource
import com.findmycar.data.repository.ParkCarRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

class MyCarsViewModel(
    private val repository: ParkCarRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(MyCarsUiState())
    val uiState: StateFlow<MyCarsUiState> = _uiState.asStateFlow()

    init {
        observeParkedCars()
    }

    private fun observeParkedCars() {
        viewModelScope.launch {
            repository.getAllParkedCars()
                .retryWhen { _, attempt ->
                    if (attempt < 5) {
                        delay((1500L * (attempt + 1)).milliseconds)
                        true
                    } else {
                        false
                    }
                }
                .catch {
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            userMessage = "Error al consultar tus plazas guardadas"
                        )
                    }
                }
                .collect { cars ->
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            parkedCars = cars
                        )
                    }
                }
        }
    }

    fun onDeleteCarRequested(car: ParkedCar) {
        _uiState.update { it.copy(carToDelete = car) }
    }

    fun onDismissDeleteDialog() {
        _uiState.update { it.copy(carToDelete = null) }
    }

    fun onConfirmDeleteCar() {
        val car = _uiState.value.carToDelete ?: return
        _uiState.update { state ->
            state.copy(
                carToDelete = null,
                parkedCars = state.parkedCars.filterNot { it.id == car.id }
            )
        }
        viewModelScope.launch {
            try {
                repository.deleteParkedCar(car.id)
                _uiState.update { state ->
                    state.copy(
                        parkedCars = state.parkedCars.filterNot { it.id == car.id },
                        lastDeletedCar = car,
                        userMessage = "Plaza de \"${car.carName}\" liberada"
                    )
                }
            } catch (_: Exception) {
                _uiState.update { state ->
                    val restored = (state.parkedCars + car)
                        .distinctBy { it.id }
                        .sortedByDescending { it.timestamp }
                    state.copy(
                        parkedCars = restored,
                        carToDelete = null,
                        lastDeletedCar = null,
                        userMessage = "No se pudo liberar la plaza. Inténtalo de nuevo."
                    )
                }
            }
        }
    }

    fun onUndoDeleteCar() {
        val carToRestore = _uiState.value.lastDeletedCar ?: return
        viewModelScope.launch {
            try {
                repository.restoreParkedCar(carToRestore)
                _uiState.update { state ->
                    val restored = (state.parkedCars + carToRestore)
                        .distinctBy { it.id }
                        .sortedByDescending { it.timestamp }
                    state.copy(
                        parkedCars = restored,
                        lastDeletedCar = null,
                        userMessage = "Plaza de \"${carToRestore.carName}\" restaurada"
                    )
                }
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        lastDeletedCar = null,
                        userMessage = "No se pudo restaurar la plaza"
                    )
                }
            }
        }
    }

    fun showMessage(message: String) {
        _uiState.update { it.copy(lastDeletedCar = null, userMessage = message) }
    }

    fun onUserMessageShown() {
        _uiState.update { it.copy(userMessage = null, lastDeletedCar = null) }
    }

    companion object {
        fun provideFactory(userId: String): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val repository = ParkCarRepository(FirestoreParkedCarDataSource(userId))
                return MyCarsViewModel(repository) as T
            }
        }
    }
}
