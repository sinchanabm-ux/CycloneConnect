package com.example.cycloneconnect.data.ble

import android.content.Context
import java.util.UUID
import androidx.core.content.edit

class RelayStore(context: Context) {
    private val prefs = context.getSharedPreferences("sos_relay", Context.MODE_PRIVATE)
    private val ttl = 60 * 60 * 1000L
    private val frame = Regex("^R\\|([0-9a-f]{8})\\|(\\d)\\|(.*)$", RegexOption.DOT_MATCHES_ALL)

    private fun save(id: String, hops: Int, text: String) = prefs.edit {
        putString(id, "${System.currentTimeMillis() + ttl}|$hops|$text")
    }

    private fun live(): Map<String, List<String>> = prefs.all
        .mapNotNull { (key, value) ->
            val raw = value as? String ?: return@mapNotNull null
            val parts = raw.split("|", limit = 3)
            if (parts.size < 3) return@mapNotNull null
            val expiresAt = parts[0].toLongOrNull() ?: return@mapNotNull null
            if (expiresAt > System.currentTimeMillis()) key to parts else null
        }
        .toMap()

    fun queueOwn(text: String): String {
        val id = UUID.randomUUID().toString().take(8)
        save(id, 3, text)
        return "R|$id|3|$text"
    }

    /** Returns the text to display, or null if already seen. */
    fun receive(raw: String): String? {
        val match = frame.matchEntire(raw) ?: return raw
        val (id, hops, text) = match.destructured
        if (id in live()) return null
        save(id, hops.toInt() - 1, text) // below 0 means don't forward
        return text
    }

    fun outgoing(): List<String> = live()
        .filterValues { (it[1].toIntOrNull() ?: -1) >= 0 }
        .map { (id, v) -> "R|$id|${v[1]}|${v[2]}" }
}