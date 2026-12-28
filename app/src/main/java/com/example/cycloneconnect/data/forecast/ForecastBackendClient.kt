package com.example.cycloneconnect.data.forecast

import com.example.cycloneconnect.BuildConfig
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
    private val BASE_URL = BuildConfig.SOS_BACKEND_BASE_URL.trimEnd('/')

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

            return parse(code, body)
        } finally {
            connection.disconnect()
        }
    }

    internal fun parse(code: Int, body: String): ForecastWindResponse {
        check(code in 200..299) { "Forecast backend HTTP $code: ${body.take(160)}" }
        val json = JSONObject(body)
        return ForecastWindResponse(
            sid = json.getString("sid"),
            timestamp = json.getString("timestamp"),
            h3 = json.getDouble("h3"),
            h6 = json.getDouble("h6"),
            h9 = json.getDouble("h9")
        )
    }
}
