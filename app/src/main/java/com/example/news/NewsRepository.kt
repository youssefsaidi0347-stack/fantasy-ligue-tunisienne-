package com.example.news

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.remote.OperationType
import com.example.data.remote.logFirestoreError
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

sealed interface NewsFetchResult {
    data class Success(val articles: List<NewsArticle>, val fromCache: Boolean, val sourceSummary: String) : NewsFetchResult
    data class Error(val messageFr: String, val cachedArticles: List<NewsArticle>) : NewsFetchResult
}

object NewsRepository {
    private const val TAG = "NewsRepo"
    private const val PREFS_NAME = "fantasy_news_cache_v1"
    private const val KEY_CACHE_JSON = "cached_articles"
    private const val KEY_CACHE_TIME = "cached_at_ms"
    private const val CACHE_TTL_MS = 15L * 60L * 1000L

    private val MOSAIQUE_RSS = "https://www.mosaiquefm.net/fr/rss"
    private val LAPRESSE_RSS = "https://www.lapresse.tn/feed/"
    private val GOOGLE_NEWS_RSS: String by lazy {
        val q = URLEncoder.encode(
            "Ligue 1 Tunisie football OR \"Espérance de Tunis\" OR \"Club Africain\" OR \"Etoile du Sahel\" OR \"Club Sportif Sfaxien\"",
            "UTF-8",
        )
        "https://news.google.com/rss/search?q=$q&hl=fr&gl=TN&ceid=TN:fr"
    }

    private val dateFormats = listOf(
        SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss Z", Locale.ENGLISH),
        SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss z", Locale.ENGLISH),
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.ENGLISH).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        },
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.ENGLISH),
    )

    suspend fun fetchNews(context: Context, forceRefresh: Boolean = false): NewsFetchResult =
        withContext(Dispatchers.IO) {
            val cached = loadCache(context)
            val cacheAge = System.currentTimeMillis() - getCacheTimestamp(context)
            if (!forceRefresh && cached.isNotEmpty() && cacheAge < CACHE_TTL_MS) {
                return@withContext NewsFetchResult.Success(
                    articles = cached,
                    fromCache = true,
                    sourceSummary = "Mosaïque FM • La Presse • Google Actualités TN",
                )
            }

            val collected = mutableListOf<NewsArticle>()
            val successfulSources = mutableListOf<String>()

            // 1. Official admin-verified announcements from Firestore /news
            try {
                val official = fetchFirestoreAnnouncements(context)
                if (official.isNotEmpty()) {
                    collected.addAll(official)
                    successfulSources.add("Officiel")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logFirestoreError(e, OperationType.LIST, "news")
            }

            // 2. Authorized Tunisian & regional RSS feeds (direct HTTPS, zero API keys needed)
            val rssSources = listOf(
                Triple(MOSAIQUE_RSS, "Mosaïque FM", true),
                Triple(LAPRESSE_RSS, "La Presse", true),
                Triple(GOOGLE_NEWS_RSS, "Actualités TN", false),
            )
            for ((url, label, filterStrictly) in rssSources) {
                try {
                    val xml = downloadText(url)
                    if (!xml.isNullOrBlank()) {
                        val parsed = parseRssXml(xml, label, filterStrictly)
                        if (parsed.isNotEmpty()) {
                            collected.addAll(parsed)
                            successfulSources.add(label)
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "RSS fetch failed for $label: ${e.message}")
                }
            }

            val merged = deduplicateAndSort(collected)
            if (merged.isNotEmpty()) {
                saveCache(context, merged)
                NewsFetchResult.Success(
                    articles = merged,
                    fromCache = false,
                    sourceSummary = successfulSources.distinct().joinToString(" • "),
                )
            } else if (cached.isNotEmpty()) {
                NewsFetchResult.Error(
                    messageFr = "Connexion indisponible — affichage du dernier flux vérifié en cache.",
                    cachedArticles = cached,
                )
            } else {
                NewsFetchResult.Error(
                    messageFr = "Impossible de charger les actualités en direct pour le moment. Vérifiez votre connexion et réessayez.",
                    cachedArticles = emptyList(),
                )
            }
        }

    private suspend fun fetchFirestoreAnnouncements(context: Context): List<NewsArticle> {
        val db = FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
        val snap = db.collection("news")
            .orderBy("publishedAt", Query.Direction.DESCENDING)
            .limit(20)
            .get()
            .await()

        return snap.documents.mapNotNull { doc ->
            val d = doc.data ?: return@mapNotNull null
            val title = (d["title"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val desc = (d["description"] as? String)?.trim().orEmpty()
            val sourceName = (d["sourceName"] as? String)?.trim()?.ifEmpty { "Officiel" } ?: "Officiel"
            val sourceUrl = (d["sourceUrl"] as? String)?.trim().orEmpty()
            val imageUrl = (d["imageUrl"] as? String)?.trim()?.takeIf { it.startsWith("https://") }
            val catStr = (d["category"] as? String) ?: "CLUBS"
            val verStr = (d["verificationStatus"] as? String) ?: "CONFIRMED"
            val isBreaking = (d["isBreaking"] as? Boolean) ?: false
            val clubCode = (d["clubCode"] as? String)?.takeIf { it.isNotBlank() }
            val pubMillis = doc.getTimestamp("publishedAt")?.toDate()?.time ?: System.currentTimeMillis()

            NewsArticle(
                id = "fs_${doc.id}",
                title = title,
                description = desc,
                sourceName = sourceName,
                sourceUrl = sourceUrl,
                imageUrl = imageUrl,
                publishedAtMillis = pubMillis,
                category = runCatching { NewsCategory.valueOf(catStr) }.getOrDefault(NewsCategory.CLUBS),
                verificationStatus = runCatching { NewsVerificationStatus.valueOf(verStr) }
                    .getOrDefault(NewsVerificationStatus.CONFIRMED),
                isBreaking = isBreaking,
                clubCode = clubCode,
            )
        }
    }

    suspend fun publishVerifiedNewsAsAdmin(
        context: Context,
        title: String,
        description: String,
        sourceName: String,
        sourceUrl: String,
        imageUrl: String,
        category: NewsCategory,
        verificationStatus: NewsVerificationStatus,
        isBreaking: Boolean,
        clubCode: String?,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val db = FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
            val docId = "ann_${System.currentTimeMillis()}"
            val catValue = if (category == NewsCategory.ALL) NewsCategory.CLUBS.name else category.name
            val payload = buildMap<String, Any?> {
                put("title", title.trim().take(200))
                put("description", description.trim().take(2000))
                put("sourceName", sourceName.trim().take(100))
                put("sourceUrl", sourceUrl.trim().take(500))
                put("imageUrl", imageUrl.trim().take(500))
                put("category", catValue)
                put("verificationStatus", verificationStatus.name)
                put("isBreaking", isBreaking)
                put("clubCode", clubCode?.trim()?.takeIf { it.isNotEmpty() }?.take(10))
                put("publishedAt", FieldValue.serverTimestamp())
                put("createdAt", FieldValue.serverTimestamp())
            }.filterValues { it != null }
            db.collection("news").document(docId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logFirestoreError(e, OperationType.CREATE, "news")
            Result.failure(e)
        }
    }

    private fun downloadText(urlString: String): String? {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 7_000
            readTimeout = 8_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "FantasyLigueTunisienne/1.0 (+Android RSS Reader)")
        }
        return try {
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } else {
                null
            }
        } finally {
            conn.disconnect()
        }
    }

    internal fun parseRssXml(
        xml: String,
        defaultSourceName: String,
        filterStrictly: Boolean,
    ): List<NewsArticle> {
        val results = mutableListOf<NewsArticle>()
        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }
        val parser = factory.newPullParser()
        parser.setInput(StringReader(xml))

        var inItem = false
        var title = ""
        var description = ""
        var link = ""
        var pubDate = ""
        var rssCategory = ""
        var sourceOverride = ""
        var imageUrl: String? = null

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            val name = parser.name?.lowercase().orEmpty()
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    when (name) {
                        "item" -> {
                            inItem = true
                            title = ""
                            description = ""
                            link = ""
                            pubDate = ""
                            rssCategory = ""
                            sourceOverride = ""
                            imageUrl = null
                        }
                        "media:content", "media:thumbnail", "enclosure" -> if (inItem && imageUrl == null) {
                            val candidate = parser.getAttributeValue(null, "url")?.trim()
                            if (candidate != null && candidate.startsWith("https://")) {
                                imageUrl = candidate
                            }
                        }
                        "title" -> if (inItem) title = safeNextText(parser)
                        "description" -> if (inItem) description = safeNextText(parser)
                        "link" -> if (inItem) link = safeNextText(parser)
                        "pubdate" -> if (inItem) pubDate = safeNextText(parser)
                        "category" -> if (inItem) rssCategory += " " + safeNextText(parser)
                        "source" -> if (inItem) sourceOverride = safeNextText(parser)
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (name == "item" && inItem) {
                        inItem = false
                        val cleanTitle = cleanHtml(title).trim()
                        val rawDesc = description
                        if (imageUrl == null) {
                            imageUrl = extractImgFromHtml(rawDesc)
                        }
                        val cleanDesc = cleanHtml(rawDesc).trim()
                        if (cleanTitle.isNotEmpty()) {
                            val keep = !filterStrictly ||
                                NewsClassifier.isRelevantToTunisianFootball(cleanTitle, cleanDesc, rssCategory)
                            if (keep) {
                                val (finalTitle, inferredSource) = splitTitleAndSource(
                                    cleanTitle,
                                    sourceOverride.trim().ifEmpty { defaultSourceName },
                                )
                                val pubMillis = parseRssDate(pubDate)
                                val displayDesc = if (cleanDesc.equals(finalTitle, ignoreCase = true) || cleanDesc.length < 18) {
                                    "Actualité relayée par $inferredSource."
                                } else {
                                    cleanDesc.take(320)
                                }
                                val id = ("rss_" + (link.ifBlank { finalTitle }).hashCode().toUInt().toString(16))
                                val clubCode = NewsClassifier.detectClubCode(finalTitle, displayDesc)
                                results.add(
                                    NewsArticle(
                                        id = id,
                                        title = finalTitle,
                                        description = displayDesc,
                                        sourceName = inferredSource,
                                        sourceUrl = link.trim(),
                                        imageUrl = imageUrl,
                                        publishedAtMillis = pubMillis,
                                        category = NewsClassifier.classifyCategory(finalTitle, displayDesc),
                                        verificationStatus = NewsClassifier.classifyVerification(finalTitle, displayDesc),
                                        isBreaking = NewsClassifier.isBreaking(finalTitle, displayDesc, pubMillis),
                                        clubCode = clubCode,
                                    )
                                )
                            }
                        }
                    }
                }
            }
            eventType = parser.next()
        }
        return results
    }

    private fun safeNextText(parser: XmlPullParser): String =
        try {
            parser.nextText().orEmpty()
        } catch (_: Exception) {
            ""
        }

    private fun splitTitleAndSource(title: String, fallbackSource: String): Pair<String, String> {
        val idx = title.lastIndexOf(" - ")
        return if (idx > 20 && title.length - idx <= 38) {
            title.substring(0, idx).trim() to title.substring(idx + 3).trim()
        } else {
            title to fallbackSource
        }
    }

    private fun extractImgFromHtml(html: String): String? {
        val match = Regex("<img[^>]+src=[\"'](https://[^\"']+)[\"']", RegexOption.IGNORE_CASE).find(html)
        return match?.groupValues?.getOrNull(1)
    }

    private fun cleanHtml(raw: String): String {
        return raw
            .replace(Regex("<[^>]*>"), " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&nbsp;", " ")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun parseRssDate(raw: String): Long {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return System.currentTimeMillis()
        for (fmt in dateFormats) {
            try {
                val parsed = fmt.parse(trimmed)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
                // try next format
            }
        }
        return System.currentTimeMillis()
    }

    private fun deduplicateAndSort(items: List<NewsArticle>): List<NewsArticle> {
        val seenKeys = mutableSetOf<String>()
        return items
            .sortedWith(
                compareByDescending<NewsArticle> { it.publishedAtMillis }
                    .thenByDescending { it.verificationStatus == NewsVerificationStatus.CONFIRMED }
            )
            .filter { item ->
                val normTitle = item.title.lowercase().replace(Regex("[^a-z0-9]"), "").take(48)
                val key = if (normTitle.length >= 12) normTitle else item.id
                seenKeys.add(key)
            }
            .take(50)
    }

    private fun saveCache(context: Context, articles: List<NewsArticle>) {
        val arr = JSONArray()
        articles.forEach { a ->
            arr.put(
                JSONObject().apply {
                    put("id", a.id)
                    put("title", a.title)
                    put("description", a.description)
                    put("sourceName", a.sourceName)
                    put("sourceUrl", a.sourceUrl)
                    put("imageUrl", a.imageUrl ?: JSONObject.NULL)
                    put("publishedAtMillis", a.publishedAtMillis)
                    put("category", a.category.name)
                    put("verificationStatus", a.verificationStatus.name)
                    put("isBreaking", a.isBreaking)
                    put("clubCode", a.clubCode ?: JSONObject.NULL)
                }
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CACHE_JSON, arr.toString())
            .putLong(KEY_CACHE_TIME, System.currentTimeMillis())
            .apply()
    }

    private fun getCacheTimestamp(context: Context): Long =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_CACHE_TIME, 0L)

    fun loadCache(context: Context): List<NewsArticle> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_CACHE_JSON, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        NewsArticle(
                            id = o.optString("id"),
                            title = o.optString("title"),
                            description = o.optString("description"),
                            sourceName = o.optString("sourceName"),
                            sourceUrl = o.optString("sourceUrl"),
                            imageUrl = if (o.isNull("imageUrl")) null else o.optString("imageUrl"),
                            publishedAtMillis = o.optLong("publishedAtMillis"),
                            category = runCatching { NewsCategory.valueOf(o.optString("category")) }
                                .getOrDefault(NewsCategory.CLUBS),
                            verificationStatus = runCatching {
                                NewsVerificationStatus.valueOf(o.optString("verificationStatus"))
                            }.getOrDefault(NewsVerificationStatus.PRESS),
                            isBreaking = o.optBoolean("isBreaking", false),
                            clubCode = if (o.isNull("clubCode")) null else o.optString("clubCode"),
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
