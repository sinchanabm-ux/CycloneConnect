package com.example.cycloneconnect.ui.screens.ble

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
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
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.cycloneconnect.data.ble.BleSosManagerProvider
import com.example.cycloneconnect.data.ble.RelayStore
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.time.Duration.Companion.milliseconds

private const val TAG = "BleSosSection"

private val RECEIVED_TAG_REGEX =
    Regex("^\\[(R|Y|G|U|LOW|HIGH|CRITICAL|UNCLASSIFIED)]\\s*(.*)$", RegexOption.DOT_MATCHES_ALL)

data class ReceivedSosItem(
    val id: String = UUID.randomUUID().toString(),
    val priorityLabel: String?,
    val body: String,
    val gps: String?,
    val receivedAtMs: Long = System.currentTimeMillis()
)

data class SentSosItem(
    val id: String = UUID.randomUUID().toString(),
    val body: String,
    val gps: String?,
    val sentAtMs: Long = System.currentTimeMillis()
)

private val ReceivedHistorySaver = Saver<MutableList<ReceivedSosItem>, ArrayList<ArrayList<String?>>>(
    save = { list ->
        ArrayList(
            list.map { item ->
                arrayListOf(
                    item.id,
                    item.priorityLabel,
                    item.body,
                    item.gps,
                    item.receivedAtMs.toString()
                )
            }
        )
    },
    restore = { rows ->
        rows.mapNotNull { row ->
            if (row.size < 5) return@mapNotNull null
            ReceivedSosItem(
                id = row[0] ?: UUID.randomUUID().toString(),
                priorityLabel = row[1],
                body = row[2] ?: "",
                gps = row[3],
                receivedAtMs = row[4]?.toLongOrNull() ?: System.currentTimeMillis()
            )
        }.toMutableStateList()
    }
)

private val SentHistorySaver = Saver<MutableList<SentSosItem>, ArrayList<ArrayList<String?>>>(
    save = { list ->
        ArrayList(
            list.map { item ->
                arrayListOf(
                    item.id,
                    item.body,
                    item.gps,
                    item.sentAtMs.toString()
                )
            }
        )
    },
    restore = { rows ->
        rows.mapNotNull { row ->
            if (row.size < 4) return@mapNotNull null
            SentSosItem(
                id = row[0] ?: UUID.randomUUID().toString(),
                body = row[1] ?: "",
                gps = row[2],
                sentAtMs = row[3]?.toLongOrNull() ?: System.currentTimeMillis()
            )
        }.toMutableStateList()
    }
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
    val lifecycleOwner = LocalLifecycleOwner.current

    var status by rememberSaveable { mutableStateOf("Preparing nearby SOS receiver…") }
    var isSending by remember { mutableStateOf(false) }
    val receivedHistory = rememberSaveable(saver = ReceivedHistorySaver) {
        mutableStateListOf()
    }
    val sentHistory = rememberSaveable(saver = SentHistorySaver) {
        mutableStateListOf()
    }
    var permissionsReady by remember { mutableStateOf(false) }
    var pausedByUser by rememberSaveable { mutableStateOf(false) }
    var startReceiverAfterBluetooth by remember { mutableStateOf(false) }
    var sendPayloadAfterEnable by remember { mutableStateOf<String?>(null) }
    var sendAfterAnalyze by remember { mutableStateOf(false) }
    var userSending by remember { mutableStateOf(false) }
    var activeSendPayload by remember { mutableStateOf<String?>(null) }
    val currentOnSent by rememberUpdatedState(onSent)
    val relay = remember { RelayStore(context.applicationContext) }
    val done = remember { mutableSetOf<String>() }

    // Single shared singleton instance — avoids dual GATT server / advertiser collisions
    val manager = remember { BleSosManagerProvider.getInstance(context.applicationContext) }
    val isScanning by manager.isScanning.collectAsState()
    val isBroadcasting by manager.isBroadcasting.collectAsState()
    val receivedBeacons by manager.receivedBeacons.collectAsState()

    fun appendReceivedSos(raw: String) {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return
        val match = RECEIVED_TAG_REGEX.matchEntire(trimmed)
        val label = wireCodeToLabel(match?.groupValues?.get(1))
        val stripped = match?.groupValues?.get(2)?.ifBlank { trimmed } ?: trimmed
        val (body, parsedGps) = splitBodyAndGps(stripped)

        val duplicate = receivedHistory.firstOrNull()?.let {
            it.priorityLabel == label && it.body == body && it.gps == parsedGps
        } == true
        if (!duplicate) {
            receivedHistory.add(
                0,
                ReceivedSosItem(priorityLabel = label, body = body, gps = parsedGps)
            )
            if (receivedHistory.size > 25) {
                receivedHistory.removeAt(receivedHistory.lastIndex)
            }
        }
    }

    fun recordSentSos(payloadText: String) {
        val stripped = RECEIVED_TAG_REGEX.matchEntire(payloadText.trim())?.groupValues?.get(2)
            ?.ifBlank { payloadText } ?: payloadText
        val (body, parsedGps) = splitBodyAndGps(stripped)
        sentHistory.add(0, SentSosItem(body = body, gps = parsedGps))
        if (sentHistory.size > 15) {
            sentHistory.removeAt(sentHistory.lastIndex)
        }
    }

    DisposableEffect(manager) {
        manager.setCallbacks(
            onStatus = {
                status = it
                if (userSending && it == "SOS sent to nearby phone.") {
                    userSending = false
                    activeSendPayload?.let(::recordSentSos)
                    activeSendPayload = null
                    currentOnSent()
                }
            },
            onMessage = { raw ->
                Log.d(TAG, "onMessage raw=$raw")
                relay.receive(raw)?.let { relayed ->
                    Log.d(TAG, "relay.receive=$relayed")
                    appendReceivedSos(relayed)
                }
            },
            onSendingChanged = { isSending = it }
        )
        onDispose {
            manager.close()
        }
    }

    val permissions = remember {
        if (Build.VERSION.SDK_INT >= 31) arrayOf(
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.BLUETOOTH_ADVERTISE
        ) else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    fun bluetoothEnabled(): Boolean {
        val adapter = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
        return adapter?.isEnabled == true
    }

    fun buildPayload(text: String, fix: String?): String =
        text.trim() + (fix?.takeIf { it.isNotBlank() }?.let { g -> "\nGPS $g" } ?: "")

    val payload = if (message.isNotBlank() && priority != null) {
        buildPayload(message, gps)
    } else {
        null
    }
    val payloadBytes = payload?.toByteArray(Charsets.UTF_8)?.size ?: 0
    val tooLong = payload != null && payloadBytes > 165

    val enableBluetoothLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        if (bluetoothEnabled()) {
            val pending = sendPayloadAfterEnable
            sendPayloadAfterEnable = null
            if (pending != null) {
                manager.send(relay.queueOwn(pending), done)
            } else if (startReceiverAfterBluetooth && !pausedByUser) {
                manager.startReceiving()
            }
            startReceiverAfterBluetooth = false
        } else {
            sendPayloadAfterEnable = null
            activeSendPayload = null
            status = "Bluetooth is off. Turn it on to use nearby SOS."
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants.values.all { it }
        permissionsReady = granted
        if (granted) {
            if (bluetoothEnabled()) {
                val pending = sendPayloadAfterEnable
                sendPayloadAfterEnable = null
                if (pending != null) {
                    manager.send(relay.queueOwn(pending), done)
                } else if (!pausedByUser) {
                    manager.startReceiving()
                }
            } else {
                startReceiverAfterBluetooth = sendPayloadAfterEnable == null
                status = "Turn on Bluetooth to start nearby SOS."
                enableBluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
            }
        } else {
            sendPayloadAfterEnable = null
            activeSendPayload = null
            status = "Bluetooth permission is required for nearby SOS."
        }
    }

    fun triggerBleSend(toSend: String) {
        Log.d(TAG, "triggerBleSend payload=$toSend")
        userSending = true
        activeSendPayload = toSend
        if (!permissionsReady) {
            sendPayloadAfterEnable = toSend
            val missing = permissions.filter {
                ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
            }
            permissionLauncher.launch(missing.toTypedArray())
        } else if (!bluetoothEnabled()) {
            sendPayloadAfterEnable = toSend
            enableBluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
        } else {
            pausedByUser = false
            manager.send(relay.queueOwn(toSend), done)
        }
    }

    LaunchedEffect(priority, isAnalyzing, sendAfterAnalyze) {
        if (sendAfterAnalyze && !isAnalyzing && priority != null && message.isNotBlank()) {
            sendAfterAnalyze = false
            val builtPayload = buildPayload(message, gps)
            if (builtPayload.toByteArray(Charsets.UTF_8).size <= 165) {
                triggerBleSend(builtPayload)
            }
        }
    }

    LaunchedEffect(Unit) {
        val missing = permissions.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) {
            permissionsReady = true
            if (bluetoothEnabled()) {
                manager.startReceiving()
            } else {
                startReceiverAfterBluetooth = true
                status = "Turn on Bluetooth to start receiving nearby SOS."
                enableBluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
            }
        } else {
            status = "Allow Bluetooth permission to enable nearby SOS."
            permissionLauncher.launch(missing.toTypedArray())
        }
    }

    LaunchedEffect(permissionsReady, pausedByUser) {
        var turn = 0
        while (permissionsReady && !pausedByUser) {
            delay(30_000.milliseconds)
            val queue = relay.outgoing()
            if (!isSending && bluetoothEnabled() && queue.isNotEmpty()) {
                userSending = false
                manager.send(queue[turn++ % queue.size], done)
            }
        }
    }

    DisposableEffect(lifecycleOwner, permissionsReady, pausedByUser) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME &&
                !pausedByUser &&
                permissionsReady &&
                bluetoothEnabled()
            ) {
                manager.startReceiving()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val colorScheme = MaterialTheme.colorScheme
    val dotColor: Color = when {
        pausedByUser -> colorScheme.outline
        status.contains("fail", true) ||
                status.contains("not support", true) ||
                status.contains("off", true) ||
                status.contains("required", true) ||
                status.contains("unavailable", true) -> colorScheme.error
        status.contains("active", true) ||
                status.contains("sent", true) ||
                status.contains("received", true) -> colorScheme.onTertiaryContainer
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
                            if (pausedByUser) {
                                pausedByUser = false
                                if (!permissionsReady) {
                                    val missing = permissions.filter {
                                        ContextCompat.checkSelfPermission(context, it) !=
                                                PackageManager.PERMISSION_GRANTED
                                    }
                                    permissionLauncher.launch(missing.toTypedArray())
                                } else if (!bluetoothEnabled()) {
                                    startReceiverAfterBluetooth = true
                                    enableBluetoothLauncher.launch(
                                        Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
                                    )
                                } else {
                                    manager.startReceiving()
                                }
                            } else {
                                pausedByUser = true
                                isSending = false
                                manager.close()
                                status = "Receiver paused."
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(if (pausedByUser) "Resume" else "Pause")
                    }
                }

                Text(
                    text = status,
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant
                )

                if (isScanning || isBroadcasting || receivedBeacons.isNotEmpty()) {
                    Text(
                        text = "Beacons seen: ${receivedBeacons.size}" +
                                (if (isBroadcasting) " • Broadcasting" else "") +
                                (if (isScanning) " • Scanning" else ""),
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onSurfaceVariant
                    )
                }

                if (tooLong) {
                    Text(
                        text = "Payload is $payloadBytes/165 bytes — shorten your message to send via Bluetooth.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.error
                    )
                }

                val sendingLabel = when {
                    isAnalyzing -> "Analysing…"
                    status.startsWith("Searching") -> "Searching…"
                    status.startsWith("Nearby receiver") -> "Connecting…"
                    else -> "Sending SOS…"
                }

                Button(
                    onClick = {
                        if (message.isBlank()) return@Button
                        if (payload != null) {
                            triggerBleSend(payload)
                        } else if (onAnalyze != null) {
                            sendAfterAnalyze = true
                            onAnalyze()
                        }
                    },
                    enabled = message.isNotBlank() && !tooLong && !isAnalyzing && (payload != null || onAnalyze != null),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    if (isSending || isAnalyzing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = LocalContentColor.current
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(sendingLabel)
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
                                else -> "Send SOS to nearby phone"
                            }
                        )
                    }
                }

                if (onSaveLocally != null) {
                    OutlinedButton(
                        onClick = onSaveLocally,
                        enabled = canSaveLocally && message.isNotBlank() && !isAnalyzing && !isSending,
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

        // 2. Received SOS history stack (persists across rotation via rememberSaveable)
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
                    onClick = { receivedHistory.clear() },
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
                                onClick = { receivedHistory.removeAll { it.id == item.id } },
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

        // 3. Sent SOS history (persists across rotation via rememberSaveable)
        if (sentHistory.isNotEmpty()) {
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
                        text = "Sent via BLE (${sentHistory.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurface
                    )
                    sentHistory.take(5).forEach { sent ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(
                                text = "Sent ${timeFormatter.format(Date(sent.sentAtMs))}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colorScheme.primary
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = sent.body,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colorScheme.onSurfaceVariant,
                                    maxLines = 2
                                )
                                sent.gps?.let { g ->
                                    Text(
                                        text = "GPS $g",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colorScheme.onSurfaceVariant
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