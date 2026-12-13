
package com.example.cycloneconnect.data.location

import android.content.Context
import org.json.JSONArray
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

    private fun parse(context: Context): List<CoastalCity> {
        val text = context.assets.open("indian_cities.json")
            .bufferedReader()
            .use { it.readText() }

        val array = JSONArray(text)

        return List(array.length()) { i ->
            val item = array.getJSONObject(i)

            CoastalCity(
                name = item.getString("city"),
                state = item.getString("state"),
                lat = item.getDouble("lat"),
                lon = item.getDouble("lon")
            )
        }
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
