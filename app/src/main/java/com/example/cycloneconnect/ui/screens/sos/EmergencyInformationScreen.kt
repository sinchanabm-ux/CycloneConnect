package com.example.cycloneconnect.ui.screens.sos

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.cycloneconnect.ui.theme.AppTopBar

private data class EmergencySection(val title: String, val content: String)

@Composable
fun EmergencyInformationScreen(onBackClick: () -> Unit) {
    val sections = listOf(
        EmergencySection("BEFORE A CYCLONE", "• Follow official weather bulletins and local evacuation instructions.\n• Keep drinking water, essential medicines, a torch, batteries, a power bank and important documents in a ready-to-carry emergency kit.\n• Charge phones and keep emergency contacts written down.\n• Know the nearest officially designated evacuation shelter and the safest route.\n• Secure loose outdoor objects only when it is safe to do so. Do not take risks to protect property."),
        EmergencySection("DURING A CYCLONE", "• Stay indoors in a sturdy building, away from windows and glass.\n• Do not go outside during a temporary lull; dangerous conditions may return.\n• Avoid coastal areas, beaches, flooded roads, rivers and fallen power lines.\n• Switch off electricity if instructed by authorities and it is safe to do so.\n• Use phones for essential communication and follow verified official updates."),
        EmergencySection("AFTER A CYCLONE", "• Wait for the official all-clear before going outside or returning home.\n• Treat fallen wires and damaged electrical equipment as dangerous; keep away and report them.\n• Avoid floodwater, which may conceal hazards or be contaminated.\n• Use safe or treated drinking water and seek medical help if needed.\n• Photograph property damage only when it is safe; follow local authority guidance."),
        EmergencySection("EVACUATION AND SHELTERS", "If authorities order evacuation, leave promptly using the recommended route. Take essential medicines, identification, water and a charged phone. Assist children, older adults and people who need mobility support where it is safe. Use only shelters identified by local authorities."),
        EmergencySection("IMPORTANT INDIA HELPLINES", "112 — Integrated emergency response (police, fire and medical assistance).\n1070 — Relief Commissioner / disaster-related assistance (availability and routing can vary by state).\n1077 — District disaster control room in many districts; confirm the number for your district.\n101 — Fire services.\n102 — National ambulance service.\n011-24363260 — National Disaster Response Force headquarters.")
    )
    val expanded = remember { mutableStateMapOf(0 to true) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).statusBarsPadding())
                AppTopBar(
                    title = "Emergency Information",
                    navigationIcon = {
                        IconButton(onClick = onBackClick) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Go back")
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(innerPadding).navigationBarsPadding()
                .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Spacer(Modifier.height(4.dp))
            Text("Stay prepared and stay safe", style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
            Text("Quick guidance for before, during and after a cyclone. Expand each section to read the steps.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("If you are in immediate danger", fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onErrorContainer)
                    Text("Call 112, India's integrated emergency response number. Follow instructions from local authorities and official IMD advisories.",
                        color = MaterialTheme.colorScheme.onErrorContainer)
                }
            }

            sections.forEachIndexed { index, section ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        TextButton(
                            onClick = { expanded[index] = !(expanded[index] ?: false) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(section.title, modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface)
                            Icon(
                                imageVector = if (expanded[index] == true) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = if (expanded[index] == true) "Collapse section" else "Expand section",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (expanded[index] == true) {
                            Text(section.content, style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                }
            }

            Text(
                "These are general preparedness notes, not a live warning service. Numbers and local arrangements can change. Verify district contacts and always follow the latest instructions from IMD, NDMA and local authorities.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        }
    }
}
