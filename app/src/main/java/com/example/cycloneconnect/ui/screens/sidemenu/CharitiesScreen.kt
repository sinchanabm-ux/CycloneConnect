package com.example.cycloneconnect.ui.screens.sidemenu

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.cycloneconnect.ui.theme.AppTopBar
import androidx.core.net.toUri
import com.example.cycloneconnect.ui.theme.highContrastCardBorder

private data class Charity(
    val name: String,
    val mark: String,
    val summary: String,
    val focus: String,
    val categories: Set<String>,
    val details: String,
    val donationUrl: String,
    val websiteUrl: String,
    val verificationNote: String
)

private val charityDirectory = listOf(

    Charity(
        name = "SEEDS India",
        mark = "SEEDS",
        summary = "Disaster preparedness, emergency response and community recovery.",
        focus = "Disaster relief · Resilience",
        categories = setOf("Disaster relief", "Rehabilitation"),
        details = "SEEDS (Sustainable Environment and Ecological Development Society) works with communities exposed to disasters and climate impacts. Its work includes disaster readiness, emergency response and rehabilitation. Its donation page states that eligible Indian donations qualify for Section 80G tax deduction.",
        donationUrl = "https://seedsindia.org/donate-new/?open=indian",
        websiteUrl = "https://seedsindia.org/",
        verificationNote = "Donation and 80G information are published on SEEDS' official website."
    ),

    Charity(
        name = "Goonj",
        mark = "GOONJ",
        summary = "Disaster response and community development through local initiatives.",
        focus = "Disaster response · Development",
        categories = setOf("Disaster relief", "Rehabilitation"),
        details = "Goonj works on disaster response as well as community development initiatives involving material resources and local participation. Its donation page describes its work across disasters and states that eligible Indian contributions qualify for 50% deduction under Section 80G.",
        donationUrl = "https://goonj.org/donate/",
        websiteUrl = "https://goonj.org/",
        verificationNote = "Donation and 80G information are published on Goonj's official website."
    ),

    Charity(
        name = "Indian Red Cross Society",
        mark = "IRCS",
        summary = "Humanitarian assistance, healthcare and emergency relief across India.",
        focus = "Healthcare · Emergency relief",
        categories = setOf("Disaster relief", "Healthcare"),
        details = "The Indian Red Cross Society is India's national Red Cross society. Its official donation page provides channels for donations from India and abroad and specifically warns donors that payments should be made only through its official website.",
        donationUrl = "https://www.indianredcross.org/ircs/donatenow/",
        websiteUrl = "https://www.indianredcross.org/",
        verificationNote = "The organization directs donors to use its official website for payments."
    ),

    Charity(
        name = "Habitat for Humanity India",
        mark = "HABITAT",
        summary = "Safe housing, sanitation and support for families rebuilding after hardship.",
        focus = "Shelter · Rehabilitation",
        categories = setOf("Shelter", "Rehabilitation"),
        details = "Habitat for Humanity India works on housing and sanitation. Its contribution page describes donation programmes for homes, sanitation facilities and other household needs, and publishes information about 80G tax benefits and FCRA approval.",
        donationUrl = "https://habitatindia.org/contribute/",
        websiteUrl = "https://habitatindia.org/",
        verificationNote = "80G and FCRA information are published on Habitat for Humanity India's official website."
    )
)

private val charityFilters = listOf(
    "All",
    "Disaster relief",
    "Healthcare",
    "Shelter",
    "Rehabilitation"
)


@Composable
fun CharitiesScreen(
    onBackClick: () -> Unit
) {
    val context = LocalContext.current

    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("All") }
    var expandedCharity by remember { mutableStateOf<String?>(null) }

    val filteredCharities = charityDirectory.filter { charity ->

        val matchesSearch =
            searchQuery.isBlank() ||
                    charity.name.contains(searchQuery, ignoreCase = true) ||
                    charity.summary.contains(searchQuery, ignoreCase = true) ||
                    charity.focus.contains(searchQuery, ignoreCase = true)

        val matchesFilter =
            selectedFilter == "All" ||
                    selectedFilter in charity.categories

        matchesSearch && matchesFilter
    }

    fun openWebsite(url: String) {
        try {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, url.toUri())
            )
        } catch (_: ActivityNotFoundException) {
            // No browser available.
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {

            // Fixed top navigation bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .statusBarsPadding()
            )

            AppTopBar(
                title = "Charities & Donations",
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Go back"
                        )
                    }
                }
            )

            // EVERYTHING BELOW THIS POINT SCROLLS TOGETHER
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = 18.dp,
                    bottom = 32.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {

                // Introduction, search and filters
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth()
                    ) {

                        Text(
                            text = "Support disaster relief.",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )

                        Spacer(modifier = Modifier.height(5.dp))

                        Text(
                            text = "Find organizations helping communities prepare, respond and recover.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        // Search bar
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = {
                                searchQuery = it
                            },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            placeholder = {
                                Text("Search organizations")
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.Search,
                                    contentDescription = null
                                )
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = {
                                            searchQuery = ""
                                        }
                                    ) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Clear search"
                                        )
                                    }
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                            )
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        // Category filters
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(charityFilters) { filter ->

                                FilterChip(
                                    selected = selectedFilter == filter,
                                    onClick = {
                                        selectedFilter = filter
                                    },
                                    label = {
                                        Text(filter)
                                    }
                                )
                            }
                        }
                    }
                }

                // Organization heading
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Organizations",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = "${filteredCharities.size} found",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Charity cards
                if (filteredCharities.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No organizations match your search.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }

                } else {

                    items(
                        items = filteredCharities,
                        key = { it.name }
                    ) { charity ->

                        CharityDirectoryCard(
                            charity = charity,
                            expanded = expandedCharity == charity.name,

                            onDetailsClick = {
                                expandedCharity =
                                    if (expandedCharity == charity.name) {
                                        null
                                    } else {
                                        charity.name
                                    }
                            },

                            onDonateClick = {
                                openWebsite(charity.donationUrl)
                            },

                            onWebsiteClick = {
                                openWebsite(charity.websiteUrl)
                            }
                        )
                    }
                }

                // Donation safety notice
                item {
                    Text(
                        text = "Donations are made directly to each organization. CycloneConnect does not collect or process payments. Check the recipient and payment details on the official website before donating.",
                        modifier = Modifier.padding(
                            top = 8.dp,
                            bottom = 8.dp
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}



@Composable
private fun CharityDirectoryCard(
    charity: Charity,
    expanded: Boolean,
    onDetailsClick: () -> Unit,
    onDonateClick: () -> Unit,
    onWebsiteClick: () -> Unit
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {

            // Organization name
            Text(
                text = charity.name,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Area of work
            Text(
                text = charity.focus,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary
            )

            // Organization description
            Text(
                text = charity.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {

                Text(
                    text = if (expanded) {
                        "Hide details"
                    } else {
                        "Learn more"
                    },
                    modifier = Modifier
                        .clickable(onClick = onDetailsClick)
                        .padding(vertical = 8.dp),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )

                Button(
                    onClick = onDonateClick,
                    shape = RoundedCornerShape(9.dp),
                    contentPadding = PaddingValues(
                        horizontal = 16.dp,
                        vertical = 8.dp
                    )
                ) {
                    Text("Donate")

                    Spacer(modifier = Modifier.width(6.dp))

                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            // Expandable details
            if (expanded) {

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant
                )

                Text(
                    text = charity.details,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = charity.verificationNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier
                        .clickable(onClick = onWebsiteClick)
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Visit official website",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Spacer(modifier = Modifier.width(6.dp))

                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

