package com.biblewordings.app.data

import com.biblewordings.app.platform.AppFiles
import com.biblewordings.app.platform.Time
import com.biblewordings.app.video.VideoRepository
import kotlin.io.encoding.Base64
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * One-file backup of everything the user created: profile & settings, sermon notes, prayer requests,
 * highlights/bookmarks/verse notes, reading-plan progress, church timings, video channels and the photo.
 * The file format is the same as earlier Android versions, so old backups still restore.
 */
object Backup {
    private val files = listOf(NotesRepository.FILE, MarksRepository.FILE, ProgressRepository.FILE, ChurchRepository.FILE,
        VideoRepository.CHANNELS_FILE, VideoRepository.STATE_FILE, "church_sync.json")

    suspend fun export(): ByteArray {
        val root = buildJsonObject {
            put("app", JsonPrimitive("GodWordings")); put("format", JsonPrimitive(1)); put("created", JsonPrimitive(Time.nowMillis()))
            put("settings", Prefs().exportAll())
            files.forEach { name -> AppFiles.read(name)?.let { runCatching { put(name, AppJson.parseToJsonElement(it)) } } }
            AvatarStore.bytes()?.let { put("avatar_jpg", JsonPrimitive(Base64.encode(it))) }
            // Your encryption key, so encrypted church messages stay readable on a new phone.
            com.biblewordings.app.community.CommunityHub.client?.uid?.takeIf { it.isNotEmpty() }?.let { uid ->
                AppFiles.read("e2e_$uid.json")?.let { put("e2e_keys", buildJsonObject { put(uid, AppJson.parseToJsonElement(it)) }) }
            }
        }
        return root.toString().encodeToByteArray()
    }

    /** @return false if the bytes are not a Bible Wordings backup (nothing is changed then). */
    suspend fun restore(bytes: ByteArray): Boolean {
        val root = runCatching { AppJson.parseToJsonElement(bytes.decodeToString()) as JsonObject }.getOrNull() ?: return false
        if (root["app"]?.jsonPrimitive?.content != "GodWordings") return false
        (root["settings"] as? JsonArray)?.let { Prefs().importAll(it) }
        files.forEach { name -> root[name]?.let { AppFiles.write(name, it.toString()) } ?: AppFiles.delete(name) }
        root["avatar_jpg"]?.jsonPrimitive?.content?.let { AvatarStore.saveJpeg(Base64.decode(it)) } ?: AvatarStore.delete()
        (root["e2e_keys"] as? JsonObject)?.forEach { (uid, key) -> AppFiles.write("e2e_$uid.json", key.toString()) }
        NotesRepository.reload(); MarksRepository.reload(); ProgressRepository.reload()
        ChurchRepository.reload(); VideoRepository.reload()
        return true
    }
}
