package com.example.cycloneconnect.data.forecast

import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

data class ForecastWindResponse(
    val sid: String,
    val timestamp: String,
    val h3: Double,
    val h6: Double,
    val h9: Double
)

object ForecastBackendClient {
    private const val BASE_URL = "http://127.0.0.1:8000"

    fun fetch(): ForecastWindResponse {
        val connection = (URL("$BASE_URL/api/v1/forecast/wind").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 5_000
            readTimeout = 8_000
            setRequestProperty("Accept", "application/json")
        }

        try {
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.use { input ->
                BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText()
            }.orEmpty()

            if (code !in 200..299) {
                throw IllegalStateException("Forecast backend HTTP $code: ${body.take(160)}")
            }

            val json = JSONObject(body)
            return ForecastWindResponse(
                sid = json.getString("sid"),
                timestamp = json.getString("timestamp"),
                h3 = json.getDouble("h3"),
                h6 = json.getDouble("h6"),
                h9 = json.getDouble("h9")
            )
        } finally {
            connection.disconnect()
        }
    }
}
