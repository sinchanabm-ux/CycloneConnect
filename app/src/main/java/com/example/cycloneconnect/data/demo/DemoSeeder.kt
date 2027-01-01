// DEMO-ONLY: delete this file and its call in MainActivity after the presentation.
package com.example.cycloneconnect.data.demo

import android.content.Context
import android.util.Log
import com.example.cycloneconnect.BuildConfig
import com.example.cycloneconnect.data.ble.BleSosManagerProvider
import com.example.cycloneconnect.data.ble.SosText
import com.example.cycloneconnect.data.contacts.ContactDatabase
import com.example.cycloneconnect.data.contacts.ContactEntity
import com.example.cycloneconnect.data.sos.SosDatabase
import com.example.cycloneconnect.data.sos.SosRequest
import com.example.cycloneconnect.data.weather.CurrentWind
import com.example.cycloneconnect.data.weather.HourlyWind
import com.example.cycloneconnect.data.weather.WeatherCacheDataStore
import com.example.cycloneconnect.data.weather.WindResponse
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object DemoSeeder {

    // Register this account in the app. Only this login, on a debug build, gets sample data.
    private const val DEMO_EMAIL = "demo@cycloneconnect.test"
    private const val DEMO_SOS_UUID = "demo-sos-0001"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var installed = false

    fun install(context: Context) {
        if (!BuildConfig.DEBUG || installed) return
        installed = true
        val app = context.applicationContext
        FirebaseAuth.getInstance().addAuthStateListener { auth ->
            val user = auth.currentUser ?: return@addAuthStateListener
            if (!user.email.equals(DEMO_EMAIL, ignoreCase = true)) return@addAuthStateListener
            scope.launch {
                runCatching { seed(app, user.uid) }
                    .onFailure { Log.e("DemoSeeder", "Seeding failed", it) }
            }
        }
    }

    private suspend fun seed(context: Context, uid: String) {
        seedContacts(context, uid)
        seedWeather(context)
        seedSos(context)
        seedRelay(context)
    }

    // Fixed ids, so running again never duplicates. Numbers are deliberately not dialable.
    private suspend fun seedContacts(context: Context, uid: String) {
        val dao = ContactDatabase.getInstance(context).contactDao()
        listOf(
            Triple("Demo Mother", "0000000001", "Family"),
            Triple("Demo Friend", "0000000002", "Friend"),
            Triple("Demo Neighbour", "0000000003", "Neighbour")
        ).forEachIndexed { i, (name, phone, relation) ->
            dao.upsert(
                ContactEntity(
                    contactId = "demo-$uid-$i",
                    ownerUid = uid,
                    name = name,
                    phoneNumber = phone,
                    relationship = relation,
                    syncStatus = "SYNCED" // keeps samples out of the cloud
                )
            )
        }
    }

    // Never overwrites real cached weather.
    private suspend fun seedWeather(context: Context) {
        val cache = WeatherCacheDataStore(context)
        val format = SimpleDateFormat("yyyy-MM-dd'T'HH:00", Locale.US)
        val calendar = Calendar.getInstance()
        val now = format.format(calendar.time)
        val times = List(24) {
            format.format(calendar.time).also { calendar.add(Calendar.HOUR_OF_DAY, 1) }
        }
        val speeds = List(24) { 38.0 + it * 1.5 }

        listOf(
            12.97 to 77.59, // Bengaluru
            13.08 to 80.27, // Chennai
            17.69 to 83.22, // Visakhapatnam
            19.81 to 85.83  // Puri
        ).forEach { (lat, lon) ->
            if (cache.getCachedWind(lat, lon) == null) {
                cache.saveWind(
                    WindResponse(lat, lon, CurrentWind(now, 38.0, 90.0), HourlyWind(times, speeds)),
                    lat,
                    lon
                )
            }
        }
    }

    // Already marked as sent, so the sync worker never uploads it.
    private suspend fun seedSos(context: Context) {
        val dao = SosDatabase.getInstance(context).sosRequestDao()
        if (dao.observeAll().first().any { it.requestUuid == DEMO_SOS_UUID }) return
        dao.insert(
            SosRequest(
                message = "[DEMO] Water entering the ground floor, two people need help.",
                predictedPriority = "High",
                status = "SENT_TO_BACKEND",
                requestUuid = DEMO_SOS_UUID,
                serverReceiptId = "DEMO-RECEIPT",
                serverReceivedAt = System.currentTimeMillis()
            )
        )
    }

    // Hop count 0: shown as received, never forwarded over Bluetooth. Repeats are ignored.
    private fun seedRelay(context: Context) {
        val text = SosText("High", "[DEMO] Need drinking water near the school shelter.", null).compose()
        BleSosManagerProvider.getInstance(context).store.take("R|d3e0a001|0|$text")
    }
}
