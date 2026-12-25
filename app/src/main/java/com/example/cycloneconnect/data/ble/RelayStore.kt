package com.example.cycloneconnect.data.ble

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

/** An SOS received from another device. */
data class InboxMessage(
    val id: String,
    val text: String,
    val receivedAtMs: Long,
    /** This device answered "Help is coming". */
    val replied: Boolean = false,
    /** The sender has reported being safe. */
    val senderSafe: Boolean = false
)

/** An SOS written on this device. [deliveredAtMs] is null until another device confirms it. */
data class OwnMessage(
    val id: String,
    val text: String,
    val queuedAtMs: Long,
    val deliveredAtMs: Long?,
    /** How many people answered "Help is coming". */
    val helpReplies: Int = 0,
    val markedSafe: Boolean = false
)

/** What a newly received message means for this device. Texts are in [SosText] form. */
sealed class RelayEvent {
    data class Sos(val text: String) : RelayEvent()
    data class HelpComing(val sosText: String) : RelayEvent()
    data class SenderSafe(val sosText: String) : RelayEvent()

    /** Only passed on to others; nothing to show here. */
    data object PassedOn : RelayEvent()
}

/** The parts of an SOS text: " message\nGPS lat,lon", where the tag and GPS are optional. */
data class SosText(val priority: String?, val body: String, val gps: String?) {

    fun compose(): String {
        val tag = CODES.entries.firstOrNull { it.value == priority }?.let { "[${it.key}] " }.orEmpty()
        return tag + body.trim() + (gps?.takeIf { it.isNotBlank() }?.let { "\nGPS $it" } ?: "")
    }

    companion object {
        private val CODES = mapOf("R" to "Critical", "Y" to "High", "G" to "Low", "U" to "Unclassified")
        private val TAG = Regex("^\\[([RYGU])]\\s*(.*)$", RegexOption.DOT_MATCHES_ALL)

        fun parse(text: String): SosText {
            val trimmed = text.trim()
            val match = TAG.matchEntire(trimmed)
            val rest = match?.groupValues?.get(2) ?: trimmed
            val at = rest.lastIndexOf("\nGPS ")
            return SosText(
                priority = CODES[match?.groupValues?.get(1)],
                body = (if (at < 0) rest else rest.substring(0, at)).trim(),
                gps = if (at < 0) null else rest.substring(at + 5).trim().ifBlank { null }
            )
        }
    }
}

/** A stored message in the exact form that goes over the air. */
data class RelayFrame(val id: String, val wire: String)

/**
 * Everything the SOS relay must remember, kept on disk so that a message survives
 * the screen closing, a rotation, or the process being killed.
 *
 * Format: R|<8 hex id>|<hops left>|<text>
 *
 * Replies travel exactly like an SOS, so they also reach people several phones away. Their text
 * is a control character followed by "H|<sos id>" (help is coming) or "S|<sos id>" (I'm safe).
 */
class RelayStore(context: Context) {
    // id -> "forwardUntil|hopsLeft|text". Kept after forwardUntil so duplicates stay recognised.
    private val prefs = context.getSharedPreferences("sos_relay", Context.MODE_PRIVATE)

    // id -> "receivedAt|text"
    private val inboxPrefs = context.getSharedPreferences("sos_relay_inbox", Context.MODE_PRIVATE)

    // id -> "queuedAt|deliveredAt or 0|text"
    private val ownPrefs = context.getSharedPreferences("sos_relay_own", Context.MODE_PRIVATE)

    // "replied:<sos>", "safe:<sos>" or "help:<sos>:<reply>" -> time
    private val markPrefs = context.getSharedPreferences("sos_relay_marks", Context.MODE_PRIVATE)

    private val reply = Regex("^\u0001([HS])\\|([0-9a-f]{8})$")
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

    /** Tells the sender of [sosId] that help is coming. */
    @Synchronized
    fun queueHelpComing(sosId: String) {
        if (!mark("replied:$sosId")) return
        save(UUID.randomUUID().toString().take(8), MAX_HOPS, "\u0001H|$sosId")
        _inbox.value = readInbox()
    }

    /** Tells everyone who got our SOS that we are safe, and stops spreading the SOS itself. */
    @Synchronized
    fun queueSafe(sosId: String) {
        if (_own.value.none { it.id == sosId } || !mark("safe:$sosId")) return
        stopForwarding(sosId)
        save(UUID.randomUUID().toString().take(8), MAX_HOPS, "\u0001S|$sosId")
        _own.value = readOwn()
    }

    /** Stores a message from another device. Null if it was already known or is not a message. */
    @Synchronized
    fun take(raw: String): RelayEvent? {
        val (id, hops, text) = frame.matchEntire(raw)?.destructured ?: return null
        if (id in entries()) return null
        val hopsLeft = hops.toInt() - 1 // below 0 means don't forward

        val answer = reply.matchEntire(text)
        if (answer != null) {
            val (kind, sosId) = answer.destructured
            save(id, hopsLeft, text)
            if (kind == "H") {
                val sos = _own.value.firstOrNull { it.id == sosId } ?: return RelayEvent.PassedOn
                mark("help:$sosId:$id")
                _own.value = readOwn()
                return RelayEvent.HelpComing(sos.text)
            }
            // Only we can call off our own SOS.
            if (_own.value.any { it.id == sosId }) return RelayEvent.PassedOn
            // Remembered even if we don't have the SOS yet: it may still arrive the long way round.
            mark("safe:$sosId")
            stopForwarding(sosId)
            val sos = _inbox.value.firstOrNull { it.id == sosId } ?: return RelayEvent.PassedOn
            _inbox.value = readInbox()
            return RelayEvent.SenderSafe(sos.text)
        }

        if (markPrefs.all.containsKey("safe:$id")) {
            save(id, -1, text) // already over, don't alarm anyone
            return RelayEvent.PassedOn
        }
        save(id, hopsLeft, text)
        addToInbox(id, text)
        return RelayEvent.Sos(text)
    }

    /** Like [take], but returns the SOS text to display, or null. */
    fun receive(raw: String): String? = (take(raw) as? RelayEvent.Sos)?.text

    /** Sets a mark. False if it was already set. */
    private fun mark(key: String): Boolean {
        val all = markPrefs.all
        if (key in all) return false
        val now = System.currentTimeMillis()
        markPrefs.edit(commit = true) {
            all.filterValues { ((it as? String)?.toLongOrNull() ?: 0L) + KEEP_MARKS_MS < now }
                .keys.forEach { remove(it) }
            putString(key, now.toString())
        }
        return true
    }

    private fun stopForwarding(id: String) {
        val entry = entries()[id] ?: return
        prefs.edit(commit = true) { putString(id, "${entry.forwardUntil}|-1|${entry.text}") }
    }

    fun idOf(raw: String): String? = frame.matchEntire(raw)?.groupValues?.get(1)

    /** Messages this device should still hand to others, most urgent first, then oldest first. */
    @Synchronized
    fun pending(): List<RelayFrame> {
        val now = System.currentTimeMillis()
        return entries()
            .filterValues { it.forwardUntil > now && it.hops >= 0 }
            .entries
            .sortedWith(compareBy({ urgency(it.value.text) }, { it.value.forwardUntil }))
            .map { (id, e) -> RelayFrame(id, "R|$id|${e.hops}|${e.text}") }
    }

    private fun urgency(text: String): Int = when {
        text.startsWith("\u0001") -> 0 // replies are tiny and people are waiting for them
        text.startsWith("[R]") -> 1
        text.startsWith("[G]") -> 3
        else -> 2 // High, and Unclassified because it might be serious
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
        stopForwarding(id)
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
        val marks = markPrefs.all.keys
        val parts = (value as? String)?.split("|", limit = 2) ?: return@mapNotNull null
        val at = parts[0].toLongOrNull() ?: return@mapNotNull null
        InboxMessage(id, parts.getOrElse(1) { "" }, at, "replied:$id" in marks, "safe:$id" in marks)
    }.sortedByDescending { it.receivedAtMs }

    private fun readOwn(): List<OwnMessage> = ownPrefs.all.mapNotNull { (id, value) ->
        val marks = markPrefs.all.keys
        val parts = (value as? String)?.split("|", limit = 3) ?: return@mapNotNull null
        if (parts.size < 3) return@mapNotNull null
        val queued = parts[0].toLongOrNull() ?: return@mapNotNull null
        OwnMessage(
            id = id,
            text = parts[2],
            queuedAtMs = queued,
            deliveredAtMs = parts[1].toLongOrNull()?.takeIf { it > 0 },
            helpReplies = marks.count { it.startsWith("help:$id:") },
            markedSafe = "safe:$id" in marks
        )
    }.sortedByDescending { it.queuedAtMs }

    companion object {
        const val MAX_HOPS = 3

        /** How long a message is offered to other devices. */
        const val FORWARD_MS = 60 * 60 * 1000L

        // Every hop restarts FORWARD_MS, so an id must be remembered for much longer than that.
        // Otherwise an old SOS comes back from a neighbour an hour later and looks new.
        private const val REMEMBER_MS = 24 * 60 * 60 * 1000L
        private const val KEEP_MARKS_MS = 7 * 24 * 60 * 60 * 1000L
        private const val MAX_INBOX = 25
        private const val MAX_OWN = 15
    }
}
