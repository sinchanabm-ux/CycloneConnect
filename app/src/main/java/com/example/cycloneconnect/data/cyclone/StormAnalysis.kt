package com.example.cycloneconnect.data.cyclone

import kotlin.math.*

// All values here are DEMO / illustrative, not a forecast or official warning.
data class Geo(val lat: Double, val lon: Double)
data class StormState(val at: Geo, val knots: Float, val uncertaintyKm: Double)

const val DANGER_KM = 150.0
const val WATCH_KM = 400.0
val WIND_ZONES = listOf("Gale" to 250.0, "Storm" to 130.0, "Core" to 60.0)

object StormAnalysis {
    // Demo wind speed (knots) and position uncertainty (km) for each track point.
    val knots = listOf(55f, 60f, 68f, 75f)
    private val uncertainty = listOf(20.0, 45.0, 70.0, 100.0)

    fun stateAt(hours: Float): StormState {
        val p = DemoStormTrack.points
        val i = p.indexOfLast { it.hoursAhead <= hours }.coerceIn(0, p.size - 2)
        val f = ((hours - p[i].hoursAhead) / (p[i + 1].hoursAhead - p[i].hoursAhead)).toDouble()
        fun mix(a: Double, b: Double) = a + (b - a) * f
        return StormState(
            Geo(mix(p[i].lat, p[i + 1].lat), mix(p[i].lon, p[i + 1].lon)),
            mix(knots[i].toDouble(), knots[i + 1].toDouble()).toFloat(),
            mix(uncertainty[i], uncertainty[i + 1])
        )
    }

    fun distanceKm(a: Geo, b: Geo): Double {
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLon = Math.toRadians(b.lon - a.lon)
        val h = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sin(dLon / 2).pow(2)
        return 12742.0 * asin(sqrt(h))
    }

    // Degrees clockwise from north.
    fun bearing(a: Geo, b: Geo): Double {
        val x = (b.lon - a.lon) * cos(Math.toRadians((a.lat + b.lat) / 2))
        return (Math.toDegrees(atan2(x, b.lat - a.lat)) + 360) % 360
    }

    fun compass(degrees: Double) =
        listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")[((degrees + 22.5) / 45).toInt() % 8]

    // Flat-earth offset, accurate enough for drawing a few hundred km.
    fun offset(from: Geo, degrees: Double, km: Double): Geo {
        val r = Math.toRadians(degrees)
        return Geo(
            from.lat + km * cos(r) / 111.0,
            from.lon + km * sin(r) / (111.0 * cos(Math.toRadians(from.lat)))
        )
    }

    fun circle(centre: Geo, km: Double): List<Geo> =
        (0..360 step 6).map { offset(centre, it.toDouble(), km) }

    // Outline that widens along the track, with rounded ends.
    fun cone(): List<Geo> {
        val states = DemoStormTrack.points.map { stateAt(it.hoursAhead.toFloat()) }
        val headings = states.indices.map { i ->
            bearing(states[max(i - 1, 0)].at, states[min(i + 1, states.lastIndex)].at)
        }
        fun side(turn: Double) = states.indices.map {
            offset(states[it].at, headings[it] + turn, states[it].uncertaintyKm)
        }
        fun cap(i: Int, from: Double) = (0..180 step 15).map {
            offset(states[i].at, headings[i] + from + it, states[i].uncertaintyKm)
        }
        val outline = side(-90.0) + cap(states.lastIndex, -90.0) +
            side(90.0).reversed() + cap(0, 90.0)
        return outline + outline.first()
    }

    // Closest the track comes to a place: distance in km and hours from now.
    fun closestApproach(to: Geo): Pair<Double, Float> {
        val end = DemoStormTrack.points.last().hoursAhead
        return (0..end * 4).map { it / 4f }
            .map { distanceKm(to, stateAt(it).at) to it }
            .minBy { it.first }
    }
}
