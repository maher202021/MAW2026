package com.serviseyem.utils

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

object PhoneDialerHelper {
    fun dial(context: Context, phone: String) {
        if (phone.isBlank()) {
            Toast.makeText(context, "لا يوجد رقم هاتف", Toast.LENGTH_SHORT).show()
            return
        }
        val sanitized = phone.trim()
            .replace(Regex("[^0-9+*#]"), "")
        if (sanitized.isBlank()) {
            Toast.makeText(context, "رقم الهاتف غير صالح", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val encoded = Uri.encode(sanitized, "+*")
            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$encoded")))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, "لا يمكن فتح تطبيق الاتصال", Toast.LENGTH_SHORT).show()
        }
    }
}
