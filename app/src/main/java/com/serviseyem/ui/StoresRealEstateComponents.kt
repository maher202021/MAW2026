package com.serviseyem

import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val sharedBase64BitmapCache = LruCache<String, ImageBitmap>(40)

@Composable
fun rememberBase64Bitmap(base64Str: String): ImageBitmap? {
    val isValidBase64 = base64Str.isNotEmpty() &&
        !base64Str.startsWith("http") &&
        !base64Str.startsWith("content") &&
        !base64Str.startsWith("file")
    if (!isValidBase64) return null

    val cacheKey = "${base64Str.hashCode()}_${base64Str.length}"
    val bitmapState by produceState<ImageBitmap?>(initialValue = sharedBase64BitmapCache.get(cacheKey), key1 = cacheKey) {
        if (value != null) return@produceState
        value = withContext(Dispatchers.Default) {
            try {
                val cleanBase64 = if (base64Str.contains(",")) base64Str.substringAfter(",") else base64Str
                val bytes = android.util.Base64.decode(cleanBase64, android.util.Base64.DEFAULT)
                val decoded = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                if (decoded != null) sharedBase64BitmapCache.put(cacheKey, decoded)
                decoded
            } catch (_: Exception) {
                null
            }
        }
    }
    return bitmapState
}
