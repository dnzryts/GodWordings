package com.biblewordings.app.data

import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class Story(
    val id: Int,
    val image: String,          // files/stories/img/<image>
    val newTestament: Boolean,
    val book: Int,
    val chapters: String,       // e.g. "6-9"
    val keyBook: Int, val keyChapter: Int, val keyVerse: Int,
    val titleEn: String, val titleTa: String,
    val peopleEn: String, val peopleTa: String,
    val storyEn: String, val storyTa: String,
    val lessonEn: String, val lessonTa: String,
    /** Other languages: "title_zh", "story_vi", … */
    val more: Map<String, String> = emptyMap(),
) {
    private fun of(field: String, l: Lang, en: String, ta: String) = when (l) {
        Lang.EN -> en
        Lang.TA -> ta
        else -> more["${field}_${l.code}"]?.takeIf { it.isNotBlank() } ?: en
    }
    fun title(l: Lang) = of("title", l, titleEn, titleTa)
    fun people(l: Lang) = of("people", l, peopleEn, peopleTa)
    fun story(l: Lang) = of("story", l, storyEn, storyTa)
    fun lesson(l: Lang) = of("lesson", l, lessonEn, lessonTa)
    val firstChapter: Int get() = chapters.takeWhile { it.isDigit() }.toIntOrNull() ?: 1
}

object StoryRepository {
    var stories: List<Story> = emptyList(); private set

    suspend fun load() {
        if (stories.isNotEmpty()) return
        stories = AppJson.parseToJsonElement(resText("stories/stories.json")).jsonArray.map { el ->
            val o = el.jsonObject
            val key = o["key"]!!.jsonArray
            Story(
                id = o["id"]!!.jsonPrimitive.int, image = o.s("img"), newTestament = o.s("t") == "NT",
                book = o["book"]!!.jsonPrimitive.int, chapters = o.s("chapters"),
                keyBook = key[0].jsonPrimitive.int, keyChapter = key[1].jsonPrimitive.int, keyVerse = key[2].jsonPrimitive.int,
                titleEn = o.s("title_en"), titleTa = o.s("title_ta"),
                peopleEn = o.s("people_en"), peopleTa = o.s("people_ta"),
                storyEn = o.s("story_en"), storyTa = o.s("story_ta"),
                lessonEn = o.s("lesson_en"), lessonTa = o.s("lesson_ta"),
                more = listOf("title", "people", "story", "lesson").flatMap { f ->
                    listOf("zh", "id", "vi").map { c -> "${f}_$c" to o.s("${f}_$c") }
                }.toMap(),
            )
        }
    }

    fun byId(id: Int) = stories.firstOrNull { it.id == id }
}
