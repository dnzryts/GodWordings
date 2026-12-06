package com.biblewordings.app.share

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.biblewordings.app.data.Scene
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.sin

/** Draws shareable 1080×1350 picture cards for verses and stories (good for WhatsApp status). */
object ShareImage {
    private const val W = 1080
    private const val H = 1350

    private fun sky(scene: Scene): IntArray = when (scene) {
        Scene.SUNRISE -> intArrayOf(0xFF3B2A6E.toInt(), 0xFFE86F5A.toInt(), 0xFFFFC46B.toInt())
        Scene.MOUNTAINS -> intArrayOf(0xFF1F4E79.toInt(), 0xFF4F81B0.toInt(), 0xFF9CC3E0.toInt())
        Scene.SEA -> intArrayOf(0xFF0E3B5C.toInt(), 0xFF2B7DA8.toInt(), 0xFF7FC0DE.toInt())
        Scene.NIGHT -> intArrayOf(0xFF05081C.toInt(), 0xFF1B2152.toInt(), 0xFF3A3F7A.toInt())
        Scene.MEADOW -> intArrayOf(0xFF3E8FB0.toInt(), 0xFF7EC8E3.toInt(), 0xFF8BC34A.toInt())
    }

    private fun layout(text: String, paint: TextPaint, width: Int, spacing: Float = 1.25f): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_CENTER).setLineSpacing(0f, spacing).build()

    /** Shrinks the font until the text fits [maxHeight]. */
    private fun fitted(text: String, paint: TextPaint, width: Int, maxHeight: Int, start: Float, min: Float): StaticLayout {
        var size = start
        while (true) {
            paint.textSize = size
            val l = layout(text, paint, width)
            if (l.height <= maxHeight || size <= min) return l
            size -= 4f
        }
    }

    private fun Canvas.drawCentered(l: StaticLayout, top: Float) {
        save(); translate((W - l.width) / 2f, top); l.draw(this); restore()
    }

    private fun footer(c: Canvas) {
        val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(200, 255, 255, 255); textSize = 30f; textAlign = Paint.Align.CENTER }
        c.drawText("📖 Bible Wordings", W / 2f, H - 56f, p)
    }

    suspend fun verseCard(context: Context, text: String, ref: String, scene: Scene, tamil: Boolean): Uri = withContext(Dispatchers.Default) {
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val colors = sky(scene)
        c.drawRect(0f, 0f, W.toFloat(), H.toFloat(), Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, H.toFloat(), colors, null, Shader.TileMode.CLAMP)
        })
        // soft light + hills
        c.drawCircle(W * 0.5f, H * 0.78f, W * 0.55f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(W * 0.5f, H * 0.78f, W * 0.55f, Color.argb(150, 255, 240, 200), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        })
        fun hill(base: Float, amp: Float, freq: Float, phase: Float, color: Int) {
            val path = Path().apply {
                moveTo(0f, H.toFloat()); lineTo(0f, base)
                var x = 0f
                while (x <= W) { lineTo(x, base - amp * sin(x / W * freq * Math.PI.toFloat() + phase)); x += 12f }
                lineTo(W.toFloat(), H.toFloat()); close()
            }
            c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
        }
        hill(H * 0.86f, H * 0.03f, 2f, 0.4f, Color.argb(120, 0, 0, 0))
        hill(H * 0.92f, H * 0.025f, 3f, 1.6f, Color.argb(160, 0, 0, 0))
        c.drawRect(0f, 0f, W.toFloat(), H.toFloat(), Paint().apply { color = Color.argb(70, 0, 0, 0) })

        val body = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = if (tamil) Typeface.DEFAULT else Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            setShadowLayer(8f, 0f, 2f, Color.argb(120, 0, 0, 0))
        }
        val main = fitted("“$text”", body, W - 160, 820, if (tamil) 54f else 62f, 30f)
        val refPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 40f; typeface = Typeface.DEFAULT_BOLD
            setShadowLayer(8f, 0f, 2f, Color.argb(120, 0, 0, 0))
        }
        val refL = layout("— $ref", refPaint, W - 160)
        val total = main.height + 48 + refL.height
        val top = (H - total) / 2f - 40f
        c.drawCentered(main, top)
        c.drawCentered(refL, top + main.height + 48)
        footer(c)
        save(context, bmp, "verse")
    }

    suspend fun storyCard(context: Context, imageAsset: String, title: String, keyText: String, keyRef: String, tamil: Boolean): Uri =
        withContext(Dispatchers.Default) {
            val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            c.drawColor(Color.BLACK)
            context.assets.open(imageAsset).use { BitmapFactory.decodeStream(it) }?.let { img ->
                // centre-crop to fill the card
                val scale = maxOf(W / img.width.toFloat(), H / img.height.toFloat())
                val sw = (W / scale).toInt(); val sh = (H / scale).toInt()
                val sx = (img.width - sw) / 2; val sy = (img.height - sh) / 2
                c.drawBitmap(img, Rect(sx, sy, sx + sw, sy + sh), RectF(0f, 0f, W.toFloat(), H.toFloat()), Paint(Paint.FILTER_BITMAP_FLAG))
            }
            c.drawRect(0f, 0f, W.toFloat(), H.toFloat(), Paint().apply {
                shader = LinearGradient(0f, H * 0.35f, 0f, H.toFloat(),
                    intArrayOf(Color.TRANSPARENT, Color.argb(235, 0, 0, 0)), null, Shader.TileMode.CLAMP)
            })
            val titleP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; typeface = Typeface.DEFAULT_BOLD }
            val titleL = fitted(title, titleP, W - 140, 220, 62f, 40f)
            val keyP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(240, 255, 255, 255)
                typeface = if (tamil) Typeface.DEFAULT else Typeface.create(Typeface.SERIF, Typeface.ITALIC)
            }
            val keyL = fitted("“$keyText”", keyP, W - 160, 360, if (tamil) 38f else 42f, 26f)
            val refP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 34f; typeface = Typeface.DEFAULT_BOLD }
            val refL = layout("— $keyRef", refP, W - 160)
            var y = H - 130f - refL.height - 24 - keyL.height - 36 - titleL.height
            c.drawCentered(titleL, y); y += titleL.height + 36
            c.drawCentered(keyL, y); y += keyL.height + 24
            c.drawCentered(refL, y)
            footer(c)
            save(context, bmp, "story")
        }

    private suspend fun save(context: Context, bmp: Bitmap, prefix: String): Uri = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        dir.listFiles()?.filter { it.name.startsWith(prefix) }?.forEach { it.delete() }
        val f = File(dir, "$prefix-${System.currentTimeMillis()}.png")
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        uriFor(context, f)
    }

    fun uriFor(context: Context, f: File): Uri = FileProvider.getUriForFile(context, context.packageName + ".files", f)

    fun shareFile(context: Context, uri: Uri, mime: String, text: String? = null) {
        val send = Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        if (text != null) send.putExtra(Intent.EXTRA_TEXT, text)
        context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
