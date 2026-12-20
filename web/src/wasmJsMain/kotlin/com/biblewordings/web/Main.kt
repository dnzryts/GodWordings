package com.biblewordings.web

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import com.biblewordings.app.platform.AppFiles
import com.biblewordings.app.platform.Platform
import com.biblewordings.app.ui.BibleWordingsApp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** The web app: the same screens as the phone app, drawn in the browser. */
@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    AppFiles.dir = "/app"
    val platform = WebPlatform().also { Platform.services = it }
    // Start-up self-check: anything that fails here is written to the browser console with details.
    kotlinx.coroutines.MainScope().launch {
        listOf<Pair<String, suspend () -> Unit>>(
            "data" to { com.biblewordings.app.data.AppData.load() },
            "settings" to { com.biblewordings.app.data.Prefs().settings.first() },
            "time" to { com.biblewordings.app.platform.Time.today() },
        ).forEach { (name, step) ->
            try { step(); println("BW-CHECK $name ok") } catch (e: Throwable) { println("BW-CHECK $name FAILED: " + e.stackTraceToString()) }
        }
    }
    ComposeViewport("app") {
        BibleWordingsApp(platform)
        androidx.compose.runtime.LaunchedEffect(Unit) { jsHideLoader() }
    }
}
