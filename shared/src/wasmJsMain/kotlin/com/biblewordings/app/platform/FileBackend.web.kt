package com.biblewordings.app.platform

import kotlin.io.encoding.Base64

/**
 * Files in the browser: kept in memory and saved to local storage (base64). When the browser's
 * storage is full (big pictures), the file still works for this visit.
 */
internal actual object FileBackend {
    private const val PREFIX = "bwf:"
    private val memory = mutableMapOf<String, ByteArray>()

    actual fun exists(path: String) = path in memory || lsGet(PREFIX + path) != null

    actual fun read(path: String): ByteArray? =
        memory[path] ?: lsGet(PREFIX + path)?.let { runCatching { Base64.decode(it) }.getOrNull() }?.also { memory[path] = it }

    actual fun write(path: String, bytes: ByteArray) {
        memory[path] = bytes
        // Shared files (cards, exports) are only needed for a moment; don't fill storage with them.
        if ("/shared/" in path) return
        if (!lsSet(PREFIX + path, Base64.encode(bytes))) lsRemove(PREFIX + path)
    }

    actual fun delete(path: String) { memory.remove(path); lsRemove(PREFIX + path) }

    actual fun mkdirs(path: String) {}
}
