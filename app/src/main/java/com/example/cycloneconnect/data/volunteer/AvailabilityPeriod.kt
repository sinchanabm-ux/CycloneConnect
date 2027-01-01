package com.example.cycloneconnect.data.volunteer

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private const val DAY_MILLIS = 24L * 60 * 60 * 1000

/** An inclusive date range. Both values are UTC midnight, as the date picker returns them. */
data class AvailabilityPeriod(val startMillis: Long, val endMillis: Long) : java.io.Serializable {
    val days: Int
        get() = ((endMillis - startMillis) / DAY_MILLIS).toInt() + 1

    fun overlaps(other: AvailabilityPeriod): Boolean =
        startMillis <= other.endMillis && other.startMillis <= endMillis

    fun label(locale: Locale = Locale.getDefault()): String {
        val start = format(startMillis, "dd MMM yyyy", locale)
        return if (startMillis == endMillis) start
        else "$start – ${format(endMillis, "dd MMM yyyy", locale)}"
    }

    companion object {
        /** The device's local calendar date, expressed as UTC midnight. */
        fun todayUtcMillis(): Long {
            val local = Calendar.getInstance()
            return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                clear()
                set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
            }.timeInMillis
        }
    }
}

/** Stored form, e.g. "2026-12-25/2026-12-30 | 2027-01-07/2027-01-09". */
fun List<AvailabilityPeriod>.toStorageString(): String = joinToString(" | ") {
    "${format(it.startMillis, "yyyy-MM-dd", Locale.US)}/${format(it.endMillis, "yyyy-MM-dd", Locale.US)}"
}

private fun format(millis: Long, pattern: String, locale: Locale): String =
    SimpleDateFormat(pattern, locale)
        .apply { timeZone = TimeZone.getTimeZone("UTC") }
        .format(Date(millis))