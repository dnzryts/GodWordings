package com.biblewordings.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.biblewordings.app.data.Scene
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private const val TAU = (2 * PI).toFloat()

/**
 * Illustrated picture backgrounds drawn in code (no image files / licensing needed).
 * With [animate] the scene slowly comes alive: waves roll, rays turn, stars twinkle, light drifts upward.
 * Every motion completes whole cycles in one loop, so the animation repeats without a jump.
 */
@Composable
fun SceneBackground(scene: Scene, modifier: Modifier = Modifier, dim: Boolean = true, animate: Boolean = false) {
    Box(modifier) {
        if (animate) {
            val t by rememberInfiniteTransition(label = "scene").animateFloat(
                0f, 1f, infiniteRepeatable(tween(24_000, easing = LinearEasing), RepeatMode.Restart), label = "t",
            )
            Canvas(Modifier.fillMaxSize()) { drawScene(scene, t); motes(scene, t) }
        } else {
            Canvas(Modifier.fillMaxSize()) { drawScene(scene, 0f) }
        }
        if (dim) Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.10f), Color.Black.copy(alpha = 0.45f)))
            )
        )
    }
}

/** The same picture, for drawing into shared verse cards. */
internal fun DrawScope.drawScenePicture(scene: Scene) {
    drawScene(scene, 0f)
    drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.10f), Color.Black.copy(alpha = 0.45f))))
}

private fun DrawScope.drawScene(scene: Scene, t: Float) = when (scene) {
    Scene.SUNRISE -> sunrise(t)
    Scene.MOUNTAINS -> mountains(t)
    Scene.SEA -> sea(t)
    Scene.NIGHT -> night(t)
    Scene.MEADOW -> meadow(t)
}

private fun DrawScope.sky(colors: List<Color>) =
    drawRect(Brush.verticalGradient(colors))

/** Sun rays fanning upward; [turn] 0..1 rotates them by one ray step so the loop is seamless. */
private fun DrawScope.rays(center: Offset, color: Color, turn: Float = 0f) {
    val r = size.maxDimension
    for (i in -1 until 12) {
        val base = 180.0 + (i + turn) * 15.0
        val a = (base + 7.5) * PI / 180.0
        val b = (base + 12.0) * PI / 180.0
        // fade rays in and out at the horizon
        val edge = ((i + turn + 1) / 1.5f).coerceIn(0f, 1f) * ((12 - i - turn) / 1.5f).coerceIn(0f, 1f)
        val p = Path().apply {
            moveTo(center.x, center.y)
            lineTo(center.x + (r * cos(a)).toFloat(), center.y + (r * sin(a)).toFloat())
            lineTo(center.x + (r * cos(b)).toFloat(), center.y + (r * sin(b)).toFloat())
            close()
        }
        drawPath(p, color.copy(alpha = color.alpha * edge))
    }
}

private fun DrawScope.hill(baseY: Float, amp: Float, freq: Float, phase: Float, color: Color) {
    val p = Path().apply {
        moveTo(0f, size.height)
        lineTo(0f, baseY)
        var x = 0f
        while (x <= size.width) {
            lineTo(x, baseY - amp * sin(x / size.width * freq * PI.toFloat() + phase))
            x += 8f
        }
        lineTo(size.width, baseY - amp * sin(freq * PI.toFloat() + phase))
        lineTo(size.width, size.height)
        close()
    }
    drawPath(p, color)
}

private fun DrawScope.cloud(center: Offset, w: Float, alpha: Float) {
    val c = Color.White.copy(alpha = alpha)
    drawOval(c, Offset(center.x - w / 2, center.y - w * 0.12f), Size(w, w * 0.28f))
    drawOval(c, Offset(center.x - w * 0.28f, center.y - w * 0.26f), Size(w * 0.5f, w * 0.34f))
    drawOval(c, Offset(center.x - w * 0.02f, center.y - w * 0.2f), Size(w * 0.4f, w * 0.28f))
}

private fun DrawScope.sunrise(t: Float) {
    sky(listOf(Color(0xFF3B2A6E), Color(0xFFE86F5A), Color(0xFFFFC46B)))
    val sun = Offset(size.width * 0.5f, size.height * 0.72f)
    rays(sun, Color.White.copy(alpha = 0.08f), turn = t)
    val pulse = 1f + 0.05f * sin(t * TAU * 4)
    val glow = size.width * 0.45f * pulse
    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF3C4), Color(0x00FFE29A)), sun, glow), glow, sun)
    drawCircle(Color(0xFFFFF1C1), size.width * 0.12f, sun)
    hill(size.height * 0.80f, size.height * 0.05f, 2f, 0.4f + 0.25f * sin(t * TAU), Color(0xFF7A3E5B))
    hill(size.height * 0.88f, size.height * 0.04f, 3f, 1.6f - 0.25f * sin(t * TAU), Color(0xFF4B2545))
}

private fun DrawScope.mountains(t: Float) {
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
    drawCircle(Color(0xFFFFF7D6), size.width * 0.06f * (1f + 0.04f * sin(t * TAU * 3)), Offset(size.width * 0.8f, size.height * 0.2f))
    // clouds drifting across, wrapping around
    val span = size.width * 1.6f
    listOf(0f to 0.14f, 0.45f to 0.24f, 0.75f to 0.09f).forEachIndexed { i, (start, y) ->
        val x = ((start + t * (1 + i % 2)) % 1f) * span - size.width * 0.3f
        cloud(Offset(x, size.height * y), size.width * (0.28f + 0.06f * i), 0.55f)
    }
    peak(size.width * 0.25f, size.height * 0.35f, size.width * 0.45f, Color(0xFF41618A), true)
    peak(size.width * 0.70f, size.height * 0.28f, size.width * 0.50f, Color(0xFF2E4A6E), true)
    hill(size.height * 0.85f, size.height * 0.03f, 4f, 0f, Color(0xFF2F5D3A))
}

private fun DrawScope.sea(t: Float) {
    sky(listOf(Color(0xFF0E3B5C), Color(0xFF4F9BC7), Color(0xFFBFE3F2)))
    val sun = Offset(size.width * 0.3f, size.height * 0.42f)
    drawCircle(Color(0xFFFFF4D6).copy(alpha = 0.25f), size.width * 0.13f * (1f + 0.08f * sin(t * TAU * 4)), sun)
    drawCircle(Color(0xFFFFF4D6).copy(alpha = 0.9f), size.width * 0.08f, sun)
    val colors = listOf(Color(0xFF2B7DA8), Color(0xFF1F6690), Color(0xFF154D70), Color(0xFF0E3550))
    colors.forEachIndexed { i, c ->
        // nearer waves roll faster; alternate directions for a natural swell
        val dir = if (i % 2 == 0) 1f else -1f
        val baseY = size.height * (0.6f + i * 0.1f) + size.height * 0.006f * sin(t * TAU * 2 + i)
        hill(baseY, size.height * 0.015f, 10f + i * 3, i.toFloat() + dir * t * TAU * (i + 1), c)
    }
    // glints on the water
    val rnd = Random(11)
    repeat(14) {
        val x = rnd.nextFloat() * size.width
        val y = size.height * (0.62f + rnd.nextFloat() * 0.3f)
        val a = (sin(t * TAU * (2 + it % 4) + rnd.nextFloat() * TAU) + 1f) / 2f
        drawCircle(Color.White.copy(alpha = 0.35f * a * a), 1.5f + rnd.nextFloat() * 2f, Offset(x, y))
    }
}

private fun DrawScope.night(t: Float) {
    sky(listOf(Color(0xFF05081C), Color(0xFF1B2152), Color(0xFF3A3F7A)))
    val rnd = Random(7)
    repeat(90) {
        val o = Offset(rnd.nextFloat() * size.width, rnd.nextFloat() * size.height * 0.7f)
        val base = 0.4f + rnd.nextFloat() * 0.6f
        val twinkle = 0.55f + 0.45f * sin(t * TAU * (1 + it % 5) + rnd.nextFloat() * TAU)
        drawCircle(Color.White.copy(alpha = (base * twinkle).coerceIn(0f, 1f)), 1f + rnd.nextFloat() * 2.5f, o)
    }
    // a shooting star once per loop
    val st = (t * 3f) % 1f
    if (st < 0.12f) {
        val k = st / 0.12f
        val start = Offset(size.width * 0.15f, size.height * 0.08f)
        val head = start + Offset(size.width * 0.5f * k, size.height * 0.18f * k)
        val tail = head - Offset(size.width * 0.12f, size.height * 0.045f)
        drawLine(Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.9f * (1 - k))), tail, head), tail, head, 2.5f)
    }
    val moon = Offset(size.width * 0.78f, size.height * 0.22f)
    drawCircle(Color(0xFFFFF6D5).copy(alpha = 0.10f), size.width * 0.12f * (1f + 0.06f * sin(t * TAU * 3)), moon)
    drawCircle(Color(0xFFFFF6D5), size.width * 0.07f, moon)
    drawCircle(Color(0xFF0D1232), size.width * 0.06f, moon + Offset(size.width * 0.03f, -size.width * 0.015f))
    hill(size.height * 0.86f, size.height * 0.05f, 2f, 2f, Color(0xFF0B0E26))
}

private fun DrawScope.meadow(t: Float) {
    sky(listOf(Color(0xFF7EC8E3), Color(0xFFBEE6F5), Color(0xFFF3FBFF)))
    val sun = Offset(size.width * 0.18f, size.height * 0.2f)
    rays(sun, Color.White.copy(alpha = 0.10f), turn = t)
    drawCircle(Color(0xFFFFE27A), size.width * 0.08f, sun)
    val span = size.width * 1.6f
    listOf(0.1f to 0.16f, 0.6f to 0.3f).forEachIndexed { i, (start, y) ->
        val x = ((start + t) % 1f) * span - size.width * 0.3f
        cloud(Offset(x, size.height * y), size.width * (0.3f + 0.08f * i), 0.8f)
    }
    hill(size.height * 0.70f, size.height * 0.06f, 2f, 0.8f, Color(0xFF8BC34A))
    hill(size.height * 0.80f, size.height * 0.05f, 3f, 2.2f, Color(0xFF5E9B35))
    val rnd = Random(3)
    repeat(40) {
        val sway = size.width * 0.006f * sin(t * TAU * 3 + it)
        val o = Offset(rnd.nextFloat() * size.width + sway, size.height * (0.82f + rnd.nextFloat() * 0.16f))
        drawCircle(if (it % 3 == 0) Color(0xFFFFF59D) else Color.White, 3f + rnd.nextFloat() * 3f, o)
    }
}

/** Soft specks of light rising through the card (dust in sunlight / fireflies at night). */
private fun DrawScope.motes(scene: Scene, t: Float) {
    val color = when (scene) {
        Scene.NIGHT -> Color(0xFFFFF59D)
        Scene.MEADOW -> Color(0xFFFFFFFF)
        else -> Color(0xFFFFF3D6)
    }
    val rnd = Random(21)
    repeat(16) {
        val speed = 1 + it % 3
        val p = (t * speed + rnd.nextFloat()) % 1f
        val x = rnd.nextFloat() * size.width + size.width * 0.03f * sin(p * TAU * 2 + it)
        val y = size.height * (1.05f - p * 1.1f)
        val fade = sin(p * PI.toFloat())
        val r = 1.5f + rnd.nextFloat() * 2.5f
        drawCircle(color.copy(alpha = 0.18f * fade), r * 3f, Offset(x, y))
        drawCircle(color.copy(alpha = 0.7f * fade), r, Offset(x, y))
    }
}
