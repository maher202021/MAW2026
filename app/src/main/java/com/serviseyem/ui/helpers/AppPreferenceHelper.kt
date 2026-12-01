package com.serviseyem.ui.helpers

import android.content.Context
import com.serviseyem.ui.*
import android.content.SharedPreferences

/**
 * Helper class to centralize and safely handle SharedPreferences operations across the application.
 */
class AppPreferenceHelper {

    companion object {
        private const val PREFS_YEMEN_SERVICE = "yemen_service_prefs"
        private const val PREFS_APP = "app_prefs"

        private const val KEY_JOIN_REQUEST_PHONE = "join_request_phone"
        private const val KEY_PASSWORD_RECOVERY_WAITING_PHONE = "password_recovery_waiting_phone"
        private const val KEY_IS_ACCOUNT_LOGGED_IN = "is_account_logged_in"
        private const val KEY_READ_NOTIFICATIONS = "read_notifications"
        private const val KEY_USER_THEME_MODE = "user_theme_mode"

        /**
         * 📞 تطبيع أرقام الهواتف اليمنية لتكون موحدة بـ 9 أرقام
         *
         * سلوك الدالة:
         * 1. استخراج الأرقام فقط من النص المدخل.
         * 2. إذا كان النص فارغاً أو أقل من 7 أرقام، يتم إرجاع النص الأصلي كما هو.
         * 3. إذا كان يبدأ بـ 00967، يتم حذفها وإرجاع الباقي.
         * 4. إذا كان يبدأ بـ 967، يتم حذفها وإرجاع الباقي.
         * 5. إذا كان يبدأ بـ 0 وكان طوله 10 أرقام، يتم حذف الصفر الأول.
         * 6. إذا كان الطول النهائي 9 أرقام، يتم إرجاع الأرقام التسعة.
         * 7. إذا كان الطول أكثر من 9، يتم إرجاع آخر 9 أرقام.
         * 8. إذا كان الطول أقل من 9 بعد كل التعديلات، يتم إرجاع النص الأصلي.
         */
        fun normalizePhoneNumber(phone: String): String {
            if (phone.isBlank()) return phone
            val converted = convertArabicDigitsToEnglish(phone)
            val digits = converted.filter { it in '0'..'9' }
            if (digits.length < 7) return phone

            var processed = digits
            if (processed.startsWith("00967")) {
                processed = processed.substring(5)
            } else if (processed.startsWith("967")) {
                processed = processed.substring(3)
            }

            if (processed.startsWith("0") && processed.length == 10) {
                processed = processed.substring(1)
            }

            if (processed.length == 9) {
                return processed
            }

            if (processed.length > 9) {
                return processed.takeLast(9)
            }

            return phone
        }

        private fun convertArabicDigitsToEnglish(input: String): String {
            val arabic = charArrayOf('٠','١','٢','٣','٤','٥','٦','٧','٨','٩','۰','۱','۲','۳','۴','۵','۶','۷','۸','۹')
            val english = charArrayOf('0','1','2','3','4','5','6','7','8','9','0','1','2','3','4','5','6','7','8','9')
            val builder = StringBuilder(input.length)
            for (ch in input) {
                val idx = arabic.indexOf(ch)
                if (idx != -1) {
                    builder.append(english[idx])
                } else {
                    builder.append(ch)
                }
            }
            return builder.toString()
        }
    }

    private fun getYemenServicePrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_YEMEN_SERVICE, Context.MODE_PRIVATE)
    }

    private fun getSecureYemenServicePrefs(context: Context): SharedPreferences {
        return try {
            val masterKey = androidx.security.crypto.MasterKey.Builder(context)
                .setKeyScheme(androidx.security.crypto.MasterKey.KeyScheme.AES256_GCM)
                .build()
            androidx.security.crypto.EncryptedSharedPreferences.create(
                context,
                "yemen_service_secure_prefs",
                masterKey,
                androidx.security.crypto.EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                androidx.security.crypto.EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (_: Throwable) {
            getYemenServicePrefs(context)
        }
    }

    private fun getAppPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_APP, Context.MODE_PRIVATE)
    }

    // --- Join Request Phone ---
    fun getJoinRequestPhone(context: Context): String {
        val stored = getYemenServicePrefs(context).getString(KEY_JOIN_REQUEST_PHONE, "") ?: ""
        if (stored.startsWith("enc::") || stored.startsWith("gcm:") || stored.startsWith("gcmx:")) {
            val decrypted = com.serviseyem.utils.SecurityCryptoUtils.decrypt(stored.removePrefix("enc::"))
            return if (decrypted.isNotBlank() && !decrypted.startsWith("gcm:") && !decrypted.startsWith("gcmx:") && !decrypted.startsWith("enc::")) decrypted else ""
        }
        return stored
    }

    fun setJoinRequestPhone(context: Context, phone: String) {
        if (phone.isBlank()) {
            getYemenServicePrefs(context).edit().remove(KEY_JOIN_REQUEST_PHONE).apply()
            return
        }
        val encrypted = "enc::" + com.serviseyem.utils.SecurityCryptoUtils.encrypt(phone)
        getYemenServicePrefs(context).edit().putString(KEY_JOIN_REQUEST_PHONE, encrypted).apply()
    }

    fun clearJoinRequestPhone(context: Context) {
        getYemenServicePrefs(context).edit().remove(KEY_JOIN_REQUEST_PHONE).apply()
    }

    // --- Password Recovery Waiting Phone ---
    fun getPasswordRecoveryWaitingPhone(context: Context): String {
        val stored = getYemenServicePrefs(context).getString(KEY_PASSWORD_RECOVERY_WAITING_PHONE, "") ?: ""
        if (stored.startsWith("enc::") || stored.startsWith("gcm:") || stored.startsWith("gcmx:")) {
            val decrypted = com.serviseyem.utils.SecurityCryptoUtils.decrypt(stored.removePrefix("enc::"))
            return if (decrypted.isNotBlank() && !decrypted.startsWith("gcm:") && !decrypted.startsWith("gcmx:") && !decrypted.startsWith("enc::")) decrypted else ""
        }
        return stored
    }

    fun setPasswordRecoveryWaitingPhone(context: Context, phone: String) {
        if (phone.isBlank()) {
            getYemenServicePrefs(context).edit().remove(KEY_PASSWORD_RECOVERY_WAITING_PHONE).apply()
            return
        }
        val encrypted = "enc::" + com.serviseyem.utils.SecurityCryptoUtils.encrypt(phone)
        getYemenServicePrefs(context).edit().putString(KEY_PASSWORD_RECOVERY_WAITING_PHONE, encrypted).apply()
    }

    // --- Account Login Status ---
    fun isAccountLoggedIn(context: Context): Boolean {
        val secure = getSecureYemenServicePrefs(context)
        if (secure.contains(KEY_IS_ACCOUNT_LOGGED_IN)) {
            return secure.getBoolean(KEY_IS_ACCOUNT_LOGGED_IN, false)
        }
        val legacy = getYemenServicePrefs(context)
        val legacyLoggedIn = legacy.getBoolean(KEY_IS_ACCOUNT_LOGGED_IN, false)
        if (legacyLoggedIn) {
            secure.edit().putBoolean(KEY_IS_ACCOUNT_LOGGED_IN, true).apply()
            legacy.edit().remove(KEY_IS_ACCOUNT_LOGGED_IN).apply()
        }
        return legacyLoggedIn
    }

    fun setAccountLoggedIn(context: Context, isLoggedIn: Boolean) {
        getSecureYemenServicePrefs(context).edit().putBoolean(KEY_IS_ACCOUNT_LOGGED_IN, isLoggedIn).apply()
        getYemenServicePrefs(context).edit()
            .remove(KEY_IS_ACCOUNT_LOGGED_IN)
            .remove("user_account_type")
            .remove("logged_account_id")
            .apply()
    }

    // --- Notifications Read Status ---
    fun getReadNotificationIds(context: Context): Set<String> {
        return getAppPrefs(context).getStringSet(KEY_READ_NOTIFICATIONS, emptySet())?.toSet() ?: emptySet()
    }

    fun markNotificationAsRead(context: Context, notifId: String, currentRead: MutableSet<String>): Set<String> {
        val updated = currentRead.toMutableSet().apply { add(notifId) }
        getAppPrefs(context).edit().putStringSet(KEY_READ_NOTIFICATIONS, HashSet(updated)).apply()
        return updated
    }

    fun markAllNotificationsAsRead(context: Context, allIds: Set<String>): Set<String> {
        val copy = HashSet(allIds)
        getAppPrefs(context).edit().putStringSet(KEY_READ_NOTIFICATIONS, copy).apply()
        return copy
    }

    fun getUserThemeMode(context: Context): String {
        return getAppPrefs(context).getString(KEY_USER_THEME_MODE, "AUTO") ?: "AUTO"
    }

    fun setUserThemeMode(context: Context, mode: String) {
        getAppPrefs(context).edit().putString(KEY_USER_THEME_MODE, mode).apply()
    }

    /**
     * 📞 تطبيع أرقام الهواتف اليمنية لتكون موحدة بـ 9 أرقام (تابع للنسخة الاستاتيكية)
     */
    fun normalizePhoneNumber(phone: String): String {
        return Companion.normalizePhoneNumber(phone)
    }
}
