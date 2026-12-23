package com.example.cycloneconnect.ui.screens.sidemenu

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.cycloneconnect.ui.theme.AppTopBar
import com.example.cycloneconnect.ui.theme.highContrastCardBorder

@Composable
fun PrivacyScreen(onBackClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = colors.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background)
        ) {
            // The status-bar area uses the same surface as the shared app bar.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface)
            ) {
                Spacer(modifier = Modifier.statusBarsPadding())
                AppTopBar(
                    title = "Privacy Policy",
                    navigationIcon = {
                        IconButton(onClick = onBackClick) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Go back",
                                tint = colors.onSurface
                            )
                        }
                    }
                )
            }

            // This background also extends behind the transparent system navigation bar.
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(colors.background)
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "CycloneConnect is a student research prototype intended to provide weather context, safety information and community-support features.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onBackground
                )

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = colors.secondaryContainer
                    ),
                    border = highContrastCardBorder()
                ) {
                    Text(
                        text = "Prototype notice: this in-app summary describes features present in the current project build. It is not a final legal privacy notice. Contact and data-retention arrangements must be confirmed before public release.",
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSecondaryContainer
                    )
                }

                PrivacySection(
                    title = "Information the app may process",
                    body = "• Account information when you sign in through Firebase Authentication / Google Sign-In.\n" +
                        "• Device location, only when location permission is granted and the app requests it for location-based features.\n" +
                        "• Volunteer registration details, including name, phone number, city/district and selected interests. The current prototype saves these details locally on this device using Room Database.\n" +
                        "• Assistance request details, which may include name, phone number, location, assistance type, priority, additional details and preferred date/time. These requests are also saved locally using Room Database."
                )

                PrivacySection(
                    title = "How information is used",
                    body = "Location coordinates support location-based features and requests for current weather conditions. Account information supports sign-in. Volunteer registration details are stored locally to retain the volunteer's submitted interests on this device. Assistance details are stored locally so the request can be viewed in the app. Saving either form locally does not mean it has been sent to volunteers, emergency services or a project server."
                )

                PrivacySection(
                    title = "Local storage and sharing",
                    body = "Volunteer registrations and assistance requests are stored in local Room databases on this device. In the current prototype, these records are not automatically uploaded to a project backend or transmitted to volunteers or emergency services. Protect access to your device. The project still needs to define and implement its final data-retention, export and deletion process before public release."
                )

                PrivacySection(
                    title = "Third-party services",
                    body = "The current project integrates Firebase Authentication, Google Sign-In, Open-Meteo weather services and external news services. When these features are used, relevant authentication, location or service requests may be sent to those providers and handled under their own privacy terms."
                )

                PrivacySection(
                    title = "Location permissions",
                    body = "You can deny location permission or change it later in Android Settings. Location-dependent features may be unavailable or may require you to choose a location manually. The app should request location only when a location-based feature needs it."
                )

                PrivacySection(
                    title = "Security",
                    body = "This is a student research prototype and is not a substitute for official emergency services. Do not enter passwords, payment details or other highly sensitive information into prototype forms. A complete production security review and confirmed backend practices are required before public deployment."
                )

                PrivacySection(
                    title = "Your choices",
                    body = "You can manage app permissions in Android Settings and sign out of your account from the app where that option is available. Locally saved volunteer and assistance records remain on this device unless removed through an implemented app feature or by clearing the app's data/uninstalling it. Account deletion and other privacy requests will require a verified project contact and a supported process."
                )

                PrivacySection(
                    title = "Contact",
                    body = "A project privacy contact has not yet been configured in this build. This section must be updated with an official project email address before public deployment."
                )

                Text(
                    text = "Last updated: December 2026 · CycloneConnect prototype",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PrivacySection(title: String, body: String) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = colors.onBackground
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant
        )
    }
}
