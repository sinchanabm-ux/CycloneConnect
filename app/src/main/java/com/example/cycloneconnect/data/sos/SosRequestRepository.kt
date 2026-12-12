package com.example.cycloneconnect.data.sos

import kotlinx.coroutines.flow.Flow

class SosRequestRepository(
    private val dao: SosRequestDao
) {
    suspend fun save(request: SosRequest): Long = dao.insert(request)

    fun observeRequests(): Flow<List<SosRequest>> = dao.observeAll()

    suspend fun updatePendingStatus(isOnline: Boolean) {
        dao.updatePendingStatus(
            if (isOnline) "AWAITING_BACKEND" else "QUEUED_OFFLINE"
        )
    }
}
