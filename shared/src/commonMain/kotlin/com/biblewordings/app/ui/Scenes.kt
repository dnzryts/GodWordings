package com.biblewordings.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.biblewordings.app.data.Scene
import kotlin.math.sin
import kotlin.random.Random

/**
 * Illustrated picture backgrounds drawn in code (no image files / licensing needed).
 * To use real photos instead, put images in res/drawable and swap this for an Image().
 */
@Composable
fun SceneBackground(scene: Scene, modifier: Modifier = Modifier, dim: Boolean = true) {
    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            when (scene) {
                Scene.SUNRISE -> sunrise()
                Scene.MOUNTAINS -> mountains()
                Scene.SEA -> sea()
                Scene.NIGHT -> night()
                Scene.MEADOW -> meadow()
            }
        }
        if (dim) Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.10f), Color.Black.copy(alpha = 0.45f)))
            )
        )
    }
}

private fun DrawScope.sky(colors: List<Color>) =
    drawRect(Brush.verticalGradient(colors))

private fun DrawScope.rays(center: Offset, color: Color) {
    val r = size.maxDimension
    for (i in 0 until 12) {
        val a = (180.0 + i * 15.0 + 7.5) * kotlin.math.PI / 180.0
        val b = (180.0 + i * 15.0 + 12.0) * kotlin.math.PI / 180.0
        val p = Path().apply {
            moveTo(center.x, center.y)
            lineTo(center.x + (r * kotlin.math.cos(a)).toFloat(), center.y + (r * sin(a)).toFloat())
            lineTo(center.x + (r * kotlin.math.cos(b)).toFloat(), center.y + (r * sin(b)).toFloat())
            close()
        }
        drawPath(p, color)
    }
}

private fun DrawScope.hill(baseY: Float, amp: Float, freq: Float, phase: Float, color: Color) {
    val p = Path().apply {
        moveTo(0f, size.height)
        lineTo(0f, baseY)
        var x = 0f
        while (x <= size.width) {
            lineTo(x, baseY - amp * sin(x / size.width * freq * kotlin.math.PI.toFloat() + phase))
            x += 8f
        }
        lineTo(size.width, size.height)
        close()
    }
    drawPath(p, color)
}

private fun DrawScope.sunrise() {
    sky(listOf(Color(0xFF3B2A6E), Color(0xFFE86F5A), Color(0xFFFFC46B)))
    val sun = Offset(size.width * 0.5f, size.height * 0.72f)
    rays(sun, Color.White.copy(alpha = 0.08f))
    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF3C4), Color(0x00FFE29A)), sun, size.width * 0.45f), size.width * 0.45f, sun)
    drawCircle(Color(0xFFFFF1C1), size.width * 0.12f, sun)
    hill(size.height * 0.80f, size.height * 0.05f, 2f, 0.4f, Color(0xFF7A3E5B))
    hill(size.height * 0.88f, size.height * 0.04f, 3f, 1.6f, Color(0xFF4B2545))
}

private fun DrawScope.mountains() {
    sky(listOf(Color(0xFF1F4E79), Color(0xFF6FA8DC), Color(0xFFD9ECF7)))
    fun peak(x: Float, top: Float, w: Float, c: Color, snow: Boolean) {
        val p = Path().apply {
            moveTo(x - w, size.height); lineTo(x, top); lineTo(x + w, size.height); close()
        }
        drawPath(p, c)
        if (snow) {
            val s = Path().apply {
                val h = (size.height - top) * 0.18f
                moveTo(x, top); lineTo(x - w * h / (size.height - top), top + h)
                lineTo(x, top + h * 0.7f); lineTo(x + w * h / (size.height - top), top + h); close()
            }
            drawPath(s, Color.White.copy(alpha = 0.9f))
        }
    }
    drawCircle(Color(0xFFFFF7D6), size.width * 0.06f, Offset(size.width * 0.8f, size.height * 0.2f))
    peak(size.width * 0.25f, size.height * 0.35f, size.width * 0.45f, Color(0xFF41618A), true)
    peak(size.width * 0.70f, size.height * 0.28f, size.width * 0.50f, Color(0xFF2E4A6E), true)
    hill(size.height * 0.85f, size.height * 0.03f, 4f, 0f, Color(0xFF2F5D3A))
}

private fun DrawScope.sea() {
    sky(listOf(Color(0xFF0E3B5C), Color(0xFF4F9BC7), Color(0xFFBFE3F2)))
    drawCircle(Color(0xFFFFF4D6).copy(alpha = 0.9f), size.width * 0.08f, Offset(size.width * 0.3f, size.height * 0.42f))
    val colors = listOf(Color(0xFF2B7DA8), Color(0xFF1F6690), Color(0xFF154D70), Color(0xFF0E3550))
    colors.forEachIndexed { i, c ->
        hill(size.height * (0.6f + i * 0.1f), size.height * 0.015f, 10f + i * 3, i.toFloat(), c)
    }
}

private fun DrawScope.night() {
    sky(listOf(Color(0xFF05081C), Color(0xFF1B2152), Color(0xFF3A3F7A)))
    val rnd = Random(7)
    repeat(90) {
        val o = Offset(rnd.nextFloat() * size.width, rnd.nextFloat() * size.height * 0.7f)
        drawCircle(Color.White.copy(alpha = 0.4f + rnd.nextFloat() * 0.6f), 1f + rnd.nextFloat() * 2.5f, o)
    }
    val moon = Offset(size.width * 0.78f, size.height * 0.22f)
    drawCircle(Color(0xFFFFF6D5), size.width * 0.07f, moon)
    drawCircle(Color(0xFF0D1232), size.width * 0.06f, moon + Offset(size.width * 0.03f, -size.width * 0.015f))
    hill(size.height * 0.86f, size.height * 0.05f, 2f, 2f, Color(0xFF0B0E26))
}

private fun DrawScope.meadow() {
    sky(listOf(Color(0xFF7EC8E3), Color(0xFFBEE6F5), Color(0xFFF3FBFF)))
    val sun = Offset(size.width * 0.18f, size.height * 0.2f)
    drawCircle(Color(0xFFFFE27A), size.width * 0.08f, sun)
    hill(size.height * 0.70f, size.height * 0.06f, 2f, 0.8f, Color(0xFF8BC34A))
    hill(size.height * 0.80f, size.height * 0.05f, 3f, 2.2f, Color(0xFF5E9B35))
    val rnd = Random(3)
    repeat(40) {
        val o = Offset(rnd.nextFloat() * size.width, size.height * (0.82f + rnd.nextFloat() * 0.16f))
        drawCircle(if (it % 3 == 0) Color(0xFFFFF59D) else Color.White, 3f + rnd.nextFloat() * 3f, o)
    }
}
