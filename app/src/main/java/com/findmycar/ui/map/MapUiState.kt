package com.findmycar.ui.map

import com.findmycar.data.model.ParkingPoi

data class MapUiState(
    val searchQuery: String = "",
    val isLoading: Boolean = false,
    val userLatitude: Double? = null,
    val userLongitude: Double? = null,
    val selectedPoi: ParkingPoi? = null
)
