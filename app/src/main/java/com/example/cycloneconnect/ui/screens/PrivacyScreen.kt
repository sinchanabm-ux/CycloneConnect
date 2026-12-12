package com.example.cycloneconnect.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.cycloneconnect.ui.theme.AppTopBar

@Composable
fun PrivacyScreen(onBackClick: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize()) {
        AppTopBar(
            title = "Privacy Policy",
            navigationIcon = {
                IconButton(onClick = onBackClick) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Go back")
                }
            }
        )
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                "CycloneConnect is a student research prototype intended to provide weather context, safety information and community-support features.",
                style = MaterialTheme.typography.bodyLarge
            )
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                Text(
                    "Prototype notice: this in-app summary describes features present in the current project build. It is not a final legal privacy notice. Contact and data-retention arrangements must be confirmed before public release.",
                    modifier = Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            PrivacySection("Information the app may process",
                "• Account information when you sign in or register through Firebase Authentication / Google Sign-In.\n" +
                "• Device location, only when location permission is granted and the app requests it for location-based features.\n" +
                "• City or district and other details typed into the volunteer-interest form. In this prototype, the form checks the entries locally and does not submit or store a registration.")
            PrivacySection("How information is used",
                "Location coordinates are used to request current wind conditions and support map/location features. Account information supports sign-in. Information entered in forms is used to provide the relevant on-screen feature.")
            PrivacySection("Third-party services",
                "The current project integrates Firebase Authentication, Google Sign-In, Open-Meteo weather services and external news services. When these features are used, relevant requests may be sent to those providers under their own privacy terms.")
            PrivacySection("Location permissions",
                "You can deny location permission or change it later in Android Settings. Location-dependent features may be unavailable or may require you to choose a location manually.")
            PrivacySection("Sharing and security",
                "This project does not currently document a complete production data-sharing, retention or deletion policy. Do not enter sensitive personal information into prototype forms. Production deployment requires a documented security review and confirmed backend practices.")
            PrivacySection("Your choices",
                "You can manage app permissions in Android Settings and sign out of your account from the app where that option is available. For account deletion, data access or other privacy requests, a verified project contact and backend process must be provided before release.")
            PrivacySection("Contact",
                "A project privacy contact has not yet been configured in this build. This section must be updated with an official project email address before public deployment.")
            Text(
                "Last updated: December 2026 · CycloneConnect prototype",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PrivacySection(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
