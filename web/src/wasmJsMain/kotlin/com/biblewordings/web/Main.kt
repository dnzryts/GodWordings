package com.biblewordings.web

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import com.biblewordings.app.platform.AppFiles
import com.biblewordings.app.platform.Platform
import com.biblewordings.app.ui.BibleWordingsApp
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import com.biblewordings.app.res.nunito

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
    val probeLevel = Regex("probe=(\\d)").find(jsQuery())?.groupValues?.get(1)?.toIntOrNull() ?: 0
    try {
        ComposeViewport("app") {
            androidx.compose.runtime.LaunchedEffect(Unit) { jsHideLoader() }
            when (probeLevel) {
                1 -> androidx.compose.material3.MaterialTheme { androidx.compose.material3.Text("Compose works") }
                2 -> com.biblewordings.app.ui.BibleTheme { androidx.compose.material3.Text("Theme works") }
                3 -> com.biblewordings.app.ui.BibleTheme { com.biblewordings.app.ui.IntroAnimation {} }
                4 -> androidx.compose.runtime.CompositionLocalProvider(com.biblewordings.app.platform.LocalPlatform provides platform) {
                    com.biblewordings.app.ui.BibleTheme {
                        val prefs = androidx.compose.runtime.remember { com.biblewordings.app.data.Prefs() }
                        val st by prefs.settings.collectAsState(initial = null)
                        androidx.compose.material3.Text("Prefs: " + (st?.lang ?: "…"))
                    }
                }
                5 -> androidx.compose.runtime.CompositionLocalProvider(com.biblewordings.app.platform.LocalPlatform provides platform) {
                    com.biblewordings.app.ui.BibleTheme {
                        var ready by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
                        androidx.compose.runtime.LaunchedEffect(Unit) { com.biblewordings.app.data.AppData.load(); ready = true }
                        if (ready) com.biblewordings.app.ui.AppRoot(initialTab = com.biblewordings.app.ui.AppNav.openTab)
                    }
                }
                6 -> androidx.compose.material3.MaterialTheme(
                    colorScheme = if (androidx.compose.foundation.isSystemInDarkTheme()) androidx.compose.material3.darkColorScheme() else androidx.compose.material3.lightColorScheme(),
                ) { androidx.compose.material3.Text("Dark mode check works") }
                7 -> {
                    val f = androidx.compose.ui.text.font.FontFamily(org.jetbrains.compose.resources.Font(com.biblewordings.app.res.Res.font.nunito, androidx.compose.ui.text.font.FontWeight(400)))
                    androidx.compose.material3.MaterialTheme { androidx.compose.material3.Text("Plain font works", fontFamily = f) }
                }
                8 -> {
                    val f = androidx.compose.ui.text.font.FontFamily(org.jetbrains.compose.resources.Font(com.biblewordings.app.res.Res.font.nunito, androidx.compose.ui.text.font.FontWeight(700),
                        androidx.compose.ui.text.font.FontStyle.Normal, androidx.compose.ui.text.font.FontVariation.Settings(androidx.compose.ui.text.font.FontVariation.weight(700))))
                    androidx.compose.material3.MaterialTheme { androidx.compose.material3.Text("Variable font works", fontFamily = f) }
                }
                9 -> androidx.compose.material3.MaterialTheme(shapes = androidx.compose.material3.Shapes()) {
                    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalTextStyle provides androidx.compose.material3.MaterialTheme.typography.bodyLarge) {
                        androidx.compose.material3.Text("Text style works")
                    }
                }
                else -> BibleWordingsApp(platform)
            }
        }
    } catch (e: Throwable) {
        println("BW-CHECK viewport FAILED: " + e.stackTraceToString())
        if (e is JsException) println("BW-CHECK js error: " + jsDescribe(e.thrownValue))
    }
}
