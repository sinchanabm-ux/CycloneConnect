package com.example.cycloneconnect.data.ble

import org.junit.Assert.*
import org.junit.Test

class RelayTransportTest {
    private val message = "R|0000abcd|3|" + "x".repeat(175)

    @Test fun smallMtuPiecesReassembleAndOpen() {
        val sealed = RelayCrypto.seal(message)
        val buffer = LongWriteBuffer()
        var offset = 0
        sealed.toList().chunked(18).forEach { // MTU 23 leaves 18 bytes per prepared write
            assertTrue(buffer.add(offset, it.toByteArray()))
            offset += it.size
        }
        assertEquals(message, RelayCrypto.open(buffer.take()))
    }

    @Test fun gapsRepeatsAndOversizeAreRejected() {
        val buffer = LongWriteBuffer(maxBytes = 8)
        assertTrue(buffer.add(0, ByteArray(4)))
        assertFalse(buffer.add(6, ByteArray(1)))
        assertFalse(buffer.add(2, ByteArray(1)))
        assertFalse(buffer.add(4, ByteArray(5)))
    }

    @Test fun missingTailOrFlippedByteFailsAuthentication() {
        val sealed = RelayCrypto.seal(message)
        assertNull(RelayCrypto.open(sealed.copyOf(sealed.size - 1)))
        sealed[20] = (sealed[20].toInt() xor 1).toByte()
        assertNull(RelayCrypto.open(sealed))
    }

    @Test fun keyRotationOverlap() {
        val old = RelayCipher(mapOf(1.toByte() to "old"), 1)
        val both = RelayCipher(mapOf(1.toByte() to "old", 2.toByte() to "new"), 2)
        assertEquals("hi", both.open(old.seal("hi")))
        assertNull(old.open(both.seal("hi")))
    }
}
