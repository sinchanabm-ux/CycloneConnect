package com.example.cycloneconnect.data.sos

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.cycloneconnect.domain.sos.SosSyncEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class SosSyncWorker(appContext: Context, params: WorkerParameters) :
    CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val dao = SosDatabase.getInstance(applicationContext).sosRequestDao()
        val client = SosBackendClient()
        val engine = SosSyncEngine(
            pending = dao::getPendingRequests,
            submit = { client.submit(it) },
            markSent = dao::markReceivedByBackend
        )
        try {
            if (engine.sync()) Result.success() else Result.retry()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("CycloneSOSUpload", "Sync failed: ${e.javaClass.simpleName}")
            Result.retry()
        }
    }
}
