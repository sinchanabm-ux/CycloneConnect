package com.example.cycloneconnect.ui.screens.sidemenu

import com.example.cycloneconnect.ui.components.LinkedText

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
fun PrivacyScreen(onBackClick: () -> Unit, onNavigate: (String) -> Unit) {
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
                    text = "Last updated: January 2027 · CycloneConnect prototype",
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
                            text = "• Nearby CycloneConnect phones can read a Bluetooth SOS, including any location in it.\n• When you are signed in, contacts sync to the cloud. Volunteer and assistance forms you allow us to contact you about are uploaded too.\n• Deleting your account does not remove data held by the demo server or other phones. See “Keeping and deleting data”.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSecondaryContainer
                        )
                    }
                }

                PrivacySection(
                    onNavigate = onNavigate,
                    title = "Who we are",
                    body = "CycloneConnect is a student research prototype by a team at BMS College of Engineering, Bengaluru. It is not an official warning or emergency service. In an emergency, call 112."
                )

                PrivacySection(
                    onNavigate = onNavigate,
                    title = "Information we process",
                    body = "• Account: your name, email address and sign-in method (Firebase Authentication or Google Sign-In).\n• Emergency contacts: names, phone numbers and relationships you add.\n• SOS messages: text, priority, time and, if allowed, location.\n• Location: for weather, maps and SOS.\n• Volunteer and assistance forms: name, phone number, location, skills or needs, dates and notes you enter."
                )

                PrivacySection(
                    onNavigate = onNavigate,
                    title = "How we use it",
                    body = "To sign you in, sync contacts, show local weather and maps, prioritise and send SOS messages, and let the project’s administrators handle volunteer and assistance records. SOS priority is worked out on your phone."
                )

                PrivacySection(
                    onNavigate = onNavigate,
                    title = "Where it is stored",
                    body = "• Contacts: on your phone, and in Google Cloud Firestore when you are signed in.\n• Volunteer and assistance forms: on your phone. If you are signed in and agree to be contacted, a copy is uploaded to Firestore, where administrators can see it. Guest entries stay on your phone.\n• SOS: on your phone, on nearby phones that receive it, and on the project’s demo server if uploaded.\n• Android backup excludes the app’s data."
                )

                PrivacySection(
                    onNavigate = onNavigate,
                    title = "When information is shared",
                    body = "• Bluetooth SOS: nearby CycloneConnect phones can read it and pass it on, even after you leave the SOS screen. All copies of the app share the encryption key, so do not include sensitive details.\n• SOS upload: only the project’s administrators can view or delete records on the demo server. A receipt does not mean help has been sent.\n• Service providers: Google (sign-in, database, news, place names), Open-Meteo (weather) and OpenFreeMap (maps) receive what their requests need, such as location or IP address."
                )

                PrivacySection(
                    onNavigate = onNavigate,
                    title = "Keeping and deleting data",
                    body = "You can delete your account in Settings → Account Security. This removes your sign-in, cloud contacts, uploaded volunteer and assistance records, this account’s records on this phone, and all SOS records on this phone.\n\nIt does not remove SOS records on the server or other phones, assignment records made by administrators, or backup files you saved. Contact the team about these. A contact deleted individually is only marked as deleted in the cloud."
                )

                PrivacySection(
                    onNavigate = onNavigate,
                    title = "Your choices",
                    body = "• Turn off Use Device Location or Share Location During SOS in Settings → Location & Safety.\n• Withdraw permissions in Android Settings.\n• Skip optional forms, use the app as a guest or sign out.\n• Ask the team to access, correct or delete your data."
                )

                PrivacySection(
                    onNavigate = onNavigate,
                    title = "Security",
                    body = "Firestore access rules limit who can read cloud records, and Bluetooth messages are encrypted with a shared key. Contact backups are protected by a password you choose. This prototype has not had a professional security audit."
                )

                PrivacySection(
                    onNavigate = onNavigate,
                    title = "Children",
                    body = "The app is not designed for children to use without a parent or guardian."
                )

                PrivacySection(
                    onNavigate = onNavigate,
                    title = "Changes and contact",
                    body = "We will update the date above when this policy changes. For privacy requests, email sinchanabm.cd24@bmsce.ac.in. You can report bugs at github.com/sinchanabm-ux/cycloneconnect/issues, which is public, so do not post personal information there."
                )

            }
        }
    }
}

@Composable
private fun PrivacySection(title: String, body: String, onNavigate: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = colors.onBackground
        )
        LinkedText(body, MaterialTheme.typography.bodyMedium, colors.onSurfaceVariant, onNavigate)
    }
}