package com.example.cycloneconnect.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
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
import kotlin.math.abs

class WindViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val repository = WeatherRepository(
        application.applicationContext
    )

    private val _windData = MutableStateFlow<WindResponse?>(null)
    val windData: StateFlow<WindResponse?> = _windData

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    // True = fresh API data.
    // False = saved offline data.
    // Null = no data loaded yet.
    private val _isLiveData = MutableStateFlow<Boolean?>(null)
    val isLiveData: StateFlow<Boolean?> = _isLiveData

    // Timestamp of the last successful API retrieval.
    private val _lastUpdatedMillis = MutableStateFlow<Long?>(null)
    val lastUpdatedMillis: StateFlow<Long?> = _lastUpdatedMillis

    private var fetchJob: Job? = null

    private var loadedLatitude: Double? = null
    private var loadedLongitude: Double? = null

    // Tracks the last automatic weather-fetch request.
    private var lastAutomaticLatitude: Double? = null
    private var lastAutomaticLongitude: Double? = null
    private var lastAutomaticOnlineState: Boolean? = null

    /**
     * Fetches automatically only when the location or connectivity changes.
     * Returning to Home with the same values will not trigger another request.
     */
    fun fetchWindIfNeeded(
        latitude: Double,
        longitude: Double,
        isOnline: Boolean
    ) {
        val alreadyRequested =
            lastAutomaticLatitude == latitude &&
                    lastAutomaticLongitude == longitude &&
                    lastAutomaticOnlineState == isOnline

        if (alreadyRequested) return

        lastAutomaticLatitude = latitude
        lastAutomaticLongitude = longitude
        lastAutomaticOnlineState = isOnline

        // Forward the actual connectivity state to the repository.
        fetchWind(
            latitude = latitude,
            longitude = longitude,
            isOnline = isOnline
        )
    }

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

    fun fetchWind(latitude: Double, longitude: Double, isOnline: Boolean = true) {
        fetchJob?.cancel()

        val movedToNewLocation =
            loadedLatitude == null ||
                    abs((loadedLatitude ?: 0.0) - latitude) > 0.05 ||
                    abs((loadedLongitude ?: 0.0) - longitude) > 0.05

        if (movedToNewLocation) {
            _windData.value = null
            _isLiveData.value = null
            _lastUpdatedMillis.value = null
        }

        fetchJob = viewModelScope.launch {

            _isLoading.value = true
            _error.value = null

            try {
                val result = repository.getCurrentWind(
                    latitude = latitude,
                    longitude = longitude,
                    isOnline = isOnline
                )

                currentCoroutineContext().ensureActive()

                loadedLatitude = latitude
                loadedLongitude = longitude

                _windData.value = result.response
                _isLiveData.value = result.isLive
                _lastUpdatedMillis.value = result.savedAtMillis

                _isLoading.value = false

            } catch (e: CancellationException) {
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
