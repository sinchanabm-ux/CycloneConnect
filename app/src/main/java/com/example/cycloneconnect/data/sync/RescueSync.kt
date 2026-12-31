package com.example.cycloneconnect.data.sync

import android.content.Context
import androidx.work.*
import com.example.cycloneconnect.BuildConfig
import com.example.cycloneconnect.data.assistance.AssistanceRequestDatabase
import com.example.cycloneconnect.data.volunteer.VolunteerRegistrationDatabase
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object RescueSync {
    fun enqueue(context: Context) {
        val request = OneTimeWorkRequestBuilder<RescueSyncWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniqueWork("rescue_sync", ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }
}

class RescueSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        // Guest records stay on the device.
        val user = FirebaseAuth.getInstance().currentUser ?: return@withContext Result.success()
        try {
            val token = user.getIdToken(false).await().token ?: return@withContext Result.retry()

            val volunteers = VolunteerRegistrationDatabase.getInstance(applicationContext).volunteerRegistrationDao()
            volunteers.observeForOwner(user.uid).first().filter { it.status == "SAVED_LOCALLY" && it.consentToContact }.forEach {
                post("/api/v1/volunteers", token, JSONObject()
                    .put("client_id", "${it.createdAtMillis}-${it.id}")
                    .put("name", it.fullName).put("phone", it.phoneNumber)
                    .put("email", it.emailAddress).put("location", "${it.cityDistrict}, ${it.state}")
                    .put("skills", "${it.interests} ${it.additionalSkills}")
                    .put("availability", it.preferredDate))
                volunteers.updateStatus(it.id, user.uid, "SYNCED")
            }

            val requests = AssistanceRequestDatabase.getInstance(applicationContext).assistanceRequestDao()
            requests.observeForOwner(user.uid).first()
                .filter { it.status == "SAVED_LOCALLY" && it.canBeContacted }.forEach {
                    post("/api/v1/assistance", token, JSONObject()
                        .put("client_id", "${it.createdAt}-${it.id}")
                        .put("name", it.fullName).put("phone", it.phoneNumber)
                        .put("location", it.location).put("category", it.assistanceType)
                        .put("priority", it.priority).put("description", it.additionalDetails))
                    requests.updateStatus(it.id, user.uid, "SYNCED")
                }
            Result.success()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.retry()
        }
    }

    private fun post(path: String, token: String, body: JSONObject) {
        val c = URL(BuildConfig.SOS_BACKEND_BASE_URL.trimEnd('/') + path).openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"
            c.connectTimeout = 5_000
            c.readTimeout = 8_000
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            c.setRequestProperty("Authorization", "Bearer $token")
            c.outputStream.use { it.write(body.toString().toByteArray()) }
            check(c.responseCode in 200..299) { "HTTP ${c.responseCode}" }
        } finally {
            c.disconnect()
        }
    }
}
