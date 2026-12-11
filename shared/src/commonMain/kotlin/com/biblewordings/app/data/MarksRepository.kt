package com.biblewordings.app.data

import com.biblewordings.app.platform.AppFiles
import com.biblewordings.app.platform.Time
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer

/** A verse the reader has highlighted, bookmarked or written a note on. */
data class Mark(
    val book: Int, val chapter: Int, val verse: Int,
    val color: Int = 0,          // 0 none, 1 yellow, 2 green, 3 blue, 4 pink
    val bookmark: Boolean = false,
    val note: String = "",
    val updated: Long = 0,
) {
    val key: String get() = keyOf(book, chapter, verse)
    val isEmpty: Boolean get() = color == 0 && !bookmark && note.isBlank()

    companion object {
        fun keyOf(b: Int, c: Int, v: Int) = "$b:$c:$v"
    }
}

@Serializable
private data class MarkDto(
    val b: Int, val c: Int, val v: Int, val color: Int = 0,
    @SerialName("bm") val bookmark: Boolean = false, val note: String = "", val t: Long = 0,
)

object MarksRepository {
    const val FILE = "marks.json"
    private val _marks = MutableStateFlow<Map<String, Mark>>(emptyMap())
    private var loaded = false
    val marks: StateFlow<Map<String, Mark>> get() { ensure(); return _marks }

    private fun ensure() { if (!loaded) { loaded = true; _marks.value = read() } }

    fun get(b: Int, c: Int, v: Int): Mark { ensure(); return _marks.value[Mark.keyOf(b, c, v)] ?: Mark(b, c, v) }

    suspend fun update(b: Int, c: Int, v: Int, change: (Mark) -> Mark) {
        val next = change(get(b, c, v)).copy(updated = Time.nowMillis())
        val map = if (next.isEmpty) _marks.value - next.key else _marks.value + (next.key to next)
        _marks.value = map
        val dto = map.values.map { MarkDto(it.book, it.chapter, it.verse, it.color, it.bookmark, it.note, it.updated) }
        AppFiles.write(FILE, AppJson.encodeToString(ListSerializer(MarkDto.serializer()), dto))
    }

    fun reload() { loaded = true; _marks.value = read() }

    private fun read(): Map<String, Mark> = runCatching {
        AppJson.decodeFromString(ListSerializer(MarkDto.serializer()), AppFiles.read(FILE) ?: return emptyMap())
            .map { Mark(it.b, it.c, it.v, it.color, it.bookmark, it.note, it.t) }.associateBy { it.key }
    }.getOrDefault(emptyMap())
}
