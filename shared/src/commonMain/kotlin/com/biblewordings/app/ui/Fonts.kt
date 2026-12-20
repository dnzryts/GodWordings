package com.biblewordings.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight

/**
 * A bundled font from composeResources/font/<file>.ttf. Phones load it as a resource;
 * the web app builds it from bytes loaded before the app starts.
 * [variable] = the file is a variable font whose weight axis should follow [weight].
 */
@Composable
expect fun appFont(file: String, weight: FontWeight = FontWeight.Normal, style: FontStyle = FontStyle.Normal, variable: Boolean = false): Font
