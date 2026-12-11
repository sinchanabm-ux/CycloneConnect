
package com.example.cycloneconnect.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.cycloneconnect.data.location.CoastalCity
import com.example.cycloneconnect.data.location.IndianCities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

data class SearchLocation(
    val name: String,
    val latitude: Double,
    val longitude: Double
)

@Composable
fun LocationSearch(
    onLocationSelected: (SearchLocation) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Keeps the search field and suggestions visible above the keyboard.
    val searchFieldRequester = remember {
        BringIntoViewRequester()
    }

    val suggestionsRequester = remember {
        BringIntoViewRequester()
    }

    var query by remember { mutableStateOf("") }

    var suggestions by remember {
        mutableStateOf<List<SearchLocation>>(emptyList())
    }

    var selected by remember {
        mutableStateOf<SearchLocation?>(null)
    }

    var errorMessage by remember {
        mutableStateOf<String?>(null)
    }

    var allCities by remember {
        mutableStateOf<List<CoastalCity>>(emptyList())
    }

    LaunchedEffect(Unit) {
        allCities = withContext(Dispatchers.IO) {
            IndianCities.load(context)
        }
    }

    // Generate suggestions starting from the first character.
    LaunchedEffect(query, allCities) {
        suggestions = emptyList()

        if (query.isBlank() || allCities.isEmpty()) {
            return@LaunchedEffect
        }

        delay(150L)

        suggestions = IndianCities.suggest(
            all = allCities,
            query = query,
            limit = 5
        ).map { city ->
            SearchLocation(
                name = city.label,
                latitude = city.lat,
                longitude = city.lon
            )
        }
    }

    // When suggestions appear, scroll only enough to reveal them.
    LaunchedEffect(suggestions) {
        if (suggestions.isNotEmpty()) {
            delay(100L)
            suggestionsRequester.bringIntoView()
        }
    }

    fun submitSearch() {
        val location = selected ?: IndianCities.find(
            all = allCities,
            text = query
        )?.let { city ->
            SearchLocation(
                name = city.label,
                latitude = city.lat,
                longitude = city.lon
            )
        }

        if (location == null) {
            errorMessage =
                "Location not found. Select a city from the suggestions."
            return
        }

        onLocationSelected(location)

        suggestions = emptyList()
        selected = null
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {

        Text(
            text = "Search another location",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )

        OutlinedTextField(
            value = query,
            onValueChange = {
                query = it
                selected = null
                errorMessage = null
            },
            modifier = Modifier
                .fillMaxWidth()
                .bringIntoViewRequester(searchFieldRequester)
                .onFocusChanged { focusState ->
                    if (focusState.isFocused) {
                        scope.launch {
                            searchFieldRequester.bringIntoView()
                        }
                    }
                },
            placeholder = {
                Text("Enter a city or area")
            },
            leadingIcon = {
                Icon(
                    Icons.Default.Search,
                    contentDescription = "Search"
                )
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    TextButton(
                        onClick = {
                            query = ""
                            selected = null
                            suggestions = emptyList()
                            errorMessage = null
                        }
                    ) {
                        Text("Clear")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Search
            ),
            keyboardActions = KeyboardActions(
                onSearch = { submitSearch() }
            )
        )

        // AUTOCOMPLETE SUGGESTIONS
        if (suggestions.isNotEmpty() && selected == null) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewRequester(suggestionsRequester),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(4.dp)
            ) {
                Column {
                    suggestions.forEachIndexed { index, location ->

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selected = location
                                    query = location.name
                                    suggestions = emptyList()
                                    errorMessage = null
                                }
                                .padding(
                                    horizontal = 16.dp,
                                    vertical = 14.dp
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                Icons.Default.Place,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )

                            Text(
                                text = location.name,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }

                        if (index < suggestions.lastIndex) {
                            HorizontalDivider()
                        }
                    }
                }
            }
        }

        if (selected != null) {
            Text(
                text = "Selected: ${selected!!.name}",
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodySmall
            )
        }

        if (errorMessage != null) {
            Text(
                text = errorMessage!!,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }

        Button(
            onClick = { submitSearch() },
            modifier = Modifier.fillMaxWidth(),
            enabled = query.isNotBlank()
        ) {
            Text("Search location")
        }
    }
}
