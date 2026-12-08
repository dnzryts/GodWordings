package com.biblewordings.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.biblewordings.app.data.resBytes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.decodeToImageBitmap

/** Small LRU cache of decoded bundled images. */
internal object ImageCache {
    private val map = LinkedHashMap<String, ImageBitmap>()
    private val order = ArrayList<String>()
    fun get(path: String): ImageBitmap? = map[path]?.also { order.remove(path); order.add(path) }
    fun put(path: String, img: ImageBitmap) {
        map[path] = img; order.remove(path); order.add(path)
        while (order.size > 24) map.remove(order.removeAt(0))
    }
    suspend fun load(path: String): ImageBitmap? = get(path) ?: runCatching {
        withContext(Dispatchers.Default) { resBytes(path).decodeToImageBitmap() }
    }.getOrNull()?.also { put(path, it) }
}

/** Shows an image bundled in composeResources/files/, decoded off the main thread and cached. */
@Composable
fun AssetImage(
    path: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val bmp by produceState(ImageCache.get(path), path) { if (value == null) value = ImageCache.load(path) }
    val b = bmp
    if (b != null) Image(b, contentDescription, modifier, contentScale = contentScale)
    else Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant))
}
