package com.biblewordings.app.platform

import okio.FileSystem
import okio.Path.Companion.toPath
import okio.buffer
import okio.use

/** The platform file system (okio's SYSTEM on Android, iOS and the desktop test runner). */
expect val fileSystem: FileSystem

internal actual object FileBackend {
    actual fun exists(path: String) = fileSystem.exists(path.toPath())

    actual fun read(path: String): ByteArray? = runCatching {
        val p = path.toPath()
        if (!fileSystem.exists(p)) null else fileSystem.read(p) { readByteArray() }
    }.getOrNull()

    /** Writes via a temp file and an atomic move so a crash never leaves a half-written file. */
    actual fun write(path: String, bytes: ByteArray) {
        val target = path.toPath()
        target.parent?.let { fileSystem.createDirectories(it) }
        val tmp = "$path.tmp".toPath()
        fileSystem.sink(tmp).buffer().use { it.write(bytes) }
        fileSystem.atomicMove(tmp, target)
    }

    actual fun delete(path: String) { runCatching { fileSystem.delete(path.toPath(), mustExist = false) } }

    actual fun mkdirs(path: String) { fileSystem.createDirectories(path.toPath()) }
}
