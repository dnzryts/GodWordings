package com.biblewordings.app.community

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import com.biblewordings.app.platform.AppFiles
import com.biblewordings.app.platform.Platform
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.random.Random

/**
 * Church pictures (logo and the pastor's verse-card backgrounds). Stored compressed in Firestore so no
 * paid file storage is needed; each phone downloads a picture once and keeps it in its own files.
 */
@OptIn(ExperimentalEncodingApi::class)
object ChurchMedia {
    const val LOGO = "logo"
    private val memory = mutableMapOf<String, ImageBitmap>()

    private fun file(churchId: String, id: String, version: Long) = "media/${churchId}_${id}_$version.jpg"

    /** The picture's bytes, from this phone if already downloaded. */
    suspend fun bytes(churchId: String, id: String, version: Long = 0): ByteArray? {
        val name = file(churchId, id, version)
        AppFiles.readBytes(name)?.let { return it }
        val c = CommunityHub.client ?: return null
        val b64 = runCatching { c.media(churchId, id) }.getOrNull() ?: return null
        val bytes = runCatching { Base64.decode(b64) }.getOrNull() ?: return null
        AppFiles.writeBytes(name, bytes)
        return bytes
    }

    suspend fun image(churchId: String, id: String, version: Long = 0): ImageBitmap? {
        val key = file(churchId, id, version)
        memory[key]?.let { return it }
        val img = bytes(churchId, id, version)?.let { Platform.services.decodeImage(it) } ?: return null
        memory[key] = img
        return img
    }

    fun logo(church: Church): suspend () -> ImageBitmap? = { if (church.info.logoAt > 0) image(church.id, LOGO, church.info.logoAt) else null }

    /** Compresses and uploads a new logo, keeping its shape (wide wordmarks too). Returns the new logo version. */
    suspend fun uploadLogo(c: Community, churchId: String, picked: ByteArray): Long? {
        val jpeg = Platform.services.fitJpeg(picked, 720) ?: return null
        c.saveMedia(churchId, LOGO, "logo", Base64.encode(jpeg))
        val version = kotlinx.datetime.Clock.System.now().toEpochMilliseconds()
        AppFiles.writeBytes(file(churchId, LOGO, version), jpeg)
        return version
    }

    /** Compresses (portrait 1080×1350, under ~600 KB) and uploads a background picture. Returns its id. */
    suspend fun uploadBackground(c: Community, churchId: String, picked: ByteArray): String? {
        var jpeg: ByteArray? = null
        for (q in listOf(82, 72, 60, 50)) {
            jpeg = Platform.services.coverJpeg(picked, 1080, 1350, q) ?: return null
            if (jpeg.size < 600_000) break
        }
        val bytes = jpeg ?: return null
        val id = "bg_" + (1..10).map { "abcdefghijkmnpqrstuvwxyz23456789"[Random.nextInt(32)] }.joinToString("")
        c.saveMedia(churchId, id, "background", Base64.encode(bytes))
        AppFiles.writeBytes(file(churchId, id, 0), bytes)
        return id
    }
}

/** Loads a church picture for display (null while loading or if there is none). */
@Composable
fun rememberChurchImage(churchId: String, id: String, version: Long = 0): ImageBitmap? {
    val img by produceState<ImageBitmap?>(null, churchId, id, version) {
        value = if (id.isBlank()) null else ChurchMedia.image(churchId, id, version)
    }
    return img
}
