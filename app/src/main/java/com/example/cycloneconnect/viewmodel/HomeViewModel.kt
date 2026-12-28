package com.example.cycloneconnect.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.cycloneconnect.data.location.CoastalCities
import com.example.cycloneconnect.data.location.GpsFix
import com.example.cycloneconnect.data.location.getCurrentFix
import com.example.cycloneconnect.data.location.getPlaceName
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Locale

sealed interface LocationUiState {
    data object Loading : LocationUiState
    data object Denied : LocationUiState
    data object Unavailable : LocationUiState
    data object Disabled : LocationUiState

    data class Found(
        val placeName: String?,
        val coords: String,
        val coastLabel: String?,
        val distanceKm: Float?
    ) : LocationUiState
}

class HomeViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val _locationState =
        MutableStateFlow<LocationUiState>(LocationUiState.Loading)

    val locationState: StateFlow<LocationUiState> =
        _locationState.asStateFlow()

    private val _isViewingSearchedLocation =
        MutableStateFlow(false)

    val isViewingSearchedLocation: StateFlow<Boolean> =
        _isViewingSearchedLocation.asStateFlow()

    private val _selectedCoordinates =
        MutableStateFlow<GpsFix?>(null)

    val selectedCoordinates: StateFlow<GpsFix?> =
        _selectedCoordinates.asStateFlow()

    private var locationJob: Job? = null

    // Ensures the initial location check runs only once
    // during this HomeViewModel's lifetime.
    private var hasStartedInitialLocationCheck = false

    fun shouldRunInitialLocationCheck(): Boolean {
        if (hasStartedInitialLocationCheck) {
            return false
        }

        hasStartedInitialLocationCheck = true
        return true
    }

    private var isPreloaded = false

    /** Starts the first location lookup while the splash is still showing. */
    fun preloadLocation() {
        if (!shouldRunInitialLocationCheck()) return
        isPreloaded = true
        refreshLocation()
    }

    /** True once after a preload, so Home does not restart that lookup. */
    fun consumePreload(): Boolean = isPreloaded.also { isPreloaded = false }

    /**
     * Disables automatic device-location usage.
     * Manual city searches remain available.
     */
    fun disableDeviceLocation() {
        locationJob?.cancel()
        locationJob = null

        // Do not clear a manually searched city.
        if (_isViewingSearchedLocation.value) return

        _selectedCoordinates.value = null
        _locationState.value = LocationUiState.Disabled
    }

    /**
     * Retrieves the user's current GPS location.
     */
    fun refreshLocation() {

        locationJob?.cancel()

        locationJob = viewModelScope.launch {

            _locationState.value = LocationUiState.Loading
            _isViewingSearchedLocation.value = false
            _selectedCoordinates.value = null

            try {
                val context = getApplication<Application>()

                val fix = getCurrentFix(context)

                if (fix == null) {
                    _locationState.value = LocationUiState.Unavailable
                    return@launch
                }

                val nearest = try {
                    CoastalCities.nearest(
                        CoastalCities.load(context),
                        fix.lat,
                        fix.lon
                    )
                } catch (_: Exception) {
                    null
                }

                val placeName = getPlaceName(
                    context,
                    fix.lat,
                    fix.lon
                )

                _selectedCoordinates.value = fix

                _locationState.value = LocationUiState.Found(
                    placeName = placeName,
                    coords = String.format(
                        Locale.US,
                        "%.4f, %.4f",
                        fix.lat,
                        fix.lon
                    ),
                    coastLabel = nearest?.first?.label,
                    distanceKm = nearest?.second
                )

            } catch (e: CancellationException) {
                throw e

            } catch (_: Exception) {
                _locationState.value = LocationUiState.Unavailable
            }
        }
    }

    /**
     * Called when the user denies location permission.
     */
    fun onPermissionDenied() {
        locationJob?.cancel()
        _locationState.value = LocationUiState.Denied
    }

    /**
     * Updates the dashboard when the user selects another city.
     */
    fun selectLocation(
        name: String,
        latitude: Double,
        longitude: Double
    ) {

        locationJob?.cancel()

        val context = getApplication<Application>()

        val nearest = try {
            CoastalCities.nearest(
                CoastalCities.load(context),
                latitude,
                longitude
            )
        } catch (_: Exception) {
            null
        }

        _selectedCoordinates.value = GpsFix(
            latitude,
            longitude
        )

        _locationState.value = LocationUiState.Found(
            placeName = name,
            coords = String.format(
                Locale.US,
                "%.4f, %.4f",
                latitude,
                longitude
            ),
            coastLabel = nearest?.first?.label,
            distanceKm = nearest?.second
        )

        _isViewingSearchedLocation.value = true
    }
}