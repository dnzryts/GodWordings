package com.biblewordings.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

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

class MarksRepository private constructor(private val file: File) {
    private val _marks = MutableStateFlow(read())
    val marks: StateFlow<Map<String, Mark>> = _marks

    fun get(b: Int, c: Int, v: Int): Mark = _marks.value[Mark.keyOf(b, c, v)] ?: Mark(b, c, v)

    suspend fun update(b: Int, c: Int, v: Int, change: (Mark) -> Mark) {
        val next = change(get(b, c, v)).copy(updated = System.currentTimeMillis())
        val map = if (next.isEmpty) _marks.value - next.key else _marks.value + (next.key to next)
        _marks.value = map
        withContext(Dispatchers.IO) { JsonFiles.write(file, toJson(map.values).toString()) }
    }

    fun reload() { _marks.value = read() }

    private fun read(): Map<String, Mark> {
        val text = JsonFiles.read(file) ?: return emptyMap()
        return runCatching {
            val arr = JSONArray(text)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Mark(o.getInt("b"), o.getInt("c"), o.getInt("v"), o.optInt("color"), o.optBoolean("bm"),
                    o.optString("note"), o.optLong("t"))
            }.associateBy { it.key }
        }.getOrDefault(emptyMap())
    }

    private fun toJson(list: Collection<Mark>) = JSONArray().apply {
        list.forEach { m ->
            put(JSONObject().put("b", m.book).put("c", m.chapter).put("v", m.verse).put("color", m.color)
                .put("bm", m.bookmark).put("note", m.note).put("t", m.updated))
        }
    }

    companion object {
        const val FILE = "marks.json"
        @Volatile private var instance: MarksRepository? = null
        fun get(context: Context): MarksRepository = instance ?: synchronized(this) {
            instance ?: MarksRepository(File(context.applicationContext.filesDir, FILE)).also { instance = it }
        }
    }
}
