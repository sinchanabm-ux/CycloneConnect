package com.example.cycloneconnect.data.ble

import android.Manifest
import android.bluetooth.*
import android.bluetooth.le.*
import android.content.Context
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid
import androidx.core.content.ContextCompat
import java.util.UUID

@Suppress("DEPRECATION")class BleSosManager(
    private val context: Context,
    private val onStatus: (String) -> Unit,
    private val onMessage: (String) -> Unit,
    private val onSendingChanged: (Boolean) -> Unit = {}
) {
    companion object {
        val SERVICE_UUID: UUID = UUID.fromString("7a1e0001-6f4b-4a9d-9d4b-6c6f6e656374")
        val MESSAGE_UUID: UUID = UUID.fromString("7a1e0002-6f4b-4a9d-9d4b-6c6f6e656374")
        private const val SCAN_TIMEOUT_MS = 20_000L
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter get() = manager?.adapter
    private var advertiser: BluetoothLeAdvertiser? = null
    private var advertiseCallback: AdvertiseCallback? = null
    private var scanner: BluetoothLeScanner? = null
    @Volatile private var server: BluetoothGattServer? = null
    @Volatile private var client: BluetoothGatt? = null
    private var scanCallback: ScanCallback? = null
    private var pendingMessage: String? = null
    @Volatile private var lastWriteSucceeded = false

    @Volatile private var busy = false
    private var listenWanted = false

    private fun postStatus(text: String) {
        mainHandler.post { onStatus(text) }
    }

    private fun postMessage(text: String) {
        mainHandler.post { onMessage(text) }
    }

    private fun postSending(sending: Boolean) {
        busy = sending
        mainHandler.post {
            if (!sending) mainHandler.removeCallbacks(scanTimeoutRunnable)
            onSendingChanged(sending)
            if (!sending) startAdvertising()   // back to listening
        }
    }

    private val scanTimeoutRunnable = Runnable {
        if (busy) {
            stopScanning()
            val gatt = client
            client = null
            pendingMessage = null
            try {
                gatt?.disconnect()
                gatt?.close()
            } catch (_: SecurityException) {
                // Permission revoked.
            } catch (_: Exception) {
                // Already closed or Bluetooth turned off.
            }
            if (!lastWriteSucceeded) postStatus("No reply from nearby receiver. Try again.")
            postSending(false)
        }
    }

    private fun permitted(permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    private fun canConnect() = android.os.Build.VERSION.SDK_INT < 31 ||
            permitted(Manifest.permission.BLUETOOTH_CONNECT)

    private fun canAdvertise() = android.os.Build.VERSION.SDK_INT < 31 ||
            permitted(Manifest.permission.BLUETOOTH_ADVERTISE)

    private fun canScan() = android.os.Build.VERSION.SDK_INT < 31 ||
            permitted(Manifest.permission.BLUETOOTH_SCAN)

    private fun safeClose(gatt: BluetoothGatt?) {
        if (gatt == null) return
        val isCurrent = (client == gatt)
        if (isCurrent) client = null
        try {
            gatt.close()
        } catch (_: SecurityException) {
            // Permission revoked before closing.
        } catch (_: Exception) {
            // Already closed or Bluetooth turned off.
        }
        if (isCurrent && scanCallback == null) {
            postSending(false)
        }
    }

    private fun safeDisconnect(gatt: BluetoothGatt?) {
        if (gatt == null) return
        try {
            gatt.disconnect()
        } catch (_: SecurityException) {
            safeClose(gatt)
        } catch (_: Exception) {
            safeClose(gatt)
        }
    }

    private fun safeCloseServer() {
        val current = server
        server = null
        if (current == null) return
        try {
            current.close()
        } catch (_: SecurityException) {
            // Permission revoked before closing.
        } catch (_: Exception) {
            // Already closed or Bluetooth turned off.
        }
    }

    fun startReceiving() {
        val btAdapter = adapter
        val btManager = manager
        if (btManager == null || btAdapter == null || !btAdapter.isEnabled) {
            postStatus("Turn on Bluetooth on this phone.")
            return
        }
        if (!canConnect() || !canAdvertise()) {
            postStatus("Bluetooth permissions are required.")
            return
        }

        if (busy) return

        stopReceiving()

        val bleAdvertiser = btAdapter.bluetoothLeAdvertiser
        if (bleAdvertiser == null) {
            postStatus("BLE advertising is not supported on this device.")
            return
        }

        val service = BluetoothGattService(SERVICE_UUID, BluetoothGattService.SERVICE_TYPE_PRIMARY)
        val characteristic = BluetoothGattCharacteristic(
            MESSAGE_UUID,
            BluetoothGattCharacteristic.PROPERTY_WRITE or BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE,
            BluetoothGattCharacteristic.PERMISSION_WRITE
        )
        service.addCharacteristic(characteristic)

        val gattServer = try {
            btManager.openGattServer(context, object : BluetoothGattServerCallback() {
                override fun onServiceAdded(status: Int, service: BluetoothGattService) {
                    mainHandler.post {
                        if (status == BluetoothGatt.GATT_SUCCESS) startAdvertising(announce = true)
                        else postStatus("Could not open BLE receiver.")
                    }
                }

                override fun onConnectionStateChange(device: BluetoothDevice, status: Int, newState: Int) {
                    if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                        mainHandler.post { startAdvertising() }
                    }
                }

                override fun onCharacteristicWriteRequest(
                    device: BluetoothDevice,
                    requestId: Int,
                    characteristic: BluetoothGattCharacteristic,
                    preparedWrite: Boolean,
                    responseNeeded: Boolean,
                    offset: Int,
                    value: ByteArray
                ) {
                    val ok = !busy && !preparedWrite && offset == 0 && value.isNotEmpty()
                    if (ok) {
                        postMessage(value.toString(Charsets.UTF_8))
                        postStatus("SOS received from nearby phone.")
                    }
                    if (responseNeeded) {
                        try {
                            server?.sendResponse(
                                device, requestId,
                                if (ok) BluetoothGatt.GATT_SUCCESS else BluetoothGatt.GATT_FAILURE,
                                0, null
                            )
                        } catch (_: SecurityException) {}
                    }
                }
            })
        } catch (_: SecurityException) {
            postStatus("Bluetooth permissions are required.")
            return
        }

        listenWanted = true
        server = gattServer
        val added = try {
            gattServer?.addService(service) == true
        } catch (_: SecurityException) {
            false
        }
        if (!added) {
            safeCloseServer()
            postStatus("Could not open BLE receiver.")
        }
    } // end of startReceiving()

    private fun startAdvertising(announce: Boolean = false) {
        if (!listenWanted || busy || server == null || !canAdvertise()) return
        val ble = adapter?.bluetoothLeAdvertiser ?: return
        stopAdvertising()

        val settings = AdvertiseSettings.Builder()
            .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
            .setConnectable(true)
            .setTimeout(0)
            .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_MEDIUM)
            .build()
        val data = AdvertiseData.Builder()
            .setIncludeDeviceName(false)
            .addServiceUuid(ParcelUuid(SERVICE_UUID))
            .build()
        val callback = object : AdvertiseCallback() {
            override fun onStartSuccess(settingsInEffect: AdvertiseSettings) {
                if (announce) postStatus("Receiver active and discoverable nearby.")
            }
            override fun onStartFailure(errorCode: Int) {
                postStatus("BLE advertising failed (code $errorCode).")
            }
        }
        advertiser = ble
        advertiseCallback = callback
        try {
            ble.startAdvertising(settings, data, callback)
        } catch (_: SecurityException) {
            postStatus("Bluetooth permissions are required.")
        }
    }

    private fun stopAdvertising() {
        val callback = advertiseCallback ?: return
        advertiseCallback = null
        try {
            advertiser?.stopAdvertising(callback)
        } catch (_: SecurityException) {
            // Permission revoked.
        } catch (_: Exception) {
            // Bluetooth turned off or advertiser unavailable.
        }
    }

    fun stopReceiving() {
        listenWanted = false
        stopAdvertising()
        safeCloseServer()
    }

    fun send(message: String, done: MutableSet<String> = mutableSetOf()) {
        if (busy) return
        if (message.isBlank()) {
            postStatus("Enter an SOS message first.")
            return
        }
        val btAdapter = adapter
        if (btAdapter == null || !btAdapter.isEnabled) {
            postStatus("Turn on Bluetooth on this phone.")
            return
        }
        if (!canConnect() || !canScan()) {
            postStatus("Bluetooth permissions are required.")
            return
        }
        val bleScanner = btAdapter.bluetoothLeScanner
        if (bleScanner == null) {
            postStatus("BLE scanning is unavailable on this device.")
            return
        }

        stopScanning()
        safeClose(client)
        lastWriteSucceeded = false
        busy = true
        stopAdvertising()   // half duplex: not listening while sending
        pendingMessage = message
        scanner = bleScanner

        val filter = ScanFilter.Builder().setServiceUuid(ParcelUuid(SERVICE_UUID)).build()
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()

        val gattCallback = object : BluetoothGattCallback() {
            override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
                if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    if (!lastWriteSucceeded) {
                        postStatus(
                            if (status != BluetoothGatt.GATT_SUCCESS)
                                "Connection failed (code $status)."
                            else
                                "Disconnected."
                        )
                    }
                    pendingMessage = null
                    safeClose(gatt)
                    postSending(false)
                    return
                }
                if (status != BluetoothGatt.GATT_SUCCESS) {
                    postStatus("Connection failed (code $status).")
                    pendingMessage = null
                    safeClose(gatt)
                    postSending(false)
                    return
                }
                if (newState == BluetoothProfile.STATE_CONNECTED) {
                    postStatus("Connected — preparing SOS…")
                    try {
                        gatt.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH)
                        val started = gatt.requestMtu(185) || gatt.discoverServices()
                        if (!started) {
                            postStatus("Could not inspect nearby receiver.")
                            pendingMessage = null
                            safeDisconnect(gatt)
                        }
                    } catch (_: SecurityException) {
                        postStatus("Bluetooth permissions are required.")
                        pendingMessage = null
                        safeClose(gatt)
                        postSending(false)
                    }
                }
            }

            override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
                try {
                    if (!gatt.discoverServices()) safeDisconnect(gatt)
                } catch (_: SecurityException) {
                    safeClose(gatt)
                    postSending(false)
                }
            }

            override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
                val characteristic = gatt.getService(SERVICE_UUID)?.getCharacteristic(MESSAGE_UUID)
                val bytes = pendingMessage?.toByteArray(Charsets.UTF_8)
                if (status != BluetoothGatt.GATT_SUCCESS || characteristic == null || bytes == null) {
                    postStatus("Receiver service not found.")
                    pendingMessage = null
                    safeDisconnect(gatt)
                    return
                }
                if (bytes.size > 180) {
                    postStatus("Message is too long (max 180 bytes).")
                    pendingMessage = null
                    safeDisconnect(gatt)
                    return
                }
                val started = try {
                    characteristic.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                    @Suppress("DEPRECATION")
                    characteristic.value = bytes
                    @Suppress("DEPRECATION")
                    gatt.writeCharacteristic(characteristic)
                } catch (_: SecurityException) {
                    postStatus("Bluetooth permissions are required.")
                    pendingMessage = null
                    safeClose(gatt)
                    postSending(false)
                    return
                }
                if (!started) {
                    postStatus("Could not send SOS.")
                    pendingMessage = null
                    safeDisconnect(gatt)
                }
            }

            override fun onCharacteristicWrite(
                gatt: BluetoothGatt,
                characteristic: BluetoothGattCharacteristic,
                status: Int
            ) {
                pendingMessage = null
                if (status == BluetoothGatt.GATT_SUCCESS) {
                    lastWriteSucceeded = true
                    done.add("${gatt.device.address}$message")
                    postStatus("SOS sent to nearby phone.")
                } else {
                    postStatus("SOS transmission failed (code $status).")
                }
                postSending(false)
                safeDisconnect(gatt)
            }
        }

        val callback = object : ScanCallback() {
            // In ScanCallback:
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                if ("${result.device.address}$message" in done || scanCallback !== this) return
                val device = result.device
                stopScanning()
                postStatus("Nearby receiver found — connecting…")
                try {
                    val gatt = device.connectGatt(
                        context,
                        false,
                        gattCallback,
                        BluetoothDevice.TRANSPORT_LE
                    )
                    client = gatt
                    if (gatt == null) {
                        pendingMessage = null
                        postSending(false)
                        postStatus("Could not connect to nearby receiver.")
                    }
                } catch (_: SecurityException) {
                    pendingMessage = null
                    postSending(false)
                    postStatus("Bluetooth permissions are required.")
                }
            }

            override fun onScanFailed(errorCode: Int) {
                mainHandler.removeCallbacks(scanTimeoutRunnable)
                scanCallback = null
                pendingMessage = null
                postSending(false)
                postStatus("BLE scan failed (code $errorCode).")
            }
        }

        scanCallback = callback
        try {
            bleScanner.startScan(listOf(filter), settings, callback)
            postSending(true)
            postStatus("Searching for a nearby CycloneConnect receiver…")
            mainHandler.postDelayed(scanTimeoutRunnable, SCAN_TIMEOUT_MS)
        } catch (_: SecurityException) {
            scanCallback = null
            pendingMessage = null
            postSending(false)
            postStatus("Bluetooth permissions are required.")
        }
    }

    fun stopScanning() {
        val callback = scanCallback ?: return
        scanCallback = null
        if (!canScan()) return
        try {
            scanner?.stopScan(callback)
        } catch (_: SecurityException) {
            // Permission revoked.
        } catch (_: Exception) {
            // Bluetooth adapter turned off or scanner unavailable.
        }
    }

    fun close() {
        stopScanning()
        stopReceiving()
        safeClose(client)
        pendingMessage = null
        postSending(false)
    }
}