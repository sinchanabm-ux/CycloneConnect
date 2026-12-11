package com.example.cycloneconnect.data.weather

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class WindResponse(
    val latitude: Double,
    val longitude: Double,

    @SerialName("current")
    val current: CurrentWind
)


@Serializable
data class CurrentWind(
    @SerialName("time")
    val time: String,

    @SerialName("wind_speed_10m")
    val windSpeed: Double,

    @SerialName("wind_direction_10m")
    val windDirection: Double
)
