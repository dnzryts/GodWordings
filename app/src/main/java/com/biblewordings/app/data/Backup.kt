package com.biblewordings.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.io.OutputStream

/**
 * One-file backup of everything the user created: profile & settings, sermon notes, prayer requests,
 * highlights/bookmarks/verse notes, reading-plan progress and streak.
 */
object Backup {
    private val files = listOf(NotesRepository.FILE, MarksRepository.FILE, ProgressRepository.FILE, ChurchRepository.FILE,
        com.biblewordings.app.video.VideoRepository.CHANNELS_FILE, com.biblewordings.app.video.VideoRepository.STATE_FILE)

    suspend fun export(context: Context, out: OutputStream) = withContext(Dispatchers.IO) {
        val root = JSONObject()
            .put("app", "GodWordings").put("format", 1).put("created", System.currentTimeMillis())
            .put("settings", Prefs(context).exportAll())
        files.forEach { name ->
            JsonFiles.read(File(context.filesDir, name))?.let { root.put(name, if (it.trim().startsWith("[")) JSONArray(it) else JSONObject(it)) }
        }
        val photo = AvatarStore.file(context)
        if (photo.exists()) root.put("avatar_jpg", android.util.Base64.encodeToString(photo.readBytes(), android.util.Base64.NO_WRAP))
        out.use { it.write(root.toString(1).toByteArray(Charsets.UTF_8)) }
    }

    /** @return false if the file is not a GodWordings backup (nothing is changed then). */
    suspend fun restore(context: Context, input: InputStream): Boolean = withContext(Dispatchers.IO) {
        val root = runCatching { JSONObject(input.use { it.readBytes().toString(Charsets.UTF_8) }) }.getOrNull()
        if (root == null || root.optString("app") != "GodWordings") return@withContext false
        root.optJSONArray("settings")?.let { Prefs(context).importAll(it) }
        files.forEach { name ->
            val f = File(context.filesDir, name)
            if (root.has(name)) JsonFiles.write(f, root.get(name).toString()) else f.delete()
        }
        val photo = AvatarStore.file(context)
        if (root.has("avatar_jpg")) photo.writeBytes(android.util.Base64.decode(root.getString("avatar_jpg"), android.util.Base64.NO_WRAP))
        else photo.delete()
        NotesRepository.get(context).reload()
        MarksRepository.get(context).reload()
        ProgressRepository.get(context).reload()
        ChurchRepository.get(context).reload()
        com.biblewordings.app.video.VideoRepository.get(context).reload()
        true
    }
}
