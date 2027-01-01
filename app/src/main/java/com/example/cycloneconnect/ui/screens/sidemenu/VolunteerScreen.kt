package com.example.cycloneconnect.ui.screens.sidemenu

import androidx.compose.runtime.saveable.rememberSaveable

import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.CalendarMonth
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DatePickerDialog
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
import com.google.firebase.auth.FirebaseAuth
import com.example.cycloneconnect.ui.theme.highContrastCardBorder
import kotlin.time.Duration.Companion.milliseconds
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.ui.semantics.Role
import com.example.cycloneconnect.data.volunteer.AvailabilityPeriod
import com.example.cycloneconnect.data.volunteer.toStorageString
import androidx.compose.ui.platform.LocalFocusManager

private val volunteerInterests = listOf(
    "Rescue and relief support",
    "Food and water distribution",
    "Medical assistance",
    "Shelter support",
    "Communication and awareness",
    "Other"
)

private val dailyCommitments = listOf("A few hours", "Half day", "Full day")

@Composable
private fun CompactCheckboxRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    // The whole row is the tap target, so rows can sit close together.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Spacer(modifier = Modifier.width(12.dp))
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VolunteerScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current

    var fullName by rememberSaveable { mutableStateOf("") }
    var phoneNumber by rememberSaveable { mutableStateOf("") }
    var emailAddress by rememberSaveable { mutableStateOf("") }
    var stateName by rememberSaveable { mutableStateOf("") }
    var pinCode by rememberSaveable { mutableStateOf("") }
    var availabilityDuration by rememberSaveable { mutableStateOf("") }
    var previousExperience by rememberSaveable { mutableStateOf("") }
    var additionalSkills by rememberSaveable { mutableStateOf("") }
    var consentToContact by rememberSaveable { mutableStateOf(false) }
    var location by rememberSaveable { mutableStateOf("") }
    var selectedLocation by rememberSaveable { mutableStateOf<String?>(null) }
    var locationFocused by remember { mutableStateOf(false) }
    var allCities by remember { mutableStateOf<List<CoastalCity>>(emptyList()) }
    var suggestions by remember { mutableStateOf<List<CoastalCity>>(emptyList()) }
    var selectedInterests by rememberSaveable { mutableStateOf(setOf<String>()) }
    var periods by rememberSaveable { mutableStateOf(listOf<AvailabilityPeriod>()) }
    var showRangePicker by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var submitted by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    val database = remember(context) { VolunteerRegistrationDatabase.getInstance(context) }
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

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

        delay(150L.milliseconds)
        suggestions = withContext(Dispatchers.Default) {
            IndianCities.suggest(all = allCities, query = location, limit = 5)
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .background(MaterialTheme.colorScheme.background)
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

                Text("PERSONAL INFORMATION", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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

                OutlinedTextField(
                    value = emailAddress,
                    onValueChange = { emailAddress = it.trim(); submitted = false; errorMessage = null },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Email address (optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next)
                )

                Text("LOCATION INFORMATION", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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
                            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                            border = highContrastCardBorder()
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
                                                focusManager.clearFocus()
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

                OutlinedTextField(
                    value = stateName,
                    onValueChange = { stateName = it; submitted = false; errorMessage = null },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("State") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
                )
                OutlinedTextField(
                    value = pinCode,
                    onValueChange = { pinCode = it.filter(Char::isDigit).take(6); submitted = false; errorMessage = null },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("PIN code (optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )

                Text("AVAILABILITY", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = "Add every period you are free. You can add more than one.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                periods.forEach { period ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        border = highContrastCardBorder()
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 16.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(period.label(), style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    text = if (period.days == 1) "1 day" else "${period.days} days",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = {
                                periods = periods - period
                                submitted = false
                                errorMessage = null
                            }) {
                                Icon(Icons.Default.Close, contentDescription = "Remove ${period.label()}")
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = { showRangePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (periods.isEmpty()) "Add dates" else "Add another period")
                }

                if (showRangePicker) {
                    val today = remember { AvailabilityPeriod.todayUtcMillis() }
                    val rangeState = rememberDateRangePickerState(
                        selectableDates = object : SelectableDates {
                            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= today
                        }
                    )
                    // A start date with no end date counts as a single day.
                    val picked = rangeState.selectedStartDateMillis?.let { start ->
                        AvailabilityPeriod(start, rangeState.selectedEndDateMillis ?: start)
                    }
                    val overlaps = picked != null && periods.any { it.overlaps(picked) }

                    DatePickerDialog(
                        onDismissRequest = { showRangePicker = false },
                        confirmButton = {
                            TextButton(
                                enabled = picked != null && !overlaps,
                                onClick = {
                                    picked?.let { period ->
                                        periods = (periods + period).sortedBy { it.startMillis }
                                        submitted = false
                                        errorMessage = null
                                    }
                                    showRangePicker = false
                                }
                            ) { Text("Add") }
                        },
                        dismissButton = {
                            TextButton(onClick = { showRangePicker = false }) { Text("Cancel") }
                        }
                    ) {
                        DateRangePicker(
                            state = rangeState,
                            modifier = Modifier.weight(1f),
                            title = {
                                Text(
                                    text = "Select dates",
                                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 20.dp),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            },
                            headline = {
                                Text(
                                    text = picked?.label() ?: "Start date – End date",
                                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 12.dp),
                                    style = MaterialTheme.typography.titleMedium
                                )
                            },
                            showModeToggle = false
                        )
                    }
                }

                Text("Time you can give each day", style = MaterialTheme.typography.bodyMedium)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    dailyCommitments.forEachIndexed { index, option ->
                        SegmentedButton(
                            selected = availabilityDuration == option,
                            onClick = {
                                availabilityDuration = option
                                submitted = false
                                errorMessage = null
                            },
                            shape = SegmentedButtonDefaults.itemShape(index, dailyCommitments.size)
                        ) {
                            Text(option)
                        }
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

                Column {
                    volunteerInterests.forEach { interest ->
                        CompactCheckboxRow(
                            label = interest,
                            checked = interest in selectedInterests,
                            onCheckedChange = { checked ->
                                selectedInterests =
                                    if (checked) selectedInterests + interest else selectedInterests - interest
                                submitted = false
                                errorMessage = null
                            }
                        )
                    }
                }

                OutlinedTextField(
                    value = previousExperience,
                    onValueChange = { previousExperience = it; submitted = false },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Previous volunteering experience (optional)") },
                    minLines = 2,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
                )
                OutlinedTextField(
                    value = additionalSkills,
                    onValueChange = { additionalSkills = it; submitted = false },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Additional skills (optional)") },
                    placeholder = { Text("First aid, driving, translation, logistics...") },
                    minLines = 2,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
                )
                CompactCheckboxRow(
                    label = "I agree to be contacted about volunteer opportunities.",
                    checked = consentToContact,
                    onCheckedChange = { consentToContact = it; submitted = false; errorMessage = null }
                )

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
                        ),
                        border = highContrastCardBorder()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("Registration saved successfully", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                            Text("Name: $fullName", color = MaterialTheme.colorScheme.onSecondaryContainer)
                            Text("Phone: $phoneNumber", color = MaterialTheme.colorScheme.onSecondaryContainer)
                            Text("Location: ${selectedLocation.orEmpty()}, $stateName $pinCode", color = MaterialTheme.colorScheme.onSecondaryContainer)
                            Text("Available: ${periods.joinToString { it.label() }} ($availabilityDuration each day)", color = MaterialTheme.colorScheme.onSecondaryContainer)
                            Text("Interests: ${selectedInterests.joinToString()}", color = MaterialTheme.colorScheme.onSecondaryContainer)
                            Text("Saved on this device. If you are signed in, it will be sent to the CycloneConnect server when a connection is available. No response team has been assigned yet.", color = MaterialTheme.colorScheme.onSecondaryContainer, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                Button(
                    onClick = {
                        errorMessage = when {
                            fullName.isBlank() -> "Please enter your full name."
                            phoneNumber.count { it.isDigit() } < 10 -> "Please enter a valid phone number."
                            emailAddress.isNotBlank() && !android.util.Patterns.EMAIL_ADDRESS.matcher(emailAddress).matches() -> "Please enter a valid email address."
                            pinCode.isNotBlank() && pinCode.length != 6 -> "Please enter a valid 6-digit PIN code."
                            selectedLocation == null -> "Please type your city/district and select a suggestion."
                            periods.isEmpty() -> "Please add at least one period you are available."
                            stateName.isBlank() -> "Please enter your state."
                            availabilityDuration.isBlank() -> "Please select your availability duration."
                            !consentToContact -> "Please agree to be contacted about volunteer opportunities."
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
                                        interests = selectedInterests.joinToString(" | "),
                                        preferredDate = periods.toStorageString(),
                                        emailAddress = emailAddress.trim(),
                                        state = stateName.trim(),
                                        pinCode = pinCode.trim(),
                                        availabilityDuration = availabilityDuration,
                                        previousExperience = previousExperience.trim(),
                                        additionalSkills = additionalSkills.trim(),
                                        consentToContact = consentToContact,
                                        ownerUid = FirebaseAuth.getInstance().currentUser?.uid
                                    )
                                    withContext(Dispatchers.IO) {
                                        database.volunteerRegistrationDao().insert(record)
                                    }
                                    com.example.cycloneconnect.data.sync.RescueSync.enqueue(context)   // add
                                    submitted = true
                                    Toast.makeText(
                                        context,
                                        "Volunteer registration saved successfully!",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                } catch (_: Exception) {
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