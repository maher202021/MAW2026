package com.serviseyem.data.repositories

import android.content.Context
import com.serviseyem.data.PropertyEntity
import com.serviseyem.data.ProviderEntity
import com.serviseyem.data.StoreEntity

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

class MapRepository(context: Context? = null) {
    private val appContext: Context? = context?.applicationContext
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()

    suspend fun getProviders(): List<ProviderEntity> {
        return try {
            com.serviseyem.sync.FirestoreDeltaSyncManager.syncCollectionDelta(
                db = firestore,
                context = appContext,
                collection = "providers",
                versionKey = "providers",
                clazz = ProviderEntity::class.java,
                idSelector = { it.id },
                isDeletedSelector = { it.isDeleted },
                docParser = { doc ->
                    try { doc.toObject(ProviderEntity::class.java)?.copy(id = doc.id) } catch (_: Exception) { null }
                },
                limit = com.serviseyem.sync.FirestoreDeltaSyncManager.DEFAULT_DELTA_LIMIT
            )
        } catch (e: Exception) {
            Log.w("MapRepository", "Failed to fetch providers: ${e.message}")
            emptyList()
        }
    }

    suspend fun getStores(): List<StoreEntity> {
        return try {
            com.serviseyem.sync.FirestoreDeltaSyncManager.syncCollectionDelta(
                db = firestore,
                context = appContext,
                collection = "stores",
                versionKey = "stores",
                clazz = StoreEntity::class.java,
                idSelector = { it.id },
                isDeletedSelector = { it.isDeleted },
                docParser = { doc ->
                    try { doc.toObject(StoreEntity::class.java)?.copy(id = doc.id) } catch (_: Exception) { null }
                },
                limit = com.serviseyem.sync.FirestoreDeltaSyncManager.DEFAULT_DELTA_LIMIT
            )
        } catch (e: Exception) {
            Log.w("MapRepository", "Failed to fetch stores: ${e.message}")
            emptyList()
        }
    }

    suspend fun getProperties(): List<PropertyEntity> {
        return try {
            com.serviseyem.sync.FirestoreDeltaSyncManager.syncCollectionDelta(
                db = firestore,
                context = appContext,
                collection = "properties",
                versionKey = "properties",
                clazz = PropertyEntity::class.java,
                idSelector = { it.id },
                isDeletedSelector = { it.isDeleted },
                docParser = { doc ->
                    try { doc.toObject(PropertyEntity::class.java)?.copy(id = doc.id) } catch (_: Exception) { null }
                },
                limit = com.serviseyem.sync.FirestoreDeltaSyncManager.DEFAULT_DELTA_LIMIT
            )
        } catch (e: Exception) {
            Log.w("MapRepository", "Failed to fetch properties: ${e.message}")
            emptyList()
        }
    }
}
