package com.biblewordings.app.data

import com.biblewordings.app.platform.Time
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** The curated 31-verse collection with topics and daily thoughts (verses.json). */
object VerseRepository {
    var topics: Map<String, Topic> = emptyMap(); private set
    var verses: List<Verse> = emptyList(); private set

    suspend fun load() {
        if (verses.isNotEmpty()) return
        val root = AppJson.parseToJsonElement(resText("verses.json")).jsonObject
        val t = root["topics"]!!.jsonObject
        topics = t.mapValues { (key, el) ->
            val o = el.jsonObject
            Topic(key, o.byLang(""), Scene.valueOf(o.s("scene")), o.byLang("thought_"))
        }
        verses = root["verses"]!!.jsonArray.map { el ->
            val o = el.jsonObject
            // "en"/"ta" hold the original texts; other languages use "text_<code>" so "id" (Indonesian) can't clash with the verse id.
            val texts = Lang.entries.mapNotNull { l ->
                val key = if (l == Lang.EN || l == Lang.TA) l.code else "text_" + l.code
                o.s(key).takeIf { it.isNotBlank() }?.let { l to it }
            }.toMap()
            Verse(o["id"]!!.jsonPrimitive.int, o.s("topic"), o.byLang("ref_"), texts)
        }
    }

    fun topicOf(v: Verse): Topic = topics[v.topic] ?: topics.values.first()
    fun byId(id: Int): Verse? = verses.firstOrNull { it.id == id }
    fun verseFor(date: LocalDate = Time.today()): Verse = verses[(date.dayOfYear - 1) % verses.size]
}

internal fun JsonObject.s(key: String): String = this[key]?.jsonPrimitive?.content ?: ""

/** Reads "<prefix>en", "<prefix>ta", "<prefix>zh"… into a map, skipping missing or blank ones. */
internal fun JsonObject.byLang(prefix: String): Map<Lang, String> =
    Lang.entries.mapNotNull { l -> s(prefix + l.code).takeIf { it.isNotBlank() }?.let { l to it } }.toMap()

/** Same for "<base>_en", "<base>_ta"… */
internal fun JsonObject.byLangSuffix(base: String): Map<Lang, String> = byLang(base + "_")
