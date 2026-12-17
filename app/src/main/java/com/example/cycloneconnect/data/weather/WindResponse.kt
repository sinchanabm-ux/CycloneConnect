package com.example.cycloneconnect.data.weather

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class WindResponse(
    val latitude: Double,
    val longitude: Double,

    @SerialName("current")
    val current: CurrentWind,

    // Nullable with a default, so snapshots cached before this change still decode.
    @SerialName("hourly")
    val hourly: HourlyWind? = null
)

@Serializable
data class HourlyWind(
    @SerialName("time")
    val time: List<String>,

    @SerialName("wind_speed_10m")
    val windSpeed: List<Double?>
)

data class HorizonForecast(
    val speedKmh: Double,
    val timeLabel: String   // e.g. "5 PM"
)

fun WindResponse.forecastAt(hoursAhead: Int): HorizonForecast? {
    val h = hourly ?: return null

    val currentHourKey = current.time.take(13) + ":00"
    var baseIndex = h.time.indexOfFirst { it >= currentHourKey }
    if (baseIndex < 0) return null

    val minutes = current.time.drop(14).take(2).toIntOrNull() ?: 0
    if (minutes >= 30) baseIndex += 1

    val index = baseIndex + hoursAhead
    val speed = h.windSpeed.getOrNull(index) ?: return null
    val stamp = h.time.getOrNull(index) ?: return null

    return HorizonForecast(speed, formatClock(stamp))
}

// Kept so any existing callers still compile.
fun WindResponse.forecastWindKmh(hoursAhead: Int): Double? =
    forecastAt(hoursAhead)?.speedKmh

private fun formatClock(iso: String): String {
    val hour24 = iso.drop(11).take(2).toIntOrNull() ?: return ""
    val suffix = if (hour24 < 12) "AM" else "PM"
    val hour12 = if (hour24 % 12 == 0) 12 else hour24 % 12
    return "$hour12 $suffix"
}

@Serializable
data class CurrentWind(
    @SerialName("time")
    val time: String,

    @SerialName("wind_speed_10m")
    val windSpeed: Double,

    @SerialName("wind_direction_10m")
    val windDirection: Double
)
