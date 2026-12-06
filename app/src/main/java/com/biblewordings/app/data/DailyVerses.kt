package com.biblewordings.app.data

import android.content.Context
import org.json.JSONArray
import java.time.LocalDate

/** One verse (or a short passage) per day of the year: 366 references, text taken from the bundled Bibles. */
data class DailyRef(val book: Int, val chapter: Int, val v1: Int, val v2: Int, val topic: String) {
    val id: Int get() = book * 1_000_000 + chapter * 1_000 + v1
}

class DailyVerses private constructor(context: Context) {
    val refs: List<DailyRef> = run {
        val arr = JSONArray(context.assets.open("daily_verses.json").bufferedReader().use { it.readText() })
        (0 until arr.length()).map { i ->
            val a = arr.getJSONArray(i)
            DailyRef(a.getInt(0), a.getInt(1), a.getInt(2), a.getInt(3), a.getString(4))
        }
    }

    fun refFor(date: LocalDate = LocalDate.now()): DailyRef = refs[(date.dayOfYear - 1) % refs.size]

    companion object {
        @Volatile private var instance: DailyVerses? = null
        fun get(context: Context): DailyVerses = instance ?: synchronized(this) {
            instance ?: DailyVerses(context.applicationContext).also { instance = it }
        }

        /** Today's verse as a [Verse] (English KJV + chosen Tamil version). */
        suspend fun verse(context: Context, tamil: Translation, date: LocalDate = LocalDate.now()): Verse {
            val bible = BibleRepository.get(context)
            val r = get(context).refFor(date)
            val ta = bible.passage(tamil, r).ifBlank { bible.passage(Translation.TA_UV, r) }
            return Verse(
                id = r.id, topic = r.topic,
                refEn = bible.refLabel(r, Lang.EN), refTa = bible.refLabel(r, Lang.TA),
                en = bible.passage(Translation.KJV, r), ta = ta,
            )
        }
    }
}

suspend fun BibleRepository.passage(t: Translation, r: DailyRef): String {
    val ch = chapter(t, r.book, r.chapter)
    return (r.v1..r.v2).mapNotNull { ch.getOrNull(it - 1)?.takeIf { s -> s.isNotBlank() } }.joinToString(" ")
}

fun BibleRepository.refLabel(r: DailyRef, lang: Lang): String =
    book(r.book).name(lang) + " ${r.chapter}:${r.v1}" + if (r.v2 > r.v1) "-${r.v2}" else ""
