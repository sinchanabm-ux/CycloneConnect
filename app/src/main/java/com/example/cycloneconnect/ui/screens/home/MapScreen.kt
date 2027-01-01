@file:Suppress("DEPRECATION")

package com.example.cycloneconnect.ui.screens.home

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.cycloneconnect.data.cyclone.DemoStormTrack
import com.example.cycloneconnect.data.location.CoastalCities
import com.example.cycloneconnect.data.location.getCurrentFix
import com.example.cycloneconnect.data.location.hasLocationPermission
import com.example.cycloneconnect.ui.theme.AppTopBar
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.maplibre.android.MapLibre
import org.maplibre.android.annotations.Icon as MapIcon
import org.maplibre.android.annotations.IconFactory
import org.maplibre.android.annotations.MarkerOptions
import org.maplibre.android.annotations.PolylineOptions
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapView
import androidx.core.graphics.createBitmap
import com.example.cycloneconnect.ui.theme.highContrastBorder
import kotlin.time.Duration.Companion.milliseconds

private const val MAP_STYLE = "https://tiles.openfreemap.org/styles/liberty"

private fun createDotIcon(context: Context, color: Int, sizeDp: Int): MapIcon {
    val density = context.resources.displayMetrics.density
    val sizePx = (sizeDp * density).toInt().coerceAtLeast(1)
    val bitmap = createBitmap(sizePx, sizePx)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    paint.color = AndroidColor.WHITE
    canvas.drawCircle(sizePx / 2f, sizePx / 2f, sizePx / 2f, paint)

    paint.color = color
    canvas.drawCircle(
        sizePx / 2f,
        sizePx / 2f,
        sizePx / 2f - 2 * density,
        paint
    )

    return IconFactory.getInstance(context).fromBitmap(bitmap)
}

@Composable
fun MapScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var mapLoaded by remember { mutableStateOf(false) }
    var mapError by remember { mutableStateOf(false) }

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
        delay(15_000.milliseconds)
        if (!mapLoaded) mapError = true
    }

    LaunchedEffect(mapView) {
        mapView.getMapAsync { map ->
            map.setStyle(MAP_STYLE) {
                mapLoaded = true
                mapError = false

                val bounds = LatLngBounds.Builder()
                val points = DemoStormTrack.points

                if (points.isNotEmpty()) {
                    val track = points.map { LatLng(it.lat, it.lon) }
                    map.addPolyline(
                        PolylineOptions()
                            .addAll(track)
                            .color(AndroidColor.RED)
                            .width(3f)
                    )

                    val stormIcon = createDotIcon(context, AndroidColor.RED, 18)
                    points.forEach { point ->
                        val position = LatLng(point.lat, point.lon)
                        map.addMarker(
                            MarkerOptions()
                                .position(position)
                                .title(point.label)
                                .snippet("Demo data only; not a real storm")
                                .icon(stormIcon)
                        )
                        bounds.include(position)
                    }
                }

                scope.launch {
                    if (hasLocationPermission(context)) {
                        val fix = try {
                            getCurrentFix(context)
                        } catch (_: Exception) {
                            null
                        }

                        if (fix != null) {
                            val userPoint = LatLng(fix.lat, fix.lon)
                            map.addMarker(
                                MarkerOptions()
                                    .position(userPoint)
                                    .title("Your location")
                                    .icon(
                                        createDotIcon(
                                            context,
                                            AndroidColor.rgb(33, 150, 243),
                                            20
                                        )
                                    )
                            )
                            bounds.include(userPoint)

                            val nearest = try {
                                CoastalCities.nearest(
                                    CoastalCities.load(context),
                                    fix.lat,
                                    fix.lon
                                )
                            } catch (_: Exception) {
                                null
                            }

                            nearest?.let { (city, distanceKm) ->
                                val coastPoint = LatLng(city.lat, city.lon)
                                map.addMarker(
                                    MarkerOptions()
                                        .position(coastPoint)
                                        .title("Nearest coast: ${city.label}")
                                        .snippet("${"%.1f".format(distanceKm)} km away")
                                        .icon(
                                            createDotIcon(
                                                context,
                                                AndroidColor.rgb(255, 152, 0),
                                                18
                                            )
                                        )
                                )
                                bounds.include(coastPoint)
                            }
                        }
                    }

                    try {
                        map.animateCamera(
                            CameraUpdateFactory.newLatLngBounds(bounds.build(), 100)
                        )
                    } catch (_: Exception) {
                        // Keep MapLibre's default camera if bounds are not ready.
                    }
                }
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

                if (!mapLoaded && !mapError) {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                if (mapError) {
                    Text(
                        text = "Unable to load map. Check your internet connection.",
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(20.dp)
                    )
                }

                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(8.dp)
                        .highContrastBorder(MaterialTheme.shapes.small),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = "Blue: you · Orange: nearest coast · Red: DEMO storm track\n" +
                                "© OpenStreetMap contributors · © OpenFreeMap",
                        modifier = Modifier.padding(8.dp),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}