package com.biblewordings.app.data

import android.content.Context
import org.json.JSONObject
import java.time.LocalDate

class VerseRepository private constructor(
    val topics: Map<String, Topic>,
    val verses: List<Verse>,
) {
    fun topicOf(v: Verse): Topic = topics.getValue(v.topic)

    fun byId(id: Int): Verse? = verses.firstOrNull { it.id == id }

    /** Same verse for everyone on a given date; cycles through the list. */
    fun verseFor(date: LocalDate = LocalDate.now()): Verse =
        verses[(date.dayOfYear - 1) % verses.size]

    companion object {
        @Volatile private var instance: VerseRepository? = null

        fun get(context: Context): VerseRepository = instance ?: synchronized(this) {
            instance ?: load(context.applicationContext).also { instance = it }
        }

        private fun load(context: Context): VerseRepository {
            val json = context.assets.open("verses.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
            val root = JSONObject(json)
            val t = root.getJSONObject("topics")
            val topics = t.keys().asSequence().associateWith { key ->
                val o = t.getJSONObject(key)
                Topic(
                    key = key,
                    en = o.getString("en"),
                    ta = o.getString("ta"),
                    scene = Scene.valueOf(o.getString("scene")),
                    thoughtEn = o.getString("thought_en"),
                    thoughtTa = o.getString("thought_ta"),
                )
            }
            val arr = root.getJSONArray("verses")
            val verses = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Verse(
                    id = o.getInt("id"),
                    topic = o.getString("topic"),
                    refEn = o.getString("ref_en"),
                    refTa = o.getString("ref_ta"),
                    en = o.getString("en"),
                    ta = o.getString("ta"),
                )
            }
            return VerseRepository(topics, verses)
        }
    }
}
