package com.example.cycloneconnect.data.ble

/** Puts a GATT long write (a message split because of a small MTU) back together. */
internal class LongWriteBuffer(private val maxBytes: Int = 512) {
    private var bytes = ByteArray(0)

    /** False if the piece is out of order or too large. Offset 0 starts again. */
    fun add(offset: Int, piece: ByteArray): Boolean {
        if (offset == 0) bytes = ByteArray(0)
        if (offset != bytes.size || offset + piece.size > maxBytes) return false
        bytes += piece
        return true
    }

    /** Returns what was collected and empties the buffer. */
    fun take(): ByteArray = bytes.also { bytes = ByteArray(0) }
}
