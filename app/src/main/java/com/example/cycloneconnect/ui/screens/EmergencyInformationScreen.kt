package com.example.cycloneconnect.ui.screens

import androidx.compose.foundation.background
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
fun EmergencyInformationScreen(onBackClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
    ) {
        // MainActivity uses edge-to-edge layout, and AppTopBar intentionally
        // has zero window insets, so add the status-bar space explicitly.
        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .statusBarsPadding()
        )

        AppTopBar(
            title = "Emergency Information",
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
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "If you are in immediate danger",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Text(
                        text = "Call 112, India's integrated emergency response number. Follow instructions from local authorities and official IMD advisories.",
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }

            SafetySection(
                "BEFORE A CYCLONE",
                "• Follow official weather bulletins and local evacuation instructions.\n" +
                    "• Keep drinking water, essential medicines, a torch, batteries, a power bank and important documents in a ready-to-carry emergency kit.\n" +
                    "• Charge phones and keep emergency contacts written down.\n" +
                    "• Know the nearest officially designated evacuation shelter and the safest route.\n" +
                    "• Secure loose outdoor objects only when it is safe to do so. Do not take risks to protect property."
            )

            SafetySection(
                "DURING A CYCLONE",
                "• Stay indoors in a sturdy building, away from windows and glass.\n" +
                    "• Do not go outside during a temporary lull; dangerous conditions may return.\n" +
                    "• Avoid coastal areas, beaches, flooded roads, rivers and fallen power lines.\n" +
                    "• Switch off electricity if instructed by authorities and it is safe to do so.\n" +
                    "• Use phones for essential communication and follow verified official updates."
            )

            SafetySection(
                "AFTER A CYCLONE",
                "• Wait for the official all-clear before going outside or returning home.\n" +
                    "• Treat fallen wires and damaged electrical equipment as dangerous; keep away and report them.\n" +
                    "• Avoid floodwater, which may conceal hazards or be contaminated.\n" +
                    "• Use safe or treated drinking water and seek medical help if needed.\n" +
                    "• Photograph property damage only when it is safe; follow local authority guidance."
            )

            SafetySection(
                "EVACUATION AND SHELTERS",
                "If authorities order evacuation, leave promptly using the recommended route. Take essential medicines, identification, water and a charged phone. Assist children, older adults and people who need mobility support where it is safe. Use only shelters identified by local authorities."
            )

            SafetySection(
                "IMPORTANT INDIA HELPLINES",
                "112 — Integrated emergency response (police, fire and medical assistance).\n" +
                    "1070 — Relief Commissioner / disaster-related assistance (availability and routing can vary by state).\n" +
                    "1077 — District disaster control room in many districts; confirm the number for your district.\n" +
                    "101 — Fire services.\n" +
                    "102 — National ambulance service.\n" +
                    "011-24363260 — National Disaster Response Force headquarters."
            )

            Text(
                text = "These are general preparedness notes, not a live warning service. Numbers and local arrangements can change. Verify district contacts and always follow the latest instructions from IMD, NDMA and local authorities.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SafetySection(title: String, body: String) {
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
