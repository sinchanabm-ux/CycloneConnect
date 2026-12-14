package com.example.cycloneconnect.ui.screens.sos

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.foundation.BorderStroke
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.cycloneconnect.ui.theme.AppTopBar

private data class EmergencySection(val title: String, val content: String)

@Composable
fun EmergencyInformationScreen(onBackClick: () -> Unit) {
    val sections = listOf(
        EmergencySection("Before a cyclone", "• Follow official weather bulletins and local evacuation instructions.\n• Keep drinking water, essential medicines, a torch, batteries, a power bank and important documents in a ready-to-carry emergency kit.\n• Charge phones and keep emergency contacts written down.\n• Know the nearest officially designated evacuation shelter and the safest route.\n• Secure loose outdoor objects only when it is safe to do so. Do not take risks to protect property."),
        EmergencySection("During a cyclone", "• Stay indoors in a sturdy building, away from windows and glass.\n• Do not go outside during a temporary lull; dangerous conditions may return.\n• Avoid coastal areas, beaches, flooded roads, rivers and fallen power lines.\n• Switch off electricity if instructed by authorities and it is safe to do so.\n• Use phones for essential communication and follow verified official updates."),
        EmergencySection("After a cyclone", "• Wait for the official all-clear before going outside or returning home.\n• Treat fallen wires and damaged electrical equipment as dangerous; keep away and report them.\n• Avoid floodwater, which may conceal hazards or be contaminated.\n• Use safe or treated drinking water and seek medical help if needed.\n• Photograph property damage only when it is safe; follow local authority guidance."),
        EmergencySection("Evacuation and shelters", "If authorities order evacuation, leave promptly using the recommended route. Take essential medicines, identification, water and a charged phone. Assist children, older adults and people who need mobility support where it is safe. Use only shelters identified by local authorities."),
        EmergencySection("Important India helplines", "112 — Integrated emergency response (police, fire and medical assistance).\n1070 — Relief Commissioner / disaster-related assistance (availability and routing can vary by state).\n1077 — District disaster control room in many districts; confirm the number for your district.\n101 — Fire services.\n102 — National ambulance service.\n011-24363260 — National Disaster Response Force headquarters.")
    )
    val expanded = remember { mutableStateMapOf<Int, Boolean>() }
    var searchQuery by remember { mutableStateOf("") }
    val filteredSections = sections.filter { section ->
        section.title.contains(searchQuery, ignoreCase = true) ||
            section.content.contains(searchQuery, ignoreCase = true)
    }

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
            Text(
                "Stay prepared and stay safe",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                "Quick guidance for before, during and after a cyclone. Search or choose a section to read more.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Search emergency information") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                shape = RoundedCornerShape(14.dp)
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outline
                ),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer
                )
            ) {
                Column(
                    Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        "In immediate danger?",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Text(
                        "Call 112 in India. Follow local authorities and official IMD advisories.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }

            if (filteredSections.isEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant
                    ),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                ) {
                    Text(
                        "No matching information. Try another search term.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }

            filteredSections.forEach { section ->
                val originalIndex = sections.indexOf(section)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant
                    ),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable {
                                expanded[originalIndex] = !(expanded[originalIndex] ?: false)
                            },
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                section.title,
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Icon(
                                imageVector = if (expanded[originalIndex] == true) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = if (expanded[originalIndex] == true) "Collapse section" else "Expand section",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (expanded[originalIndex] == true) {
                            Text(
                                section.content,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 12.dp)
                            )
                        }
                    }
                }
            }

            Text(
                "These are general preparedness notes, not a live warning service. Numbers and local arrangements can change. Verify district contacts and follow the latest instructions from IMD, NDMA and local authorities.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        }
    }
}
