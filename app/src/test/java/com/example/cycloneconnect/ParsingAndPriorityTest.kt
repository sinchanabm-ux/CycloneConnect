package com.example.cycloneconnect

import com.example.cycloneconnect.cyclone.intensityCategory
import com.example.cycloneconnect.data.ble.SosText
import com.example.cycloneconnect.data.forecast.ForecastBackendClient
import com.example.cycloneconnect.data.sos.PriorityMapping
import org.junit.Assert.*
import org.junit.Test

class ParsingAndPriorityTest {
    private val labels = mapOf(0 to "Low", 1 to "High", 2 to "Critical")

    @Test fun highestLogitWins() {
        assertEquals("Critical", PriorityMapping.label(floatArrayOf(0.1f, 0.2f, 0.9f), labels))
        assertThrows(IllegalStateException::class.java) { PriorityMapping.label(floatArrayOf(0f), emptyMap()) }
    }

    @Test fun unknownTokenThreshold() {
        assertFalse(PriorityMapping.mostlyUnknown(listOf(100, 5), 100))
        assertTrue(PriorityMapping.mostlyUnknown(listOf(100, 100, 5), 100))
        assertFalse(PriorityMapping.mostlyUnknown(emptyList(), 100))
    }

    @Test fun sosTextRoundTrip() {
        val sos = SosText("Critical", "roof", "12.9,77.5")
        assertEquals(sos, SosText.parse(sos.compose()))
    }

    @Test fun forecastParsing() {
        val body = """{"sid":"A","timestamp":"t","h3":40,"h6":45.5,"h9":50}"""
        assertEquals(45.5, ForecastBackendClient.parse(200, body).h6, 0.0)
        assertThrows(IllegalStateException::class.java) { ForecastBackendClient.parse(500, "no") }
        assertThrows(org.json.JSONException::class.java) { ForecastBackendClient.parse(200, "{}") }
    }

    @Test fun imdBoundaries() {
        assertEquals("Deep Depression (DD)", intensityCategory(33.9f))
        assertEquals("Cyclonic Storm (CS)", intensityCategory(34f))
        assertEquals("Unavailable", intensityCategory(Float.NaN))
    }
}
