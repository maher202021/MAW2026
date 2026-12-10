package com.serviseyem.utils

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 🚨 RuralEmergencySosManager
 * وضع الطوارئ الريفية عبر SMS بدون إنترنت:
 * 1. عرض آخر موقع GPS معروف بدقة 6 منازل عشرية.
 * 2. إرسال استغاثة SOS مباشرة عبر الرسائل النصية SMS بدلاً من الإنترنت.
 */
object RuralEmergencySosManager {

    data class EmergencyPacket(
        val latitude: Double,
        val longitude: Double,
        val nearestTown: String,
        val userPhone: String = "",
        val timestamp: Long = System.currentTimeMillis()
    )

    fun sendEmergencySms(
        context: Context,
        emergencyNumber: String = "199",
        packet: EmergencyPacket,
        onSuccess: () -> Unit = {}
    ) {
        val hasCoords = packet.latitude in -90.0..90.0 &&
            packet.longitude in -180.0..180.0 &&
            !(packet.latitude == 0.0 && packet.longitude == 0.0)

        val formattedCoords = if (hasCoords) {
            String.format(Locale.US, "%.6f, %.6f", packet.latitude, packet.longitude)
        } else {
            "غير متوفرة (GPS قيد التحديد)"
        }

        val timeText = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(packet.timestamp))
        val cleanTown = packet.nearestTown.trim().ifBlank { "غير محددة" }
        val cleanPhone = packet.userPhone.trim()

        val message = buildString {
            appendLine("🚨 بلاغ نجدة طارئ (تطبيق خدمات اليمن)")
            appendLine("الإحداثيات (تعمل بدون إنترنت): $formattedCoords")
            appendLine("أقرب منطقة: $cleanTown")
            if (cleanPhone.isNotEmpty()) {
                appendLine("هاتف المبلّغ: $cleanPhone")
            }
            if (hasCoords) {
                val latStr = String.format(Locale.US, "%.6f", packet.latitude)
                val lngStr = String.format(Locale.US, "%.6f", packet.longitude)
                appendLine("رابط الخريطة: https://maps.google.com/?q=$latStr,$lngStr")
            }
            appendLine("الوقت: $timeText")
            append("يرجى النجدة العاجلة، الهاتف خارج تغطية الإنترنت.")
        }

        try {
            val smsIntent = Intent(Intent.ACTION_VIEW).apply {
                data = Uri.parse("smsto:$emergencyNumber")
                putExtra("sms_body", message)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(smsIntent)
            onSuccess()
        } catch (e: Exception) {
            Toast.makeText(context, "فشل فتح تطبيق الرسائل للنجدة", Toast.LENGTH_SHORT).show()
        }
    }
}
