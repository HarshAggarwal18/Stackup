package io.github.harshaggarwal18.stackup.ui.components

import android.content.Context
import android.graphics.ImageDecoder
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Decodes bundled WebP pictures off the main thread with the platform decoder (no image library),
 * downscaled to the size needed, and keeps recent ones in a memory cache (1/8 of the heap).
 */
object AssetImages {
    private val cache = object : LruCache<String, ImageBitmap>((Runtime.getRuntime().maxMemory() / 8 / 1024).toInt()) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = (value.width * value.height * 4) / 1024
    }

    suspend fun load(context: Context, path: String, maxEdgePx: Int = 720): ImageBitmap? {
        val key = "$path@$maxEdgePx"
        cache.get(key)?.let { return it }
        return withContext(Dispatchers.IO) {
            try {
                val source = ImageDecoder.createSource(context.assets, path)
                val bmp = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val w = info.size.width
                    val h = info.size.height
                    val edge = maxOf(w, h)
                    if (edge > maxEdgePx) decoder.setTargetSize(w * maxEdgePx / edge, h * maxEdgePx / edge)
                }.asImageBitmap()
                cache.put(key, bmp)
                bmp
            } catch (e: IOException) {
                null
            }
        }
    }
}

@Composable
fun rememberAssetBitmap(path: String, maxEdgePx: Int = 720): ImageBitmap? {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(initialValue = null, path, maxEdgePx) {
        value = AssetImages.load(context, path, maxEdgePx)
    }
    return bitmap
}
