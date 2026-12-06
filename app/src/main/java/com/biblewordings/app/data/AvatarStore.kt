package com.biblewordings.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.min

/** The profile photo, kept as a small square JPEG in private storage. */
object AvatarStore {
    private const val SIZE = 384

    fun file(context: Context) = File(context.applicationContext.filesDir, "avatar.jpg")

    /** Saves a picked image (any size/orientation) as a centred square photo. Returns false if it can't be read. */
    suspend fun saveFromUri(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        val bmp = runCatching {
            if (Build.VERSION.SDK_INT >= 28) {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                    val longest = max(info.size.width, info.size.height)
                    if (longest > SIZE * 3) decoder.setTargetSampleSize(longest / (SIZE * 2))
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                val sample = (max(bounds.outWidth, bounds.outHeight) / (SIZE * 2)).coerceAtLeast(1)
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
                }
            }
        }.getOrNull() ?: return@withContext false
        save(context, bmp)
        true
    }

    suspend fun save(context: Context, source: Bitmap) = withContext(Dispatchers.IO) {
        val side = min(source.width, source.height)
        val square = Bitmap.createBitmap(source, (source.width - side) / 2, (source.height - side) / 2, side, side)
        val scaled = Bitmap.createScaledBitmap(square, SIZE, SIZE, true)
        file(context).outputStream().use { scaled.compress(Bitmap.CompressFormat.JPEG, 88, it) }
    }

    fun delete(context: Context) { file(context).delete() }
}
