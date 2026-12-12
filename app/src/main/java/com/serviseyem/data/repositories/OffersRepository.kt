package com.serviseyem.data.repositories

import android.content.Context
import com.serviseyem.data.LocalAppCacheManager
import com.serviseyem.data.SpecialOfferEntity
import com.google.firebase.firestore.FirebaseFirestore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OffersRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val firestore: FirebaseFirestore,
    private val cacheManager: LocalAppCacheManager
) {
    suspend fun getOffers(): Result<List<SpecialOfferEntity>> {
        return try {
            var offers = com.serviseyem.sync.FirestoreDeltaSyncManager.syncCollectionDelta(
                db = firestore,
                context = context,
                collection = "special_offers",
                versionKey = "offers",
                clazz = SpecialOfferEntity::class.java,
                idSelector = { it.id },
                docParser = { doc ->
                    val isDel = doc.getBoolean("isDeleted") == true || doc.getBoolean("deleted") == true
                    if (isDel) null else doc.toObject(SpecialOfferEntity::class.java)?.copy(id = doc.id)
                },
                supportsHardDelete = true,
                limit = com.serviseyem.sync.FirestoreDeltaSyncManager.DEFAULT_DELTA_LIMIT
            )

            if (offers.isEmpty()) {
                val legacySnapshot = firestore.collection("offers")
                    .limit(com.serviseyem.sync.FirestoreDeltaSyncManager.DEFAULT_DELTA_LIMIT)
                    .get()
                    .await()
                offers = legacySnapshot.documents.mapNotNull { doc ->
                    doc.toObject(SpecialOfferEntity::class.java)?.copy(id = doc.id)
                }
            }

            cacheManager.saveOffersCache(SpecialOfferEntity.serializeList(offers))
            Result.success(offers)
        } catch (e: Exception) {
            val fallbackStr = cacheManager.getOffersCacheRaw()
            val fallback = if (fallbackStr != "[]") SpecialOfferEntity.parseList(fallbackStr) else emptyList()
            if (fallback.isNotEmpty()) {
                Result.success(fallback)
            } else {
                Result.failure(e)
            }
        }
    }

    suspend fun getOffersForProvider(providerId: String, limit: Long = 20): Result<List<SpecialOfferEntity>> {
        val pid = providerId.trim()
        if (pid.isBlank()) return Result.success(emptyList())
        return try {
            val snapshot = firestore.collection("special_offers")
                .whereEqualTo("providerId", pid)
                .limit(limit)
                .get()
                .await()
            var list = snapshot.documents.mapNotNull { doc ->
                doc.toObject(SpecialOfferEntity::class.java)?.copy(id = doc.id)
            }
            if (list.isEmpty()) {
                val legacySnapshot = firestore.collection("offers")
                    .whereEqualTo("providerId", pid)
                    .limit(limit)
                    .get()
                    .await()
                list = legacySnapshot.documents.mapNotNull { doc ->
                    doc.toObject(SpecialOfferEntity::class.java)?.copy(id = doc.id)
                }
            }
            if (list.isEmpty()) {
                list = readLocalCache().filter { it.providerId == pid }
            }
            Result.success(list)
        } catch (_: Exception) {
            val fallback = readLocalCache().filter { it.providerId == pid }
            Result.success(fallback)
        }
    }

    private fun readLocalCache(): MutableList<SpecialOfferEntity> {
        val raw = cacheManager.getOffersCacheRaw()
        return if (raw.isNotBlank() && raw != "[]") {
            SpecialOfferEntity.parseList(raw).toMutableList()
        } else {
            mutableListOf()
        }
    }

    suspend fun addOffer(offer: SpecialOfferEntity): Result<Unit> {
        return try {
            val docId = offer.id.ifBlank { java.util.UUID.randomUUID().toString() }
            val finalOffer = offer.copy(id = docId, updatedAt = System.currentTimeMillis())
            firestore.collection("special_offers").document(docId).set(finalOffer).await()
            try {
                firestore.collection("offers").document(docId).set(finalOffer).await()
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                android.util.Log.w("OffersRepository", "Secondary offers sync failed: ${e.message}")
            }
            com.serviseyem.sync.FirestoreDeltaSyncManager.bumpVersion(firestore, "offers")
            val currentOffers = readLocalCache()
            if (currentOffers.none { it.id == docId }) {
                currentOffers.add(0, finalOffer)
            }
            cacheManager.saveOffersCache(SpecialOfferEntity.serializeList(currentOffers))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateOffer(offer: SpecialOfferEntity): Result<Unit> {
        return try {
            val docId = offer.id.ifBlank { java.util.UUID.randomUUID().toString() }
            val finalOffer = offer.copy(id = docId, updatedAt = System.currentTimeMillis())
            firestore.collection("special_offers").document(docId).set(finalOffer).await()
            try {
                firestore.collection("offers").document(docId).set(finalOffer).await()
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                android.util.Log.w("OffersRepository", "Secondary offers update failed: ${e.message}")
            }
            com.serviseyem.sync.FirestoreDeltaSyncManager.bumpVersion(firestore, "offers")
            val currentOffers = readLocalCache().map {
                if (it.id == docId) finalOffer else it
            }
            cacheManager.saveOffersCache(SpecialOfferEntity.serializeList(currentOffers))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteOffer(offerId: String): Result<Unit> {
        return try {
            firestore.collection("special_offers").document(offerId).delete().await()
            try {
                firestore.collection("offers").document(offerId).delete().await()
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                android.util.Log.w("OffersRepository", "Secondary offers delete failed: ${e.message}")
            }
            com.serviseyem.sync.FirestoreDeltaSyncManager.bumpVersion(firestore, "offers")
            val currentOffers = readLocalCache().filter { it.id != offerId }
            cacheManager.saveOffersCache(SpecialOfferEntity.serializeList(currentOffers))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
