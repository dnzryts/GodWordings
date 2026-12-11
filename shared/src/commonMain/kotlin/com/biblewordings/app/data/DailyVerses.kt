package com.biblewordings.app.data

import com.biblewordings.app.platform.Time
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive

/** One verse (or a short passage) per day of the year: 366 references, text taken from the bundled Bibles. */
data class DailyRef(val book: Int, val chapter: Int, val v1: Int, val v2: Int, val topic: String) {
    val id: Int get() = book * 1_000_000 + chapter * 1_000 + v1
}

object DailyVerses {
    var refs: List<DailyRef> = emptyList(); private set

    suspend fun load() {
        if (refs.isNotEmpty()) return
        refs = AppJson.parseToJsonElement(resText("daily_verses.json")).jsonArray.map { el ->
            val a = el.jsonArray
            DailyRef(a[0].jsonPrimitive.int, a[1].jsonPrimitive.int, a[2].jsonPrimitive.int, a[3].jsonPrimitive.int, a[4].jsonPrimitive.content)
        }
    }

    fun refFor(date: LocalDate = Time.today()): DailyRef = refs[(date.dayOfYear - 1) % refs.size]

    /** The day's verse as a [Verse], in the reader's language and their second language. */
    suspend fun verse(s: Settings, date: LocalDate = Time.today()): Verse {
        AppData.load()
        val r = refFor(date)
        val langs = listOf(s.lang, s.second).distinct()
        return Verse(
            id = r.id, topic = r.topic,
            refs = Lang.entries.associateWith { BibleRepository.refLabel(r, it) },
            texts = langs.associateWith { l ->
                var t: Translation? = s.bibleFor(l)
                var text = ""
                while (t != null && text.isBlank()) { text = BibleRepository.passage(t, r); t = BibleRepository.fallbackOf(t) }
                text
            },
        )
    }
}

suspend fun BibleRepository.passage(t: Translation, r: DailyRef): String {
    val ch = chapter(t, r.book, r.chapter)
    return (r.v1..r.v2).mapNotNull { ch.getOrNull(it - 1)?.takeIf { s -> s.isNotBlank() } }.joinToString(" ")
}

fun BibleRepository.refLabel(r: DailyRef, lang: Lang): String =
    book(r.book).name(lang) + " ${r.chapter}:${r.v1}" + if (r.v2 > r.v1) "-${r.v2}" else ""
