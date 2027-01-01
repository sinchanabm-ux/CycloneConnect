package com.example.cycloneconnect.ui.screens.sos

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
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
import com.example.cycloneconnect.data.ble.RelayStore
import com.example.cycloneconnect.data.ble.SosText
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds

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
    onSaveLocally: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val currentOnSent by rememberUpdatedState(onSent)
    val currentMessage by rememberUpdatedState(message)
    val currentGps by rememberUpdatedState(gps)
    val currentPriority by rememberUpdatedState(priority)

    // One shared instance. It keeps running in BleRelayService after this screen closes, and
    // it stores received and unsent messages itself, so nothing is lost with the screen.
    val manager = remember { BleSosManagerProvider.getInstance(context.applicationContext) }
    val status by manager.status.collectAsState()
    val paused by manager.paused.collectAsState()
    val inbox by manager.store.inbox.collectAsState()
    val ownMessages by manager.store.own.collectAsState()

    // SOS id waiting for the user to confirm "help is coming" or "I'm safe".
    var confirmHelpFor by remember { mutableStateOf<String?>(null) }
    var confirmSafeFor by remember { mutableStateOf<String?>(null) }

    var notice by remember { mutableStateOf<String?>(null) }
    // Text waiting to be analysed, and whether to then save it instead of sending it.
    var textToAnalyze by remember { mutableStateOf<String?>(null) }
    var saveAfterAnalyze by remember { mutableStateOf(false) }
    val currentOnSaveLocally by rememberUpdatedState(onSaveLocally)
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

    val payload = if (message.isNotBlank() && priority != null) {
        SosText(priority, message, gps).compose()
    } else {
        null
    }
    val payloadBytes = payload?.let(::byteSize) ?: 0
    val tooLong = payload != null && payloadBytes > BleSosManager.MAX_TEXT_BYTES

    // Ignores a repeat of the same message within a few seconds (double-tap).
    val lastSend = remember { mutableStateOf("" to 0L) }
    fun isRepeat(text: String): Boolean {
        val now = SystemClock.elapsedRealtime()
        val (previous, at) = lastSend.value
        if (text == previous && now - at < 3_000L) return true
        lastSend.value = text to now
        return false
    }

    fun triggerBleSend(toSend: String) {
        if (isRepeat(toSend)) return
        // The message is stored first, so it goes out even if permission or Bluetooth comes later.
        if (manager.send(toSend)) {
            notice = null
            requestPermissionsAndStart()
            currentOnSent()
        } else {
            notice = "Message is too long for Bluetooth. Shorten it and send again."
        }
    }

    LaunchedEffect(isAnalyzing, priority, textToAnalyze) {
        val requested = textToAnalyze ?: return@LaunchedEffect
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
        textToAnalyze = null
        analysisSeen = false
        // Editing the text cancels the action. A failed analysis does not: an SOS must still be
        // sent or saved even when the priority model can't run.
        if (currentMessage != requested) return@LaunchedEffect
        if (saveAfterAnalyze) {
            currentOnSaveLocally?.invoke()
        } else {
            val sos = SosText(currentPriority ?: "Unclassified", requested, currentGps)
            val full = sos.compose()
            triggerBleSend(
                if (byteSize(full) <= BleSosManager.MAX_TEXT_BYTES) full else sos.copy(gps = null).compose()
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

    confirmHelpFor?.let { id ->
        ConfirmReply(
            title = "Tell them help is coming?",
            text = "Only send this if you or someone with you is really on the way.",
            confirm = "Help is coming",
            onConfirm = {
                manager.sendHelpComing(id)
                requestPermissionsAndStart()
            },
            onClose = { confirmHelpFor = null }
        )
    }
    confirmSafeFor?.let { id ->
        ConfirmReply(
            title = "Are you safe now?",
            text = "Nearby phones will stop passing on this SOS, and people will be told you no longer need help.",
            confirm = "I'm safe",
            onConfirm = {
                manager.sendSafe(id)
                requestPermissionsAndStart()
            },
            onClose = { confirmSafeFor = null }
        )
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
                            saveAfterAnalyze = false
                            textToAnalyze = message
                            onAnalyze()
                        }
                    },
                    enabled = message.isNotBlank() && !tooLong && !isAnalyzing && (payload != null || onAnalyze != null),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    if (isAnalyzing && !saveAfterAnalyze) {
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
                        onClick = {
                            if (priority != null) {
                                textToAnalyze = null
                                onSaveLocally()
                            } else if (onAnalyze != null) {
                                analysisSeen = false
                                saveAfterAnalyze = true
                                textToAnalyze = message
                                onAnalyze()
                            }
                        },
                        enabled = message.isNotBlank() && !isAnalyzing && (priority != null || onAnalyze != null),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (isAnalyzing && saveAfterAnalyze) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = LocalContentColor.current
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Analysing…")
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Save,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(if (priority == null) "Analyse & Save locally" else "Save locally")
                        }
                    }
                }
            }
        }

        // 2. Received SOS history stack (kept on disk by the relay store)
        if (inbox.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Received SOS History (${inbox.size})",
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

            inbox.forEach { item ->
                val sos = SosText.parse(item.text)
                val cardAccent = when {
                    item.senderSafe -> colorScheme.outline
                    sos.priority == "Critical" -> colorScheme.error
                    else -> colorScheme.primary
                }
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
                                if (sos.priority != null) append(" • ${sos.priority}")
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
                            text = sos.body,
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
                                text = sos.gps?.let { "GPS $it" } ?: "GPS not attached",
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                        if (item.senderSafe) {
                            Text(
                                text = "The sender is safe now. No help needed.",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = colorScheme.onSurface
                            )
                        } else if (item.replied) {
                            Text(
                                text = "You replied: help is coming",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = colorScheme.primary
                            )
                        } else {
                            OutlinedButton(
                                onClick = { confirmHelpFor = item.id },
                                shape = RoundedCornerShape(12.dp)
                            ) { Text("Help is coming") }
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
                            val sos = SosText.parse(own.text)
                            // status is read here so that "expired" appears without a new message.
                            val expired = own.deliveredAtMs == null && !own.markedSafe &&
                                    status.text.isNotEmpty() &&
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
                                            own.markedSafe -> "You said you are safe"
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
                                        text = sos.priority?.let { "$it: ${sos.body}" } ?: sos.body,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colorScheme.onSurfaceVariant,
                                        maxLines = 2
                                    )
                                    if (own.helpReplies > 0 && !own.markedSafe) {
                                        Text(
                                            text = if (own.helpReplies == 1) {
                                                "Someone replied: help is coming"
                                            } else {
                                                "${own.helpReplies} people replied: help is coming"
                                            },
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = colorScheme.onSurface
                                        )
                                    }
                                    sos.gps?.let { g ->
                                        Text(
                                            text = "GPS $g",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (own.deliveredAtMs != null && !own.markedSafe) {
                                        TextButton(onClick = { confirmSafeFor = own.id }) { Text("I'm safe now") }
                                    }
                                    if (expired) {
                                        TextButton(
                                            onClick = {
                                                if (isRepeat(own.text)) return@TextButton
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

@Composable
private fun ConfirmReply(
    title: String,
    text: String,
    confirm: String,
    onConfirm: () -> Unit,
    onClose: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm()
                    onClose()
                }
            ) { Text(confirm) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } }
    )
}