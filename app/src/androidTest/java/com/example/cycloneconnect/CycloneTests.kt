package com.example.cycloneconnect

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.cycloneconnect.data.ble.RelayStore
import com.example.cycloneconnect.ui.components.SachetAlertsCard
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CycloneTests {
    @get:Rule val compose = createComposeRule()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Before fun clear() {
        context.getSharedPreferences("sos_relay", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test fun duplicateIsIgnored() {
        val relay = RelayStore(context)
        assertEquals("help", relay.receive("R|aaaaaaaa|3|help"))
        assertNull(relay.receive("R|aaaaaaaa|3|help"))
        assertEquals(listOf("R|aaaaaaaa|2|help"), relay.outgoing())
    }

    @Test fun lastHopIsNotForwarded() {
        val relay = RelayStore(context)
        relay.receive("R|bbbbbbbb|0|help")
        assertTrue(relay.outgoing().isEmpty())
    }

    @Test fun ownMessageEchoIsIgnored() {
        val relay = RelayStore(context)
        assertNull(relay.receive(relay.queueOwn("trapped")))
    }

    @Test fun alertsCardShows() {
        compose.setContent { SachetAlertsCard() }
        compose.onNodeWithText("Official alerts", substring = true).assertIsDisplayed()
    }
}