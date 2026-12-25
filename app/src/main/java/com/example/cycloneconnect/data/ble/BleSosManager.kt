package com.example.cycloneconnect.data.ble

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattServer
import android.bluetooth.BluetoothGattServerCallback
import android.bluetooth.BluetoothGattService
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.bluetooth.le.BluetoothLeAdvertiser
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.ParcelUuid
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.ByteBuffer
import java.util.UUID
import java.util.zip.CRC32
import kotlin.random.Random

/** Something the user has to fix before nearby SOS can work. */
enum class BleProblem { UNSUPPORTED, PERMISSION, BLUETOOTH_OFF, LOCATION_OFF }

data class BleStatus(
    val text: String = "Preparing nearby SOS…",
    val running: Boolean = false,
    val nearbyDevices: Int = 0,
    val problem: BleProblem? = null
)

/**
 * Exchanges SOS messages with nearby phones over Bluetooth LE, without any network.
 *
 * Every device is advertiser, GATT server, scanner and GATT client at the same time. One
 * connection, whoever opens it, carries messages in BOTH directions. That matters because many
 * device pairs can only find each other one way round: some tablets cannot advertise at all, and
 * some phones scan badly. As long as either device can find the other, both can send and receive.
 *
 * One exchange, driven by the device that connected (the client):
 *   1. write SYNC     "H|<client id>"              introduce ourselves
 *   2. write MESSAGE  "R|<id>|<hops>|<text>"       once per message the server lacks
 *   3. read  SYNC  -> "R|..." or "E|<digest>|<id>" next message for us, or end of list
 *      write SYNC     "A|<id>"                     confirm it is stored, then read again
 *   4. write SYNC     "D|<digest>"                 both sides are now up to date
 *
 * The advertisement carries a digest of the stored messages, so a neighbour can tell from the
 * advertisement alone that there is something new to collect.
 *
 * Everything written or read is encrypted, see [RelayCrypto].
 *
 * All mutable state is confined to one handler thread.
 */
@Suppress("DEPRECATION")
@SuppressLint("MissingPermission") // every radio call is behind missingRequirement()
class BleSosManager(context: Context) {

    companion object {
        private const val TAG = "CycloneBle"

        // 0011: encrypted protocol. Differs from 0001 so that older app versions, which would
        // show encrypted bytes as an SOS, don't connect.
        val SERVICE_UUID: UUID = UUID.fromString("7a1e0011-6f4b-4a9d-9d4b-6c6f6e656374")
        val SERVICE_PARCEL_UUID: ParcelUuid = ParcelUuid(SERVICE_UUID)
        val MESSAGE_UUID: UUID = UUID.fromString("7a1e0012-6f4b-4a9d-9d4b-6c6f6e656374")
        val SYNC_UUID: UUID = UUID.fromString("7a1e0013-6f4b-4a9d-9d4b-6c6f6e656374")

        /** Longest SOS text (UTF-8 bytes) that fits one message together with its header. */
        const val MAX_TEXT_BYTES = 175

        private const val MTU = 247 // largest message: 12 header + 175 text + 29 encryption = 216
        private const val MAX_FRAMES_PER_EXCHANGE = 40

        private const val TICK_MS = 1_000L
        private const val CONNECT_TIMEOUT_MS = 12_000L
        private const val STEP_TIMEOUT_MS = 8_000L
        private const val MTU_TIMEOUT_MS = 3_000L

        // Android silently returns no results after 5 scan starts in 30 s, so stay below that.
        private const val MAX_SCAN_STARTS = 4
        private const val SCAN_WINDOW_MS = 32_000L

        // Android downgrades scans that run for many minutes, so restart well before that.
        private const val MAX_SCAN_AGE_MS = 4 * 60_000L

        // The side with news connects at once; the other side waits so they don't collide.
        private const val PULL_GRACE_MS = 3_000L
        private const val ACTIVE_PERIOD_MS = 5 * 60_000L
        private const val NEARBY_MS = 60_000L
        private const val CONNECTABLE_MS = 15_000L
    }

    private class Peer(var key: String) {
        var device: BluetoothDevice? = null
        var rssi = -127
        var heardAt = 0L       // last advertisement
        var contactAt = 0L     // last advertisement or connection
        var firstHeardAt = 0L
        var digest: Int? = null
        var digestChangedAt = 0L
        var synced = false
        var failures = 0
        var retryAt = 0L

        /** Digests whose messages we already collected. */
        val knownDigests = LinkedHashSet<Int>()

        /** Ids this peer is known to hold. */
        val holds = HashSet<String>()

        fun learnDigest(value: Int?) {
            if (value == null) return
            knownDigests.remove(value)
            knownDigests.add(value)
            while (knownDigests.size > 16) knownDigests.remove(knownDigests.first())
        }
    }

    /** Server side of one incoming connection. Only created once the device talks to us. */
    private class Link(var key: String) {
        var lastActivity = 0L
        var done = false
        var readValue = ByteArray(0)
        var longWriteTarget: UUID? = null
        var longWrite = ByteArray(0)
    }

    private enum class Step { CONNECTING, MTU, DISCOVERING, HELLO, PUSH, PULL, ACK, DONE, CLOSING }

    val store = RelayStore(context.applicationContext)

    /** Called on a background thread for each new SOS or reply, even when no screen is open. */
    @Volatile
    var onEvent: ((RelayEvent) -> Unit)? = null

    private val _status = MutableStateFlow(BleStatus())
    val status: StateFlow<BleStatus> = _status.asStateFlow()

    private val _paused = MutableStateFlow(false)
    /** True after the user pressed Pause, or Stop in the notification. */
    val paused: StateFlow<Boolean> = _paused.asStateFlow()

    private val app = context.applicationContext
    private val handler = Handler(HandlerThread("ble-sos").apply { start() }.looper)
    private val bluetooth = app.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter? get() = bluetooth?.adapter

    // Changes on every start, so a phone cannot be followed around by its id.
    private var myId = newId()

    private var running = false
    private var radioUp = false
    private var receiverRegistered = false
    private val peers = HashMap<String, Peer>()
    private val idByAddress = HashMap<String, String>()
    private val links = HashMap<String, Link>()
    private var session: ClientSession? = null
    private var activeUntil = 0L
    private var note: String? = null
    private var noteUntil = 0L

    private var server: BluetoothGattServer? = null
    private var serverRetryAt = 0L

    private var advertiser: BluetoothLeAdvertiser? = null
    private var advertiseCallback: AdvertiseCallback? = null
    private var advertisedDigest: Int? = null
    private var advertiseRetryAt = 0L
    private var advertiseStale = false
    private var advertiseWithData = true
    private var cannotAdvertise = false

    private var scanner: BluetoothLeScanner? = null
    private var scanCallback: ScanCallback? = null
    private var scanMode = ScanSettings.SCAN_MODE_LOW_LATENCY
    private var scanFiltered = true
    private var scanStartedAt = 0L
    private var scanBlockedUntil = 0L
    private var nextScanFiltered = true
    private val scanStarts = ArrayDeque<Long>()

    private fun now() = SystemClock.elapsedRealtime()
    private fun newId() = "%08x".format(Random.nextInt())

    // ------------------------------------------------------------------ public API

    fun start() = handler.post {
        _paused.value = false
        activeUntil = now() + ACTIVE_PERIOD_MS
        if (!running) {
            running = true
            myId = newId()
            registerBluetoothReceiver()
            handler.removeCallbacks(ticker)
            handler.post(ticker)
        } else {
            tick()
        }
    }

    /** [byUser] keeps nearby SOS off until the user resumes it. */
    fun stop(byUser: Boolean) = handler.post {
        if (byUser) _paused.value = true
        if (running) {
            running = false
            handler.removeCallbacks(ticker)
            unregisterBluetoothReceiver()
            radioDown()
        }
        publishStatus()
    }

    /**
     * Stores the SOS and hands it to every nearby device, now or as soon as one comes in range.
     * Delivery shows up in [RelayStore.own].
     */
    fun send(text: String): Boolean {
        val clean = text.trim { it.isWhitespace() || it.isISOControl() }
        if (clean.isEmpty() || clean.toByteArray(Charsets.UTF_8).size > MAX_TEXT_BYTES) return false
        queue { store.queueOwn(clean) }
        return true
    }

    /** Answers a received SOS. The reply finds its way back to the sender, also via other phones. */
    fun sendHelpComing(sosId: String) = queue { store.queueHelpComing(sosId) }

    /** Tells everyone who received our SOS [sosId] that it is over. */
    fun sendSafe(sosId: String) = queue { store.queueSafe(sosId) }

    private fun queue(addToStore: () -> Unit) {
        handler.post {
            addToStore()
            activeUntil = now() + ACTIVE_PERIOD_MS
            // The user is waiting: don't sit out an earlier back-off.
            peers.values.forEach { it.retryAt = 0L }
            tick()
        }
    }

    // ------------------------------------------------------------------ main loop

    private val ticker = object : Runnable {
        override fun run() {
            if (!running) return
            tick()
            handler.postDelayed(this, TICK_MS)
        }
    }

    /** Brings the radio to the state it should be in. Safe to call at any time. */
    private fun tick() {
        if (!running) return
        val problem = missingRequirement()
        if (problem != null && problem != BleProblem.LOCATION_OFF) {
            if (radioUp) radioDown()
            publishStatus(problem)
            return
        }
        if (!radioUp) {
            Log.d(TAG, "radio up, id=$myId")
            radioUp = true
        }
        forgetOldPeers()
        ensureServer()
        ensureAdvertising()
        connectIfUseful()
        ensureScanning()
        publishStatus(problem)
    }

    private fun granted(permission: String) =
        ContextCompat.checkSelfPermission(app, permission) == PackageManager.PERMISSION_GRANTED

    private fun missingRequirement(): BleProblem? {
        val bt = adapter
        if (bt == null || !app.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)) {
            return BleProblem.UNSUPPORTED
        }
        val permitted = if (Build.VERSION.SDK_INT >= 31) {
            granted(Manifest.permission.BLUETOOTH_CONNECT) &&
                    granted(Manifest.permission.BLUETOOTH_SCAN) &&
                    granted(Manifest.permission.BLUETOOTH_ADVERTISE)
        } else {
            granted(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        if (!permitted) return BleProblem.PERMISSION
        if (!bt.isEnabled) return BleProblem.BLUETOOTH_OFF
        // Up to Android 11 a scan returns nothing, without any error, while Location is off.
        if (Build.VERSION.SDK_INT < 31) {
            val location = app.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            val on = if (Build.VERSION.SDK_INT >= 28) {
                location?.isLocationEnabled == true
            } else {
                location?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true ||
                        location?.isProviderEnabled(LocationManager.NETWORK_PROVIDER) == true
            }
            if (!on) return BleProblem.LOCATION_OFF
        }
        return null
    }

    private val bluetoothReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
            handler.post {
                Log.d(TAG, "bluetooth state $state")
                // Turning Bluetooth off destroys the GATT server, the advertiser and the scan.
                // The old objects never recover, so drop them all and build new ones.
                if (state != BluetoothAdapter.STATE_ON && radioUp) radioDown()
                tick()
            }
        }
    }

    private fun registerBluetoothReceiver() {
        if (receiverRegistered) return
        // EXPORTED because the Bluetooth process is not the system uid. Only the system can
        // send this protected broadcast.
        ContextCompat.registerReceiver(
            app,
            bluetoothReceiver,
            IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED),
            ContextCompat.RECEIVER_EXPORTED
        )
        receiverRegistered = true
    }

    private fun unregisterBluetoothReceiver() {
        if (!receiverRegistered) return
        receiverRegistered = false
        runCatching { app.unregisterReceiver(bluetoothReceiver) }
    }

    private fun radioDown() {
        Log.d(TAG, "radio down")
        radioUp = false
        session?.closeNow()
        session = null
        stopScan()
        stopAdvertising()
        closeServer()
        peers.clear()
        idByAddress.clear()
        cannotAdvertise = false
        advertiseWithData = true
        advertiseRetryAt = 0L
        serverRetryAt = 0L
        scanBlockedUntil = 0L
        nextScanFiltered = true
    }

    // ------------------------------------------------------------------ what needs exchanging

    private fun digest(): Int {
        val ids = store.pending().map { it.id }.sorted()
        if (ids.isEmpty()) return 0
        val value = CRC32().apply { update(ids.joinToString("").toByteArray()) }.value.toInt()
        return if (value == 0) 1 else value
    }

    private fun peer(key: String): Peer = peers.getOrPut(key) { Peer(key) }

    private fun forgetOldPeers() {
        val time = now()
        val busyKey = session?.peer?.key
        peers.values.removeAll { it.key != busyKey && time - it.contactAt > 10 * 60_000L }
        if (idByAddress.size > 200) idByAddress.clear()
        links.values.removeAll { time - it.lastActivity > 60_000L }
    }

    private fun incomingExchangeActive(): Boolean {
        val time = now()
        return links.values.any { !it.done && time - it.lastActivity < 5_000L }
    }

    private fun wantsExchange(p: Peer, pending: List<RelayFrame>): Boolean {
        val time = now()
        if (time < p.retryAt || time - p.heardAt > CONNECTABLE_MS || p.device == null) return false
        val named = !p.key.startsWith("addr:")
        // Its id arrives in the scan response, usually at once. Give that a moment.
        if (!named && time - p.firstHeardAt < 2_000L) return false
        if (pending.any { it.id !in p.holds }) return true
        val advertised = p.digest
        val hasNews = if (named && advertised != null) {
            advertised != 0 && advertised !in p.knownDigests
        } else {
            !p.synced
        }
        return hasNews && time - p.digestChangedAt > PULL_GRACE_MS
    }

    private fun connectIfUseful() {
        if (!radioUp || session != null || incomingExchangeActive()) return
        val pending = store.pending()
        val target = peers.values
            .filter { wantsExchange(it, pending) }
            .minWithOrNull(compareBy<Peer> { it.failures }.thenByDescending { it.rssi })
            ?: return
        val device = target.device ?: return
        // Many phones fail to connect while a scan is running or just being stopped.
        stopScan()
        session = ClientSession(target, device).also { it.connect() }
    }

    /** A frame arrived from [from]. Returns only after the message is safely stored. */
    private fun accept(raw: String, from: Peer) {
        // Whoever offers a message has it. If it is one of ours, that also proves delivery,
        // for example when the link dropped before the first confirmation came through.
        store.idOf(raw)?.let { confirmDelivered(it, from) }
        val event = store.take(raw) ?: return
        Log.d(TAG, "received ${store.idOf(raw)} from ${from.key}")
        onEvent?.invoke(event)
        when (event) {
            is RelayEvent.Sos -> showNote("SOS received from a nearby device.")
            is RelayEvent.HelpComing -> showNote("Someone replied: help is coming.")
            is RelayEvent.SenderSafe -> showNote("The sender of an SOS is safe now.")
            RelayEvent.PassedOn -> Unit
        }
        advertiseStale = true
    }

    private fun confirmDelivered(id: String, to: Peer) {
        to.holds += id
        if (store.markOwnDelivered(id)) {
            Log.d(TAG, "own message $id delivered to ${to.key}")
            showNote("SOS delivered to a nearby device.")
        }
    }

    // ------------------------------------------------------------------ server (someone connects to us)

    private fun ensureServer() {
        if (server != null || now() < serverRetryAt) return
        serverRetryAt = now() + 5_000L
        val service = BluetoothGattService(SERVICE_UUID, BluetoothGattService.SERVICE_TYPE_PRIMARY)
        service.addCharacteristic(
            BluetoothGattCharacteristic(
                MESSAGE_UUID,
                BluetoothGattCharacteristic.PROPERTY_WRITE,
                BluetoothGattCharacteristic.PERMISSION_WRITE
            )
        )
        service.addCharacteristic(
            BluetoothGattCharacteristic(
                SYNC_UUID,
                BluetoothGattCharacteristic.PROPERTY_READ or BluetoothGattCharacteristic.PROPERTY_WRITE,
                BluetoothGattCharacteristic.PERMISSION_READ or BluetoothGattCharacteristic.PERMISSION_WRITE
            )
        )
        val callback = ServerCallback()
        val opened = runCatching { bluetooth?.openGattServer(app, callback) }.getOrNull()
        if (opened == null || !runCatching { opened.addService(service) }.getOrDefault(false)) {
            Log.w(TAG, "could not open GATT server, will retry")
            runCatching { opened?.close() }
            return
        }
        server = opened
        callback.owner = opened
    }

    private fun closeServer() {
        val old = server
        server = null
        links.clear()
        runCatching { old?.close() }
    }

    private inner class ServerCallback : BluetoothGattServerCallback() {
        @Volatile
        var owner: BluetoothGattServer? = null

        private fun run(block: (BluetoothGattServer) -> Unit) {
            handler.post {
                val current = server
                if (current != null && current === owner) block(current)
            }
        }

        override fun onServiceAdded(status: Int, service: BluetoothGattService) = run {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                advertiseStale = true
            } else {
                Log.w(TAG, "service not added, status $status")
                closeServer()
            }
            tick()
        }

        // Android also reports watches, earbuds and our own outgoing connections here, so a
        // connection means nothing until the device uses our service.
        override fun onConnectionStateChange(device: BluetoothDevice, status: Int, newState: Int) = run {
            if (newState == BluetoothProfile.STATE_DISCONNECTED && links.remove(device.address) != null) {
                // Some devices stop advertising for good once somebody has connected.
                advertiseStale = true
                tick()
            }
        }

        override fun onCharacteristicReadRequest(
            device: BluetoothDevice,
            requestId: Int,
            offset: Int,
            characteristic: BluetoothGattCharacteristic
        ) = run { gatt ->
            val link = link(device)
            // Values longer than the MTU are fetched in several reads with a growing offset.
            if (offset == 0) link.readValue = nextFrameFor(link)
            val value = link.readValue
            if (offset > value.size) {
                respond(gatt, device, requestId, BluetoothGatt.GATT_INVALID_OFFSET, offset, null)
            } else {
                respond(
                    gatt, device, requestId, BluetoothGatt.GATT_SUCCESS, offset,
                    value.copyOfRange(offset, value.size)
                )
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
            val target = characteristic.uuid
            val bytes = value?.copyOf() ?: ByteArray(0)
            run { gatt ->
                val link = link(device)
                var result = BluetoothGatt.GATT_SUCCESS
                if (preparedWrite) {
                    // With a small MTU the message arrives in pieces, followed by an execute.
                    if (offset == 0) {
                        link.longWriteTarget = target
                        link.longWrite = ByteArray(0)
                    }
                    if (offset != link.longWrite.size || offset + bytes.size > 512) {
                        result = BluetoothGatt.GATT_INVALID_OFFSET
                    } else {
                        link.longWrite += bytes
                    }
                } else {
                    // Handle first, answer second: the answer tells the sender it is stored.
                    result = handleWrite(link, target, bytes)
                }
                if (responseNeeded) respond(gatt, device, requestId, result, offset, bytes)
            }
        }

        override fun onExecuteWrite(device: BluetoothDevice, requestId: Int, execute: Boolean) = run { gatt ->
            val link = link(device)
            val target = link.longWriteTarget
            val bytes = link.longWrite
            link.longWriteTarget = null
            link.longWrite = ByteArray(0)
            val result = if (execute && target != null) {
                handleWrite(link, target, bytes)
            } else {
                BluetoothGatt.GATT_SUCCESS
            }
            respond(gatt, device, requestId, result, 0, null)
        }
    }

    private fun respond(
        gatt: BluetoothGattServer,
        device: BluetoothDevice,
        requestId: Int,
        status: Int,
        offset: Int,
        value: ByteArray?
    ) {
        runCatching { gatt.sendResponse(device, requestId, status, offset, value) }
            .onFailure { Log.w(TAG, "sendResponse failed", it) }
    }

    private fun link(device: BluetoothDevice): Link {
        val link = links.getOrPut(device.address) {
            Link(idByAddress[device.address] ?: "addr:${device.address}")
        }
        link.lastActivity = now()
        peer(link.key).contactAt = now()
        return link
    }

    private fun handleWrite(link: Link, target: UUID, bytes: ByteArray): Int {
        val text = RelayCrypto.open(bytes) ?: return BluetoothGatt.GATT_FAILURE
        if (target == MESSAGE_UUID) {
            if (store.idOf(text) == null) return BluetoothGatt.GATT_FAILURE
            accept(text, peer(link.key))
            return BluetoothGatt.GATT_SUCCESS
        }
        val argument = text.substringAfter('|', "")
        when (text.substringBefore('|')) {
            "H" -> if (argument.length == 8) {
                link.key = argument
                link.done = false
                peer(argument).contactAt = now()
            }
            "A" -> confirmDelivered(argument, peer(link.key))
            "D" -> {
                val p = peer(link.key)
                p.learnDigest(p.digest)
                p.learnDigest(argument.toLongOrNull(16)?.toInt())
                p.synced = true
                p.failures = 0
                p.retryAt = 0L
                link.done = true
            }
        }
        return BluetoothGatt.GATT_SUCCESS
    }

    private fun nextFrameFor(link: Link): ByteArray {
        val holds = peer(link.key).holds
        val next = store.pending().firstOrNull { it.id !in holds }
        return RelayCrypto.seal(next?.wire ?: "E|${"%08x".format(digest())}|$myId")
    }

    // ------------------------------------------------------------------ advertising

    private fun ensureAdvertising() {
        if (server == null || cannotAdvertise) return
        val wanted = digest()
        if (advertiseCallback != null && !advertiseStale && advertisedDigest == wanted) return
        if (now() < advertiseRetryAt) return
        // Restarting changes our address, so don't do it under a running exchange.
        if (session != null || incomingExchangeActive()) return

        val bt = adapter ?: return
        val current = runCatching { bt.bluetoothLeAdvertiser }.getOrNull()
        if (current == null) {
            // Also null for a moment while Bluetooth starts. Not fatal: we still scan, and
            // exchanges work in both directions over the connections we open.
            advertiseRetryAt = now() + 10_000L
            return
        }
        stopAdvertising()

        val settings = AdvertiseSettings.Builder()
            .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
            .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_HIGH)
            .setConnectable(true)
            .setTimeout(0)
            .build()
        // 31-byte limit per packet. Advertisement: 3 flags + 18 uuid = 21.
        val data = AdvertiseData.Builder()
            .addServiceUuid(SERVICE_PARCEL_UUID)
            .setIncludeDeviceName(false)
            .setIncludeTxPowerLevel(false)
            .build()
        // Scan response: 18 header + 4 id + 4 digest = 26.
        val payload = ByteBuffer.allocate(8).putInt(myId.toLong(16).toInt()).putInt(wanted).array()
        val scanResponse = AdvertiseData.Builder()
            .addServiceData(SERVICE_PARCEL_UUID, payload)
            .setIncludeDeviceName(false)
            .setIncludeTxPowerLevel(false)
            .build()

        val callback = object : AdvertiseCallback() {
            override fun onStartSuccess(settingsInEffect: AdvertiseSettings?) {
                Log.d(TAG, "advertising, digest=${"%08x".format(wanted)}")
            }

            override fun onStartFailure(errorCode: Int) {
                handler.post { onAdvertiseFailed(this, errorCode) }
            }
        }
        advertiser = current
        advertiseCallback = callback
        advertisedDigest = wanted
        advertiseStale = false
        advertiseRetryAt = now() + 2_000L // never restart more often than this
        try {
            if (advertiseWithData) {
                current.startAdvertising(settings, data, scanResponse, callback)
            } else {
                current.startAdvertising(settings, data, callback)
            }
        } catch (e: Exception) {
            Log.w(TAG, "startAdvertising threw", e)
            advertiseCallback = null
            advertiseRetryAt = now() + 10_000L
        }
    }

    private fun onAdvertiseFailed(callback: AdvertiseCallback, errorCode: Int) {
        if (advertiseCallback !== callback) return
        Log.w(TAG, "advertising failed, code $errorCode")
        advertiseCallback = null
        when (errorCode) {
            AdvertiseCallback.ADVERTISE_FAILED_FEATURE_UNSUPPORTED -> cannotAdvertise = true
            AdvertiseCallback.ADVERTISE_FAILED_DATA_TOO_LARGE -> {
                if (advertiseWithData) advertiseWithData = false else cannotAdvertise = true
            }
            else -> advertiseRetryAt = now() + 10_000L // busy; other apps may free a slot
        }
    }

    private fun stopAdvertising() {
        val old = advertiseCallback ?: return
        advertiseCallback = null
        advertisedDigest = null
        runCatching { advertiser?.stopAdvertising(old) }
    }

    // ------------------------------------------------------------------ scanning

    private fun ensureScanning() {
        if (!radioUp || session != null) return
        val time = now()
        val undelivered = store.own.value.any { it.deliveredAtMs == null }
        val mode = when {
            time > activeUntil -> ScanSettings.SCAN_MODE_LOW_POWER
            undelivered -> ScanSettings.SCAN_MODE_LOW_LATENCY
            else -> ScanSettings.SCAN_MODE_BALANCED
        }
        val screenOn = (app.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isInteractive != false

        if (scanCallback != null) {
            val age = time - scanStartedAt
            val heardSomeone = peers.values.any { it.heardAt >= scanStartedAt }
            val giveUpAfter = if (time > activeUntil) 120_000L else 25_000L
            // Hardware UUID filters are broken on some devices, so alternate with filtering in
            // software. Android pauses unfiltered scans while the screen is off.
            val tryOtherFilter = !heardSomeone && age > giveUpAfter
            val pausedByScreen = !scanFiltered && !screenOn
            if (mode == scanMode && age < MAX_SCAN_AGE_MS && !tryOtherFilter && !pausedByScreen) return
            if (tryOtherFilter) nextScanFiltered = !scanFiltered
        }
        if (time < scanBlockedUntil) return
        while (scanStarts.isNotEmpty() && time - scanStarts.first() > SCAN_WINDOW_MS) scanStarts.removeFirst()
        if (scanStarts.size >= MAX_SCAN_STARTS) return

        stopScan()
        val current = runCatching { adapter?.bluetoothLeScanner }.getOrNull() ?: return
        val filtered = nextScanFiltered || !screenOn
        val filters = if (filtered) {
            listOf(ScanFilter.Builder().setServiceUuid(SERVICE_PARCEL_UUID).build())
        } else {
            emptyList()
        }
        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val record = result.scanRecord ?: return
                if (record.serviceUuids?.contains(SERVICE_PARCEL_UUID) != true &&
                    record.getServiceData(SERVICE_PARCEL_UUID) == null
                ) return
                handler.post { if (scanCallback === this) onAdvertisement(result) }
            }

            override fun onScanFailed(errorCode: Int) {
                handler.post {
                    if (scanCallback === this) {
                        Log.w(TAG, "scan failed, code $errorCode")
                        stopScan()
                        scanBlockedUntil = now() + if (errorCode == 6) 30_000L else 8_000L
                    }
                }
            }
        }
        try {
            current.startScan(filters, ScanSettings.Builder().setScanMode(mode).build(), callback)
        } catch (e: Exception) {
            Log.w(TAG, "startScan threw", e)
            scanBlockedUntil = time + 8_000L
            return
        }
        scanner = current
        scanCallback = callback
        scanMode = mode
        scanFiltered = filtered
        scanStartedAt = time
        scanStarts.addLast(time)
        Log.d(TAG, "scanning, mode=$mode filtered=$filtered")
    }

    private fun stopScan() {
        val old = scanCallback ?: return
        scanCallback = null
        runCatching { scanner?.stopScan(old) }
    }

    private fun onAdvertisement(result: ScanResult) {
        val time = now()
        val address = result.device.address
        val data = result.scanRecord?.getServiceData(SERVICE_PARCEL_UUID)
        var advertised: Int? = null
        if (data != null && data.size >= 8) {
            val buffer = ByteBuffer.wrap(data)
            val id = "%08x".format(buffer.int)
            advertised = buffer.int
            if (id == myId) return
            idByAddress[address] = id
            peers.remove("addr:$address")
        }
        val p = peer(idByAddress[address] ?: "addr:$address")
        if (p.firstHeardAt == 0L) {
            Log.d(TAG, "found ${p.key} rssi=${result.rssi}")
            p.firstHeardAt = time
            p.digestChangedAt = time
        }
        p.device = result.device
        p.rssi = result.rssi
        p.heardAt = time
        p.contactAt = time
        if (advertised != null && advertised != p.digest) {
            p.digest = advertised
            p.digestChangedAt = time
        }
        connectIfUseful()
    }

    // ------------------------------------------------------------------ client (we connect to someone)

    private inner class ClientSession(
        val peer: Peer,
        private val device: BluetoothDevice
    ) : BluetoothGattCallback() {
        private var gatt: BluetoothGatt? = null
        private var step = Step.CONNECTING
        private var closed = false
        private var rediscovered = false
        private var message: BluetoothGattCharacteristic? = null
        private var sync: BluetoothGattCharacteristic? = null
        private var current: String? = null
        private var frames = 0
        private val exchanged = ArrayList<String>()
        private val digestAtStart = peer.digest

        private val watchdog = Runnable {
            // Not every device answers an MTU request. Carry on without it.
            if (step == Step.MTU) discover() else fail("no answer in step $step")
        }

        private fun enter(next: Step, timeout: Long = STEP_TIMEOUT_MS) {
            step = next
            handler.removeCallbacks(watchdog)
            handler.postDelayed(watchdog, timeout)
        }

        private fun run(block: () -> Unit) {
            handler.post { if (!closed && session === this) block() }
        }

        private fun later(delay: Long, block: () -> Unit) {
            handler.postDelayed({ if (!closed && session === this) block() }, delay)
        }

        fun connect() {
            Log.d(TAG, "connecting to ${peer.key}")
            enter(Step.CONNECTING, CONNECT_TIMEOUT_MS)
            later(250L) {
                val opened = runCatching {
                    device.connectGatt(app, false, this, BluetoothDevice.TRANSPORT_LE)
                }.getOrNull()
                if (opened == null) fail("connectGatt returned nothing") else gatt = opened
            }
        }

        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) = run {
            if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                if (step == Step.CONNECTING) {
                    this.gatt = gatt
                    enter(Step.MTU, MTU_TIMEOUT_MS)
                    later(200L) {
                        if (step == Step.MTU && !runCatching { gatt.requestMtu(MTU) }.getOrDefault(false)) {
                            discover()
                        }
                    }
                }
            } else if (step == Step.CLOSING) {
                closeNow()
                tick()
            } else {
                fail("disconnected in step $step, status $status")
            }
        }

        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) = run {
            if (step == Step.MTU) discover()
        }

        private fun discover() {
            enter(Step.DISCOVERING)
            attempt("discoverServices") { gatt?.discoverServices() == true }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) = run {
            if (step != Step.DISCOVERING) return@run
            if (status != BluetoothGatt.GATT_SUCCESS) {
                fail("service discovery status $status")
                return@run
            }
            val service = gatt.getService(SERVICE_UUID)
            message = service?.getCharacteristic(MESSAGE_UUID)
            sync = service?.getCharacteristic(SYNC_UUID)
            if ((message == null || sync == null) && !rediscovered) {
                // Android caches services per address and can serve an outdated list.
                rediscovered = true
                runCatching { gatt.javaClass.getMethod("refresh").invoke(gatt) }
                enter(Step.DISCOVERING)
                later(600L) { discover() }
            } else if (message == null || sync == null) {
                fail("not a CycloneConnect device")
            } else {
                enter(Step.HELLO)
                write(sync, "H|$myId")
            }
        }

        private fun pushNext() {
            val next = store.pending().firstOrNull { it.id !in peer.holds }
            if (next != null && frames < MAX_FRAMES_PER_EXCHANGE) {
                frames++
                current = next.id
                enter(Step.PUSH)
                write(message, next.wire)
            } else {
                pullNext()
            }
        }

        private fun pullNext() {
            enter(Step.PULL)
            attempt("read") { sync?.let { gatt?.readCharacteristic(it) } == true }
        }

        override fun onCharacteristicWrite(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) = run {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                fail("write status $status in step $step")
                return@run
            }
            when (step) {
                Step.HELLO -> pushNext()
                Step.PUSH -> {
                    current?.let {
                        exchanged += it
                        confirmDelivered(it, peer)
                    }
                    pushNext()
                }
                Step.ACK -> pullNext()
                Step.DONE -> finish()
                else -> Unit
            }
        }

        // Android 13+ calls the version with a value, older versions call the one without.
        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
            status: Int
        ) = onRead(value.copyOf(), status)

        @Deprecated("Used by Android 12 and older")
        @Suppress("DEPRECATION")
        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) = onRead(characteristic.value?.copyOf() ?: ByteArray(0), status)

        private fun onRead(bytes: ByteArray, status: Int) = run {
            if (step != Step.PULL) return@run
            if (status != BluetoothGatt.GATT_SUCCESS) {
                fail("read status $status")
                return@run
            }
            val text = RelayCrypto.open(bytes)
            if (text == null) {
                fail("unreadable reply")
                return@run
            }
            if (text.startsWith("E|")) {
                val parts = text.split("|")
                parts.getOrNull(2)?.takeIf { it.length == 8 }?.let { adopt(it) }
                peer.learnDigest(digestAtStart)
                peer.learnDigest(parts.getOrNull(1)?.toLongOrNull(16)?.toInt())
                enter(Step.DONE)
                write(sync, "D|${"%08x".format(digest())}")
                return@run
            }
            val id = store.idOf(text)
            if (id == null || id in exchanged || frames >= MAX_FRAMES_PER_EXCHANGE) {
                finish()
                return@run
            }
            frames++
            exchanged += id
            accept(text, peer)
            enter(Step.ACK)
            write(sync, "A|$id")
        }

        /** We found this device by address only and have now learned its id. */
        private fun adopt(id: String) {
            idByAddress[device.address] = id
            if (peer.key == id) return
            peers.remove(peer.key)
            peers[id]?.let {
                peer.holds += it.holds
                it.knownDigests.forEach(peer::learnDigest)
            }
            peer.key = id
            peers[id] = peer
        }

        private fun write(target: BluetoothGattCharacteristic?, text: String) {
            val bytes = RelayCrypto.seal(text)
            attempt("write") {
                val g = gatt
                when {
                    g == null || target == null -> false
                    Build.VERSION.SDK_INT >= 33 -> g.writeCharacteristic(
                        target, bytes, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                    ) == BluetoothStatusCodes.SUCCESS
                    else -> legacyWrite(g, target, bytes)
                }
            }
        }

        @Suppress("DEPRECATION")
        private fun legacyWrite(
            g: BluetoothGatt,
            target: BluetoothGattCharacteristic,
            bytes: ByteArray
        ): Boolean {
            target.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            target.value = bytes
            return g.writeCharacteristic(target)
        }

        /** GATT accepts one operation at a time and refuses while busy, so try a few times. */
        private fun attempt(what: String, tries: Int = 4, operation: () -> Boolean) {
            val expected = step
            if (runCatching(operation).getOrDefault(false)) return
            if (tries <= 1) {
                fail("$what refused")
            } else {
                later(200L) { if (step == expected) attempt(what, tries - 1, operation) }
            }
        }

        private fun finish() {
            Log.d(TAG, "exchange with ${peer.key} complete, ${exchanged.size} message(s)")
            peer.synced = true
            peer.failures = 0
            peer.contactAt = now()
            peer.retryAt = now() + 1_000L
            disconnect()
        }

        private fun fail(reason: String) {
            peer.failures++
            // Status 133 and friends are routine on Android: back off a little and try again.
            val backoff = (1_000L shl (peer.failures - 1).coerceAtMost(5)).coerceAtMost(30_000L)
            peer.retryAt = now() + backoff + Random.nextLong(1_000L)
            Log.w(TAG, "exchange with ${peer.key} failed: $reason, retry in $backoff ms")
            disconnect()
        }

        private fun disconnect() {
            step = Step.CLOSING
            handler.removeCallbacks(watchdog)
            runCatching { gatt?.disconnect() }
            // Close after the disconnect is confirmed, but never leak the connection.
            later(1_500L) {
                closeNow()
                tick()
            }
        }

        fun closeNow() {
            if (closed) return
            closed = true
            handler.removeCallbacks(watchdog)
            runCatching { gatt?.close() }
            if (session === this) session = null
        }
    }

    // ------------------------------------------------------------------ status

    private fun showNote(text: String) {
        note = text
        noteUntil = now() + 6_000L
        publishStatus()
    }

    private fun publishStatus(problem: BleProblem? = missingRequirement()) {
        val time = now()
        val nearby = peers.values.filter { time - it.contactAt < NEARBY_MS && it.contactAt > 0L }
        // Ignore entries that only exist because an unknown device touched our service.
        val count = nearby.count { !it.key.startsWith("addr:") || it.device != null }
        val waiting = store.pending().map { it.id }.toSet().let { live ->
            store.own.value.any { it.deliveredAtMs == null && it.id in live }
        }
        val text = when {
            !running -> "Nearby SOS is paused. This device can't send or receive."
            problem == BleProblem.UNSUPPORTED -> "This device does not support Bluetooth LE."
            problem == BleProblem.PERMISSION -> "Bluetooth permission is required for nearby SOS."
            problem == BleProblem.BLUETOOTH_OFF -> "Bluetooth is off. Turn it on to use nearby SOS."
            time < noteUntil -> note.orEmpty()
            session != null || incomingExchangeActive() -> "Exchanging messages with a nearby device…"
            problem == BleProblem.LOCATION_OFF ->
                "Location is off. This Android version needs it on to find nearby devices."
            nearby.any { it.failures >= 4 } ->
                "A device is nearby but the connection keeps failing. Turn Bluetooth off and on, on both devices."
            waiting && count == 0 ->
                "Looking for a nearby device. Your SOS will go out as soon as one is in range."
            waiting -> "Nearby device found. Sending your SOS…"
            count == 1 -> "Active. 1 device nearby."
            count > 1 -> "Active. $count devices nearby."
            else -> "Active. No other device nearby yet."
        }
        _status.value = BleStatus(text, running, count, if (running) problem else null)
    }
}
