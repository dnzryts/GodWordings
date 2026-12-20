package com.biblewordings.app.platform

/** Raw storage: real files on phones, browser storage on the web. */
internal expect object FileBackend {
    fun exists(path: String): Boolean
    fun read(path: String): ByteArray?
    fun write(path: String, bytes: ByteArray)
    fun delete(path: String)
    fun mkdirs(path: String)
}

/** App-private storage. [dir] is set once at startup by each platform. */
object AppFiles {
    var dir: String = ""

    fun path(name: String): String = "$dir/$name"

    /** Reads a file by its full path (e.g. one from [cachePath]). */
    fun readPath(path: String): ByteArray? = runCatching { FileBackend.read(path) }.getOrNull()

    fun exists(name: String) = FileBackend.exists(path(name))

    fun read(name: String): String? = readBytes(name)?.decodeToString()

    fun readBytes(name: String): ByteArray? = runCatching { FileBackend.read(path(name)) }.getOrNull()

    fun write(name: String, text: String) = writeBytes(name, text.encodeToByteArray())

    fun writeBytes(name: String, bytes: ByteArray) = FileBackend.write(path(name), bytes)

    fun delete(name: String) { runCatching { FileBackend.delete(path(name)) } }

    /** A path for a temporary file to share (e.g. an image or PDF). */
    fun cachePath(name: String): String {
        FileBackend.mkdirs("$dir/shared")
        return "$dir/shared/$name"
    }
}
