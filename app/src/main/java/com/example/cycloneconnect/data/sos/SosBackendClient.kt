package com.example.cycloneconnect.data.sos

import com.example.cycloneconnect.BuildConfig
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

/**
 * Sends SOS records to the demo backend.
 * A server receipt does not mean emergency services have been dispatched.
 */
class SosBackendClient {

    companion object {
        private val BASE_URL = BuildConfig.SOS_BACKEND_BASE_URL.trimEnd('/')
    }

    data class Receipt(
        val receiptId: String,
        val receivedAt: Long
    )

    fun submit(request: SosRequest): Receipt {
        val endpoint = BASE_URL + "/api/v1/sos"

        val connection =
            (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 5_000
                readTimeout = 8_000
                doOutput = true

                setRequestProperty(
                    "Content-Type",
                    "application/json; charset=utf-8"
                )
                setRequestProperty("Accept", "application/json")
            }

        try {
            val body = JSONObject().apply {
                put("request_id", request.requestUuid)
                put("message", request.message.trim().ifEmpty { "Emergency assistance requested." })
                put("priority", request.predictedPriority ?: "Unclassified")
                put("latitude", request.latitude ?: JSONObject.NULL)
                put("longitude", request.longitude ?: JSONObject.NULL)
                put("created_at", request.createdAt)
            }.toString()

            connection.outputStream.use { output ->
                output.write(body.toByteArray(Charsets.UTF_8))
            }

            val responseCode = connection.responseCode

            val responseStream =
                if (responseCode in 200..299) {
                    connection.inputStream
                } else {
                    connection.errorStream
                }

            val responseText = responseStream?.use { input ->
                BufferedReader(
                    InputStreamReader(input, Charsets.UTF_8)
                ).readText()
            }.orEmpty()

            if (responseCode !in 200..299) {
                throw IllegalStateException(
                    "Backend returned HTTP $responseCode: " +
                            responseText.take(180)
                )
            }

            val response = JSONObject(responseText)

            return Receipt(
                receiptId = response.getString("receipt_id"),
                receivedAt = response.getLong("received_at")
            )
        } finally {
            connection.disconnect()
        }
    }
}