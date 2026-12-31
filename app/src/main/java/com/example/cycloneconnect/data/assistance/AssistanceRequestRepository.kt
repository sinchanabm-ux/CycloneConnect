package com.example.cycloneconnect.data.assistance

import kotlinx.coroutines.flow.Flow

class AssistanceRequestRepository(
    private val dao: AssistanceRequestDao
) {
    suspend fun save(request: AssistanceRequest): Long = dao.insert(request)

    fun observeRequests(ownerUid: String?): Flow<List<AssistanceRequest>> =
        dao.observeForOwner(ownerUid)

    fun observeRequestCount(ownerUid: String?): Flow<Int> =
        dao.observeCountForOwner(ownerUid)

    suspend fun updateStatus(
        requestId: Long,
        ownerUid: String?,
        status: String
    ): Int = dao.updateStatus(requestId, ownerUid, status)

    suspend fun deleteRequest(requestId: Long, ownerUid: String?): Int =
        dao.deleteOwned(requestId, ownerUid)

    suspend fun deleteAllForAccount(ownerUid: String): Int =
        dao.deleteAllForOwner(ownerUid)
}
