package com.biblewordings.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.biblewordings.app.res.Res
import org.jetbrains.compose.resources.ExperimentalResourceApi

/** Font files for the web app, loaded once before the app is drawn (see the web project's Main.kt). */
object WebFonts {
    val files = listOf("nunito", "greatvibes", "cormorant", "cormorant_italic")
    internal val bytes = mutableMapOf<String, ByteArray>()

    @OptIn(ExperimentalResourceApi::class)
    suspend fun preload() {
        files.forEach { f -> if (f !in bytes) runCatching { bytes[f] = Res.readBytes("font/$f.ttf") } }
    }
}

@Composable
actual fun appFont(file: String, weight: FontWeight, style: FontStyle, variable: Boolean): Font {
    val data = WebFonts.bytes[file] ?: WebFonts.bytes["nunito"] ?: ByteArray(0)
    return androidx.compose.ui.text.platform.Font(
        identity = "$file-${weight.weight}-$style-$variable",
        data = data,
        weight = weight,
        style = style,
        variationSettings = if (variable) FontVariation.Settings(FontVariation.weight(weight.weight)) else FontVariation.Settings(),
    )
}
