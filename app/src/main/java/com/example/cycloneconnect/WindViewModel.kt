package com.example.cycloneconnect

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted

class WindViewModel : ViewModel() {

    private val repository = WeatherRepository()

    private val _windData = MutableStateFlow<WindResponse?>(null)
    val windData: StateFlow<WindResponse?> = _windData

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    val localWindIntensity: StateFlow<String> =
        windData.map { response ->
            response?.current?.windSpeed?.let { speedKmh ->
                val speedKnots = (speedKmh / 1.852).toFloat()
                intensityCategory(speedKnots)
            } ?: "Unavailable"
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            "Unavailable"
        )

    fun fetchWind(latitude: Double, longitude: Double) {

        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null

            try {
                _windData.value = repository.getCurrentWind(
                    latitude = latitude,
                    longitude = longitude
                )
            } catch (e: Exception) {
                _error.value = e.localizedMessage
                    ?: "Unable to fetch wind data"
            } finally {
                _isLoading.value = false
            }
        }
    }
}