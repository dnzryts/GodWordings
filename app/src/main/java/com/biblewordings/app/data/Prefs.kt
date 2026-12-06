package com.biblewordings.app.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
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
)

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

    suspend fun saveProfile(p: Profile) = context.dataStore.edit {
        it[K.P_NAME] = p.name.trim()
        it[K.P_CHURCH] = p.church.trim()
        it[K.P_PASTOR] = p.pastor.trim()
        it[K.P_BAPTISM] = p.baptismDate.trim()
        it[K.P_LIFE_VERSE] = p.lifeVerse.trim()
    }
}
