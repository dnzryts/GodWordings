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

/** Bible translations bundled in files/bible/<code>/NN.json. */
enum class Translation(val code: String, val lang: Lang, val short: String, val nameEn: String, val nameTa: String) {
    KJV("kjv", Lang.EN, "KJV", "King James Version", "கிங் ஜேம்ஸ் பதிப்பு"),
    TA_UV("tauv", Lang.TA, "UV", "Tamil Union Version", "தமிழ் யூனியன் பதிப்பு (பழையது)"),
    TA_IRV("tairv", Lang.TA, "IRV", "Indian Revised Version (Tamil)", "இந்திய திருத்திய பதிப்பு (IRV)");

    companion object {
        fun fromCode(c: String?) = entries.firstOrNull { it.code == c }
    }
}

data class BookInfo(val n: Int, val en: String, val ta: String, val newTestament: Boolean, val chapters: Int) {
    fun name(l: Lang) = if (l == Lang.TA) ta else en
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
            BookInfo(o["n"]!!.jsonPrimitive.int, o.s("en"), o.s("ta"), o.s("t") == "NT", o["ch"]!!.jsonPrimitive.int)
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
        val text = resText(path)
        val res = withContext(Dispatchers.Default) {
            AppJson.parseToJsonElement(text).jsonArray.map { ch -> ch.jsonArray.map { it.jsonPrimitive.content } }
        }
        lock.withLock {
            cache[key] = res; order.remove(key); order.add(key)
            while (order.size > 6) cache.remove(order.removeAt(0))
        }
        return res
    }

    suspend fun chapter(t: Translation, book: Int, chapter: Int): List<String> =
        loadBook(t, book).getOrNull(chapter - 1) ?: emptyList()

    /** Verse text; a verse merged into the previous one (e.g. "5-6") falls back to that text, then to another version. */
    suspend fun verse(t: Translation, book: Int, chapter: Int, verse: Int): String {
        val ch = chapter(t, book, chapter)
        for (v in verse downTo (verse - 3).coerceAtLeast(1)) {
            val text = ch.getOrNull(v - 1)
            if (!text.isNullOrBlank()) return text
        }
        return if (t != Translation.KJV && t.lang == Lang.TA) verse(Translation.TA_UV.takeIf { it != t } ?: Translation.KJV, book, chapter, verse) else ""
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
