package com.biblewordings.app.data

import com.biblewordings.app.res.Res
import kotlinx.serialization.json.Json
import org.jetbrains.compose.resources.ExperimentalResourceApi

/** Lenient JSON shared by all repositories (unknown fields ignored, so old files still load). */
val AppJson = Json { ignoreUnknownKeys = true; isLenient = true; explicitNulls = false; encodeDefaults = true }

/** Reads a bundled file from composeResources/files/. */
@OptIn(ExperimentalResourceApi::class)
suspend fun resBytes(path: String): ByteArray = Res.readBytes("files/$path")

suspend fun resText(path: String): String = resBytes(path).decodeToString()

/** Loads all bundled data once (Bible index, verses, stories, daily verses). Safe to call repeatedly. */
object AppData {
    private var loaded = false
    suspend fun load() {
        if (loaded) return
        I18n.load()
        BibleRepository.load()
        VerseRepository.load()
        StoryRepository.load()
        DailyVerses.load()
        loaded = true
    }
}
