package com.biblewordings.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray

/** Bible translations bundled in assets/bible/<code>/NN.json. */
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

class BibleRepository private constructor(private val context: Context) {

    val books: List<BookInfo> = run {
        val arr = JSONArray(context.assets.open("bible/books.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            BookInfo(o.getInt("n"), o.getString("en"), o.getString("ta"), o.getString("t") == "NT", o.getInt("ch"))
        }
    }

    fun book(n: Int) = books[n - 1]

    /** Every chapter of the Bible in order (1,189 pages for the swipe reader). */
    val pages: List<Pair<Int, Int>> = books.flatMap { b -> (1..b.chapters).map { b.n to it } }
    private val pageStart: IntArray = run {
        val a = IntArray(67); var acc = 0
        books.forEach { a[it.n] = acc; acc += it.chapters }
        a
    }
    fun pageOf(book: Int, chapter: Int): Int =
        pageStart[book.coerceIn(1, 66)] + (chapter.coerceIn(1, book(book.coerceIn(1, 66)).chapters) - 1)

    /** Small cache of recently opened books (a Tamil book can be ~700 KB of JSON). */
    private val cache = object : LinkedHashMap<String, List<List<String>>>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<List<String>>>) = size > 6
    }

    private fun loadBook(t: Translation, book: Int): List<List<String>> {
        val key = t.code + book
        synchronized(cache) { cache[key]?.let { return it } }
        val path = "bible/%s/%02d.json".format(t.code, book)
        val arr = JSONArray(context.assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() })
        val res = (0 until arr.length()).map { c ->
            val ch = arr.getJSONArray(c)
            (0 until ch.length()).map { ch.getString(it) }
        }
        synchronized(cache) { cache[key] = res }
        return res
    }

    suspend fun chapter(t: Translation, book: Int, chapter: Int): List<String> = withContext(Dispatchers.IO) {
        loadBook(t, book).getOrNull(chapter - 1) ?: emptyList()
    }

    suspend fun verse(t: Translation, book: Int, chapter: Int, verse: Int): String {
        val ch = chapter(t, book, chapter)
        // Some translations join a verse to the one before it (e.g. "5-6"); use that text then.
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

    companion object {
        @Volatile private var instance: BibleRepository? = null
        fun get(context: Context): BibleRepository = instance ?: synchronized(this) {
            instance ?: BibleRepository(context.applicationContext).also { instance = it }
        }
    }
}
