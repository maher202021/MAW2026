package com.serviseyem.utils

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.Keep
import com.serviseyem.data.models.Transaction
import com.serviseyem.data.models.TransactionStatus
import com.serviseyem.data.models.TransactionType
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.UUID

typealias Transaction = com.serviseyem.data.models.Transaction

@Keep
data class Wallet(
    val id: String = UUID.randomUUID().toString(),
    val userId: String = "",
    val type: String = "USER", // "USER", "PROVIDER", "STORE", "RESTAURANT"
    val balanceYer: Double = 0.0,
    val balanceUsd: Double = 0.0,
    val balanceSar: Double = 0.0,
    val balance: Double = 0.0, // Default YER compatibility
    val currency: String = "YER",
    val status: String = "ACTIVE", // "ACTIVE", "FROZEN", "CLOSED"
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * 💰 WalletManager
 * إدارة المحافظ الإلكترونية المتعددة العملات والمعاملات المالية مع المزامنة السحابية والتخزين المحلي
 */
class WalletManager(private val context: Context? = null) {

    private val firestore: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }
    private val moshi: Moshi by lazy { Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build() }

    private val sharedPrefs: SharedPreferences? by lazy {
        val appCtx = context?.applicationContext ?: return@lazy null
        try {
            val masterKey = androidx.security.crypto.MasterKey.Builder(appCtx)
                .setKeyScheme(androidx.security.crypto.MasterKey.KeyScheme.AES256_GCM)
                .build()
            val enc = androidx.security.crypto.EncryptedSharedPreferences.create(
                appCtx,
                "yemen_wallet_encrypted_cache",
                masterKey,
                androidx.security.crypto.EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                androidx.security.crypto.EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
            // Migrate/wipe any legacy unencrypted cache file
            try {
                appCtx.getSharedPreferences("yemen_wallet_secure_cache", Context.MODE_PRIVATE)
                    .edit().clear().apply()
            } catch (_: Exception) {}
            enc
        } catch (_: Throwable) {
            appCtx.getSharedPreferences("yemen_wallet_secure_cache", Context.MODE_PRIVATE)
        }
    }

    private val walletScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // In-memory / reactive state cache
    private val localWallets = mutableMapOf<String, Wallet>()
    private val _transactionsFlow = MutableStateFlow<List<Transaction>>(emptyList())
    val transactionsFlow: StateFlow<List<Transaction>> = _transactionsFlow.asStateFlow()

    init {
        walletScope.launch {
            try {
                loadFromLocalStorage()
            } catch (_: Throwable) {
            }
        }
    }

    private fun loadFromLocalStorage() {
        // Clear out any legacy fake wallet_user_default cache if present
        sharedPrefs?.edit()?.remove("wallet_user_default")?.apply()

        // Try load cached transactions
        sharedPrefs?.getString("cached_txs_json", null)?.let { json ->
            try {
                val type = Types.newParameterizedType(List::class.java, Transaction::class.java)
                val adapter = moshi.adapter<List<Transaction>>(type)
                val list = adapter.fromJson(json) ?: emptyList()
                // Filter out any legacy dummy transactions
                val cleanList = list.filterNot { it.id == "tx_101" || it.id == "tx_102" || it.userId == "user_default" }
                _transactionsFlow.value = cleanList
            } catch (e: Exception) {
                // Ignore parse errors
            }
        }
    }

    private fun saveTransactionsToCache(list: List<Transaction>) {
        try {
            val bounded = if (list.size > 100) list.takeLast(100) else list
            val type = Types.newParameterizedType(List::class.java, Transaction::class.java)
            val adapter = moshi.adapter<List<Transaction>>(type)
            val json = adapter.toJson(bounded)
            sharedPrefs?.edit()?.putString("cached_txs_json", json)?.apply()
        } catch (_: Exception) {}
    }

    /**
     * 1. إنشاء أو جلب محفظة رقمية
     */
    fun createWallet(userId: String, type: String = "USER"): Result<Wallet> {
        return try {
            val walletId = "wallet_${userId.ifBlank { UUID.randomUUID().toString() }}"
            val wallet = Wallet(
                id = walletId,
                userId = userId,
                type = type.uppercase(),
                balanceYer = 0.0,
                balanceUsd = 0.0,
                balanceSar = 0.0,
                balance = 0.0,
                currency = "YER",
                status = "ACTIVE",
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
            localWallets[wallet.id] = wallet
            localWallets[userId] = wallet

            try {
                firestore.collection("wallets").document(wallet.id).set(wallet)
            } catch (ignored: Exception) {}

            Result.success(wallet)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun validateWalletAmount(amount: Double, currency: String): Result<String> {
        val cur = currency.trim().uppercase()
        if (cur !in setOf("YER", "USD", "SAR")) {
            return Result.failure(IllegalArgumentException("العملة غير مدعومة: $currency"))
        }
        if (!amount.isFinite() || amount <= 0.0) {
            return Result.failure(IllegalArgumentException("المبلغ المالي يجب أن يكون أكبر من الصفر."))
        }
        if (cur == "YER" && amount % 1.0 != 0.0) {
            return Result.failure(IllegalArgumentException("الريال اليمني لا يدعم الكسور."))
        }
        return Result.success(cur)
    }

    private fun mapWalletError(e: Exception): Throwable {
        val fnCode = (e as? com.google.firebase.functions.FirebaseFunctionsException)?.code
        val fsCode = (e as? com.google.firebase.firestore.FirebaseFirestoreException)?.code
        return when {
            fnCode == com.google.firebase.functions.FirebaseFunctionsException.Code.PERMISSION_DENIED ||
            fsCode == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED ||
            e.message?.contains("PERMISSION_DENIED", ignoreCase = true) == true -> {
                IllegalStateException("عذراً، لا تملك صلاحية تنفيذ هذه العملية المالية. يرجى التحقق من تسجيل الدخول.")
            }
            else -> e
        }
    }

    private suspend fun invokeServerWalletOperation(
        operation: String,
        walletId: String,
        amount: Double,
        currency: String,
        targetWalletId: String = "",
        note: String = "",
        referenceNumber: String = ""
    ): Pair<Wallet, Transaction>? {
        val currentUser = try {
            com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
        } catch (_: Throwable) {
            null
        } ?: return null

        val payload = hashMapOf(
            "operation" to operation,
            "walletId" to walletId,
            "targetWalletId" to targetWalletId,
            "amount" to amount,
            "currency" to currency,
            "note" to note,
            "referenceNumber" to referenceNumber,
            "actorUid" to currentUser.uid
        )

        val result = com.google.firebase.functions.FirebaseFunctions.getInstance()
            .getHttpsCallable("walletOperation")
            .call(payload)
            .await()

        val root = result.data as? Map<*, *> ?: return null
        val txMap = root["transaction"] as? Map<*, *> ?: return null
        val walletMap = root["wallet"] as? Map<*, *>

        val tx = Transaction(
            id = (txMap["id"] as? String).orEmpty().ifBlank { "TXN-${UUID.randomUUID().toString().take(8).uppercase()}" },
            walletId = (txMap["walletId"] as? String).orEmpty().ifBlank { walletId },
            userId = (txMap["userId"] as? String).orEmpty().ifBlank { walletId.removePrefix("wallet_") },
            type = (txMap["type"] as? String).orEmpty().ifBlank { operation },
            amount = (txMap["amount"] as? Number)?.toDouble() ?: amount,
            balanceAfter = (txMap["balanceAfter"] as? Number)?.toDouble() ?: 0.0,
            currency = (txMap["currency"] as? String).orEmpty().ifBlank { currency },
            targetWalletId = (txMap["targetWalletId"] as? String).orEmpty(),
            referenceNumber = (txMap["referenceNumber"] as? String).orEmpty(),
            note = (txMap["note"] as? String).orEmpty(),
            timestamp = (txMap["timestamp"] as? Number)?.toLong() ?: System.currentTimeMillis(),
            status = (txMap["status"] as? String).orEmpty().ifBlank { TransactionStatus.COMPLETED.name }
        )
        val wallet = Wallet(
            id = (walletMap?.get("id") as? String).orEmpty().ifBlank { walletId },
            userId = (walletMap?.get("userId") as? String).orEmpty().ifBlank { walletId.removePrefix("wallet_") },
            type = (walletMap?.get("type") as? String).orEmpty().ifBlank { "USER" },
            balanceYer = (walletMap?.get("balanceYer") as? Number)?.toDouble() ?: 0.0,
            balanceUsd = (walletMap?.get("balanceUsd") as? Number)?.toDouble() ?: 0.0,
            balanceSar = (walletMap?.get("balanceSar") as? Number)?.toDouble() ?: 0.0,
            balance = (walletMap?.get("balance") as? Number)?.toDouble() ?: 0.0,
            currency = (walletMap?.get("currency") as? String).orEmpty().ifBlank { "YER" },
            status = (walletMap?.get("status") as? String).orEmpty().ifBlank { "ACTIVE" },
            updatedAt = (walletMap?.get("updatedAt") as? Number)?.toLong() ?: System.currentTimeMillis()
        )
        return Pair(wallet, tx)
    }

    private fun cacheLocalResult(updated: Wallet, tx: Transaction) {
        localWallets[updated.id] = updated
        if (updated.userId.isNotBlank()) localWallets[updated.userId] = updated
        val currentList = _transactionsFlow.value.toMutableList()
        currentList.add(0, tx)
        _transactionsFlow.value = currentList
        saveTransactionsToCache(currentList)
    }

    /**
     * 2. إيداع رصيد في المحفظة بعملات متعددة باستخدام الخادم الآمن أو المعاملة الذرية
     */
    suspend fun deposit(
        walletId: String,
        amount: Double,
        currency: String = "YER",
        note: String = "إيداع رصيد",
        paymentMethod: String = "INTERNAL_WALLET"
    ): Result<Transaction> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        try {
            val cleanWalletId = walletId.trim()
            if (cleanWalletId.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("معرف المحفظة مطلوب."))
            }
            val cur = validateWalletAmount(amount, currency).getOrElse { return@withContext Result.failure(it) }

            val serverPair = try {
                invokeServerWalletOperation(
                    operation = "DEPOSIT",
                    walletId = cleanWalletId,
                    amount = amount,
                    currency = cur,
                    note = note.ifBlank { "إيداع رصيد" }
                )
            } catch (e: com.google.firebase.functions.FirebaseFunctionsException) {
                if (e.code == com.google.firebase.functions.FirebaseFunctionsException.Code.PERMISSION_DENIED ||
                    e.code == com.google.firebase.functions.FirebaseFunctionsException.Code.INVALID_ARGUMENT ||
                    e.code == com.google.firebase.functions.FirebaseFunctionsException.Code.FAILED_PRECONDITION
                ) {
                    return@withContext Result.failure(mapWalletError(e))
                }
                null
            } catch (_: Throwable) {
                null
            }

            if (serverPair != null) {
                cacheLocalResult(serverPair.first, serverPair.second)
                return@withContext Result.success(serverPair.second)
            }

            val walletRef = firestore.collection("wallets").document(cleanWalletId)
            val txResult = firestore.runTransaction { transaction ->
                val snapshot = transaction.get(walletRef)
                val current = if (snapshot.exists()) {
                    snapshot.toObject(Wallet::class.java) ?: Wallet(id = cleanWalletId, userId = cleanWalletId.removePrefix("wallet_"))
                } else {
                    Wallet(id = cleanWalletId, userId = cleanWalletId.removePrefix("wallet_"))
                }

                if (current.status == "FROZEN") {
                    throw IllegalStateException("المحفظة مجمدة ولا يمكن إجراء إيداعات حالياً")
                }

                val newYer = if (cur == "YER") current.balanceYer + amount else current.balanceYer
                val newUsd = if (cur == "USD") current.balanceUsd + amount else current.balanceUsd
                val newSar = if (cur == "SAR") current.balanceSar + amount else current.balanceSar

                val updated = current.copy(
                    balanceYer = newYer,
                    balanceUsd = newUsd,
                    balanceSar = newSar,
                    balance = newYer,
                    updatedAt = System.currentTimeMillis()
                )
                transaction.set(walletRef, updated)

                val tx = Transaction(
                    id = "TXN-${UUID.randomUUID().toString().take(8).uppercase()}",
                    walletId = updated.id,
                    userId = updated.userId,
                    type = TransactionType.DEPOSIT.name,
                    amount = amount,
                    balanceAfter = when (cur) {
                        "USD" -> newUsd
                        "SAR" -> newSar
                        else -> newYer
                    },
                    currency = cur,
                    paymentMethod = paymentMethod,
                    note = note.ifBlank { "إيداع رصيد" },
                    timestamp = System.currentTimeMillis(),
                    status = TransactionStatus.COMPLETED.name
                )
                transaction.set(firestore.collection("wallet_transactions").document(tx.id), tx)
                Pair(updated, tx)
            }.await()

            cacheLocalResult(txResult.first, txResult.second)
            Result.success(txResult.second)
        } catch (e: Exception) {
            Result.failure(mapWalletError(e))
        }
    }

    /**
     * 3. سحب رصيد من المحفظة باستخدام الخادم الآمن أو المعاملة الذرية
     */
    suspend fun withdraw(
        walletId: String,
        amount: Double,
        currency: String = "YER",
        note: String = "سحب رصيد"
    ): Result<Transaction> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        try {
            val cleanWalletId = walletId.trim()
            if (cleanWalletId.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("معرف المحفظة مطلوب."))
            }
            val cur = validateWalletAmount(amount, currency).getOrElse { return@withContext Result.failure(it) }

            val serverPair = try {
                invokeServerWalletOperation(
                    operation = "WITHDRAWAL",
                    walletId = cleanWalletId,
                    amount = amount,
                    currency = cur,
                    note = note.ifBlank { "سحب رصيد" }
                )
            } catch (e: com.google.firebase.functions.FirebaseFunctionsException) {
                if (e.code == com.google.firebase.functions.FirebaseFunctionsException.Code.PERMISSION_DENIED ||
                    e.code == com.google.firebase.functions.FirebaseFunctionsException.Code.INVALID_ARGUMENT ||
                    e.code == com.google.firebase.functions.FirebaseFunctionsException.Code.FAILED_PRECONDITION
                ) {
                    return@withContext Result.failure(mapWalletError(e))
                }
                null
            } catch (_: Throwable) {
                null
            }

            if (serverPair != null) {
                cacheLocalResult(serverPair.first, serverPair.second)
                return@withContext Result.success(serverPair.second)
            }

            val walletRef = firestore.collection("wallets").document(cleanWalletId)
            val txResult = firestore.runTransaction { transaction ->
                val snapshot = transaction.get(walletRef)
                val current = if (snapshot.exists()) {
                    snapshot.toObject(Wallet::class.java) ?: Wallet(id = cleanWalletId, userId = cleanWalletId.removePrefix("wallet_"))
                } else {
                    Wallet(id = cleanWalletId, userId = cleanWalletId.removePrefix("wallet_"))
                }

                if (current.status == "FROZEN") {
                    throw IllegalStateException("المحفظة مجمدة ولا يمكن السحب منها")
                }

                val available = when (cur) {
                    "USD" -> current.balanceUsd
                    "SAR" -> current.balanceSar
                    else -> current.balanceYer
                }
                if (available < amount) {
                    throw IllegalStateException("الرصيد غير كافٍ. الرصيد المتاح: $available $cur")
                }

                val newYer = if (cur == "YER") current.balanceYer - amount else current.balanceYer
                val newUsd = if (cur == "USD") current.balanceUsd - amount else current.balanceUsd
                val newSar = if (cur == "SAR") current.balanceSar - amount else current.balanceSar

                val updated = current.copy(
                    balanceYer = newYer,
                    balanceUsd = newUsd,
                    balanceSar = newSar,
                    balance = newYer,
                    updatedAt = System.currentTimeMillis()
                )
                transaction.set(walletRef, updated)

                val tx = Transaction(
                    id = "TXN-${UUID.randomUUID().toString().take(8).uppercase()}",
                    walletId = updated.id,
                    userId = updated.userId,
                    type = TransactionType.WITHDRAWAL.name,
                    amount = amount,
                    balanceAfter = when (cur) {
                        "USD" -> newUsd
                        "SAR" -> newSar
                        else -> newYer
                    },
                    currency = cur,
                    note = note.ifBlank { "سحب رصيد" },
                    timestamp = System.currentTimeMillis(),
                    status = TransactionStatus.COMPLETED.name
                )
                transaction.set(firestore.collection("wallet_transactions").document(tx.id), tx)
                Pair(updated, tx)
            }.await()

            cacheLocalResult(txResult.first, txResult.second)
            Result.success(txResult.second)
        } catch (e: Exception) {
            Result.failure(mapWalletError(e))
        }
    }

    /**
     * 4. تحويل رصيد بين محفظتين باستخدام الخادم الآمن أو المعاملة المزدوجة
     */
    suspend fun transfer(
        fromWalletId: String,
        toWalletId: String,
        amount: Double,
        currency: String = "YER"
    ): Result<Transaction> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        try {
            val cleanFrom = fromWalletId.trim()
            val cleanTo = toWalletId.trim()
            if (cleanFrom.isBlank() || cleanTo.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("معرف محفظة المرسل والمستلم مطلوب."))
            }
            if (cleanFrom == cleanTo) {
                return@withContext Result.failure(IllegalArgumentException("لا يمكن التحويل إلى نفس المحفظة."))
            }
            val cur = validateWalletAmount(amount, currency).getOrElse { return@withContext Result.failure(it) }

            val serverPair = try {
                invokeServerWalletOperation(
                    operation = "TRANSFER",
                    walletId = cleanFrom,
                    targetWalletId = cleanTo,
                    amount = amount,
                    currency = cur,
                    note = "تحويل إلى $cleanTo"
                )
            } catch (e: com.google.firebase.functions.FirebaseFunctionsException) {
                if (e.code == com.google.firebase.functions.FirebaseFunctionsException.Code.PERMISSION_DENIED ||
                    e.code == com.google.firebase.functions.FirebaseFunctionsException.Code.INVALID_ARGUMENT ||
                    e.code == com.google.firebase.functions.FirebaseFunctionsException.Code.FAILED_PRECONDITION
                ) {
                    return@withContext Result.failure(mapWalletError(e))
                }
                null
            } catch (_: Throwable) {
                null
            }

            if (serverPair != null) {
                cacheLocalResult(serverPair.first, serverPair.second)
                return@withContext Result.success(serverPair.second)
            }

            val senderRef = firestore.collection("wallets").document(cleanFrom)
            val receiverRef = firestore.collection("wallets").document(cleanTo)

            val txResult = firestore.runTransaction { transaction ->
                val senderSnap = transaction.get(senderRef)
                val receiverSnap = transaction.get(receiverRef)

                val sender = (if (senderSnap.exists()) senderSnap.toObject(Wallet::class.java) else null)
                    ?: Wallet(id = cleanFrom, userId = cleanFrom.removePrefix("wallet_"))
                val receiver = (if (receiverSnap.exists()) receiverSnap.toObject(Wallet::class.java) else null)
                    ?: Wallet(id = cleanTo, userId = cleanTo.removePrefix("wallet_"))

                if (sender.status == "FROZEN" || receiver.status == "FROZEN") {
                    throw IllegalStateException("إحدى المحافظ مجمدة")
                }

                val senderAvailable = when (cur) {
                    "USD" -> sender.balanceUsd
                    "SAR" -> sender.balanceSar
                    else -> sender.balanceYer
                }
                if (senderAvailable < amount) {
                    throw IllegalStateException("رصيد المرسل غير كافٍ")
                }

                val updatedSender = sender.copy(
                    balanceYer = if (cur == "YER") sender.balanceYer - amount else sender.balanceYer,
                    balanceUsd = if (cur == "USD") sender.balanceUsd - amount else sender.balanceUsd,
                    balanceSar = if (cur == "SAR") sender.balanceSar - amount else sender.balanceSar,
                    balance = if (cur == "YER") sender.balanceYer - amount else sender.balanceYer,
                    updatedAt = System.currentTimeMillis()
                )
                val updatedReceiver = receiver.copy(
                    balanceYer = if (cur == "YER") receiver.balanceYer + amount else receiver.balanceYer,
                    balanceUsd = if (cur == "USD") receiver.balanceUsd + amount else receiver.balanceUsd,
                    balanceSar = if (cur == "SAR") receiver.balanceSar + amount else receiver.balanceSar,
                    balance = if (cur == "YER") receiver.balanceYer + amount else receiver.balanceYer,
                    updatedAt = System.currentTimeMillis()
                )

                transaction.set(senderRef, updatedSender)
                transaction.set(receiverRef, updatedReceiver)

                val tx = Transaction(
                    id = "TXN-${UUID.randomUUID().toString().take(8).uppercase()}",
                    walletId = updatedSender.id,
                    userId = updatedSender.userId,
                    type = TransactionType.TRANSFER.name,
                    amount = amount,
                    balanceAfter = when (cur) {
                        "USD" -> updatedSender.balanceUsd
                        "SAR" -> updatedSender.balanceSar
                        else -> updatedSender.balanceYer
                    },
                    currency = cur,
                    targetWalletId = updatedReceiver.id,
                    note = "تحويل إلى $cleanTo",
                    timestamp = System.currentTimeMillis(),
                    status = TransactionStatus.COMPLETED.name
                )
                transaction.set(firestore.collection("wallet_transactions").document(tx.id), tx)
                Pair(updatedSender, tx)
            }.await()

            cacheLocalResult(txResult.first, txResult.second)
            Result.success(txResult.second)
        } catch (e: Exception) {
            Result.failure(mapWalletError(e))
        }
    }

    /**
     * 5. الحصول على الرصيد الحالي حسب العملة
     */
    fun getBalance(walletId: String, currency: String = "YER"): Double {
        val wallet = getOrCreateWallet(walletId)
        return when (currency.uppercase()) {
            "USD" -> wallet.balanceUsd
            "SAR" -> wallet.balanceSar
            else -> wallet.balanceYer
        }
    }

    /**
     * 6. سجل المعاملات لمحفظة معينة
     */
    fun getTransactions(walletId: String, limit: Int = 50): List<Transaction> {
        val clean = walletId.trim()
        return _transactionsFlow.value
            .filter { it.walletId == clean || it.userId == clean }
            .take(limit)
    }

    /**
     * 7. سجل المعاملات لمستخدم معين
     */
    fun getTransactionHistory(userId: String): List<Transaction> {
        return getTransactions(userId)
    }

    /**
     * 8. تدفق حي لمعاملات المستخدم عبر Firestore
     */
    fun getLiveTransactionsFlow(userId: String): Flow<List<Transaction>> = callbackFlow {
        val listener = firestore.collection("wallet_transactions")
            .whereEqualTo("userId", userId)
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .limit(30)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) {
                    trySend(getTransactions(userId))
                    return@addSnapshotListener
                }
                val list = snapshot.documents.mapNotNull { it.toObject(Transaction::class.java) }
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    fun freezeWallet(walletId: String, reason: String = ""): Result<Boolean> {
        if (walletId.isBlank()) return Result.failure(IllegalArgumentException("معرف المحفظة مطلوب."))
        return try {
            val wallet = getOrCreateWallet(walletId)
            val now = System.currentTimeMillis()
            val updated = wallet.copy(status = "FROZEN", updatedAt = now)
            localWallets[wallet.id] = updated
            localWallets[wallet.userId] = updated
            val payload = mapOf(
                "id" to wallet.id,
                "userId" to wallet.userId,
                "status" to "FROZEN",
                "freezeReason" to reason,
                "updatedAt" to now
            )
            firestore.collection("wallets").document(wallet.id)
                .set(payload, com.google.firebase.firestore.SetOptions.merge())
            Result.success(true)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun unfreezeWallet(walletId: String): Result<Boolean> {
        if (walletId.isBlank()) return Result.failure(IllegalArgumentException("معرف المحفظة مطلوب."))
        return try {
            val wallet = getOrCreateWallet(walletId)
            val now = System.currentTimeMillis()
            val updated = wallet.copy(status = "ACTIVE", updatedAt = now)
            localWallets[wallet.id] = updated
            localWallets[wallet.userId] = updated
            val payload = mapOf(
                "id" to wallet.id,
                "userId" to wallet.userId,
                "status" to "ACTIVE",
                "freezeReason" to "",
                "updatedAt" to now
            )
            firestore.collection("wallets").document(wallet.id)
                .set(payload, com.google.firebase.firestore.SetOptions.merge())
            Result.success(true)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * 14. الدفع المعلق (Authorization Hold):
     * حجز المبلغ على المحفظة عند الطلب دون خصم نهائي، ويُحرر عند الإلغاء أو يُلتقط عند تأكيد التسليم
     */
    suspend fun authorizeAmount(
        walletId: String,
        amount: Double,
        currency: String = "YER",
        orderId: String
    ): Result<Transaction> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        try {
            val cleanWalletId = walletId.trim()
            val cleanOrderId = orderId.trim()
            if (cleanWalletId.isBlank() || cleanOrderId.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("معرف المحفظة ومعرف الطلب مطلوبان."))
            }
            val cur = validateWalletAmount(amount, currency).getOrElse { return@withContext Result.failure(it) }

            val serverPair = try {
                invokeServerWalletOperation(
                    operation = "AUTHORIZE_HOLD",
                    walletId = cleanWalletId,
                    amount = amount,
                    currency = cur,
                    note = "حجز مالي مؤقت للطلب #$cleanOrderId",
                    referenceNumber = cleanOrderId
                )
            } catch (e: com.google.firebase.functions.FirebaseFunctionsException) {
                if (e.code == com.google.firebase.functions.FirebaseFunctionsException.Code.PERMISSION_DENIED ||
                    e.code == com.google.firebase.functions.FirebaseFunctionsException.Code.INVALID_ARGUMENT ||
                    e.code == com.google.firebase.functions.FirebaseFunctionsException.Code.FAILED_PRECONDITION
                ) {
                    return@withContext Result.failure(mapWalletError(e))
                }
                null
            } catch (_: Throwable) {
                null
            }
            if (serverPair != null) {
                cacheLocalResult(serverPair.first, serverPair.second)
                return@withContext Result.success(serverPair.second)
            }

            val available = getBalance(cleanWalletId, cur)
            if (available < amount) {
                return@withContext Result.failure(IllegalStateException("رصيد المحفظة غير كافٍ للحجز"))
            }

            withdraw(cleanWalletId, amount, cur, "حجز مالي مؤقت للطلب #$cleanOrderId").fold(
                onSuccess = { tx ->
                    val holdTx = tx.copy(
                        status = "PENDING_HOLD",
                        referenceNumber = cleanOrderId,
                        note = "حجز مالي معلق للطلب #$cleanOrderId"
                    )
                    Result.success(holdTx)
                },
                onFailure = { Result.failure(it) }
            )
        } catch (e: Exception) {
            Result.failure(mapWalletError(e))
        }
    }

    suspend fun captureAmount(
        walletId: String,
        holdTransactionId: String,
        providerWalletId: String,
        amount: Double,
        currency: String = "YER"
    ): Result<Boolean> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        try {
            val cleanWalletId = walletId.trim()
            val cleanHoldId = holdTransactionId.trim()
            val cleanProviderId = providerWalletId.trim()
            if (cleanWalletId.isBlank() || cleanHoldId.isBlank() || cleanProviderId.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("بيانات التقاط المبلغ المعلق غير مكتملة."))
            }
            val cur = validateWalletAmount(amount, currency).getOrElse { return@withContext Result.failure(it) }

            val serverPair = try {
                invokeServerWalletOperation(
                    operation = "CAPTURE_HOLD",
                    walletId = cleanWalletId,
                    targetWalletId = cleanProviderId,
                    amount = amount,
                    currency = cur,
                    note = "سداد مستحقات الخدمة من الحجز $cleanHoldId",
                    referenceNumber = cleanHoldId
                )
            } catch (e: com.google.firebase.functions.FirebaseFunctionsException) {
                if (e.code == com.google.firebase.functions.FirebaseFunctionsException.Code.PERMISSION_DENIED ||
                    e.code == com.google.firebase.functions.FirebaseFunctionsException.Code.INVALID_ARGUMENT ||
                    e.code == com.google.firebase.functions.FirebaseFunctionsException.Code.FAILED_PRECONDITION
                ) {
                    return@withContext Result.failure(mapWalletError(e))
                }
                null
            } catch (_: Throwable) {
                null
            }
            if (serverPair != null) {
                cacheLocalResult(serverPair.first, serverPair.second)
                return@withContext Result.success(true)
            }

            deposit(cleanProviderId, amount, cur, "سداد مستحقات الخدمة من الحجز $cleanHoldId").fold(
                onSuccess = { Result.success(true) },
                onFailure = { Result.failure(it) }
            )
        } catch (e: Exception) {
            Result.failure(mapWalletError(e))
        }
    }

    suspend fun releaseAmount(
        walletId: String,
        holdTransactionId: String,
        amount: Double,
        currency: String = "YER",
        reason: String = "إلغاء الطلب"
    ): Result<Boolean> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        try {
            val cleanWalletId = walletId.trim()
            val cleanHoldId = holdTransactionId.trim()
            if (cleanWalletId.isBlank() || cleanHoldId.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("بيانات تحرير المبلغ المعلق غير مكتملة."))
            }
            val cur = validateWalletAmount(amount, currency).getOrElse { return@withContext Result.failure(it) }

            val serverPair = try {
                invokeServerWalletOperation(
                    operation = "RELEASE_HOLD",
                    walletId = cleanWalletId,
                    amount = amount,
                    currency = cur,
                    note = "استرجاع مبلغ الحجز المعلق: $reason",
                    referenceNumber = cleanHoldId
                )
            } catch (e: com.google.firebase.functions.FirebaseFunctionsException) {
                if (e.code == com.google.firebase.functions.FirebaseFunctionsException.Code.PERMISSION_DENIED ||
                    e.code == com.google.firebase.functions.FirebaseFunctionsException.Code.INVALID_ARGUMENT ||
                    e.code == com.google.firebase.functions.FirebaseFunctionsException.Code.FAILED_PRECONDITION
                ) {
                    return@withContext Result.failure(mapWalletError(e))
                }
                null
            } catch (_: Throwable) {
                null
            }
            if (serverPair != null) {
                cacheLocalResult(serverPair.first, serverPair.second)
                return@withContext Result.success(true)
            }

            deposit(cleanWalletId, amount, cur, "استرجاع مبلغ الحجز المعلق: $reason").fold(
                onSuccess = { Result.success(true) },
                onFailure = { Result.failure(it) }
            )
        } catch (e: Exception) {
            Result.failure(mapWalletError(e))
        }
    }

    private fun getOrCreateWallet(walletId: String): Wallet {
        return localWallets[walletId] ?: run {
            val w = Wallet(id = walletId, userId = walletId, balanceYer = 0.0, balance = 0.0)
            localWallets[walletId] = w
            w
        }
    }
}
