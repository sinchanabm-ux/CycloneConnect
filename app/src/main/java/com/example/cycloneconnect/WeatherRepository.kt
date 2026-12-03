package com.example.cycloneconnect

class WeatherRepository(
    private val apiService: WeatherApiService =
        WeatherApiClient.apiService
) {

    suspend fun getCurrentWind(
        latitude: Double,
        longitude: Double
    ): WindResponse {
        return apiService.getCurrentWind(
            latitude = latitude,
            longitude = longitude
        )
    }
}