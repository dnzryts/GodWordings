package com.biblewordings.app.data

import com.biblewordings.app.platform.AppFiles
import com.biblewordings.app.platform.Platform

/** The profile photo, kept as a small square JPEG (avatar.jpg) in app storage. */
object AvatarStore {
    private const val FILE = "avatar.jpg"
    private const val SIZE = 384

    fun bytes(): ByteArray? = AppFiles.readBytes(FILE)

    /** Crops a picked/taken image to a centred square and saves it. Returns false if it can't be read. */
    fun saveFromImage(bytes: ByteArray): Boolean {
        val jpeg = Platform.services.squareJpeg(bytes, SIZE) ?: return false
        saveJpeg(jpeg)
        return true
    }

    fun saveJpeg(jpeg: ByteArray) = AppFiles.writeBytes(FILE, jpeg)
    fun delete() = AppFiles.delete(FILE)
}
