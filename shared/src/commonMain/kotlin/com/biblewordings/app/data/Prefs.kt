package com.biblewordings.app.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.biblewordings.app.platform.AppFiles
import okio.Path.Companion.toPath
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** One DataStore for the whole app; same file Android's preferencesDataStore("settings") used. */
private object Store {
    val dataStore: DataStore<Preferences> by lazy {
        PreferenceDataStoreFactory.createWithPath(produceFile = { (AppFiles.dir + "/datastore/settings.preferences_pb").toPath() })
    }
}

data class Settings(
    val lang: Lang = Lang.EN,
    val showBoth: Boolean = false,
    val dailyEnabled: Boolean = true,
    val dailyTime: String = "07:00",
    val prayerTimes: List<String> = emptyList(), // "HH:mm", sorted
    val favorites: Set<Int> = emptySet(),
    val profile: Profile = Profile(),
    val tamilBible: Translation = Translation.TA_UV,
    val chineseBible: Translation = Translation.ZH_CUVS,
    /** Language shown alongside the main one (verse cards, "show both"); null = automatic. */
    val secondLang: Lang? = null,
    val readBook: Int = 43,       // last read position (John 1 by default)
    val readChapter: Int = 1,
    val readerFontSp: Int = 18,
    val readerTheme: Int = 3,      // 0 paper, 1 sepia, 2 night, 3 auto (follows the phone's light/dark setting)
    val lockEnabled: Boolean = false,
    val avatar: String = "",
    val videoAlerts: Boolean = true,       // "" initials · "photo:<stamp>" · "emoji:<symbol>:<colour index>"
) {
    /** Bible translation for the current app language. */
    val bible: Translation get() = bibleFor(lang)

    /** The reader's chosen version for a language. */
    fun bibleFor(l: Lang): Translation = when (l) {
        Lang.EN -> Translation.KJV
        Lang.TA -> tamilBible
        Lang.ZH -> chineseBible
        Lang.ID -> Translation.ID_AYT
        Lang.VI -> Translation.VI_1934
    }

    /** Second language: the reader's choice, else English (or Tamil when the app is in English). */
    val second: Lang get() = secondLang?.takeIf { it != lang } ?: if (lang == Lang.EN) Lang.TA else Lang.EN
}

class Prefs {
    private val dataStore get() = Store.dataStore
    private object K {
        val LANG = stringPreferencesKey("lang")
        val SHOW_BOTH = booleanPreferencesKey("show_both")
        val DAILY_ON = booleanPreferencesKey("daily_on")
        val DAILY_TIME = stringPreferencesKey("daily_time")
        val PRAYER_TIMES = stringSetPreferencesKey("prayer_times")
        val FAVORITES = stringSetPreferencesKey("favorites")
        val P_NAME = stringPreferencesKey("p_name")
        val P_CHURCH = stringPreferencesKey("p_church")
        val P_PASTOR = stringPreferencesKey("p_pastor")
        val P_BAPTISM = stringPreferencesKey("p_baptism")
        val P_LIFE_VERSE = stringPreferencesKey("p_life_verse")
        val TA_BIBLE = stringPreferencesKey("ta_bible")
        val ZH_BIBLE = stringPreferencesKey("zh_bible")
        val SECOND_LANG = stringPreferencesKey("second_lang")
        val READ_POS = stringPreferencesKey("read_pos")
        val READER_FONT = intPreferencesKey("reader_font")
        // New key so everyone starts on "auto" (follow the phone); the old key had no auto option.
        val READER_THEME = intPreferencesKey("reader_theme_v2")
        val LOCK = booleanPreferencesKey("app_lock")
        val AVATAR = stringPreferencesKey("avatar")
        val VIDEO_ALERTS = booleanPreferencesKey("video_alerts")
    }

    val settings: Flow<Settings> = dataStore.data.map { p -> p.toSettings() }

    suspend fun current(): Settings = settings.first()

    private fun Preferences.toSettings() = Settings(
        lang = Lang.of(this[K.LANG]),
        showBoth = this[K.SHOW_BOTH] ?: false,
        dailyEnabled = this[K.DAILY_ON] ?: true,
        dailyTime = this[K.DAILY_TIME] ?: "07:00",
        prayerTimes = (this[K.PRAYER_TIMES] ?: emptySet()).sorted(),
        favorites = (this[K.FAVORITES] ?: emptySet()).mapNotNull { it.toIntOrNull() }.toSet(),
        profile = Profile(
            name = this[K.P_NAME] ?: "",
            church = this[K.P_CHURCH] ?: "",
            pastor = this[K.P_PASTOR] ?: "",
            baptismDate = this[K.P_BAPTISM] ?: "",
            lifeVerse = this[K.P_LIFE_VERSE] ?: "",
        ),
        tamilBible = Translation.fromCode(this[K.TA_BIBLE])?.takeIf { it.lang == Lang.TA } ?: Translation.TA_UV,
        chineseBible = Translation.fromCode(this[K.ZH_BIBLE])?.takeIf { it.lang == Lang.ZH } ?: Translation.ZH_CUVS,
        secondLang = this[K.SECOND_LANG]?.let { c -> Lang.entries.firstOrNull { it.code == c } },
        readBook = this[K.READ_POS]?.substringBefore(':')?.toIntOrNull()?.coerceIn(1, 66) ?: 43,
        readChapter = this[K.READ_POS]?.substringAfter(':')?.toIntOrNull()?.coerceAtLeast(1) ?: 1,
        readerFontSp = this[K.READER_FONT] ?: 18,
        readerTheme = this[K.READER_THEME] ?: 3,
        lockEnabled = this[K.LOCK] ?: false,
        avatar = this[K.AVATAR] ?: "",
        videoAlerts = this[K.VIDEO_ALERTS] ?: true,
    )

    suspend fun setLang(lang: Lang) = dataStore.edit { it[K.LANG] = lang.code }
    suspend fun setSecondLang(lang: Lang?) = dataStore.edit { if (lang == null) it.remove(K.SECOND_LANG) else it[K.SECOND_LANG] = lang.code }
    suspend fun setShowBoth(v: Boolean) = dataStore.edit { it[K.SHOW_BOTH] = v }
    suspend fun setDaily(enabled: Boolean, time: String) = dataStore.edit {
        it[K.DAILY_ON] = enabled; it[K.DAILY_TIME] = time
    }

    suspend fun addPrayerTime(time: String) = dataStore.edit {
        it[K.PRAYER_TIMES] = (it[K.PRAYER_TIMES] ?: emptySet()) + time
    }
    suspend fun removePrayerTime(time: String) = dataStore.edit {
        it[K.PRAYER_TIMES] = (it[K.PRAYER_TIMES] ?: emptySet()) - time
    }

    suspend fun toggleFavorite(id: Int) = dataStore.edit {
        val cur = it[K.FAVORITES] ?: emptySet()
        val s = id.toString()
        it[K.FAVORITES] = if (s in cur) cur - s else cur + s
    }

    suspend fun setTamilBible(t: Translation) = setBible(t)
    suspend fun setBible(t: Translation) = dataStore.edit {
        when (t.lang) {
            Lang.TA -> it[K.TA_BIBLE] = t.code
            Lang.ZH -> it[K.ZH_BIBLE] = t.code
            else -> {}
        }
    }
    suspend fun setReadPos(book: Int, chapter: Int) = dataStore.edit { it[K.READ_POS] = "$book:$chapter" }
    suspend fun setReaderFont(sp: Int) = dataStore.edit { it[K.READER_FONT] = sp.coerceIn(14, 30) }

    suspend fun setVideoAlerts(on: Boolean) = dataStore.edit { it[K.VIDEO_ALERTS] = on }
    suspend fun setAvatar(a: String) = dataStore.edit { it[K.AVATAR] = a }
    suspend fun setLock(on: Boolean) = dataStore.edit { it[K.LOCK] = on }
    suspend fun setReaderTheme(t: Int) = dataStore.edit { it[K.READER_THEME] = t.mod(4) }

    /** All settings as JSON, for backup (same shape as before: [{k, t, v}]). */
    suspend fun exportAll(): kotlinx.serialization.json.JsonArray = kotlinx.serialization.json.buildJsonArray {
        dataStore.data.first().asMap().forEach { (k, v) ->
            val o = when (v) {
                is String -> kotlinx.serialization.json.buildJsonObject { put("k", kotlinx.serialization.json.JsonPrimitive(k.name)); put("t", kotlinx.serialization.json.JsonPrimitive("s")); put("v", kotlinx.serialization.json.JsonPrimitive(v)) }
                is Boolean -> kotlinx.serialization.json.buildJsonObject { put("k", kotlinx.serialization.json.JsonPrimitive(k.name)); put("t", kotlinx.serialization.json.JsonPrimitive("b")); put("v", kotlinx.serialization.json.JsonPrimitive(v)) }
                is Int -> kotlinx.serialization.json.buildJsonObject { put("k", kotlinx.serialization.json.JsonPrimitive(k.name)); put("t", kotlinx.serialization.json.JsonPrimitive("i")); put("v", kotlinx.serialization.json.JsonPrimitive(v)) }
                is Set<*> -> kotlinx.serialization.json.buildJsonObject {
                    put("k", kotlinx.serialization.json.JsonPrimitive(k.name)); put("t", kotlinx.serialization.json.JsonPrimitive("ss"))
                    put("v", kotlinx.serialization.json.JsonArray(v.map { kotlinx.serialization.json.JsonPrimitive(it.toString()) }))
                }
                else -> null
            }
            if (o != null) add(o)
        }
    }

    /** Replaces all settings with a backup made by [exportAll]. */
    suspend fun importAll(arr: kotlinx.serialization.json.JsonArray) = dataStore.edit { p ->
        p.clear()
        arr.forEach { el ->
            val o = el as? kotlinx.serialization.json.JsonObject ?: return@forEach
            val name = o.s("k")
            val v = o["v"] ?: return@forEach
            when (o.s("t")) {
                "s" -> p[stringPreferencesKey(name)] = (v as kotlinx.serialization.json.JsonPrimitive).content
                "b" -> p[booleanPreferencesKey(name)] = (v as kotlinx.serialization.json.JsonPrimitive).content.toBoolean()
                "i" -> p[intPreferencesKey(name)] = (v as kotlinx.serialization.json.JsonPrimitive).content.toInt()
                "ss" -> p[stringSetPreferencesKey(name)] = (v as kotlinx.serialization.json.JsonArray).map { (it as kotlinx.serialization.json.JsonPrimitive).content }.toSet()
            }
        }
    }

    suspend fun saveProfile(p: Profile) = dataStore.edit {
        it[K.P_NAME] = p.name.trim()
        it[K.P_CHURCH] = p.church.trim()
        it[K.P_PASTOR] = p.pastor.trim()
        it[K.P_BAPTISM] = p.baptismDate.trim()
        it[K.P_LIFE_VERSE] = p.lifeVerse.trim()
    }
}
