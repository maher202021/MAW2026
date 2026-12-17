package com.serviseyem.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

object ImageUtils {
    private fun decodeSampledBitmapFromUri(
        context: Context,
        uri: Uri,
        reqWidth: Int,
        reqHeight: Int
    ): Bitmap? {
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOptions)
        } ?: return null

        val origW = boundsOptions.outWidth
        val origH = boundsOptions.outHeight
        if (origW <= 0 || origH <= 0) return null

        var inSampleSize = 1
        val safeReqW = reqWidth.coerceAtLeast(1)
        val safeReqH = reqHeight.coerceAtLeast(1)
        while ((origW / inSampleSize) > safeReqW * 2 || (origH / inSampleSize) > safeReqH * 2) {
            inSampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply {
            this.inSampleSize = inSampleSize
        }
        return context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        }
    }

    fun uriToBase64(
        context: Context,
        uri: Uri,
        maxWidth: Int = 600,
        quality: Int = 60
    ): String {
        return try {
            val targetMax = maxWidth.coerceAtMost(600)
            val finalQuality = quality.coerceAtMost(60)
            val originalBitmap = decodeSampledBitmapFromUri(context, uri, targetMax, targetMax)
                ?: return ""

            val ratio = if (originalBitmap.height > 0) {
                originalBitmap.width.toFloat() / originalBitmap.height.toFloat()
            } else 1f
            val targetWidth = minOf(targetMax, originalBitmap.width).coerceAtLeast(1)
            val targetHeight = (targetWidth / ratio).toInt().coerceIn(1, targetMax)

            val scaledBitmap = if (originalBitmap.width != targetWidth || originalBitmap.height != targetHeight) {
                Bitmap.createScaledBitmap(originalBitmap, targetWidth, targetHeight, true)
            } else {
                originalBitmap
            }

            val outputStream = ByteArrayOutputStream()
            scaledBitmap.compress(Bitmap.CompressFormat.JPEG, finalQuality, outputStream)

            if (scaledBitmap != originalBitmap && !originalBitmap.isRecycled) {
                originalBitmap.recycle()
            }
            if (!scaledBitmap.isRecycled) scaledBitmap.recycle()

            val bytes = outputStream.toByteArray()
            if (bytes.size > 1.5 * 1024 * 1024) {
                // Hard cap 1.5MB
                return ""
            }

            Base64.encodeToString(bytes, Base64.NO_WRAP)
        } catch (e: Exception) {
            android.util.Log.w("ImageUtils", "Image encode failed: ${e.message}", e)
            ""
        }
    }

    fun uriToCompressedBase64(context: Context, uri: Uri, maxWidth: Int = 600, maxHeight: Int = 600, quality: Int = 60): String {
        return uriToBase64(context, uri, maxWidth, quality)
    }

    suspend fun compressAndOptimizeImage(
        context: Context,
        uri: Uri,
        maxWidth: Int = 800,
        maxHeight: Int = 800,
        quality: Int = 80,
        maxSizeKB: Int = 200
    ): String {
        return withContext(Dispatchers.IO) {
            try {
                val bitmap = decodeSampledBitmapFromUri(context, uri, maxWidth, maxHeight)
                    ?: return@withContext ""

                val scaledBitmap = if (bitmap.width > maxWidth || bitmap.height > maxHeight) {
                    val ratio = minOf(maxWidth.toFloat() / bitmap.width, maxHeight.toFloat() / bitmap.height)
                    Bitmap.createScaledBitmap(
                        bitmap,
                        (bitmap.width * ratio).toInt().coerceAtLeast(1),
                        (bitmap.height * ratio).toInt().coerceAtLeast(1),
                        true
                    )
                } else bitmap

                var currentQuality = quality
                var compressedBytes: ByteArray
                var outputStream: ByteArrayOutputStream

                do {
                    outputStream = ByteArrayOutputStream()
                    scaledBitmap.compress(Bitmap.CompressFormat.JPEG, currentQuality, outputStream)
                    compressedBytes = outputStream.toByteArray()
                    currentQuality -= 10
                } while (compressedBytes.size > maxSizeKB * 1024 && currentQuality >= 20)

                if (scaledBitmap != bitmap && !bitmap.isRecycled) {
                    bitmap.recycle()
                }
                if (!scaledBitmap.isRecycled) scaledBitmap.recycle()

                Base64.encodeToString(compressedBytes, Base64.DEFAULT)
            } catch (e: Exception) {
                android.util.Log.w("ImageUtils", "Image resize/compress failed: ${e.message}", e)
                ""
            }
        }
    }
}

object ImageOptimizationUtils {
    suspend fun compressAndOptimizeImage(
        context: Context,
        uri: Uri,
        maxWidth: Int = 800,
        maxHeight: Int = 800,
        quality: Int = 80,
        maxSizeKB: Int = 200
    ): String {
        return ImageUtils.compressAndOptimizeImage(context, uri, maxWidth, maxHeight, quality, maxSizeKB)
    }
}

fun convertGenericUriToBase64(context: Context, uri: Uri): String {
    return ImageUtils.uriToBase64(context, uri)
}

fun convertBitmapToBase64(bitmap: Bitmap): String {
    return try {
        val outputStream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 75, outputStream)
        Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)
    } catch (e: Exception) {
        ""
    }
}

fun compressAndResizeImageUri(context: Context, uri: Uri, maxDimension: Int = 800, quality: Int = 70): String {
    return ImageUtils.uriToBase64(context, uri, maxDimension, quality)
}
