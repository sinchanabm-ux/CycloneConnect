package com.example.cycloneconnect.data.sos

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

/** Retries queued SOS requests whenever Android reports a connected network. */
class SosSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val dao = SosDatabase.getInstance(applicationContext).sosRequestDao()
        val client = SosBackendClient()
        return try {
            for (request in dao.getPendingRequests()) {
                try {
                    val receipt = client.submit(request)
                    dao.markReceivedByBackend(request.id, receipt.receiptId, receipt.receivedAt)
                } catch (e: Exception) {
                    // Leave it pending; WorkManager will retry with backoff.
                    return Result.retry()
                }
            }
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }
}
