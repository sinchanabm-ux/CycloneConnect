package com.example.cycloneconnect.data.weather

import android.content.Context
import kotlinx.coroutines.CancellationException

data class WeatherFetchResult(
    val response: WindResponse,
    val savedAtMillis: Long,
    val isLive: Boolean
)

class WeatherRepository(
    context: Context,
    private val apiService: WeatherApiService =
        WeatherApiClient.apiService
) {

    private val weatherCache =
        WeatherCacheDataStore(context.applicationContext)

    suspend fun getCurrentWind(
        latitude: Double,
        longitude: Double,
        isOnline: Boolean = true
    ): WeatherFetchResult {

        if (!isOnline) {
            val cached = try {
                weatherCache.getCachedWind(latitude, longitude)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { null }

            return cached?.let {
                WeatherFetchResult(it.response, it.savedAtMillis, isLive = false)
            } ?: throw IllegalStateException(
                "You're offline and no saved weather exists for this location."
            )
        }

        try {
            val response = apiService.getCurrentWind(
                latitude = latitude,
                longitude = longitude
            )

            val savedAt = System.currentTimeMillis()

            // Save the successful response.
            try {
                weatherCache.saveWind(
                    response = response,
                    latitude = latitude,
                    longitude = longitude
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Keep the live response even if caching fails.
            }

            return WeatherFetchResult(
                response = response,
                savedAtMillis = savedAt,
                isLive = true
            )

        } catch (e: CancellationException) {
            throw e

        } catch (networkException: Exception) {

            // Try the locally saved response.
            val cachedSnapshot = try {
                weatherCache.getCachedWind(
                    latitude = latitude,
                    longitude = longitude
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }

            if (cachedSnapshot != null) {
                return WeatherFetchResult(
                    response = cachedSnapshot.response,
                    savedAtMillis = cachedSnapshot.savedAtMillis,
                    isLive = false
                )
            }

            throw networkException
        }
    }
}
