package com.serviseyem.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.serviseyem.data.PropertyEntity
import com.serviseyem.ui.helpers.AppState
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

class PropertyManagementViewModel @Inject constructor(
    val appState: AppState,
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) : ViewModel() {

    val crud = AdminCrudOperations(db)

    val _properties: MutableStateFlow<List<PropertyEntity>> get() = appState._properties
    val properties: StateFlow<List<PropertyEntity>> = _properties.asStateFlow()

    var onTriggerNotification: ((String) -> Unit)? = null

    private fun updateLocalProperty(propertyId: String, transform: (PropertyEntity) -> PropertyEntity) {
        _properties.value = _properties.value.map { if (it.id == propertyId) transform(it) else it }
    }

    fun saveProperty(property: PropertyEntity) {
        viewModelScope.launch {
            try {
                val cleanProp = withContext(Dispatchers.IO) {
                    val targetId = property.id.ifBlank { db.collection("properties").document().id }
                    val resolvedImages = property.images.mapIndexed { idx, img ->
                        com.serviseyem.utils.FirebaseStorageUploader.resolveBase64ToStorageUrl(
                            img,
                            com.serviseyem.utils.FirebaseStorageUploader.getPropertyPhotoPath(targetId, idx),
                            maxSizeBytes = 250 * 1024L
                        )
                    }
                    val resolvedPdf = if (property.pdfFileBase64.isNotBlank()) {
                        com.serviseyem.utils.FirebaseStorageUploader.resolveBase64ToStorageUrl(
                            property.pdfFileBase64,
                            "properties/$targetId/brochure.pdf"
                        )
                    } else ""
                    property.copy(
                        id = targetId,
                        images = resolvedImages,
                        pdfFileBase64 = resolvedPdf,
                        updatedAt = System.currentTimeMillis()
                    )
                }
                crud.saveEntity("properties", cleanProp.id, cleanProp,
                    onSuccess = {
                        val current = _properties.value
                        _properties.value = if (current.any { it.id == cleanProp.id }) {
                            current.map { if (it.id == cleanProp.id) cleanProp else it }
                        } else {
                            listOf(cleanProp) + current
                        }
                        onTriggerNotification?.invoke("✅ تم حفظ العقار بنجاح")
                    },
                    onError = { onTriggerNotification?.invoke("❌ فشل حفظ العقار: ${it.message}") }
                )
            } catch (e: Exception) {
                com.serviseyem.utils.AppErrorLogManager.logFirestoreError("PropertyManagementVM", "Error preparing property save", e)
                onTriggerNotification?.invoke("❌ فشل حفظ العقار: ${e.message}")
            }
        }
    }

    fun deleteProperty(propertyId: String) {
        viewModelScope.launch {
            crud.deleteEntity("properties", propertyId, softDelete = true,
                onSuccess = {
                    val now = System.currentTimeMillis()
                    updateLocalProperty(propertyId) { it.copy(isDeleted = true, deletedAt = now, updatedAt = now) }
                    onTriggerNotification?.invoke("🗑️ تم نقل العقار للمهملات")
                },
                onError = { onTriggerNotification?.invoke("❌ فشل الحذف: ${it.message}") }
            )
        }
    }

    fun restoreProperty(propertyId: String) {
        viewModelScope.launch {
            crud.updateFields("properties", propertyId, mapOf("isDeleted" to false, "deletedAt" to null),
                onSuccess = {
                    updateLocalProperty(propertyId) { it.copy(isDeleted = false, deletedAt = null, updatedAt = System.currentTimeMillis()) }
                    onTriggerNotification?.invoke("♻️ تم استعادة العقار بنجاح")
                },
                onError = { onTriggerNotification?.invoke("❌ فشل استعادة العقار: ${it.message}") }
            )
        }
    }

    fun deletePropertyPermanently(propertyId: String) {
        viewModelScope.launch {
            crud.deleteEntity("properties", propertyId, softDelete = false,
                onSuccess = {
                    _properties.value = _properties.value.filterNot { it.id == propertyId }
                    onTriggerNotification?.invoke("🗑️ تم حذف العقار نهائياً")
                },
                onError = { onTriggerNotification?.invoke("❌ فشل الحذف النهائي: ${it.message}") }
            )
        }
    }

    fun setPropertyActive(propertyId: String, isActive: Boolean) {
        viewModelScope.launch {
            crud.toggleEntityStatus("properties", propertyId, "isActive", isActive,
                onSuccess = { updateLocalProperty(propertyId) { it.copy(isActive = isActive, updatedAt = System.currentTimeMillis()) } },
                onError = { onTriggerNotification?.invoke("❌ فشل تحديث التفعيل: ${it.message}") }
            )
        }
    }

    fun setPropertyPinned(propertyId: String, isPinned: Boolean) {
        viewModelScope.launch {
            crud.toggleEntityStatus("properties", propertyId, "isPinned", isPinned,
                onSuccess = { updateLocalProperty(propertyId) { it.copy(isPinned = isPinned, updatedAt = System.currentTimeMillis()) } },
                onError = { onTriggerNotification?.invoke("❌ فشل تحديث التثبيت: ${it.message}") }
            )
        }
    }

    fun setPropertyVip(propertyId: String, isVip: Boolean) {
        viewModelScope.launch {
            crud.toggleEntityStatus("properties", propertyId, "isVip", isVip,
                onSuccess = { updateLocalProperty(propertyId) { it.copy(isVip = isVip, updatedAt = System.currentTimeMillis()) } },
                onError = { onTriggerNotification?.invoke("❌ فشل تحديث VIP: ${it.message}") }
            )
        }
    }

    fun setPropertyVerified(propertyId: String, isVerified: Boolean) {
        viewModelScope.launch {
            crud.toggleEntityStatus("properties", propertyId, "isVerified", isVerified,
                onSuccess = { updateLocalProperty(propertyId) { it.copy(isVerified = isVerified, updatedAt = System.currentTimeMillis()) } },
                onError = { onTriggerNotification?.invoke("❌ فشل تحديث التوثيق: ${it.message}") }
            )
        }
    }

    fun setPropertyRecommended(propertyId: String, isRecommended: Boolean) {
        viewModelScope.launch {
            crud.toggleEntityStatus("properties", propertyId, "isRecommended", isRecommended,
                onSuccess = { updateLocalProperty(propertyId) { it.copy(isRecommended = isRecommended, updatedAt = System.currentTimeMillis()) } },
                onError = { onTriggerNotification?.invoke("❌ فشل تحديث التوصية: ${it.message}") }
            )
        }
    }

    fun setPropertyBlocked(propertyId: String, isBlocked: Boolean, reason: String = "") {
        viewModelScope.launch {
            crud.updateFields("properties", propertyId, mapOf("isBlocked" to isBlocked, "blockReason" to reason),
                onSuccess = { updateLocalProperty(propertyId) { it.copy(isBlocked = isBlocked, blockReason = reason, updatedAt = System.currentTimeMillis()) } },
                onError = { onTriggerNotification?.invoke("❌ فشل تحديث الحظر: ${it.message}") }
            )
        }
    }

    fun setPropertyChatDisabled(propertyId: String, isDisabled: Boolean) {
        viewModelScope.launch {
            crud.toggleEntityStatus("properties", propertyId, "isChatDisabled", isDisabled,
                onSuccess = { updateLocalProperty(propertyId) { it.copy(isChatDisabled = isDisabled, updatedAt = System.currentTimeMillis()) } },
                onError = { onTriggerNotification?.invoke("❌ فشل تحديث الدردشة: ${it.message}") }
            )
        }
    }

    fun setPropertyNotificationsDisabled(propertyId: String, isDisabled: Boolean) {
        viewModelScope.launch {
            crud.toggleEntityStatus("properties", propertyId, "isNotificationsDisabled", isDisabled,
                onSuccess = { updateLocalProperty(propertyId) { it.copy(isNotificationsDisabled = isDisabled, updatedAt = System.currentTimeMillis()) } },
                onError = { onTriggerNotification?.invoke("❌ فشل تحديث الإشعارات: ${it.message}") }
            )
        }
    }

    fun setPropertyPaymentEnabled(propertyId: String, isEnabled: Boolean) {
        viewModelScope.launch {
            crud.updateFields("properties", propertyId, mapOf("paymentEnabled" to isEnabled, "isPaymentEnabled" to isEnabled),
                onSuccess = { updateLocalProperty(propertyId) { it.copy(paymentEnabled = isEnabled, updatedAt = System.currentTimeMillis()) } },
                onError = { onTriggerNotification?.invoke("❌ فشل تحديث الدفع: ${it.message}") }
            )
        }
    }

    fun approvePropertyPdf(propertyId: String, approve: Boolean) {
        viewModelScope.launch {
            val statusStr = if (approve) "approved" else "rejected"
            crud.updateFields("properties", propertyId, mapOf("isPdfApproved" to approve, "pdfStatus" to statusStr),
                onSuccess = { updateLocalProperty(propertyId) { it.copy(pdfStatus = statusStr, updatedAt = System.currentTimeMillis()) } },
                onError = { onTriggerNotification?.invoke("❌ فشل تحديث حالة الملف: ${it.message}") }
            )
        }
    }
}
