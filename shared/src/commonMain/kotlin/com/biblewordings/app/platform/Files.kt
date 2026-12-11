package com.biblewordings.app.platform

import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import okio.buffer
import okio.use

/** The platform file system (okio's SYSTEM on Android and iOS). */
expect val fileSystem: FileSystem

/** App-private storage. [dir] is set once at startup by each platform. */
object AppFiles {
    var dir: String = ""

    fun path(name: String): Path = "$dir/$name".toPath()

    fun exists(name: String) = fileSystem.exists(path(name))

    fun read(name: String): String? = runCatching {
        val p = path(name)
        if (!fileSystem.exists(p)) null else fileSystem.read(p) { readUtf8() }
    }.getOrNull()

    fun readBytes(name: String): ByteArray? = runCatching {
        val p = path(name)
        if (!fileSystem.exists(p)) null else fileSystem.read(p) { readByteArray() }
    }.getOrNull()

    /** Writes via a temp file and an atomic move so a crash never leaves a half-written file. */
    fun write(name: String, text: String) = writeBytes(name, text.encodeToByteArray())

    fun writeBytes(name: String, bytes: ByteArray) {
        val target = path(name)
        target.parent?.let { fileSystem.createDirectories(it) }
        val tmp = "$dir/$name.tmp".toPath()
        fileSystem.sink(tmp).buffer().use { it.write(bytes) }
        fileSystem.atomicMove(tmp, target)
    }

    fun delete(name: String) { runCatching { fileSystem.delete(path(name), mustExist = false) } }

    /** A path for a temporary file to share (e.g. an image or PDF). */
    fun cachePath(name: String): String {
        val d = "$dir/shared".toPath()
        fileSystem.createDirectories(d)
        return "$dir/shared/$name"
    }
}
