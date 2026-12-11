package com.example.cycloneconnect.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos

data class SearchLocation(
    val name: String,
    val latitude: Double,
    val longitude: Double
)

@Composable
fun LocationSearch(
    onLocationSelected: (SearchLocation) -> Unit,
    onSearchModeChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    var query by remember { mutableStateOf("") }
    var suggestions by remember {
        mutableStateOf<List<SearchLocation>>(emptyList())
    }
    var selected by remember {
        mutableStateOf<SearchLocation?>(null)
    }
    var isSearching by remember { mutableStateOf(false) }
    var errorMessage by remember {
        mutableStateOf<String?>(null)
    }

    var allCities by remember {
        mutableStateOf<List<CoastalCity>>(emptyList())
    }

    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        allCities = withContext(Dispatchers.IO) {
            IndianCities.load(context)
        }
    }

    // Load suggestions as the user types.
    LaunchedEffect(query, allCities) {
        suggestions = emptyList()

        if (query.trim().isEmpty() || allCities.isEmpty()) {
            return@LaunchedEffect
        }

        delay(150L.milliseconds)

        suggestions = IndianCities.suggest(
            all = allCities,
            query = query,
            limit = 10
        ).map { city ->
            SearchLocation(
                name = city.label,
                latitude = city.lat,
                longitude = city.lon
            )
        }.sortedBy {
            it.name.trim().lowercase()
        }
    }

    LaunchedEffect(isSearching) {
        if (isSearching) {
            withFrameNanos { }

            focusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    fun exitSearch() {
        keyboardController?.hide()
        focusManager.clearFocus()
        onSearchModeChange(false)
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
        focusManager.clearFocus()

        suggestions = emptyList()
        selected = null
        onSearchModeChange(false)
        onLocationSelected(location)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Search another location",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            IconButton(
                onClick = { exitSearch() }
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Close search"
                )
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = {
                query = it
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
            enabled = !isSearching,
            shape = RoundedCornerShape(12.dp),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Search
            ),
            keyboardActions = KeyboardActions(
                onSearch = { submitSearch() }
            )
        )

        if (suggestions.isNotEmpty() && selected == null) {
            Text(
                text = "SUGGESTIONS · A–Z",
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
                elevation = CardDefaults.cardElevation(3.dp)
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
                                    keyboardController?.hide()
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
            enabled = query.isNotBlank() && !isSearching
        ) {
            if (isSearching) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp
                )
                Spacer(Modifier.width(8.dp))
                Text("Searching...")
            } else {
                Text("Search location")
            }
        }
    }
}
