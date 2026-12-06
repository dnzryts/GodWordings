package com.biblewordings.app.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private object ImageCache {
    private val cache = LruCache<String, ImageBitmap>(24)
    fun get(path: String): ImageBitmap? = cache.get(path)
    fun load(ctx: Context, path: String): ImageBitmap? = runCatching {
        ctx.assets.open(path).use { BitmapFactory.decodeStream(it) }?.asImageBitmap()
    }.getOrNull()?.also { cache.put(path, it) }
}

/** Shows an image bundled in assets/, decoded off the main thread and cached. */
@Composable
fun AssetImage(
    path: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val ctx = LocalContext.current
    val bmp by produceState(ImageCache.get(path), path) {
        if (value == null) value = withContext(Dispatchers.IO) { ImageCache.load(ctx, path) }
    }
    val b = bmp
    if (b != null) Image(b, contentDescription, modifier, contentScale = contentScale)
    else Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant))
}
