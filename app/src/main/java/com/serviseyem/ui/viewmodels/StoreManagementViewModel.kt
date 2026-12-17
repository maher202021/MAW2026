package com.serviseyem.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.serviseyem.data.StoreEntity
import com.serviseyem.data.ProductEntity
import com.serviseyem.ui.helpers.AppState
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

class StoreManagementViewModel @Inject constructor(
    val appState: AppState,
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) : ViewModel() {

    val crud = AdminCrudOperations(db)

    val _stores: MutableStateFlow<List<StoreEntity>> get() = appState._stores
    val stores: StateFlow<List<StoreEntity>> = _stores.asStateFlow()

    val _products: MutableStateFlow<List<ProductEntity>> get() = appState._products
    val products: StateFlow<List<ProductEntity>> = _products.asStateFlow()

    var onTriggerNotification: ((String) -> Unit)? = null
    private var productListener: ListenerRegistration? = null

    private fun updateLocalStore(storeId: String, transform: (StoreEntity) -> StoreEntity) {
        _stores.value = _stores.value.map { if (it.id == storeId) transform(it) else it }
    }

    fun saveStore(store: StoreEntity) {
        viewModelScope.launch {
            try {
                val cleanStore = withContext(Dispatchers.IO) {
                    val targetId = store.id.ifBlank { db.collection("stores").document().id }
                    val resolvedLogo = com.serviseyem.utils.FirebaseStorageUploader.resolveBase64ToStorageUrl(
                        store.logoImage,
                        com.serviseyem.utils.FirebaseStorageUploader.getStoreLogoPath(targetId),
                        maxSizeBytes = 150 * 1024L
                    )
                    val resolvedCover = com.serviseyem.utils.FirebaseStorageUploader.resolveBase64ToStorageUrl(
                        store.coverImage,
                        com.serviseyem.utils.FirebaseStorageUploader.getStoreCoverPath(targetId),
                        maxSizeBytes = 250 * 1024L
                    )
                    val resolvedImages = store.images.mapIndexed { idx, img ->
                        com.serviseyem.utils.FirebaseStorageUploader.resolveBase64ToStorageUrl(
                            img,
                            com.serviseyem.utils.FirebaseStorageUploader.getStorePhotoPath(targetId, idx),
                            maxSizeBytes = 250 * 1024L
                        )
                    }
                    val resolvedPdf = if (store.pdfFileBase64.isNotBlank()) {
                        com.serviseyem.utils.FirebaseStorageUploader.resolveBase64ToStorageUrl(
                            store.pdfFileBase64,
                            "stores/$targetId/catalog.pdf"
                        )
                    } else ""
                    store.copy(
                        id = targetId,
                        logoImage = resolvedLogo,
                        coverImage = resolvedCover,
                        images = resolvedImages,
                        pdfFileBase64 = resolvedPdf,
                        updatedAt = System.currentTimeMillis()
                    )
                }
                crud.saveEntity("stores", cleanStore.id, cleanStore,
                    onSuccess = {
                        val current = _stores.value
                        _stores.value = if (current.any { it.id == cleanStore.id }) {
                            current.map { if (it.id == cleanStore.id) cleanStore else it }
                        } else {
                            listOf(cleanStore) + current
                        }
                        onTriggerNotification?.invoke("✅ تم حفظ المتجر بنجاح")
                    },
                    onError = { onTriggerNotification?.invoke("❌ فشل حفظ المتجر: ${it.message}") }
                )
            } catch (e: Exception) {
                com.serviseyem.utils.AppErrorLogManager.logFirestoreError("StoreManagementVM", "Error preparing store save", e)
                onTriggerNotification?.invoke("❌ فشل حفظ المتجر: ${e.message}")
            }
        }
    }

    fun deleteStore(storeId: String) {
        viewModelScope.launch {
            crud.deleteEntity("stores", storeId, softDelete = true,
                onSuccess = {
                    val now = System.currentTimeMillis()
                    updateLocalStore(storeId) { it.copy(isDeleted = true, deletedAt = now, updatedAt = now) }
                    onTriggerNotification?.invoke("🗑️ تم نقل المتجر للمهملات")
                },
                onError = { onTriggerNotification?.invoke("❌ فشل الحذف: ${it.message}") }
            )
        }
    }

    fun restoreStore(storeId: String) {
        viewModelScope.launch {
            crud.updateFields("stores", storeId, mapOf("isDeleted" to false, "deletedAt" to null),
                onSuccess = {
                    updateLocalStore(storeId) { it.copy(isDeleted = false, deletedAt = null, updatedAt = System.currentTimeMillis()) }
                    onTriggerNotification?.invoke("♻️ تم استعادة المتجر بنجاح")
                },
                onError = { onTriggerNotification?.invoke("❌ فشل استعادة المتجر: ${it.message}") }
            )
        }
    }

    fun deleteStorePermanently(storeId: String) {
        viewModelScope.launch {
            crud.deleteEntity("stores", storeId, softDelete = false,
                onSuccess = {
                    _stores.value = _stores.value.filterNot { it.id == storeId }
                    onTriggerNotification?.invoke("🗑️ تم حذف المتجر نهائياً")
                },
                onError = { onTriggerNotification?.invoke("❌ فشل الحذف النهائي: ${it.message}") }
            )
        }
    }

    fun setStoreActive(storeId: String, isActive: Boolean) {
        viewModelScope.launch {
            crud.toggleEntityStatus("stores", storeId, "isActive", isActive,
                onSuccess = { updateLocalStore(storeId) { it.copy(isActive = isActive, updatedAt = System.currentTimeMillis()) } },
                onError = { onTriggerNotification?.invoke("❌ فشل تحديث التفعيل: ${it.message}") }
            )
        }
    }

    fun setStorePinned(storeId: String, isPinned: Boolean) {
        viewModelScope.launch {
            crud.toggleEntityStatus("stores", storeId, "isPinned", isPinned,
                onSuccess = { updateLocalStore(storeId) { it.copy(isPinned = isPinned, updatedAt = System.currentTimeMillis()) } },
                onError = { onTriggerNotification?.invoke("❌ فشل تحديث التثبيت: ${it.message}") }
            )
        }
    }

    fun setStoreVip(storeId: String, isVip: Boolean) {
        viewModelScope.launch {
            crud.toggleEntityStatus("stores", storeId, "isVip", isVip,
                onSuccess = { updateLocalStore(storeId) { it.copy(isVip = isVip, updatedAt = System.currentTimeMillis()) } },
                onError = { onTriggerNotification?.invoke("❌ فشل تحديث VIP: ${it.message}") }
            )
        }
    }

    fun setStoreVerified(storeId: String, isVerified: Boolean) {
        viewModelScope.launch {
            crud.toggleEntityStatus("stores", storeId, "isVerified", isVerified,
                onSuccess = { updateLocalStore(storeId) { it.copy(isVerified = isVerified, updatedAt = System.currentTimeMillis()) } },
                onError = { onTriggerNotification?.invoke("❌ فشل تحديث التوثيق: ${it.message}") }
            )
        }
    }

    fun setStoreRecommended(storeId: String, isRecommended: Boolean) {
        viewModelScope.launch {
            crud.toggleEntityStatus("stores", storeId, "isRecommended", isRecommended,
                onSuccess = { updateLocalStore(storeId) { it.copy(isRecommended = isRecommended, updatedAt = System.currentTimeMillis()) } },
                onError = { onTriggerNotification?.invoke("❌ فشل تحديث التوصية: ${it.message}") }
            )
        }
    }

    fun setStoreBlocked(storeId: String, isBlocked: Boolean, reason: String = "") {
        viewModelScope.launch {
            crud.updateFields("stores", storeId, mapOf("isBlocked" to isBlocked, "blockReason" to reason),
                onSuccess = { updateLocalStore(storeId) { it.copy(isBlocked = isBlocked, blockReason = reason, updatedAt = System.currentTimeMillis()) } },
                onError = { onTriggerNotification?.invoke("❌ فشل تحديث الحظر: ${it.message}") }
            )
        }
    }

    fun setStoreChatDisabled(storeId: String, isDisabled: Boolean) {
        viewModelScope.launch {
            crud.toggleEntityStatus("stores", storeId, "isChatDisabled", isDisabled,
                onSuccess = { updateLocalStore(storeId) { it.copy(isChatDisabled = isDisabled, updatedAt = System.currentTimeMillis()) } },
                onError = { onTriggerNotification?.invoke("❌ فشل تحديث الدردشة: ${it.message}") }
            )
        }
    }

    fun setStoreNotificationsDisabled(storeId: String, isDisabled: Boolean) {
        viewModelScope.launch {
            crud.toggleEntityStatus("stores", storeId, "isNotificationsDisabled", isDisabled,
                onSuccess = { updateLocalStore(storeId) { it.copy(isNotificationsDisabled = isDisabled, updatedAt = System.currentTimeMillis()) } },
                onError = { onTriggerNotification?.invoke("❌ فشل تحديث الإشعارات: ${it.message}") }
            )
        }
    }

    fun setStorePaymentEnabled(storeId: String, isEnabled: Boolean) {
        viewModelScope.launch {
            crud.updateFields("stores", storeId, mapOf("paymentEnabled" to isEnabled, "isPaymentEnabled" to isEnabled),
                onSuccess = { updateLocalStore(storeId) { it.copy(paymentEnabled = isEnabled, updatedAt = System.currentTimeMillis()) } },
                onError = { onTriggerNotification?.invoke("❌ فشل تحديث الدفع: ${it.message}") }
            )
        }
    }

    fun approveStorePdf(storeId: String, approve: Boolean) {
        viewModelScope.launch {
            val statusStr = if (approve) "approved" else "rejected"
            crud.updateFields("stores", storeId, mapOf("isPdfApproved" to approve, "pdfStatus" to statusStr),
                onSuccess = { updateLocalStore(storeId) { it.copy(pdfStatus = statusStr, updatedAt = System.currentTimeMillis()) } },
                onError = { onTriggerNotification?.invoke("❌ فشل تحديث حالة الملف: ${it.message}") }
            )
        }
    }

    fun listenToProductsForStore(storeId: String, onResult: (List<ProductEntity>) -> Unit) {
        productListener?.remove()
        productListener = db.collection("products")
            .whereEqualTo("storeId", storeId)
            .limit(50)
            .addSnapshotListener { snap, _ ->
                if (snap != null) {
                    val list = snap.toObjects(ProductEntity::class.java)
                    onResult(list)
                }
            }
    }

    override fun onCleared() {
        super.onCleared()
        productListener?.remove()
    }
}
