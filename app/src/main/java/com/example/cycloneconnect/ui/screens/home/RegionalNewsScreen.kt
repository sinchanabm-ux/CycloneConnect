package com.example.cycloneconnect.ui.screens.home

import com.example.cycloneconnect.ui.components.NewsSkeletonCard
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.cycloneconnect.ui.theme.AppTopBar
import com.example.cycloneconnect.viewmodel.NewsViewModel
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import com.example.cycloneconnect.ui.theme.highContrastCardBorder

private data class NewsRegion(
    val name: String,
    val query: String
)

private val newsRegions = listOf(
    NewsRegion(
        "All India",
        "(cyclone OR cyclonic storm OR tropical cyclone OR cyclone warning OR cyclone alert) India"
    ),
    NewsRegion(
        "Bay of Bengal",
        "(cyclone OR cyclonic storm OR tropical cyclone OR cyclone warning OR cyclone alert) \"Bay of Bengal\""
    ),
    NewsRegion(
        "Arabian Sea",
        "(cyclone OR cyclonic storm OR tropical cyclone OR cyclone warning OR cyclone alert) \"Arabian Sea\""
    ),
    NewsRegion(
        "Odisha",
        "(cyclone OR cyclonic storm OR tropical cyclone OR cyclone warning OR cyclone alert) Odisha"
    ),
    NewsRegion(
        "Andhra Pradesh",
        "(cyclone OR cyclonic storm OR tropical cyclone OR cyclone warning OR cyclone alert) \"Andhra Pradesh\""
    ),
    NewsRegion(
        "Tamil Nadu",
        "(cyclone OR cyclonic storm OR tropical cyclone OR cyclone warning OR cyclone alert) \"Tamil Nadu\""
    ),
    NewsRegion(
        "West Bengal",
        "(cyclone OR cyclonic storm OR tropical cyclone OR cyclone warning OR cyclone alert) \"West Bengal\""
    ),
    NewsRegion(
        "Gujarat",
        "(cyclone OR cyclonic storm OR tropical cyclone OR cyclone warning OR cyclone alert) Gujarat"
    )
)

private fun formatNewsDate(pubDate: String): String {
    return try {
        val inputFormat = SimpleDateFormat(
            "EEE, dd MMM yyyy HH:mm:ss zzz",
            Locale.US
        )

        val date = inputFormat.parse(pubDate)
            ?: return pubDate

        val outputFormat = SimpleDateFormat(
            "d MMM yyyy · h:mm a",
            Locale.getDefault()
        )

        outputFormat.timeZone = TimeZone.getDefault()

        outputFormat.format(date)

    } catch (_: Exception) {
        pubDate
    }
}

@Composable
fun RegionalNewsScreen(
    onBackClick: () -> Unit,
    newsViewModel: NewsViewModel = viewModel()
) {
    val uiState by newsViewModel.uiState.collectAsState()
    val context = LocalContext.current

    var selectedRegionIndex by rememberSaveable {
        mutableIntStateOf(0)
    }

    val selectedRegion = newsRegions[selectedRegionIndex]

    LaunchedEffect(Unit) {
        newsViewModel.fetchNews(selectedRegion.query)
    }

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
                title = "Regional News",
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Go back"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            newsViewModel.fetchNews(selectedRegion.query)
                        },
                        enabled = !uiState.isLoading
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh news"
                        )
                    }
                }
            )

            // Feed description
            Text(
                text = "Latest cyclone-related news and regional updates",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(
                    start = 20.dp,
                    end = 20.dp,
                    top = 12.dp,
                    bottom = 12.dp
                )
            )

            // Regional filters
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                newsRegions.forEachIndexed { index, region ->
                    FilterChip(
                        selected = selectedRegionIndex == index,
                        onClick = {
                            selectedRegionIndex = index
                            newsViewModel.fetchNews(region.query)
                        },
                        label = {
                            Text(region.name)
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Official alerts + News content
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                // Existing news content — preserved
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    when {
                        uiState.isLoading && uiState.articles.isEmpty() -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(
                                    horizontal = 16.dp,
                                    vertical = 8.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                userScrollEnabled = false
                            ) {
                                // Same slot as the progress bar in the loaded list
                                item { Spacer(modifier = Modifier.height(4.dp)) }
                                items(4) { NewsSkeletonCard() }
                            }
                        }

                        uiState.error != null && uiState.articles.isEmpty() -> {
                            NewsMessage(
                                message = "Unable to load news.\n${uiState.error}",
                                buttonText = "Try Again",
                                onClick = {
                                    newsViewModel.fetchNews(selectedRegion.query)
                                }
                            )
                        }

                        uiState.articles.isEmpty() -> {
                            NewsMessage(
                                message = "No news articles found at the moment.",
                                buttonText = "Refresh",
                                onClick = {
                                    newsViewModel.fetchNews(selectedRegion.query)
                                }
                            )
                        }

                        else -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(
                                    horizontal = 16.dp,
                                    vertical = 8.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                // Always present so refreshing never shifts the list
                                item {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                    ) {
                                        if (uiState.isLoading) {
                                            LinearProgressIndicator(
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }
                                }

                                if (uiState.error != null) {
                                    item {
                                        Text(
                                            text = "Refresh failed. Showing previously loaded articles.",
                                            color = MaterialTheme.colorScheme.error,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }

                                items(uiState.articles) { article ->
                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                try {
                                                    val intent = Intent(
                                                        Intent.ACTION_VIEW,
                                                        article.link.toUri()
                                                    )
                                                    context.startActivity(intent)
                                                } catch (_: Exception) {
                                                    // No browser available or invalid link.
                                                }
                                            },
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
                                            modifier = Modifier.padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = article.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )

                                            Text(
                                                text = article.source.ifBlank {
                                                    "Google News"
                                                },
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary
                                            )

                                            Text(
                                                text = formatNewsDate(article.pubDate),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )

                                            Text(
                                                text = "Read original article →",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }

                                item {
                                    Text(
                                        text = "News articles are provided by third-party publishers. " +
                                                "They are not official cyclone warnings. " +
                                                "Follow IMD for authoritative alerts.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(
                                            vertical = 12.dp,
                                            horizontal = 4.dp
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// Separate reusable composable
@Composable
private fun NewsMessage(
    message: String,
    buttonText: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Button(onClick = onClick) {
                Text(buttonText)
            }
        }
    }
}