package com.biblewordings.app.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit as dsEdit
import com.biblewordings.app.platform.AppFiles
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import okio.Path.Companion.toPath
import androidx.datastore.preferences.core.booleanPreferencesKey as bKey
import androidx.datastore.preferences.core.doublePreferencesKey as dKey
import androidx.datastore.preferences.core.floatPreferencesKey as fKey
import androidx.datastore.preferences.core.intPreferencesKey as iKey
import androidx.datastore.preferences.core.longPreferencesKey as lKey
import androidx.datastore.preferences.core.stringPreferencesKey as sKey
import androidx.datastore.preferences.core.stringSetPreferencesKey as ssKey

/** DataStore on phones: the same file the app has always used, so nothing is lost. */
actual fun createSettingsStore(): SettingsStore = DataStoreSettings

private object DataStoreSettings : SettingsStore {
    private val ds by lazy {
        PreferenceDataStoreFactory.createWithPath(produceFile = { (AppFiles.dir + "/datastore/settings.preferences_pb").toPath() })
    }

    override val data: Flow<Preferences> get() = ds.data.map { p -> Preferences(p.asMap().mapKeys { it.key.name }) }

    override suspend fun edit(block: suspend (MutablePreferences) -> Unit): Preferences {
        val out = ds.dsEdit { mp ->
            val m = MutablePreferences(mp.asMap().mapKeys { it.key.name }.toMutableMap())
            block(m)
            mp.clear()
            m.raw().forEach { (k, v) ->
                when (v) {
                    is String -> mp[sKey(k)] = v
                    is Boolean -> mp[bKey(k)] = v
                    is Int -> mp[iKey(k)] = v
                    is Long -> mp[lKey(k)] = v
                    is Float -> mp[fKey(k)] = v
                    is Double -> mp[dKey(k)] = v
                    is Set<*> -> mp[ssKey(k)] = v.map { it.toString() }.toSet()
                }
            }
        }
        return Preferences(out.asMap().mapKeys { it.key.name })
    }
}
