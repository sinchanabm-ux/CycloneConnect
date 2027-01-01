package com.example.cycloneconnect.ui.screens.sos

import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.rememberCoroutineScope

import androidx.compose.runtime.saveable.rememberSaveable

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.cycloneconnect.data.preferences.LocationSafetyPreferences
import com.example.cycloneconnect.data.preferences.SettingsDataStore
import com.example.cycloneconnect.data.sos.SosRequest
import com.example.cycloneconnect.ui.theme.AppTopBar
import com.example.cycloneconnect.ui.theme.LocalReduceAnimations
import com.example.cycloneconnect.ui.theme.emergencyRed
import com.example.cycloneconnect.ui.theme.highContrastCardBorder
import com.example.cycloneconnect.ui.theme.onEmergencyRed
import com.example.cycloneconnect.viewmodel.SosViewModel
import java.text.DateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SosScreen(onBackClick: () -> Unit, vm: SosViewModel = viewModel()) {
    val context = LocalContext.current
    val reduceAnimations = LocalReduceAnimations.current

    val settingsDataStore = remember {
        SettingsDataStore(context.applicationContext)
    }
    val locationSafetyPreferences by settingsDataStore.locationSafetyPreferences.collectAsState(
        initial = LocationSafetyPreferences()
    )

    val state by vm.uiState.collectAsState()
    val savedRequests by vm.requests.collectAsState()
    var message by rememberSaveable { mutableStateOf("") }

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

    val smsScope = rememberCoroutineScope()
    val textContacts: () -> Unit = {
        smsScope.launch {
            val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid
            val numbers = if (uid == null) "" else
                com.example.cycloneconnect.data.contacts.ContactDatabase.getInstance(context)
                    .contactDao().observeContacts(uid).first()
                    .joinToString(";") { it.phoneNumber }
            val fix = if (locationSafetyPreferences.shareLocationWithSOS)
                com.example.cycloneconnect.data.location.getCurrentFix(context) else null
            val body = "SOS: I need help. " + message +
                    (fix?.let { " https://maps.google.com/?q=${it.lat},${it.lon}" } ?: "")
            runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_SENDTO, "smsto:$numbers".toUri())
                        .putExtra("sms_body", body)
                )
            }
        }
    }

    val hasLocation =
        ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(
                    context, Manifest.permission.ACCESS_COARSE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED

    val startAnalyze = {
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
    }

    LaunchedEffect(state.saved) {
        if (state.saved) message = ""
    }

    // Tracks conservative UTF-8 byte budget for BLE payloads ("[UNCLASSIFIED] " = 15 bytes)
    val bleBytesUsed = remember(message) {
        message.trim().toByteArray(Charsets.UTF_8).size
    }
    val bleByteLimit = if (state.priority != null) 140 else 125

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .statusBarsPadding()
                )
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
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                // Keeps banners above the keyboard without doubling the nav bar inset
                .consumeWindowInsets(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Primary emergency call action
            Button(
                onClick = {
                    context.startActivity(Intent(Intent.ACTION_DIAL, "tel:112".toUri()))
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = emergencyRed,
                    contentColor = onEmergencyRed
                )
            ) {
                Icon(
                    imageVector = Icons.Filled.Call,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Call 112 — Emergency Helpline",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            OutlinedButton(
                onClick = textContacts,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Text my emergency contacts")
            }

            // 2. Compose & on-device DistilBERT classifier card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = highContrastCardBorder()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Describe your emergency",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = "On-device AI",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = message,
                        onValueChange = {
                            if (it != message) {
                                message = it
                                vm.reset()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        maxLines = 6,
                        shape = RoundedCornerShape(12.dp),
                        placeholder = {
                            Text("e.g., Water entering ground floor, 2 people need rescue")
                        },
                        trailingIcon = if (message.isNotEmpty()) {
                            {
                                IconButton(
                                    onClick = {
                                        message = ""
                                        vm.reset()
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Clear message"
                                    )
                                }
                            }
                        } else null,
                        supportingText = {
                            Text(
                                text = "$bleBytesUsed / $bleByteLimit bytes (BLE limit)",
                                color = if (bleBytesUsed > bleByteLimit) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    )

                    state.error?.let { errorText ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
                            border = highContrastCardBorder()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = errorText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                                if (errorText.startsWith("Priority inference failed:")) {
                                    Text(
                                        text = "You can still continue without an AI label; it will be marked Unclassified for review.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    OutlinedButton(
                                        onClick = { vm.markUnclassified(message) },
                                        enabled = message.isNotBlank() && !state.busy,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text("Continue as Unclassified")
                                    }
                                }
                            }
                        }
                    }

                    if (state.saved) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            border = highContrastCardBorder()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Saved locally and queued for sync when online.",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }
                }
            }

            // 3. Classification result card (Save locally moved into BleSosSection below Send)
            AnimatedVisibility(
                visible = state.priority != null,
                enter = if (reduceAnimations) EnterTransition.None else fadeIn() + expandVertically(),
                exit = if (reduceAnimations) ExitTransition.None else fadeOut() + shrinkVertically()
            ) {
                val priority = state.priority ?: return@AnimatedVisibility
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    border = highContrastCardBorder()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Classification result",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            PriorityBadge(
                                priority = priority,
                                expandUnclassified = true
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = state.fix?.let {
                                    "GPS: ${formatCoords(it.lat, it.lon)}"
                                } ?: "Location not attached",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = { vm.reset() },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Edit")
                            }
                        }
                    }
                }
            }

            // 4. Offline BLE integration (combined Analyse & Send + Save locally below)
            BleSosSection(
                message = message,
                priority = state.priority,
                gps = state.fix?.let { "%.4f,%.4f".format(Locale.US, it.lat, it.lon) },
                onSent = {
                    // Also save it, which queues the upload to the server
                    if (vm.uiState.value.priority == null) vm.markUnclassified(message)
                    vm.save(message)
                    message = ""
                },
                isAnalyzing = state.busy,
                onAnalyze = startAnalyze,
                onSaveLocally = {
                    // If analysis failed, the SOS is still saved, as Unclassified.
                    if (vm.uiState.value.priority == null) vm.markUnclassified(message)
                    vm.save(message)
                }
            )

            // 5. Saved SOS requests
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val hasPending = savedRequests.any {
                    it.status == "QUEUED_OFFLINE" || it.status == "AWAITING_BACKEND"
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Saved requests",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = "${savedRequests.size}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    if (hasPending) {
                        TextButton(
                            onClick = { vm.retryBackendSync() },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Retry sync")
                        }
                    }
                }

                if (savedRequests.isEmpty()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = highContrastCardBorder()
                    ) {
                        Text(
                            text = "No saved SOS requests yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    savedRequests.forEach { request ->
                        SavedSosCard(request = request)
                    }
                }
            }

            // Single consolidated footnote
            Text(
                text = "Demo note: local saves and backend receipts do not alert emergency responders. Bluetooth SOS can keep relaying after you leave this screen, but delivery is not guaranteed.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
            )
        }
    }
}

@Composable
private fun SavedSosCard(request: SosRequest) {
    val timestamp = remember(request.createdAt) {
        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
            .format(request.createdAt)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = highContrastCardBorder()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PriorityBadge(priority = request.predictedPriority ?: "No priority")
                Spacer(Modifier.weight(1f))
                StatusBadge(status = request.status)
            }

            Text(
                text = request.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = timestamp,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (request.latitude != null && request.longitude != null) {
                    Spacer(Modifier.width(12.dp))
                    Icon(
                        imageVector = Icons.Filled.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(2.dp))
                    Text(
                        text = formatCoords(request.latitude, request.longitude),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            request.serverReceiptId?.let { receiptId ->
                Text(
                    text = "Receipt: $receiptId",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PriorityBadge(
    priority: String,
    expandUnclassified: Boolean = false
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val (container, content) = when (priority.lowercase(Locale.ROOT)) {
        "critical" -> if (isDark) {
            Color(0xFF4A1515) to Color(0xFFFFB4AB)
        } else {
            Color(0xFFFDE8E8) to emergencyRed
        }
        "high", "unclassified" -> if (isDark) {
            Color(0xFF4A2C0A) to Color(0xFFFFD180)
        } else {
            Color(0xFFFFF3E0) to Color(0xFFB45309)
        }
        "low" -> MaterialTheme.colorScheme.tertiaryContainer to
                MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant to
                MaterialTheme.colorScheme.onSurfaceVariant
    }

    val label = if (expandUnclassified && priority.equals("Unclassified", ignoreCase = true)) {
        "Unclassified — High"
    } else {
        priority
    }

    Surface(
        shape = RoundedCornerShape(50),
        color = container,
        border = highContrastCardBorder()
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = content,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun StatusBadge(status: String) {
    val (label, container, content) = when (status) {
        "SENT_TO_BACKEND" -> Triple(
            "Synced (demo)",
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer
        )
        "AWAITING_BACKEND" -> Triple(
            "Awaiting sync",
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer
        )
        "QUEUED_OFFLINE" -> Triple(
            "Queued offline",
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
        else -> Triple(
            status,
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    Surface(
        shape = RoundedCornerShape(50),
        color = container,
        border = highContrastCardBorder()
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = content,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
        )
    }
}

private fun formatCoords(lat: Double, lon: Double): String =
    String.format(Locale.ROOT, "%.4f, %.4f", lat, lon)