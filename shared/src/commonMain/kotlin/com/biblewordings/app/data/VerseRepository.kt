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
            Topic(key, o.s("en"), o.s("ta"), Scene.valueOf(o.s("scene")), o.s("thought_en"), o.s("thought_ta"))
        }
        verses = root["verses"]!!.jsonArray.map { el ->
            val o = el.jsonObject
            Verse(o["id"]!!.jsonPrimitive.int, o.s("topic"), o.s("ref_en"), o.s("ref_ta"), o.s("en"), o.s("ta"))
        }
    }

    fun topicOf(v: Verse): Topic = topics[v.topic] ?: topics.values.first()
    fun byId(id: Int): Verse? = verses.firstOrNull { it.id == id }
    fun verseFor(date: LocalDate = Time.today()): Verse = verses[(date.dayOfYear - 1) % verses.size]
}

internal fun JsonObject.s(key: String): String = this[key]?.jsonPrimitive?.content ?: ""
