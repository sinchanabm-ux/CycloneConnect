package com.example.cycloneconnect.data.cyclone

// DEMO DATA ONLY. Not a real storm.
// The map (and later the 3h/6h/9h KPI cards) read from here.
// When the FastAPI backend exists, replace this object with a repository
// that returns the same list from the server.
data class StormPoint(
    val label: String,
    val hoursAhead: Int,
    val lat: Double,
    val lon: Double
)

object DemoStormTrack {
    val points = listOf(
        StormPoint("DEMO storm - now", 0, 12.5, 86.5),
        StormPoint("DEMO storm - +3h", 3, 13.1, 85.6),
        StormPoint("DEMO storm - +6h", 6, 13.8, 84.7),
        StormPoint("DEMO storm - +9h", 9, 14.6, 83.8)
    )
}