package com.serviseyem.ui.helpers

import com.serviseyem.data.*
import com.serviseyem.ui.*
import com.serviseyem.data.models.*
import com.serviseyem.ui.MainViewModel
import com.serviseyem.ui.viewmodels.BookingDistributionMode
import com.serviseyem.ui.viewmodels.BookingFormFields
import com.google.firebase.firestore.*
import kotlinx.coroutines.tasks.await

/**
 * Helper class responsible for real-time Firestore listeners and synchronization.
 * Guarantees safe listener registration and teardown on ViewModel cleared.
 */
class RealtimeSyncHelper(private val db: FirebaseFirestore) {

    companion object {
        /**
         * Real-time listeners limit (default 50). Additional pages are fetched on demand via Firestore cursor pagination.
         */
        var REALTIME_QUERY_LIMIT: Long = 50L

        /**
         * Default on-demand query limit for cursor-based paginated data loading.
         */
        var ON_DEMAND_FETCH_LIMIT: Long = 50L
    }

    val firestoreListeners = java.util.concurrent.CopyOnWriteArrayList<ListenerRegistration>()
    val staffListeners = java.util.concurrent.CopyOnWriteArrayList<ListenerRegistration>()

    @Volatile
    private var lastProviderDoc: DocumentSnapshot? = null

    @Volatile
    private var lastStoreDoc: DocumentSnapshot? = null

    @Volatile
    private var lastPropertyDoc: DocumentSnapshot? = null

    private val paginationLock = Any()
    private val paginatedProvidersExtra = linkedMapOf<String, ProviderEntity>()
    private val paginatedStoresExtra = linkedMapOf<String, StoreEntity>()
    private val paginatedPropertiesExtra = linkedMapOf<String, PropertyEntity>()

    private fun Query.addStaffSnapshotListenerReg(listener: EventListener<QuerySnapshot>): ListenerRegistration? {
        return try {
            val reg = this.addSnapshotListener(listener)
            staffListeners.add(reg)
            reg
        } catch (e: Exception) {
            android.util.Log.w("RealtimeSyncHelper", "Failed to add staff listener: ${e.message}")
            null
        }
    }

    private fun Query.addSnapshotListenerReg(listener: EventListener<QuerySnapshot>): ListenerRegistration? {
        return try {
            val reg = this.addSnapshotListener(listener)
            firestoreListeners.add(reg)
            reg
        } catch (e: Exception) {
            android.util.Log.w("RealtimeSyncHelper", "Failed to add Query listener: ${e.message}")
            com.serviseyem.utils.AppErrorLogManager.logFirestoreError("RealtimeSyncHelper", "Failed to add Query listener", e)
            null
        }
    }

    private fun DocumentReference.addSnapshotListenerReg(listener: EventListener<DocumentSnapshot>): ListenerRegistration? {
        return try {
            val reg = this.addSnapshotListener(listener)
            firestoreListeners.add(reg)
            reg
        } catch (e: Exception) {
            android.util.Log.w("RealtimeSyncHelper", "Failed to add Document listener: ${e.message}")
            com.serviseyem.utils.AppErrorLogManager.logFirestoreError("RealtimeSyncHelper", "Failed to add Document listener", e)
            null
        }
    }

    fun clearStaffListeners() {
        try {
            val iterator = staffListeners.iterator()
            while (iterator.hasNext()) {
                try {
                    iterator.next().remove()
                } catch (e: Exception) {
                    android.util.Log.w("RealtimeSyncHelper", "Failed to remove staff listener: ${e.message}")
                }
            }
            staffListeners.clear()
        } catch (e: Exception) {
            android.util.Log.w("RealtimeSyncHelper", "clearStaffListeners warning: ${e.message}")
        }
    }

    fun clearListeners() {
        clearStaffListeners()
        synchronized(paginationLock) {
            lastProviderDoc = null
            lastStoreDoc = null
            lastPropertyDoc = null
            paginatedProvidersExtra.clear()
            paginatedStoresExtra.clear()
            paginatedPropertiesExtra.clear()
        }
        try {
            val iterator = firestoreListeners.iterator()
            while (iterator.hasNext()) {
                try {
                    iterator.next().remove()
                } catch (e: Exception) {
                    android.util.Log.w("RealtimeSyncHelper", "Failed to remove listener: ${e.message}")
                }
            }
            firestoreListeners.clear()
        } catch (e: Exception) {
            android.util.Log.w("RealtimeSyncHelper", "clearListeners warning: ${e.message}")
        }
    }

    private fun parseProviderDoc(doc: DocumentSnapshot): ProviderEntity? {
        return try {
            val parsed = doc.toObject(ProviderEntity::class.java)
            parsed?.copy(id = doc.id)
        } catch (e: Exception) {
            android.util.Log.w("RealtimeSyncHelper", "Fallback parseProviderDoc for ${doc.id}: ${e.message}")
            try {
                ProviderEntity(
                    id = doc.id,
                    name = doc.getString("name") ?: "",
                    phone = doc.getString("phone") ?: "",
                    categoryId = doc.getString("categoryId") ?: "",
                    area = doc.getString("area") ?: doc.getString("localArea") ?: "",
                    isVip = doc.getBoolean("isVip") ?: doc.getBoolean("vip") ?: false,
                    subscriptionStatus = doc.getString("subscriptionStatus") ?: "APPROVED",
                    isAvailable = doc.getBoolean("isAvailable") ?: doc.getBoolean("available") ?: true,
                    cityId = doc.getString("cityId") ?: "",
                    localNeighborhood = doc.getString("localNeighborhood") ?: "",
                    rating = (doc.getDouble("rating") ?: doc.getLong("rating")?.toDouble() ?: 5.0).toFloat(),
                    points = (doc.getLong("points") ?: 0L).toInt(),
                    isVerified = doc.getBoolean("isVerified") ?: doc.getBoolean("verified") ?: true,
                    isRecommended = doc.getBoolean("isRecommended") ?: doc.getBoolean("recommended") ?: true,
                    numReviews = (doc.getLong("numReviews") ?: 0L).toInt(),
                    coverImage = doc.getString("coverImage") ?: "",
                    profileImage = doc.getString("profileImage") ?: "",
                    previewPrice = doc.getDouble("previewPrice") ?: 1500.0,
                    latitude = doc.getDouble("latitude") ?: doc.getString("latitude")?.toDoubleOrNull() ?: 0.0,
                    longitude = doc.getDouble("longitude") ?: doc.getString("longitude")?.toDoubleOrNull() ?: 0.0,
                    customCategoryName = doc.getString("customCategoryName") ?: "",
                    profession = doc.getString("profession") ?: "",
                    specialization = doc.getString("specialization") ?: "",
                    isBlocked = doc.getBoolean("isBlocked") ?: doc.getBoolean("blocked") ?: false,
                    isChatDisabled = doc.getBoolean("isChatDisabled") ?: doc.getBoolean("chatDisabled") ?: false,
                    isDeleted = doc.getBoolean("isDeleted") ?: doc.getBoolean("deleted") ?: false,
                    providerType = doc.getString("providerType") ?: ""
                )
            } catch (_: Exception) {
                null
            }
        }
    }

    private fun parseStoreDoc(doc: DocumentSnapshot): StoreEntity? {
        return try {
            val obj = doc.toObject(StoreEntity::class.java)
            if (obj != null) {
                val isDel = doc.getBoolean("isDeleted") == true || doc.getBoolean("deleted") == true
                val act = doc.getBoolean("isActive") ?: doc.getBoolean("active") ?: true
                val appr = doc.getBoolean("isApproved") ?: doc.getBoolean("approved") ?: false
                val pin = doc.getBoolean("isPinned") == true || doc.getBoolean("pinned") == true
                val vip = doc.getBoolean("isVip") == true || doc.getBoolean("vip") == true
                val rec = doc.getBoolean("isRecommended") == true || doc.getBoolean("recommended") == true
                val ver = doc.getBoolean("isVerified") == true || doc.getBoolean("verified") == true
                val blk = doc.getBoolean("isBlocked") == true || doc.getBoolean("blocked") == true
                val chatDis = doc.getBoolean("isChatDisabled") == true || doc.getBoolean("chatDisabled") == true
                obj.copy(
                    id = doc.id,
                    isDeleted = isDel,
                    isActive = act,
                    isApproved = appr,
                    isPinned = pin,
                    isVip = vip,
                    isRecommended = rec,
                    isVerified = ver,
                    isBlocked = blk,
                    isChatDisabled = chatDis
                )
            } else null
        } catch (e: Exception) {
            android.util.Log.w("RealtimeSyncHelper", "Fallback parseStoreDoc for ${doc.id}: ${e.message}")
            try {
                StoreEntity(
                    id = doc.id,
                    sectionId = doc.getString("sectionId") ?: "stores",
                    name = doc.getString("name") ?: "",
                    description = doc.getString("description") ?: "",
                    phone = doc.getString("phone") ?: "",
                    categoryId = doc.getString("categoryId") ?: "",
                    cityId = doc.getString("cityId") ?: "",
                    localNeighborhood = doc.getString("localNeighborhood") ?: "",
                    coverImage = doc.getString("coverImage") ?: "",
                    logoImage = doc.getString("logoImage") ?: "",
                    rating = (doc.getDouble("rating") ?: doc.getLong("rating")?.toDouble() ?: 5.0).toFloat(),
                    numReviews = (doc.getLong("numReviews") ?: 0L).toInt(),
                    isActive = doc.getBoolean("isActive") ?: doc.getBoolean("active") ?: true,
                    isPinned = doc.getBoolean("isPinned") == true || doc.getBoolean("pinned") == true,
                    latitude = doc.getDouble("latitude") ?: doc.getString("latitude")?.toDoubleOrNull() ?: 0.0,
                    longitude = doc.getDouble("longitude") ?: doc.getString("longitude")?.toDoubleOrNull() ?: 0.0,
                    isDeleted = doc.getBoolean("isDeleted") == true || doc.getBoolean("deleted") == true,
                    isApproved = doc.getBoolean("isApproved") ?: doc.getBoolean("approved") ?: false,
                    isVip = doc.getBoolean("isVip") == true || doc.getBoolean("vip") == true,
                    isVerified = doc.getBoolean("isVerified") == true || doc.getBoolean("verified") == true,
                    isRecommended = doc.getBoolean("isRecommended") == true || doc.getBoolean("recommended") == true,
                    isBlocked = doc.getBoolean("isBlocked") == true || doc.getBoolean("blocked") == true,
                    medicalLicenseNo = doc.getString("medicalLicenseNo") ?: "",
                    commercialRegisterNo = doc.getString("commercialRegisterNo") ?: "",
                    providerType = doc.getString("providerType") ?: ""
                )
            } catch (_: Exception) {
                null
            }
        }
    }

    private fun parsePropertyDoc(doc: DocumentSnapshot): PropertyEntity? {
        return try {
            val obj = doc.toObject(PropertyEntity::class.java)
            if (obj != null) {
                val isDel = doc.getBoolean("isDeleted") == true || doc.getBoolean("deleted") == true
                val act = doc.getBoolean("isActive") ?: doc.getBoolean("active") ?: true
                val appr = doc.getBoolean("isApproved") ?: doc.getBoolean("approved") ?: false
                val pin = doc.getBoolean("isPinned") == true || doc.getBoolean("pinned") == true
                val vip = doc.getBoolean("isVip") == true || doc.getBoolean("vip") == true
                val rec = doc.getBoolean("isRecommended") == true || doc.getBoolean("recommended") == true
                val ver = doc.getBoolean("isVerified") == true || doc.getBoolean("verified") == true
                val blk = doc.getBoolean("isBlocked") == true || doc.getBoolean("blocked") == true
                obj.copy(
                    id = doc.id,
                    isDeleted = isDel,
                    isActive = act,
                    isApproved = appr,
                    isPinned = pin,
                    isVip = vip,
                    isRecommended = rec,
                    isVerified = ver,
                    isBlocked = blk
                )
            } else null
        } catch (e: Exception) {
            android.util.Log.w("RealtimeSyncHelper", "Fallback parsePropertyDoc for ${doc.id}: ${e.message}")
            try {
                PropertyEntity(
                    id = doc.id,
                    sectionId = doc.getString("sectionId") ?: "properties",
                    title = doc.getString("title") ?: "",
                    description = doc.getString("description") ?: "",
                    price = doc.getDouble("price") ?: doc.getLong("price")?.toDouble() ?: 0.0,
                    currency = doc.getString("currency") ?: "YER",
                    type = doc.getString("type") ?: "rent",
                    propertyType = doc.getString("propertyType") ?: "apartment",
                    phone = doc.getString("phone") ?: "",
                    cityId = doc.getString("cityId") ?: "",
                    localNeighborhood = doc.getString("localNeighborhood") ?: "",
                    rating = (doc.getDouble("rating") ?: doc.getLong("rating")?.toDouble() ?: 5.0).toFloat(),
                    numReviews = (doc.getLong("numReviews") ?: 0L).toInt(),
                    isActive = doc.getBoolean("isActive") ?: doc.getBoolean("active") ?: true,
                    isPinned = doc.getBoolean("isPinned") == true || doc.getBoolean("pinned") == true,
                    latitude = doc.getDouble("latitude") ?: doc.getString("latitude")?.toDoubleOrNull() ?: 0.0,
                    longitude = doc.getDouble("longitude") ?: doc.getString("longitude")?.toDoubleOrNull() ?: 0.0,
                    isDeleted = doc.getBoolean("isDeleted") == true || doc.getBoolean("deleted") == true,
                    isApproved = doc.getBoolean("isApproved") ?: doc.getBoolean("approved") ?: false,
                    isVip = doc.getBoolean("isVip") == true || doc.getBoolean("vip") == true,
                    isVerified = doc.getBoolean("isVerified") == true || doc.getBoolean("verified") == true,
                    isRecommended = doc.getBoolean("isRecommended") == true || doc.getBoolean("recommended") == true,
                    isBlocked = doc.getBoolean("isBlocked") == true || doc.getBoolean("blocked") == true
                )
            } catch (_: Exception) {
                null
            }
        }
    }

    fun setupRealtimeFirestoreListeners(appState: com.serviseyem.ui.helpers.AppState) {
        // 1. Settings (Document main_settings)
        db.collection("settings").document("main_settings").addSnapshotListenerReg { snapshot, error ->
            if (error != null) {
                android.util.Log.w("RealtimeSyncHelper", "Firestore sync listener error: ${error.message}", error)
                return@addSnapshotListenerReg
            }
            if (snapshot != null && snapshot.exists()) {
                try {
                    snapshot.toObject(AdminSettingsEntity::class.java)?.let { raw ->
                        val rawTheme = raw.activeThemeId.trim()
                        val effectiveTheme = rawTheme.ifBlank { "royal_burgundy_gold" }
                        val normalized = raw.copy(
                            ownerPassword = "",
                            activeThemeId = effectiveTheme
                        )
                        appState._settings.value = normalized
                        appState._maxKmRadius.value = normalized.maxSearchRadiusKm
                    }
                } catch (e: Exception) {
                    android.util.Log.w("RealtimeSyncHelper", "Sync parse/operation error: ${e.message}", e)
                }
            } else {
                appState._settings.value = AdminSettingsEntity()
            }
        }

        // 2. Categories (Listener 2)
        db.collection("categories").addSnapshotListenerReg { snapshot, error ->
            if (error != null) {
                android.util.Log.w("RealtimeSyncHelper", "Firestore sync listener error: ${error.message}", error)
                return@addSnapshotListenerReg
            }
            if (snapshot != null) {
                val fetched = snapshot.documents.mapNotNull { doc ->
                    try {
                        val obj = doc.toObject(CategoryEntity::class.java)
                        if (obj != null && obj.id.isEmpty()) {
                            obj.copy(id = doc.id)
                        } else {
                            obj
                        }
                    } catch (e: Exception) {
                        android.util.Log.w("RealtimeSyncHelper", "Sync parse/operation error: ${e.message}", e)
                        null
                    }
                }.distinctBy { it.id }.sortedWith(compareByDescending<CategoryEntity> { it.isPinned }.thenBy { it.order })
                appState._categories.value = fetched
            }
        }

        // 3. Cities (Listener 3)
        db.collection("cities").addSnapshotListenerReg { snapshot, error ->
            if (error != null) {
                android.util.Log.w("RealtimeSyncHelper", "Firestore sync listener error: ${error.message}", error)
                return@addSnapshotListenerReg
            }
            if (snapshot != null) {
                val fetched = snapshot.documents.mapNotNull { doc ->
                    try {
                        doc.toObject(CityEntity::class.java)
                    } catch (e: Exception) {
                        android.util.Log.w("RealtimeSyncHelper", "Sync parse/operation error: ${e.message}", e)
                        null
                    }
                }
                appState._cities.value = fetched
            }
        }

        // 4. Providers (Realtime first page + cursor pagination) (Listener 4)
        db.collection("providers").limit(REALTIME_QUERY_LIMIT).addSnapshotListenerReg { snapshot, error ->
            appState._isProvidersLoading.value = false
            if (error != null) {
                android.util.Log.w("RealtimeSyncHelper", "Providers listener error: ${error.message}")
                return@addSnapshotListenerReg
            }
            if (snapshot != null) {
                val headList = snapshot.documents.mapNotNull { parseProviderDoc(it) }
                val mergedAll = synchronized(paginationLock) {
                    if (paginatedProvidersExtra.isEmpty()) {
                        lastProviderDoc = snapshot.documents.lastOrNull()
                        appState._hasMoreProviders.value = snapshot.documents.size.toLong() >= REALTIME_QUERY_LIMIT
                    }
                    (headList + paginatedProvidersExtra.values).distinctBy { it.id }
                }

                val rawProviders = mergedAll.filter { !it.isDeleted }
                val activeList = rawProviders.filter { !it.isBlocked && (it.subscriptionStatus == "APPROVED" || it.subscriptionStatus == "ACTIVE" || it.subscriptionStatus.isBlank()) }
                val deletedList = mergedAll.filter { it.isDeleted }
                appState._allProvidersRaw.value = rawProviders
                appState._providers.value = activeList
                appState._deletedProviders.value = deletedList
            }
        }

        // 5. Stores (Realtime first page + cursor pagination) (Listener 5)
        db.collection("stores").limit(REALTIME_QUERY_LIMIT).addSnapshotListenerReg { snapshot, error ->
            if (error == null && snapshot != null) {
                val headList = snapshot.documents.mapNotNull { parseStoreDoc(it) }
                val mergedAll = synchronized(paginationLock) {
                    if (paginatedStoresExtra.isEmpty()) {
                        lastStoreDoc = snapshot.documents.lastOrNull()
                        appState._hasMoreStores.value = snapshot.documents.size.toLong() >= REALTIME_QUERY_LIMIT
                    }
                    (headList + paginatedStoresExtra.values).distinctBy { it.id }
                }
                val rawStores = mergedAll.filter { !it.isDeleted }
                val activeStores = rawStores.filter { it.isApproved && it.isActive && !it.isBlocked }
                appState._allStoresRaw.value = rawStores
                appState._stores.value = activeStores
            }
        }

        // 6. Properties (Realtime first page + cursor pagination) (Listener 6)
        db.collection("properties").limit(REALTIME_QUERY_LIMIT).addSnapshotListenerReg { snapshot, error ->
            if (error == null && snapshot != null) {
                val headList = snapshot.documents.mapNotNull { parsePropertyDoc(it) }
                val mergedAll = synchronized(paginationLock) {
                    if (paginatedPropertiesExtra.isEmpty()) {
                        lastPropertyDoc = snapshot.documents.lastOrNull()
                        appState._hasMoreProperties.value = snapshot.documents.size.toLong() >= REALTIME_QUERY_LIMIT
                    }
                    (headList + paginatedPropertiesExtra.values).distinctBy { it.id }
                }
                val rawProps = mergedAll.filter { !it.isDeleted }
                val activeProps = rawProps.filter { it.isApproved && it.isActive && !it.isBlocked }
                appState._allPropertiesRaw.value = rawProps
                appState._properties.value = activeProps
            }
        }

        // 7. Notifications (Realtime limit with pagination support) (Listener 7)
        db.collection("notifications").orderBy("timestamp", Query.Direction.DESCENDING).limit(REALTIME_QUERY_LIMIT).addSnapshotListenerReg { snapshot, error ->
            if (error != null) {
                android.util.Log.w("RealtimeSyncHelper", "Firestore sync listener error: ${error.message}", error)
                return@addSnapshotListenerReg
            }
            if (snapshot != null) {
                val fetched = snapshot.documents.mapNotNull { doc ->
                    try {
                        val obj = doc.toObject(NotificationEntity::class.java)
                        val finalObj = if (obj != null && obj.id.isEmpty()) {
                            obj.copy(id = doc.id)
                        } else {
                            obj
                        }
                        if (finalObj != null && finalObj.isValid()) finalObj else null
                    } catch (e: Exception) {
                        android.util.Log.w("RealtimeSyncHelper", "Sync parse/operation error: ${e.message}", e)
                        null
                    }
                }.distinctBy { it.id.ifBlank { "${it.title}_${it.timestamp}" } }.sortedByDescending { it.timestamp }
                appState._notifications.value = fetched
            }
        }

        // 8. Chat Channels (Realtime limit with pagination support) (Listener 8)
        db.collection("chat_channels").orderBy("timestamp", Query.Direction.DESCENDING).limit(REALTIME_QUERY_LIMIT).addSnapshotListenerReg { snapshot, error ->
            appState._isChatChannelsLoading.value = false
            if (error != null) {
                android.util.Log.w("RealtimeSyncHelper", "Firestore sync listener error: ${error.message}", error)
                return@addSnapshotListenerReg
            }
            if (snapshot != null) {
                val fetched = snapshot.documents.mapNotNull { doc ->
                    try {
                        doc.toObject(ChatChannelEntity::class.java)?.copy(id = doc.id)?.toCanonicalChannel()
                    } catch (e: Exception) {
                        android.util.Log.w("RealtimeSyncHelper", "Sync parse/operation error: ${e.message}", e)
                        null
                    }
                }.sortedByDescending { it.lastMessageTime.coerceAtLeast(it.timestamp) }
                appState._chatChannels.value = fetched
            }
        }

        // 12. Products & Services Realtime Snapshot Listener
        db.collection("products").limit(REALTIME_QUERY_LIMIT).addSnapshotListenerReg { snapshot, error ->
            if (error != null) {
                android.util.Log.w("RealtimeSyncHelper", "Firestore sync listener error: ${error.message}", error)
                return@addSnapshotListenerReg
            }
            if (snapshot != null) {
                val fetched = snapshot.documents.mapNotNull { doc ->
                    try {
                        val obj = doc.toObject(ProductEntity::class.java)
                        if (obj != null) {
                            val isDel = doc.getBoolean("isDeleted") == true || doc.getBoolean("deleted") == true
                            obj.copy(id = doc.id, isDeleted = isDel)
                        } else null
                    } catch (e: Exception) {
                        null
                    }
                }.filter { !it.isDeleted }
                appState._products.value = fetched
            }
        }

        // 13. Job Seekers Realtime Listener
        db.collection("job_seekers").limit(REALTIME_QUERY_LIMIT).addSnapshotListenerReg { snapshot, error ->
            if (error == null && snapshot != null) {
                val fetched = snapshot.documents.mapNotNull { doc ->
                    val data = doc.data?.toMutableMap() ?: mutableMapOf()
                    data["id"] = doc.id
                    data
                }
                appState._jobSeekers.value = fetched
            }
        }

        // 14. Admin & Role Permissions Matrix
        db.collection("settings").document("admin_permissions_matrix").addSnapshotListenerReg { snapshot, error ->
            if (error == null && snapshot != null && snapshot.exists()) {
                try {
                    @Suppress("UNCHECKED_CAST")
                    val activePerms = (snapshot.get("activePermissions") as? List<*>)
                        ?.mapNotNull { it?.toString() } ?: emptyList()
                    val roleMap = mutableMapOf<String, List<String>>()
                    val rawMatrices = snapshot.get("roleMatrices") as? Map<*, *>
                    rawMatrices?.forEach { (k, v) ->
                        val roleKey = k?.toString()?.uppercase()?.trim().orEmpty()
                        val list = (v as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
                        if (roleKey.isNotBlank()) roleMap[roleKey] = list
                    }
                    if (!roleMap.containsKey("ADMIN") && activePerms.isNotEmpty()) {
                        roleMap["ADMIN"] = activePerms
                    }
                    appState._adminPermissionsMatrix.value = roleMap["ADMIN"] ?: activePerms
                    appState._rolePermissionsMap.value = roleMap
                } catch (e: Exception) {
                    android.util.Log.w("RealtimeSyncHelper", "Sync parse/operation error: ${e.message}", e)
                }
            }
        }

        // 15. Quick Service Config
        db.collection("settings").document("quick_service").addSnapshotListenerReg { snapshot, error ->
            if (error == null && snapshot != null && snapshot.exists()) {
                try {
                    appState._quickServiceConfig.value = QuickServiceConfig(
                        isQuickServiceActive = snapshot.getBoolean("isQuickServiceActive") ?: true,
                        quickServiceTitle = snapshot.getString("quickServiceTitle") ?: "اطلب خدمتك الفورية ⚡",
                        quickServiceDescription = snapshot.getString("quickServiceDescription")
                            ?: "أرسل طلبك وسيصلك أقرب مقدم خدمة معتمد في دقائق",
                        allowAudioRecording = snapshot.getBoolean("allowAudioRecording") ?: true,
                        allowImageUpload = snapshot.getBoolean("allowImageUpload") ?: true,
                        allowLiveLocation = snapshot.getBoolean("allowLiveLocation") ?: true,
                        maxImagesAllowed = snapshot.getString("maxImagesAllowed") ?: "3",
                        maxAudioSeconds = snapshot.getString("maxAudioSeconds") ?: "60",
                        broadcastRadiusKm = snapshot.getString("broadcastRadiusKm") ?: "10",
                        defaultResponseWindowMinutes = snapshot.getString("defaultResponseWindowMinutes") ?: "5"
                    )
                } catch (e: Exception) {
                    android.util.Log.w("RealtimeSyncHelper", "Sync parse/operation error: ${e.message}", e)
                }
            }
        }

        // 16. Payment System Config
        db.collection("settings").document("payment_config").addSnapshotListenerReg { snapshot, error ->
            if (error == null && snapshot != null && snapshot.exists()) {
                try {
                    appState._paymentSystemConfig.value = PaymentSystemConfig(
                        systemEnabled = snapshot.getBoolean("systemEnabled") ?: true,
                        linkBookings = snapshot.getBoolean("linkBookings") ?: true,
                        linkStores = snapshot.getBoolean("linkStores") ?: true,
                        linkRestaurants = snapshot.getBoolean("linkRestaurants") ?: true,
                        linkMedical = snapshot.getBoolean("linkMedical") ?: true,
                        linkProperties = snapshot.getBoolean("linkProperties") ?: true,
                        linkJobs = snapshot.getBoolean("linkJobs") ?: true
                    )
                } catch (e: Exception) {
                    android.util.Log.w("RealtimeSyncHelper", "Sync parse/operation error: ${e.message}", e)
                }
            }
        }

        // 17. Auto Routing Config
        db.collection("settings").document("auto_routing").addSnapshotListenerReg { snapshot, error ->
            if (error == null && snapshot != null && snapshot.exists()) {
                try {
                    appState._autoRoutingConfig.value = AutoRoutingConfig(
                        isGeneralAutoRoutingEnabled = snapshot.getBoolean("isGeneralAutoRoutingEnabled") ?: true,
                        isStoresRoutingEnabled = snapshot.getBoolean("isStoresRoutingEnabled") ?: true,
                        storesCriteria = snapshot.getString("storesCriteria") ?: "الأقرب جغرافياً (GPS)",
                        storesRadiusKm = snapshot.getString("storesRadiusKm") ?: "15",
                        isMallsRoutingEnabled = snapshot.getBoolean("isMallsRoutingEnabled") ?: true,
                        mallsCriteria = snapshot.getString("mallsCriteria") ?: "الأقرب داخل نفس المدينة",
                        isRestaurantsRoutingEnabled = snapshot.getBoolean("isRestaurantsRoutingEnabled") ?: true,
                        restaurantsCriteria = snapshot.getString("restaurantsCriteria") ?: "أقرب مطعم مع أسرع تحضير",
                        restaurantsRadiusKm = snapshot.getString("restaurantsRadiusKm") ?: "10",
                        isMedicalRoutingEnabled = snapshot.getBoolean("isMedicalRoutingEnabled") ?: true,
                        medicalCriteria = snapshot.getString("medicalCriteria") ?: "أقرب طوارئ وتوفر التخصص",
                        isDeliveryRoutingEnabled = snapshot.getBoolean("isDeliveryRoutingEnabled") ?: true,
                        deliveryCriteria = snapshot.getString("deliveryCriteria") ?: "إسناد تلقائي لأقرب مندوب شاغر",
                        deliveryMaxRadiusKm = snapshot.getString("deliveryMaxRadiusKm") ?: "25"
                    )
                } catch (e: Exception) {
                    android.util.Log.w("RealtimeSyncHelper", "Sync parse/operation error: ${e.message}", e)
                }
            }
        }

        // 18. Registration Forms & Terms Config
        db.collection("settings").document("registration_forms").addSnapshotListenerReg { snapshot, error ->
            if (error == null && snapshot != null && snapshot.exists()) {
                try {
                    val termsMap = RegistrationFormsConfig.DEFAULT_TERMS.toMutableMap()
                    val rawTerms = snapshot.get("termsBySection") as? Map<*, *>
                    rawTerms?.forEach { (k, v) ->
                        val sec = k?.toString().orEmpty()
                        val valStr = v?.toString().orEmpty()
                        if (sec.isNotBlank() && valStr.isNotBlank()) termsMap[sec] = valStr
                    }
                    val fieldsList = mutableListOf<RegistrationCustomField>()
                    val rawFields = snapshot.get("customFields") as? List<*>
                    rawFields?.forEach { item ->
                        val map = item as? Map<*, *> ?: return@forEach
                        val label = map["label"]?.toString().orEmpty()
                        if (label.isNotBlank()) {
                            fieldsList.add(
                                RegistrationCustomField(
                                    id = map["id"]?.toString() ?: java.util.UUID.randomUUID().toString(),
                                    sectionKey = map["sectionKey"]?.toString() ?: "الفنيين والصيانة",
                                    label = label,
                                    fieldType = map["fieldType"]?.toString() ?: "نص",
                                    isRequired = (map["isRequired"] as? Boolean) ?: true
                                )
                            )
                        }
                    }
                    appState._registrationFormsConfig.value = RegistrationFormsConfig(
                        termsBySection = termsMap,
                        customFields = fieldsList
                    )
                } catch (e: Exception) {
                    android.util.Log.w("RealtimeSyncHelper", "Sync parse/operation error: ${e.message}", e)
                }
            }
        }

        // 19. Platform Home Sections & Services Order
        db.collection("settings").document("platform_sections").addSnapshotListenerReg { snapshot, error ->
            if (error == null && snapshot != null && snapshot.exists()) {
                try {
                    val rawList = snapshot.get("sections") as? List<*>
                    if (rawList != null && rawList.isNotEmpty()) {
                        val parsed = rawList.mapIndexedNotNull { idx, item ->
                            val m = item as? Map<*, *> ?: return@mapIndexedNotNull null
                            val id = m["id"]?.toString().orEmpty()
                            val titleAr = m["titleAr"]?.toString().orEmpty()
                            if (id.isBlank() || titleAr.isBlank()) return@mapIndexedNotNull null
                            PlatformHomeSection(
                                id = id,
                                titleAr = titleAr,
                                titleEn = m["titleEn"]?.toString().orEmpty(),
                                emoji = m["emoji"]?.toString()?.ifBlank { "✨" } ?: "✨",
                                subtitleAr = m["subtitleAr"]?.toString().orEmpty(),
                                routeKey = m["routeKey"]?.toString() ?: id,
                                isVisible = (m["isVisible"] as? Boolean) ?: true,
                                isBuiltIn = (m["isBuiltIn"] as? Boolean) ?: false,
                                order = (m["order"] as? Number)?.toInt() ?: idx,
                                linkToMap = (m["linkToMap"] as? Boolean) ?: true,
                                linkToOrders = (m["linkToOrders"] as? Boolean) ?: true,
                                linkToPayment = (m["linkToPayment"] as? Boolean) ?: false,
                                enableBookings = (m["enableBookings"] as? Boolean) ?: true,
                                sectionType = m["sectionType"]?.toString() ?: "خدمات وصيانة"
                            )
                        }.sortedBy { it.order }
                        if (parsed.isNotEmpty()) {
                            appState._platformHomeSections.value = parsed
                        }
                    }
                } catch (e: Exception) {
                    android.util.Log.w("RealtimeSyncHelper", "Sync parse/operation error: ${e.message}", e)
                }
            }
        }
    }

    fun setupStaffRealtimeListeners(appState: com.serviseyem.ui.helpers.AppState) {
        clearStaffListeners()

        // 1. Pending Providers (Staff Listener)
        db.collection("pending_providers").limit(REALTIME_QUERY_LIMIT).addStaffSnapshotListenerReg { snapshot, error ->
            if (error == null && snapshot != null) {
                val fetched = snapshot.documents.mapNotNull { doc ->
                    try {
                        val parsed = doc.toObject(PendingProviderEntity::class.java)
                        parsed?.copy(id = doc.id)
                    } catch (e: Exception) {
                        try {
                            PendingProviderEntity(
                                id = doc.id,
                                name = doc.getString("name") ?: doc.getString("ownerName") ?: "",
                                phone = doc.getString("phone") ?: "",
                                categoryId = doc.getString("categoryId") ?: "",
                                area = doc.getString("area") ?: "",
                                localNeighborhood = doc.getString("localNeighborhood") ?: "",
                                status = doc.getString("status") ?: "PENDING",
                                profession = doc.getString("profession") ?: "",
                                specialization = doc.getString("specialization") ?: "",
                                customCategoryName = doc.getString("customCategoryName") ?: "",
                                passwordHash = doc.getString("passwordHash") ?: doc.getString("password") ?: "",
                                ownerName = doc.getString("ownerName") ?: "",
                                description = doc.getString("description") ?: "",
                                workingHours = doc.getString("workingHours") ?: "",
                                hasDelivery = doc.getBoolean("hasDelivery") == true,
                                hasEmergency = doc.getBoolean("hasEmergency") == true,
                                experienceYears = doc.getString("experienceYears") ?: "",
                                submittedAt = doc.getLong("submittedAt") ?: doc.getLong("createdAt") ?: 0L,
                                ownerId = doc.getString("ownerId") ?: "",
                                uid = doc.getString("uid") ?: ""
                            )
                        } catch (ex: Exception) {
                            null
                        }
                    }
                }
                appState._pendingProviders.value = fetched
            }
        }

        // 2. Registered Users (Staff Listener)
        db.collection("registered_users").limit(REALTIME_QUERY_LIMIT).addStaffSnapshotListenerReg { snapshot, error ->
            if (error == null && snapshot != null) {
                val fetched = snapshot.documents.mapNotNull { doc ->
                    val data = doc.data?.toMutableMap() ?: mutableMapOf()
                    data["id"] = doc.id
                    data
                }
                appState._registeredUsersList.value = fetched
                appState._registeredUsersCount.value = fetched.size
            }
        }

        // 3. Fallback Sync from join_requests collection for any pending request (Staff Listener)
        db.collection("join_requests").whereEqualTo("status", "PENDING").limit(REALTIME_QUERY_LIMIT).addStaffSnapshotListenerReg { snapshot, error ->
            if (error == null && snapshot != null) {
                val currentPending = appState._pendingProviders.value.associateBy { it.id }.toMutableMap()
                var updated = false
                snapshot.documents.forEach { doc ->
                    val docId = doc.id
                    if (!currentPending.containsKey(docId)) {
                        val type = doc.getString("type") ?: "CLIENT"
                        val phone = doc.getString("phone") ?: ""
                        val name = doc.getString("businessName")?.takeIf { it.isNotBlank() }
                            ?: doc.getString("fullName")
                            ?: doc.getString("name")
                            ?: "طلب انضمام جديد"
                        val city = doc.getString("city") ?: doc.getString("area") ?: ""
                        val entity = PendingProviderEntity(
                            id = docId,
                            name = name,
                            phone = phone,
                            categoryId = type,
                            area = city,
                            localNeighborhood = doc.getString("neighborhood") ?: "",
                            status = "PENDING",
                            profession = type,
                            providerType = type,
                            ownerName = doc.getString("ownerName") ?: doc.getString("fullName") ?: "",
                            description = doc.getString("description") ?: "",
                            workingHours = doc.getString("workingHours") ?: "",
                            hasDelivery = doc.getBoolean("hasDelivery") == true,
                            hasEmergency = doc.getBoolean("hasEmergency") == true,
                            experienceYears = doc.getString("experienceYears") ?: "",
                            submittedAt = doc.getLong("submittedAt") ?: doc.getLong("createdAt") ?: 0L,
                            uid = doc.getString("uid") ?: ""
                        )
                        currentPending[docId] = entity
                        updated = true
                    }
                }
                if (updated) {
                    appState._pendingProviders.value = currentPending.values.toList()
                }
            }
        }
    }

    // ============================================
    // On-Demand Loading (Suspend functions - Load on Demand)
    // ============================================

    suspend fun loadOnDemandInitialData(appState: AppState) {
        try {
            // Read booking settings once
            val bfDoc = db.collection("settings").document("booking_fields").get().await()
            if (bfDoc.exists()) {
                bfDoc.toObject(BookingFormFields::class.java)?.let { appState._bookingFormFields.value = it }
            }
            val dmDoc = db.collection("settings").document("distribution_mode").get().await()
            if (dmDoc.exists()) {
                dmDoc.getString("mode")?.let { modeStr ->
                    try { appState._distributionMode.value = BookingDistributionMode.valueOf(modeStr) } catch (_: Exception) {}
                }
            }

            appState._banners.value = loadBanners(ON_DEMAND_FETCH_LIMIT)
            appState._customProfileTabs.value = loadCustomProfileTabs()
            appState._colorPalettes.value = loadColorThemes()
            appState._products.value = loadProducts(ON_DEMAND_FETCH_LIMIT)
            appState._jobListings.value = loadJobListings(ON_DEMAND_FETCH_LIMIT)
        } catch (e: Exception) {
            android.util.Log.w("RealtimeSyncHelper", "Initial data fetch error: ${e.message}")
        }
    }

    suspend fun loadNextProvidersPage(appState: AppState, pageSize: Long = ON_DEMAND_FETCH_LIMIT): Boolean {
        val cursor = synchronized(paginationLock) { lastProviderDoc }
        if (!appState._hasMoreProviders.value || appState._isLoadingMore.value || cursor == null) return false
        appState._isLoadingMore.value = true
        return try {
            val snap = db.collection("providers")
                .startAfter(cursor)
                .limit(pageSize)
                .get()
                .await()
            val docs = snap.documents
            val parsed = docs.mapNotNull { parseProviderDoc(it) }
            val merged = synchronized(paginationLock) {
                lastProviderDoc = docs.lastOrNull() ?: lastProviderDoc
                appState._hasMoreProviders.value = docs.size.toLong() >= pageSize
                parsed.forEach { paginatedProvidersExtra[it.id] = it }
                (appState._allProvidersRaw.value + parsed).distinctBy { it.id }
            }
            val rawProviders = merged.filter { !it.isDeleted }
            val activeList = rawProviders.filter { !it.isBlocked && (it.subscriptionStatus == "APPROVED" || it.subscriptionStatus == "ACTIVE" || it.subscriptionStatus.isBlank()) }
            appState._allProvidersRaw.value = rawProviders
            appState._providers.value = activeList
            docs.isNotEmpty()
        } catch (e: Exception) {
            android.util.Log.w("RealtimeSyncHelper", "loadNextProvidersPage failed: ${e.message}")
            false
        } finally {
            appState._isLoadingMore.value = false
        }
    }

    suspend fun loadNextStoresPage(appState: AppState, pageSize: Long = ON_DEMAND_FETCH_LIMIT): Boolean {
        val cursor = synchronized(paginationLock) { lastStoreDoc }
        if (!appState._hasMoreStores.value || appState._isLoadingMore.value || cursor == null) return false
        appState._isLoadingMore.value = true
        return try {
            val snap = db.collection("stores")
                .startAfter(cursor)
                .limit(pageSize)
                .get()
                .await()
            val docs = snap.documents
            val parsed = docs.mapNotNull { parseStoreDoc(it) }
            val merged = synchronized(paginationLock) {
                lastStoreDoc = docs.lastOrNull() ?: lastStoreDoc
                appState._hasMoreStores.value = docs.size.toLong() >= pageSize
                parsed.forEach { paginatedStoresExtra[it.id] = it }
                (appState._allStoresRaw.value + parsed).distinctBy { it.id }
            }
            val rawStores = merged.filter { !it.isDeleted }
            val activeStores = rawStores.filter { it.isApproved && it.isActive && !it.isBlocked }
            appState._allStoresRaw.value = rawStores
            appState._stores.value = activeStores
            docs.isNotEmpty()
        } catch (e: Exception) {
            android.util.Log.w("RealtimeSyncHelper", "loadNextStoresPage failed: ${e.message}")
            false
        } finally {
            appState._isLoadingMore.value = false
        }
    }

    suspend fun loadNextPropertiesPage(appState: AppState, pageSize: Long = ON_DEMAND_FETCH_LIMIT): Boolean {
        val cursor = synchronized(paginationLock) { lastPropertyDoc }
        if (!appState._hasMoreProperties.value || appState._isLoadingMore.value || cursor == null) return false
        appState._isLoadingMore.value = true
        return try {
            val snap = db.collection("properties")
                .startAfter(cursor)
                .limit(pageSize)
                .get()
                .await()
            val docs = snap.documents
            val parsed = docs.mapNotNull { parsePropertyDoc(it) }
            val merged = synchronized(paginationLock) {
                lastPropertyDoc = docs.lastOrNull() ?: lastPropertyDoc
                appState._hasMoreProperties.value = docs.size.toLong() >= pageSize
                parsed.forEach { paginatedPropertiesExtra[it.id] = it }
                (appState._allPropertiesRaw.value + parsed).distinctBy { it.id }
            }
            val rawProps = merged.filter { !it.isDeleted }
            val activeProps = rawProps.filter { it.isApproved && it.isActive && !it.isBlocked }
            appState._allPropertiesRaw.value = rawProps
            appState._properties.value = activeProps
            docs.isNotEmpty()
        } catch (e: Exception) {
            android.util.Log.w("RealtimeSyncHelper", "loadNextPropertiesPage failed: ${e.message}")
            false
        } finally {
            appState._isLoadingMore.value = false
        }
    }

    suspend fun loadRegisteredUsers(limit: Long = ON_DEMAND_FETCH_LIMIT): List<Map<String, Any>> {
        return try {
            db.collection("registered_users")
                .limit(limit)
                .get()
                .await()
                .documents
                .mapNotNull { doc ->
                    val data = doc.data?.toMutableMap() ?: mutableMapOf()
                    data["id"] = doc.id
                    data
                }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun loadInternalWallets(
        limit: Long = ON_DEMAND_FETCH_LIMIT,
        userId: String = "",
        customerPhone: String = ""
    ): List<InternalWalletEntity> {
        return try {
            val cleanPhone = AppPreferenceHelper.normalizePhoneNumber(customerPhone)
            val all = db.collection("internal_wallets")
                .limit(limit)
                .get()
                .await()
                .documents
                .mapNotNull { it.toObject(InternalWalletEntity::class.java) }
            if (userId.isBlank() && cleanPhone.isBlank()) {
                all
            } else {
                all.filter { w ->
                    (userId.isNotBlank() && w.id == userId) ||
                        (cleanPhone.isNotBlank() && (AppPreferenceHelper.normalizePhoneNumber(w.ownerPhone) == cleanPhone || AppPreferenceHelper.normalizePhoneNumber(w.id) == cleanPhone))
                }
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun loadWalletTransactions(
        limit: Long = ON_DEMAND_FETCH_LIMIT,
        userId: String = "",
        customerPhone: String = ""
    ): List<WalletTransactionEntity> {
        return try {
            val cleanPhone = AppPreferenceHelper.normalizePhoneNumber(customerPhone)
            val all = db.collection("wallet_transactions")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .limit(limit)
                .get()
                .await()
                .documents
                .mapNotNull { it.toObject(WalletTransactionEntity::class.java) }
            if (userId.isBlank() && cleanPhone.isBlank()) {
                all
            } else {
                all.filter { tx ->
                    (userId.isNotBlank() && tx.walletId == userId) ||
                        (cleanPhone.isNotBlank() && AppPreferenceHelper.normalizePhoneNumber(tx.walletId) == cleanPhone)
                }
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun loadBanners(limit: Long = ON_DEMAND_FETCH_LIMIT): List<BannerEntity> {
        return try {
            db.collection("banners")
                .limit(limit)
                .get()
                .await()
                .documents
                .mapNotNull { doc ->
                    try {
                        doc.toObject(BannerEntity::class.java)
                    } catch (e: Exception) {
                        null
                    }
                }.sortedBy { it.order }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun loadPendingProviders(limit: Long = ON_DEMAND_FETCH_LIMIT): List<PendingProviderEntity> {
        return try {
            db.collection("pending_providers")
                .limit(limit)
                .get()
                .await()
                .documents
                .mapNotNull { doc ->
                    try {
                        val parsed = doc.toObject(PendingProviderEntity::class.java)
                        parsed?.copy(id = doc.id)
                    } catch (e: Exception) {
                        null
                    }
                }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun loadBookings(limit: Long = ON_DEMAND_FETCH_LIMIT): List<BookingEntity> {
        return try {
            db.collection("bookings")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(limit)
                .get()
                .await()
                .documents
                .mapNotNull { it.toObject(BookingEntity::class.java) }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun loadReports(limit: Long = ON_DEMAND_FETCH_LIMIT): List<ReportEntity> {
        return try {
            db.collection("reports")
                .limit(limit)
                .get()
                .await()
                .documents
                .mapNotNull { it.toObject(ReportEntity::class.java) }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun loadSupervisors(limit: Long = ON_DEMAND_FETCH_LIMIT): List<SupervisorEntity> {
        return try {
            db.collection("supervisors")
                .limit(limit)
                .get()
                .await()
                .documents
                .mapNotNull { it.toObject(SupervisorEntity::class.java) }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun loadColorThemes(): List<ColorPaletteEntity> {
        return try {
            db.collection("color_themes")
                .get()
                .await()
                .documents
                .mapNotNull { it.toObject(ColorPaletteEntity::class.java) }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun loadCustomProfileTabs(): List<CustomProfileTabEntity> {
        return try {
            db.collection("custom_profile_tabs")
                .get()
                .await()
                .documents
                .mapNotNull { it.toObject(CustomProfileTabEntity::class.java) }
                .sortedBy { it.displayOrder }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun loadJobs(limit: Long = ON_DEMAND_FETCH_LIMIT): List<JobEntity> {
        return try {
            db.collection("jobs")
                .limit(limit)
                .get()
                .await()
                .documents
                .mapNotNull { doc ->
                    try {
                        val obj = doc.toObject(JobEntity::class.java)
                        if (obj != null) {
                            val isDel = doc.getBoolean("isDeleted") == true || doc.getBoolean("deleted") == true
                            val act = doc.getBoolean("isActive") ?: doc.getBoolean("active") ?: true
                            val pin = doc.getBoolean("isPinned") == true || doc.getBoolean("pinned") == true
                            obj.copy(id = doc.id, isDeleted = isDel, isActive = act, isPinned = pin)
                        } else null
                    } catch (e: Exception) {
                        null
                    }
                }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun loadJobListings(limit: Long = ON_DEMAND_FETCH_LIMIT): List<JobEntity> {
        return try {
            db.collection("job_listings")
                .limit(limit)
                .get()
                .await()
                .documents
                .mapNotNull { doc ->
                    try {
                        val obj = doc.toObject(JobEntity::class.java)
                        if (obj != null) {
                            val isDel = doc.getBoolean("isDeleted") == true || doc.getBoolean("deleted") == true
                            val act = doc.getBoolean("isActive") ?: doc.getBoolean("active") ?: true
                            val pin = doc.getBoolean("isPinned") == true || doc.getBoolean("pinned") == true
                            obj.copy(id = doc.id, isDeleted = isDel, isActive = act, isPinned = pin)
                        } else null
                    } catch (e: Exception) {
                        null
                    }
                }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun loadJobApplications(limit: Long = ON_DEMAND_FETCH_LIMIT): List<JobApplicationEntity> {
        return try {
            db.collection("job_applications")
                .limit(limit)
                .get()
                .await()
                .documents
                .mapNotNull { it.toObject(JobApplicationEntity::class.java)?.copy(id = it.id) }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun loadRatings(limit: Long = ON_DEMAND_FETCH_LIMIT): List<RatingEntity> {
        return try {
            db.collection("ratings")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .limit(limit)
                .get()
                .await()
                .documents
                .mapNotNull { it.toObject(RatingEntity::class.java)?.copy(id = it.id) }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun loadOrders(limit: Long = ON_DEMAND_FETCH_LIMIT): List<OrderEntity> {
        return try {
            db.collection("orders")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .limit(limit)
                .get()
                .await()
                .documents
                .mapNotNull { it.toObject(OrderEntity::class.java)?.copy(id = it.id) }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun loadOffers(limit: Long = ON_DEMAND_FETCH_LIMIT): List<Offer> {
        return try {
            val primary = db.collection("offers")
                .limit(limit)
                .get()
                .await()
                .documents
                .mapNotNull { doc ->
                    try {
                        doc.toObject(Offer::class.java)?.copy(id = doc.id)
                    } catch (e: Exception) {
                        null
                    }
                }
            if (primary.isNotEmpty()) {
                primary
            } else {
                db.collection("special_offers")
                    .limit(limit)
                    .get()
                    .await()
                    .documents
                    .mapNotNull { doc ->
                        try {
                            doc.toObject(Offer::class.java)?.copy(id = doc.id)
                        } catch (e: Exception) {
                            null
                        }
                    }
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun loadRequestOffers(limit: Long = ON_DEMAND_FETCH_LIMIT): List<RequestOfferEntity> {
        return try {
            val topLevel = db.collection("request_offers")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(limit)
                .get()
                .await()
                .documents
                .mapNotNull { it.toObject(RequestOfferEntity::class.java)?.copy(id = it.id) }
            if (topLevel.isNotEmpty()) {
                topLevel
            } else {
                db.collectionGroup("offers")
                    .limit(limit)
                    .get()
                    .await()
                    .documents
                    .mapNotNull { it.toObject(RequestOfferEntity::class.java)?.copy(id = it.id) }
                    .sortedByDescending { it.createdAt }
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun loadInstantRequests(limit: Long = ON_DEMAND_FETCH_LIMIT): List<InstantRequestEntity> {
        return try {
            val docs = db.collection("instant_requests")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(limit)
                .get()
                .await()
                .documents
                .mapNotNull { it.toObject(InstantRequestEntity::class.java)?.copy(id = it.id) }
            val now = System.currentTimeMillis()
            docs.map { req ->
                if ((req.status == "WAITING_FOR_OFFERS" || req.status == "REVIEWING_OFFERS") && now > req.expiresAt) {
                    req.copy(status = "EXPIRED")
                } else req
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun loadPayments(
        limit: Long = ON_DEMAND_FETCH_LIMIT,
        userId: String = "",
        customerPhone: String = ""
    ): List<PaymentEntity> {
        return try {
            val cleanPhone = AppPreferenceHelper.normalizePhoneNumber(customerPhone)
            val all = db.collection("payments")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(limit)
                .get()
                .await()
                .documents
                .mapNotNull { it.toObject(PaymentEntity::class.java)?.copy(id = it.id) }
            if (userId.isBlank() && cleanPhone.isBlank()) {
                all
            } else {
                all.filter { p ->
                    (userId.isNotBlank() && (p.userId == userId || p.providerId == userId)) ||
                        (cleanPhone.isNotBlank() && (AppPreferenceHelper.normalizePhoneNumber(p.userId) == cleanPhone || AppPreferenceHelper.normalizePhoneNumber(p.walletNumber) == cleanPhone))
                }
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun loadPaymentWallets(limit: Long = ON_DEMAND_FETCH_LIMIT): List<PaymentWalletEntity> {
        return try {
            db.collection("payment_wallets")
                .limit(limit)
                .get()
                .await()
                .documents
                .mapNotNull { it.toObject(PaymentWalletEntity::class.java)?.copy(id = it.id) }
                .sortedBy { it.displayOrder }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun loadCoupons(limit: Long = ON_DEMAND_FETCH_LIMIT): List<CouponEntity> {
        return try {
            db.collection("coupons")
                .limit(limit)
                .get()
                .await()
                .documents
                .mapNotNull { it.toObject(CouponEntity::class.java) }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun loadCalls(limit: Long = ON_DEMAND_FETCH_LIMIT): List<CallEntity> {
        return try {
            db.collection("calls")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .limit(limit)
                .get()
                .await()
                .documents
                .mapNotNull { it.toObject(CallEntity::class.java) }
                .sortedByDescending { it.timestamp }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun loadProducts(limit: Long = ON_DEMAND_FETCH_LIMIT): List<ProductEntity> {
        return try {
            db.collection("products")
                .limit(limit)
                .get()
                .await()
                .documents
                .mapNotNull { doc ->
                    try {
                        val obj = doc.toObject(ProductEntity::class.java)
                        if (obj != null) {
                            val isDel = doc.getBoolean("isDeleted") == true || doc.getBoolean("deleted") == true
                            obj.copy(id = doc.id, isDeleted = isDel)
                        } else null
                    } catch (e: Exception) {
                        null
                    }
                }.filter { !it.isDeleted }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun loadActivityLogs(limit: Long = ON_DEMAND_FETCH_LIMIT): List<ActivityLogEntity> {
        return try {
            db.collection("activity_logs")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .limit(limit)
                .get()
                .await()
                .documents
                .mapNotNull { it.toObject(ActivityLogEntity::class.java)?.copy(id = it.id) }
                .sortedByDescending { it.timestamp }
        } catch (e: Exception) {
            emptyList()
        }
    }

    // ============================================
    // 🔍 Server-Side Search Methods (Addressing Scalability)
    // ============================================

    suspend fun searchProviders(query: String, limit: Long = 30): List<ProviderEntity> {
        return try {
            val q = query.trim()
            if (q.isEmpty()) return emptyList()
            
            // Search by name prefix
            val results = db.collection("providers")
                .whereGreaterThanOrEqualTo("name", q)
                .whereLessThanOrEqualTo("name", q + "\uf8ff")
                .limit(limit)
                .get()
                .await()
                .documents
                .mapNotNull { it.toObject(ProviderEntity::class.java)?.copy(id = it.id) }
                .filter { !it.isDeleted && !it.isBlocked }
            
            if (results.isEmpty()) {
                db.collection("providers")
                    .whereEqualTo("phone", q)
                    .limit(limit)
                    .get()
                    .await()
                    .documents
                    .mapNotNull { it.toObject(ProviderEntity::class.java)?.copy(id = it.id) }
                    .filter { !it.isDeleted && !it.isBlocked }
            } else results
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun searchStores(query: String, limit: Long = 30): List<StoreEntity> {
        return try {
            val q = query.trim()
            if (q.isEmpty()) return emptyList()
            
            db.collection("stores")
                .whereGreaterThanOrEqualTo("name", q)
                .whereLessThanOrEqualTo("name", q + "\uf8ff")
                .limit(limit)
                .get()
                .await()
                .documents
                .mapNotNull { it.toObject(StoreEntity::class.java)?.copy(id = it.id) }
                .filter { !it.isDeleted && it.isApproved && it.isActive && !it.isBlocked }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun searchProperties(query: String, limit: Long = 30): List<PropertyEntity> {
        return try {
            val q = query.trim()
            if (q.isEmpty()) return emptyList()
            
            db.collection("properties")
                .whereGreaterThanOrEqualTo("title", q)
                .whereLessThanOrEqualTo("title", q + "\uf8ff")
                .limit(limit)
                .get()
                .await()
                .documents
                .mapNotNull { it.toObject(PropertyEntity::class.java)?.copy(id = it.id) }
                .filter { !it.isDeleted && it.isApproved && it.isActive && !it.isBlocked }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun searchJobs(query: String, limit: Long = 30): List<JobEntity> {
        return try {
            val q = query.trim()
            if (q.isEmpty()) return emptyList()
            
            db.collection("jobs")
                .whereGreaterThanOrEqualTo("title", q)
                .whereLessThanOrEqualTo("title", q + "\uf8ff")
                .limit(limit)
                .get()
                .await()
                .documents
                .mapNotNull { it.toObject(JobEntity::class.java)?.copy(id = it.id) }
                .filter { !it.isDeleted && (it.isApproved || it.isActive) }
        } catch (e: Exception) {
            emptyList()
        }
    }
}
