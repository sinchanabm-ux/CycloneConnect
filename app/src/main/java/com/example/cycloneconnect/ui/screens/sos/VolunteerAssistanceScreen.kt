package com.example.cycloneconnect.ui.screens.sos

import androidx.compose.runtime.saveable.rememberSaveable

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Checkbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.cycloneconnect.data.assistance.AssistanceRequest
import com.example.cycloneconnect.data.assistance.AssistanceRequestDatabase
import com.example.cycloneconnect.data.assistance.AssistanceRequestRepository
import com.google.firebase.auth.FirebaseAuth
import com.example.cycloneconnect.ui.theme.AppTopBar
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.launch
import com.example.cycloneconnect.ui.theme.highContrastCardBorder

private val assistanceTypes = listOf("Food & Water", "Shelter", "Evacuation", "Medical Support", "Other")

@Composable
fun VolunteerAssistanceScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val repository = remember {
        AssistanceRequestRepository(
            AssistanceRequestDatabase.getInstance(context).assistanceRequestDao()
        )
    }
    val scope = rememberCoroutineScope()
    val ownerUid = remember { FirebaseAuth.getInstance().currentUser?.uid }
    val savedRequests by repository.observeRequests(ownerUid).collectAsState(initial = emptyList())

    var fullName by rememberSaveable { mutableStateOf("") }
    var phoneNumber by rememberSaveable { mutableStateOf("") }
    var location by rememberSaveable { mutableStateOf("") }
    var selectedTypes by rememberSaveable { mutableStateOf(setOf(assistanceTypes.first())) }
    var details by rememberSaveable { mutableStateOf("") }
    var preferredDate by rememberSaveable { mutableStateOf("") }
    var preferredTime by rememberSaveable { mutableStateOf("") }
    var canBeContacted by rememberSaveable { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }
    var savedMessage by remember { mutableStateOf<String?>(null) }

    val calendar = remember { Calendar.getInstance() }
    val dateFormatter = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }
    val timeFormatter = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()) }
    val datePicker = DatePickerDialog(
        context,
        { _, year, month, day ->
            calendar.set(year, month, day)
            preferredDate = dateFormatter.format(calendar.time)
            errorMessage = null
        },
        calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)
    )
    val timePicker = TimePickerDialog(
        context,
        { _, hour, minute ->
            calendar.set(Calendar.HOUR_OF_DAY, hour)
            calendar.set(Calendar.MINUTE, minute)
            preferredTime = timeFormatter.format(calendar.time)
            errorMessage = null
        },
        calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE), false
    )

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            Column(modifier = Modifier.background(MaterialTheme.colorScheme.surface).statusBarsPadding()) {
                AppTopBar(
                    title = "Volunteer Assistance",
                    navigationIcon = {
                        IconButton(onClick = onBackClick) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Go back")
                        }
                    }
                )
            }

            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("What help do you need?", style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                Text(
                    "Share the type of support you need during or after a cyclone. This form saves your request on this device only; it does not contact volunteers or emergency services.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Card(
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    border = highContrastCardBorder()
                ) {
                    Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top) {
                        Icon(Icons.Default.Info, contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer)
                        Text(
                            "If anyone is in immediate danger, call local emergency services (112 in India). Do not rely on this demonstration form for urgent help.",
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                OutlinedTextField(value = fullName, onValueChange = { fullName = it; savedMessage = null },
                    modifier = Modifier.fillMaxWidth(), label = { Text("Your name") }, singleLine = true)
                OutlinedTextField(
                    value = phoneNumber,
                    onValueChange = { phoneNumber = it.filter { ch -> ch.isDigit() || ch == '+' || ch == ' ' || ch == '-' }; savedMessage = null },
                    modifier = Modifier.fillMaxWidth(), label = { Text("Contact phone number") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
                )
                OutlinedTextField(value = location, onValueChange = { location = it; savedMessage = null },
                    modifier = Modifier.fillMaxWidth(), label = { Text("Current location / nearest landmark") },
                    leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null) },
                    placeholder = { Text("City, area, village or landmark") })

                Text("Type of assistance", style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground)
                Text(
                    "Select all that apply",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                assistanceTypes.forEach { type ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Checkbox(
                            checked = type in selectedTypes,
                            onCheckedChange = { checked ->
                                selectedTypes = if (checked) selectedTypes + type else selectedTypes - type
                                savedMessage = null
                            }
                        )
                        Text(type, color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(start = 4.dp))
                    }
                }

                Text("Preferred date and time", style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { datePicker.show() }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.CalendarMonth, contentDescription = null)
                        Text(if (preferredDate.isBlank()) " Select date" else " $preferredDate")
                    }
                    OutlinedButton(onClick = { timePicker.show() }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Schedule, contentDescription = null)
                        Text(if (preferredTime.isBlank()) " Select time" else " $preferredTime")
                    }
                }

                OutlinedTextField(value = details, onValueChange = { details = it; savedMessage = null },
                    modifier = Modifier.fillMaxWidth(), label = { Text("Additional details (optional)") },
                    placeholder = { Text("Number of people, special needs, etc.") }, minLines = 3)

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = canBeContacted, onCheckedChange = { canBeContacted = it })
                    Text("I agree that my contact details may be used for follow-up in this demonstration.",
                        color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium)
                }

                errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                savedMessage?.let {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        ),
                        border = highContrastCardBorder()
                    ) {
                        Text(it, modifier = Modifier.padding(14.dp),
                            color = MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                }

                Button(
                    onClick = {
                        errorMessage = when {
                            fullName.isBlank() -> "Please enter your name."
                            phoneNumber.count { it.isDigit() } < 10 -> "Please enter a valid phone number."
                            location.isBlank() -> "Please enter your location or a nearby landmark."
                            selectedTypes.isEmpty() -> "Please select at least one type of assistance."
                            preferredDate.isBlank() -> "Please select a preferred date."
                            preferredTime.isBlank() -> "Please select a preferred time."
                            !canBeContacted -> "Please confirm the contact consent checkbox to continue."
                            else -> null
                        }
                        if (errorMessage == null && !isSubmitting) {
                            isSubmitting = true
                            val request = AssistanceRequest(
                                fullName = fullName.trim(), phoneNumber = phoneNumber.trim(),
                                location = location.trim(), assistanceType = selectedTypes.joinToString(", "),
                                priority = "High", additionalDetails = details.trim(),
                                preferredDate = preferredDate, preferredTime = preferredTime,
                                canBeContacted = canBeContacted,
                                ownerUid = ownerUid
                            )
                            scope.launch {
                                try {
                                    repository.save(request)
                                    com.example.cycloneconnect.data.sync.RescueSync.enqueue(context)
                                    savedMessage = "Your request is saved on this device. If you are signed in, it will be sent to CycloneConnect when you are online. No volunteer has been assigned yet."
                                    fullName = ""; phoneNumber = ""; location = ""; details = ""
                                    preferredDate = ""; preferredTime = ""; canBeContacted = false
                                    selectedTypes = setOf(assistanceTypes.first())
                                } catch (_: Exception) {
                                    errorMessage = "Could not save the request. Please try again."
                                } finally {
                                    isSubmitting = false
                                }
                            }
                        }
                    }, enabled = !isSubmitting, modifier = Modifier.fillMaxWidth().height(52.dp)
                ) { Text(if (isSubmitting) "Saving..." else "Save Assistance Request") }

                MyRequestsStatus()
                HorizontalDivider()
                Text("Saved requests on this device: ${savedRequests.size}",
                    style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground)
                Text("Saved requests remain on this device. Sending requests to volunteers will require backend integration.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}