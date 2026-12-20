package com.biblewordings.app.data

import com.biblewordings.app.platform.lsGet
import com.biblewordings.app.platform.lsSet
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Settings in the browser's local storage, as JSON with a type tag per value. */
actual fun createSettingsStore(): SettingsStore = WebSettings

private object WebSettings : SettingsStore {
    private const val KEY = "bw-settings"
    private val lock = Mutex()
    private val state = MutableStateFlow(Preferences(load()))
    override val data: Flow<Preferences> get() = state

    private fun load(): Map<String, Any> = runCatching {
        val o = AppJson.parseToJsonElement(lsGet(KEY) ?: return emptyMap()) as JsonObject
        o.mapNotNull { (k, v) ->
            val e = v as? JsonObject ?: return@mapNotNull null
            val raw = e["v"] ?: return@mapNotNull null
            val value: Any? = when ((e["t"] as? JsonPrimitive)?.content) {
                "s" -> raw.jsonPrimitive.content
                "b" -> raw.jsonPrimitive.booleanOrNull
                "i" -> raw.jsonPrimitive.content.toIntOrNull()
                "l" -> raw.jsonPrimitive.content.toLongOrNull()
                "f" -> raw.jsonPrimitive.content.toFloatOrNull()
                "d" -> raw.jsonPrimitive.content.toDoubleOrNull()
                "ss" -> (raw as? JsonArray)?.map { it.jsonPrimitive.content }?.toSet()
                else -> null
            }
            value?.let { k to it }
        }.toMap()
    }.getOrDefault(emptyMap())

    private fun save(m: Map<String, Any>) {
        val o = buildJsonObject {
            m.forEach { (k, v) ->
                val (t, j) = when (v) {
                    is String -> "s" to JsonPrimitive(v)
                    is Boolean -> "b" to JsonPrimitive(v)
                    is Int -> "i" to JsonPrimitive(v)
                    is Long -> "l" to JsonPrimitive(v)
                    is Float -> "f" to JsonPrimitive(v)
                    is Double -> "d" to JsonPrimitive(v)
                    is Set<*> -> "ss" to JsonArray(v.map { JsonPrimitive(it.toString()) })
                    else -> return@forEach
                }
                put(k, buildJsonObject { put("t", JsonPrimitive(t)); put("v", j) })
            }
        }
        lsSet(KEY, o.toString())
    }

    override suspend fun edit(block: suspend (MutablePreferences) -> Unit): Preferences = lock.withLock {
        val m = MutablePreferences(state.value.raw().toMutableMap())
        block(m)
        val out = Preferences(m.raw().toMap())
        save(out.raw())
        state.value = out
        out
    }
}
