package com.biblewordings.app.data

import android.content.Context
import org.json.JSONArray

data class Story(
    val id: Int,
    val image: String,          // assets/stories/img/<image>
    val newTestament: Boolean,
    val book: Int,
    val chapters: String,       // e.g. "6-9"
    val keyBook: Int, val keyChapter: Int, val keyVerse: Int,
    val titleEn: String, val titleTa: String,
    val peopleEn: String, val peopleTa: String,
    val storyEn: String, val storyTa: String,
    val lessonEn: String, val lessonTa: String,
) {
    fun title(l: Lang) = if (l == Lang.TA) titleTa else titleEn
    fun people(l: Lang) = if (l == Lang.TA) peopleTa else peopleEn
    fun story(l: Lang) = if (l == Lang.TA) storyTa else storyEn
    fun lesson(l: Lang) = if (l == Lang.TA) lessonTa else lessonEn
    val firstChapter: Int get() = chapters.takeWhile { it.isDigit() }.toIntOrNull() ?: 1
}

class StoryRepository private constructor(context: Context) {
    val stories: List<Story> = run {
        val arr = JSONArray(context.assets.open("stories/stories.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val key = o.getJSONArray("key")
            Story(
                id = o.getInt("id"), image = o.getString("img"), newTestament = o.getString("t") == "NT",
                book = o.getInt("book"), chapters = o.getString("chapters"),
                keyBook = key.getInt(0), keyChapter = key.getInt(1), keyVerse = key.getInt(2),
                titleEn = o.getString("title_en"), titleTa = o.getString("title_ta"),
                peopleEn = o.getString("people_en"), peopleTa = o.getString("people_ta"),
                storyEn = o.getString("story_en"), storyTa = o.getString("story_ta"),
                lessonEn = o.getString("lesson_en"), lessonTa = o.getString("lesson_ta"),
            )
        }
    }

    fun byId(id: Int) = stories.firstOrNull { it.id == id }

    companion object {
        @Volatile private var instance: StoryRepository? = null
        fun get(context: Context): StoryRepository = instance ?: synchronized(this) {
            instance ?: StoryRepository(context.applicationContext).also { instance = it }
        }
    }
}
