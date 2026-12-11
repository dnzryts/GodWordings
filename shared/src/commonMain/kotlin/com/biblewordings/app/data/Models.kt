package com.biblewordings.app.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** App languages. [label] is the language's own name, [short] fits a small button. */
enum class Lang(val code: String, val label: String, val short: String) {
    EN("en", "English", "EN"),
    TA("ta", "தமிழ்", "த"),
    ZH("zh", "中文", "中"),
    ID("id", "Bahasa Indonesia", "ID"),
    VI("vi", "Tiếng Việt", "VI");

    companion object {
        fun of(code: String?): Lang = entries.firstOrNull { it.code == code } ?: EN
    }
}

/**
 * Translations for Chinese, Indonesian and Vietnamese, keyed by the English text
 * (files/i18n/<code>.json). English and Tamil stay inline in the code.
 */
object I18n {
    private var maps: Map<Lang, Map<String, String>> = emptyMap()

    suspend fun load() {
        if (maps.isNotEmpty()) return
        maps = listOf(Lang.ZH, Lang.ID, Lang.VI).associateWith { l ->
            runCatching {
                AppJson.parseToJsonElement(resText("i18n/${l.code}.json")).jsonObject
                    .mapValues { it.value.jsonPrimitive.content }
            }.getOrDefault(emptyMap())
        }
    }

    fun t(l: Lang, en: String): String = maps[l]?.get(en) ?: en
}

/** The text for [l]: English, Tamil, or the translation of the English text. */
fun pick(l: Lang, en: String, ta: String): String = when (l) {
    Lang.EN -> en
    Lang.TA -> ta
    else -> I18n.t(l, en)
}

enum class Scene { SUNRISE, MOUNTAINS, SEA, NIGHT, MEADOW }

data class Topic(
    val key: String,
    val names: Map<Lang, String>,
    val scene: Scene,
    val thoughts: Map<Lang, String>,
) {
    fun name(lang: Lang) = names[lang] ?: names[Lang.EN] ?: key
    fun thought(lang: Lang) = thoughts[lang] ?: thoughts[Lang.EN] ?: ""
}

/** A verse or short passage with its text in one or more languages. */
data class Verse(
    val id: Int,
    val topic: String,
    val refs: Map<Lang, String>,
    val texts: Map<Lang, String>,
) {
    fun text(lang: Lang) = texts[lang]?.takeIf { it.isNotBlank() } ?: texts[Lang.EN] ?: ""
    fun ref(lang: Lang) = refs[lang] ?: refs[Lang.EN] ?: ""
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

/** Fills {0}, {1}… in a translated template. */
fun fmt(template: String, vararg args: Any): String {
    var out = template
    args.forEachIndexed { i, a -> out = out.replace("{$i}", a.toString()) }
    return out
}
