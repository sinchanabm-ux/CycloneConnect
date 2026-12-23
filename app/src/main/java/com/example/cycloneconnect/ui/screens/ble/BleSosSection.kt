package com.example.cycloneconnect.ui.screens.ble

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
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
import androidx.compose.material.icons.filled.Warning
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
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.cycloneconnect.data.ble.BleSosManagerProvider
import com.example.cycloneconnect.data.ble.RelayStore
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds

private val RECEIVED_TAG_REGEX =
    Regex("^\\[(LOW|HIGH|CRITICAL|UNCLASSIFIED)]\\s*(.*)$", RegexOption.DOT_MATCHES_ALL)

@Composable
fun BleSosSection(
    message: String,
    priority: String?,
    gps: String?,
    onSent: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var status by remember { mutableStateOf("Preparing nearby SOS receiver…") }
    var isSending by remember { mutableStateOf(false) }
    var received by remember { mutableStateOf("") }
    var permissionsReady by remember { mutableStateOf(false) }
    var pausedByUser by remember { mutableStateOf(false) }
    var startReceiverAfterBluetooth by remember { mutableStateOf(false) }
    var sendPayloadAfterEnable by remember { mutableStateOf<String?>(null) }
    var userSending by remember { mutableStateOf(false) }
    val currentOnSent by rememberUpdatedState(onSent)
    val relay = remember { RelayStore(context.applicationContext) }
    val done = remember { mutableSetOf<String>() }

    // Single shared singleton instance — avoids dual GATT server / advertiser collisions
    val manager = remember { BleSosManagerProvider.getInstance(context.applicationContext) }
    val isScanning by manager.isScanning.collectAsState()
    val isBroadcasting by manager.isBroadcasting.collectAsState()
    val receivedBeacons by manager.receivedBeacons.collectAsState()

    DisposableEffect(manager) {
        manager.setCallbacks(
            onStatus = {
                status = it
                if (userSending && it == "SOS sent to nearby phone.") {
                    userSending = false
                    currentOnSent()
                }
            },
            onMessage = { raw -> relay.receive(raw)?.let { received = it } },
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

    val enableBluetoothLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        if (bluetoothEnabled()) {
            val pending = sendPayloadAfterEnable
            sendPayloadAfterEnable = null
            if (pending != null) {
                manager.send(pending, done)
            } else if (startReceiverAfterBluetooth && !pausedByUser) {
                manager.startReceiving()
            }
            startReceiverAfterBluetooth = false
        } else {
            sendPayloadAfterEnable = null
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
                    manager.send(pending, done)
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
            status = "Bluetooth permission is required for nearby SOS."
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

    val payload = priority?.let {
        "[${it.uppercase(Locale.ROOT)}] ${message.trim()}" + (gps?.let { g -> "\nGPS $g" } ?: "")
    }
    val payloadBytes = payload?.toByteArray(Charsets.UTF_8)?.size ?: 0
    val tooLong = payload != null && payloadBytes > 165

    val dotColor: Color = when {
        pausedByUser -> MaterialTheme.colorScheme.outline
        status.contains("fail", true) ||
                status.contains("not support", true) ||
                status.contains("off", true) ||
                status.contains("required", true) ||
                status.contains("unavailable", true) -> MaterialTheme.colorScheme.error
        status.contains("active", true) ||
                status.contains("sent", true) ||
                status.contains("received", true) -> MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.primary
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (received.isNotBlank()) {
            val match = RECEIVED_TAG_REGEX.matchEntire(received.trim())
            val tag = match?.groupValues?.get(1)
            val body = match?.groupValues?.get(2)?.ifBlank { received } ?: received

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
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
                            imageVector = Icons.Filled.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (tag != null) "Received SOS • $tag" else "Received SOS",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { received = "" },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Dismiss received SOS",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Text(
                        text = body,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                        color = MaterialTheme.colorScheme.onSurface,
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
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (isScanning || isBroadcasting || receivedBeacons.isNotEmpty()) {
                    Text(
                        text = "Beacons seen: ${receivedBeacons.size}" +
                                (if (isBroadcasting) " • Broadcasting" else "") +
                                (if (isScanning) " • Scanning" else ""),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (tooLong) {
                    Text(
                        text = "Payload is $payloadBytes/165 bytes — shorten your message to send via Bluetooth.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                val sendingLabel = when {
                    status.startsWith("Searching") -> "Searching…"
                    status.startsWith("Nearby receiver") -> "Connecting…"
                    else -> "Sending SOS…"
                }

                Button(
                    onClick = {
                        userSending = true
                        val toSend = payload ?: return@Button
                        if (!permissionsReady) {
                            sendPayloadAfterEnable = toSend
                            val missing = permissions.filter {
                                ContextCompat.checkSelfPermission(context, it) !=
                                        PackageManager.PERMISSION_GRANTED
                            }
                            permissionLauncher.launch(missing.toTypedArray())
                        } else if (!bluetoothEnabled()) {
                            sendPayloadAfterEnable = toSend
                            enableBluetoothLauncher.launch(
                                Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
                            )
                        } else {
                            pausedByUser = false
                            manager.send(relay.queueOwn(toSend), done)
                        }
                    },
                    enabled = priority != null && message.isNotBlank() && !tooLong,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    if (isSending) {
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
                                priority == null -> "Analyse message to send via BLE"
                                !permissionsReady -> "Allow Bluetooth & send SOS"
                                else -> "Send SOS to nearby phone"
                            }
                        )
                    }
                }
            }
        }
    }
}