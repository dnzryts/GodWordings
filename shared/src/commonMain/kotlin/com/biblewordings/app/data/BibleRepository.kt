package com.biblewordings.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Bible translations bundled in files/bible/<code>/NN.json. [native] is the name in the version's own language. */
enum class Translation(val code: String, val lang: Lang, val short: String, val nameEn: String, val native: String, val credit: String) {
    KJV("kjv", Lang.EN, "KJV", "King James Version", "King James Version", "King James Version (public domain)"),
    TA_UV("tauv", Lang.TA, "UV", "Tamil Union Version", "தமிழ் யூனியன் பதிப்பு (பழையது)", "தமிழ் யூனியன் பதிப்பு — © Bible Society of India"),
    TA_IRV("tairv", Lang.TA, "IRV", "Indian Revised Version (Tamil)", "இந்திய திருத்திய பதிப்பு (IRV)", "Indian Revised Version (Tamil) — CC BY-SA 4.0, freebiblesindia.in"),
    ZH_CUVS("cuvs", Lang.ZH, "和合本", "Chinese Union Version (Simplified)", "和合本（简体）", "和合本 Chinese Union Version — public domain, ebible.org"),
    ZH_CUVT("cuvt", Lang.ZH, "和合本(繁)", "Chinese Union Version (Traditional)", "和合本（繁體）", "和合本 Chinese Union Version — public domain, ebible.org"),
    ID_AYT("ayt", Lang.ID, "AYT", "Alkitab Yang Terbuka", "Alkitab Yang Terbuka (AYT)", "Alkitab Yang Terbuka (AYT) © 2011–2024 YLSA — CC BY-NC-SA 4.0, ebible.org/indayt"),
    VI_1934("vi1934", Lang.VI, "1934", "Vietnamese Bible (1934)", "Kinh Thánh (Bản truyền thống 1934)", "Kinh Thánh (William Cadman, 1923–25) — public domain, ebible.org");

    /** Name shown to a reader using [l]. */
    fun name(l: Lang): String = if (l == lang) native else when (this) {
        KJV -> pick(l, nameEn, "கிங் ஜேம்ஸ் பதிப்பு")
        else -> pick(l, nameEn, nameEn)
    }

    companion object {
        fun fromCode(c: String?) = entries.firstOrNull { it.code == c }
        fun forLang(l: Lang) = entries.filter { it.lang == l }
    }
}

data class BookInfo(val n: Int, val names: Map<Lang, String>, val newTestament: Boolean, val chapters: Int) {
    fun name(l: Lang) = names[l] ?: names[Lang.EN] ?: n.toString()
    val en: String get() = name(Lang.EN)
}

data class SearchHit(val book: Int, val chapter: Int, val verse: Int, val text: String)

object BibleRepository {
    var books: List<BookInfo> = emptyList(); private set
    /** Every chapter of the Bible in order (1,189 pages for the swipe reader). */
    var pages: List<Pair<Int, Int>> = emptyList(); private set
    private var pageStart = IntArray(67)

    suspend fun load() {
        if (books.isNotEmpty()) return
        val arr = AppJson.parseToJsonElement(resText("bible/books.json")).jsonArray
        books = arr.map { el ->
            val o = el.jsonObject
            BookInfo(o["n"]!!.jsonPrimitive.int, o.byLang(""), o.s("t") == "NT", o["ch"]!!.jsonPrimitive.int)
        }
        pages = books.flatMap { b -> (1..b.chapters).map { b.n to it } }
        var acc = 0
        books.forEach { pageStart[it.n] = acc; acc += it.chapters }
    }

    fun book(n: Int) = books[n.coerceIn(1, 66) - 1]

    fun pageOf(book: Int, chapter: Int): Int {
        val b = book.coerceIn(1, 66)
        return pageStart[b] + (chapter.coerceIn(1, book(b).chapters) - 1)
    }

    // Small LRU cache of recently opened books (a Tamil book can be ~700 KB of JSON).
    private val cache = LinkedHashMap<String, List<List<String>>>()
    private val order = ArrayList<String>()
    private val lock = Mutex()

    private suspend fun loadBook(t: Translation, book: Int): List<List<String>> {
        val key = t.code + book
        lock.withLock {
            cache[key]?.let { order.remove(key); order.add(key); return it }
        }
        val path = "bible/${t.code}/" + book.toString().padStart(2, '0') + ".json"
        // A version whose files are not bundled yet reads as empty; callers fall back to another version.
        val text = runCatching { resText(path) }.getOrNull() ?: return emptyList()
        val res = withContext(Dispatchers.Default) {
            AppJson.parseToJsonElement(text).jsonArray.map { ch -> ch.jsonArray.map { it.jsonPrimitive.content } }
        }
        lock.withLock {
            cache[key] = res; order.remove(key); order.add(key)
            while (order.size > 6) cache.remove(order.removeAt(0))
        }
        return res
    }

    /** The version to use when [t] has no text for a passage. */
    fun fallbackOf(t: Translation): Translation? = when (t) {
        Translation.KJV -> null
        Translation.TA_IRV -> Translation.TA_UV
        Translation.ZH_CUVT -> Translation.ZH_CUVS
        else -> Translation.KJV
    }

    /** Whether the text of [t] is bundled in this build. */
    suspend fun isAvailable(t: Translation): Boolean = loadBook(t, 43).isNotEmpty()

    suspend fun chapter(t: Translation, book: Int, chapter: Int): List<String> {
        val ch = loadBook(t, book).getOrNull(chapter - 1)
        if (!ch.isNullOrEmpty()) return ch
        return fallbackOf(t)?.let { chapter(it, book, chapter) } ?: emptyList()
    }

    /** Verse text; a verse merged into the previous one (e.g. "5-6") falls back to that text, then to another version. */
    suspend fun verse(t: Translation, book: Int, chapter: Int, verse: Int): String {
        val ch = chapter(t, book, chapter)
        for (v in verse downTo (verse - 3).coerceAtLeast(1)) {
            val text = ch.getOrNull(v - 1)
            if (!text.isNullOrBlank()) return text
        }
        return fallbackOf(t)?.let { verse(it, book, chapter, verse) } ?: ""
    }

    /** Plain substring search, Old Testament to New. Stops after [limit] hits. */
    suspend fun search(t: Translation, query: String, testament: Boolean? = null, limit: Int = 300): List<SearchHit> =
        withContext(Dispatchers.Default) {
            val q = query.trim()
            if (q.length < 2) return@withContext emptyList()
            val hits = ArrayList<SearchHit>()
            for (b in books) {
                if (testament != null && b.newTestament != testament) continue
                ensureActive()
                loadBook(t, b.n).forEachIndexed { ci, ch ->
                    ch.forEachIndexed { vi, text ->
                        if (text.contains(q, ignoreCase = true)) {
                            hits += SearchHit(b.n, ci + 1, vi + 1, text)
                            if (hits.size >= limit) return@withContext hits
                        }
                    }
                }
            }
            hits
        }
}
