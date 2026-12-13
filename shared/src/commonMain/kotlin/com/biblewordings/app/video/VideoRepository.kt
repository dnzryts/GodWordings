package com.biblewordings.app.video

import com.biblewordings.app.data.AppJson
import com.biblewordings.app.data.Lang
import com.biblewordings.app.platform.AppFiles
import com.biblewordings.app.platform.Time
import com.biblewordings.app.platform.urlEncode
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer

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

    fun label(l: Lang) = com.biblewordings.app.data.pick(l, en, ta)
}

data class Video(
    val id: String, val title: String, val channelKey: String, val channelTitle: String,
    val published: String, val description: String,
) {
    val thumb: String get() = "https://i.ytimg.com/vi/$id/mqdefault.jpg"
    val bigThumb: String get() = "https://i.ytimg.com/vi/$id/hqdefault.jpg"
    val watchUrl: String get() = "https://www.youtube.com/watch?v=$id"
    val publishedAt: Instant? get() = runCatching { Instant.parse(published) }.getOrNull()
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

@Serializable private data class ChannelDto(val key: String, val title: String = "", val url: String = "")
@Serializable private data class VideoDto(val id: String, val t: String = "", val k: String = "", val c: String = "", val p: String = "", val d: String = "")
@Serializable private data class StateDto(
    val saved: List<String> = emptyList(), val watched: List<String> = emptyList(), val last: String = "",
    /** When each channel last loaded (millis), so a short YouTube outage isn't reported as a problem. */
    val ok: Map<String, Long> = emptyMap(),
)

private fun xmlUnescape(s: String): String {
    var r = s.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'").replace("&#39;", "'")
    r = Regex("&#(x?[0-9a-fA-F]+);").replace(r) { m ->
        val v = m.groupValues[1]
        val code = if (v.startsWith("x") || v.startsWith("X")) v.drop(1).toIntOrNull(16) else v.toIntOrNull()
        code?.let { c -> if (c < 0x10000) c.toChar().toString() else { val h = ((c - 0x10000) shr 10) + 0xD800; val l = ((c - 0x10000) and 0x3FF) + 0xDC00; "${h.toChar()}${l.toChar()}" } } ?: m.value
    }
    return r.replace("&amp;", "&")
}

/**
 * Follows YouTube channels and playlists through their public RSS feeds (no account or API key).
 * Each feed lists the latest 15 videos; the app keeps a cache so earlier videos stay listed.
 */
object VideoRepository {
    const val CHANNELS_FILE = "yt_channels.json"
    const val STATE_FILE = "yt_state.json"
    private const val CACHE_FILE = "yt_cache.json"
    private const val MAX_CACHED = 400
    private val lock = Mutex()
    private val http by lazy { HttpClient() }

    private val _channels = MutableStateFlow<List<YtChannel>>(emptyList())
    private val _videos = MutableStateFlow<List<Video>>(emptyList())
    private val _saved = MutableStateFlow<Set<String>>(emptySet())
    private val _watched = MutableStateFlow<Set<String>>(emptySet())
    private var lastNotified = ""
    private var loaded = false
    var lastRefresh = 0L
        private set

    private fun ensure() { if (!loaded) { loaded = true; reload() } }
    val channels: StateFlow<List<YtChannel>> get() { ensure(); return _channels }
    val videos: StateFlow<List<Video>> get() { ensure(); return _videos }
    val saved: StateFlow<Set<String>> get() { ensure(); return _saved }
    val watched: StateFlow<Set<String>> get() { ensure(); return _watched }

    fun byId(id: String) = videos.value.firstOrNull { it.id == id }

    // ---------- network ----------

    private suspend fun get(url: String): String {
        val r = http.get(url) {
            header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36")
            header("Accept-Language", "en-US,en;q=0.8,ta;q=0.6")
            header("Cookie", "CONSENT=YES+cb; SOCS=CAI")
        }
        if (!r.status.isSuccess()) throw IllegalStateException("HTTP ${r.status.value}")
        return r.bodyAsText()
    }

    /**
     * YouTube's feed server sometimes answers 404/5xx for a while even for healthy channels.
     * Try the channel feed, then its "uploads" playlist feed (same videos), then once more after a pause.
     */
    private suspend fun fetchFeed(ch: YtChannel): Feed {
        val urls = buildList {
            add(ch.feedUrl)
            if (!ch.isPlaylist && ch.key.drop(2).startsWith("UC"))
                add("https://www.youtube.com/feeds/videos.xml?playlist_id=UU" + ch.key.drop(4))
        }
        var last: Throwable? = null
        for (attempt in 0..1) {
            for (u in urls) {
                try { return parseFeed(get(u), ch.key) } catch (e: Throwable) {
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    last = e
                }
            }
            if (attempt == 0) kotlinx.coroutines.delay(1500)
        }
        throw last ?: IllegalStateException("feed")
    }

    private data class Feed(val title: String, val videos: List<Video>)

    private fun tag(block: String, name: String): String? =
        Regex("<$name(?:\\s[^>]*)?>([\\s\\S]*?)</$name>").find(block)?.groupValues?.get(1)?.let { xmlUnescape(it.trim()) }

    /** Parses YouTube's Atom feed (a small, regular format) without an XML library. */
    private fun parseFeed(xml: String, key: String): Feed {
        val firstEntry = xml.indexOf("<entry")
        val head = if (firstEntry >= 0) xml.substring(0, firstEntry) else xml
        val feedTitle = tag(head, "title") ?: ""
        val author = Regex("<author>([\\s\\S]*?)</author>").find(head)?.groupValues?.get(1)?.let { tag(it, "name") } ?: ""
        val entries = Regex("<entry>([\\s\\S]*?)</entry>").findAll(xml).mapNotNull { m ->
            val e = m.groupValues[1]
            val id = tag(e, "yt:videoId") ?: return@mapNotNull null
            val entryAuthor = Regex("<author>([\\s\\S]*?)</author>").find(e)?.groupValues?.get(1)?.let { tag(it, "name") }
            Video(id, tag(e, "title") ?: "", key, entryAuthor ?: author.ifEmpty { feedTitle }, tag(e, "published") ?: "", tag(e, "media:description") ?: "")
        }.toList()
        return Feed(author.ifEmpty { feedTitle }, entries)
    }

    /** Turns a pasted link, @handle or channel id into a channel/playlist key. */
    private suspend fun resolveKey(input: String): String {
        val raw = input.trim()
        Regex("""^(UC[\w-]{22})$""").find(raw)?.let { return "c:" + it.groupValues[1] }
        Regex("""[?&]list=([\w-]{10,})""").find(raw)?.let { return "p:" + it.groupValues[1] }
        Regex("""/channel/(UC[\w-]{22})""").find(raw)?.let { return "c:" + it.groupValues[1] }
        val url = when {
            raw.startsWith("http://") || raw.startsWith("https://") -> raw
            raw.contains("youtube.com") || raw.contains("youtu.be") -> "https://$raw"
            raw.startsWith("@") -> "https://www.youtube.com/" + raw.replace(" ", "")
            else -> "https://www.youtube.com/@" + urlEncode(raw.replace(" ", ""))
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
    suspend fun addChannel(input: String): Result<YtChannel> = runCatching {
        ensure()
        val key = resolveKey(input)
        _channels.value.firstOrNull { it.key == key }?.let { return@runCatching it }
        val stub = YtChannel(key, "", input.trim())
        val feed = fetchFeed(stub)
        val ch = stub.copy(title = feed.title.ifBlank { input.trim() })
        lock.withLock {
            _channels.value = _channels.value + ch
            writeChannels()
            merge(feed.videos)
        }
        ch
    }

    /** Looks up a channel or playlist without following it (for the church settings page). */
    suspend fun lookUpChannel(input: String): Result<YtChannel> = runCatching {
        val key = resolveKey(input)
        val stub = YtChannel(key, "", input.trim())
        val feed = fetchFeed(stub)
        stub.copy(title = feed.title.ifBlank { input.trim() })
    }

    /** Follows channels whose key is already known (shared by a church); no network needed. */
    suspend fun followKnown(list: List<YtChannel>) {
        ensure()
        lock.withLock {
            val have = _channels.value.map { it.key }.toSet()
            val add = list.filter { it.key !in have }.distinctBy { it.key }
            if (add.isEmpty()) return
            _channels.value = _channels.value + add
            writeChannels()
        }
    }

    suspend fun removeChannel(key: String) {
        ensure()
        lock.withLock {
            _channels.value = _channels.value.filterNot { it.key == key }
            writeChannels()
            _videos.value = _videos.value.filterNot { it.channelKey == key }
            writeCache()
        }
    }

    /** Fetches every feed in parallel. Returns the titles of channels that could not be loaded. */
    suspend fun refresh(): List<String> {
        ensure()
        val chans = _channels.value
        val results = coroutineScope {
            chans.map { ch -> async { ch to runCatching { fetchFeed(ch) } } }.awaitAll()
        }
        val now = Time.nowMillis()
        lock.withLock {
            merge(results.mapNotNull { it.second.getOrNull()?.videos }.flatten())
            results.filter { it.second.isSuccess }.forEach { lastOk[it.first.key] = now }
            writeState()
        }
        lastRefresh = now
        // YouTube's feed often fails for a while. Only report a channel when it has had no good load for a day
        // (or has never loaded and has nothing saved on the phone).
        return results.filter { it.second.isFailure }.map { it.first }.filter { ch ->
            val ok = lastOk[ch.key]
            val hasSaved = _videos.value.any { it.channelKey == ch.key }
            if (ok != null) now - ok > 24 * 3600_000L else !hasSaved
        }.map { it.title }
    }

    private val lastOk = mutableMapOf<String, Long>()

    private fun merge(fresh: List<Video>) {
        val keys = _channels.value.map { it.key }.toSet()
        val map = LinkedHashMap<String, Video>()
        _videos.value.forEach { map[it.id] = it }
        fresh.forEach { map[it.id] = it }
        _videos.value = map.values.filter { it.channelKey in keys }.sortedByDescending { it.published }.take(MAX_CACHED)
        writeCache()
    }

    /** Videos published since the last check (empty on the very first check). */
    fun takeNewSinceLastCheck(): List<Video> {
        ensure()
        val newest = _videos.value.firstOrNull()?.published ?: return emptyList()
        val fresh = if (lastNotified.isEmpty()) emptyList() else _videos.value.filter { it.published > lastNotified }
        lastNotified = newest
        writeState()
        return fresh
    }

    // ---------- saved / watched ----------

    fun toggleSaved(id: String) { ensure(); _saved.value = if (id in _saved.value) _saved.value - id else _saved.value + id; writeState() }
    fun markWatched(id: String) { ensure(); if (id !in _watched.value) { _watched.value = _watched.value + id; writeState() } }

    fun reload() {
        loaded = true
        _channels.value = runCatching {
            AppJson.decodeFromString(ListSerializer(ChannelDto.serializer()), AppFiles.read(CHANNELS_FILE) ?: "[]").map { YtChannel(it.key, it.title, it.url) }
        }.getOrDefault(emptyList())
        _videos.value = runCatching {
            AppJson.decodeFromString(ListSerializer(VideoDto.serializer()), AppFiles.read(CACHE_FILE) ?: "[]").map { Video(it.id, it.t, it.k, it.c, it.p, it.d) }
        }.getOrDefault(emptyList())
        val st = runCatching { AppJson.decodeFromString(StateDto.serializer(), AppFiles.read(STATE_FILE) ?: "{}") }.getOrDefault(StateDto())
        _saved.value = st.saved.toSet(); _watched.value = st.watched.toSet(); lastNotified = st.last
        lastOk.clear(); lastOk.putAll(st.ok)
    }

    private fun writeChannels() = AppFiles.write(CHANNELS_FILE,
        AppJson.encodeToString(ListSerializer(ChannelDto.serializer()), _channels.value.map { ChannelDto(it.key, it.title, it.url) }))

    private fun writeCache() = AppFiles.write(CACHE_FILE,
        AppJson.encodeToString(ListSerializer(VideoDto.serializer()), _videos.value.map { VideoDto(it.id, it.title, it.channelKey, it.channelTitle, it.published, it.description.take(1500)) }))

    private fun writeState() = AppFiles.write(STATE_FILE,
        AppJson.encodeToString(StateDto.serializer(), StateDto(_saved.value.toList(), _watched.value.toList().takeLast(2000), lastNotified, lastOk.toMap())))
}
