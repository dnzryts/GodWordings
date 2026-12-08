package com.biblewordings.app.video

import android.content.Context
import android.util.Xml
import com.biblewordings.app.data.JsonFiles
import com.biblewordings.app.data.Lang
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.OffsetDateTime

/** A followed YouTube channel or playlist. key = "c:UC…" (channel) or "p:PL…" (playlist). */
data class YtChannel(val key: String, val title: String, val url: String) {
    val isPlaylist: Boolean get() = key.startsWith("p:")
    val feedUrl: String get() = if (isPlaylist) "https://www.youtube.com/feeds/videos.xml?playlist_id=${key.drop(2)}"
        else "https://www.youtube.com/feeds/videos.xml?channel_id=${key.drop(2)}"
}

enum class VideoCategory(val en: String, val ta: String, val icon: String) {
    LIVE("Services & live", "ஆராதனை & நேரலை", "🔴"),
    SERMON("Sermons", "பிரசங்கங்கள்", "📖"),
    WORSHIP("Worship & songs", "ஆராதனைப் பாடல்கள்", "🎵"),
    PRAYER("Prayer", "ஜெபம்", "🙏"),
    STUDY("Bible study", "வேதபாடம்", "📚"),
    TESTIMONY("Testimonies", "சாட்சிகள்", "🗣"),
    KIDS("Kids", "சிறுவர்", "🧒"),
    SHORTS("Shorts", "குறும்படங்கள்", "⚡"),
    OTHER("Other", "மற்றவை", "▶");

    fun label(l: Lang) = if (l == Lang.TA) ta else en
}

data class Video(
    val id: String, val title: String, val channelKey: String, val channelTitle: String,
    val published: String, val description: String,
) {
    val thumb: String get() = "https://i.ytimg.com/vi/$id/mqdefault.jpg"
    val bigThumb: String get() = "https://i.ytimg.com/vi/$id/hqdefault.jpg"
    val watchUrl: String get() = "https://www.youtube.com/watch?v=$id"
    val publishedAt: OffsetDateTime? get() = runCatching { OffsetDateTime.parse(published) }.getOrNull()
    val category: VideoCategory by lazy { categorize(title, description) }
}

private val RULES: List<Pair<VideoCategory, List<String>>> = listOf(
    VideoCategory.SHORTS to listOf("#shorts", "#short"),
    VideoCategory.LIVE to listOf("live", "service", "sunday worship", "holy mass", "mass ", "communion", "நேரலை", "திருப்பலி", "ஞாயிறு ஆராதனை", "ஆராதனை நேரலை"),
    VideoCategory.KIDS to listOf("kids", "children", "sunday school", "vbs", "சிறுவர்", "குழந்தை", "ஞாயிறு பள்ளி"),
    VideoCategory.TESTIMONY to listOf("testimony", "testimonies", "சாட்சி"),
    VideoCategory.PRAYER to listOf("prayer", "pray ", "praying", "intercession", "fasting", "ஜெப", "உபவாச"),
    VideoCategory.STUDY to listOf("bible study", "study", "verse by verse", "வேதபாட", "வேத ஆராய்ச்சி", "வேத பாட"),
    VideoCategory.WORSHIP to listOf("worship", "song", "songs", "praise", "music", "lyrics", "choir", "பாடல்", "துதி", "கீதம்", "ஆராதனை பாடல்"),
    VideoCategory.SERMON to listOf("sermon", "message", "preach", "word of god", "devotion", "செய்தி", "பிரசங்க", "தேவ வார்த்தை", "வார்த்தை", "தியானம்"),
)

/** Smart category from the title (and, for #shorts, the description). */
fun categorize(title: String, description: String): VideoCategory {
    val t = " " + title.lowercase() + " "
    val d = description.lowercase()
    if (RULES[0].second.any { it in t || it in d }) return VideoCategory.SHORTS
    for ((cat, words) in RULES.drop(1)) if (words.any { it in t }) return cat
    return VideoCategory.OTHER
}

/**
 * Follows YouTube channels and playlists through their public RSS feeds (no account or API key).
 * Each feed lists the latest 15 videos; the app keeps a cache so earlier videos stay listed.
 */
class VideoRepository private constructor(private val dir: File) {
    private val channelsFile = File(dir, CHANNELS_FILE)
    private val cacheFile = File(dir, "yt_cache.json")
    private val stateFile = File(dir, STATE_FILE)
    private val lock = Mutex()

    private val _channels = MutableStateFlow(readChannels())
    val channels: StateFlow<List<YtChannel>> = _channels
    private val _videos = MutableStateFlow(readCache())
    val videos: StateFlow<List<Video>> = _videos
    private val _saved = MutableStateFlow<Set<String>>(emptySet())
    val saved: StateFlow<Set<String>> = _saved
    private val _watched = MutableStateFlow<Set<String>>(emptySet())
    val watched: StateFlow<Set<String>> = _watched
    private var lastNotified = ""
    var lastRefresh = 0L
        private set

    init { readState() }

    fun byId(id: String) = _videos.value.firstOrNull { it.id == id }

    // ---------- network ----------

    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15_000; c.readTimeout = 20_000
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36")
        c.setRequestProperty("Accept-Language", "en-US,en;q=0.8,ta;q=0.6")
        c.setRequestProperty("Cookie", "CONSENT=YES+cb; SOCS=CAI")
        try {
            if (c.responseCode !in 200..299) throw IllegalStateException("HTTP ${c.responseCode}")
            return c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally { c.disconnect() }
    }

    private data class Feed(val title: String, val videos: List<Video>)

    private fun parseFeed(xml: String, key: String): Feed {
        val p = Xml.newPullParser()
        p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        p.setInput(xml.reader())
        var feedTitle = ""; var author = ""
        val out = ArrayList<Video>()
        var inEntry = false; var inAuthor = false
        var id = ""; var title = ""; var published = ""; var desc = ""; var entryAuthor = ""
        while (p.next() != XmlPullParser.END_DOCUMENT) {
            when (p.eventType) {
                XmlPullParser.START_TAG -> when (p.name) {
                    "entry" -> { inEntry = true; id = ""; title = ""; published = ""; desc = ""; entryAuthor = "" }
                    "author" -> inAuthor = true
                    "yt:videoId" -> id = p.nextText().trim()
                    "title" -> { val t = p.nextText().trim(); if (inEntry) title = t else if (feedTitle.isEmpty()) feedTitle = t }
                    "published" -> { val t = p.nextText().trim(); if (inEntry) published = t }
                    "media:description" -> desc = p.nextText()
                    "name" -> { val t = p.nextText().trim(); if (inAuthor) { if (inEntry) entryAuthor = t else if (author.isEmpty()) author = t } }
                }
                XmlPullParser.END_TAG -> when (p.name) {
                    "author" -> inAuthor = false
                    "entry" -> {
                        inEntry = false
                        if (id.isNotEmpty()) out += Video(id, title, key, entryAuthor.ifEmpty { author.ifEmpty { feedTitle } }, published, desc)
                    }
                }
            }
        }
        return Feed(author.ifEmpty { feedTitle }, out)
    }

    /** Turns a pasted link, @handle or channel id into a channel/playlist key. */
    private fun resolveKey(input: String): String {
        val raw = input.trim()
        Regex("""^(UC[\w-]{22})$""").find(raw)?.let { return "c:" + it.groupValues[1] }
        Regex("""[?&]list=([\w-]{10,})""").find(raw)?.let { return "p:" + it.groupValues[1] }
        Regex("""/channel/(UC[\w-]{22})""").find(raw)?.let { return "c:" + it.groupValues[1] }
        val url = when {
            raw.startsWith("http://") || raw.startsWith("https://") -> raw
            raw.contains("youtube.com") || raw.contains("youtu.be") -> "https://$raw"
            raw.startsWith("@") -> "https://www.youtube.com/" + raw.replace(" ", "")
            else -> "https://www.youtube.com/@" + URLEncoder.encode(raw.replace(" ", ""), "UTF-8")
        }
        val html = get(url)
        val patterns = listOf(
            Regex(""""externalId":"(UC[\w-]{22})""""),
            Regex("""<link rel="canonical" href="https://www\.youtube\.com/channel/(UC[\w-]{22})""""),
            Regex("""<meta itemprop="(?:identifier|channelId)" content="(UC[\w-]{22})""""),
            Regex(""""channelId":"(UC[\w-]{22})""""),
        )
        for (r in patterns) r.find(html)?.let { return "c:" + it.groupValues[1] }
        throw IllegalArgumentException("not found")
    }

    /** Adds a channel or playlist; fails if YouTube can't be reached or the link isn't a channel/playlist/video. */
    suspend fun addChannel(input: String): Result<YtChannel> = withContext(Dispatchers.IO) {
        runCatching {
            val key = resolveKey(input)
            _channels.value.firstOrNull { it.key == key }?.let { return@runCatching it }
            val stub = YtChannel(key, "", input.trim())
            val feed = parseFeed(get(stub.feedUrl), key)
            val ch = stub.copy(title = feed.title.ifBlank { input.trim() })
            lock.withLock {
                _channels.value = _channels.value + ch
                JsonFiles.write(channelsFile, channelsJson(_channels.value).toString())
                merge(feed.videos)
            }
            ch
        }
    }

    suspend fun removeChannel(key: String) = withContext(Dispatchers.IO) {
        lock.withLock {
            _channels.value = _channels.value.filterNot { it.key == key }
            JsonFiles.write(channelsFile, channelsJson(_channels.value).toString())
            _videos.value = _videos.value.filterNot { it.channelKey == key }
            JsonFiles.write(cacheFile, videosJson(_videos.value).toString())
        }
    }

    /** Fetches every feed in parallel. Returns the titles of channels that could not be loaded. */
    suspend fun refresh(): List<String> = withContext(Dispatchers.IO) {
        val chans = _channels.value
        val results = coroutineScope {
            chans.map { ch -> async { ch to runCatching { parseFeed(get(ch.feedUrl), ch.key) } } }.awaitAll()
        }
        lock.withLock { merge(results.mapNotNull { it.second.getOrNull()?.videos }.flatten()) }
        lastRefresh = System.currentTimeMillis()
        results.filter { it.second.isFailure }.map { it.first.title }
    }

    private fun merge(fresh: List<Video>) {
        val keys = _channels.value.map { it.key }.toSet()
        val map = LinkedHashMap<String, Video>()
        _videos.value.forEach { map[it.id] = it }
        fresh.forEach { map[it.id] = it }
        _videos.value = map.values.filter { it.channelKey in keys }.sortedByDescending { it.published }.take(MAX_CACHED)
        JsonFiles.write(cacheFile, videosJson(_videos.value).toString())
    }

    /** Videos published since the last check (empty on the very first check). */
    fun takeNewSinceLastCheck(): List<Video> {
        val newest = _videos.value.firstOrNull()?.published ?: return emptyList()
        val fresh = if (lastNotified.isEmpty()) emptyList() else _videos.value.filter { it.published > lastNotified }
        lastNotified = newest
        writeState()
        return fresh
    }

    // ---------- saved / watched ----------

    fun toggleSaved(id: String) { _saved.value = if (id in _saved.value) _saved.value - id else _saved.value + id; writeState() }
    fun markWatched(id: String) { if (id !in _watched.value) { _watched.value = _watched.value + id; writeState() } }

    fun reload() { _channels.value = readChannels(); _videos.value = readCache(); readState() }

    // ---------- storage ----------

    private fun readChannels(): List<YtChannel> = runCatching {
        val a = JSONArray(JsonFiles.read(channelsFile) ?: return emptyList())
        (0 until a.length()).map { val o = a.getJSONObject(it); YtChannel(o.getString("key"), o.optString("title"), o.optString("url")) }
    }.getOrDefault(emptyList())

    private fun channelsJson(list: List<YtChannel>) = JSONArray().apply {
        list.forEach { put(JSONObject().put("key", it.key).put("title", it.title).put("url", it.url)) }
    }

    private fun readCache(): List<Video> = runCatching {
        val a = JSONArray(JsonFiles.read(cacheFile) ?: return emptyList())
        (0 until a.length()).map {
            val o = a.getJSONObject(it)
            Video(o.getString("id"), o.optString("t"), o.optString("k"), o.optString("c"), o.optString("p"), o.optString("d"))
        }
    }.getOrDefault(emptyList())

    private fun videosJson(list: List<Video>) = JSONArray().apply {
        list.forEach {
            put(JSONObject().put("id", it.id).put("t", it.title).put("k", it.channelKey).put("c", it.channelTitle)
                .put("p", it.published).put("d", it.description.take(1500)))
        }
    }

    private fun readState() {
        val o = runCatching { JSONObject(JsonFiles.read(stateFile) ?: "{}") }.getOrDefault(JSONObject())
        fun set(name: String) = o.optJSONArray(name)?.let { a -> (0 until a.length()).map { a.getString(it) }.toSet() } ?: emptySet()
        _saved.value = set("saved"); _watched.value = set("watched"); lastNotified = o.optString("last")
    }

    private fun writeState() {
        val watched = _watched.value.toList().takeLast(2000)
        JsonFiles.write(stateFile, JSONObject().put("saved", JSONArray(_saved.value.toList()))
            .put("watched", JSONArray(watched)).put("last", lastNotified).toString())
    }

    companion object {
        const val CHANNELS_FILE = "yt_channels.json"
        const val STATE_FILE = "yt_state.json"
        private const val MAX_CACHED = 400
        @Volatile private var instance: VideoRepository? = null
        fun get(context: Context): VideoRepository = instance ?: synchronized(this) {
            instance ?: VideoRepository(context.applicationContext.filesDir).also { instance = it }
        }
    }
}
