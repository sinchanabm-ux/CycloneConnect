package com.example.cycloneconnect.data.assistance

import kotlinx.coroutines.flow.Flow

class AssistanceRequestRepository(
    private val dao: AssistanceRequestDao
) {
    suspend fun save(request: AssistanceRequest): Long = dao.insert(request)

    fun observeRequests(): Flow<List<AssistanceRequest>> = dao.observeAll()

    fun observeRequestCount(): Flow<Int> = dao.observeCount()
}
