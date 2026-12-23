package com.example.cycloneconnect.data.ble

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.*
import android.bluetooth.le.*
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.ByteBuffer
import java.util.UUID

data class BleBeacon(
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val type: Byte,
    val battery: Byte,
    val rssi: Int,
    val timestampMs: Long = System.currentTimeMillis()
)

@Suppress("DEPRECATION")
@SuppressLint("MissingPermission")
class BleSosManager(
    private val context: Context,
    private var onStatus: (String) -> Unit = {},
    private var onMessage: (String) -> Unit = {},
    private var onSendingChanged: (Boolean) -> Unit = {}
) {
    companion object {
        val SERVICE_UUID: UUID = UUID.fromString("7a1e0001-6f4b-4a9d-9d4b-6c6f6e656374")
        val SERVICE_PARCEL_UUID: ParcelUuid = ParcelUuid(SERVICE_UUID)
        val MESSAGE_UUID: UUID = UUID.fromString("7a1e0002-6f4b-4a9d-9d4b-6c6f6e656374")
        private const val SCAN_TIMEOUT_MS = 25_000L
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter get() = manager?.adapter

    private var advertiser: BluetoothLeAdvertiser? = null
    private var advertiseCallback: AdvertiseCallback? = null
    private var beaconAdvertiser: BluetoothLeAdvertiser? = null
    private var beaconCallback: AdvertiseCallback? = null
    private var scanner: BluetoothLeScanner? = null

    @Volatile private var server: BluetoothGattServer? = null
    @Volatile private var client: BluetoothGatt? = null
    private var scanCallback: ScanCallback? = null
    private var pendingMessage: String? = null
    private var pendingDoneSet: MutableSet<String>? = null
    @Volatile private var lastWriteSucceeded = false
    @Volatile private var receiverWanted = false
    @Volatile private var retriedDiscovery = false

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _isBroadcasting = MutableStateFlow(false)
    val isBroadcasting: StateFlow<Boolean> = _isBroadcasting.asStateFlow()

    private val _receivedBeacons = MutableStateFlow<List<BleBeacon>>(emptyList())
    val receivedBeacons: StateFlow<List<BleBeacon>> = _receivedBeacons.asStateFlow()

    fun setCallbacks(
        onStatus: (String) -> Unit,
        onMessage: (String) -> Unit,
        onSendingChanged: (Boolean) -> Unit
    ) {
        this.onStatus = onStatus
        this.onMessage = onMessage
        this.onSendingChanged = onSendingChanged
    }

    private fun postStatus(text: String) {
        mainHandler.post { onStatus(text) }
    }

    private fun postMessage(text: String) {
        mainHandler.post { onMessage(text) }
    }

    private fun postSending(sending: Boolean) {
        mainHandler.post { onSendingChanged(sending) }
    }

    private val scanTimeoutRunnable = Runnable {
        if (scanCallback != null) {
            stopScanning()
            pendingMessage = null
            pendingDoneSet = null
            postSending(false)
            postStatus("No nearby CycloneConnect receiver found. Try again.")
            if (receiverWanted) startReceiving()
        }
    }

    private fun permitted(permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    private fun canConnect() = Build.VERSION.SDK_INT < 31 ||
            permitted(Manifest.permission.BLUETOOTH_CONNECT)

    private fun canAdvertise() = Build.VERSION.SDK_INT < 31 ||
            permitted(Manifest.permission.BLUETOOTH_ADVERTISE)

    private fun canScan() = Build.VERSION.SDK_INT < 31 ||
            permitted(Manifest.permission.BLUETOOTH_SCAN)

    private fun refreshGattCache(gatt: BluetoothGatt): Boolean {
        return try {
            val refresh = gatt.javaClass.getMethod("refresh")
            refresh.invoke(gatt) as? Boolean ?: false
        } catch (_: SecurityException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    private fun safeClose(gatt: BluetoothGatt?) {
        if (gatt == null) return
        val isCurrent = (client == gatt)
        if (isCurrent) client = null
        if (canConnect()) {
            try {
                gatt.close()
            } catch (_: SecurityException) {
            } catch (_: Exception) {
            }
        }
        if (isCurrent && scanCallback == null) {
            postSending(false)
        }
    }

    private fun safeDisconnect(gatt: BluetoothGatt?) {
        if (gatt == null) return
        if (!canConnect()) {
            safeClose(gatt)
            return
        }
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
        if (current == null || !canConnect()) return
        try {
            current.close()
        } catch (_: SecurityException) {
        } catch (_: Exception) {
        }
    }

    private fun beginAdvertising(bleAdvertiser: BluetoothLeAdvertiser) {
        if (!receiverWanted || !canAdvertise()) return
        stopAdvertisingOnly()

        advertiser = bleAdvertiser
        val settings = AdvertiseSettings.Builder()
            .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
            .setConnectable(true)
            .setTimeout(0)
            .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_HIGH)
            .build()

        // 18 bytes total — safely within the 31-byte legacy BLE advertising packet limit
        val data = AdvertiseData.Builder()
            .addServiceUuid(SERVICE_PARCEL_UUID)
            .setIncludeDeviceName(false)
            .setIncludeTxPowerLevel(false)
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
            postStatus("Bluetooth permissions are required.")
        } catch (_: Exception) {
            advertiseCallback = null
            postStatus("Could not start BLE advertising.")
        }
    }

    fun startReceiving() {
        receiverWanted = true
        val btAdapter = adapter
        val btManager = manager
        if (btManager == null || btAdapter == null || !btAdapter.isEnabled) {
            postStatus("Turn on Bluetooth on this device.")
            return
        }
        if (!canConnect() || !canAdvertise()) {
            postStatus("Bluetooth permissions are required.")
            return
        }

        val bleAdvertiser = btAdapter.bluetoothLeAdvertiser
        if (bleAdvertiser == null) {
            postStatus("BLE advertising is not supported on this device.")
            return
        }

        val existingServer = server
        if (existingServer != null) {
            beginAdvertising(bleAdvertiser)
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
                    if (status == BluetoothGatt.GATT_SUCCESS && service.uuid == SERVICE_UUID) {
                        val currentAdvertiser = adapter?.bluetoothLeAdvertiser
                        if (currentAdvertiser != null) {
                            beginAdvertising(currentAdvertiser)
                        } else {
                            postStatus("BLE advertising is not supported on this device.")
                        }
                    } else {
                        postStatus("Could not register BLE SOS service (code $status).")
                    }
                }

                override fun onConnectionStateChange(device: BluetoothDevice, status: Int, newState: Int) {
                    if (newState == BluetoothProfile.STATE_CONNECTED) {
                        postStatus("Device connected — receiving SOS…")
                    } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                        postStatus("Receiver active and discoverable nearby.")
                    }
                }

                override fun onCharacteristicWriteRequest(
                    device: BluetoothDevice,
                    requestId: Int,
                    characteristic: BluetoothGattCharacteristic,
                    preparedWrite: Boolean,
                    responseNeeded: Boolean,
                    offset: Int,
                    value: ByteArray?
                ) {
                    if (responseNeeded && canConnect()) {
                        try {
                            server?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, 0, null)
                        } catch (_: SecurityException) {
                        } catch (_: Exception) {
                        }
                    }
                    if (offset == 0 && value != null && value.isNotEmpty()) {
                        postMessage(value.toString(Charsets.UTF_8))
                        postStatus("SOS received from nearby device.")
                    }
                }
            })
        } catch (_: SecurityException) {
            postStatus("Bluetooth permissions are required.")
            return
        } catch (_: Exception) {
            postStatus("Could not open BLE receiver.")
            return
        }

        if (gattServer == null) {
            postStatus("Could not open BLE receiver.")
            return
        }

        server = gattServer
        val added = try {
            gattServer.addService(service)
        } catch (_: SecurityException) {
            false
        } catch (_: Exception) {
            false
        }
        if (!added) {
            safeCloseServer()
            postStatus("Could not register BLE SOS service.")
        }
    }

    private fun stopAdvertisingOnly() {
        val callback = advertiseCallback
        advertiseCallback = null
        if (callback != null && canAdvertise()) {
            try {
                advertiser?.stopAdvertising(callback)
            } catch (_: SecurityException) {
            } catch (_: Exception) {
            }
        }
    }

    fun broadcast(lat: Double, lon: Double, type: Byte, battery: Byte) {
        val btAdapter = adapter ?: return
        if (!btAdapter.isEnabled || !canAdvertise()) return
        val bleAdvertiser = btAdapter.bluetoothLeAdvertiser ?: return

        stopBroadcasting()

        val payload = ByteBuffer.allocate(18)
            .putDouble(lat)
            .putDouble(lon)
            .put(type)
            .put(battery)
            .array()

        val settings = AdvertiseSettings.Builder()
            .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
            .setConnectable(false)
            .setTimeout(0)
            .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_HIGH)
            .build()

        val data = AdvertiseData.Builder()
            .addServiceUuid(SERVICE_PARCEL_UUID)
            .setIncludeDeviceName(false)
            .build()

        val scanResponse = AdvertiseData.Builder()
            .addServiceData(SERVICE_PARCEL_UUID, payload)
            .build()

        val callback = object : AdvertiseCallback() {
            override fun onStartSuccess(settingsInEffect: AdvertiseSettings) {
                _isBroadcasting.value = true
                postStatus("Broadcasting SOS beacon…")
            }

            override fun onStartFailure(errorCode: Int) {
                _isBroadcasting.value = false
                postStatus("SOS beacon failed (code $errorCode).")
            }
        }

        beaconAdvertiser = bleAdvertiser
        beaconCallback = callback
        try {
            bleAdvertiser.startAdvertising(settings, data, scanResponse, callback)
        } catch (_: SecurityException) {
            beaconCallback = null
            _isBroadcasting.value = false
        } catch (_: Exception) {
            beaconCallback = null
            _isBroadcasting.value = false
        }
    }

    fun stopBroadcasting() {
        val callback = beaconCallback
        beaconCallback = null
        _isBroadcasting.value = false
        if (callback != null && canAdvertise()) {
            try {
                beaconAdvertiser?.stopAdvertising(callback)
            } catch (_: SecurityException) {
            } catch (_: Exception) {
            }
        }
        beaconAdvertiser = null
    }

    fun startScanning() {
        val btAdapter = adapter ?: return
        if (!btAdapter.isEnabled || !canScan()) return
        val bleScanner = btAdapter.bluetoothLeScanner ?: return
        if (scanCallback != null) return

        scanner = bleScanner
        val filter = ScanFilter.Builder()
            .setServiceUuid(SERVICE_PARCEL_UUID)
            .build()
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_POWER)
            .build()

        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val serviceData = result.scanRecord?.getServiceData(SERVICE_PARCEL_UUID) ?: return
                if (serviceData.size >= 18) {
                    val buf = ByteBuffer.wrap(serviceData)
                    val beacon = BleBeacon(
                        address = result.device.address,
                        latitude = buf.double,
                        longitude = buf.double,
                        type = buf.get(),
                        battery = buf.get(),
                        rssi = result.rssi
                    )
                    _receivedBeacons.value = (_receivedBeacons.value.filterNot { it.address == beacon.address } + beacon)
                        .takeLast(50)
                }
            }
        }

        scanCallback = callback
        try {
            bleScanner.startScan(listOf(filter), settings, callback)
            _isScanning.value = true
        } catch (_: SecurityException) {
            scanCallback = null
            _isScanning.value = false
        } catch (_: Exception) {
            scanCallback = null
            _isScanning.value = false
        }
    }

    fun send(message: String, done: MutableSet<String> = mutableSetOf()) {
        if (message.isBlank()) {
            postStatus("Enter an SOS message first.")
            return
        }
        val btAdapter = adapter
        if (btAdapter == null || !btAdapter.isEnabled) {
            postStatus("Turn on Bluetooth on this device.")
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
        retriedDiscovery = false
        pendingMessage = message
        pendingDoneSet = done
        scanner = bleScanner

        val filter = ScanFilter.Builder()
            .setServiceUuid(SERVICE_PARCEL_UUID)
            .build()

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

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
                    pendingDoneSet = null
                    safeClose(gatt)
                    postSending(false)
                    if (receiverWanted) startReceiving()
                    return
                }
                if (status != BluetoothGatt.GATT_SUCCESS) {
                    postStatus("Connection failed (code $status).")
                    pendingMessage = null
                    pendingDoneSet = null
                    safeClose(gatt)
                    postSending(false)
                    if (receiverWanted) startReceiving()
                    return
                }
                if (newState == BluetoothProfile.STATE_CONNECTED) {
                    postStatus("Connected — preparing SOS…")
                    mainHandler.postDelayed({
                        if (!canConnect()) {
                            postStatus("Bluetooth permissions are required.")
                            pendingMessage = null
                            safeClose(gatt)
                            postSending(false)
                            return@postDelayed
                        }
                        try {
                            if (!gatt.requestMtu(185)) {
                                if (!gatt.discoverServices()) {
                                    postStatus("Could not inspect nearby receiver.")
                                    pendingMessage = null
                                    safeDisconnect(gatt)
                                }
                            }
                        } catch (_: SecurityException) {
                            postStatus("Bluetooth permissions are required.")
                            pendingMessage = null
                            safeClose(gatt)
                            postSending(false)
                        }
                    }, 300L)
                }
            }

            override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
                if (!canConnect()) {
                    safeClose(gatt)
                    postSending(false)
                    return
                }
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

                if (status == BluetoothGatt.GATT_SUCCESS && characteristic == null && !retriedDiscovery) {
                    retriedDiscovery = true
                    postStatus("Refreshing receiver services…")
                    refreshGattCache(gatt)
                    mainHandler.postDelayed({
                        if (!canConnect()) {
                            safeClose(gatt)
                            postSending(false)
                            return@postDelayed
                        }
                        try {
                            if (!gatt.discoverServices()) safeDisconnect(gatt)
                        } catch (_: SecurityException) {
                            safeClose(gatt)
                            postSending(false)
                        }
                    }, 400L)
                    return
                }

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
                if (!canConnect()) {
                    postStatus("Bluetooth permissions are required.")
                    pendingMessage = null
                    safeClose(gatt)
                    postSending(false)
                    return
                }
                val started = try {
                    characteristic.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        gatt.writeCharacteristic(
                            characteristic,
                            bytes,
                            BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                        ) == BluetoothStatusCodes.SUCCESS
                    } else {
                        characteristic.value = bytes
                        gatt.writeCharacteristic(characteristic)
                    }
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
                val msg = pendingMessage
                pendingMessage = null
                if (status == BluetoothGatt.GATT_SUCCESS) {
                    lastWriteSucceeded = true
                    if (msg != null) {
                        pendingDoneSet?.add("${gatt.device.address}$msg")
                    }
                    postStatus("SOS sent to nearby phone.")
                } else {
                    postStatus("SOS transmission failed (code $status).")
                }
                pendingDoneSet = null
                postSending(false)
                safeDisconnect(gatt)
            }
        }

        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val msg = pendingMessage ?: return
                if ("${result.device.address}$msg" in (pendingDoneSet ?: emptySet()) || scanCallback !== this) {
                    return
                }
                val device = result.device
                stopScanning()
                postStatus("Nearby receiver found — connecting…")
                if (!canConnect()) {
                    pendingMessage = null
                    pendingDoneSet = null
                    postSending(false)
                    postStatus("Bluetooth permissions are required.")
                    return
                }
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
                        pendingDoneSet = null
                        postSending(false)
                        postStatus("Could not connect to nearby receiver.")
                    }
                } catch (_: SecurityException) {
                    pendingMessage = null
                    pendingDoneSet = null
                    postSending(false)
                    postStatus("Bluetooth permissions are required.")
                }
            }

            override fun onScanFailed(errorCode: Int) {
                mainHandler.removeCallbacks(scanTimeoutRunnable)
                scanCallback = null
                _isScanning.value = false
                pendingMessage = null
                pendingDoneSet = null
                postSending(false)
                postStatus("BLE scan failed (code $errorCode).")
            }
        }

        scanCallback = callback
        try {
            bleScanner.startScan(listOf(filter), settings, callback)
            _isScanning.value = true
            postSending(true)
            postStatus("Searching for a nearby CycloneConnect receiver…")
            mainHandler.postDelayed(scanTimeoutRunnable, SCAN_TIMEOUT_MS)
        } catch (_: SecurityException) {
            scanCallback = null
            _isScanning.value = false
            pendingMessage = null
            pendingDoneSet = null
            postSending(false)
            postStatus("Bluetooth permissions are required.")
        }
    }

    fun stopScanning() {
        mainHandler.removeCallbacks(scanTimeoutRunnable)
        _isScanning.value = false
        val callback = scanCallback ?: return
        scanCallback = null
        if (!canScan()) return
        try {
            scanner?.stopScan(callback)
        } catch (_: SecurityException) {
        } catch (_: Exception) {
        }
    }

    fun stopReceiving() {
        receiverWanted = false
        stopAdvertisingOnly()
        safeCloseServer()
    }

    fun close() {
        stopScanning()
        stopBroadcasting()
        stopReceiving()
        safeClose(client)
        pendingMessage = null
        pendingDoneSet = null
        postSending(false)
    }
}