package com.biblewordings.web

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.window.ComposeViewport
import com.biblewordings.app.platform.AppFiles
import com.biblewordings.app.platform.Platform
import com.biblewordings.app.ui.BibleWordingsApp
import com.biblewordings.app.ui.WebFonts
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlin.io.encoding.Base64

/**
 * Browsers don't share their system fonts with the app's canvas, so Tamil letters and emoji
 * come from fonts served with the site (Noto, SIL Open Font License; see fonts/OFL.txt).
 */
private val FALLBACK_FONTS = listOf("fonts/NotoSansTamil.ttf", "fonts/NotoColorEmoji-app.ttf")

private suspend fun fetchBytes(url: String): ByteArray? = suspendCoroutine { c ->
    jsFetch(url) { b64 -> c.resume(b64?.let { runCatching { Base64.decode(it) }.getOrNull() }) }
}

/** The web app: the same screens as the phone app, drawn in the browser. */
@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    AppFiles.dir = "/app"
    val platform = WebPlatform().also { Platform.services = it }
    MainScope().launch {
        // App fonts and fallback fonts are read before the first frame (the browser can't load them while drawing).
        WebFonts.preload()
        val fallbacks = FALLBACK_FONTS.mapNotNull { url -> fetchBytes(url)?.let { url to it } }
        try {
            ComposeViewport("app") {
                val resolver = LocalFontFamilyResolver.current
                var ready by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) {
                    fallbacks.forEach { (url, bytes) ->
                        runCatching { resolver.preload(FontFamily(androidx.compose.ui.text.platform.Font(url, bytes))) }
                    }
                    ready = true
                    jsHideLoader()
                }
                if (ready) BibleWordingsApp(platform)
            }
        } catch (e: Throwable) {
            println("BW-CHECK viewport FAILED: " + e.stackTraceToString())
            if (e is JsException) println("BW-CHECK js error: " + jsDescribe(e.thrownValue))
        }
    }
}
