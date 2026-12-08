
package com.example.cycloneconnect.data.weather

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException
import kotlin.math.abs

// Dedicated persistent storage for weather cache.
private val Context.weatherCacheDataStore by preferencesDataStore(
    name = "cycloneconnect_weather_cache"
)

// Represents one saved weather snapshot.
@Serializable
data class CachedWindSnapshot(
    val response: WindResponse,
    val requestedLatitude: Double,
    val requestedLongitude: Double,
    val savedAtMillis: Long
)

class WeatherCacheDataStore(context: Context) {

    private val dataStore: DataStore<Preferences> =
        context.applicationContext.weatherCacheDataStore

    private val json = Json {
        ignoreUnknownKeys = true
    }

    companion object {
        private val CACHED_WIND =
            stringPreferencesKey("cached_wind_snapshot")
    }

    /**
     * Saves the latest successfully retrieved weather response.
     */
    suspend fun saveWind(
        response: WindResponse,
        latitude: Double,
        longitude: Double
    ) {
        val snapshot = CachedWindSnapshot(
            response = response,
            requestedLatitude = latitude,
            requestedLongitude = longitude,
            savedAtMillis = System.currentTimeMillis()
        )

        val serializedSnapshot = json.encodeToString(snapshot)

        dataStore.edit { preferences ->
            preferences[CACHED_WIND] = serializedSnapshot
        }
    }

    /**
     * Retrieves saved weather data.
     *
     * Returns null if there is no saved data or if the
     * saved location does not match the requested location.
     */
    suspend fun getCachedWind(
        latitude: Double,
        longitude: Double
    ): CachedWindSnapshot? {

        val preferences = dataStore.data
            .catch { exception ->
                if (exception is IOException) {
                    emit(emptyPreferences())
                } else {
                    throw exception
                }
            }
            .first()

        val savedJson = preferences[CACHED_WIND]
            ?: return null

        val snapshot = try {
            json.decodeFromString<CachedWindSnapshot>(
                savedJson
            )
        } catch (e: Exception) {
            return null
        }

        // Prevent displaying weather from a different location.
        val sameLocation =
            abs(snapshot.requestedLatitude - latitude) <= 0.05 &&
                    abs(snapshot.requestedLongitude - longitude) <= 0.05

        return if (sameLocation) snapshot else null
    }
}
