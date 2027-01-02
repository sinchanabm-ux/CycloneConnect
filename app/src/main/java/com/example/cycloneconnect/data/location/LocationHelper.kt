package com.example.cycloneconnect.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import android.location.Geocoder
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

val LOCATION_PERMISSIONS = arrayOf(
    Manifest.permission.ACCESS_FINE_LOCATION,
    Manifest.permission.ACCESS_COARSE_LOCATION
)

fun hasLocationPermission(context: Context): Boolean =
    LOCATION_PERMISSIONS.any {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

data class GpsFix(val lat: Double, val lon: Double)

@SuppressLint("MissingPermission")
suspend fun getCurrentFix(
    context: Context,
    priority: Int = Priority.PRIORITY_BALANCED_POWER_ACCURACY
): GpsFix? {
    if (!hasLocationPermission(context)) return null
    val client = LocationServices.getFusedLocationProviderClient(context)
    val cts = CancellationTokenSource()

    val current = suspendCancellableCoroutine { cont ->
        client.getCurrentLocation(priority, cts.token)
            .addOnSuccessListener { cont.resume(it) }
            .addOnFailureListener { cont.resume(null) }
        cont.invokeOnCancellation { cts.cancel() }
    }
    if (current != null) return GpsFix(current.latitude, current.longitude)

    // Fallback: last known location
    val last = suspendCancellableCoroutine { cont ->
        client.lastLocation
            .addOnSuccessListener { cont.resume(it) }
            .addOnFailureListener { cont.resume(null) }
    }
    return last?.let { GpsFix(it.latitude, it.longitude) }
}

suspend fun getPlaceName(context: Context, lat: Double, lon: Double): String? =
    withContext(Dispatchers.IO) {
        try {
            if (!Geocoder.isPresent()) return@withContext null
            @Suppress("DEPRECATION")
            val a = Geocoder(context, Locale.getDefault())
                .getFromLocation(lat, lon, 1)?.firstOrNull()
            a?.locality ?: a?.subAdminArea
        } catch (_: Exception) {
            null
        }
    }