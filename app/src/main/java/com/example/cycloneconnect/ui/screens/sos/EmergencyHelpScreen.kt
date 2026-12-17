package com.example.cycloneconnect.ui.screens.sos

import android.content.Intent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.cycloneconnect.navigation.AppRoutes
import com.example.cycloneconnect.ui.theme.AppTopBar
import com.example.cycloneconnect.ui.theme.emergencyRed
import com.example.cycloneconnect.ui.theme.onEmergencyRed
import androidx.compose.foundation.BorderStroke
import androidx.core.net.toUri

@Composable
fun EmergencyHelpScreen(
    onBackClick: () -> Unit,
    onNavigate: (String) -> Unit
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
    ) {

        // Status bar background
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .statusBarsPadding()
        )

        // Shared app bar
        AppTopBar(
            title = "Emergency Services",
            navigationIcon = {
                IconButton(onClick = onBackClick) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Go back"
                    )
                }
            }
        )

        // Scrollable screen content
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {

            Text(
                text = "Access emergency assistance, safety information and your support network.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(28.dp))

            // SINGLE CIRCULAR EMERGENCY SOS BUTTON
            Surface(
                onClick = {
                    onNavigate(AppRoutes.SOS)
                },
                modifier = Modifier
                    .size(180.dp)
                    .align(Alignment.CenterHorizontally),
                shape = CircleShape,
                border = BorderStroke(
                    2.dp,
                    MaterialTheme.colorScheme.outlineVariant
                ),
                color = emergencyRed,
                contentColor = onEmergencyRed,
                shadowElevation = 6.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "SOS",
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.ExtraBold
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = "Emergency Help",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "Request help during an emergency",
                        style = MaterialTheme.typography.labelSmall,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Button(
                onClick = {
                    context.startActivity(Intent(Intent.ACTION_DIAL, "tel:112".toUri()))
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = emergencyRed,
                    contentColor = onEmergencyRed
                )
            ) {
                Text("Call 112 — Emergency Helpline")
            }

            Spacer(modifier = Modifier.height(32.dp))

            // RESOURCE SECTION
            Text(
                text = "Emergency Resources",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )

            Spacer(modifier = Modifier.height(14.dp))

            EmergencyResourceCard(
                title = "Offline SOS via Bluetooth",
                description = "Automatically receive or send an SOS to a nearby phone",
                icon = Icons.Default.Bluetooth,
                onClick = { onNavigate(AppRoutes.BLE_SOS) }
            )

            Spacer(modifier = Modifier.height(12.dp))

            EmergencyResourceCard(
                title = "Emergency Information",
                description = "Safety instructions and preparedness",
                icon = Icons.AutoMirrored.Filled.MenuBook,
                onClick = {
                    onNavigate(AppRoutes.EMERGENCY)
                }
            )

            Spacer(modifier = Modifier.height(12.dp))

            EmergencyResourceCard(
                title = "Family & Friends",
                description = "Your important emergency contacts",
                icon = Icons.Default.People,
                onClick = {
                    onNavigate(AppRoutes.FAMILY)
                }
            )

            Spacer(modifier = Modifier.height(12.dp))

            EmergencyResourceCard(
                title = "Volunteer Assistance",
                description = "Connect with relief volunteers",
                icon = Icons.Default.VolunteerActivism,
                onClick = {
                    onNavigate(AppRoutes.VOLUNTEER_ASSISTANCE)
                }
            )

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
fun EmergencyResourceCard(
    title: String,
    description: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant
        ),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primary
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 5.dp
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 17.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {

            // CIRCULAR ICON BACKGROUND
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(
                        color = MaterialTheme.colorScheme.onPrimary.copy(
                            alpha = 0.15f
                        ),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(25.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            // CARD TEXT
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimary
                )

                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimary.copy(
                        alpha = 0.85f
                    )
                )
            }

            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = "Open $title",
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(26.dp)
            )
        }
    }
}
