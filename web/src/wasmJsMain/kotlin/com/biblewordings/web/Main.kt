package com.biblewordings.web

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import com.biblewordings.app.platform.AppFiles
import com.biblewordings.app.platform.Platform
import com.biblewordings.app.ui.BibleWordingsApp
import com.biblewordings.app.ui.WebFonts
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

/** The web app: the same screens as the phone app, drawn in the browser. */
@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    AppFiles.dir = "/app"
    val platform = WebPlatform().also { Platform.services = it }
    MainScope().launch {
        // Fonts are read before the first frame (the browser can't load them while drawing).
        WebFonts.preload()
        try {
            ComposeViewport("app") {
                LaunchedEffect(Unit) { jsHideLoader() }
                BibleWordingsApp(platform)
            }
        } catch (e: Throwable) {
            println("BW-CHECK viewport FAILED: " + e.stackTraceToString())
            if (e is JsException) println("BW-CHECK js error: " + jsDescribe(e.thrownValue))
        }
    }
}
