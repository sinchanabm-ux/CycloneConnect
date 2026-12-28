package com.example.cycloneconnect

import com.example.cycloneconnect.data.sos.SosBackendClient.Receipt
import com.example.cycloneconnect.data.sos.SosRequest
import com.example.cycloneconnect.domain.sos.SosSyncEngine
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

class SosSyncEngineTest {
    private val queue = mutableListOf(
        SosRequest(id = 1, message = "a", status = "QUEUED_OFFLINE"),
        SosRequest(id = 2, message = "b", status = "QUEUED_OFFLINE")
    )
    private var online = false
    private var failing = emptySet<Long>()
    private val server = mutableSetOf<String>()

    private val engine = SosSyncEngine(
        pending = { queue.toList() },
        submit = {
            if (!online || it.id in failing) throw IOException("offline")
            server += it.requestUuid
            Receipt("r-${it.id}", 1L)
        },
        markSent = { id, _, _ -> if (queue.removeIf { it.id == id }) 1 else 0 }
    )

    @Test fun offlineKeepsQueueThenSyncsOnReconnect() = runBlocking {
        assertFalse(engine.sync())
        assertEquals(2, queue.size)
        online = true
        assertTrue(engine.sync())
        assertTrue(queue.isEmpty())
        assertEquals(2, server.size)
    }

    @Test fun oneFailureDoesNotBlockOthers() = runBlocking {
        online = true
        failing = setOf(1L)
        assertFalse(engine.sync())
        assertEquals(listOf(1L), queue.map { it.id })
    }
}
