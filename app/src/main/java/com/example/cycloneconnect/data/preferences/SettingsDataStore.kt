
package com.example.cycloneconnect.data.preferences

import android.content.Context
import android.content.res.Configuration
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

private val Context.settingsDataStore by preferencesDataStore(
    name = "cycloneconnect_settings"
)

data class LocationSafetyPreferences(
    val useDeviceLocation: Boolean = true,
    val shareLocationWithSOS: Boolean = true
)

data class OfflineConnectivityPreferences(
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
                Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES

    companion object {
        private val DARK_THEME =
            booleanPreferencesKey("dark_theme")

        private val USE_DEVICE_LOCATION =
            booleanPreferencesKey("use_device_location")

        private val SHARE_LOCATION_WITH_SOS =
            booleanPreferencesKey("share_location_with_sos")

        private val FORCE_OFFLINE_MODE =
            booleanPreferencesKey("force_offline_mode")

        private val TEXT_SIZE =
            stringPreferencesKey("accessibility_text_size")

        private val HIGH_CONTRAST =
            booleanPreferencesKey("accessibility_high_contrast")

        private val REDUCE_ANIMATIONS =
            booleanPreferencesKey("accessibility_reduce_animations")

        private val COLOUR_INDEPENDENT_ALERTS =
            booleanPreferencesKey("accessibility_colour_independent_alerts")
    }

    private fun preferencesFlow(): Flow<Preferences> =
        dataStore.data.catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }

    val darkTheme: Flow<Boolean> =
        preferencesFlow().map { preferences ->
            preferences[DARK_THEME] ?: systemPrefersDark()
        }

    val locationSafetyPreferences: Flow<LocationSafetyPreferences> =
        preferencesFlow().map { preferences ->
            LocationSafetyPreferences(
                useDeviceLocation =
                    preferences[USE_DEVICE_LOCATION] ?: true,
                shareLocationWithSOS =
                    preferences[SHARE_LOCATION_WITH_SOS] ?: true
            )
        }

    val offlineConnectivityPreferences: Flow<OfflineConnectivityPreferences> =
        preferencesFlow().map { preferences ->
            OfflineConnectivityPreferences(
                forceOfflineMode =
                    preferences[FORCE_OFFLINE_MODE] ?: false
            )
        }

    val accessibilityPreferences: Flow<AccessibilityPreferences> =
        preferencesFlow().map { preferences ->
            AccessibilityPreferences(
                textSize = preferences[TEXT_SIZE] ?: "Normal",
                highContrast = preferences[HIGH_CONTRAST] ?: false,
                reduceAnimations = preferences[REDUCE_ANIMATIONS] ?: false,
                colourIndependentAlerts =
                    preferences[COLOUR_INDEPENDENT_ALERTS] ?: true
            )
        }

    suspend fun updateDarkTheme(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[DARK_THEME] = enabled
        }
    }

    suspend fun updateUseDeviceLocation(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[USE_DEVICE_LOCATION] = enabled
        }
    }

    suspend fun updateShareLocationWithSOS(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[SHARE_LOCATION_WITH_SOS] = enabled
        }
    }

    suspend fun updateForceOfflineMode(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[FORCE_OFFLINE_MODE] = enabled
        }
    }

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
