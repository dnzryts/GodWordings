package com.biblewordings.app.share

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.graphics.Shadow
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
import com.biblewordings.app.ui.drawScenePicture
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

    /** The card's lettering fonts (loaded by the screen that shares; null = the phone's own fonts). */
    class CardFonts(val script: FontFamily, val serif: FontFamily, val serifItalic: FontFamily)

    private fun lum(c: Color) = 0.299f * c.red + 0.587f * c.green + 0.114f * c.blue

    /** Average brightness (0–1) of part of a picture. */
    private fun ImageBitmap.brightness(x: Int, y: Int, w: Int, h: Int): Float {
        val x0 = x.coerceIn(0, width - 1); val y0 = y.coerceIn(0, height - 1)
        val ww = w.coerceIn(1, width - x0); val hh = h.coerceIn(1, height - y0)
        val map = toPixelMap(x0, y0, ww, hh)
        var sum = 0f; var n = 0
        var j = 0
        while (j < hh) { var i = 0; while (i < ww) { sum += lum(map[i, j]); n++; i += 6 }; j += 6 }
        return if (n == 0) 0.5f else sum / n
    }

    /** Is the logo one dark colour (or one light colour)? Then it can switch to white/dark to suit the background. */
    private fun ImageBitmap.monoTone(): Boolean? {
        val map = toPixelMap()
        var sum = 0f; var sat = 0f; var n = 0
        var j = 0
        while (j < height) { var i = 0; while (i < width) {
            val c = map[i, j]
            if (c.alpha > 0.5f) { sum += lum(c); sat += maxOf(c.red, c.green, c.blue) - minOf(c.red, c.green, c.blue); n++ }
            i += 3 }; j += 3 }
        if (n < 20 || sat / n > 0.22f) return null
        val l = sum / n
        return if (l < 0.45f) true else if (l > 0.7f) false else null   // true = dark logo, false = light logo
    }

    private fun DrawScope.image(img: ImageBitmap, x: Float, y: Float, w: Float, h: Float, tint: Color? = null) = drawImage(
        img, srcOffset = androidx.compose.ui.unit.IntOffset.Zero, srcSize = IntSize(img.width, img.height),
        dstOffset = androidx.compose.ui.unit.IntOffset(x.toInt(), y.toInt()), dstSize = IntSize(w.toInt(), h.toInt()),
        colorFilter = tint?.let { androidx.compose.ui.graphics.ColorFilter.tint(it, androidx.compose.ui.graphics.BlendMode.SrcIn) },
    )

    /**
     * A verse picture. With the church's [background] photo, [logo], [pastor] photo and [design] it becomes the
     * church's own card (like the ones churches post on Instagram). [story] = 1080×1920 for stories / status,
     * otherwise 1080×1350 (feed post).
     */
    fun verseCard(
        tm: TextMeasurer, text: String, ref: String, scene: Scene, tamil: Boolean,
        background: ImageBitmap? = null, logo: ImageBitmap? = null, church: String = "", story: Boolean = false,
        pastor: ImageBitmap? = null, design: com.biblewordings.app.community.CardDesign = com.biblewordings.app.community.CardDesign(),
        fonts: CardFonts? = null,
    ): String = save(verseCardImage(tm, text, ref, scene, tamil, background, logo, church, story, pastor, design, fonts), "verse")

    /** The verse card as a picture (for previews); [verseCard] saves it for sharing. */
    fun verseCardImage(
        tm: TextMeasurer, text: String, ref: String, scene: Scene, tamil: Boolean,
        background: ImageBitmap? = null, logo: ImageBitmap? = null, church: String = "", story: Boolean = false,
        pastor: ImageBitmap? = null, design: com.biblewordings.app.community.CardDesign = com.biblewordings.app.community.CardDesign(),
        fonts: CardFonts? = null,
    ): ImageBitmap {
        val h = if (story) 1920f else H
        val img = ImageBitmap(W.toInt(), h.toInt())
        val canvas = Canvas(img)
        val size = Size(W, h)

        // 1. Background.
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, canvas, size) {
            if (background != null) cover(background, h)
            // The same picture as the verse card on the Today page.
            else drawScenePicture(scene)
        }

        // 2. Layout: pastor photo in a bottom corner, logo at the top or bottom, the verse in between.
        val photoSide = if (pastor != null) design.photo else "none"
        val frame = design.frame
        var pw = 0f; var ph = 0f
        if (photoSide != "none" && pastor != null) {
            if (frame == "circle") { ph = if (story) 250f else 230f; pw = ph }   // a small, neat portrait
            else {
                val aspect = pastor.width.toFloat() / pastor.height
                ph = h * (if (story) 0.26f else 0.30f); pw = ph * aspect
                if (pw > W * 0.6f) { pw = W * 0.6f; ph = pw / aspect }
            }
        }
        val edge = when (frame) { "circle" -> 56f; "fade" -> 0f; else -> 20f }
        val photoX = if (photoSide == "left") edge else W - pw - edge
        val photoY = h - ph - (if (frame == "circle") (if (story) 110f else 56f) else 0f)

        var lw = 0f; var lh = 0f; var lx = 0f; var ly = 0f
        val logoTop = design.logo != "bottom"
        if (logo != null) {
            val aspect = logo.width.toFloat() / logo.height
            val maxW = if (logoTop) 460f else 330f
            val maxH = if (logoTop) (if (aspect > 1.4f) 200f else 170f) else 150f
            lw = minOf(maxW, maxH * aspect); lh = lw / aspect
            if (logoTop) { lx = (W - lw) / 2f; ly = if (story) 150f else 60f }
            else {
                lx = when (photoSide) { "right" -> 50f; "left" -> W - lw - 50f; else -> (W - lw) / 2f }
                ly = h - lh - 60f
            }
        }
        val nameOnly = logo == null && church.isNotBlank()
        val textTop = when {
            logo != null && logoTop -> ly + lh + 60f
            nameOnly -> (if (story) 260f else 170f)
            else -> if (story) 260f else 130f
        }
        val textBottom = h - maxOf(if (ph > 0) (if (frame == "circle") ph + 70f else ph * 0.78f) else 0f, if (logo != null && !logoTop) lh + 110f else 0f, 130f)

        // 3. Text colour from how bright the background is behind the verse.
        val behindText = img.brightness(90, textTop.toInt(), (W - 180).toInt(), (textBottom - textTop).toInt())
        val darkText = design.ink == "auto" && background != null && behindText > 0.62f
        val gold = Color(0xFFF6C945)
        val ink = when {
            darkText -> Color(0xFF2A2018)
            design.ink == "gold" -> gold
            else -> Color.White
        }
        // Light letters: a light shadow plus a soft dark glow behind the text block (no heavy outline: it blurs thin letters).
        val outline = false
        val glow = if (darkText) Shadow(Color.White.copy(alpha = 0.5f), Offset(0f, 0f), 10f)
            else Shadow(Color.Black.copy(alpha = 0.55f), Offset(0f, 2f), 8f)
        // Semi-bold reads as "bold" without filling in the delicate letter shapes.
        val weight = if (design.bold) FontWeight.SemiBold else FontWeight.Medium
        val goldBrush = if (ink == gold) Brush.verticalGradient(listOf(Color(0xFFFFE9A8), Color(0xFFE8B84A))) else null

        val lettering = when {
            tamil -> "tamil"
            design.lettering == "script" && text.length > 170 -> "elegant"
            else -> design.lettering
        }
        val verseStyle = (when (lettering) {
            "tamil" -> TextStyle(color = ink, textAlign = TextAlign.Center, shadow = glow, fontFamily = FontFamily.Default, fontWeight = weight)
            "script" -> TextStyle(color = ink, textAlign = TextAlign.Center, shadow = glow, fontFamily = fonts?.script ?: FontFamily.Cursive)
            "elegant" -> TextStyle(color = ink, textAlign = TextAlign.Center, shadow = glow, fontFamily = fonts?.serifItalic ?: FontFamily.Serif,
                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic, fontWeight = weight)
            else -> TextStyle(color = ink, textAlign = TextAlign.Center, shadow = glow, fontFamily = FontFamily.Serif, fontWeight = weight)
        }).let { st -> if (goldBrush != null) st.merge(TextStyle(brush = goldBrush)) else st }
        val (start, min) = when (lettering) { "script" -> 92f to 44f; "elegant" -> 70f to 32f; "tamil" -> 50f to 24f; else -> 58f to 24f }
        // The reference in refined small capitals between two thin lines (drawn below).
        val refText = if (tamil) ref else ref.uppercase()
        val refInk = if (ink == gold) Color(0xFFF0CD78) else ink.copy(alpha = 0.95f)
        val refL = tm.m(refText, TextStyle(color = refInk, fontSize = (if (tamil) 32 else 34).sp, fontWeight = FontWeight.SemiBold, shadow = glow,
            textAlign = TextAlign.Center, letterSpacing = (if (tamil) 1 else 4).sp, fontFamily = if (tamil) FontFamily.Default else fonts?.serif ?: FontFamily.Serif), (W - 360).toInt())
        val quoted = if (lettering == "script") "\"$text\"" else "“$text”"
        val main = fit(tm, quoted, verseStyle, (W - 180).toInt(), (textBottom - textTop - 34 - refL.size.height).toInt(), start, min)

        val logoTone = logo?.monoTone()
        val behindLogo = if (logo != null) img.brightness(lx.toInt(), ly.toInt(), lw.toInt(), lh.toInt()) else 0f

        // 4. Everything on top of the background.
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, canvas, size) {
            if (!darkText) {
                // A soft dark glow behind the verse, so light letters read on any photo without a heavy outline.
                val c = Offset(W / 2f, (textTop + textBottom) / 2f)
                drawRect(Brush.radialGradient(0f to Color.Black.copy(alpha = if (background != null) 0.42f else 0.25f),
                    0.55f to Color.Black.copy(alpha = if (background != null) 0.22f else 0.12f), 1f to Color.Transparent,
                    center = c, radius = W * 0.62f))
            }
            if (logo != null) {
                // One-colour logos switch to white on dark photos and dark on light ones; colourful logos stay as they are.
                val tint = when (logoTone) {
                    true -> if (behindLogo < 0.45f) Color.White else null
                    false -> if (behindLogo > 0.6f) Color(0xFF2A2018) else null
                    else -> null
                }
                image(logo, lx, ly, lw, lh, tint)
            } else if (nameOnly) {
                val n = tm.m(church, TextStyle(color = ink, fontSize = 34.sp, fontWeight = FontWeight.SemiBold, shadow = glow,
                    textAlign = TextAlign.Center, letterSpacing = 2.sp, fontFamily = fonts?.serif ?: FontFamily.Serif), (W - 200).toInt())
                centered(n, if (story) 170f else 80f)
            }
            val block = main.size.height + 34 + refL.size.height
            val top = textTop + max(0f, (textBottom - textTop - block) / 2f)
            fun outlined(r: TextLayoutResult, y: Float, width: Float) {
                val at = Offset((W - r.size.width) / 2f, y)
                if (outline) drawText(r, color = Color(0xE61C120A), topLeft = at,
                    drawStyle = androidx.compose.ui.graphics.drawscope.Stroke(width = width, join = androidx.compose.ui.graphics.StrokeJoin.Round))
                drawText(r, topLeft = at)
            }
            outlined(main, top, if (lettering == "script") 7f else 6f)
            val refY = top + main.size.height + 34
            outlined(refL, refY, 5f)
            // Thin lines either side of the reference.
            val lineY = refY + refL.size.height / 2f
            val half = refL.size.width / 2f
            drawLine(refInk.copy(alpha = 0.8f), Offset(W / 2f - half - 90f, lineY), Offset(W / 2f - half - 28f, lineY), strokeWidth = 2f)
            drawLine(refInk.copy(alpha = 0.8f), Offset(W / 2f + half + 28f, lineY), Offset(W / 2f + half + 90f, lineY), strokeWidth = 2f)
            if (pastor != null && photoSide != "none") when (frame) {
                "circle" -> {
                    // A round portrait: the top-centre square of the photo (where faces usually are), with a white ring.
                    val side = minOf(pastor.width, pastor.height)
                    val sx = (pastor.width - side) / 2
                    val sy = if (pastor.height > pastor.width) ((pastor.height - side) * 0.15f).toInt() else 0
                    val r = pw / 2f
                    val center = Offset(photoX + r, photoY + r)
                    // Soft glow, a thin warm-gold ring and a fine light inner line.
                    drawCircle(Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.38f), Color.Transparent), center + Offset(0f, 8f), r + 34f), r + 34f, center + Offset(0f, 8f))
                    drawCircle(Brush.linearGradient(listOf(Color(0xFFF7E3A1), Color(0xFFC9973F), Color(0xFFF3D98B), Color(0xFFB07D2E)),
                        start = center - Offset(r, r), end = center + Offset(r, r)), r + 8f, center)
                    drawCircle(Color.White.copy(alpha = 0.85f), r + 1.5f, center)
                    clipPath(Path().apply { addOval(androidx.compose.ui.geometry.Rect(center, r)) }) {
                        drawImage(pastor, srcOffset = androidx.compose.ui.unit.IntOffset(sx, sy), srcSize = IntSize(side, side),
                            dstOffset = androidx.compose.ui.unit.IntOffset(photoX.toInt(), photoY.toInt()), dstSize = IntSize(pw.toInt(), ph.toInt()))
                    }
                }
                "fade" -> {
                    // Soft edges: the photo fades into the background.
                    val rect = androidx.compose.ui.geometry.Rect(photoX, photoY, photoX + pw, photoY + ph)
                    drawContext.canvas.saveLayer(rect, androidx.compose.ui.graphics.Paint())
                    image(pastor, photoX, photoY, pw, ph)
                    val c = Offset(photoX + pw / 2f, photoY + ph * 0.55f)
                    drawRect(
                        Brush.radialGradient(0f to Color.Black, 0.62f to Color.Black, 1f to Color.Transparent, center = c, radius = maxOf(pw, ph) * 0.62f),
                        topLeft = rect.topLeft, size = rect.size, blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
                    )
                    drawContext.canvas.restore()
                }
                else -> image(pastor, photoX, photoY, pw, ph)
            }
            if (logo == null && church.isBlank() && pastor == null) footer(tm, h)
        }
        return img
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
