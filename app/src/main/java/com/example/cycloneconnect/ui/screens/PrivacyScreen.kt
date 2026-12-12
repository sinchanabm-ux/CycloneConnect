package com.example.cycloneconnect.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.cycloneconnect.ui.theme.AppTopBar

@Composable
fun PrivacyScreen(onBackClick: () -> Unit) {
    // The app uses edge-to-edge layout and AppTopBar has zero window insets.
    // Apply system-bar padding here so the title and content start below the
    // status bar and the last content remains above the navigation bar.
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        AppTopBar(
            title = "Privacy Policy",
            navigationIcon = {
                IconButton(onClick = onBackClick) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Go back"
                    )
                }
            }
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "CycloneConnect is a student research prototype intended to provide weather context, safety information and community-support features.",
                style = MaterialTheme.typography.bodyLarge
            )

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Text(
                    text = "Prototype notice: this in-app summary describes features present in the current project build. It is not a final legal privacy notice. Contact and data-retention arrangements must be confirmed before public release.",
                    modifier = Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }

            PrivacySection(
                title = "Information the app may process",
                body = "• Account information when you sign in or register through Firebase Authentication / Google Sign-In.\n" +
                    "• Device location, only when location permission is granted and the app requests it for location-based features.\n" +
                    "• City or district and other details typed into the volunteer-interest form. In this prototype, the form checks the entries locally and does not submit or store a registration."
            )

            PrivacySection(
                title = "How information is used",
                body = "Location coordinates are used to request current wind conditions and support map/location features. Account information supports sign-in. Information entered in forms is used to provide the relevant on-screen feature."
            )

            PrivacySection(
                title = "Third-party services",
                body = "The current project integrates Firebase Authentication, Google Sign-In, Open-Meteo weather services and external news services. When these features are used, relevant requests may be sent to those providers under their own privacy terms."
            )

            PrivacySection(
                title = "Location permissions",
                body = "You can deny location permission or change it later in Android Settings. Location-dependent features may be unavailable or may require you to choose a location manually."
            )

            PrivacySection(
                title = "Sharing and security",
                body = "This project does not currently document a complete production data-sharing, retention or deletion policy. Do not enter sensitive personal information into prototype forms. Production deployment requires a documented security review and confirmed backend practices."
            )

            PrivacySection(
                title = "Your choices",
                body = "You can manage app permissions in Android Settings and sign out of your account from the app where that option is available. For account deletion, data access or other privacy requests, a verified project contact and backend process must be provided before release."
            )

            PrivacySection(
                title = "Contact",
                body = "A project privacy contact has not yet been configured in this build. This section must be updated with an official project email address before public deployment."
            )

            Text(
                text = "Last updated: December 2026 · CycloneConnect prototype",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PrivacySection(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
