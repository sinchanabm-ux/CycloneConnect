package com.example.cycloneconnect.data.ble

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

/** An SOS received from another device. */
data class InboxMessage(val id: String, val text: String, val receivedAtMs: Long)

/** An SOS written on this device. [deliveredAtMs] is null until another device confirms it. */
data class OwnMessage(
    val id: String,
    val text: String,
    val queuedAtMs: Long,
    val deliveredAtMs: Long?
)

/** A stored message in the exact form that goes over the air. */
data class RelayFrame(val id: String, val wire: String)

/**
 * Everything the SOS relay must remember, kept on disk so that a message survives
 * the screen closing, a rotation, or the process being killed.
 *
 * Over-the-air format: R|<8 hex id>|<hops left>|<text>
 */
class RelayStore(context: Context) {
    // id -> "forwardUntil|hopsLeft|text". Kept after forwardUntil so duplicates stay recognised.
    private val prefs = context.getSharedPreferences("sos_relay", Context.MODE_PRIVATE)

    // id -> "receivedAt|text"
    private val inboxPrefs = context.getSharedPreferences("sos_relay_inbox", Context.MODE_PRIVATE)

    // id -> "queuedAt|deliveredAt or 0|text"
    private val ownPrefs = context.getSharedPreferences("sos_relay_own", Context.MODE_PRIVATE)

    private val frame = Regex("^R\\|([0-9a-f]{8})\\|(\\d)\\|(.*)$", RegexOption.DOT_MATCHES_ALL)

    private val _inbox = MutableStateFlow(readInbox())
    val inbox: StateFlow<List<InboxMessage>> = _inbox.asStateFlow()

    private val _own = MutableStateFlow(readOwn())
    val own: StateFlow<List<OwnMessage>> = _own.asStateFlow()

    private data class Entry(val forwardUntil: Long, val hops: Int, val text: String)

    private fun entries(): Map<String, Entry> {
        val result = mutableMapOf<String, Entry>()
        for ((key, value) in prefs.all) {
            val parts = (value as? String)?.split("|", limit = 3) ?: continue
            if (parts.size < 3) continue
            val until = parts[0].toLongOrNull() ?: continue
            result[key] = Entry(until, parts[1].toIntOrNull() ?: -1, parts[2])
        }
        return result
    }

    // commit = true: a message is acknowledged to the sender only once it is really on disk.
    private fun save(id: String, hops: Int, text: String) {
        val now = System.currentTimeMillis()
        val stale = entries().filterValues { it.forwardUntil + REMEMBER_MS < now }.keys
        prefs.edit(commit = true) {
            stale.forEach { remove(it) }
            putString(id, "${now + FORWARD_MS}|$hops|$text")
        }
    }

    /** Stores an SOS written on this device and returns its over-the-air form. */
    @Synchronized
    fun queueOwn(text: String): String {
        val id = UUID.randomUUID().toString().take(8)
        save(id, MAX_HOPS, text)
        ownPrefs.edit(commit = true) {
            putString(id, "${System.currentTimeMillis()}|0|$text")
            trim(this, readOwn().map { it.id }, MAX_OWN - 1)
        }
        _own.value = readOwn()
        return "R|$id|$MAX_HOPS|$text"
    }

    /** Stores a message from another device. Returns its text, or null if it was already known. */
    @Synchronized
    fun receive(raw: String): String? {
        val match = frame.matchEntire(raw)
        if (match == null) {
            addToInbox(UUID.randomUUID().toString().take(8), raw)
            return raw
        }
        val (id, hops, text) = match.destructured
        if (id in entries()) return null
        save(id, hops.toInt() - 1, text) // below 0 means don't forward
        addToInbox(id, text)
        return text
    }

    fun idOf(raw: String): String? = frame.matchEntire(raw)?.groupValues?.get(1)

    /** Messages this device should still hand to others, oldest first. */
    @Synchronized
    fun pending(): List<RelayFrame> {
        val now = System.currentTimeMillis()
        return entries()
            .filterValues { it.forwardUntil > now && it.hops >= 0 }
            .entries
            .sortedBy { it.value.forwardUntil }
            .map { (id, e) -> RelayFrame(id, "R|$id|${e.hops}|${e.text}") }
    }

    fun outgoing(): List<String> = pending().map { it.wire }

    /** Records that another device confirmed one of our own messages. True the first time only. */
    @Synchronized
    fun markOwnDelivered(id: String): Boolean {
        val message = readOwn().firstOrNull { it.id == id } ?: return false
        if (message.deliveredAtMs != null) return false
        ownPrefs.edit(commit = true) {
            putString(id, "${message.queuedAtMs}|${System.currentTimeMillis()}|${message.text}")
        }
        _own.value = readOwn()
        return true
    }

    /** Removes one of our own messages from the list and stops offering it to other devices. */
    @Synchronized
    fun cancelOwn(id: String) {
        entries()[id]?.let { e ->
            prefs.edit(commit = true) { putString(id, "${e.forwardUntil}|-1|${e.text}") }
        }
        ownPrefs.edit(commit = true) { remove(id) }
        _own.value = readOwn()
    }

    @Synchronized
    fun dismiss(id: String) {
        inboxPrefs.edit(commit = true) { remove(id) }
        _inbox.value = readInbox()
    }

    @Synchronized
    fun clearInbox() {
        inboxPrefs.edit(commit = true) { clear() }
        _inbox.value = emptyList()
    }

    private fun addToInbox(id: String, text: String) {
        inboxPrefs.edit(commit = true) {
            putString(id, "${System.currentTimeMillis()}|$text")
            trim(this, readInbox().map { it.id }, MAX_INBOX - 1)
        }
        _inbox.value = readInbox()
    }

    private fun trim(editor: SharedPreferences.Editor, newestFirst: List<String>, keep: Int) {
        newestFirst.drop(keep).forEach { editor.remove(it) }
    }

    private fun readInbox(): List<InboxMessage> = inboxPrefs.all.mapNotNull { (id, value) ->
        val parts = (value as? String)?.split("|", limit = 2) ?: return@mapNotNull null
        val at = parts[0].toLongOrNull() ?: return@mapNotNull null
        InboxMessage(id, parts.getOrElse(1) { "" }, at)
    }.sortedByDescending { it.receivedAtMs }

    private fun readOwn(): List<OwnMessage> = ownPrefs.all.mapNotNull { (id, value) ->
        val parts = (value as? String)?.split("|", limit = 3) ?: return@mapNotNull null
        if (parts.size < 3) return@mapNotNull null
        val queued = parts[0].toLongOrNull() ?: return@mapNotNull null
        OwnMessage(id, parts[2], queued, parts[1].toLongOrNull()?.takeIf { it > 0 })
    }.sortedByDescending { it.queuedAtMs }

    companion object {
        const val MAX_HOPS = 3

        /** How long a message is offered to other devices. */
        const val FORWARD_MS = 60 * 60 * 1000L

        // Every hop restarts FORWARD_MS, so an id must be remembered for much longer than that.
        // Otherwise an old SOS comes back from a neighbour an hour later and looks new.
        private const val REMEMBER_MS = 24 * 60 * 60 * 1000L
        private const val MAX_INBOX = 25
        private const val MAX_OWN = 15
    }
}
