package com.biblewordings.app.data

import kotlinx.serialization.Serializable

enum class Lang { EN, TA }

enum class Scene { SUNRISE, MOUNTAINS, SEA, NIGHT, MEADOW }

data class Topic(
    val key: String,
    val en: String,
    val ta: String,
    val scene: Scene,
    val thoughtEn: String,
    val thoughtTa: String,
) {
    fun name(lang: Lang) = if (lang == Lang.TA) ta else en
    fun thought(lang: Lang) = if (lang == Lang.TA) thoughtTa else thoughtEn
}

data class Verse(
    val id: Int,
    val topic: String,
    val refEn: String,
    val refTa: String,
    val en: String,
    val ta: String,
) {
    fun text(lang: Lang) = if (lang == Lang.TA) ta else en
    fun ref(lang: Lang) = if (lang == Lang.TA) refTa else refEn
}

data class Profile(
    val name: String = "",
    val church: String = "",
    val pastor: String = "",
    val baptismDate: String = "",
    val lifeVerse: String = "",
)

@Serializable
enum class NoteType { SERMON, PRAYER_REQUEST }

/** A sermon / message heard from a pastor or father, or a prayer request. */
@Serializable
data class Note(
    val id: Long,
    val type: NoteType = NoteType.SERMON,
    val date: String = "",     // yyyy-MM-dd
    val title: String = "",
    val preacher: String = "", // pastor / father name (sermons)
    val church: String = "",
    val scripture: String = "",
    val body: String = "",     // key points / details
    val answered: Boolean = false, // prayer requests
)
