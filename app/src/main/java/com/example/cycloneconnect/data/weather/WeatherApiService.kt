package com.example.cycloneconnect.data.weather

import retrofit2.http.GET
import retrofit2.http.Query

interface WeatherApiService {

    @GET("v1/forecast")
    suspend fun getCurrentWind(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("current") current: String =
            "wind_speed_10m,wind_direction_10m",
        @Query("timezone") timezone: String = "Asia/Kolkata"
    ): WindResponse
}