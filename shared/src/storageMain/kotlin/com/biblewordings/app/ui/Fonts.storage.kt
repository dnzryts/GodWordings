package com.biblewordings.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.biblewordings.app.res.Res
import com.biblewordings.app.res.cormorant
import com.biblewordings.app.res.cormorant_italic
import com.biblewordings.app.res.greatvibes
import com.biblewordings.app.res.nunito

@Composable
actual fun appFont(file: String, weight: FontWeight, style: FontStyle, variable: Boolean): Font {
    val res = when (file) {
        "nunito" -> Res.font.nunito
        "greatvibes" -> Res.font.greatvibes
        "cormorant" -> Res.font.cormorant
        else -> Res.font.cormorant_italic
    }
    return if (variable) org.jetbrains.compose.resources.Font(res, weight, style, FontVariation.Settings(FontVariation.weight(weight.weight)))
    else org.jetbrains.compose.resources.Font(res, weight, style)
}
