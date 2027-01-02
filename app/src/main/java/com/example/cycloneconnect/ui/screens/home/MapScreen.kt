@file:Suppress("DEPRECATION")

package com.example.cycloneconnect.ui.screens.home

import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableFloatStateOf
import com.example.cycloneconnect.data.cyclone.*
import com.example.cycloneconnect.ui.components.addStormLayers
import com.example.cycloneconnect.ui.components.updateStorm
import com.example.cycloneconnect.ui.components.setVisible
import org.maplibre.android.geometry.LatLngBounds
import android.location.Location
import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Button
import androidx.compose.runtime.collectAsState
import com.example.cycloneconnect.cyclone.intensityCategory
import com.example.cycloneconnect.data.location.CoastalCity
import com.example.cycloneconnect.data.map.MapWeatherStore
import com.example.cycloneconnect.data.map.OfflineMap
import com.example.cycloneconnect.data.map.PointWeather
import com.example.cycloneconnect.data.map.WeatherSnapshot
import com.example.cycloneconnect.data.network.ConnectivityObserver
import com.example.cycloneconnect.ui.components.addCities
import com.example.cycloneconnect.ui.components.addGraticule
import com.example.cycloneconnect.ui.components.applyBaseStyle
import com.example.cycloneconnect.ui.components.showWeather
import com.google.android.gms.location.Priority
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import java.util.Locale
import kotlin.math.abs
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.cycloneconnect.data.location.CoastalCities
import com.example.cycloneconnect.data.location.getCurrentFix
import com.example.cycloneconnect.ui.theme.AppTopBar
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapView
import com.example.cycloneconnect.ui.theme.highContrastBorder

private fun formatCoordinates(lat: Double, lon: Double): String =
    String.format(
        Locale.US, "%.5f° %s, %.5f° %s",
        abs(lat), if (lat >= 0) "N" else "S",
        abs(lon), if (lon >= 0) "E" else "W"
    )

private fun kmBetween(a: LatLng, b: LatLng): Float {
    val out = FloatArray(1)
    Location.distanceBetween(a.latitude, a.longitude, b.latitude, b.longitude, out)
    return out[0] / 1000f
}

private fun describe(w: PointWeather): String {
    fun f(value: Double, unit: String) =
        if (value.isNaN()) "n/a" else String.format(Locale.US, "%.0f%s", value, unit)
    val rain = if (w.rainMm.isNaN()) "n/a" else String.format(Locale.US, "%.1f mm/h", w.rainMm)
    return "Wind ${f(w.windKmh, " km/h")} from ${f(w.windDir, "°")}, gusts ${f(w.gustKmh, " km/h")}\n" +
            "Rain $rain · ${f(w.tempC, "°C")} · Humidity ${f(w.humidity, "%")}\n" +
            "Pressure ${f(w.pressureHpa, " hPa")}\n" +
            "IMD wind band: ${intensityCategory((w.windKmh / 1.852).toFloat())}"
}

private fun riskHeadline(you: Geo?): String {
    if (you == null) return "Location unavailable"
    val closest = StormAnalysis.closestApproach(you).first
    return when {
        closest <= DANGER_KM -> "🔴 Danger (demo)"
        closest <= WATCH_KM -> "🟠 Watch (demo)"
        else -> "🟢 No threat in next 9h (demo)"
    }
}

private fun riskDetails(you: Geo?, coast: Pair<String, Geo>?): String {
    if (you == null) return "Allow location to see your distance from the storm."
    val now = StormAnalysis.stateAt(0f).at
    val (km, hour) = StormAnalysis.closestApproach(you)
    val direction = StormAnalysis.compass(StormAnalysis.bearing(you, now))
    val approach = when {
        hour <= 0f -> "Not getting closer"
        hour >= 9f -> "Still approaching at +9h: %.0f km".format(Locale.US, km)
        else -> "Closest in about %.0fh: %.0f km".format(Locale.US, hour, km)
    }
    val shore = coast?.let {
        "\nNearest coast: ${it.first}, %.0f km".format(Locale.US, StormAnalysis.distanceKm(you, it.second))
    }.orEmpty()
    return "Storm %.0f km %s of you\n%s%s".format(
        Locale.US, StormAnalysis.distanceKm(you, now), direction, approach, shore
    )
}

@Composable
private fun LayerSwitch(name: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    DropdownMenuItem(
        text = { Text(name) },
        trailingIcon = { Switch(checked = checked, onCheckedChange = onChange) },
        onClick = { onChange(!checked) }
    )
}

@Composable
fun MapScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var style by remember { mutableStateOf<Style?>(null) }
    var forceOffline by remember { mutableStateOf(false) }
    // Layer switches. Weather dots and distance rings start off.
    var weather by remember { mutableStateOf("off") }
    var zones by remember { mutableStateOf(true) }
    var rings by remember { mutableStateOf(false) }
    var grid by remember { mutableStateOf(true) }
    var cityNames by remember { mutableStateOf(true) }
    var menuOpen by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(true) }
    var hours by remember { mutableFloatStateOf(0f) }
    var selected by remember { mutableStateOf<LatLng?>(null) }
    var user by remember { mutableStateOf<LatLng?>(null) }
    var locationChecked by remember { mutableStateOf(false) }
    var snapshot by remember { mutableStateOf<WeatherSnapshot?>(null) }
    var details by remember { mutableStateOf("Tap the map for coordinates and weather.") }
    var cities by remember { mutableStateOf(emptyList<CoastalCity>()) }

    // null until the first network check, so the map does not load twice.
    val online by remember { ConnectivityObserver(context).isOnline }
        .collectAsState(initial = null as Boolean?)
    val useOffline = forceOffline || online == false
    var mapStatus by remember { mutableStateOf("") }
    // The plain bundled map is used only if the full map was never saved.
    val useBundled = useOffline && !OfflineMap.isSaved(context)

    // The button cuts MapLibre off from the network, a true preview of offline mode.
    DisposableEffect(forceOffline) {
        MapLibre.setConnected(if (forceOffline) false else null)
        onDispose { MapLibre.setConnected(null) }
    }

    LaunchedEffect(online, forceOffline) {
        if (online == true && !forceOffline) {
            OfflineMap.saveIndia(context) { mapStatus = it }
        }
    }

    LaunchedEffect(online, forceOffline, user) {
        val here = user
        if (online == true && !forceOffline && here != null) {
            OfflineMap.saveAround(context, here) {}
        }
    }

    val mapView = remember {
        MapLibre.getInstance(context.applicationContext)
        MapView(context)
    }

    // The screen is usually entered while the Activity is already RESUMED.
    // Therefore, initialize the MapView for the current state as well as
    // forwarding future lifecycle changes.
    DisposableEffect(mapView, lifecycleOwner) {
        val lifecycle = lifecycleOwner.lifecycle
        mapView.onCreate(null)

        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            mapView.onStart()
        }
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            mapView.onResume()
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)

        onDispose {
            lifecycle.removeObserver(observer)
            mapView.onPause()
            mapView.onStop()
            mapView.onDestroy()
        }
    }

    LaunchedEffect(mapView) {
        mapView.getMapAsync { loaded ->
            loaded.addOnMapClickListener { point ->
                selected = point
                true
            }
            loaded.cameraPosition = CameraPosition.Builder()
                .target(LatLng(15.0, 82.0))
                .zoom(4.0)
                .build()
            map = loaded
        }
    }

    // GPS works without internet; high accuracy makes the phone actually use it.
    LaunchedEffect(Unit) {
        cities = runCatching { CoastalCities.load(context) }.getOrDefault(emptyList())
        snapshot = MapWeatherStore.load(context)
        user = runCatching { getCurrentFix(context, Priority.PRIORITY_HIGH_ACCURACY) }
            .getOrNull()?.let { LatLng(it.lat, it.lon) }
        locationChecked = true
    }

    LaunchedEffect(map, locationChecked) {
        val m = map ?: return@LaunchedEffect
        if (!locationChecked) return@LaunchedEffect
        val bounds = LatLngBounds.Builder()
        DemoStormTrack.points.forEach { bounds.include(LatLng(it.lat, it.lon)) }
        user?.let { bounds.include(it) }
        runCatching { m.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds.build(), 120)) }
    }

    // Save fresh weather whenever the map is opened online.
    LaunchedEffect(online, locationChecked) {
        if (online == true && locationChecked) {
            val here = user?.let { it.latitude to it.longitude }
            MapWeatherStore.refresh(context, here)?.let { snapshot = it }
        }
    }

    val you = user?.let { Geo(it.latitude, it.longitude) }
    val coast = you?.let { here ->
        CoastalCities.nearest(cities, here.lat, here.lon)?.first
    }?.let { it.name to Geo(it.lat, it.lon) }

    LaunchedEffect(map, useBundled, online == null, cities) {
        val m = map ?: return@LaunchedEffect
        if (online == null && !forceOffline) return@LaunchedEffect
        style = null
        m.applyBaseStyle(useBundled) { loaded ->
            loaded.addGraticule()
            // OpenFreeMap has its own place names.
            if (useBundled) loaded.addCities(cities)
            loaded.addStormLayers()
            style = loaded
        }
    }

    LaunchedEffect(style, hours, user, cities, zones, rings, grid, cityNames) {
        val current = style?.takeIf { it.isFullyLoaded } ?: return@LaunchedEffect
        current.updateStorm(hours, you, coast, zones, rings)
        current.setVisible(grid, "grid-lines", "grid-labels")
        val placeNames = current.layers.map { it.id }.filter { it.startsWith("label_") }
        current.setVisible(cityNames, "city-dots", "city-names", *placeNames.toTypedArray())
    }

    LaunchedEffect(style, snapshot, weather) {
        val points = if (weather == "off") emptyList() else snapshot?.now().orEmpty()
        style?.takeIf { it.isFullyLoaded }?.showWeather(points, weather == "rain")
    }

    LaunchedEffect(selected, snapshot, online, forceOffline) {
        val point = selected ?: return@LaunchedEffect
        val header = formatCoordinates(point.latitude, point.longitude) +
                (user?.let { "\n%.0f km from you".format(Locale.US, kmBetween(it, point)) } ?: "")
        details = "$header\nLoading weather…"

        val live = if (online == true && !forceOffline) {
            MapWeatherStore.fetchPoint(point.latitude, point.longitude)
        } else null

        details = if (live != null) {
            "$header\n${describe(live)}\nLive · Open-Meteo forecast"
        } else {
            val nearest = snapshot?.now().orEmpty()
                .map { it to kmBetween(point, LatLng(it.lat, it.lon)) }
                .minByOrNull { it.second }
            val saved = snapshot
            if (nearest == null || saved == null || nearest.second > 250f) {
                "$header\nNo saved weather for this point. Open the map online to save it."
            } else {
                "$header\n${describe(nearest.first)}\n" +
                        "Saved ${DateUtils.getRelativeTimeSpanString(saved.savedAtMillis)}, " +
                        "from a point %.0f km away".format(Locale.US, nearest.second)
            }
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .statusBarsPadding()
            )

            AppTopBar(
                title = "Cyclone Map (demo track)",
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Go back"
                        )
                    }
                }
            )

            Box(modifier = Modifier.fillMaxSize()) {
                AndroidView(
                    factory = { mapView },
                    modifier = Modifier.fillMaxSize()
                )

                if (style == null) {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                Row(
                    modifier = Modifier.align(Alignment.TopCenter).padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box {
                        Button(onClick = { menuOpen = true }) { Text("Layers") }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            LayerSwitch("Wind zones", zones) { zones = it }
                            LayerSwitch("Distance rings", rings) { rings = it }
                            LayerSwitch("Wind dots", weather == "wind") { weather = if (it) "wind" else "off" }
                            LayerSwitch("Rain dots", weather == "rain") { weather = if (it) "rain" else "off" }
                            LayerSwitch("Lat/lon grid", grid) { grid = it }
                            LayerSwitch("City names", cityNames) { cityNames = it }
                        }
                    }
                    Button(
                        onClick = { forceOffline = !forceOffline },
                        enabled = online != false
                    ) {
                        Text(if (useOffline) "Offline map" else "Online map")
                    }
                }

                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(8.dp)
                        .fillMaxWidth()
                        .highContrastBorder(MaterialTheme.shapes.medium),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                        val storm = StormAnalysis.stateAt(hours)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                riskHeadline(you),
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.titleSmall
                            )
                            TextButton(onClick = { expanded = !expanded }) {
                                Text(if (expanded) "Hide" else "Show")
                            }
                        }
                        if (mapStatus.isNotEmpty() && !useOffline) {
                            Text(mapStatus, style = MaterialTheme.typography.labelSmall)
                        }
                        if (expanded) {
                            Text(
                                riskDetails(you, coast),
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                "${if (hours < 0.5f) "Now" else "+%.0fh".format(Locale.US, hours)}: " +
                                        intensityCategory(storm.knots),
                                style = MaterialTheme.typography.labelLarge
                            )
                            Slider(
                                value = hours,
                                onValueChange = { hours = it },
                                valueRange = 0f..9f,
                                steps = 2
                            )
                            if (selected != null) {
                                Text(details, style = MaterialTheme.typography.bodySmall)
                            }
                            Text(
                                "DEMO storm, illustrative only. Not an official warning.\n" +
                                        if (useBundled) "Natural Earth · Open-Meteo"
                                        else "© OpenStreetMap contributors · © OpenFreeMap · Open-Meteo",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }
        }
    }
}