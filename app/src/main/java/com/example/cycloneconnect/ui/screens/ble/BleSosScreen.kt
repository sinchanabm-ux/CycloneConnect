package com.example.cycloneconnect.ui.screens.ble

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.cycloneconnect.data.ble.BleSosManager
import com.example.cycloneconnect.ui.theme.AppTopBar

@Composable
fun BleSosScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var status by remember { mutableStateOf("Preparing nearby SOS receiver…") }
    var received by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("Emergency! I need help.") }
    var manager by remember { mutableStateOf<BleSosManager?>(null) }
    var permissionsReady by remember { mutableStateOf(false) }
    var bluetoothReady by remember { mutableStateOf(false) }
    var startReceiverAfterBluetooth by remember { mutableStateOf(false) }

    val permissions = remember {
        if (Build.VERSION.SDK_INT >= 31) arrayOf(
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.BLUETOOTH_ADVERTISE
        ) else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    fun bluetoothEnabled(): Boolean {
        val adapter = (context.getSystemService(android.content.Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter
        return adapter?.isEnabled == true
    }

    fun startReceiverIfReady() {
        if (permissionsReady && bluetoothEnabled()) {
            bluetoothReady = true
            manager?.startReceiving()
        }
    }

    val enableBluetoothLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        if (bluetoothEnabled()) {
            bluetoothReady = true
            if (startReceiverAfterBluetooth) manager?.startReceiving()
            startReceiverAfterBluetooth = false
        } else status = "Bluetooth is off. Turn it on to use nearby SOS."
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants.values.all { it }
        permissionsReady = granted
        if (granted) {
            if (bluetoothEnabled()) {
                bluetoothReady = true
                manager?.startReceiving()
            } else {
                startReceiverAfterBluetooth = true
                status = "Please enable Bluetooth once. Receiver will start automatically."
                enableBluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
            }
        } else status = "Bluetooth permission is needed for nearby SOS. Allow it to continue."
    }

    DisposableEffect(Unit) {
        manager = BleSosManager(context.applicationContext,
            onStatus = { status = it },
            onMessage = { received = it }
        )
        onDispose { manager?.close(); manager = null }
    }

    // Request permissions on entry; after the first grant, receiver mode starts automatically.
    LaunchedEffect(Unit) {
        val missing = permissions.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) {
            permissionsReady = true
            if (bluetoothEnabled()) {
                bluetoothReady = true
                manager?.startReceiving()
            } else {
                startReceiverAfterBluetooth = true
                status = "Enable Bluetooth once; nearby SOS receiving starts automatically."
                enableBluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
            }
        } else {
            status = "Allow Bluetooth permission once; nearby SOS receiving starts automatically."
            permissionLauncher.launch(missing.toTypedArray())
        }
    }

    DisposableEffect(lifecycleOwner, permissionsReady) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && permissionsReady && bluetoothEnabled()) {
                bluetoothReady = true
                manager?.startReceiving()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(topBar = {
        Column {
            Box(Modifier.fillMaxWidth().statusBarsPadding())
            AppTopBar(title = "Offline BLE SOS", navigationIcon = {
                IconButton(onClick = onBackClick) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            })
        }
    }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Nearby phone-to-phone SOS", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("Keep CycloneConnect open on both phones and Bluetooth enabled. This phone automatically becomes ready to receive SOS messages. On the sending phone, enter a message and tap Send SOS.")

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("AUTOMATIC RECEIVER", fontWeight = FontWeight.Bold)
                    Text(if (bluetoothReady) "Receiver is active and discoverable nearby." else status,
                        color = MaterialTheme.colorScheme.primary)
                    Text("No Receive button is needed. The app starts receiving automatically when this screen opens.", style = MaterialTheme.typography.bodySmall)
                }
            }

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("SEND AN SOS", fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = message, onValueChange = { message = it },
                        modifier = Modifier.fillMaxWidth(), label = { Text("SOS message") }, minLines = 2
                    )
                    Button(
                        onClick = {
                            if (!permissionsReady) {
                                val missing = permissions.filter { ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED }
                                permissionLauncher.launch(missing.toTypedArray())
                            } else if (!bluetoothEnabled()) {
                                startReceiverAfterBluetooth = false
                                enableBluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                            } else manager?.send(message)
                        },
                        enabled = message.isNotBlank(), modifier = Modifier.fillMaxWidth()
                    ) { Text("Find nearby phone and send SOS") }
                    Text("The app searches automatically and sends when it finds another CycloneConnect receiver.", style = MaterialTheme.typography.bodySmall)
                }
            }

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("STATUS", fontWeight = FontWeight.Bold)
                    Text(status, color = MaterialTheme.colorScheme.primary)
                    if (received.isNotBlank()) {
                        Divider()
                        Text("RECEIVED SOS", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                        Text(received, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            OutlinedButton(onClick = { manager?.close(); bluetoothReady = false; status = "BLE stopped." }, modifier = Modifier.fillMaxWidth()) {
                Text("Stop BLE")
            }
            Text("Demo limitation: one-to-one short text transfer between nearby phones while the app is open. It does not yet relay messages through multiple phones or guarantee emergency-service delivery.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
