package com.example.cycloneconnect.data.news.remote

import android.util.Xml
import com.example.cycloneconnect.data.news.model.CycloneArticle
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream

object GoogleNewsXmlParser {

    fun parse(inputStream: InputStream): List<CycloneArticle> {

        val articles = mutableListOf<CycloneArticle>()

        val parser = Xml.newPullParser()
        parser.setInput(inputStream, null)

        var eventType = parser.eventType

        while (eventType != XmlPullParser.END_DOCUMENT) {

            if (eventType == XmlPullParser.START_TAG &&
                parser.name == "item"
            ) {
                var title = ""
                var link = ""
                var pubDate = ""
                var source = ""

                var itemFinished = false

                while (!itemFinished) {

                    when (parser.next()) {

                        XmlPullParser.START_TAG -> {
                            when (parser.name) {

                                "title" -> title = parser.nextText()

                                "link" -> link = parser.nextText()

                                "pubDate" -> pubDate = parser.nextText()

                                "source" -> source = parser.nextText()
                            }
                        }

                        XmlPullParser.END_TAG -> {
                            if (parser.name == "item") {
                                itemFinished = true
                            }
                        }

                        XmlPullParser.END_DOCUMENT -> {
                            itemFinished = true
                        }
                    }
                }

                if (title.isNotBlank() && link.isNotBlank()) {
                    articles.add(
                        CycloneArticle(
                            title = title.trim(),
                            link = link.trim(),
                            pubDate = pubDate.trim(),
                            source = source.trim()
                        )
                    )
                }
            }

            eventType = parser.next()
        }

        return articles
    }
}