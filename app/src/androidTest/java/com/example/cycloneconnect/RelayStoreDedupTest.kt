package com.example.cycloneconnect

import androidx.test.platform.app.InstrumentationRegistry
import com.example.cycloneconnect.data.ble.RelayStore
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class RelayStoreDedupTest {
    @Test fun sameBleFrameIsAcceptedOnce() {
        val store = RelayStore(InstrumentationRegistry.getInstrumentation().targetContext)
        val id = UUID.randomUUID().toString().take(8)
        val frame = "R|$id|3|test sos"
        assertEquals("test sos", store.receive(frame))
        assertNull(store.receive(frame))
        store.dismiss(id)
    }
}
