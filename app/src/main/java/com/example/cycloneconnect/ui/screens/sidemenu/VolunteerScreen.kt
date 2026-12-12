package com.example.cycloneconnect.ui.screens.sidemenu

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.cycloneconnect.data.location.CoastalCity
import com.example.cycloneconnect.data.location.IndianCities
import com.example.cycloneconnect.ui.theme.AppTopBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import com.example.cycloneconnect.data.volunteer.VolunteerRegistrationDatabase
import com.example.cycloneconnect.data.volunteer.VolunteerRegistrationEntity

private val volunteerInterests = listOf(
    "Rescue and relief support",
    "Food and water distribution",
    "Medical assistance",
    "Shelter support",
    "Communication and awareness",
    "Other"
)

@Composable
fun VolunteerScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current

    var fullName by remember { mutableStateOf("") }
    var phoneNumber by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var selectedLocation by remember { mutableStateOf<String?>(null) }
    var locationFocused by remember { mutableStateOf(false) }
    var allCities by remember { mutableStateOf<List<CoastalCity>>(emptyList()) }
    var suggestions by remember { mutableStateOf<List<CoastalCity>>(emptyList()) }
    var selectedInterests by remember { mutableStateOf(setOf<String>()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var submitted by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    val database = remember(context) { VolunteerRegistrationDatabase.getInstance(context) }
    val scope = rememberCoroutineScope()

    // Load the same Indian city dataset used by the app's location search.
    LaunchedEffect(Unit) {
        allCities = withContext(Dispatchers.IO) {
            IndianCities.load(context)
        }
    }

    // Search the shared dataset as the volunteer types.
    LaunchedEffect(location, allCities, locationFocused) {
        suggestions = emptyList()
        if (!locationFocused || location.isBlank() || allCities.isEmpty()) {
            return@LaunchedEffect
        }

        delay(150L)
        suggestions = IndianCities.suggest(
            all = allCities,
            query = location,
            limit = 5
        )
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            AppTopBar(
                title = "Volunteer Registration",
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
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Be part of the response",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Register your interest in helping communities affected by cyclones. Your registration is saved securely on this device for this demonstration; it is not sent to a server or emergency service.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = fullName,
                    onValueChange = {
                        fullName = it
                        submitted = false
                        errorMessage = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Full name") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
                )

                OutlinedTextField(
                    value = phoneNumber,
                    onValueChange = {
                        phoneNumber = it.filter { char ->
                            char.isDigit() || char == '+' || char == ' ' || char == '-'
                        }
                        submitted = false
                        errorMessage = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Phone number") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
                )

                // City/district autocomplete, powered by the app's existing IndianCities data.
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = location,
                        onValueChange = {
                            location = it
                            selectedLocation = null
                            submitted = false
                            errorMessage = null
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { locationFocused = it.isFocused },
                        label = { Text("City / District") },
                        placeholder = { Text("Start typing a city or district") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Search city"
                            )
                        },
                        trailingIcon = {
                            if (location.isNotEmpty()) {
                                TextButton(onClick = {
                                    location = ""
                                    selectedLocation = null
                                    suggestions = emptyList()
                                    submitted = false
                                    errorMessage = null
                                }) {
                                    Text("Clear")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Search
                        )
                    )

                    if (suggestions.isNotEmpty() && selectedLocation == null) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            ),
                            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                        ) {
                            Column {
                                suggestions.forEachIndexed { index, city ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                location = city.label
                                                selectedLocation = city.label
                                                suggestions = emptyList()
                                                locationFocused = false
                                                submitted = false
                                                errorMessage = null
                                            }
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.LocationOn,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = city.label,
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

                    if (selectedLocation != null) {
                        Text(
                            text = "Selected: $selectedLocation",
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else if (location.isNotBlank() && locationFocused && suggestions.isEmpty() && allCities.isNotEmpty()) {
                        Text(
                            text = "No matching city found. Try another spelling or select a suggestion.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                HorizontalDivider()

                Text(
                    text = "How would you like to help?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Select one or more areas.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                volunteerInterests.forEach { interest ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = interest in selectedInterests,
                            onCheckedChange = { checked ->
                                selectedInterests = if (checked) {
                                    selectedInterests + interest
                                } else {
                                    selectedInterests - interest
                                }
                                submitted = false
                                errorMessage = null
                            }
                        )
                        Text(
                            text = interest,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                errorMessage?.let { message ->
                    Text(
                        text = message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                if (submitted) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        )
                    ) {
                        Text(
                            text = "Registration saved successfully on this device. It has not been sent to a server or assigned to an emergency response team.",
                            modifier = Modifier.padding(14.dp),
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                Button(
                    onClick = {
                        errorMessage = when {
                            fullName.isBlank() -> "Please enter your full name."
                            phoneNumber.count { it.isDigit() } < 10 -> "Please enter a valid phone number."
                            selectedLocation == null -> "Please type your city/district and select a suggestion."
                            selectedInterests.isEmpty() -> "Please select at least one area of interest."
                            else -> null
                        }
                        if (errorMessage == null && !isSaving) {
                            isSaving = true
                            scope.launch {
                                try {
                                    val record = VolunteerRegistrationEntity(
                                        fullName = fullName.trim(),
                                        phoneNumber = phoneNumber.trim(),
                                        cityDistrict = selectedLocation.orEmpty(),
                                        interests = selectedInterests.joinToString(" | ")
                                    )
                                    withContext(Dispatchers.IO) {
                                        database.volunteerRegistrationDao().insert(record)
                                    }
                                    submitted = true
                                } catch (exception: Exception) {
                                    errorMessage = "Could not save registration locally. Please try again."
                                    submitted = false
                                } finally {
                                    isSaving = false
                                }
                            }
                        }
                    },
                    enabled = !isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Text(if (isSaving) "Saving..." else "Register Interest")
                }

                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}
