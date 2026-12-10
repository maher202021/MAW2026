package com.serviseyem.navigation

import android.content.Context
import com.serviseyem.utils.ValhallaDownloadManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 📦 ValhallaTileDownloader
 * تفويض موثوق ومباشر إلى ValhallaDownloadManager لإدارة حزم مسارات اليمن بدون إنشاء ملفات فارغة 0 بايت
 */
object ValhallaTileDownloader {

    const val MARKER_FILE_NAME = "is_valhalla_downloaded.txt"
    const val TARGET_ARCHIVE_NAME = "valhalla_tiles.tar"

    /**
     * التحقق الحقيقي من وجود الحزمة بحجم صحيح وعلامة اكتمال
     */
    fun isDownloaded(context: Context): Boolean {
        return ValhallaDownloadManager.isDownloaded(context)
    }

    /**
     * تنزيل الحزمة وفك ضغطها عبر ValhallaDownloadManager مع إرسال نسب التقدم
     */
    suspend fun downloadAndExtractTiles(
        context: Context,
        onProgress: (Int, String) -> Unit
    ): Boolean = withContext(Dispatchers.IO) {
        ValhallaDownloadManager.downloadAndExtractOfflineTiles(context) { progressFraction, statusText ->
            val percent = (progressFraction * 100).toInt().coerceIn(0, 100)
            onProgress(percent, statusText)
        }
    }
}

