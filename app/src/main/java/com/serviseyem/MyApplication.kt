package com.serviseyem

import android.app.Application
import android.os.Bundle
import android.util.Log
import com.google.firebase.analytics.FirebaseAnalytics
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@HiltAndroidApp
class MyApplication : Application() {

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
        try {
            org.maplibre.android.MapLibre.getInstance(this)
        } catch (e: Throwable) {
            Log.w("MyApplication", "MapLibre init warning: ${e.message}")
        }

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
