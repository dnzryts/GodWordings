package com.biblewordings.app.ui

import com.biblewordings.app.res.nunito
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import com.biblewordings.app.data.Lang

val BrandBlue = Color(0xFF1B6FA8)
val BrandBlueLight = Color(0xFFDDEFFC)
val Gold = Color(0xFFE0A526)

// Every surface carries a hint of the sky-blue brand (Material's defaults are purple-grey).
private val Light = lightColorScheme(
    primary = BrandBlue, onPrimary = Color.White,
    primaryContainer = BrandBlueLight, onPrimaryContainer = Color(0xFF0F3F60),
    secondary = Gold, onSecondary = Color(0xFF2A1A00),
    secondaryContainer = Color(0xFFFFF0CC), onSecondaryContainer = Color(0xFF3A2800),
    tertiary = Color(0xFF2E7D6B), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFCDEFE6), onTertiaryContainer = Color(0xFF0C3B31),
    background = Color(0xFFF8FCFF), onBackground = Color(0xFF15202B),
    surface = Color(0xFFF8FCFF), onSurface = Color(0xFF15202B),
    surfaceVariant = Color(0xFFDCE8F2), onSurfaceVariant = Color(0xFF41505C),
    surfaceTint = BrandBlue,
    surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFF1F7FC),
    surfaceContainer = Color(0xFFEAF2F9), surfaceContainerHigh = Color(0xFFE3EDF6),
    surfaceContainerHighest = Color(0xFFDCE8F2),
    outline = Color(0xFF71808C), outlineVariant = Color(0xFFC1CDD8),
)
private val Dark = darkColorScheme(
    primary = Color(0xFF9FD3F5), onPrimary = Color(0xFF06324D),
    primaryContainer = Color(0xFF1B5E8C), onPrimaryContainer = BrandBlueLight,
    secondary = Color(0xFFF5C55A), onSecondary = Color(0xFF3A2800),
    secondaryContainer = Color(0xFF4D3A08), onSecondaryContainer = Color(0xFFFFE3A3),
    tertiary = Color(0xFF7FD6C0), onTertiary = Color(0xFF00382D),
    tertiaryContainer = Color(0xFF1F5246), onTertiaryContainer = Color(0xFFC9F2E7),
    background = Color(0xFF0F1720), onBackground = Color(0xFFE1E8EF),
    surface = Color(0xFF0F1720), onSurface = Color(0xFFE1E8EF),
    surfaceVariant = Color(0xFF2A3642), onSurfaceVariant = Color(0xFFB8C5D1),
    surfaceTint = Color(0xFF9FD3F5),
    surfaceContainerLowest = Color(0xFF0A1118), surfaceContainerLow = Color(0xFF141D27),
    surfaceContainer = Color(0xFF18222D), surfaceContainerHigh = Color(0xFF1F2A36),
    surfaceContainerHighest = Color(0xFF293541),
    outline = Color(0xFF82909C), outlineVariant = Color(0xFF3A4754),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
/** Nunito (bundled, variable weight) for every text style; Tamil and Chinese fall back to the phone's font. */
@Composable
private fun appTypography(): Typography {
    fun w(weight: Int) = FontWeight(weight)
    val res = com.biblewordings.app.res.Res.font.nunito
    val family = FontFamily(
        listOf(400, 500, 600, 700, 800).map { wt ->
            org.jetbrains.compose.resources.Font(res, w(wt), FontStyle.Normal, FontVariation.Settings(FontVariation.weight(wt)))
        }
    )
    val base = Typography()
    fun TextStyle.f(weight: Int? = null) = copy(fontFamily = family, fontWeight = weight?.let { w(it) } ?: fontWeight)
    return Typography(
        displayLarge = base.displayLarge.f(), displayMedium = base.displayMedium.f(), displaySmall = base.displaySmall.f(),
        headlineLarge = base.headlineLarge.f(700), headlineMedium = base.headlineMedium.f(700), headlineSmall = base.headlineSmall.f(700),
        titleLarge = base.titleLarge.f(700), titleMedium = base.titleMedium.f(700), titleSmall = base.titleSmall.f(700),
        bodyLarge = base.bodyLarge.f(), bodyMedium = base.bodyMedium.f(), bodySmall = base.bodySmall.f(),
        labelLarge = base.labelLarge.f(700), labelMedium = base.labelMedium.f(600), labelSmall = base.labelSmall.f(600),
    )
}

@Composable
fun BibleTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Dark else Light,
        typography = appTypography(),
        shapes = AppShapes,
    ) {
        // Plain Text() without a style also uses the app font.
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalTextStyle provides MaterialTheme.typography.bodyLarge,
            content = content,
        )
    }
}

/** Current UI language, provided at the root. */
val LocalLang = compositionLocalOf { Lang.EN }

/** The string for the current language: English, Tamil, or the translation of the English text. */
@Composable
fun tr(en: String, ta: String): String = com.biblewordings.app.data.pick(LocalLang.current, en, ta)

/** Like [tr] for text with values: "{0} verses" with args filled in after translating. */
@Composable
fun trf(en: String, ta: String, vararg args: Any): String {
    var out = tr(en, ta)
    args.forEachIndexed { i, a -> out = out.replace("{$i}", a.toString()) }
    return out
}

object Tabs {
    const val TODAY = 0
    const val BIBLE = 1
    const val STORIES = 2
    const val PRAY = 3
    const val NOTES = 4
    const val SERMONS = 4
}
