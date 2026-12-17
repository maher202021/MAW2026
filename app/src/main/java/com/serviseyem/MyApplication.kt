package com.serviseyem

import android.app.Application
import android.os.Bundle
import android.util.Log
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.google.firebase.analytics.FirebaseAnalytics
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@HiltAndroidApp
class MyApplication : Application(), ImageLoaderFactory {

    private val appInitScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    companion object {
        @Volatile
        var instance: MyApplication? = null
            private set

        @Volatile
        private var firebaseAnalytics: FirebaseAnalytics? = null

        @Volatile
        private var isCrashlyticsReady = false

        @JvmStatic
        fun logFirebaseEvent(name: String, params: Bundle) {
            try {
                firebaseAnalytics?.logEvent(name, params)
            } catch (e: Exception) {
                Log.w("MyApplication", "Analytics event failed: ${e.message}")
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        AppCrashDiagnosticsInitializer.installUncaughtExceptionHandler(filesDir)

        firebaseAnalytics = AppFirebaseAndSyncInitializer.initializeFirebaseServices(this)

        // تشغيل مهام التهيئة الثقيلة (قنوات الإشعارات، WorkManager، والملفات) في الخلفية لمنع تجميد شاشة الإقلاع
        appInitScope.launch {
            try {
                initializeCrashlyticsSafely()
            } catch (e: Throwable) {
                Log.w("MyApplication", "Crashlytics init warning: ${e.message}")
            }
            try {
                AppFirebaseAndSyncInitializer.initializeNotificationChannelsAndSync(this@MyApplication)
            } catch (e: Throwable) {
                Log.w("MyApplication", "Notification/Sync init warning: ${e.message}")
            }
            try {
                com.serviseyem.utils.OfflineTileInterceptor.migrateCacheIfNeeded(this@MyApplication)
                com.serviseyem.utils.BundledPacks.installIfNeeded(this@MyApplication)
            } catch (e: Throwable) {
                Log.w("MyApplication", "Offline map asset init warning: ${e.message}")
            }
        }
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.22)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("coil_image_cache"))
                    .maxSizeBytes(100L * 1024 * 1024)
                    .build()
            }
            .respectCacheHeaders(false)
            .crossfade(true)
            .build()
    }

    private fun initializeCrashlyticsSafely() {
        AppCrashDiagnosticsInitializer.initializeCrashlyticsSafely(
            context = this,
            isReady = { isCrashlyticsReady },
            markReady = { isCrashlyticsReady = true }
        )
    }

    /**
     * دالة آمنة لتسجيل الاستثناءات في Crashlytics
     */
    fun recordExceptionSafely(throwable: Throwable) {
        AppCrashDiagnosticsInitializer.recordExceptionSafely(
            throwable = throwable,
            isReady = { isCrashlyticsReady },
            markReady = { isCrashlyticsReady = true }
        )
    }
}
