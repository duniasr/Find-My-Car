package com.findmycar.ui.mycars

import com.findmycar.data.model.ParkedCar

data class MyCarsUiState(
    val isLoading: Boolean = true,
    val parkedCars: List<ParkedCar> = emptyList(),
    val carToDelete: ParkedCar? = null,
    val lastDeletedCar: ParkedCar? = null,
    val userMessage: String? = null
)
