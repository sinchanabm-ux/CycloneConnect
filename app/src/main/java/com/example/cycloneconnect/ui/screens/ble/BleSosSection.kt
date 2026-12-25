package com.example.cycloneconnect.ui.screens.ble

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.cycloneconnect.data.ble.BleProblem
import com.example.cycloneconnect.data.ble.BleRelayService
import com.example.cycloneconnect.data.ble.BleSosManager
import com.example.cycloneconnect.data.ble.BleSosManagerProvider
import com.example.cycloneconnect.data.ble.InboxMessage
import com.example.cycloneconnect.data.ble.RelayStore
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds

private val RECEIVED_TAG_REGEX =
    Regex("^\\[(R|Y|G|U|LOW|HIGH|CRITICAL|UNCLASSIFIED)]\\s*(.*)$", RegexOption.DOT_MATCHES_ALL)

private class ReceivedSosItem(
    val id: String,
    val priorityLabel: String?,
    val body: String,
    val gps: String?,
    val receivedAtMs: Long
)

private fun wireCodeToLabel(code: String?): String? = when (code?.uppercase(Locale.ROOT)) {
    "R", "CRITICAL" -> "Critical"
    "Y", "HIGH" -> "High"
    "G", "LOW" -> "Low"
    "U", "UNCLASSIFIED" -> "Unclassified"
    else -> null
}

private fun splitBodyAndGps(text: String): Pair<String, String?> {
    val idx = text.lastIndexOf("\nGPS ")
    if (idx == -1) return text.trim() to null
    val body = text.substring(0, idx).trim()
    val gps = text.substring(idx + 5).trim().ifBlank { null }
    return body to gps
}

private fun InboxMessage.toItem(): ReceivedSosItem {
    val trimmed = text.trim()
    val match = RECEIVED_TAG_REGEX.matchEntire(trimmed)
    val stripped = match?.groupValues?.get(2)?.ifBlank { trimmed } ?: trimmed
    val (body, gps) = splitBodyAndGps(stripped)
    return ReceivedSosItem(id, wireCodeToLabel(match?.groupValues?.get(1)), body, gps, receivedAtMs)
}

private fun buildPayload(text: String, fix: String?): String =
    text.trim() + (fix?.takeIf { it.isNotBlank() }?.let { g -> "\nGPS $g" } ?: "")

private fun byteSize(text: String) = text.toByteArray(Charsets.UTF_8).size

@Composable
fun BleSosSection(
    message: String,
    priority: String?,
    gps: String?,
    onSent: () -> Unit,
    modifier: Modifier = Modifier,
    isAnalyzing: Boolean = false,
    onAnalyze: (() -> Unit)? = null,
    onSaveLocally: (() -> Unit)? = null,
    canSaveLocally: Boolean = false
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val currentOnSent by rememberUpdatedState(onSent)
    val currentMessage by rememberUpdatedState(message)
    val currentGps by rememberUpdatedState(gps)

    // One shared instance. It keeps running in BleRelayService after this screen closes, and
    // it stores received and unsent messages itself, so nothing is lost with the screen.
    val manager = remember { BleSosManagerProvider.getInstance(context.applicationContext) }
    val status by manager.status.collectAsState()
    val paused by manager.paused.collectAsState()
    val inbox by manager.store.inbox.collectAsState()
    val ownMessages by manager.store.own.collectAsState()
    val receivedHistory = remember(inbox) { inbox.map { it.toItem() } }

    var notice by remember { mutableStateOf<String?>(null) }
    // Text the user asked to send while it still has to be analysed.
    var sendAfterAnalyze by remember { mutableStateOf<String?>(null) }
    var analysisSeen by remember { mutableStateOf(false) }

    val required = remember {
        if (Build.VERSION.SDK_INT >= 31) arrayOf(
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.BLUETOOTH_ADVERTISE
        ) else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    fun permissionsGranted() = required.all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

    var permissionsReady by remember { mutableStateOf(permissionsGranted()) }

    fun bluetoothEnabled(): Boolean {
        val adapter = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
        return adapter?.isEnabled == true
    }

    // The manager notices by itself when Bluetooth or Location is switched on.
    val settingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { }

    fun startNearby() {
        BleRelayService.start(context)
        if (!bluetoothEnabled()) {
            runCatching { settingsLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        permissionsReady = permissionsGranted()
        if (permissionsReady) {
            notice = null
            startNearby()
        } else {
            notice = "Allow the Bluetooth permission in system settings to use nearby SOS."
        }
    }

    fun requestPermissionsAndStart() {
        permissionsReady = permissionsGranted()
        if (permissionsReady) {
            startNearby()
            return
        }
        // Notifications are optional: they announce an SOS received in the background.
        val wanted = if (Build.VERSION.SDK_INT >= 33) {
            required + Manifest.permission.POST_NOTIFICATIONS
        } else {
            required
        }
        permissionLauncher.launch(wanted)
    }

    val payload = if (message.isNotBlank() && priority != null) buildPayload(message, gps) else null
    val payloadBytes = payload?.let(::byteSize) ?: 0
    val tooLong = payload != null && payloadBytes > BleSosManager.MAX_TEXT_BYTES

    fun triggerBleSend(toSend: String) {
        // The message is stored first, so it goes out even if permission or Bluetooth comes later.
        if (manager.send(toSend)) {
            notice = null
            requestPermissionsAndStart()
            currentOnSent()
        } else {
            notice = "Message is too long for Bluetooth. Shorten it and send again."
        }
    }

    LaunchedEffect(isAnalyzing, priority, sendAfterAnalyze) {
        val requested = sendAfterAnalyze ?: return@LaunchedEffect
        if (isAnalyzing) {
            analysisSeen = true
            return@LaunchedEffect
        }
        if (!analysisSeen && priority == null) {
            // Not started yet (a location prompt may be open), or it failed too fast to notice.
            do {
                delay(1_500L.milliseconds)
            } while (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
        }
        sendAfterAnalyze = null
        analysisSeen = false
        // Editing the text cancels the send. A failed analysis does not: an SOS must go out
        // even when the priority model can't run.
        if (currentMessage == requested) {
            val full = buildPayload(requested, currentGps)
            triggerBleSend(
                if (byteSize(full) <= BleSosManager.MAX_TEXT_BYTES) full else requested.trim()
            )
        }
    }

    LaunchedEffect(Unit) {
        if (manager.paused.value) return@LaunchedEffect
        val askNotifications = Build.VERSION.SDK_INT >= 33 && permissionsGranted() &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
        if (askNotifications) {
            BleRelayService.start(context)
            permissionLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
        } else {
            requestPermissionsAndStart()
        }
    }

    val colorScheme = MaterialTheme.colorScheme
    val dotColor: Color = when {
        paused -> colorScheme.outline
        !permissionsReady || status.problem != null -> colorScheme.error
        status.nearbyDevices > 0 -> colorScheme.onTertiaryContainer
        else -> colorScheme.primary
    }

    val timeFormatter = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Controls card FIRST (Analyse & Send + Save locally above history)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = colorScheme.surface,
            border = BorderStroke(1.dp, colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(dotColor, CircleShape)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Nearby Bluetooth SOS",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            if (paused) requestPermissionsAndStart() else BleRelayService.stop(context)
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(if (paused) "Resume" else "Pause")
                    }
                }

                Text(
                    text = notice ?: status.text,
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant
                )

                if (status.problem == BleProblem.BLUETOOTH_OFF) {
                    TextButton(onClick = { startNearby() }) { Text("Turn on Bluetooth") }
                } else if (status.problem == BleProblem.LOCATION_OFF) {
                    TextButton(
                        onClick = {
                            runCatching {
                                settingsLauncher.launch(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                            }
                        }
                    ) { Text("Turn on Location") }
                }

                if (tooLong) {
                    Text(
                        text = "Payload is $payloadBytes/${BleSosManager.MAX_TEXT_BYTES} bytes — shorten your message to send via Bluetooth.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.error
                    )
                }

                Button(
                    onClick = {
                        if (message.isBlank()) return@Button
                        if (payload != null) {
                            triggerBleSend(payload)
                        } else if (onAnalyze != null) {
                            analysisSeen = false
                            sendAfterAnalyze = message
                            onAnalyze()
                        }
                    },
                    enabled = message.isNotBlank() && !tooLong && !isAnalyzing && (payload != null || onAnalyze != null),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    if (isAnalyzing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = LocalContentColor.current
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Analysing…")
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = when {
                                payload == null -> "Analyse & Send SOS"
                                !permissionsReady -> "Allow Bluetooth & Send SOS"
                                else -> "Send SOS to nearby devices"
                            }
                        )
                    }
                }

                if (onSaveLocally != null) {
                    OutlinedButton(
                        onClick = onSaveLocally,
                        enabled = canSaveLocally && message.isNotBlank() && !isAnalyzing,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Save,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Save locally")
                    }
                }
            }
        }

        // 2. Received SOS history stack (kept on disk by the relay store)
        if (receivedHistory.isNotEmpty()) {
            val cardAccent = colorScheme.primary

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Received SOS History (${receivedHistory.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = { manager.store.clearInbox() },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text("Clear all")
                }
            }

            receivedHistory.forEach { item ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, cardAccent.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = null,
                                tint = cardAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            val header = buildString {
                                append("Received")
                                if (item.priorityLabel != null) append(" • ${item.priorityLabel}")
                                append(" • ${timeFormatter.format(Date(item.receivedAtMs))}")
                            }
                            Text(
                                text = header,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = cardAccent,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { manager.store.dismiss(item.id) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Dismiss received SOS",
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Text(
                            text = item.body,
                            style = MaterialTheme.typography.bodyLarge,
                            color = colorScheme.onSurface
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.LocationOn,
                                contentDescription = null,
                                tint = colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = item.gps?.let { "GPS $it" } ?: "GPS not attached",
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // 3. Own SOS messages and whether another device has confirmed them
        if (ownMessages.isNotEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Your nearby SOS messages (${ownMessages.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurface
                    )
                    ownMessages.take(5).forEach { own ->
                        key(own.id) {
                            val (body, ownGps) = splitBodyAndGps(own.text)
                            // status is read here so that "expired" appears without a new message.
                            val expired = own.deliveredAtMs == null && status.text.isNotEmpty() &&
                                    System.currentTimeMillis() - own.queuedAtMs > RelayStore.FORWARD_MS
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = when {
                                            own.deliveredAtMs != null ->
                                                "Delivered ${timeFormatter.format(Date(own.deliveredAtMs))}"
                                            expired -> "Not delivered. No device came in range."
                                            else -> "Waiting for a nearby device…"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (expired) colorScheme.error else colorScheme.primary
                                    )
                                    Text(
                                        text = body,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colorScheme.onSurfaceVariant,
                                        maxLines = 2
                                    )
                                    ownGps?.let { g ->
                                        Text(
                                            text = "GPS $g",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (expired) {
                                        TextButton(
                                            onClick = {
                                                manager.store.cancelOwn(own.id)
                                                if (manager.send(own.text)) requestPermissionsAndStart()
                                            }
                                        ) { Text("Send again") }
                                    }
                                }
                                IconButton(
                                    onClick = { manager.store.cancelOwn(own.id) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Remove this SOS and stop sending it",
                                        tint = colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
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