package com.biblewordings.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private const val DURATION_MS = 2300

private fun phase(t: Float, start: Float, length: Float) =
    FastOutSlowInEasing.transform(((t - start) / length).coerceIn(0f, 1f))

/**
 * Opening animation: the Bible opens, light spreads from its pages, and a golden cross rises
 * from it; then everything fades into the app. Tap to skip.
 */
@Composable
fun IntroAnimation(onDone: () -> Unit) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(DURATION_MS, easing = LinearEasing))
        onDone()
    }
    val t = progress.value
    val fade = ((t - 0.84f) / 0.16f).coerceIn(0f, 1f)
    val textA = phase(t, 0.5f, 0.2f)

    Box(
        Modifier.fillMaxSize()
            .graphicsLayer { alpha = 1f - fade }
            .background(Brush.verticalGradient(listOf(Color(0xFF0F3F60), Color(0xFF2E86C1), Color(0xFF1B5E8C))))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDone() },
    ) {
        Canvas(Modifier.fillMaxSize()) { drawIntro(t) }
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom = 96.dp)
                .graphicsLayer { alpha = textA; translationY = (1f - textA) * 24f },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Bible Wordings", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text("வேத வசனங்கள்", color = Color(0xFFFFD54F), fontSize = 18.sp, textAlign = TextAlign.Center)
        }
    }
}

private fun DrawScope.drawIntro(t: Float) {
    val open = phase(t, 0.06f, 0.3f)
    val glow = phase(t, 0.24f, 0.36f)
    val crossP = phase(t, 0.34f, 0.32f)

    val cx = size.width / 2f
    val cy = size.height * 0.52f
    val bw = min(size.width * 0.66f, 340.dp.toPx())
    val half = bw / 2f
    val ph = bw * 0.46f
    val gold = Color(0xFFFFD54F)

    // Light rays and glow behind the cross
    val lightCenter = Offset(cx, cy - ph * 0.55f)
    if (glow > 0f) {
        rotate(degrees = t * 30f, pivot = lightCenter) {
            val r = bw * 1.4f * glow
            for (i in 0 until 16) {
                val a = (i * 22.5 * kotlin.math.PI / 180.0).toFloat()
                val b = a + 0.07f
                val p = Path().apply {
                    moveTo(lightCenter.x, lightCenter.y)
                    lineTo(lightCenter.x + r * cos(a), lightCenter.y + r * sin(a))
                    lineTo(lightCenter.x + r * cos(b), lightCenter.y + r * sin(b))
                    close()
                }
                drawPath(p, Color.White.copy(alpha = 0.07f * glow))
            }
        }
        drawCircle(
            Brush.radialGradient(listOf(Color(0xFFFFF3C4).copy(alpha = 0.75f * glow), Color.Transparent), lightCenter, bw * 0.9f),
            radius = bw * 0.9f, center = lightCenter,
        )
    }

    // Cross rising out of the book
    if (crossP > 0f) {
        val h = bw * 0.62f
        val w = h * 0.15f
        val arm = h * 0.64f
        val bottom = cy - ph * 0.3f - crossP * bw * 0.12f
        val topY = bottom - h
        val s = 0.6f + 0.4f * crossP
        scale(s, s, pivot = Offset(cx, bottom)) {
            val brush = Brush.verticalGradient(listOf(Color(0xFFFFF4C2), gold, Color(0xFFE0A526)), topY, bottom)
            drawRoundRect(brush, Offset(cx - w / 2, topY), Size(w, h), CornerRadius(w * 0.2f), alpha = crossP)
            drawRoundRect(brush, Offset(cx - arm / 2, topY + h * 0.26f), Size(arm, w), CornerRadius(w * 0.2f), alpha = crossP)
        }
    }

    // The book: cover, then two pages that open from the spine
    val cover = Color(0xFF3E2214)
    fun page(left: Boolean, color: Color, grow: Float) {
        val d = if (left) -1f else 1f
        val p = Path().apply {
            moveTo(cx, cy - ph * 0.38f)
            quadraticBezierTo(cx + d * half * 0.5f, cy - ph * 0.62f, cx + d * half * grow, cy - ph * 0.5f)
            lineTo(cx + d * half * grow, cy + ph * 0.5f)
            quadraticBezierTo(cx + d * half * 0.5f, cy + ph * 0.36f, cx, cy + ph * 0.6f)
            close()
        }
        scale(open.coerceAtLeast(0.04f), 1f, pivot = Offset(cx, cy)) { drawPath(p, color) }
    }
    page(true, cover, 1.06f); page(false, cover, 1.06f)
    page(true, Color(0xFFF7F0E1), 1f); page(false, Color(0xFFFFFBF2), 1f)
    // lines of text on the pages
    if (open > 0.6f) {
        val a = ((open - 0.6f) / 0.4f) * 0.35f
        for (i in 0 until 6) {
            val y = cy - ph * 0.28f + i * ph * 0.13f
            drawLine(Color(0xFF8B7B66).copy(alpha = a), Offset(cx - half * 0.82f, y), Offset(cx - half * 0.14f, y + ph * 0.03f), strokeWidth = 2.dp.toPx())
            drawLine(Color(0xFF8B7B66).copy(alpha = a), Offset(cx + half * 0.14f, y + ph * 0.03f), Offset(cx + half * 0.82f, y), strokeWidth = 2.dp.toPx())
        }
    }
    // spine
    drawLine(Color(0xFFB9A27E).copy(alpha = open), Offset(cx, cy - ph * 0.38f), Offset(cx, cy + ph * 0.6f), strokeWidth = 2.dp.toPx())
    // a gold ribbon bookmark
    if (open > 0.8f) {
        val ra = (open - 0.8f) / 0.2f
        drawLine(Color(0xFFC62828).copy(alpha = ra), Offset(cx + half * 0.3f, cy - ph * 0.45f), Offset(cx + half * 0.32f, cy + ph * 0.85f), strokeWidth = 4.dp.toPx())
    }
}
