package com.example.cycloneconnect.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.cycloneconnect.data.location.CoastalCity
import com.example.cycloneconnect.data.location.IndianCities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.milliseconds
data class SearchLocation(
    val name: String,
    val latitude: Double,
    val longitude: Double
)

@Composable
fun LocationSearch(
    onLocationSelected: (SearchLocation) -> Unit,
    onSearchModeChange: (Boolean) -> Unit,
    isSearchMode: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current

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

    val focusRequester = remember {
        FocusRequester()
    }

    LaunchedEffect(isSearchMode) {
        if (isSearchMode) {
            focusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    // Show initial alphabetical suggestions and filter as the user types.
    LaunchedEffect(query, allCities, isSearchMode) {

        suggestions = emptyList()

        if (!isSearchMode || allCities.isEmpty()) {
            return@LaunchedEffect
        }

        val matchingCities = if (query.isBlank()) {

            // Useful initial suggestions, alphabetically ordered.
            val recommendedCities = listOf(
                "Chennai",
                "Kochi",
                "Mangaluru",
                "Mumbai",
                "Visakhapatnam"
            )

            recommendedCities.mapNotNull { cityName ->
                allCities.firstOrNull {
                    it.name.equals(cityName, ignoreCase = true)
                }
            }

        } else {

            // Existing autocomplete from the first character.
            delay(150L.milliseconds)

            withContext(Dispatchers.Default) {
                IndianCities.suggest(all = allCities, query = query, limit = 5)
            }
        }

        suggestions = matchingCities.map { city ->
            SearchLocation(
                name = city.label,
                latitude = city.lat,
                longitude = city.lon
            )
        }
    }

    // Reset search whenever the user exits search mode.
    LaunchedEffect(isSearchMode) {
        if (!isSearchMode) {
            query = ""
            suggestions = emptyList()
            selected = null
            errorMessage = null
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

        keyboardController?.hide()
        onLocationSelected(location)

        suggestions = emptyList()
        selected = null
        query = ""
        errorMessage = null
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = { newQuery ->
                query = newQuery
                selected = null
                errorMessage = null
            },
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester)
                .onFocusChanged { focusState ->
                    if (focusState.isFocused) {
                        onSearchModeChange(true)
                    }
                },
            placeholder = {
                Text("Enter a city or area")
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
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
                onSearch = {
                    submitSearch()
                }
            )
        )

        if (suggestions.isNotEmpty() && selected == null) {

            Text(
                text = if (query.isBlank()) {
                    "SUGGESTED CITIES · A–Z"
                } else {
                    "SEARCH RESULTS · A–Z"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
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
                                imageVector = Icons.Default.Place,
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

        selected?.let { location ->
            Text(
                text = "Selected: ${location.name}",
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodySmall
            )
        }

        errorMessage?.let { message ->
            Text(
                text = message,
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
