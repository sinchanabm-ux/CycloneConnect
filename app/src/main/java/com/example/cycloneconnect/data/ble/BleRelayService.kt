package com.example.cycloneconnect.data.ble

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Binder
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.cycloneconnect.MainActivity
import com.example.cycloneconnect.R

class BleRelayService : Service() {

    inner class LocalBinder : Binder() {
        fun getManager(): BleSosManager = bleSosManager
    }

    private val binder = LocalBinder()
    lateinit var bleSosManager: BleSosManager
        private set

    override fun onCreate() {
        super.onCreate()
        bleSosManager = BleSosManagerProvider.getInstance(applicationContext)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                bleSosManager.stopScanning()
                bleSosManager.stopBroadcasting()
                bleSosManager.stopReceiving()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START_SCAN -> {
                promoteToForeground()
                bleSosManager.startScanning()
            }
            ACTION_BROADCAST -> {
                promoteToForeground()
                val lat = intent.getDoubleExtra(EXTRA_LAT, 0.0)
                val lon = intent.getDoubleExtra(EXTRA_LON, 0.0)
                val type = intent.getIntExtra(EXTRA_TYPE, 0).toByte()
                val battery = intent.getIntExtra(EXTRA_BATTERY, 100).toByte()
                bleSosManager.broadcast(lat, lon, type, battery)
            }
        }
        return START_STICKY
    }

    private fun promoteToForeground() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, BleRelayService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("CycloneConnect Offline SOS Active")
            .setContentText("Scanning and relaying nearby emergency beacons via Bluetooth.")
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentIntent(openAppIntent)
            .addAction(0, "Stop Relay", stopIntent)
            .setOngoing(true)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Offline BLE SOS Relay",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onDestroy() {
        bleSosManager.stopScanning()
        bleSosManager.stopBroadcasting()
        bleSosManager.stopReceiving()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "ble_sos_relay_channel"
        const val NOTIFICATION_ID = 4101

        const val ACTION_START_SCAN = "com.example.cycloneconnect.ble.START_SCAN"
        const val ACTION_BROADCAST = "com.example.cycloneconnect.ble.BROADCAST"
        const val ACTION_STOP = "com.example.cycloneconnect.ble.STOP"

        const val EXTRA_LAT = "extra_lat"
        const val EXTRA_LON = "extra_lon"
        const val EXTRA_TYPE = "extra_type"
        const val EXTRA_BATTERY = "extra_battery"

        fun startScan(context: Context) {
            val intent = Intent(context, BleRelayService::class.java).apply {
                action = ACTION_START_SCAN
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun broadcastSos(context: Context, lat: Double, lon: Double, type: Byte, battery: Byte) {
            val intent = Intent(context, BleRelayService::class.java).apply {
                action = ACTION_BROADCAST
                putExtra(EXTRA_LAT, lat)
                putExtra(EXTRA_LON, lon)
                putExtra(EXTRA_TYPE, type.toInt())
                putExtra(EXTRA_BATTERY, battery.toInt())
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, BleRelayService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}