
package com.example.cycloneconnect.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.cycloneconnect.cyclone.intensityCategory
import com.example.cycloneconnect.data.weather.WeatherRepository
import com.example.cycloneconnect.data.weather.WindResponse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class WindViewModel : ViewModel() {

    private val repository = WeatherRepository()

    private val _windData = MutableStateFlow<WindResponse?>(null)
    val windData: StateFlow<WindResponse?> = _windData

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    private var fetchJob: Job? = null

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

        // Cancel any previous wind request
        fetchJob?.cancel()

        // Start the latest request
        fetchJob = viewModelScope.launch {

            _isLoading.value = true
            _error.value = null

            try {
                val response = repository.getCurrentWind(
                    latitude = latitude,
                    longitude = longitude
                )

                // Prevent a canceled request from updating the UI
                currentCoroutineContext().ensureActive()

                _windData.value = response
                _isLoading.value = false

            } catch (e: CancellationException) {
                // Never treat cancellation as a normal API error
                throw e

            } catch (e: Exception) {

                currentCoroutineContext().ensureActive()

                _error.value = e.localizedMessage
                    ?: "Unable to fetch wind data"

                _isLoading.value = false
            }
        }
    }
}
