package com.example.cycloneconnect.ui.screens.sidemenu

import androidx.compose.foundation.shape.RoundedCornerShape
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
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Text(
                    text = "Last updated: December 2026 · CycloneConnect prototype",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant
                )

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = colors.secondaryContainer),
                    border = highContrastCardBorder()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Key points",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSecondaryContainer
                        )
                        Text(
                            text = "• Nearby CycloneConnect users can read an SOS you send by Bluetooth, including your location.\n" +
                                    "• Your emergency contacts sync to the cloud under your account.\n" +
                                    "• The app reads your location only with your permission.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSecondaryContainer
                        )
                    }
                }

                PrivacySection(
                    title = "Who we are",
                    body = "CycloneConnect is a student research prototype by a team at BMS College of Engineering, Bengaluru. It is not an official warning or emergency service. In an emergency, call 112."
                )

                PrivacySection(
                    title = "Information we process",
                    body = "• Account: your name, email address and sign-in details, handled by Firebase Authentication or Google Sign-In.\n• Emergency contacts: names, phone numbers and relationships you add.\n• SOS messages: your text, its priority, time and, if available, your location.\n• Location: used for weather, maps and SOS when you allow it.\n• Volunteer and assistance forms: the details you enter."
                )

                PrivacySection(
                    title = "How we use it",
                    body = "To sign you in, sync your contacts, show local weather and maps, prioritise and send SOS messages, and keep your form entries. SOS priority is worked out on your phone."
                )

                PrivacySection(
                    title = "Where it is stored",
                    body = "Contacts are stored on your phone and synced to Google Cloud Firestore under your account. SOS records, volunteer registrations and assistance requests are stored on your phone. The app excludes its databases, preferences and files from Android backup."
                )

                PrivacySection(
                    title = "When information is shared",
                    body = "• Bluetooth SOS: your message and location are sent to nearby CycloneConnect phones, which can read them and pass them on. The encryption key is shared by all copies of the app, so do not include sensitive details.\n• SOS upload: your SOS is sent to the project's demo server. A receipt does not mean help has been sent.\n• Service providers: Google (sign-in, database, news, place names), Open-Meteo (weather) and OpenFreeMap (maps) receive what their requests need, such as location or your IP address, under their own policies."
                )

                PrivacySection(
                    title = "Keeping and deleting data",
                    body = "Data stays until it is removed. A deleted contact is marked as deleted, and a copy can remain in cloud storage. Clearing app data or uninstalling removes data from your phone, but not from your account, the cloud, the server or other phones."
                )

                PrivacySection(
                    title = "Your choices",
                    body = "You can refuse or withdraw permissions in Android Settings, avoid optional forms, and sign out. To ask about access, correction or deletion, contact the team."
                )

                PrivacySection(
                    title = "Security",
                    body = "We use account-based access rules for cloud contacts and encrypt Bluetooth messages. No system is completely secure, and this prototype has not had a professional security audit."
                )

                PrivacySection(
                    title = "Children",
                    body = "The app is not designed for children to use without a parent or guardian."
                )

                PrivacySection(
                    title = "Changes and contact",
                    body = "We will update the date below when this policy changes. Reach the team at github.com/sinchanabm-ux/cycloneconnect/issues. Issues are public, so do not post personal information there."
                )

            }
        }
    }
}

@Composable
private fun PrivacySection(title: String, body: String) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
