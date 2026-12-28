package com.example.cycloneconnect

import androidx.test.platform.app.InstrumentationRegistry
import com.example.cycloneconnect.data.location.CoastalCities
import com.example.cycloneconnect.data.location.CoastalCity
import com.example.cycloneconnect.data.weather.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

class WeatherLocationTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private var online = true
    private var calls = 0

    private val api = object : WeatherApiService {
        override suspend fun getCurrentWind(
            latitude: Double, longitude: Double, current: String,
            hourly: String, forecastDays: Int, timezone: String
        ): WindResponse {
            calls++
            if (!online) throw IOException("no network")
            return WindResponse(latitude, longitude, CurrentWind("2026-12-28T10:00", 12.5, 90.0))
        }
    }
    private val repo = WeatherRepository(context, api)

    @Test fun liveResponseIsMarkedLive() = runBlocking<Unit> {
        val result = repo.getCurrentWind(-50.0, -50.0)
        assertTrue(result.isLive)
        assertEquals(12.5, result.response.current.windSpeed, 0.0)
    }

    @Test fun failedRequestFallsBackToCache() = runBlocking<Unit> {
        repo.getCurrentWind(-52.0, -52.0)
        online = false
        assertFalse(repo.getCurrentWind(-52.0, -52.0).isLive)
    }

    @Test fun offlineUsesCacheWithoutCallingApi() = runBlocking<Unit> {
        repo.getCurrentWind(-54.0, -54.0)
        val result = repo.getCurrentWind(-54.0, -54.0, isOnline = false)
        assertFalse(result.isLive)
        assertEquals(1, calls)
    }

    @Test fun offlineWithoutCacheFails() = runBlocking<Unit> {
        val result = runCatching { repo.getCurrentWind(-70.0, -70.0, isOnline = false) }
        assertTrue(result.exceptionOrNull() is IllegalStateException)
    }

    @Test fun networkErrorWithoutCacheIsReported() = runBlocking<Unit> {
        online = false
        val result = runCatching { repo.getCurrentWind(-72.0, -72.0) }
        assertTrue(result.exceptionOrNull() is IOException)
    }

    @Test fun nearestAndExactPlaceLookup() {
        val cities = listOf(
            CoastalCity("Chennai", "Tamil Nadu", 13.08, 80.27),
            CoastalCity("Mumbai", "Maharashtra", 19.07, 72.88)
        )
        assertEquals("Chennai", CoastalCities.nearest(cities, 12.9, 80.1)?.first?.name)
        assertEquals("Mumbai", CoastalCities.find(cities, " mumbai, maharashtra ")?.name)
        assertNull(CoastalCities.find(cities, "Delhi"))
    }
}