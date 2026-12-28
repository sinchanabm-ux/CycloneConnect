package com.example.cycloneconnect.data.ble

import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.Executors

private class MemoryStore : KeyValueStore {
    private val map = mutableMapOf<String, String>()
    override fun all() = map.toMap()
    override fun update(put: Map<String, String>, remove: Collection<String>) {
        remove.forEach { map.remove(it) }
        map.putAll(put)
    }
}

class RelayStoreTest {
    private var now = 1_000_000_000L
    private val disks = List(4) { MemoryStore() }
    private fun open() = RelayStore(disks[0], disks[1], disks[2], disks[3]) { now }
    private val store = open()
    private val sos = "R|0000abcd|3|[R] trapped"
    private val hour = RelayStore.FORWARD_MS

    @Test fun rebroadcastStormIsAcceptedOnce() {
        val pool = Executors.newFixedThreadPool(8)
        val results = pool.invokeAll(List(200) { i ->
            java.util.concurrent.Callable { store.take("R|0000abcd|${i % 4}|[R] trapped") }
        }).map { it.get() }
        pool.shutdown()
        assertEquals(1, results.count { it != null })
        assertEquals(1, store.inbox.value.size)
    }

    @Test fun duplicateStaysKnownAfterRestartAndDismiss() {
        assertNotNull(store.take(sos))
        store.dismiss("0000abcd")
        now += 2 * hour
        assertNull(open().take(sos))
    }

    // Documents the limit of replay protection: ids are forgotten after about 25 hours.
    @Test fun replayIsAcceptedOnceTheIdIsForgotten() {
        store.take(sos)
        now += 26 * hour
        store.take("R|11111111|3|other") // any save drops stale ids
        assertNotNull(store.take(sos))
    }

    @Test fun hopCountFromPeerIsCapped() {
        store.take("R|0000abcd|9|x")
        assertEquals("R|0000abcd|2|x", store.outgoing().single())
    }

    @Test fun clockMovedBackDoesNotExtendForwarding() {
        store.take(sos)
        now -= 24 * hour
        assertEquals(1, store.pending().size)
        now += hour + 1
        assertTrue(store.pending().isEmpty())
    }

    @Test fun clockMovedForwardExpiresForwarding() {
        store.take(sos)
        now += hour + 1
        assertTrue(store.pending().isEmpty())
    }

    @Test fun urgentMessagesGoFirst() {
        store.take("R|00000001|3|[G] low")
        store.take("R|00000002|3|[Y] high")
        store.take("R|00000003|3|[R] critical")
        assertEquals(listOf("00000003", "00000002", "00000001"), store.pending().map { it.id })
    }

    @Test fun malformedFramesAreIgnored() {
        listOf("", "R|xyz|3|a", "R|0000abcd|33|a", "Q|0000abcd|3|a").forEach { assertNull(store.take(it)) }
    }
}
