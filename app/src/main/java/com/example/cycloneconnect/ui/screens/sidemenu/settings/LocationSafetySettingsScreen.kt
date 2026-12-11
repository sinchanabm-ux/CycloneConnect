package com.example.cycloneconnect.ui.screens.sidemenu.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.cycloneconnect.data.preferences.SettingsDataStore
import com.example.cycloneconnect.data.preferences.LocationSafetyPreferences
import com.example.cycloneconnect.ui.theme.AppTopBar
import kotlinx.coroutines.launch

@Composable
fun LocationSafetySettingsScreen(
    onBackClick: () -> Unit
) {
    val context = LocalContext.current

    val settingsDataStore = remember {
        SettingsDataStore(context.applicationContext)
    }

    val preferences by settingsDataStore.locationSafetyPreferences
        .collectAsState(initial = LocationSafetyPreferences())

    val coroutineScope = rememberCoroutineScope()

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground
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
            ) {
                AppTopBar(
                    title = "Location & Safety",
                    navigationIcon = {
                        IconButton(onClick = onBackClick) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Go back"
                            )
                        }
                    }
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // LOCATION SERVICES
                SettingsSectionTitle("LOCATION SERVICES")

                SettingsToggleCard(
                    title = "Use Device Location",
                    description = "Allow CycloneConnect to use your device location for relevant safety features.",
                    checked = preferences.useDeviceLocation,
                    onCheckedChange = { enabled ->
                        coroutineScope.launch {
                            settingsDataStore.updateUseDeviceLocation(enabled)
                        }
                    }
                )

                SettingsToggleCard(
                    title = "Location-Based Cyclone Alerts",
                    description = "Receive alerts relevant to your current location.",
                    checked = preferences.locationBasedAlerts,
                    onCheckedChange = { enabled ->
                        coroutineScope.launch {
                            settingsDataStore.updateLocationBasedAlerts(enabled)
                        }
                    }
                )

                // EMERGENCY LOCATION SHARING
                SettingsSectionTitle("EMERGENCY LOCATION SHARING")

                SettingsToggleCard(
                    title = "Share Location During SOS",
                    description = "Include your location when sending an SOS message to rescuers or volunteers.",
                    checked = preferences.shareLocationWithSOS,
                    onCheckedChange = { enabled ->
                        coroutineScope.launch {
                            settingsDataStore.updateShareLocationWithSOS(enabled)
                        }
                    }
                )

                SettingsToggleCard(
                    title = "Include Coordinates",
                    description = "Attach your geographical coordinates to emergency messages.",
                    checked = preferences.includeCoordinates,
                    onCheckedChange = { enabled ->
                        coroutineScope.launch {
                            settingsDataStore.updateIncludeCoordinates(enabled)
                        }
                    }
                )

                // SAFETY INFORMATION
                SettingsSectionTitle("SAFETY INFORMATION")

                SettingsToggleCard(
                    title = "Nearby Emergency Shelters",
                    description = "Use your location to find nearby emergency shelters when this feature is available.",
                    checked = preferences.nearbyShelters,
                    onCheckedChange = { enabled ->
                        coroutineScope.launch {
                            settingsDataStore.updateNearbyShelters(enabled)
                        }
                    }
                )

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun SettingsSectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun SettingsToggleCard(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 1.dp
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange
            )
        }
    }
}
