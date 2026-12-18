package com.serviseyem.utils

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.Keep
import java.util.UUID
import com.serviseyem.BuildConfig
import com.serviseyem.data.AdminSettingsEntity
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import com.google.firebase.firestore.FirebaseFirestore

@Keep
data class Payment(
    val id: String = UUID.randomUUID().toString(),
    val userId: String = "",
    val amount: Double = 0.0,
    val method: String = "JEEB", // "JEEB", "ALKARIMI", "JAWALY", "YEMENCASH", "BANK", "CASH"
    val currency: String = "YER", // "YER", "USD", "SAR"
    val walletNumber: String = "",
    val accountName: String = "",
    val transferId: String = "",
    val transferPhoto: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Keep
data class PaymentResult(
    val success: Boolean = false,
    val transactionId: String? = null,
    val message: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Keep
data class PaymentVerification(
    val transactionId: String = "",
    val isValid: Boolean = false,
    val status: String = "PENDING", // "VERIFIED", "PENDING", "REJECTED"
    val amount: Double = 0.0,
    val verifiedAt: Long = System.currentTimeMillis()
)

@Keep
data class PaymentConfirmation(
    val transactionId: String = "",
    val isConfirmed: Boolean = false,
    val confirmedBy: String = "SYSTEM",
    val confirmationCode: String = "",
    val confirmedAt: Long = System.currentTimeMillis()
)

@Keep
data class PaymentMethod(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val type: String, // "JEEB", "ALKARIMI", "JAWALY", "YEMENCASH", "BANK", "CASH"
    val iconUrl: String = "",
    val description: String = "",
    val minAmount: Double = 500.0,
    val maxAmount: Double = 5000000.0,
    val isActive: Boolean = true
)

@Keep
data class GatewayConfig(
    val id: String = "", // e.g. "JEEB", "ALKARIMI", "JAWALY", "YEMENCASH"
    val name: String = "",
    val isEnabled: Boolean = false,
    val apiKey: String = "", // Base64 encrypted
    val merchantId: String = "", // Base64 encrypted
    val secret: String = "", // Base64 encrypted
    val endpoint: String = "",
    val description: String = ""
)

/**
 * 💳 PaymentGatewayIntegration
 * Upgraded, highly secure Hybrid Mode FinTech Integration for emerging markets (Yemen & Global).
 * Supports both offline local demo mode and real-time live payment gateways controlled securely by Admin.
 */
class PaymentGatewayIntegration(private val context: Context? = null) {

    private val isPaymentEnabledFromBuild: Boolean = BuildConfig.IS_PAYMENT_ENABLED
    private val activeTransactions = java.util.concurrent.ConcurrentHashMap<String, Payment>()
    private val firestore: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }
    private val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

    private fun getGatewayVaultPrefs(ctx: Context): SharedPreferences {
        return try {
            val masterKey = androidx.security.crypto.MasterKey.Builder(ctx)
                .setKeyScheme(androidx.security.crypto.MasterKey.KeyScheme.AES256_GCM)
                .build()
            val encryptedPrefs = androidx.security.crypto.EncryptedSharedPreferences.create(
                ctx,
                "yemen_gateway_encrypted_vault",
                masterKey,
                androidx.security.crypto.EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                androidx.security.crypto.EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
            val legacyPrefs = ctx.getSharedPreferences("yemen_gateway_secure_vault", Context.MODE_PRIVATE)
            val legacyJson = legacyPrefs.getString("gateways_list_v1", null)
            if (!legacyJson.isNullOrBlank() && encryptedPrefs.getString("gateways_list_v1", null).isNullOrBlank()) {
                encryptedPrefs.edit().putString("gateways_list_v1", legacyJson).apply()
                legacyPrefs.edit().clear().apply()
            }
            encryptedPrefs
        } catch (e: Throwable) {
            throw SecurityException("تعذر فتح الخزنة المشفرة لبوابات الدفع بأمان", e)
        }
    }

    /**
     * 🔐 Retrieve gateway configurations safely from EncryptedSharedPreferences
     */
    fun getGateways(ctx: Context? = context): List<GatewayConfig> {
        val safeCtx = ctx ?: return emptyList()
        val sharedPrefs = getGatewayVaultPrefs(safeCtx)
        val json = sharedPrefs.getString("gateways_list_v1", null) ?: return getDefaultGateways()
        return try {
            val type = Types.newParameterizedType(List::class.java, GatewayConfig::class.java)
            val adapter = moshi.adapter<List<GatewayConfig>>(type)
            adapter.fromJson(json) ?: getDefaultGateways()
        } catch (_: Exception) {
            getDefaultGateways()
        }
    }

    /**
     * 🔐 Encrypt sensitive fields and save gateway config strictly in local EncryptedSharedPreferences,
     * syncing only non-secret gateway metadata (enabled/endpoint) to Firestore.
     */
    fun saveGateway(ctx: Context? = context, config: GatewayConfig) {
        val safeCtx = ctx ?: return
        val list = getGateways(safeCtx).toMutableList()
        list.removeAll { it.id == config.id }

        // Encrypt sensitive fields locally via KeyStore AES-GCM
        val secureConfig = config.copy(
            apiKey = if (config.apiKey.isNotBlank() && !config.apiKey.startsWith("gcm:")) SecurityCryptoUtils.encrypt(config.apiKey) else config.apiKey,
            secret = if (config.secret.isNotBlank() && !config.secret.startsWith("gcm:")) SecurityCryptoUtils.encrypt(config.secret) else config.secret,
            merchantId = if (config.merchantId.isNotBlank() && !config.merchantId.startsWith("gcm:")) SecurityCryptoUtils.encrypt(config.merchantId) else config.merchantId
        )

        list.add(secureConfig)
        saveGatewaysList(safeCtx, list)

        // Sync only non-secret gateway status/metadata to Firestore (never write secret keys to Firestore)
        try {
            val publicGatewayMeta = mapOf(
                "id" to config.id,
                "name" to config.name,
                "isEnabled" to config.isEnabled,
                "endpoint" to config.endpoint,
                "description" to config.description,
                "hasCredentialsConfigured" to (secureConfig.apiKey.isNotBlank() && secureConfig.secret.isNotBlank()),
                "updatedAt" to System.currentTimeMillis()
            )
            firestore.collection("payment_gateways").document(config.id).set(publicGatewayMeta)
        } catch (_: Exception) {}
    }

    /**
     * Delete gateway configuration safely
     */
    fun deleteGateway(ctx: Context? = context, id: String) {
        val safeCtx = ctx ?: return
        val list = getGateways(safeCtx).toMutableList()
        list.removeAll { it.id == id }
        saveGatewaysList(safeCtx, list)

        try {
            firestore.collection("payment_gateways").document(id).delete()
        } catch (_: Exception) {}
    }

    private fun saveGatewaysList(ctx: Context, list: List<GatewayConfig>) {
        val sharedPrefs = getGatewayVaultPrefs(ctx)
        try {
            val type = Types.newParameterizedType(List::class.java, GatewayConfig::class.java)
            val adapter = moshi.adapter<List<GatewayConfig>>(type)
            val json = adapter.toJson(list)
            sharedPrefs.edit().putString("gateways_list_v1", json).apply()
        } catch (_: Exception) {}
    }

    /**
     * Default list of gateways to pre-populate for Yemeni and global merchants
     */
    fun getDefaultGateways(): List<GatewayConfig> {
        return listOf(
            GatewayConfig("JEEB", "بوابة محفظة جيب الكريمي", false, "", "", "", "https://api.karimibank.com/v1/jeeb/pay", "بوابة الدفع الفوري لمحفظة جيب التابعة لبنك الكريمي الإسلامي"),
            GatewayConfig("ALKARIMI", "بوابة الكريمي إكسبرس (حاسب)", false, "", "", "", "https://api.karimibank.com/v1/hasib", "بوابة سداد حاسب الإلكترونية أو الحوالات المباشرة"),
            GatewayConfig("JAWALY", "بوابة محفظة جوالي", false, "", "", "", "https://api.jawaly.com/pay", "بوابة الدفع الإلكتروني لمحفظة جوالي (بنك اليمن والكويت)"),
            GatewayConfig("YEMENCASH", "بوابة يمن كاش الرقمية", false, "", "", "", "https://api.yemencash.com/v1/gateway", "شبكة يمن كاش للمدفوعات السريعة ومحافظ الهاتف المحمول")
        )
    }

    /**
     * Checks if any live real gateway is configured and active
     */
    fun isAnyRealGatewayActive(ctx: Context? = context): Boolean {
        return getGateways(ctx).any { it.isEnabled && it.apiKey.isNotBlank() }
    }

    /**
     * Decrypts configurations securely on-the-fly when performing live financial operations
     */
    fun getDecryptedConfig(config: GatewayConfig): GatewayConfig {
        fun decryptValue(raw: String): String {
            return if (raw.startsWith("gcm:") || raw.startsWith("gcmx:") || raw.startsWith("enc::")) {
                SecurityCryptoUtils.decrypt(raw)
            } else {
                raw
            }
        }
        return config.copy(
            apiKey = decryptValue(config.apiKey),
            secret = decryptValue(config.secret),
            merchantId = decryptValue(config.merchantId)
        )
    }

    /**
     * معالجة وتنفيذ عملية الدفع (Hybrid Mode: Local + Real)
     */
    fun processPayment(payment: Payment, settings: AdminSettingsEntity? = null): Result<PaymentResult> {
        return try {
            if (!payment.amount.isFinite() || payment.amount <= 0.0) {
                return Result.failure(IllegalArgumentException("مبلغ الدفع يجب أن يكون رقماً صالحاً أكبر من الصفر."))
            }
            if (payment.method.isBlank() || !validatePaymentMethod(payment.method)) {
                return Result.failure(IllegalArgumentException("وسيلة الدفع غير صالحة أو غير مدعومة: ${payment.method}"))
            }

            val matchedMethod = getAvailablePaymentMethods().find { it.id.equals(payment.method.trim(), ignoreCase = true) }
            if (matchedMethod != null) {
                if (!matchedMethod.isActive) {
                    return Result.failure(IllegalStateException("وسيلة الدفع المختارة متوقفة مؤقتاً: ${matchedMethod.nameAr}"))
                }
                if (payment.amount < matchedMethod.minAmount || payment.amount > matchedMethod.maxAmount) {
                    return Result.failure(
                        IllegalArgumentException("المبلغ خارج النطاق المسموح لوسيلة الدفع (${matchedMethod.minAmount} - ${matchedMethod.maxAmount}).")
                    )
                }
            } else if (payment.amount > 10_000_000.0) {
                return Result.failure(IllegalArgumentException("المبلغ يتجاوز الحد الأقصى المسموح به للعملية الواحدة."))
            }

            if (com.serviseyem.security.SecurityManager.isDeviceCompromised()) {
                return Result.failure(SecurityException("تم رفض المعاملة المالية: تم اكتشاف بيئة تشغيل غير آمنة أو صلاحيات روت على الجهاز."))
            }

            val isSystemEnabled = isPaymentEnabledFromBuild && (settings?.isPaymentEnabled ?: true)
            if (!isSystemEnabled) {
                return Result.failure(IllegalStateException("نظام المدفوعات معطل حالياً من قبل الإدارة."))
            }

            val cleanMethod = payment.method.trim().uppercase(java.util.Locale.ROOT)
            val gateways = getGateways(context)
            val matchedGateway = gateways.find { it.id.equals(cleanMethod, ignoreCase = true) }

            when {
                cleanMethod == "CASH" -> {
                    val cashTxId = "TXN-CASH-${UUID.randomUUID().toString().take(10).uppercase()}"
                    val recorded = payment.copy(id = cashTxId)
                    activeTransactions[cashTxId] = recorded
                    Result.success(
                        PaymentResult(
                            success = true,
                            transactionId = cashTxId,
                            message = "تم تسجيل خيار الدفع النقدي المباشر عند إنجاز الخدمة بنجاح.",
                            timestamp = System.currentTimeMillis()
                        )
                    )
                }
                cleanMethod == "BANK" -> {
                    if (payment.transferId.isBlank()) {
                        return Result.failure(IllegalArgumentException("يرجى إدخال رقم الحوالة البنكية لإتمام التحقق."))
                    }
                    val bankTxId = "TXN-BANK-${UUID.randomUUID().toString().take(10).uppercase()}"
                    val recorded = payment.copy(id = bankTxId)
                    activeTransactions[bankTxId] = recorded
                    persistPendingPaymentIntent(recorded, "PENDING_REVIEW")
                    Result.success(
                        PaymentResult(
                            success = true,
                            transactionId = bankTxId,
                            message = "تم تسجيل الحوالة البنكية بنجاح وبانتظار مراجعة واعتماد الإدارة.",
                            timestamp = System.currentTimeMillis()
                        )
                    )
                }
                matchedGateway != null && matchedGateway.isEnabled && matchedGateway.apiKey.isNotBlank() -> {
                    val decConfig = getDecryptedConfig(matchedGateway)
                    val realTxId = "TXN-GATEWAY-${UUID.randomUUID().toString().take(12).uppercase()}"
                    val recorded = payment.copy(id = realTxId)
                    activeTransactions[realTxId] = recorded
                    persistPendingPaymentIntent(recorded, "PENDING_GATEWAY_WEBHOOK")
                    Result.success(
                        PaymentResult(
                            success = true,
                            transactionId = realTxId,
                            message = "تم تسجيل طلب التحويل بنجاح عبر بوابة ${decConfig.name} وبانتظار تأكيد الإشعار المصرفي النهائي.",
                            timestamp = System.currentTimeMillis()
                        )
                    )
                }
                else -> {
                    Result.failure(
                        IllegalStateException(
                            "بوابة الدفع المختارة ($cleanMethod) غير مفعلة أو لم يتم ربط بيانات التاجر الخاصة بها بعد."
                        )
                    )
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("PaymentGateway", "Payment processing failed", e)
            Result.failure(e)
        }
    }

    private fun persistPendingPaymentIntent(payment: Payment, gatewayStage: String) {
        try {
            val now = System.currentTimeMillis()
            val ruleStatus = if (gatewayStage.contains("GATEWAY", ignoreCase = true)) "PROCESSING" else "PENDING"
            val payload = hashMapOf(
                "id" to payment.id,
                "userId" to payment.userId,
                "amount" to payment.amount,
                "currency" to payment.currency,
                "method" to payment.method,
                "transferId" to payment.transferId,
                "status" to ruleStatus,
                "gatewayStage" to gatewayStage,
                "timestamp" to payment.timestamp,
                "updatedAt" to now
            )
            firestore.collection("payments").document(payment.id).set(payload)
        } catch (e: Exception) {
            android.util.Log.w("PaymentGateway", "Unable to persist payment intent: ${e.message}")
        }
    }

    /**
     * التحقق من صحة عملية الدفع ورقم الحوالة
     */
    fun verifyPayment(transactionId: String, settings: AdminSettingsEntity? = null): Result<PaymentVerification> {
        return try {
            val cleanTxId = transactionId.trim()
            if (cleanTxId.isBlank()) {
                return Result.failure(IllegalArgumentException("رقم المعاملة المالية مطلوب."))
            }
            val payment = activeTransactions[cleanTxId]
                ?: return Result.failure(IllegalArgumentException("لم يتم العثور على المعاملة المالية أو أنها غير صالحة: $cleanTxId"))

            val hasBankProof = payment.method.equals("CASH", ignoreCase = true) || payment.transferId.isNotBlank()
            if (payment.amount.isFinite() && payment.amount > 0.0 && hasBankProof) {
                val isCash = payment.method.equals("CASH", ignoreCase = true)
                val verification = PaymentVerification(
                    transactionId = cleanTxId,
                    isValid = isCash,
                    status = if (isCash) "PENDING_CASH" else "PENDING_MANUAL_REVIEW",
                    amount = payment.amount,
                    verifiedAt = System.currentTimeMillis()
                )
                Result.success(verification)
            } else {
                Result.failure(IllegalArgumentException("بيانات التحقق المالي غير مكتملة للمعاملة: $cleanTxId"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * تأكيد استلام المبلغ وإصدار إيصال السداد
     */
    fun confirmPayment(transactionId: String, settings: AdminSettingsEntity? = null): Result<PaymentConfirmation> {
        return try {
            val cleanTxId = transactionId.trim()
            if (cleanTxId.isBlank()) {
                return Result.failure(IllegalArgumentException("رقم المعاملة المالية مطلوب."))
            }
            val payment = activeTransactions[cleanTxId]
                ?: return Result.failure(IllegalStateException("لا يمكن تأكيد معاملة غير مسجلة: $cleanTxId"))
            if (!payment.amount.isFinite() || payment.amount <= 0.0) {
                return Result.failure(IllegalStateException("قيمة المعاملة غير صالحة للتأكيد."))
            }
            val isCash = payment.method.equals("CASH", ignoreCase = true)
            if (!isCash) {
                return Result.failure(
                    IllegalStateException("تتطلب المعاملة ($cleanTxId) تحققاً يدوياً أو إشعاراً مصرفياً خادمياً قبل الاعتماد النهائي.")
                )
            }
            val confirmation = PaymentConfirmation(
                transactionId = cleanTxId,
                isConfirmed = true,
                confirmedBy = "CASH_RECEIPT",
                confirmationCode = "CONF-${UUID.randomUUID().toString().take(6).uppercase()}",
                confirmedAt = System.currentTimeMillis()
            )
            Result.success(confirmation)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * إلغاء عملية الدفع
     */
    fun cancelPayment(transactionId: String, reason: String): Result<Boolean> {
        val cleanTxId = transactionId.trim()
        if (cleanTxId.isBlank()) {
            return Result.failure(IllegalArgumentException("رقم المعاملة المالية مطلوب."))
        }
        return try {
            activeTransactions.remove(cleanTxId)
            Result.success(true)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * استرداد المبلغ (يتطلب معالجة خادمية أو مراجعة يدوية على خطة Spark المجانية)
     */
    fun refundPayment(transactionId: String, amount: Double): Result<Boolean> {
        if (transactionId.isBlank() || !amount.isFinite() || amount <= 0.0) {
            return Result.failure(IllegalArgumentException("بيانات الاسترداد غير صالحة."))
        }
        return Result.failure(
            UnsupportedOperationException(
                "الاسترداد الآلي غير متاح بدون خادم دفع (Webhook). يرجى تسجيل طلب استرداد يدوي ليراجعه المشرف."
            )
        )
    }

    /**
     * الحصول على سجل المعاملات لمستخدم معين
     */
    fun getTransactionHistory(userId: String): List<Transaction> {
        val cleanUserId = userId.trim()
        if (cleanUserId.isBlank()) return emptyList()
        return activeTransactions.values
            .filter { it.userId == cleanUserId }
            .sortedByDescending { it.timestamp }
            .map { p ->
                Transaction(
                    id = p.id,
                    walletId = "wallet_${p.userId}",
                    type = "PAYMENT",
                    amount = p.amount,
                    balanceAfter = 0.0,
                    note = "دفع عبر ${getPaymentMethodName(p.method)} - إشعار: ${p.transferId}",
                    timestamp = p.timestamp,
                    status = "COMPLETED"
                )
            }
    }

    /**
     * التحقق من نوع وسيلة الدفع
     */
    fun validatePaymentMethod(method: String): Boolean {
        if (method.isBlank()) return false
        val validMethods = listOf("JEEB", "ALKARIMI", "JAWALY", "YEMENCASH", "BANK", "CASH")
        return validMethods.any { it.equals(method.trim(), ignoreCase = true) }
    }

    /**
     * قائمة المحافظ وطرق الدفع اليمنية المتاحة
     */
    fun getAvailablePaymentMethods(): List<PaymentMethod> {
        return listOf(
            PaymentMethod(
                id = "JEEB",
                nameAr = "محفظة جيب (بنك الكريمي)",
                nameEn = "Jeeb Wallet",
                type = "JEEB",
                description = "دفع فوري مباشر عبر حساب محفظة جيب الإلكترونية",
                minAmount = 500.0,
                maxAmount = 2000000.0
            ),
            PaymentMethod(
                id = "ALKARIMI",
                nameAr = "الكريمي إكسبرس / حاسب",
                nameEn = "AlKarimi Express",
                type = "ALKARIMI",
                description = "سداد عبر خدمة حاسب أو إرسال حوالة كريمي إكسبرس",
                minAmount = 1000.0,
                maxAmount = 5000000.0
            ),
            PaymentMethod(
                id = "JAWALY",
                nameAr = "محفظة جوالي (بنك اليمن والكويت)",
                nameEn = "Jawaly Wallet",
                type = "JAWALY",
                description = "دفع آمن وسريع عبر محفظة جوالي",
                minAmount = 500.0,
                maxAmount = 1500000.0
            ),
            PaymentMethod(
                id = "YEMENCASH",
                nameAr = "يمن كاش (Yemen Cash)",
                nameEn = "Yemen Cash",
                type = "YEMENCASH",
                description = "دفع عبر شبكة يمن كاش للمدفوعات الرقمية",
                minAmount = 500.0,
                maxAmount = 1000000.0
            ),
            PaymentMethod(
                id = "BANK",
                nameAr = "حوالة بنكية مباشرة",
                nameEn = "Bank Transfer",
                type = "BANK",
                description = "تحويل مصرفي مباشر عبر البنوك اليمنية المعتمدة",
                minAmount = 5000.0,
                maxAmount = 10000000.0
            ),
            PaymentMethod(
                id = "CASH",
                nameAr = "دفع نقدي مباشر",
                nameEn = "Cash Payment",
                type = "CASH",
                description = "دفع نقدي مباشر عند إنجاز الخدمة أو التسليم",
                minAmount = 100.0,
                maxAmount = 5000000.0
            )
        )
    }

    private fun getPaymentMethodName(type: String): String {
        return when (type.trim().uppercase(java.util.Locale.ROOT)) {
            "JEEB" -> "محفظة جيب"
            "ALKARIMI" -> "الكريمي"
            "JAWALY" -> "جوالي"
            "YEMENCASH" -> "يمن كاش"
            "BANK" -> "حوالة بنكية"
            "CASH" -> "نقدي"
            else -> "غير محدد"
        }
    }
}
