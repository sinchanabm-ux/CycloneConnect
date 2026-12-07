package com.example.cycloneconnect.data.news.repository

import android.util.Log
import com.example.cycloneconnect.data.news.model.CycloneArticle
import com.example.cycloneconnect.data.news.remote.GoogleNewsXmlParser
import com.example.cycloneconnect.data.news.remote.RetrofitClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Locale

class NewsRepository {

    private val api = RetrofitClient.googleNewsApi


    private fun parsePubDate(pubDate: String): Long {
        val formats = listOf(
            "EEE, dd MMM yyyy HH:mm:ss zzz",
            "EEE, d MMM yyyy HH:mm:ss zzz"
        )

        for (format in formats) {
            try {
                val formatter = SimpleDateFormat(format, Locale.US).apply {
                    isLenient = false
                }

                return formatter.parse(pubDate)?.time ?: continue

            } catch (_: Exception) {
                // Try the next supported date format.
            }
        }

        return Long.MIN_VALUE
    }


    suspend fun getCycloneNews(
        query: String = "cyclone India"
    ): Result<List<CycloneArticle>> {

        Log.d("CycloneNews", "Repository called with query: $query")

        return try {
            val articles = withContext(Dispatchers.IO) {

                api.getCycloneNews(query).use { responseBody ->
                    GoogleNewsXmlParser.parse(responseBody.byteStream())
                }
            }



            val thirtyDaysInMillis = 30L * 24 * 60 * 60 * 1000

            val cutoffTime = System.currentTimeMillis() - thirtyDaysInMillis

            // Remove duplicate article links.
            val uniqueArticles = articles.distinctBy { article ->
                article.link.trim().removeSuffix("/")
            }

            // Keep only articles published within the last 30 days.
            val now = System.currentTimeMillis()

            val recentArticles = uniqueArticles.filter { article ->

                val publishedTime = parsePubDate(article.pubDate)

                val isRecent = publishedTime >= cutoffTime &&
                        publishedTime <= now

                Log.d(
                    "CycloneNews",
                    "Title: ${article.title}\n" +
                            "Date: ${article.pubDate}\n" +
                            "Parsed: $publishedTime\n" +
                            "Recent: $isRecent"
                )

                isRecent
            }

            // Sort newest articles first.
            val sortedArticles = recentArticles.sortedByDescending { article ->
                parsePubDate(article.pubDate)
            }

            Result.success(sortedArticles)



        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            Result.failure(exception)
        }
    }
}