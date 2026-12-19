package com.wrbycker.os.engine

import android.util.Xml
import com.wrbycker.os.data.RssCacheStore
import com.wrbycker.os.domain.model.RssCachePayload
import com.wrbycker.os.domain.model.RssHeadline
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.util.concurrent.TimeUnit

class RssFeedEngine(
    private val store: RssCacheStore,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(7, TimeUnit.SECONDS)
        .callTimeout(8, TimeUnit.SECONDS)
        .build(),
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    private val fetcher: ((String) -> String?)? = null
) {
    private val spanishHttpsFeeds = listOf(
        "BBC Mundo" to "https://feeds.bbci.co.uk/mundo/rss.xml",
        "Xataka" to "https://www.xataka.com/feedburner.xml"
    )

    suspend fun loadHeadlines(forceRefresh: Boolean = false): List<RssHeadline> = withContext(Dispatchers.IO) {
        val cached = runCatching { store.loadRssCache() }.getOrNull()
        if (!forceRefresh &&
            cached != null &&
            (clockMs() - cached.fetchedAtEpochMs) < RSS_CACHE_TTL_MS &&
            cached.headlines.isNotEmpty()
        ) {
            return@withContext cached.headlines.take(5)
        }

        val collected = mutableListOf<RssHeadline>()
        for ((sourceName, url) in spanishHttpsFeeds) {
            if (collected.size >= 5) break
            if (!url.startsWith("https://")) continue
            val xml = fetchHttpsXml(url) ?: continue
            collected += parseRssXml(xml, sourceFallback = sourceName, maxItems = 3)
        }

        val finalList = collected.distinctBy { it.title }.take(5)
        if (finalList.isNotEmpty()) {
            runCatching { store.saveRssCache(RssCachePayload(clockMs(), finalList)) }
            return@withContext finalList
        }

        cached?.headlines?.take(5) ?: emptyList()
    }

    private fun fetchHttpsXml(url: String): String? = runCatching {
        require(url.startsWith("https://")) { "Solo se permiten feeds HTTPS." }
        fetcher?.let { return@runCatching it(url) }
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "wrbycker-os/1.0 (Android; Pulse RSS)")
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) null else resp.body?.string()
        }
    }.getOrNull()

    companion object {
        const val RSS_CACHE_TTL_MS = 30L * 60L * 1000L

        fun parseRssXml(
            xml: String,
            sourceFallback: String = "Pulse",
            maxItems: Int = 5
        ): List<RssHeadline> {
            val results = mutableListOf<RssHeadline>()
            runCatching {
                val parser = Xml.newPullParser()
                parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
                parser.setInput(StringReader(xml))

                var insideItem = false
                var title = ""
                var link = ""
                var pubDate = ""
                var currentTag = ""

                var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT && results.size < maxItems) {
                    when (event) {
                        XmlPullParser.START_TAG -> {
                            currentTag = parser.name.lowercase()
                            if (currentTag == "item" || currentTag == "entry") {
                                insideItem = true
                                title = ""
                                link = ""
                                pubDate = ""
                            } else if (insideItem && currentTag == "link") {
                                val href = parser.getAttributeValue(null, "href")
                                if (!href.isNullOrBlank()) link = href
                            }
                        }

                        XmlPullParser.TEXT -> {
                            if (insideItem) {
                                val text = parser.text?.trim().orEmpty()
                                when (currentTag) {
                                    "title" -> if (text.isNotBlank()) title += text
                                    "link" -> if (text.isNotBlank() && link.isBlank()) link = text
                                    "pubdate", "updated", "published" -> if (text.isNotBlank()) pubDate = text
                                }
                            }
                        }

                        XmlPullParser.END_TAG -> {
                            val endTag = parser.name.lowercase()
                            if (endTag == "item" || endTag == "entry") {
                                if (title.isNotBlank() && link.isNotBlank()) {
                                    results += RssHeadline(
                                        title = title.replace(Regex("\\s+"), " ").trim(),
                                        source = sourceFallback,
                                        link = link.trim(),
                                        publishedLabel = pubDate.take(16)
                                    )
                                }
                                insideItem = false
                            }
                            currentTag = ""
                        }
                    }
                    event = parser.next()
                }
            }
            return results.take(maxItems)
        }
    }
}
