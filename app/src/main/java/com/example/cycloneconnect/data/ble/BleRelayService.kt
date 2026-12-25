package com.example.cycloneconnect.data.ble

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.cycloneconnect.MainActivity
import com.example.cycloneconnect.R

/** Keeps nearby SOS running while the app is in the background or the screen is off. */
class BleRelayService : Service() {

    private lateinit var manager: BleSosManager

    override fun onCreate() {
        super.onCreate()
        manager = BleSosManagerProvider.getInstance(applicationContext)
        createNotificationChannels()
        manager.onEvent = ::notifyEvent
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            manager.stop(byUser = true)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        // A null intent means Android restarted the service after killing the process.
        try {
            promoteToForeground()
        } catch (e: Exception) {
            // Not allowed right now, for example Bluetooth permission was revoked.
            Log.w(TAG, "cannot run in the foreground", e)
            stopSelf()
            return START_NOT_STICKY
        }
        manager.start()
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

    private fun openAppIntent(): PendingIntent = PendingIntent.getActivity(
        this,
        0,
        Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE
    )

    private fun buildNotification(): Notification {
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, BleRelayService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("CycloneConnect Offline SOS Active")
            .setContentText("Sending and receiving nearby SOS messages via Bluetooth.")
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentIntent(openAppIntent())
            .addAction(0, "Stop", stopIntent)
            .setOngoing(true)
            .build()
    }

    @SuppressLint("MissingPermission")
    private fun notifyEvent(event: RelayEvent) {
        val (title, sos) = when (event) {
            is RelayEvent.Sos -> {
                val parsed = SosText.parse(event.text)
                (parsed.priority?.let { "$it SOS received nearby" } ?: "SOS received nearby") to parsed
            }
            is RelayEvent.HelpComing -> "Help is coming" to SosText.parse(event.sosText)
            is RelayEvent.SenderSafe -> "The sender is safe now" to SosText.parse(event.sosText)
            RelayEvent.PassedOn -> return
        }
        val text = when (event) {
            is RelayEvent.HelpComing -> "Someone replied to your SOS: ${sos.body}"
            else -> sos.body + (sos.gps?.let { "\nGPS $it" } ?: "")
        }
        val notification = NotificationCompat.Builder(this, RECEIVED_CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openAppIntent())
            .setAutoCancel(true)
            .build()
        // Without notification permission this does nothing; the SOS is still in the app's list.
        runCatching { NotificationManagerCompat.from(this).notify((title + text).hashCode(), notification) }
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val notifications = getSystemService(NotificationManager::class.java)
        notifications.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Offline BLE SOS Relay", NotificationManager.IMPORTANCE_LOW)
        )
        notifications.createNotificationChannel(
            NotificationChannel(RECEIVED_CHANNEL_ID, "Received SOS messages", NotificationManager.IMPORTANCE_HIGH)
        )
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        manager.onEvent = null
        manager.stop(byUser = false)
        super.onDestroy()
    }

    companion object {
        private const val TAG = "CycloneBle"
        const val CHANNEL_ID = "ble_sos_relay_channel"
        const val RECEIVED_CHANNEL_ID = "ble_sos_received_channel"
        const val NOTIFICATION_ID = 4101
        const val ACTION_START = "com.example.cycloneconnect.ble.START"
        const val ACTION_STOP = "com.example.cycloneconnect.ble.STOP"

        /** Call from a visible screen, once Bluetooth permission has been granted. */
        fun start(context: Context) {
            val intent = Intent(context, BleRelayService::class.java).apply { action = ACTION_START }
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (e: Exception) {
                // Still works while the app is open, just not in the background.
                Log.w(TAG, "service not started", e)
                BleSosManagerProvider.getInstance(context).start()
            }
        }

        fun stop(context: Context) {
            BleSosManagerProvider.getInstance(context).stop(byUser = true)
            context.stopService(Intent(context, BleRelayService::class.java))
        }
    }
}
