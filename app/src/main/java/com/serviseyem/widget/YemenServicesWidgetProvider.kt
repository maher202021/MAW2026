package com.serviseyem.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.serviseyem.MainActivity
import com.serviseyem.R
import com.serviseyem.ui.AppScreens

/**
 * 📱 YemenServicesWidgetProvider
 * ودجت شاشة الهاتف الرئيسية السريع:
 * يفتح الخريطة، الطلب العاجل / استغاثة الريف، الحجوزات، أو المجمع التعاوني بنقرة واحدة.
 */
class YemenServicesWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
    }

    companion object {
        internal fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_yemen_services)

            views.setOnClickPendingIntent(
                R.id.widget_btn_map,
                createDeepLinkIntent(context, 1001, AppScreens.MAP_VIEW)
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_urgent,
                createDeepLinkIntent(context, 1002, AppScreens.QUICK_SERVICE_REQUEST)
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_bookings,
                createDeepLinkIntent(context, 1003, AppScreens.BOOKINGS_VIEW)
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_community,
                createDeepLinkIntent(context, 1004, AppScreens.COMMUNITY_HUB)
            )

            try {
                appWidgetManager.updateAppWidget(appWidgetId, views)
            } catch (e: Throwable) {
                android.util.Log.w("YemenWidget", "RemoteViews update skipped or unbound: ${e.message}")
            }
        }

        private fun createDeepLinkIntent(
            context: Context,
            requestCode: Int,
            targetScreen: String
        ): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("target_screen", targetScreen)
            }
            return PendingIntent.getActivity(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
