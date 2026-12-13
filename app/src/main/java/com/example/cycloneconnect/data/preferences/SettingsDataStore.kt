package com.example.cycloneconnect.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import android.content.res.Configuration

// Creates one DataStore instance for the application.
private val Context.settingsDataStore by preferencesDataStore(
    name = "cycloneconnect_settings"
)

// Represents all cyclone alert preferences.
data class AlertPreferences(
    val intensityUpdates: Boolean = true,
    val minimumIntensity: String = "Cyclonic Storm (CS)",
    val forecastUpdates: Boolean = true,
    val alertSound: Boolean = true,
    val vibration: Boolean = true
)

data class LocationSafetyPreferences(
    val useDeviceLocation: Boolean = true,
    val locationBasedAlerts: Boolean = true,
    val shareLocationWithSOS: Boolean = true,
    val includeCoordinates: Boolean = true,
    val nearbyShelters: Boolean = true
)

data class OfflineConnectivityPreferences(
    val downloadGuides: Boolean = true,
    val saveEmergencyContacts: Boolean = true,
    val offlineAccess: Boolean = true,
    val bluetoothMesh: Boolean = true,
    val deviceDiscovery: Boolean = true,
    val autoReconnect: Boolean = true,
    val wifiOnlyDownloads: Boolean = false,
    val forceOfflineMode: Boolean = false
)

data class AccessibilityPreferences(
    val textSize: String = "Normal",
    val highContrast: Boolean = false,
    val reduceAnimations: Boolean = false,
    val colourIndependentAlerts: Boolean = true
)

class SettingsDataStore(context: Context) {

    private val dataStore: DataStore<Preferences> =
        context.settingsDataStore

    private val appContext = context.applicationContext

    private fun systemPrefersDark(): Boolean =
        (appContext.resources.configuration.uiMode and
                Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    companion object {
        private val INTENSITY_UPDATES =
            booleanPreferencesKey("intensity_updates")

        private val MINIMUM_INTENSITY =
            stringPreferencesKey("minimum_intensity")

        private val FORECAST_UPDATES =
            booleanPreferencesKey("forecast_updates")

        private val ALERT_SOUND =
            booleanPreferencesKey("alert_sound")

        private val VIBRATION =
            booleanPreferencesKey("vibration")

        private val DARK_THEME =
            booleanPreferencesKey("dark_theme")

        private val USE_DEVICE_LOCATION =
            booleanPreferencesKey("use_device_location")

        private val LOCATION_BASED_ALERTS =
            booleanPreferencesKey("location_based_alerts")

        private val SHARE_LOCATION_WITH_SOS =
            booleanPreferencesKey("share_location_with_sos")

        private val INCLUDE_COORDINATES =
            booleanPreferencesKey("include_coordinates")

        private val NEARBY_SHELTERS =
            booleanPreferencesKey("nearby_shelters")

        private val DOWNLOAD_GUIDES =
            booleanPreferencesKey("download_guides")

        private val SAVE_EMERGENCY_CONTACTS =
            booleanPreferencesKey("save_emergency_contacts")

        private val OFFLINE_ACCESS =
            booleanPreferencesKey("offline_access")

        private val BLUETOOTH_MESH =
            booleanPreferencesKey("bluetooth_mesh")

        private val DEVICE_DISCOVERY =
            booleanPreferencesKey("device_discovery")

        private val AUTO_RECONNECT =
            booleanPreferencesKey("auto_reconnect")

        private val WIFI_ONLY_DOWNLOADS =
            booleanPreferencesKey("wifi_only_downloads")

        private val TEXT_SIZE =
            stringPreferencesKey("accessibility_text_size")

        private val HIGH_CONTRAST =
            booleanPreferencesKey("accessibility_high_contrast")

        private val REDUCE_ANIMATIONS =
            booleanPreferencesKey("accessibility_reduce_animations")

        private val COLOUR_INDEPENDENT_ALERTS =
            booleanPreferencesKey("accessibility_colour_independent_alerts")

        private val FORCE_OFFLINE_MODE =
            booleanPreferencesKey("force_offline_mode")
    }

    // Observe saved theme preference.
    val darkTheme: Flow<Boolean> =
        dataStore.data
            .catch { exception ->
                if (exception is IOException) {
                    emit(emptyPreferences())
                } else {
                    throw exception
                }
            }
            .map { preferences ->
                preferences[DARK_THEME] ?: systemPrefersDark()
            }

    // Observe saved alert preferences.
    val alertPreferences: Flow<AlertPreferences> =
        dataStore.data
            .catch { exception ->
                if (exception is IOException) {
                    emit(emptyPreferences())
                } else {
                    throw exception
                }
            }
            .map { preferences ->

                AlertPreferences(
                    intensityUpdates =
                        preferences[INTENSITY_UPDATES] ?: true,

                    minimumIntensity =
                        preferences[MINIMUM_INTENSITY]
                            ?: "Cyclonic Storm (CS)",

                    forecastUpdates =
                        preferences[FORECAST_UPDATES] ?: true,

                    alertSound =
                        preferences[ALERT_SOUND] ?: true,

                    vibration =
                        preferences[VIBRATION] ?: true
                )
            }

    val locationSafetyPreferences: Flow<LocationSafetyPreferences> =
        dataStore.data
            .catch { exception ->
                if (exception is IOException) {
                    emit(emptyPreferences())
                } else {
                    throw exception
                }
            }
            .map { preferences ->
                LocationSafetyPreferences(
                    useDeviceLocation =
                        preferences[USE_DEVICE_LOCATION] ?: true,

                    locationBasedAlerts =
                        preferences[LOCATION_BASED_ALERTS] ?: true,

                    shareLocationWithSOS =
                        preferences[SHARE_LOCATION_WITH_SOS] ?: true,

                    includeCoordinates =
                        preferences[INCLUDE_COORDINATES] ?: true,

                    nearbyShelters =
                        preferences[NEARBY_SHELTERS] ?: true
                )
            }

    val offlineConnectivityPreferences: Flow<OfflineConnectivityPreferences> =
        dataStore.data
            .catch { exception ->
                if (exception is IOException) {
                    emit(emptyPreferences())
                } else {
                    throw exception
                }
            }
            .map { preferences ->
                OfflineConnectivityPreferences(
                    downloadGuides =
                        preferences[DOWNLOAD_GUIDES] ?: true,

                    saveEmergencyContacts =
                        preferences[SAVE_EMERGENCY_CONTACTS] ?: true,

                    offlineAccess =
                        preferences[OFFLINE_ACCESS] ?: true,

                    bluetoothMesh =
                        preferences[BLUETOOTH_MESH] ?: true,

                    deviceDiscovery =
                        preferences[DEVICE_DISCOVERY] ?: true,

                    autoReconnect =
                        preferences[AUTO_RECONNECT] ?: true,

                    wifiOnlyDownloads =
                        preferences[WIFI_ONLY_DOWNLOADS] ?: false,

                    forceOfflineMode =
                        preferences[FORCE_OFFLINE_MODE] ?: false
                )
            }

    val accessibilityPreferences: Flow<AccessibilityPreferences> =
        dataStore.data
            .catch { exception ->
                if (exception is IOException) {
                    emit(emptyPreferences())
                } else {
                    throw exception
                }
            }
            .map { preferences ->
                AccessibilityPreferences(
                    textSize = preferences[TEXT_SIZE] ?: "Normal",
                    highContrast = preferences[HIGH_CONTRAST] ?: false,
                    reduceAnimations = preferences[REDUCE_ANIMATIONS] ?: false,
                    colourIndependentAlerts =
                        preferences[COLOUR_INDEPENDENT_ALERTS] ?: true
                )
            }

    // Update cyclone intensity notifications.
    suspend fun updateIntensityUpdates(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[INTENSITY_UPDATES] = enabled
        }
    }

    // Update minimum cyclone intensity.
    suspend fun updateMinimumIntensity(intensity: String) {
        dataStore.edit { preferences ->
            preferences[MINIMUM_INTENSITY] = intensity
        }
    }

    // Update forecast notifications.
    suspend fun updateForecastUpdates(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[FORECAST_UPDATES] = enabled
        }
    }

    // Update alert sound preference.
    suspend fun updateAlertSound(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[ALERT_SOUND] = enabled
        }
    }

    // Update vibration preference.
    suspend fun updateVibration(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[VIBRATION] = enabled
        }
    }

    // Save theme preference.
    suspend fun updateDarkTheme(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[DARK_THEME] = enabled
        }
    }

    suspend fun updateUseDeviceLocation(enabled: Boolean) {
        dataStore.edit { it[USE_DEVICE_LOCATION] = enabled }
    }

    suspend fun updateLocationBasedAlerts(enabled: Boolean) {
        dataStore.edit { it[LOCATION_BASED_ALERTS] = enabled }
    }

    suspend fun updateShareLocationWithSOS(enabled: Boolean) {
        dataStore.edit { it[SHARE_LOCATION_WITH_SOS] = enabled }
    }

    suspend fun updateIncludeCoordinates(enabled: Boolean) {
        dataStore.edit { it[INCLUDE_COORDINATES] = enabled }
    }

    suspend fun updateNearbyShelters(enabled: Boolean) {
        dataStore.edit { it[NEARBY_SHELTERS] = enabled }
    }

    suspend fun updateDownloadGuides(enabled: Boolean) {
        dataStore.edit { it[DOWNLOAD_GUIDES] = enabled }
    }

    suspend fun updateSaveEmergencyContacts(enabled: Boolean) {
        dataStore.edit { it[SAVE_EMERGENCY_CONTACTS] = enabled }
    }

    suspend fun updateOfflineAccess(enabled: Boolean) {
        dataStore.edit { it[OFFLINE_ACCESS] = enabled }
    }

    suspend fun updateBluetoothMesh(enabled: Boolean) {
        dataStore.edit { it[BLUETOOTH_MESH] = enabled }
    }

    suspend fun updateDeviceDiscovery(enabled: Boolean) {
        dataStore.edit { it[DEVICE_DISCOVERY] = enabled }
    }

    suspend fun updateAutoReconnect(enabled: Boolean) {
        dataStore.edit { it[AUTO_RECONNECT] = enabled }
    }

    suspend fun updateWifiOnlyDownloads(enabled: Boolean) {
        dataStore.edit { it[WIFI_ONLY_DOWNLOADS] = enabled }
    }

    // Enable or disable forced offline mode.
    suspend fun updateForceOfflineMode(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[FORCE_OFFLINE_MODE] = enabled
        }
    }

    // Update accessibility preferences.
    suspend fun updateTextSize(size: String) {
        dataStore.edit { preferences ->
            preferences[TEXT_SIZE] = size
        }
    }

    suspend fun updateHighContrast(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[HIGH_CONTRAST] = enabled
        }
    }

    suspend fun updateReduceAnimations(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[REDUCE_ANIMATIONS] = enabled
        }
    }

    suspend fun updateColourIndependentAlerts(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[COLOUR_INDEPENDENT_ALERTS] = enabled
        }
    }

}
