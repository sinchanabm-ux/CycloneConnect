package com.example.cycloneconnect.ui.screens.sos

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.cycloneconnect.viewmodel.SosViewModel
import com.example.cycloneconnect.ui.theme.AppTopBar
import java.text.DateFormat
import com.example.cycloneconnect.data.preferences.SettingsDataStore
import com.example.cycloneconnect.data.preferences.LocationSafetyPreferences
import com.example.cycloneconnect.ui.theme.emergencyRed
import com.example.cycloneconnect.ui.theme.onEmergencyRed
import com.example.cycloneconnect.ui.screens.ble.BleSosSection


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SosScreen(onBackClick: () -> Unit, vm: SosViewModel = viewModel()) {
    val context = LocalContext.current

    val settingsDataStore = remember {
        SettingsDataStore(context.applicationContext)
    }

    val locationSafetyPreferences by
    settingsDataStore.locationSafetyPreferences.collectAsState(
        initial = LocationSafetyPreferences()
    )

    val state by vm.uiState.collectAsState()
    val savedRequests by vm.requests.collectAsState()
    var message by remember { mutableStateOf("") }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val allowed =
            grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        vm.classify(
            message,
            allowed && locationSafetyPreferences.shareLocationWithSOS
        )
    }

    val hasLocation =
        ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

    LaunchedEffect(state.saved) {
        if (state.saved) message = ""
    }

    Scaffold(
        topBar = {
            Column {
                // Status bar background
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .statusBarsPadding()
                )

                // Shared app bar
                AppTopBar(
                    title = "Emergency SOS",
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
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding)
                .verticalScroll(rememberScrollState()).padding(20.dp)
        ) {
            Button(
                onClick = {
                    context.startActivity(Intent(Intent.ACTION_DIAL, "tel:112".toUri()))
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = emergencyRed,
                    contentColor = onEmergencyRed
                )
            ) {
                Text("Call 112 — Emergency Helpline")
            }
            Spacer(Modifier.height(12.dp))
            Text(
                    "Describe your emergency once. CycloneConnect classifies it on this device " +
                            "and lets you save it locally or send it to nearby phones through Bluetooth.",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Your message is classified on this device using the supplied fine-tuned DistilBERT model. " +
                    "Confirming saves it locally; it does not send or deliver it."
            )
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = message,
                onValueChange = {
                    message = it
                    vm.reset()
                },
                modifier = Modifier.fillMaxWidth(),
                minLines = 4,
                label = { Text("Emergency description") }
            )
            Spacer(Modifier.height(12.dp))

            Button(
                onClick = {
                    if (!locationSafetyPreferences.shareLocationWithSOS) {
                        vm.classify(message, false)
                    } else if (hasLocation) {
                        vm.classify(message, true)
                    } else {
                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    }
                },
                enabled = message.isNotBlank() && !state.busy,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (state.busy) CircularProgressIndicator(Modifier.size(20.dp))
                else Text("Analyse emergency")
            }

            state.error?.let {
                Text(
                    it,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 10.dp)
                )
            }

            if (state.error?.startsWith("Priority inference failed:") == true) {
                Text(
                    "You can still queue the request without an AI priority label. It will be marked Unclassified and needs human review.",
                    modifier = Modifier.padding(top = 8.dp),
                    color = MaterialTheme.colorScheme.error
                )
                OutlinedButton(
                    onClick = { vm.markUnclassified(message) },
                    enabled = message.isNotBlank() && !state.busy,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                ) {
                    Text("Continue as Unclassified")
                }
            }

            if (state.priority != null) {
                Card(Modifier.fillMaxWidth().padding(top = 14.dp)) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            "Review before saving",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (state.priority == "Unclassified")
                                "Priority: Unclassified — treat as High"
                            else "Predicted priority: ${state.priority}",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            "Location: ${
                                state.fix?.let { "${it.lat}, ${it.lon}" } ?: "Not available"
                            }"
                        )
                        Text("Message: $message")
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = { vm.save(message) },
                            enabled = !state.busy && message.isNotBlank(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (state.busy) "Saving..." else "Confirm and save locally")
                        }
                        OutlinedButton(
                            onClick = { vm.reset() },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Edit message")
                        }
                    }
                }
            }

            if (state.saved) {
                Text(
                    "SOS saved on this device. Upload is queued and will retry when a network is available. It is not an emergency-service delivery.",
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }

            // ---- NEW: start ----
            Spacer(Modifier.height(24.dp))
            HorizontalDivider(Modifier, DividerDefaults.Thickness, DividerDefaults.color)
            Spacer(Modifier.height(20.dp))

            // OFFLINE SOS VIA BLUETOOTH (phone-to-phone, no network needed)
            BleSosSection(
                message = message,
                priority = state.priority
            )
            // ---- NEW: end ----

            Spacer(Modifier.height(24.dp))
            Text(
                "Saved SOS requests (${savedRequests.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            if (savedRequests.any { it.status == "QUEUED_OFFLINE" || it.status == "AWAITING_BACKEND" }) {
                OutlinedButton(
                    onClick = { vm.retryBackendSync() },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                ) { Text("Retry upload to backend") }
            }
            if (savedRequests.isEmpty()) {
                Text("No SOS requests have been saved on this device.")
            } else {
                savedRequests.forEach { request ->
                    Card(
                        Modifier.fillMaxWidth().padding(top = 8.dp)
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Text(
                                request.predictedPriority ?: "Priority unavailable",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(request.message)
                            Text(
                                when (request.status) {
                                    "SENT_TO_BACKEND" -> "Status: Received by backend (demo server only)"
                                    "QUEUED_OFFLINE", "AWAITING_BACKEND" -> "Status: Saved locally; waiting to upload"
                                    else -> "Status: ${request.status}"
                                }
                            )
                            if (request.serverReceiptId != null) {
                                Text("Backend receipt: ${request.serverReceiptId}")
                            }
                            Text("Saved: ${DateFormat.getDateTimeInstance().format(request.createdAt)}")
                            if (request.latitude != null && request.longitude != null) {
                                Text("GPS: ${request.latitude}, ${request.longitude}")
                            } else {
                                Text("GPS: Not available")
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Text("A backend receipt confirms receipt by this demo server only. It does not mean emergency responders have received the SOS. Offline Bluetooth SOS is a one-to-one phone transfer and does not relay through other phones.")
        }
    }
}
