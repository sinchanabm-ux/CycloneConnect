package com.example.cycloneconnect.data.map

import android.content.Context
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.offline.OfflineManager
import org.maplibre.android.offline.OfflineRegion
import org.maplibre.android.offline.OfflineRegionError
import org.maplibre.android.offline.OfflineRegionStatus
import org.maplibre.android.offline.OfflineTilePyramidRegionDefinition
import java.util.Locale

const val ONLINE_STYLE = "https://tiles.openfreemap.org/styles/liberty"

// Saves the OpenFreeMap map on the phone, so offline looks the same as online.
object OfflineMap {
    private const val PREFS = "offline_map"
    private const val INDIA = "india-v1"

    // True once the India region has been downloaded completely.
    fun isSaved(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(INDIA, false)

    fun saveIndia(context: Context, onProgress: (String) -> Unit) =
        save(context, INDIA, LatLngBounds.from(30.0, 98.0, 4.0, 64.0), 0.0, 7.0, onProgress)

    // Extra detail (about 50 km each way) around the user.
    fun saveAround(context: Context, at: LatLng, onProgress: (String) -> Unit) {
        val name = String.format(Locale.US, "near-%.1f-%.1f", at.latitude, at.longitude)
        val bounds = LatLngBounds.from(
            at.latitude + 0.5, at.longitude + 0.5, at.latitude - 0.5, at.longitude - 0.5
        )
        save(context, name, bounds, 8.0, 11.0, onProgress)
    }

    private fun save(
        context: Context, name: String, bounds: LatLngBounds,
        minZoom: Double, maxZoom: Double, onProgress: (String) -> Unit
    ) {
        val app = context.applicationContext
        val manager = OfflineManager.getInstance(app)
        manager.listOfflineRegions(object : OfflineManager.ListOfflineRegionsCallback {
            override fun onList(offlineRegions: Array<OfflineRegion>?) {
                val existing = offlineRegions?.firstOrNull { String(it.metadata) == name }
                if (existing != null) {
                    // Resumes a partial download and fetches anything that has changed.
                    download(app, existing, name, onProgress)
                    return
                }
                val definition = OfflineTilePyramidRegionDefinition(
                    ONLINE_STYLE, bounds, minZoom, maxZoom,
                    app.resources.displayMetrics.density
                )
                manager.createOfflineRegion(
                    definition, name.toByteArray(),
                    object : OfflineManager.CreateOfflineRegionCallback {
                        override fun onCreate(offlineRegion: OfflineRegion) =
                            download(app, offlineRegion, name, onProgress)

                        override fun onError(error: String) =
                            onProgress("Could not save the map: $error")
                    }
                )
            }

            override fun onError(error: String) = onProgress("Could not save the map: $error")
        })
    }

    private fun download(
        context: Context, region: OfflineRegion, name: String, onProgress: (String) -> Unit
    ) {
        region.setObserver(object : OfflineRegion.OfflineRegionObserver {
            override fun onStatusChanged(status: OfflineRegionStatus) {
                if (status.isComplete) {
                    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                        .edit().putBoolean(name, true).apply()
                    region.setDownloadState(OfflineRegion.STATE_INACTIVE)
                    onProgress("Map saved for offline use")
                } else {
                    val percent = 100 * status.completedResourceCount /
                        status.requiredResourceCount.coerceAtLeast(1)
                    onProgress("Saving map for offline use… $percent%")
                }
            }

            override fun onError(error: OfflineRegionError) =
                onProgress("Map saving paused; it will retry when online")

            override fun mapboxTileCountLimitExceeded(limit: Long) =
                onProgress("Map is too large to save")
        })
        region.setDownloadState(OfflineRegion.STATE_ACTIVE)
    }
}
