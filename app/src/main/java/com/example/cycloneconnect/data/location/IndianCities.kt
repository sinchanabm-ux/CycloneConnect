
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

    fun suggest(
        all: List<CoastalCity>,
        query: String,
        limit: Int = 5
    ): List<CoastalCity> {

        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) return emptyList()

        val starts = all.filter {
            it.name.lowercase(Locale.ROOT).startsWith(q)
        }

        val wordStarts = all.filter { city ->
            city !in starts &&
                    city.name.lowercase(Locale.ROOT)
                        .split(' ', '-')
                        .any { it.startsWith(q) }
        }

        val contains = all.filter { city ->
            city !in starts &&
                    city !in wordStarts &&
                    (
                            city.name.lowercase(Locale.ROOT).contains(q) ||
                                    city.state.lowercase(Locale.ROOT).contains(q)
                            )
        }

        // Preserve relevance priority, but sort alphabetically within each group.
        return (
                starts.sortedBy { it.name.lowercase(Locale.ROOT) } +
                        wordStarts.sortedBy { it.name.lowercase(Locale.ROOT) } +
                        contains.sortedBy { it.name.lowercase(Locale.ROOT) }
                ).distinct().take(limit)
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
