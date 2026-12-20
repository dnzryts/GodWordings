package com.biblewordings.app.data

import kotlinx.coroutines.flow.Flow

/**
 * A small key–value settings store. Phones keep it in DataStore (the same file as before);
 * the web app keeps it in the browser's local storage.
 */
class PKey<T>(val name: String) {
    override fun equals(other: Any?) = other is PKey<*> && other.name == name
    override fun hashCode() = name.hashCode()
}

fun stringPreferencesKey(name: String) = PKey<String>(name)
fun booleanPreferencesKey(name: String) = PKey<Boolean>(name)
fun intPreferencesKey(name: String) = PKey<Int>(name)
fun stringSetPreferencesKey(name: String) = PKey<Set<String>>(name)

open class Preferences(internal open val values: Map<String, Any>) {
    @Suppress("UNCHECKED_CAST")
    operator fun <T> get(key: PKey<T>): T? = values[key.name] as? T
    fun asMap(): Map<PKey<*>, Any> = values.mapKeys { PKey<Any>(it.key) }
    fun raw(): Map<String, Any> = values
}

class MutablePreferences(override val values: MutableMap<String, Any>) : Preferences(values) {
    operator fun <T : Any> set(key: PKey<T>, value: T) { values[key.name] = value }
    fun remove(key: PKey<*>) { values.remove(key.name) }
    fun clear() = values.clear()
}

interface SettingsStore {
    val data: Flow<Preferences>
    suspend fun edit(block: suspend (MutablePreferences) -> Unit): Preferences
}

expect fun createSettingsStore(): SettingsStore
