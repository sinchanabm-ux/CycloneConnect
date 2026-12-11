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
import com.example.cycloneconnect.data.preferences.OfflineConnectivityPreferences
import com.example.cycloneconnect.ui.theme.AppTopBar
import kotlinx.coroutines.launch

@Composable
fun OfflineConnectivitySettingsScreen(
    onBackClick: () -> Unit
) {
    val context = LocalContext.current

    val settingsDataStore = remember {
        SettingsDataStore(context.applicationContext)
    }

    val preferences by settingsDataStore.offlineConnectivityPreferences
        .collectAsState(initial = OfflineConnectivityPreferences())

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
                    title = "Offline & Connectivity",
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
                // OFFLINE RESOURCES
                OfflineSectionTitle("OFFLINE RESOURCES")

                OfflineToggleCard(
                    title = "Download Safety Guides",
                    description = "Keep cyclone preparedness and emergency safety guides available offline.",
                    checked = preferences.downloadGuides,
                    onCheckedChange = { enabled ->
                        coroutineScope.launch {
                            settingsDataStore.updateDownloadGuides(enabled)
                        }
                    }
                )

                OfflineToggleCard(
                    title = "Save Emergency Contacts Offline",
                    description = "Keep important emergency contact information accessible without internet.",
                    checked = preferences.saveEmergencyContacts,
                    onCheckedChange = { enabled ->
                        coroutineScope.launch {
                            settingsDataStore.updateSaveEmergencyContacts(enabled)
                        }
                    }
                )

                OfflineToggleCard(
                    title = "Enable Offline Access",
                    description = "Allow access to previously downloaded resources when you are offline.",
                    checked = preferences.offlineAccess,
                    onCheckedChange = { enabled ->
                        coroutineScope.launch {
                            settingsDataStore.updateOfflineAccess(enabled)
                        }
                    }
                )

                // CONNECTIVITY
                OfflineSectionTitle("CONNECTIVITY")

                OfflineToggleCard(
                    title = "Bluetooth Mesh Communication",
                    description = "Enable your preference for using Bluetooth mesh communication during network outages.",
                    checked = preferences.bluetoothMesh,
                    onCheckedChange = { enabled ->
                        coroutineScope.launch {
                            settingsDataStore.updateBluetoothMesh(enabled)
                        }
                    }
                )

                OfflineToggleCard(
                    title = "Allow Device Discovery",
                    description = "Allow CycloneConnect to discover nearby devices for mesh communication.",
                    checked = preferences.deviceDiscovery,
                    onCheckedChange = { enabled ->
                        coroutineScope.launch {
                            settingsDataStore.updateDeviceDiscovery(enabled)
                        }
                    }
                )

                OfflineToggleCard(
                    title = "Automatically Reconnect",
                    description = "Allow automatic reconnection to available mesh devices.",
                    checked = preferences.autoReconnect,
                    onCheckedChange = { enabled ->
                        coroutineScope.launch {
                            settingsDataStore.updateAutoReconnect(enabled)
                        }
                    }
                )

                // DATA & STORAGE
                OfflineSectionTitle("DATA & STORAGE")

                OfflineToggleCard(
                    title = "Download on Wi-Fi Only",
                    description = "Restrict automatic resource downloads to Wi-Fi connections.",
                    checked = preferences.wifiOnlyDownloads,
                    onCheckedChange = { enabled ->
                        coroutineScope.launch {
                            settingsDataStore.updateWifiOnlyDownloads(enabled)
                        }
                    }
                )

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun OfflineSectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun OfflineToggleCard(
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
