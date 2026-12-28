
package com.example.cycloneconnect.data.location

import android.content.Context
import android.util.JsonReader
import java.util.Locale

object IndianCities {

    @Volatile
    private var cache: List<CoastalCity>? = null

    fun load(context: Context): List<CoastalCity> =
        cache ?: synchronized(this) {
            cache ?: parse(context.applicationContext).also {
                cache = it
            }
        }

    // Streams the 1 MB file, so the whole text and a JSON tree are never held in memory.
    // Call load() off the main thread.
    private fun parse(context: Context): List<CoastalCity> =
        JsonReader(context.assets.open("indian_cities.json").bufferedReader()).use { reader ->
            val cities = ArrayList<CoastalCity>()
            reader.beginArray()
            while (reader.hasNext()) {
                var name: String? = null
                var state: String? = null
                var lat: Double? = null
                var lon: Double? = null
                reader.beginObject()
                while (reader.hasNext()) {
                    when (reader.nextName()) {
                        "city" -> name = reader.nextString()
                        "state" -> state = reader.nextString()
                        "lat" -> lat = reader.nextDouble()
                        "lon" -> lon = reader.nextDouble()
                        else -> reader.skipValue()
                    }
                }
                reader.endObject()
                cities += CoastalCity(name!!, state!!, lat!!, lon!!)
            }
            reader.endArray()
            cities
        }

    private class Entry(val city: CoastalCity, val name: String, val state: String)

    @Volatile private var indexSource: List<CoastalCity>? = null
    @Volatile private var index: List<Entry> = emptyList()

    private fun indexFor(all: List<CoastalCity>): List<Entry> {
        if (indexSource === all) return index
        val built = all.map {
            Entry(it, it.name.lowercase(Locale.ROOT), it.state.lowercase(Locale.ROOT))
        }
        index = built
        indexSource = all
        return built
    }

    fun suggest(all: List<CoastalCity>, query: String, limit: Int = 5): List<CoastalCity> {
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) return emptyList()

        val starts = ArrayList<Entry>()
        val wordStarts = ArrayList<Entry>()
        val contains = ArrayList<Entry>()

        for (e in indexFor(all)) {
            when {
                e.name.startsWith(q) -> starts += e
                e.name.split(' ', '-').any { it.startsWith(q) } -> wordStarts += e
                e.name.contains(q) || e.state.contains(q) -> contains += e
            }
        }

        val byName = compareBy<Entry> { it.name }
        return (starts.sortedWith(byName) + wordStarts.sortedWith(byName) + contains.sortedWith(byName))
            .asSequence().map { it.city }.distinct().take(limit).toList()
    }


    fun find(
        all: List<CoastalCity>,
        text: String
    ): CoastalCity? {
        val t = text.trim()

        return all.firstOrNull {
            it.name.equals(t, ignoreCase = true) ||
                    it.label.equals(t, ignoreCase = true)
        }
    }
}
