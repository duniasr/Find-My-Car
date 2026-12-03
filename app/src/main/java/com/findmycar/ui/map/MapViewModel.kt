package com.findmycar.ui.map

import androidx.lifecycle.ViewModel
import com.findmycar.data.model.ParkingPoi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class MapViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(MapUiState())
    val uiState: StateFlow<MapUiState> = _uiState.asStateFlow()

    fun updateUserLocation(latitude: Double, longitude: Double) {
        _uiState.update {
            it.copy(
                userLatitude = latitude,
                userLongitude = longitude
            )
        }
    }

    fun toggleOrSelectParkingFromMap(name: String, latitude: Double, longitude: Double) {
        val currentSelected = _uiState.value.selectedPoi
        if (currentSelected != null && currentSelected.latitude == latitude && currentSelected.longitude == longitude) {
            _uiState.update { it.copy(selectedPoi = null) }
        } else {
            val newPoi = ParkingPoi(
                id = "poi_${latitude}_${longitude}",
                name = name,
                latitude = latitude,
                longitude = longitude
            )
            _uiState.update { it.copy(selectedPoi = newPoi) }
        }
    }

    fun clearSelectedPoi() {
        _uiState.update { it.copy(selectedPoi = null) }
    }

    fun onSearchQueryChange(newQuery: String) {
        _uiState.update { it.copy(searchQuery = newQuery) }
    }
}
