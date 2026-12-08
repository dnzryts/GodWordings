package com.biblewordings.app.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "settings")

data class Settings(
    val lang: Lang = Lang.EN,
    val showBoth: Boolean = false,
    val dailyEnabled: Boolean = true,
    val dailyTime: String = "07:00",
    val prayerTimes: List<String> = emptyList(), // "HH:mm", sorted
    val favorites: Set<Int> = emptySet(),
    val profile: Profile = Profile(),
    val tamilBible: Translation = Translation.TA_UV,
    val readBook: Int = 43,       // last read position (John 1 by default)
    val readChapter: Int = 1,
    val readerFontSp: Int = 18,
    val readerTheme: Int = 0,      // 0 paper, 1 sepia, 2 night
    val lockEnabled: Boolean = false,
    val avatar: String = "",
    val videoAlerts: Boolean = true,       // "" initials · "photo:<stamp>" · "emoji:<symbol>:<colour index>"
) {
    /** Bible translation for the current app language. */
    val bible: Translation get() = if (lang == Lang.TA) tamilBible else Translation.KJV
}

class Prefs(private val context: Context) {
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
        val READ_POS = stringPreferencesKey("read_pos")
        val READER_FONT = intPreferencesKey("reader_font")
        val READER_THEME = intPreferencesKey("reader_theme")
        val LOCK = booleanPreferencesKey("app_lock")
        val AVATAR = stringPreferencesKey("avatar")
        val VIDEO_ALERTS = booleanPreferencesKey("video_alerts")
    }

    val settings: Flow<Settings> = context.dataStore.data.map { p -> p.toSettings() }

    suspend fun current(): Settings = settings.first()

    private fun Preferences.toSettings() = Settings(
        lang = if (this[K.LANG] == "ta") Lang.TA else Lang.EN,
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
        readBook = this[K.READ_POS]?.substringBefore(':')?.toIntOrNull()?.coerceIn(1, 66) ?: 43,
        readChapter = this[K.READ_POS]?.substringAfter(':')?.toIntOrNull()?.coerceAtLeast(1) ?: 1,
        readerFontSp = this[K.READER_FONT] ?: 18,
        readerTheme = this[K.READER_THEME] ?: 0,
        lockEnabled = this[K.LOCK] ?: false,
        avatar = this[K.AVATAR] ?: "",
        videoAlerts = this[K.VIDEO_ALERTS] ?: true,
    )

    suspend fun setLang(lang: Lang) = context.dataStore.edit { it[K.LANG] = if (lang == Lang.TA) "ta" else "en" }
    suspend fun setShowBoth(v: Boolean) = context.dataStore.edit { it[K.SHOW_BOTH] = v }
    suspend fun setDaily(enabled: Boolean, time: String) = context.dataStore.edit {
        it[K.DAILY_ON] = enabled; it[K.DAILY_TIME] = time
    }

    suspend fun addPrayerTime(time: String) = context.dataStore.edit {
        it[K.PRAYER_TIMES] = (it[K.PRAYER_TIMES] ?: emptySet()) + time
    }
    suspend fun removePrayerTime(time: String) = context.dataStore.edit {
        it[K.PRAYER_TIMES] = (it[K.PRAYER_TIMES] ?: emptySet()) - time
    }

    suspend fun toggleFavorite(id: Int) = context.dataStore.edit {
        val cur = it[K.FAVORITES] ?: emptySet()
        val s = id.toString()
        it[K.FAVORITES] = if (s in cur) cur - s else cur + s
    }

    suspend fun setTamilBible(t: Translation) = context.dataStore.edit { it[K.TA_BIBLE] = t.code }
    suspend fun setReadPos(book: Int, chapter: Int) = context.dataStore.edit { it[K.READ_POS] = "$book:$chapter" }
    suspend fun setReaderFont(sp: Int) = context.dataStore.edit { it[K.READER_FONT] = sp.coerceIn(14, 30) }

    suspend fun setVideoAlerts(on: Boolean) = context.dataStore.edit { it[K.VIDEO_ALERTS] = on }
    suspend fun setAvatar(a: String) = context.dataStore.edit { it[K.AVATAR] = a }
    suspend fun setLock(on: Boolean) = context.dataStore.edit { it[K.LOCK] = on }
    suspend fun setReaderTheme(t: Int) = context.dataStore.edit { it[K.READER_THEME] = t.mod(3) }

    /** All settings as JSON, for backup. */
    suspend fun exportAll(): org.json.JSONArray {
        val arr = org.json.JSONArray()
        context.dataStore.data.first().asMap().forEach { (k, v) ->
            val o = org.json.JSONObject().put("k", k.name)
            when (v) {
                is String -> o.put("t", "s").put("v", v)
                is Boolean -> o.put("t", "b").put("v", v)
                is Int -> o.put("t", "i").put("v", v)
                is Set<*> -> o.put("t", "ss").put("v", org.json.JSONArray(v.map { it.toString() }))
                else -> return@forEach
            }
            arr.put(o)
        }
        return arr
    }

    /** Replaces all settings with a backup made by [exportAll]. */
    suspend fun importAll(arr: org.json.JSONArray) = context.dataStore.edit { p ->
        p.clear()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val name = o.getString("k")
            when (o.getString("t")) {
                "s" -> p[stringPreferencesKey(name)] = o.getString("v")
                "b" -> p[booleanPreferencesKey(name)] = o.getBoolean("v")
                "i" -> p[intPreferencesKey(name)] = o.getInt("v")
                "ss" -> {
                    val a = o.getJSONArray("v")
                    p[stringSetPreferencesKey(name)] = (0 until a.length()).map { a.getString(it) }.toSet()
                }
            }
        }
    }

    suspend fun saveProfile(p: Profile) = context.dataStore.edit {
        it[K.P_NAME] = p.name.trim()
        it[K.P_CHURCH] = p.church.trim()
        it[K.P_PASTOR] = p.pastor.trim()
        it[K.P_BAPTISM] = p.baptismDate.trim()
        it[K.P_LIFE_VERSE] = p.lifeVerse.trim()
    }
}
