package com.serviseyem.utils

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.Keep
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.security.MessageDigest
import java.util.UUID

@Keep
data class OfflineVoucher(
    val voucherId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val amount: Double = 0.0,
    val currency: String = "YER",
    val pinDigest: String = "",
    val signature: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val status: String = "ISSUED" // ISSUED, REDEEMED_LOCAL, SYNCED
) {
    fun toCompactQrPayload(): String {
        return "YS|VP|$voucherId|${amount.toLong()}|$currency|${signature.take(12)}"
    }
}

/**
 * 💳 OfflinePaymentVoucherManager
 * إدارة سندات الدفع الموقعة أوفلاين (QR + PIN) للعمل في المناطق منقطعة الإنترنت
 * مع التحقق التشفيري من التوقيع ورمز الأمان PIN قبل المزامنة مع المحفظة عند عودة الاتصال.
 */
object OfflinePaymentVoucherManager {

    private const val PREF_FILE = "yemen_offline_vouchers_enc"
    private const val KEY_VOUCHERS_JSON = "vouchers_list_json"
    private val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

    private fun prefs(context: Context): SharedPreferences {
        return try {
            val masterKey = androidx.security.crypto.MasterKey.Builder(context.applicationContext)
                .setKeyScheme(androidx.security.crypto.MasterKey.KeyScheme.AES256_GCM)
                .build()
            androidx.security.crypto.EncryptedSharedPreferences.create(
                context.applicationContext,
                PREF_FILE,
                masterKey,
                androidx.security.crypto.EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                androidx.security.crypto.EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (_: Throwable) {
            context.applicationContext.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE)
        }
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun computePinDigest(voucherId: String, pin: String): String {
        return sha256Hex("YEMEN_PIN::$voucherId::${pin.trim()}")
    }

    fun computeSignature(voucherId: String, senderId: String, amount: Double, currency: String, createdAt: Long, pinDigest: String): String {
        val raw = "YS_VOUCHER_V1|$voucherId|$senderId|${amount.toLong()}|$currency|$createdAt|$pinDigest"
        return sha256Hex(raw).take(24).uppercase()
    }

    fun createOfflineVoucher(
        context: Context,
        senderId: String,
        senderName: String,
        amount: Double,
        currency: String,
        pin: String
    ): Result<OfflineVoucher> {
        if (amount <= 0.0) return Result.failure(IllegalArgumentException("يجب أن يكون المبلغ أكبر من الصفر"))
        if (pin.trim().length < 4) return Result.failure(IllegalArgumentException("يجب إدخال رمز PIN من 4 أرقام على الأقل"))

        val id = "VP-${UUID.randomUUID().toString().take(8).uppercase()}"
        val ts = System.currentTimeMillis()
        val cur = currency.uppercase().ifBlank { "YER" }
        val pinHash = computePinDigest(id, pin)
        val sig = computeSignature(id, senderId, amount, cur, ts, pinHash)

        val voucher = OfflineVoucher(
            voucherId = id,
            senderId = senderId,
            senderName = senderName.ifBlank { "عميل دليل اليمن" },
            amount = amount,
            currency = cur,
            pinDigest = pinHash,
            signature = sig,
            createdAt = ts,
            status = "ISSUED"
        )

        val list = getAllVouchers(context).toMutableList()
        list.add(0, voucher)
        saveVouchers(context, list)
        return Result.success(voucher)
    }

    fun verifyAndRedeemOfflineVoucher(
        context: Context,
        voucherId: String,
        enteredPin: String
    ): Result<OfflineVoucher> {
        val cleanId = voucherId.trim().uppercase()
        val list = getAllVouchers(context).toMutableList()
        val idx = list.indexOfFirst { it.voucherId.equals(cleanId, ignoreCase = true) }
        if (idx == -1) {
            return Result.failure(IllegalArgumentException("لم يتم العثور على سند برقم $cleanId في الذاكرة المحلية"))
        }
        val voucher = list[idx]
        if (voucher.status != "ISSUED") {
            return Result.failure(IllegalStateException("تم صرف هذا السند مسبقاً (الحالة: ${voucher.status})"))
        }
        val expectedPinHash = computePinDigest(voucher.voucherId, enteredPin)
        if (expectedPinHash != voucher.pinDigest) {
            return Result.failure(SecurityException("رمز الأمان (PIN) غير صحيح"))
        }
        val expectedSig = computeSignature(
            voucher.voucherId,
            voucher.senderId,
            voucher.amount,
            voucher.currency,
            voucher.createdAt,
            voucher.pinDigest
        )
        if (expectedSig != voucher.signature) {
            return Result.failure(SecurityException("توقيع السند الرقمي تالف أو غير صالح"))
        }

        val updated = voucher.copy(status = "REDEEMED_LOCAL")
        list[idx] = updated
        saveVouchers(context, list)
        return Result.success(updated)
    }

    suspend fun syncRedeemedVouchersToCloud(context: Context, walletManager: WalletManager, recipientWalletId: String): Int {
        val list = getAllVouchers(context).toMutableList()
        var syncedCount = 0
        list.forEachIndexed { idx, v ->
            if (v.status == "REDEEMED_LOCAL") {
                val res = walletManager.deposit(
                    walletId = recipientWalletId,
                    amount = v.amount,
                    currency = v.currency,
                    note = "تحصيل سند أوفلاين #${v.voucherId}",
                    paymentMethod = "OFFLINE_QR_PIN"
                )
                if (res.isSuccess) {
                    list[idx] = v.copy(status = "SYNCED")
                    syncedCount++
                }
            }
        }
        if (syncedCount > 0) saveVouchers(context, list)
        return syncedCount
    }

    fun getAllVouchers(context: Context): List<OfflineVoucher> {
        val json = prefs(context).getString(KEY_VOUCHERS_JSON, null) ?: return emptyList()
        return try {
            val type = Types.newParameterizedType(List::class.java, OfflineVoucher::class.java)
            moshi.adapter<List<OfflineVoucher>>(type).fromJson(json) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveVouchers(context: Context, list: List<OfflineVoucher>) {
        try {
            val type = Types.newParameterizedType(List::class.java, OfflineVoucher::class.java)
            val json = moshi.adapter<List<OfflineVoucher>>(type).toJson(list.take(60))
            prefs(context).edit().putString(KEY_VOUCHERS_JSON, json).apply()
        } catch (_: Exception) {}
    }
}
