package com.example.cycloneconnect.ui.screens.sidemenu

import com.example.cycloneconnect.ui.components.LinkedText

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.example.cycloneconnect.BuildConfig
import com.example.cycloneconnect.ui.theme.AppTopBar
import com.example.cycloneconnect.ui.theme.highContrastCardBorder

private data class HelpTopic(
    val question: String,
    val answer: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpSupportScreen(
    onBackClick: () -> Unit,
    onNavigate: (String) -> Unit
) {
    val context = LocalContext.current

    var searchQuery by remember { mutableStateOf("") }
    var expandedIndex by remember { mutableIntStateOf(-1) }

    val faqs = listOf(
        HelpTopic(
            "How does CycloneConnect work?",
            "It brings together weather and wind information, a cyclone map, regional news, emergency contacts and SOS tools. It is a prototype, not an official warning service."
        ),
        HelpTopic(
            "How do I get weather and cyclone updates?",
            "Open the Home screen with an internet connection. Allow location, or search for another place. Wind forecasts also need the project server and are demonstrations only."
        ),
        HelpTopic(
            "What works offline?",
            "Saved contacts, Bluetooth SOS and previously saved information remain available. Live weather, news, forecasts and cloud sync need internet."
        ),
        HelpTopic(
            "How do I send an SOS?",
            "Open SOS, describe the emergency and send. For immediate danger, call 112 first. Saving or uploading an SOS does not alert official responders."
        ),
        HelpTopic(
            "How does Bluetooth SOS work?",
            "Nearby phones running CycloneConnect can receive your message and pass it on, including while you are on another screen. Delivery is not guaranteed. You can reply “Help is coming”, or mark yourself safe with “I’m safe now”."
        ),
        HelpTopic(
            "Why is Bluetooth SOS not working?",
            "Turn Bluetooth on, grant the requested permissions (and turn Location on if asked), check that relaying is not paused, and stay close to the other phone."
        ),
        HelpTopic(
            "How do I stop sharing my location?",
            "Go to Settings → Location & Safety. You can turn off Use Device Location and Share Location During SOS separately."
        ),
        HelpTopic(
            "How do I back up my contacts?",
            "In Contacts, choose Create Encrypted Backup and set a password. Use Restore Encrypted Backup to recover them. Keep the password safe."
        ),
        HelpTopic(
            "How do I volunteer or request assistance?",
            "Fill in the volunteer or assistance form. If you are signed in and agree to be contacted, it uploads when you are online. This does not guarantee a response."
        ),
        HelpTopic(
            "Can I make text easier to read?",
            "In Settings → Accessibility you can change Text Size, turn on High Contrast and Reduce Animations."
        ),
        HelpTopic(
            "What is Force Offline Mode?",
            "In Settings → Offline & Connectivity, it makes the app behave as if there is no internet. Turn it off to resume online features."
        ),
        HelpTopic(
            "How do I create or delete an account?",
            "Create one from My Profile → Create Account. Delete it in Settings → Account Security. Some records are kept; see the Privacy Policy."
        ),
        HelpTopic(
            "Are cyclone predictions official warnings?",
            "No. They are experimental. Always follow advisories from the India Meteorological Department and local disaster-management authorities."
        )
    )

    val filteredFaqs = faqs.filter {
        it.question.contains(searchQuery, ignoreCase = true) ||
                it.answer.contains(searchQuery, ignoreCase = true)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .statusBarsPadding()
                )

                AppTopBar(
                    title = "Help & Support",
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
        }
    ) { innerPadding ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {

            Spacer(modifier = Modifier.height(12.dp))

            // Introduction
            Text(
                text = "How can we help you?",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Find answers to common questions " +
                        "or get assistance with CycloneConnect.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Search bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = {
                    searchQuery = it
                    expandedIndex = -1
                },
                modifier = Modifier.fillMaxWidth(),
                placeholder = {
                    Text("Search for help...")
                },
                leadingIcon = {
                    Icon(
                        Icons.Default.Search,
                        contentDescription = "Search"
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                searchQuery = ""
                                expandedIndex = -1
                            }
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Clear search"
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp)
            )

            Spacer(modifier = Modifier.height(24.dp))

            // FAQ section
            Text(
                text = "Frequently Asked Questions",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (filteredFaqs.isEmpty()) {
                Text(
                    text = "No matching questions found.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            }

            filteredFaqs.forEachIndexed { index, faq ->

                HelpFAQItem(
                    question = faq.question,
                    answer = faq.answer,
                    onNavigate = onNavigate,
                    expanded = expandedIndex == index,
                    onClick = {
                        expandedIndex =
                            if (expandedIndex == index) -1 else index
                    }
                )

                Spacer(modifier = Modifier.height(10.dp))
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Contact support
            Text(
                text = "Still need help?",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(modifier = Modifier.height(12.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(
                    defaultElevation = 1.dp
                ),
                border = highContrastCardBorder()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {

                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Email,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "Email Support",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )

                            Text(
                                text = "Contact us for technical assistance.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Button(
                        onClick = {
                            val intent = Intent(
                                Intent.ACTION_SENDTO
                            ).apply {
                                data = "mailto:sinchanabm.cd24@bmsce.ac.in".toUri()
                                putExtra(
                                    Intent.EXTRA_SUBJECT,
                                    "CycloneConnect Support Request"
                                )
                            }

                            runCatching {
                                context.startActivity(intent)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            Icons.Default.Email,
                            contentDescription = null
                        )

                        Spacer(modifier = Modifier.width(8.dp))

                        Text("Contact Support")
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Emergency disclaimer
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor =
                        MaterialTheme.colorScheme.errorContainer
                ),
                border = highContrastCardBorder()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        Icons.Default.Warning,
                        contentDescription = "Emergency notice",
                        tint = MaterialTheme.colorScheme.onErrorContainer
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    Column {
                        Text(
                            text = "Emergency Notice",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = "CycloneConnect is not a replacement " +
                                    "for official emergency services. " +
                                    "In life-threatening situations, " +
                                    "contact local emergency authorities " +
                                    "and follow official disaster-management " +
                                    "advisories.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_DIAL, "tel:112".toUri())
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                            ),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.6f)
                            )
                        ) {
                            Text("Call 112")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Footer
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "CycloneConnect",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )

            Text(
                text = "Connect with care • Version ${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

// Reusable FAQ component
@Composable
private fun HelpFAQItem(
    question: String,
    answer: String,
    expanded: Boolean,
    onNavigate: (String) -> Unit,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 1.dp
        ),
        border = highContrastCardBorder()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(16.dp)
        ) {

            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = question,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )

                Icon(
                    imageVector = if (expanded) {
                        Icons.Default.ExpandLess
                    } else {
                        Icons.Default.ExpandMore
                    },
                    contentDescription = if (expanded) {
                        "Collapse answer"
                    } else {
                        "Expand answer"
                    },
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            if (expanded) {
                Spacer(modifier = Modifier.height(12.dp))

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant
                )

                Spacer(modifier = Modifier.height(12.dp))

                LinkedText(
                    answer,
                    MaterialTheme.typography.bodyMedium,
                    MaterialTheme.colorScheme.onSurfaceVariant,
                    onNavigate
                )
            }
        }
    }
}