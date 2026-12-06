package com.biblewordings.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Stores sermon notes and prayer requests as a small JSON file in private app storage. */
class NotesRepository private constructor(private val file: File) {

    private val _notes = MutableStateFlow(read())
    val notes: StateFlow<List<Note>> = _notes

    suspend fun upsert(note: Note) = update { list ->
        if (list.any { it.id == note.id }) list.map { if (it.id == note.id) note else it } else listOf(note) + list
    }

    suspend fun delete(id: Long) = update { list -> list.filterNot { it.id == id } }

    private suspend fun update(f: (List<Note>) -> List<Note>) {
        val next = f(_notes.value).sortedByDescending { it.date + "_" + it.id }
        _notes.value = next
        withContext(Dispatchers.IO) { write(next) }
    }

    fun reload() { _notes.value = read() }

    private fun read(): List<Note> {
        if (!file.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(file.readText(Charsets.UTF_8))
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Note(
                    id = o.getLong("id"),
                    type = NoteType.valueOf(o.optString("type", "SERMON")),
                    date = o.optString("date"),
                    title = o.optString("title"),
                    preacher = o.optString("preacher"),
                    church = o.optString("church"),
                    scripture = o.optString("scripture"),
                    body = o.optString("body"),
                    answered = o.optBoolean("answered"),
                )
            }.sortedByDescending { it.date + "_" + it.id }
        }.getOrDefault(emptyList())
    }

    private fun write(list: List<Note>) {
        val arr = JSONArray()
        list.forEach { n ->
            arr.put(JSONObject().apply {
                put("id", n.id); put("type", n.type.name); put("date", n.date)
                put("title", n.title); put("preacher", n.preacher); put("church", n.church)
                put("scripture", n.scripture); put("body", n.body); put("answered", n.answered)
            })
        }
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(arr.toString(), Charsets.UTF_8)
        tmp.renameTo(file)
    }

    companion object {
        const val FILE = "notes.json"
        @Volatile private var instance: NotesRepository? = null
        fun get(context: Context): NotesRepository = instance ?: synchronized(this) {
            instance ?: NotesRepository(File(context.applicationContext.filesDir, FILE)).also { instance = it }
        }
    }
}
