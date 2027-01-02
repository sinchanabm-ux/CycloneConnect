@file:Suppress("DEPRECATION")

package com.example.cycloneconnect.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import androidx.compose.runtime.collectAsState
import com.example.cycloneconnect.data.network.ConnectivityObserver
import com.example.cycloneconnect.data.map.OfflineMap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.cycloneconnect.data.cyclone.DemoStormTrack
import org.maplibre.android.MapLibre
import org.maplibre.android.annotations.PolylineOptions
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapView
import kotlin.time.Duration.Companion.milliseconds
import android.graphics.Color as AndroidColor

@Composable
fun CycloneMapPreview(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var loaded by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }

    val online by remember { ConnectivityObserver(context).isOnline }
        .collectAsState(initial = null as Boolean?)

    val mapView = remember {
        MapLibre.getInstance(context.applicationContext)
        MapView(context)
    }

    DisposableEffect(mapView, lifecycleOwner) {
        val lifecycle = lifecycleOwner.lifecycle
        mapView.onCreate(null)
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) mapView.onStart()
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) mapView.onResume()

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
        delay(12_000.milliseconds)
        if (!loaded) failed = true
    }

    LaunchedEffect(mapView, online) {
        val isOnline = online ?: return@LaunchedEffect
        mapView.getMapAsync { map ->
            map.applyBaseStyle(bundled = !isOnline && !OfflineMap.isSaved(context)) {
                map.clear()
                loaded = true
                failed = false
                val points = DemoStormTrack.points.map { LatLng(it.lat, it.lon) }
                if (points.size > 1) {
                    map.addPolyline(
                        PolylineOptions()
                            .addAll(points)
                            .color(AndroidColor.RED)
                            .width(3.5f)
                    )
                    map.animateCamera(
                        org.maplibre.android.camera.CameraUpdateFactory.newLatLngZoom(
                            points[points.size / 2], 3.2
                        )
                    )
                } else {
                    map.cameraPosition = CameraPosition.Builder()
                        .target(LatLng(15.0, 82.0))
                        .zoom(3.2)
                        .build()
                }
            }
        }
    }

    Box(modifier = modifier) {
        AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())
        if (!loaded && !failed) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center),
                color = MaterialTheme.colorScheme.primary
            )
        }
        if (failed) {
            Text(
                text = "Map preview unavailable",
                modifier = Modifier.align(Alignment.Center).padding(8.dp),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
