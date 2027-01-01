package com.example.cycloneconnect.data.sync

import android.content.Context
import androidx.work.*
import com.example.cycloneconnect.data.assistance.AssistanceRequestDatabase
import com.example.cycloneconnect.data.volunteer.VolunteerRegistrationDatabase
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source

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
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return@withContext Result.success()
        try {
            val volunteers = VolunteerRegistrationDatabase.getInstance(applicationContext).volunteerRegistrationDao()
            volunteers.observeForOwner(uid).first()
                .filter { it.status == "SAVED_LOCALLY" && it.consentToContact }.forEach {
                    upload("volunteers", "${uid}_${it.createdAtMillis}-${it.id}", mapOf(
                        "ownerUid" to uid, "name" to it.fullName, "phone" to it.phoneNumber,
                        "location" to "${it.cityDistrict}, ${it.state}",
                        "skills" to "${it.interests} ${it.additionalSkills}",
                        "availability" to it.preferredDate,
                        "createdAt" to it.createdAtMillis, "status" to "Pending"))
                    volunteers.updateStatus(it.id, uid, "SYNCED")
                }

            val requests = AssistanceRequestDatabase.getInstance(applicationContext).assistanceRequestDao()
            requests.observeForOwner(uid).first()
                .filter { it.status == "SAVED_LOCALLY" && it.canBeContacted }.forEach {
                    upload("assistance", "${uid}_${it.createdAt}-${it.id}", mapOf(
                        "ownerUid" to uid, "name" to it.fullName, "phone" to it.phoneNumber,
                        "location" to it.location, "category" to it.assistanceType,
                        "priority" to it.priority, "description" to it.additionalDetails,
                        "createdAt" to it.createdAt, "status" to "Pending"))
                    requests.updateStatus(it.id, uid, "SYNCED")
                }
            Result.success()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.e("RescueSync", "Upload failed", e)
            Result.retry()
        }
    }

    // Skips documents that already exist, so an admin's status is never overwritten.
    private suspend fun upload(collection: String, id: String, data: Map<String, Any>) {
        val doc = FirebaseFirestore.getInstance().collection(collection).document(id)
        if (!doc.get(Source.SERVER).await().exists()) doc.set(data).await()
    }
}