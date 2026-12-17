package com.example.cycloneconnect.data.sos

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

class SosSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val tag = "CycloneSOSUpload"

        return try {
            val dao = SosDatabase.getInstance(applicationContext).sosRequestDao()
            val client = SosBackendClient()
            val pending = dao.getPendingRequests()

            Log.i(tag, "Upload worker started. Pending SOS requests: ${pending.size}")

            for (request in pending) {
                try {
                    Log.i(tag, "Uploading request ID: ${request.requestUuid}")

                    val receipt = client.submit(request)

                    val updated = dao.markReceivedByBackend(
                        request.id,
                        receipt.receiptId,
                        receipt.receivedAt
                    )

                    if (updated != 1) {
                        Log.e(tag, "Server acknowledged SOS, but local status update affected $updated rows.")
                        return Result.retry()
                    }

                    Log.i(tag, "SOS acknowledged. Receipt: ${receipt.receiptId}")

                } catch (e: Exception) {
                    Log.e(tag, "SOS upload failed: ${e.message}", e)
                    return Result.retry()
                }
            }

            Log.i(tag, "SOS upload worker completed.")
            Result.success()

        } catch (e: Exception) {
            Log.e(tag, "SOS worker failed: ${e.message}", e)
            Result.retry()
        }
    }
}