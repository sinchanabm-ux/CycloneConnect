package com.example.cycloneconnect.data.map

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale
import kotlin.math.abs

data class PointWeather(
    val lat: Double,
    val lon: Double,
    val windKmh: Double,
    val windDir: Double,
    val gustKmh: Double,
    val rainMm: Double,
    val tempC: Double,
    val humidity: Double,
    val pressureHpa: Double
)

class WeatherSnapshot(val savedAtMillis: Long, private val locations: JSONArray) {

    // Values for the saved forecast hour closest to now. Empty once the forecast has run out.
    fun now(nowMillis: Long = System.currentTimeMillis()): List<PointWeather> =
        (0 until locations.length()).mapNotNull { i ->
            val item = locations.getJSONObject(i)
            val h = item.getJSONObject("hourly")
            val time = h.getJSONArray("time")
            val now = nowMillis / 1000
            val k = (0 until time.length()).minByOrNull { abs(time.getLong(it) - now) }
                ?: return@mapNotNull null
            if (abs(time.getLong(k) - now) > 3600) return@mapNotNull null
            fun v(name: String) = h.getJSONArray(name).optDouble(k, Double.NaN)
            val wind = v("wind_speed_10m")
            if (wind.isNaN()) return@mapNotNull null
            PointWeather(
                item.getDouble("latitude"), item.getDouble("longitude"),
                wind, v("wind_direction_10m"), v("wind_gusts_10m"), v("precipitation"),
                v("temperature_2m"), v("relative_humidity_2m"), v("pressure_msl")
            )
        }
}

// Downloads weather while online and keeps it in a file for offline use.
object MapWeatherStore {
    private const val FILE = "map_weather.json"
    private val client = OkHttpClient()

    // Every 2 degrees over the Indian coasts, Arabian Sea and Bay of Bengal.
    private val grid: List<Pair<Double, Double>> =
        (6..24 step 2).flatMap { lat ->
            (68..94 step 2).map { lon -> lat.toDouble() to lon.toDouble() }
        }

    private fun request(points: List<Pair<Double, Double>>): JSONArray {
        fun join(values: List<Double>) =
            values.joinToString(",") { String.format(Locale.US, "%.4f", it) }
        val url = "https://api.open-meteo.com/v1/forecast" +
            "?latitude=${join(points.map { it.first })}" +
            "&longitude=${join(points.map { it.second })}" +
            "&hourly=wind_speed_10m,wind_direction_10m,wind_gusts_10m,precipitation," +
            "temperature_2m,relative_humidity_2m,pressure_msl" +
            "&forecast_days=3&timeformat=unixtime"
        return client.newCall(Request.Builder().url(url).build()).execute().use { response ->
            check(response.isSuccessful) { "Weather request failed: ${response.code}" }
            val text = response.body!!.string().trim()
            // One location returns an object, several return an array.
            if (text.startsWith("[")) JSONArray(text) else JSONArray().put(JSONObject(text))
        }
    }

    suspend fun load(context: Context): WeatherSnapshot? = withContext(Dispatchers.IO) {
        runCatching {
            val saved = JSONObject(File(context.filesDir, FILE).readText())
            WeatherSnapshot(saved.getLong("savedAt"), saved.getJSONArray("locations"))
        }.getOrNull()
    }

    // The user's position is added to the grid so that it is saved exactly.
    suspend fun refresh(context: Context, user: Pair<Double, Double>?): WeatherSnapshot? =
        withContext(Dispatchers.IO) {
            runCatching {
                val locations = request(listOfNotNull(user) + grid)
                val savedAt = System.currentTimeMillis()
                File(context.filesDir, FILE).writeText(
                    JSONObject().put("savedAt", savedAt).put("locations", locations).toString()
                )
                WeatherSnapshot(savedAt, locations)
            }.getOrNull()
        }

    suspend fun fetchPoint(lat: Double, lon: Double): PointWeather? = withContext(Dispatchers.IO) {
        runCatching {
            WeatherSnapshot(System.currentTimeMillis(), request(listOf(lat to lon)))
                .now().firstOrNull()
        }.getOrNull()
    }
}
