package com.biblewordings.app.data

import com.biblewordings.app.platform.AppFiles
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.builtins.ListSerializer

/** Sermon notes and prayer requests, stored as notes.json in app storage. */
object NotesRepository {
    const val FILE = "notes.json"
    private val _notes = MutableStateFlow<List<Note>>(emptyList())
    val notes: StateFlow<List<Note>> get() { ensure(); return _notes }
    private var loaded = false

    private fun ensure() { if (!loaded) { loaded = true; _notes.value = read() } }

    suspend fun upsert(note: Note) = update { list ->
        if (list.any { it.id == note.id }) list.map { if (it.id == note.id) note else it } else listOf(note) + list
    }

    suspend fun delete(id: Long) = update { list -> list.filterNot { it.id == id } }

    private fun update(f: (List<Note>) -> List<Note>) {
        ensure()
        val next = f(_notes.value).sortedByDescending { it.date + "_" + it.id }
        _notes.value = next
        AppFiles.write(FILE, AppJson.encodeToString(ListSerializer(Note.serializer()), next))
    }

    fun reload() { loaded = true; _notes.value = read() }

    private fun read(): List<Note> = runCatching {
        AppJson.decodeFromString(ListSerializer(Note.serializer()), AppFiles.read(FILE) ?: return emptyList())
            .sortedByDescending { it.date + "_" + it.id }
    }.getOrDefault(emptyList())
}
