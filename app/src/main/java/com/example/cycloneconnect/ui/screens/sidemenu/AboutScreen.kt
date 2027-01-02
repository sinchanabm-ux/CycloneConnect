package com.example.cycloneconnect.ui.screens.sidemenu

import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import com.example.cycloneconnect.BuildConfig
import com.example.cycloneconnect.R
import com.example.cycloneconnect.ui.theme.AppTopBar
import com.example.cycloneconnect.ui.theme.highContrastCardBorder

@Composable
fun AboutScreen(
    onBackClick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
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
                title = "About",
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Go back"
                        )
                    }
                }
            )

            // Scrollable page content
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // App identity
                Image(
                    painter = painterResource(R.drawable.cyclone_connect_logo),
                    contentDescription = "CycloneConnect logo",
                    modifier = Modifier.size(150.dp)
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "CycloneConnect",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Text(
                    text = "Version ${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Stay informed. Stay prepared. Stay connected.",
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.primary
                )

                Spacer(modifier = Modifier.height(28.dp))

                // About the application
                AboutSection(title = "About the application") {
                    Text(
                        text = "CycloneConnect explores how satellite-based " +
                                "cyclone prediction and mobile technology can " +
                                "support disaster preparedness, awareness, " +
                                "and emergency response.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // App capabilities
                AboutSection(title = "What CycloneConnect offers") {
                    AboutFeature(
                        title = "Weather and Cyclone Information",
                        description = "Current wind conditions, 3, 6 and 9 hour wind forecasts from Open-Meteo and a cyclone map with a demo track."
                    )

                    AboutFeature(
                        title = "Emergency SOS",
                        description = "On-device priority, Bluetooth relay and quick access to 112."
                    )

                    AboutFeature(
                        title = "Family and Contacts",
                        description = "Emergency contacts with offline access, cloud sync and encrypted backup."
                    )

                    AboutFeature(
                        title = "Community Support",
                        description = "Volunteer registration, assistance requests, charities and regional news."
                    )

                    AboutFeature(
                        title = "Accessibility",
                        description = "Dark mode, text size, high contrast and reduced animations."
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                AboutSection(title = "Who built it") {
                    Text(
                        text = "A student research team at BMS College of Engineering, Bengaluru.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                AboutSection(title = "Data and services") {
                    val linkStyles = TextLinkStyles(
                        SpanStyle(
                            color = MaterialTheme.colorScheme.primary,
                            textDecoration = TextDecoration.Underline
                        )
                    )
                    Text(
                        text = buildAnnotatedString {
                            fun link(label: String, url: String) =
                                withLink(LinkAnnotation.Url(url, linkStyles)) { append(label) }

                            append("Weather: ")
                            link("Open-Meteo", "https://open-meteo.com/")
                            append(". Maps: ")
                            link("OpenFreeMap", "https://openfreemap.org/")
                            append(". News: ")
                            link("Google News", "https://rss.app/rss-feed/google-news-rss-feed")
                            append(". Sign-in: ")
                            link("Google Firebase", "https://firebase.google.com/")
                            append(". Place data: ")
                            link("GeoNames", "https://www.geonames.org/")
                            append(".")
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Disclaimer
                AboutSection(title = "Disclaimer") {
                    Text(
                        text = "CycloneConnect is an academic prototype. " +
                                "Its experimental predictions are not official " +
                                "weather forecasts or emergency warnings. " +
                                "Always follow advisories issued by authorised " +
                                "meteorological and disaster-management authorities.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                val uriHandler = LocalUriHandler.current
                val repo = "https://github.com/sinchanabm-ux/cycloneconnect"
                AboutSection(title = "Contribute") {
                    Text(
                        text = "Found a bug or have an idea? Visit our GitHub page.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = { runCatching { uriHandler.openUri(repo) } },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("View on GitHub")
                    }
                    OutlinedButton(
                        onClick = { runCatching { uriHandler.openUri("$repo/issues") } },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Report an issue")
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Footer
                Text(
                    text = "CycloneConnect",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = "Made with care",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }
}

// About section card
@Composable
private fun AboutSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )

            content()
        }
    }
}

// Individual feature description
@Composable
private fun AboutFeature(
    title: String,
    description: String
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )

        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}