package com.example.network

import android.util.Log
import android.util.Xml
import com.example.model.ChannelFetchStatus
import com.example.model.ScrapeBundle
import com.example.model.ScrapedSource
import com.example.model.SourceChannel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

private const val TAG = "LiveSourceScraper"

class LiveSourceScraper {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .callTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun scrapeAllChannels(
        query: String,
        includeNews: Boolean = true,
        includeResearch: Boolean = true,
        includeSocial: Boolean = true
    ): ScrapeBundle = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim().ifBlank { "quantum computing small cap" }
        coroutineScope {
            val newsDeferred = if (includeNews) async { fetchGoogleNewsRss(cleanQuery) } else null
            val researchDeferred = if (includeResearch) async { fetchArxivPapers(cleanQuery) } else null
            val socialDeferred = if (includeSocial) async { fetchSocialDiscussions(cleanQuery) } else null

            val sources = mutableListOf<ScrapedSource>()
            val statuses = mutableListOf<ChannelFetchStatus>()

            newsDeferred?.await()?.let { (items, status) ->
                sources.addAll(items)
                statuses.add(status)
            }
            researchDeferred?.await()?.let { (items, status) ->
                sources.addAll(items)
                statuses.add(status)
            }
            socialDeferred?.await()?.let { (items, status) ->
                sources.addAll(items)
                statuses.add(status)
            }

            ScrapeBundle(
                query = cleanQuery,
                sources = sources,
                channelStatuses = statuses,
                scrapedAtEpochMs = System.currentTimeMillis()
            )
        }
    }

    private fun fetchGoogleNewsRss(query: String): Pair<List<ScrapedSource>, ChannelFetchStatus> {
        return try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = "https://news.google.com/rss/search?q=$encoded&hl=en-US&gl=US&ceid=US:en"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "AlphaScout/1.0 (Android Research Terminal)")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return emptyList<ScrapedSource>() to ChannelFetchStatus(
                        channel = SourceChannel.NEWS,
                        fetchedCount = 0,
                        statusMessage = "News feed HTTP ${response.code}",
                        succeeded = false
                    )
                }
                val xml = response.body?.string().orEmpty()
                val items = parseGoogleNewsXml(xml).take(8)
                items to ChannelFetchStatus(
                    channel = SourceChannel.NEWS,
                    fetchedCount = items.size,
                    statusMessage = if (items.isNotEmpty()) "${items.size} live articles scraped" else "No recent articles",
                    succeeded = true
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "News RSS scrape error", e)
            emptyList<ScrapedSource>() to ChannelFetchStatus(
                channel = SourceChannel.NEWS,
                fetchedCount = 0,
                statusMessage = e.localizedMessage ?: "News feed unreachable",
                succeeded = false
            )
        }
    }

    private fun parseGoogleNewsXml(xml: String): List<ScrapedSource> {
        val results = mutableListOf<ScrapedSource>()
        if (xml.isBlank()) return results
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(xml))

        var insideItem = false
        var title = ""
        var link = ""
        var pubDate = ""
        var publisher = "Google News"
        var description = ""
        var currentTag = ""
        var idx = 0

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    currentTag = parser.name.orEmpty()
                    if (currentTag == "item") {
                        insideItem = true
                        title = ""
                        link = ""
                        pubDate = ""
                        publisher = "News Wire"
                        description = ""
                    }
                }
                XmlPullParser.TEXT -> {
                    if (insideItem) {
                        val text = parser.text.orEmpty()
                        when (currentTag) {
                            "title" -> title += text
                            "link" -> link += text
                            "pubDate" -> pubDate += text
                            "source" -> publisher = text.trim().ifBlank { publisher }
                            "description" -> description += text
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "item" && insideItem) {
                        insideItem = false
                        val cleanTitle = stripHtml(title).trim()
                        if (cleanTitle.isNotBlank()) {
                            idx++
                            results.add(
                                ScrapedSource(
                                    id = "news_$idx",
                                    channel = SourceChannel.NEWS,
                                    title = cleanTitle,
                                    publisherOrAuthor = publisher,
                                    publishedAt = pubDate.take(16).ifBlank { "Recent" },
                                    snippet = stripHtml(description).take(220).ifBlank { cleanTitle },
                                    url = link.trim(),
                                    engagementLabel = "Press Wire"
                                )
                            )
                        }
                    }
                    currentTag = ""
                }
            }
            eventType = parser.next()
        }
        return results
    }

    private fun fetchArxivPapers(query: String): Pair<List<ScrapedSource>, ChannelFetchStatus> {
        return try {
            // Focus arXiv query on core technical terms if user typed ticker + company
            val sanitized = query.replace(Regex("\\b[A-Z]{2,5}\\b"), "").trim().ifBlank { query }
            val encoded = URLEncoder.encode(sanitized, "UTF-8")
            val url = "https://export.arxiv.org/api/query?search_query=all:$encoded&start=0&max_results=6&sortBy=submittedDate&sortOrder=descending"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "AlphaScout/1.0 (Android Research Terminal)")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return emptyList<ScrapedSource>() to ChannelFetchStatus(
                        channel = SourceChannel.RESEARCH_PAPER,
                        fetchedCount = 0,
                        statusMessage = "arXiv HTTP ${response.code}",
                        succeeded = false
                    )
                }
                val xml = response.body?.string().orEmpty()
                val items = parseArxivAtomXml(xml)
                items to ChannelFetchStatus(
                    channel = SourceChannel.RESEARCH_PAPER,
                    fetchedCount = items.size,
                    statusMessage = if (items.isNotEmpty()) "${items.size} arXiv preprints retrieved" else "No matching preprints",
                    succeeded = true
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "arXiv scrape error", e)
            emptyList<ScrapedSource>() to ChannelFetchStatus(
                channel = SourceChannel.RESEARCH_PAPER,
                fetchedCount = 0,
                statusMessage = e.localizedMessage ?: "arXiv unreachable",
                succeeded = false
            )
        }
    }

    private fun parseArxivAtomXml(xml: String): List<ScrapedSource> {
        val results = mutableListOf<ScrapedSource>()
        if (xml.isBlank()) return results
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(xml))

        var insideEntry = false
        var insideAuthor = false
        var title = ""
        var summary = ""
        var published = ""
        var link = ""
        var firstAuthor = ""
        var currentTag = ""
        var idx = 0

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    currentTag = parser.name.orEmpty()
                    when (currentTag) {
                        "entry" -> {
                            insideEntry = true
                            title = ""
                            summary = ""
                            published = ""
                            link = ""
                            firstAuthor = ""
                        }
                        "author" -> if (insideEntry) insideAuthor = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (insideEntry) {
                        val text = parser.text.orEmpty()
                        when (currentTag) {
                            "title" -> title += text
                            "summary" -> summary += text
                            "published" -> published += text
                            "id" -> if (link.isBlank()) link = text.trim()
                            "name" -> if (insideAuthor && firstAuthor.isBlank()) firstAuthor = text.trim()
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "author") insideAuthor = false
                    if (parser.name == "entry" && insideEntry) {
                        insideEntry = false
                        val cleanTitle = title.replace(Regex("\\s+"), " ").trim()
                        val cleanSummary = summary.replace(Regex("\\s+"), " ").trim()
                        if (cleanTitle.isNotBlank()) {
                            idx++
                            results.add(
                                ScrapedSource(
                                    id = "arxiv_$idx",
                                    channel = SourceChannel.RESEARCH_PAPER,
                                    title = cleanTitle,
                                    publisherOrAuthor = firstAuthor.ifBlank { "arXiv Preprint" },
                                    publishedAt = published.take(10).ifBlank { "Recent" },
                                    snippet = cleanSummary.take(240),
                                    url = link,
                                    engagementLabel = "arXiv Preprint"
                                )
                            )
                        }
                    }
                    currentTag = ""
                }
            }
            eventType = parser.next()
        }
        return results
    }

    private fun fetchSocialDiscussions(query: String): Pair<List<ScrapedSource>, ChannelFetchStatus> {
        val collected = mutableListOf<ScrapedSource>()
        var anySuccess = false
        val errors = mutableListOf<String>()

        // 1. Hacker News Algolia API
        try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val hnUrl = "https://hn.algolia.com/api/v1/search_by_date?query=$encoded&tags=(story,comment)&hitsPerPage=6"
            val hnReq = Request.Builder()
                .url(hnUrl)
                .header("User-Agent", "AlphaScout/1.0")
                .build()
            client.newCall(hnReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    anySuccess = true
                    val body = resp.body?.string().orEmpty()
                    val json = JSONObject(body)
                    val hits = json.optJSONArray("hits")
                    if (hits != null) {
                        for (i in 0 until hits.length()) {
                            val hit = hits.optJSONObject(i) ?: continue
                            val title = hit.optString("title").ifBlank { hit.optString("story_title") }
                            val commentText = stripHtml(hit.optString("comment_text"))
                            val displayTitle = title.ifBlank { commentText.take(90) }
                            if (displayTitle.isBlank()) continue
                            val author = hit.optString("author", "hn_user")
                            val points = hit.optInt("points", 0)
                            val comments = hit.optInt("num_comments", 0)
                            val createdAt = hit.optString("created_at").take(10)
                            val objectId = hit.optString("objectID")
                            val url = hit.optString("url").ifBlank {
                                "https://news.ycombinator.com/item?id=$objectId"
                            }
                            collected.add(
                                ScrapedSource(
                                    id = "hn_$i",
                                    channel = SourceChannel.SOCIAL,
                                    title = displayTitle,
                                    publisherOrAuthor = "HN · @$author",
                                    publishedAt = createdAt.ifBlank { "Recent" },
                                    snippet = commentText.take(220).ifBlank { displayTitle },
                                    url = url,
                                    engagementLabel = if (points > 0) "$points pts · $comments cmts" else "HN Discussion"
                                )
                            )
                        }
                    }
                } else {
                    errors.add("HN HTTP ${resp.code}")
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "HN scrape error", e)
            errors.add("HN timeout")
        }

        // 2. Reddit Public Search JSON
        try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val redditUrl = "https://www.reddit.com/search.json?q=$encoded&sort=new&limit=5"
            val redditReq = Request.Builder()
                .url(redditUrl)
                .header("User-Agent", "android:com.aistudio.alphascout:v1.0 (by /u/alphascout_research)")
                .build()
            client.newCall(redditReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    anySuccess = true
                    val body = resp.body?.string().orEmpty()
                    val dataObj = JSONObject(body).optJSONObject("data")
                    val children = dataObj?.optJSONArray("children")
                    if (children != null) {
                        for (i in 0 until children.length()) {
                            val post = children.optJSONObject(i)?.optJSONObject("data") ?: continue
                            val title = post.optString("title").trim()
                            if (title.isBlank()) continue
                            val subreddit = post.optString("subreddit_name_prefixed", "r/investing")
                            val score = post.optInt("score", 0)
                            val numComments = post.optInt("num_comments", 0)
                            val selfText = post.optString("selftext").replace(Regex("\\s+"), " ").trim()
                            val permalink = "https://www.reddit.com" + post.optString("permalink")
                            collected.add(
                                ScrapedSource(
                                    id = "reddit_$i",
                                    channel = SourceChannel.SOCIAL,
                                    title = title,
                                    publisherOrAuthor = subreddit,
                                    publishedAt = "Recent",
                                    snippet = selfText.take(220).ifBlank { title },
                                    url = permalink,
                                    engagementLabel = "$score upvotes · $numComments cmts"
                                )
                            )
                        }
                    }
                } else {
                    errors.add("Reddit HTTP ${resp.code}")
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Reddit scrape error", e)
            errors.add("Reddit unreachable")
        }

        val statusMsg = when {
            collected.isNotEmpty() -> "${collected.size} live social threads scraped"
            anySuccess -> "No recent social discussions matched"
            else -> errors.joinToString(" · ").ifBlank { "Social feeds unavailable" }
        }
        return collected to ChannelFetchStatus(
            channel = SourceChannel.SOCIAL,
            fetchedCount = collected.size,
            statusMessage = statusMsg,
            succeeded = anySuccess
        )
    }

    private fun stripHtml(input: String): String {
        return input
            .replace(Regex("<[^>]*>"), " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
