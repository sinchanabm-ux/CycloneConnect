package com.example.cycloneconnect.domain.sos

import com.example.cycloneconnect.data.sos.SosBackendClient.Receipt
import com.example.cycloneconnect.data.sos.SosRequest
import kotlinx.coroutines.CancellationException

/** Upload rules, free of Android classes so they can be tested on the JVM. */
class SosSyncEngine(
    private val pending: suspend () -> List<SosRequest>,
    private val submit: suspend (SosRequest) -> Receipt,
    private val markSent: suspend (id: Long, receiptId: String, receivedAt: Long) -> Int
) {
    /** Tries every pending SOS. False means at least one must be retried. */
    suspend fun sync(): Boolean {
        var allSent = true
        for (request in pending()) {
            try {
                val receipt = submit(request)
                if (markSent(request.id, receipt.receiptId, receipt.receivedAt) != 1) allSent = false
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                allSent = false // stays pending; don't block the ones behind it
            }
        }
        return allSent
    }
}
