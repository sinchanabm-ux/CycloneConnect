package com.example.cycloneconnect.data.news.repository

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

    private val indiaRelevantTerms = listOf(
        "india",
        "bay of bengal",
        "arabian sea",
        "odisha",
        "andhra pradesh",
        "tamil nadu",
        "west bengal",
        "gujarat",
        "kerala",
        "goa",
        "karnataka",
        "maharashtra",
        "andaman",
        "nicobar",
        "lakshadweep",
        "puducherry",
        "chennai",
        "mumbai",
        "kolkata",
        "visakhapatnam",
        "puri",
        "kutch",
        "konkan",
        "coromandel coast"
    )

    private fun isIndiaRelevant(article: CycloneArticle): Boolean {
        // Remove the publisher suffix appended by Google News.
        val headline = article.title
            .removeSuffix(" - ${article.source}")
            .trim()

        return indiaRelevantTerms.any { term ->
            Regex(
                """\b${Regex.escape(term)}\b""",
                RegexOption.IGNORE_CASE
            ).containsMatchIn(headline)
        }
    }

    private fun parsePubDate(pubDate: String): Long {
        val formats = listOf(
            "EEE, dd MMM yyyy HH:mm:ss zzz",
            "EEE, d MMM yyyy HH:mm:ss zzz"
        )

        for (format in formats) {
            try {
                val formatter = SimpleDateFormat(
                    format,
                    Locale.US
                ).apply {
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

        return try {

            val articles = withContext(Dispatchers.IO) {
                api.getCycloneNews(query).use { responseBody ->
                    GoogleNewsXmlParser.parse(responseBody.byteStream())
                }
            }

            val now = System.currentTimeMillis()
            val thirtyDaysInMillis = 30L * 24 * 60 * 60 * 1000
            val cutoffTime = now - thirtyDaysInMillis

            // 1. Remove duplicate articles.
            val uniqueArticles = articles.distinctBy {
                it.link.trim().removeSuffix("/")
            }

            // 2. Keep only recent articles.
            val recentArticles = uniqueArticles.filter { article ->
                val publishedTime = parsePubDate(article.pubDate)
                publishedTime in cutoffTime..now
            }

            // 3. Require an Indian geographic reference in the headline.
            val indiaRelevantArticles = recentArticles.filter { article ->
                isIndiaRelevant(article)
            }

            // 4. Sort newest articles first.
            val sortedArticles = indiaRelevantArticles.sortedByDescending { article ->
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
