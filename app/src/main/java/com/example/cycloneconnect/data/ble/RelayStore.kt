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
        .mapValues { (it.value as String).split("|", limit = 3) }
        .filterValues { it[0].toLong() > System.currentTimeMillis() }

    fun queueOwn(text: String): String {
        val id = UUID.randomUUID().toString().take(8)
        save(id, 3, text)
        return "R|$id|3|$text"
    }

    /** Returns the text to display, or null if already seen. */
    fun receive(raw: String): String? {
        val (id, hops, text) = frame.matchEntire(raw)?.destructured ?: return raw
        if (id in live()) return null
        save(id, hops.toInt() - 1, text)   // below 0 means don't forward
        return text
    }

    fun outgoing(): List<String> = live()
        .filterValues { it[1].toInt() >= 0 }
        .map { (id, v) -> "R|$id|${v[1]}|${v[2]}" }
}