package com.example.cycloneconnect.ui.components

import android.content.Context
import android.os.Build
import android.util.Xml
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.*
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.time.OffsetDateTime

private const val FEED = "https://sachet.ndma.gov.in/cap_public_website/rss/rss_india.xml"
private var http: OkHttpClient? = null

private fun get(context: Context, url: String): String {
    val client = http ?: OkHttpClient.Builder()
        .cache(Cache(File(context.cacheDir, "sachet"), 5_000_000))
        .build().also { http = it }
    // maxAge(0) revalidates with the server's ETag
    val request = Request.Builder().url(url)
        .cacheControl(CacheControl.Builder().maxAge(0, java.util.concurrent.TimeUnit.SECONDS).build())
        .build()
    return client.newCall(request).execute().use {
        check(it.isSuccessful) { "HTTP ${it.code}" }
        it.body!!.string()
    }
}

/** First value of each tag. */
private fun tags(xml: String): Pair<Map<String, String>, List<String>> {
    val parser = Xml.newPullParser().apply { setInput(xml.reader()) }
    val first = mutableMapOf<String, String>()
    val links = mutableListOf<String>()
    var name = ""
    while (parser.next() != XmlPullParser.END_DOCUMENT) {
        if (parser.eventType == XmlPullParser.START_TAG) name = parser.name.substringAfter(':')
        if (parser.eventType == XmlPullParser.TEXT && parser.text.isNotBlank()) {
            first.putIfAbsent(name, parser.text.trim())
            if (name == "link" && "FetchXMLFile" in parser.text) links += parser.text.trim()
        }
    }
    return first to links
}

@RequiresApi(Build.VERSION_CODES.O)
private fun loadAlerts(context: Context): List<String> =
    tags(get(context, FEED)).second.take(20).mapNotNull { link ->
        val a = tags(get(context, link.replace("http://", "https://"))).first
        val expired = a["expires"]?.let {
            OffsetDateTime.parse(it).isBefore(OffsetDateTime.now())
        } ?: false
        if (expired || a["status"] != "Actual" || a["msgType"] == "Cancel") null
        else "${a["severity"]}: ${a["headline"] ?: a["event"]}\n${a["areaDesc"].orEmpty()}"
    }

@RequiresApi(Build.VERSION_CODES.O)
@Composable
fun SachetAlertsCard() {
    val context = LocalContext.current.applicationContext
    var text by remember { mutableStateOf("Loading official alerts…") }
    LaunchedEffect(Unit) {
        text = withContext(Dispatchers.IO) {
            runCatching {
                loadAlerts(context).joinToString("\n\n")
                    .ifEmpty { "No active alerts among the latest 20." }
            }.getOrElse { "Alerts unavailable. Check sachet.ndma.gov.in" }
        }
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text("Official alerts (NDMA SACHET, all India)", style = MaterialTheme.typography.titleMedium)
            Text(text, style = MaterialTheme.typography.bodySmall)
        }
    }
}