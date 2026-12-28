package com.example.cycloneconnect.data.ble

import android.content.Context
import androidx.core.content.edit

/** The small part of SharedPreferences the relay needs, so its logic can run on the JVM. */
interface KeyValueStore {
    fun all(): Map<String, String>

    /** Applies removals, then writes, as one durable change. */
    fun update(put: Map<String, String> = emptyMap(), remove: Collection<String> = emptyList())
}

internal class PrefsStore(context: Context, name: String) : KeyValueStore {
    private val prefs = context.getSharedPreferences(name, Context.MODE_PRIVATE)

    override fun all(): Map<String, String> =
        prefs.all.mapNotNull { (k, v) -> (v as? String)?.let { k to it } }.toMap()

    // commit = true: a message is acknowledged to the sender only once it is really on disk.
    override fun update(put: Map<String, String>, remove: Collection<String>) {
        prefs.edit(commit = true) {
            remove.forEach { remove(it) }
            put.forEach { (k, v) -> putString(k, v) }
        }
    }
}
