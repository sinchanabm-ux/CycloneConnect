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

    private fun postStatus(text: String) {
        mainHandler.post { onStatus(text) }
    }

    private fun postMessage(text: String) {
        mainHandler.post { onMessage(text) }
    }

    private fun postSending(sending: Boolean) {
        mainHandler.post { onSendingChanged(sending) }
    }

    // Stops the button from staying disabled forever if no receiver is nearby.
    private val scanTimeoutRunnable = Runnable {
        if (scanCallback != null) {
            stopScanning()
            pendingMessage = null
            postSending(false)
            postStatus("No nearby CycloneConnect receiver found. Try again.")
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

        if (scanCallback != null) {
            stopScanning()
            pendingMessage = null
            postSending(false)
        }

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
                override fun onConnectionStateChange(device: BluetoothDevice, status: Int, newState: Int) {
                    postStatus(
                        if (newState == BluetoothProfile.STATE_CONNECTED)
                            "Phone connected — waiting for SOS…"
                        else
                            "Receiver active and discoverable nearby."
                    )
                    if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                        mainHandler.postDelayed({
                            if (server != null && scanCallback == null && client == null) startReceiving()
                        }, 800)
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
                    if (offset == 0 && value.isNotEmpty()) {
                        postMessage(value.toString(Charsets.UTF_8))
                        postStatus("SOS received from nearby phone.")
                    }
                    if (responseNeeded) {
                        try {
                            server?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, 0, null)
                        } catch (_: SecurityException) {
                            // Permission revoked before sending GATT response.
                        }
                    }
                }
            })
        } catch (_: SecurityException) {
            postStatus("Bluetooth permissions are required.")
            return
        }

        server = gattServer
        val added = try {
            gattServer?.addService(service) == true
        } catch (_: SecurityException) {
            false
        }
        if (!added) {
            safeCloseServer()
            postStatus("Could not open BLE receiver.")
            return
        }

        advertiser = bleAdvertiser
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
                postStatus("Receiver active and discoverable nearby.")
            }

            override fun onStartFailure(errorCode: Int) {
                postStatus("BLE advertising failed (code $errorCode).")
            }
        }
        advertiseCallback = callback

        try {
            bleAdvertiser.startAdvertising(settings, data, callback)
        } catch (_: SecurityException) {
            advertiseCallback = null
            safeCloseServer()
            postStatus("Bluetooth permissions are required.")
        }
    }

    fun send(message: String, done: MutableSet<String> = mutableSetOf()) {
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
        mainHandler.removeCallbacks(scanTimeoutRunnable)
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

    fun stopReceiving() {
        val callback = advertiseCallback
        advertiseCallback = null
        if (callback != null && canAdvertise()) {
            try {
                advertiser?.stopAdvertising(callback)
            } catch (_: SecurityException) {
                // Permission revoked.
            } catch (_: Exception) {
                // Bluetooth adapter turned off or advertiser unavailable.
            }
        }
        safeCloseServer()
    }

    fun close() {
        stopScanning()
        stopReceiving()
        safeClose(client)
        pendingMessage = null
        postSending(false)
    }
}