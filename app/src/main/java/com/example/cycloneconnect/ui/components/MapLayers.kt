package com.example.cycloneconnect.ui.components

import android.graphics.Color
import com.example.cycloneconnect.data.location.CoastalCity
import com.example.cycloneconnect.data.map.PointWeather
import org.json.JSONArray
import org.json.JSONObject
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import java.util.Locale
import kotlin.math.roundToInt

private const val ONLINE_STYLE = "https://tiles.openfreemap.org/styles/liberty"

// Everything referenced here ships inside the APK.
private val OFFLINE_STYLE = """
{"version":8,
 "glyphs":"asset://offline_map/glyphs/{fontstack}/{range}.pbf",
 "sources":{"land":{"type":"geojson","data":"asset://offline_map/land.geojson"}},
 "layers":[
  {"id":"sea","type":"background","paint":{"background-color":"#a9d3ea"}},
  {"id":"land","type":"fill","source":"land","paint":{"fill-color":"#f2efe6"}},
  {"id":"coast","type":"line","source":"land","paint":{"line-color":"#5f7f8f","line-width":1}}
 ]}
"""

fun MapLibreMap.applyBaseStyle(offline: Boolean, onLoaded: (Style) -> Unit) {
    val builder = if (offline) Style.Builder().fromJson(OFFLINE_STYLE)
    else Style.Builder().fromUri(ONLINE_STYLE)
    setStyle(builder) { onLoaded(it) }
}

internal fun feature(type: String, coordinates: JSONArray, properties: JSONObject) =
    JSONObject().put("type", "Feature").put("properties", properties)
        .put("geometry", JSONObject().put("type", type).put("coordinates", coordinates))

internal fun collection(features: List<JSONObject>) =
    JSONObject().put("type", "FeatureCollection").put("features", JSONArray(features)).toString()

internal fun lonLat(lon: Double, lat: Double) = JSONArray().put(lon).put(lat)

internal fun label(id: String, source: String, size: Float) =
    SymbolLayer(id, source).withProperties(
        PropertyFactory.textField(Expression.get("label")),
        PropertyFactory.textFont(arrayOf("Noto Sans Regular")),
        PropertyFactory.textSize(size),
        PropertyFactory.textColor(Color.BLACK),
        PropertyFactory.textHaloColor(Color.WHITE),
        PropertyFactory.textHaloWidth(1.2f)
    )

// Latitude/longitude lines every 5 degrees, so coordinates can be read without internet.
fun Style.addGraticule() {
    val lines = mutableListOf<JSONObject>()
    val labels = mutableListOf<JSONObject>()
    fun line(a: JSONArray, b: JSONArray) =
        lines.add(feature("LineString", JSONArray().put(a).put(b), JSONObject()))
    fun text(lon: Double, lat: Double, value: String) =
        labels.add(feature("Point", lonLat(lon, lat), JSONObject().put("label", value)))
    for (lat in 0..35 step 5) {
        line(lonLat(55.0, lat.toDouble()), lonLat(105.0, lat.toDouble()))
        for (lon in 62..98 step 12) text(lon.toDouble(), lat.toDouble(), "$lat°N")
    }
    for (lon in 55..105 step 5) {
        line(lonLat(lon.toDouble(), 0.0), lonLat(lon.toDouble(), 35.0))
        for (lat in 3..27 step 12) text(lon.toDouble(), lat.toDouble(), "$lon°E")
    }
    addSource(GeoJsonSource("grid-lines", collection(lines)))
    addSource(GeoJsonSource("grid-labels", collection(labels)))
    addLayer(LineLayer("grid-lines", "grid-lines").withProperties(
        PropertyFactory.lineColor(Color.GRAY), PropertyFactory.lineWidth(0.5f)
    ))
    addLayer(label("grid-labels", "grid-labels", 10f))
}

fun Style.addCities(cities: List<CoastalCity>) {
    val points = cities.filter { it.lat != 0.0 }.map {
        feature("Point", lonLat(it.lon, it.lat), JSONObject().put("label", it.name))
    }
    addSource(GeoJsonSource("cities", collection(points)))
    addLayer(CircleLayer("city-dots", "cities").withProperties(
        PropertyFactory.circleRadius(2.5f), PropertyFactory.circleColor(Color.DKGRAY)
    ).apply { minZoom = 5f })
    addLayer(label("city-names", "cities", 11f).withProperties(
        PropertyFactory.textOffset(arrayOf(0f, 1f))
    ).apply { minZoom = 5f })
}

// Coloured dot per saved point: wind in km/h, or rain in mm per hour.
fun Style.showWeather(points: List<PointWeather>, rain: Boolean) {
    val data = collection(points.map {
        val value = if (rain) it.rainMm else it.windKmh
        val safe = if (value.isNaN()) 0.0 else value
        val text = if (rain) String.format(Locale.US, "%.1f", safe) else "${safe.roundToInt()}"
        feature("Point", lonLat(it.lon, it.lat), JSONObject().put("v", safe).put("label", text))
    })
    getSourceAs<GeoJsonSource>("weather")?.let { it.setGeoJson(data) }
        ?: run {
            addSource(GeoJsonSource("weather", data))
            // Keep the weather underneath the storm layers.
            addLayerBelow(CircleLayer("weather-dots", "weather"), "zones-fill")
            addLayerBelow(label("weather-values", "weather", 10f).apply { minZoom = 4.5f }, "zones-fill")
        }
    val (base, steps) = if (rain) {
        "#cfd8dc" to listOf(0.1 to "#81d4fa", 2.5 to "#1e88e5", 7.5 to "#5e35b1")
    } else {
        "#66bb6a" to listOf(20.0 to "#fdd835", 40.0 to "#fb8c00", 62.0 to "#e53935")
    }
    getLayer("weather-dots")?.setProperties(
        PropertyFactory.circleRadius(9f),
        PropertyFactory.circleOpacity(0.75f),
        PropertyFactory.circleColor(
            Expression.step(
                Expression.get("v"),
                Expression.color(Color.parseColor(base)),
                *steps.map { (at, hex) ->
                    Expression.stop(at, Expression.color(Color.parseColor(hex)))
                }.toTypedArray()
            )
        )
    )
}
