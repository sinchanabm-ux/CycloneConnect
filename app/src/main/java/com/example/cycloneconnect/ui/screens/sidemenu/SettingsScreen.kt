
package com.example.cycloneconnect.ui.screens.sidemenu

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBackClick: () -> Unit,
    onSettingClick: (String) -> Unit
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Settings",
                        fontWeight = FontWeight.Bold
                    )
                },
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
    ) { innerPadding ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {

            Text(
                text = "Customize your CycloneConnect experience.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // CYCLONECONNECT
            SettingsSectionTitle("CYCLONECONNECT")

            SettingsNavigationRow(
                icon = Icons.Default.Warning,
                title = "Cyclone Alert Preferences",
                description = "Warning levels, updates and alert sounds",
                onClick = {
                    onSettingClick("cyclone_alerts")
                }
            )

            SettingsNavigationRow(
                icon = Icons.Default.LocationOn,
                title = "Location & Safety",
                description = "Location sharing and emergency preferences",
                onClick = {
                    onSettingClick("location_safety")
                }
            )

            SettingsNavigationRow(
                icon = Icons.Default.Bluetooth,
                title = "Offline & Connectivity",
                description = "Offline resources and Bluetooth mesh",
                onClick = {
                    onSettingClick("offline_connectivity")
                }
            )

            // GENERAL PREFERENCES
            SettingsSectionTitle("GENERAL PREFERENCES")

            SettingsNavigationRow(
                icon = Icons.Default.Language,
                title = "Language",
                description = "Choose your preferred app language",
                onClick = {
                    onSettingClick("language")
                }
            )

            SettingsNavigationRow(
                icon = Icons.Default.Accessibility,
                title = "Accessibility",
                description = "Text size and readability options",
                onClick = {
                    onSettingClick("accessibility")
                }
            )

            // ACCOUNT
            SettingsSectionTitle("ACCOUNT")

            SettingsNavigationRow(
                icon = Icons.Default.Security,
                title = "Account Security",
                description = "Password and account protection",
                onClick = {
                    onSettingClick("account_security")
                }
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "CycloneConnect",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}

@Composable
private fun SettingsSectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun SettingsNavigationRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(26.dp)
            )

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )

                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = "Open $title",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
