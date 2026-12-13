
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

    private val json = Json { ignoreUnknownKeys = true }

    companion object {
        private val CACHED_WIND = stringPreferencesKey("cached_wind_snapshots")
        private const val MAX_SNAPSHOTS = 8
        private const val SAME_LOCATION_DEGREES = 0.05
    }

    private fun isSameLocation(s: CachedWindSnapshot, lat: Double, lon: Double) =
        abs(s.requestedLatitude - lat) <= SAME_LOCATION_DEGREES &&
                abs(s.requestedLongitude - lon) <= SAME_LOCATION_DEGREES

    private fun decode(raw: String?): List<CachedWindSnapshot> {
        if (raw == null) return emptyList()
        return try { json.decodeFromString<List<CachedWindSnapshot>>(raw) }
        catch (_: Exception) { emptyList() }
    }

    suspend fun saveWind(response: WindResponse, latitude: Double, longitude: Double) {
        val snapshot = CachedWindSnapshot(response, latitude, longitude, System.currentTimeMillis())
        dataStore.edit { prefs ->
            val others = decode(prefs[CACHED_WIND])
                .filterNot { isSameLocation(it, latitude, longitude) }
            prefs[CACHED_WIND] = json.encodeToString((listOf(snapshot) + others).take(MAX_SNAPSHOTS))
        }
    }

    suspend fun getCachedWind(latitude: Double, longitude: Double): CachedWindSnapshot? {
        val prefs = dataStore.data
            .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
            .first()
        return decode(prefs[CACHED_WIND]).firstOrNull { isSameLocation(it, latitude, longitude) }
    }
}