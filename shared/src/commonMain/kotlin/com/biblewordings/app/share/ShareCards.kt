package com.biblewordings.app.share

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.biblewordings.app.data.Scene
import com.biblewordings.app.platform.AppFiles
import com.biblewordings.app.platform.Platform
import com.biblewordings.app.platform.Time
import com.biblewordings.app.ui.ImageCache
import kotlin.math.max
import kotlin.math.sin

/** Shareable 1080×1350 picture cards for verses and stories, drawn with Compose (same on Android and iPhone). */
object ShareCards {
    private const val W = 1080f
    private const val H = 1350f

    private fun sky(scene: Scene): List<Color> = when (scene) {
        Scene.SUNRISE -> listOf(Color(0xFF3B2A6E), Color(0xFFE86F5A), Color(0xFFFFC46B))
        Scene.MOUNTAINS -> listOf(Color(0xFF1F4E79), Color(0xFF4F81B0), Color(0xFF9CC3E0))
        Scene.SEA -> listOf(Color(0xFF0E3B5C), Color(0xFF2B7DA8), Color(0xFF7FC0DE))
        Scene.NIGHT -> listOf(Color(0xFF05081C), Color(0xFF1B2152), Color(0xFF3A3F7A))
        Scene.MEADOW -> listOf(Color(0xFF3E8FB0), Color(0xFF7EC8E3), Color(0xFF8BC34A))
    }

    private fun draw(height: Float = H, block: DrawScope.() -> Unit): ImageBitmap {
        val img = ImageBitmap(W.toInt(), height.toInt())
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(img), Size(W, height), block)
        return img
    }

    /** The picture is drawn at 1080 px: text is measured at that scale, not the phone screen's (which made it ~3× too big). */
    private val ONE = Density(1f, fontScale = 1f)

    private fun TextMeasurer.m(text: String, style: TextStyle, width: Int = Int.MAX_VALUE): TextLayoutResult =
        measure(text, style, constraints = Constraints(maxWidth = width), density = ONE, layoutDirection = LayoutDirection.Ltr)

    /** Lays text out at the largest size (down to [min]) that fits [maxHeight]. */
    private fun fit(tm: TextMeasurer, text: String, style: TextStyle, width: Int, maxHeight: Int, start: Float, min: Float): TextLayoutResult {
        var size = start
        while (true) {
            val r = tm.m(text, style.copy(fontSize = size.sp, lineHeight = (size * 1.35f).sp), width)
            if (r.size.height <= maxHeight || size <= min) return r
            size -= 4f
        }
    }

    private fun DrawScope.centered(r: TextLayoutResult, top: Float) = drawText(r, topLeft = Offset((W - r.size.width) / 2f, top))

    private fun DrawScope.footer(tm: TextMeasurer, height: Float = H) {
        val r = tm.m("📖 Bible Wordings", TextStyle(color = Color.White.copy(alpha = 0.75f), fontSize = 28.sp))
        centered(r, height - 80f)
    }

    /** Draws [photo] to fill the whole picture (centre crop). */
    private fun DrawScope.cover(photo: ImageBitmap, height: Float) {
        val scale = max(W / photo.width, height / photo.height)
        val sw = (W / scale).toInt(); val sh = (height / scale).toInt()
        drawImage(photo, srcOffset = androidx.compose.ui.unit.IntOffset((photo.width - sw) / 2, (photo.height - sh) / 2),
            srcSize = IntSize(sw, sh), dstSize = IntSize(W.toInt(), height.toInt()))
    }

    private fun save(img: ImageBitmap, prefix: String): String {
        val path = AppFiles.cachePath("$prefix-${Time.nowMillis()}.png")
        AppFiles.writeBytes(path.removePrefix(AppFiles.dir + "/"), Platform.services.encodePng(img))
        return path
    }

    /**
     * A verse picture. With [background] (the pastor's photo) and [logo]/[church] it becomes the church's
     * branded card. [story] makes it 1080×1920 for Instagram / WhatsApp status; otherwise 1080×1350 (feed post).
     */
    fun verseCard(
        tm: TextMeasurer, text: String, ref: String, scene: Scene, tamil: Boolean,
        background: ImageBitmap? = null, logo: ImageBitmap? = null, church: String = "", story: Boolean = false,
    ): String {
        val h = if (story) 1920f else H
        val img = draw(h) {
            if (background != null) {
                cover(background, h)
                // Darken for readable text: a little overall, more towards the middle and bottom.
                drawRect(Color.Black.copy(alpha = 0.30f))
                drawRect(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.35f), 0.25f to Color.Transparent,
                    0.6f to Color.Black.copy(alpha = 0.25f), 1f to Color.Black.copy(alpha = 0.7f)))
            } else {
                drawRect(Brush.verticalGradient(sky(scene)))
                val c = Offset(W * 0.5f, h * 0.78f)
                drawCircle(Brush.radialGradient(listOf(Color(0x96FFF0C8), Color.Transparent), c, W * 0.55f), W * 0.55f, c)
                fun hill(base: Float, amp: Float, freq: Float, phase: Float, color: Color) {
                    val p = Path().apply {
                        moveTo(0f, h); lineTo(0f, base)
                        var x = 0f
                        while (x <= W) { lineTo(x, base - amp * sin(x / W * freq * kotlin.math.PI.toFloat() + phase)); x += 12f }
                        lineTo(W, h); close()
                    }
                    drawPath(p, color)
                }
                hill(h * 0.86f, h * 0.03f, 2f, 0.4f, Color.Black.copy(alpha = 0.47f))
                hill(h * 0.92f, h * 0.025f, 3f, 1.6f, Color.Black.copy(alpha = 0.63f))
                drawRect(Color.Black.copy(alpha = 0.27f))
            }

            // Church logo and name at the top.
            var headerBottom = 110f
            if (logo != null || church.isNotBlank()) {
                var y = if (story) 150f else 70f
                if (logo != null) {
                    // Keep the logo's own shape (a wide wordmark stays wide) on a soft light panel,
                    // so dark lettering reads on any background.
                    val aspect = logo.width.toFloat() / logo.height
                    val maxW = 440f; val maxH = if (aspect > 1.4f) 190f else 150f
                    val lw = minOf(maxW, maxH * aspect); val lh = lw / aspect
                    val pad = 18f
                    val left = (W - lw) / 2f
                    drawRoundRect(Color(0xF2FFF8EC), Offset(left - pad, y - pad), Size(lw + 2 * pad, lh + 2 * pad),
                        androidx.compose.ui.geometry.CornerRadius(26f, 26f))
                    drawImage(logo, srcOffset = androidx.compose.ui.unit.IntOffset.Zero, srcSize = IntSize(logo.width, logo.height),
                        dstOffset = androidx.compose.ui.unit.IntOffset(left.toInt(), y.toInt()), dstSize = IntSize(lw.toInt(), lh.toInt()))
                    y += lh + pad + 22f
                }
                if (church.isNotBlank()) {
                    val n = tm.m(church, TextStyle(color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center, letterSpacing = 1.sp), (W - 200).toInt())
                    centered(n, y); y += n.size.height
                }
                headerBottom = y + 40f
            }

            val body = TextStyle(color = Color.White, textAlign = TextAlign.Center,
                fontFamily = if (tamil) FontFamily.Default else FontFamily.Serif)
            val refL = tm.m("— $ref", TextStyle(color = Color.White.copy(alpha = 0.9f), fontSize = 34.sp, fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center, letterSpacing = 0.5.sp), (W - 160).toInt())
            // The verse gets the room between the header and the reference/footer.
            val bottomReserve = 150f
            val room = (h - headerBottom - bottomReserve - 40 - refL.size.height).toInt()
            val main = fit(tm, "“$text”", body, (W - 180).toInt(), room, if (tamil) 50f else 58f, 24f)
            val block = main.size.height + 40 + refL.size.height
            val top = max(headerBottom, headerBottom + (h - headerBottom - bottomReserve - block) / 2f)
            centered(main, top)
            centered(refL, top + main.size.height + 40)
            footer(tm, h)
        }
        return save(img, "verse")
    }

    suspend fun storyCard(tm: TextMeasurer, imagePath: String, title: String, keyText: String, keyRef: String, tamil: Boolean): String {
        val photo = ImageCache.load(imagePath)
        val img = draw {
            drawRect(Color.Black)
            if (photo != null) {
                val scale = max(W / photo.width, H / photo.height)
                val sw = (W / scale).toInt(); val sh = (H / scale).toInt()
                drawImage(photo, srcOffset = androidx.compose.ui.unit.IntOffset((photo.width - sw) / 2, (photo.height - sh) / 2),
                    srcSize = IntSize(sw, sh), dstSize = IntSize(W.toInt(), H.toInt()))
            }
            drawRect(Brush.verticalGradient(0.35f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.92f)))
            val w = (W - 160).toInt()
            val titleL = fit(tm, title, TextStyle(color = Color.White, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center), w, 220, 62f, 40f)
            val keyL = fit(tm, "“$keyText”", TextStyle(color = Color.White.copy(alpha = 0.95f), textAlign = TextAlign.Center,
                fontFamily = if (tamil) FontFamily.Default else FontFamily.Serif, fontStyle = if (tamil) FontStyle.Normal else FontStyle.Italic),
                w, 360, if (tamil) 38f else 42f, 26f)
            val refL = tm.m("— $keyRef", TextStyle(color = Color.White.copy(alpha = 0.9f), fontSize = 30.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center), w)
            var y = H - 130f - refL.size.height - 24 - keyL.size.height - 36 - titleL.size.height
            centered(titleL, y); y += titleL.size.height + 36
            centered(keyL, y); y += keyL.size.height + 24
            centered(refL, y)
            footer(tm)
        }
        return save(img, "story")
    }
}
