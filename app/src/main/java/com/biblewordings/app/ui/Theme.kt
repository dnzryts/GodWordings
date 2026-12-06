package com.biblewordings.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import com.biblewordings.app.data.Lang

val Purple = Color(0xFF5B3A8C)
val PurpleLight = Color(0xFFEDE4F7)
val Gold = Color(0xFFE0A526)

private val Light = lightColorScheme(
    primary = Purple, onPrimary = Color.White,
    primaryContainer = PurpleLight, onPrimaryContainer = Color(0xFF2A1745),
    secondary = Gold, onSecondary = Color(0xFF2A1A00),
    secondaryContainer = Color(0xFFFFF0CC), onSecondaryContainer = Color(0xFF3A2800),
    background = Color(0xFFFCFAFF), surface = Color(0xFFFCFAFF),
)
private val Dark = darkColorScheme(
    primary = Color(0xFFD3BBFF), onPrimary = Color(0xFF3B2069),
    primaryContainer = Color(0xFF4A2F78), onPrimaryContainer = PurpleLight,
    secondary = Color(0xFFF5C55A), onSecondary = Color(0xFF3A2800),
)

@Composable
fun BibleTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
}

/** Current UI language, provided at the root. */
val LocalLang = compositionLocalOf { Lang.EN }

/** Pick the English or Tamil string for the current language. */
@Composable
fun tr(en: String, ta: String): String = if (LocalLang.current == Lang.TA) ta else en

object Tabs {
    const val TODAY = 0
    const val BIBLE = 1
    const val STORIES = 2
    const val PRAY = 3
    const val NOTES = 4
}
