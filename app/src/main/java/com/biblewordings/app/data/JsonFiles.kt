package com.biblewordings.app.data

import java.io.File

/** Small helpers for the JSON files kept in private app storage. */
internal object JsonFiles {
    fun read(file: File): String? = if (file.exists()) runCatching { file.readText(Charsets.UTF_8) }.getOrNull() else null

    @Synchronized
    fun write(file: File, text: String) {
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(text, Charsets.UTF_8)
        if (!tmp.renameTo(file)) { file.writeText(text, Charsets.UTF_8); tmp.delete() }
    }
}
