package com.example.cycloneconnect.ui.components

import android.graphics.Color
import com.example.cycloneconnect.data.cyclone.*
import org.json.JSONArray
import org.json.JSONObject
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource

private fun props(color: String, text: String = "", size: Float = 6f) =
    JSONObject().put("color", color).put("label", text).put("size", size.toDouble())

private fun coords(points: List<Geo>) = JSONArray(points.map { lonLat(it.lon, it.lat) })
private fun area(points: List<Geo>, color: String) =
    feature("Polygon", JSONArray().put(coords(points)), props(color))
private fun path(points: List<Geo>, color: String) =
    feature("LineString", coords(points), props(color))
private fun dot(at: Geo, color: String, text: String, size: Float = 6f) =
    feature("Point", lonLat(at.lon, at.lat), props(color, text, size))

private fun windColor(knots: Float) = when {
    knots < 48f -> "#fdd835"
    knots < 64f -> "#fb8c00"
    else -> "#c62828"
}

private fun Style.put(id: String, features: List<JSONObject>) {
    getSourceAs<GeoJsonSource>(id)?.setGeoJson(collection(features))
}

// Create the empty layers once per style, bottom to top.
fun Style.addStormLayers() {
    listOf("zones", "cone", "rings", "lines", "dots").forEach {
        addSource(GeoJsonSource(it, collection(emptyList())))
    }
    val color = Expression.toColor(Expression.get("color"))
    fun fill(id: String, opacity: Float) = addLayer(
        FillLayer("$id-fill", id).withProperties(
            PropertyFactory.fillColor(color), PropertyFactory.fillOpacity(opacity)
        )
    )
    fun outline(id: String, source: String, width: Float) = addLayer(
        LineLayer(id, source).withProperties(
            PropertyFactory.lineColor(color), PropertyFactory.lineWidth(width)
        )
    )
    fill("zones", 0.3f)
    fill("cone", 0.2f)
    outline("cone-line", "cone", 1f)
    outline("rings-line", "rings", 2f)
    outline("lines-line", "lines", 2f)
    addLayer(CircleLayer("dots-circle", "dots").withProperties(
        PropertyFactory.circleColor(color),
        PropertyFactory.circleRadius(Expression.get("size")),
        PropertyFactory.circleStrokeColor(Color.WHITE),
        PropertyFactory.circleStrokeWidth(2f)
    ))
    addLayer(label("dots-text", "dots", 11f).withProperties(
        PropertyFactory.textOffset(arrayOf(0f, 1.4f))
    ))
}

fun Style.updateStorm(hours: Float, user: Geo?, coast: Pair<String, Geo>?, zones: Boolean, rings: Boolean) {
    val storm = StormAnalysis.stateAt(hours)
    val track = DemoStormTrack.points
    put("zones", if (!zones) emptyList() else WIND_ZONES.mapIndexed { i, (_, km) ->
        area(StormAnalysis.circle(storm.at, km), listOf("#fdd835", "#fb8c00", "#c62828")[i])
    })
    put("cone", listOf(area(StormAnalysis.cone(), "#e53935")))
    put("rings", if (!rings) emptyList() else listOf(
        path(StormAnalysis.circle(storm.at, DANGER_KM), "#c62828"),
        path(StormAnalysis.circle(storm.at, WATCH_KM), "#ef6c00")
    ))
    val lines = mutableListOf(path(track.map { Geo(it.lat, it.lon) }, "#8e0000"))
    val dots = track.mapIndexed { i, p ->
        dot(Geo(p.lat, p.lon), windColor(StormAnalysis.knots[i]),
            if (p.hoursAhead == 0) "Now" else "+${p.hoursAhead}h")
    }.toMutableList()
    dots.add(dot(storm.at, windColor(storm.knots), "", 11f))
    if (user != null) {
        lines.add(path(listOf(user, storm.at), "#212121"))
        dots.add(dot(user, "#1e88e5", "You", 8f))
    }
    coast?.let { dots.add(dot(it.second, "#6d4c41", it.first)) }
    put("lines", lines)
    put("dots", dots)
}

fun Style.setVisible(visible: Boolean, vararg ids: String) {
    val value = if (visible) "visible" else "none"
    ids.forEach { getLayer(it)?.setProperties(PropertyFactory.visibility(value)) }
}
