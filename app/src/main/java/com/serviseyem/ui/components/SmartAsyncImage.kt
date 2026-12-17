package com.serviseyem.ui.components

import android.graphics.BitmapFactory
import android.util.Base64
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.serviseyem.ui.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val base64ImageCache = LruCache<String, ImageBitmap>(48)

/**
 * 🌟 Universal Smart Image Renderer & Optimizer
 * تحسينات الأداء وتوفير البيانات:
 * 1. Memory Cache + Disk Cache Policy لتوفير استهلاك باقة الإنترنت والتحميل السريع
 * 2. Crossfade animations
 * 3. Base64 off-main-thread decoding + LruCache & Attractive placeholder graphics
 */
@Composable
fun SmartAsyncImage(
    model: Any?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    fallbackPlaceholderColor: Color = Color(0xFF1E293B),
    placeholderIconTint: Color = Color.Gray,
    fallbackEmoji: String = "✨"
) {
    val modelStr = (model as? String)?.trim() ?: ""

    val isBase64 = remember(modelStr) {
        modelStr.isNotBlank() &&
                !modelStr.startsWith("http://") &&
                !modelStr.startsWith("https://") &&
                !modelStr.startsWith("content://") &&
                !modelStr.startsWith("file://")
    }

    if (isBase64) {
        val cacheKey = remember(modelStr) { "${modelStr.hashCode()}_${modelStr.length}" }
        val base64Bitmap by produceState<ImageBitmap?>(initialValue = base64ImageCache.get(cacheKey), key1 = cacheKey) {
            if (value != null) return@produceState
            value = withContext(Dispatchers.Default) {
                try {
                    val cleanBase64 = if (modelStr.contains(",")) modelStr.substringAfter(",") else modelStr
                    val bytes = Base64.decode(cleanBase64, Base64.DEFAULT)
                    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                    if (bmp != null) base64ImageCache.put(cacheKey, bmp)
                    bmp
                } catch (_: Exception) {
                    null
                }
            }
        }

        if (base64Bitmap != null) {
            Image(
                bitmap = base64Bitmap!!,
                contentDescription = contentDescription,
                modifier = modifier,
                contentScale = contentScale
            )
        } else {
            DefaultImageFallback(
                modifier = modifier,
                fallbackColor = fallbackPlaceholderColor,
                emoji = fallbackEmoji
            )
        }
    } else if (modelStr.isNotBlank() && (modelStr.startsWith("http://") || modelStr.startsWith("https://") || modelStr.startsWith("content://") || modelStr.startsWith("file://"))) {
        val context = LocalContext.current
        val imageRequest = remember(modelStr) {
            ImageRequest.Builder(context)
                .data(modelStr)
                .crossfade(true)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .networkCachePolicy(CachePolicy.ENABLED)
                .build()
        }

        SubcomposeAsyncImage(
            model = imageRequest,
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale,
            loading = {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(fallbackPlaceholderColor),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = Color(0xFF00E5FF),
                        strokeWidth = 2.dp
                    )
                }
            },
            error = {
                DefaultImageFallback(
                    modifier = Modifier.fillMaxSize(),
                    fallbackColor = fallbackPlaceholderColor,
                    emoji = fallbackEmoji
                )
            }
        )
    } else {
        DefaultImageFallback(
            modifier = modifier,
            fallbackColor = fallbackPlaceholderColor,
            emoji = fallbackEmoji
        )
    }
}

@Composable
private fun DefaultImageFallback(
    modifier: Modifier,
    fallbackColor: Color,
    emoji: String = "✨"
) {
    Box(
        modifier = modifier
            .background(
                Brush.linearGradient(
                    listOf(
                        fallbackColor,
                        fallbackColor.copy(alpha = 0.7f),
                        Color(0xFF0F172A)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = emoji.ifBlank { "🌟" },
            fontSize = 24.sp
        )
    }
}
