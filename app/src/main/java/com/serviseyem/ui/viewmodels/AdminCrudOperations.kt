package com.serviseyem.ui.viewmodels

import com.google.firebase.firestore.FirebaseFirestore
import com.serviseyem.ui.*
import kotlinx.coroutines.tasks.await

class AdminCrudOperations(private val db: FirebaseFirestore) {

    companion object {
        val ALLOWED_COLLECTIONS = setOf(
            "providers",
            "pending_providers",
            "join_requests",
            "stores",
            "properties",
            "products",
            "jobs",
            "job_listings",
            "job_applications",
            "job_seekers",
            "bookings",
            "orders",
            "instant_requests",
            "special_offers",
            "offers",
            "coupons",
            "notifications",
            "supervisors",
            "admins",
            "admin_users",
            "users",
            "registered_users",
            "ratings",
            "reviews",
            "reports",
            "banners",
            "categories",
            "cities",
            "custom_profile_tabs",
            "settings",
            "settings_backups",
            "activity_logs",
            "admin_audit_logs",
            "audit_logs",
            "calls",
            "payment_wallets",
            "internal_wallets",
            "wallet_transactions",
            "payments",
            "transactions",
            "password_recovery_requests",
            "password_resets",
            "fcm_tokens",
            "chat_channels",
            "messages",
            "doctors",
            "medical",
            "restaurants",
            "galleries",
            "inventory",
            "appointments",
            "medical_appointments",
            "admin_secrets"
        )
    }

    private fun validateCollectionAndId(collection: String, id: String) {
        require(collection in ALLOWED_COLLECTIONS) {
            "Unauthorized or unknown Firestore collection: $collection"
        }
        require(id.isNotBlank()) {
            "Document ID cannot be blank for collection: $collection"
        }
    }

    suspend fun <T : Any> saveEntity(
        collection: String,
        id: String,
        data: T,
        onSuccess: () -> Unit = {},
        onError: (Exception) -> Unit = {}
    ) {
        try {
            validateCollectionAndId(collection, id)
            db.collection(collection).document(id).set(data).await()
            com.serviseyem.sync.FirestoreDeltaSyncManager.bumpVersionForCollectionAsync(db, collection)
            onSuccess()
        } catch (e: Exception) {
            com.serviseyem.utils.AppErrorLogManager.logFirestoreError("AdminCrudOperations", "Error saving entity in $collection/$id", e)
            onError(e)
        }
    }

    suspend fun deleteEntity(
        collection: String,
        id: String,
        softDelete: Boolean = true,
        onSuccess: () -> Unit = {},
        onError: (Exception) -> Unit = {}
    ) {
        try {
            validateCollectionAndId(collection, id)
            if (softDelete) {
                val now = System.currentTimeMillis()
                try {
                    db.collection(collection).document(id)
                        .update("isDeleted", true, "deletedAt", now, "updatedAt", now)
                        .await()
                } catch (_: Exception) {
                    db.collection(collection).document(id)
                        .set(mapOf("isDeleted" to true, "deletedAt" to now, "updatedAt" to now), com.google.firebase.firestore.SetOptions.merge())
                        .await()
                }
            } else {
                db.collection(collection).document(id).delete().await()
            }
            com.serviseyem.sync.FirestoreDeltaSyncManager.bumpVersionForCollectionAsync(db, collection)
            onSuccess()
        } catch (e: Exception) {
            com.serviseyem.utils.AppErrorLogManager.logFirestoreError("AdminCrudOperations", "Error deleting entity in $collection/$id (softDelete=$softDelete)", e)
            onError(e)
        }
    }

    suspend fun toggleEntityStatus(
        collection: String,
        id: String,
        field: String,
        value: Boolean,
        onSuccess: () -> Unit = {},
        onError: (Exception) -> Unit = {}
    ) {
        try {
            validateCollectionAndId(collection, id)
            val now = System.currentTimeMillis()
            try {
                db.collection(collection).document(id).update(mapOf(field to value, "updatedAt" to now)).await()
            } catch (_: Exception) {
                db.collection(collection).document(id)
                    .set(mapOf(field to value, "updatedAt" to now), com.google.firebase.firestore.SetOptions.merge())
                    .await()
            }
            com.serviseyem.sync.FirestoreDeltaSyncManager.bumpVersionForCollectionAsync(db, collection)
            onSuccess()
        } catch (e: Exception) {
            com.serviseyem.utils.AppErrorLogManager.logFirestoreError("AdminCrudOperations", "Error toggling $field in $collection/$id", e)
            onError(e)
        }
    }

    suspend fun updateFields(
        collection: String,
        id: String,
        fields: Map<String, Any?>,
        onSuccess: () -> Unit = {},
        onError: (Exception) -> Unit = {}
    ) {
        try {
            validateCollectionAndId(collection, id)
            val updatedFields = fields.toMutableMap().apply {
                if (!containsKey("updatedAt")) put("updatedAt", System.currentTimeMillis())
            }
            try {
                db.collection(collection).document(id).update(updatedFields).await()
            } catch (_: Exception) {
                db.collection(collection).document(id)
                    .set(updatedFields, com.google.firebase.firestore.SetOptions.merge())
                    .await()
            }
            com.serviseyem.sync.FirestoreDeltaSyncManager.bumpVersionForCollectionAsync(db, collection)
            onSuccess()
        } catch (e: Exception) {
            com.serviseyem.utils.AppErrorLogManager.logFirestoreError("AdminCrudOperations", "Error updating fields in $collection/$id", e)
            onError(e)
        }
    }
}
