package com.example.cycloneconnect.data.ble

import android.Manifest
import android.bluetooth.*
import android.bluetooth.le.*
import android.content.Context
import android.content.pm.PackageManager
import android.os.ParcelUuid
import android.util.Base64
import androidx.core.content.ContextCompat
import java.util.UUID

class BleSosManager(
    private val context: Context,
    private val onStatus: (String) -> Unit,
    private val onMessage: (String) -> Unit
) {
    companion object {
        val SERVICE_UUID: UUID = UUID.fromString("7a1e0001-6f4b-4a9d-9d4b-6c6f6e656374")
        val MESSAGE_UUID: UUID = UUID.fromString("7a1e0002-6f4b-4a9d-9d4b-6c6f6e656374")
    }

    private val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    private val adapter get() = manager.adapter
    private var advertiser: BluetoothLeAdvertiser? = null
    private var advertiseCallback: AdvertiseCallback? = null
    private var scanner: BluetoothLeScanner? = null
    private var server: BluetoothGattServer? = null
    private var client: BluetoothGatt? = null
    private var scanCallback: ScanCallback? = null
    private var pendingMessage: String? = null

    private fun permitted(permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    private fun canConnect() = android.os.Build.VERSION.SDK_INT < 31 ||
        permitted(Manifest.permission.BLUETOOTH_CONNECT)
    private fun canAdvertise() = android.os.Build.VERSION.SDK_INT < 31 ||
        permitted(Manifest.permission.BLUETOOTH_ADVERTISE)
    private fun canScan() = android.os.Build.VERSION.SDK_INT < 31 ||
        permitted(Manifest.permission.BLUETOOTH_SCAN)

    fun startReceiving() {
        if (adapter == null || !adapter.isEnabled) { onStatus("Turn on Bluetooth on this phone."); return }
        if (!canConnect() || !canAdvertise()) { onStatus("Bluetooth permissions are required."); return }
        stopScanning()
        stopReceiving()
        val service = BluetoothGattService(SERVICE_UUID, BluetoothGattService.SERVICE_TYPE_PRIMARY)
        val characteristic = BluetoothGattCharacteristic(
            MESSAGE_UUID,
            BluetoothGattCharacteristic.PROPERTY_WRITE or BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE,
            BluetoothGattCharacteristic.PERMISSION_WRITE
        )
        service.addCharacteristic(characteristic)
        server = manager.openGattServer(context, object : BluetoothGattServerCallback() {
            override fun onConnectionStateChange(device: BluetoothDevice, status: Int, newState: Int) {
                onStatus(if (newState == BluetoothProfile.STATE_CONNECTED) "Phone connected. Waiting for SOS…" else "Receiver ready.")
            }
            override fun onCharacteristicWriteRequest(
                device: BluetoothDevice, requestId: Int, characteristic: BluetoothGattCharacteristic,
                preparedWrite: Boolean, responseNeeded: Boolean, offset: Int, value: ByteArray
            ) {
                val message = value.toString(Charsets.UTF_8)
                onMessage(message)
                onStatus("SOS received from nearby phone.")
                if (responseNeeded) server?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, 0, null)
            }
        })
        if (server?.addService(service) != true) { onStatus("Could not open BLE receiver."); return }
        advertiser = adapter.bluetoothLeAdvertiser
        val settings = AdvertiseSettings.Builder()
            .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
            .setConnectable(true).setTimeout(0).setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_MEDIUM).build()
        val data = AdvertiseData.Builder().setIncludeDeviceName(false)
            .addServiceUuid(ParcelUuid(SERVICE_UUID)).build()
        advertiseCallback = object : AdvertiseCallback() {
            override fun onStartSuccess(settingsInEffect: AdvertiseSettings) { onStatus("Receiving mode ON. This phone is discoverable nearby.") }
            override fun onStartFailure(errorCode: Int) { onStatus("BLE advertising failed ($errorCode).") }
        }
        advertiser?.startAdvertising(settings, data, advertiseCallback)
    }

    fun send(message: String) {
        if (message.isBlank()) { onStatus("Enter an SOS message first."); return }
        if (adapter == null || !adapter.isEnabled) { onStatus("Turn on Bluetooth on this phone."); return }
        if (!canConnect() || !canScan()) { onStatus("Bluetooth permissions are required."); return }
        stopScanning()
        pendingMessage = message
        scanner = adapter.bluetoothLeScanner
        val filter = ScanFilter.Builder().setServiceUuid(ParcelUuid(SERVICE_UUID)).build()
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val device = result.device
                stopScanning()
                onStatus("Nearby receiver found. Connecting…")
                client = device.connectGatt(context, false, object : BluetoothGattCallback() {
                    override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
                        if (status != BluetoothGatt.GATT_SUCCESS) { onStatus("Connection failed ($status)."); gatt.close(); return }
                        if (newState == BluetoothProfile.STATE_CONNECTED) {
                            onStatus("Connected. Preparing SOS…")
                            gatt.discoverServices()
                        } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                            onStatus("Disconnected.")
                            gatt.close()
                        }
                    }
                    override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
                        val characteristic = gatt.getService(SERVICE_UUID)?.getCharacteristic(MESSAGE_UUID)
                        val bytes = pendingMessage?.toByteArray(Charsets.UTF_8)
                        if (status != BluetoothGatt.GATT_SUCCESS || characteristic == null || bytes == null) {
                            onStatus("Receiver service not found."); gatt.disconnect(); return
                        }
                        if (bytes.size > 180) { onStatus("Message is too long. Keep it under 180 bytes."); gatt.disconnect(); return }
                        characteristic.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                        @Suppress("DEPRECATION")
                        characteristic.value = bytes
                        @Suppress("DEPRECATION")
                        val started = gatt.writeCharacteristic(characteristic)
                        if (!started) { onStatus("Could not send SOS."); gatt.disconnect() }
                    }
                    override fun onCharacteristicWrite(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic, status: Int) {
                        onStatus(if (status == BluetoothGatt.GATT_SUCCESS) "SOS sent to nearby phone." else "SOS transmission failed.")
                        gatt.disconnect()
                    }
                })
            }
            override fun onScanFailed(errorCode: Int) { onStatus("BLE scan failed ($errorCode).") }
        }
        scanCallback = callback
        scanner?.startScan(listOf(filter), settings, callback)
        onStatus("Searching for a nearby CycloneConnect receiver…")
    }

    fun stopScanning() {
        if (canScan()) try { scanCallback?.let { scanner?.stopScan(it) } } catch (_: Exception) {}
        scanCallback = null
    }
    fun stopReceiving() {
        if (canAdvertise()) try { advertiseCallback?.let { advertiser?.stopAdvertising(it) } } catch (_: Exception) {}
        advertiseCallback = null
        try { server?.close() } catch (_: Exception) {}
        server = null
    }
    fun close() {
        stopScanning()
        stopReceiving()
        try { client?.close() } catch (_: Exception) {}
        client = null
    }
}
