package com.biblewordings.shared

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import com.biblewordings.app.platform.AppFiles
import com.biblewordings.app.platform.Platform
import com.biblewordings.app.platform.WebPlatform
import com.biblewordings.app.platform.jsHideLoader
import com.biblewordings.app.ui.BibleWordingsApp

/** The web app: the same screens as the phone app, drawn in the browser. */
@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    AppFiles.dir = "/app"
    val platform = WebPlatform().also { Platform.services = it }
    ComposeViewport("app") {
        BibleWordingsApp(platform)
        jsHideLoader()
    }
}
