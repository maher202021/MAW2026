package com.serviseyem.utils

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.Keep
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

@Keep
data class OfflineVoucher(
    val voucherId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val amount: Double = 0.0,
    val currency: String = "YER",
    val pinDigest: String = "",
    val signature: String = "",
    val nonce: String = "",
    val deviceSeal: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val redeemedAt: Long = 0L,
    val syncedAt: Long = 0L,
    val status: String = "ISSUED" // ISSUED, REDEEMED_LOCAL, SYNCING, SYNCED
) {
    fun toCompactQrPayload(): String {
        return "YS|VP|$voucherId|${amount.toLong()}|$currency|${signature.take(12)}"
    }
}

/**
 * 💳 OfflinePaymentVoucherManager
 * إدارة سندات الدفع الموقعة أوفلاين (QR + PIN) للعمل في المناطق منقطعة الإنترنت
 * مع التحقق التشفيري من التوقيع ورمز الأمان PIN وختم الجهاز HMAC قبل المزامنة مع المحفظة عند عودة الاتصال.
 */
object OfflinePaymentVoucherManager {

    private const val PREF_FILE = "yemen_offline_vouchers_enc"
    private const val KEY_VOUCHERS_JSON = "vouchers_list_json"
    private const val KEY_DEVICE_HMAC_SECRET = "voucher_device_hmac_secret_v1"
    private val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val secureRandom = SecureRandom()
    private val localLock = Any()
    private val syncMutex = Mutex()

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

    private fun constantTimeEquals(a: String, b: String): Boolean {
        return MessageDigest.isEqual(
            a.toByteArray(Charsets.UTF_8),
            b.toByteArray(Charsets.UTF_8)
        )
    }

    private fun getOrCreateDeviceSecret(context: Context): ByteArray {
        val p = prefs(context)
        val existing = p.getString(KEY_DEVICE_HMAC_SECRET, null)
        if (!existing.isNullOrBlank()) {
            return existing.chunked(2).mapNotNull { it.toIntOrNull(16)?.toByte() }.toByteArray()
        }
        val secretBytes = ByteArray(32)
        secureRandom.nextBytes(secretBytes)
        val hex = secretBytes.joinToString("") { "%02x".format(it) }
        p.edit().putString(KEY_DEVICE_HMAC_SECRET, hex).apply()
        return secretBytes
    }

    private fun computeDeviceSeal(
        context: Context,
        voucherId: String,
        senderId: String,
        amount: Double,
        currency: String,
        createdAt: Long,
        pinDigest: String,
        nonce: String,
        signature: String
    ): String {
        val secret = getOrCreateDeviceSecret(context)
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secret, "HmacSHA256"))
        val payload = "YS_SEAL_V2|$voucherId|$senderId|${amount.toLong()}|$currency|$createdAt|$pinDigest|$nonce|$signature"
        val bytes = mac.doFinal(payload.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }.uppercase()
    }

    fun computePinDigest(voucherId: String, pin: String): String {
        return sha256Hex("YEMEN_PIN::$voucherId::${pin.trim()}")
    }

    fun computeSignature(
        voucherId: String,
        senderId: String,
        amount: Double,
        currency: String,
        createdAt: Long,
        pinDigest: String,
        nonce: String = ""
    ): String {
        val raw = if (nonce.isNotBlank()) {
            "YS_VOUCHER_V2|$voucherId|$senderId|${amount.toLong()}|$currency|$createdAt|$pinDigest|$nonce"
        } else {
            "YS_VOUCHER_V1|$voucherId|$senderId|${amount.toLong()}|$currency|$createdAt|$pinDigest"
        }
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
        if (amount <= 0.0 || amount.isNaN() || amount.isInfinite()) {
            return Result.failure(IllegalArgumentException("يجب أن يكون المبلغ أكبر من الصفر"))
        }
        if (pin.trim().length < 4) {
            return Result.failure(IllegalArgumentException("يجب إدخال رمز PIN من 4 أرقام على الأقل"))
        }

        val id = "VP-${UUID.randomUUID().toString().take(8).uppercase()}"
        val ts = System.currentTimeMillis()
        val cur = currency.uppercase().ifBlank { "YER" }
        val nonceBytes = ByteArray(8)
        secureRandom.nextBytes(nonceBytes)
        val nonce = nonceBytes.joinToString("") { "%02X".format(it) }
        val pinHash = computePinDigest(id, pin)
        val sig = computeSignature(id, senderId, amount, cur, ts, pinHash, nonce)
        val seal = computeDeviceSeal(context, id, senderId, amount, cur, ts, pinHash, nonce, sig)

        val voucher = OfflineVoucher(
            voucherId = id,
            senderId = senderId,
            senderName = senderName.ifBlank { "عميل دليل اليمن" },
            amount = amount,
            currency = cur,
            pinDigest = pinHash,
            signature = sig,
            nonce = nonce,
            deviceSeal = seal,
            createdAt = ts,
            status = "ISSUED"
        )

        synchronized(localLock) {
            val list = getAllVouchers(context).toMutableList()
            list.add(0, voucher)
            saveVouchers(context, list)
        }
        return Result.success(voucher)
    }

    fun verifyAndRedeemOfflineVoucher(
        context: Context,
        voucherId: String,
        enteredPin: String
    ): Result<OfflineVoucher> {
        val cleanId = voucherId.trim().uppercase()
        synchronized(localLock) {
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
            if (!constantTimeEquals(expectedPinHash, voucher.pinDigest)) {
                return Result.failure(SecurityException("رمز الأمان (PIN) غير صحيح"))
            }
            val expectedSig = computeSignature(
                voucher.voucherId,
                voucher.senderId,
                voucher.amount,
                voucher.currency,
                voucher.createdAt,
                voucher.pinDigest,
                voucher.nonce
            )
            if (!constantTimeEquals(expectedSig, voucher.signature)) {
                return Result.failure(SecurityException("توقيع السند الرقمي تالف أو غير صالح"))
            }
            if (voucher.deviceSeal.isNotBlank() || voucher.nonce.isNotBlank()) {
                val expectedSeal = computeDeviceSeal(
                    context = context,
                    voucherId = voucher.voucherId,
                    senderId = voucher.senderId,
                    amount = voucher.amount,
                    currency = voucher.currency,
                    createdAt = voucher.createdAt,
                    pinDigest = voucher.pinDigest,
                    nonce = voucher.nonce,
                    signature = voucher.signature
                )
                if (!constantTimeEquals(expectedSeal, voucher.deviceSeal)) {
                    return Result.failure(SecurityException("ختم الأمان المحلي للسند غير متطابق أو تعرض للتعديل"))
                }
            }

            val updated = voucher.copy(
                status = "REDEEMED_LOCAL",
                redeemedAt = System.currentTimeMillis()
            )
            list[idx] = updated
            saveVouchers(context, list)
            return Result.success(updated)
        }
    }

    suspend fun syncRedeemedVouchersToCloud(context: Context, walletManager: WalletManager, recipientWalletId: String): Int {
        return syncMutex.withLock {
            val candidates = synchronized(localLock) {
                val current = getAllVouchers(context).toMutableList()
                val pending = mutableListOf<OfflineVoucher>()
                var changed = false
                current.forEachIndexed { idx, v ->
                    if (v.status == "REDEEMED_LOCAL") {
                        val locked = v.copy(status = "SYNCING")
                        current[idx] = locked
                        pending.add(locked)
                        changed = true
                    }
                }
                if (changed) saveVouchers(context, current)
                pending
            }

            var syncedCount = 0
            for (v in candidates) {
                val res = walletManager.deposit(
                    walletId = recipientWalletId,
                    amount = v.amount,
                    currency = v.currency,
                    note = "تحصيل سند أوفلاين #${v.voucherId}",
                    paymentMethod = "OFFLINE_QR_PIN"
                )
                synchronized(localLock) {
                    val latest = getAllVouchers(context).toMutableList()
                    val idx = latest.indexOfFirst { it.voucherId == v.voucherId }
                    if (idx != -1) {
                        if (res.isSuccess) {
                            latest[idx] = latest[idx].copy(
                                status = "SYNCED",
                                syncedAt = System.currentTimeMillis()
                            )
                            syncedCount++
                        } else {
                            latest[idx] = latest[idx].copy(status = "REDEEMED_LOCAL")
                        }
                        saveVouchers(context, latest)
                    }
                }
            }
            syncedCount
        }
    }

    fun getAllVouchers(context: Context): List<OfflineVoucher> {
        synchronized(localLock) {
            val json = prefs(context).getString(KEY_VOUCHERS_JSON, null) ?: return emptyList()
            return try {
                val type = Types.newParameterizedType(List::class.java, OfflineVoucher::class.java)
                moshi.adapter<List<OfflineVoucher>>(type).fromJson(json) ?: emptyList()
            } catch (_: Exception) {
                emptyList()
            }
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
