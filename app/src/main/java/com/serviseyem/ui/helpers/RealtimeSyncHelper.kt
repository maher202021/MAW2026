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

    @Volatile
    private var appContext: android.content.Context? = null

    fun initContext(context: android.content.Context) {
        appContext = context.applicationContext
    }

    companion object {
        /**
         * Real-time listeners limit (default 20). Additional pages are fetched on demand via Firestore cursor pagination.
         */
        var REALTIME_QUERY_LIMIT: Long = 20L

        /**
         * Default on-demand query limit for delta & cursor-based paginated data loading.
         */
        var ON_DEMAND_FETCH_LIMIT: Long = 20L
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

    /**
     * الاستماع الحي يقتصر فقط على العناصر الفورية الحرجة لتوفير استهلاك حصة Firebase Spark المجانية:
     * (الإعدادات الرئيسية + الإشعارات المخصصة + قنوات المحادثات الخاصة بالمستخدم).
     * الأدلة والكتالوجات فَتُجلب تفاضلياً عبر FirestoreDeltaSyncManager.
     */
    fun setupRealtimeFirestoreListeners(
        appState: com.serviseyem.ui.helpers.AppState,
        userId: String = "",
        userPhone: String = "",
        adminRole: String = "GUEST"
    ) {
        // 1. Settings (Document main_settings) - قراءة عامة خفيفة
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

        val currentAuthUser = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
        if (currentAuthUser == null) {
            // الزوار غير المسجلين في Firebase Auth لا يملكون صلاحية قراءة الإشعارات أو المحادثات
            // تجنّب فتح مستمعات تسبب PERMISSION_DENIED وإعادة محاولات تستهلك الشبكة
            appState._isChatChannelsLoading.value = false
            return
        }

        val isStaffUser = adminRole.trim().uppercase() in setOf("OWNER", "SUPER_ADMIN", "MAIN_ADMIN", "ADMIN", "SUPERVISOR")
        val cleanPhone = AppPreferenceHelper.normalizePhoneNumber(userPhone)
        val identityKeys = listOfNotNull(
            currentAuthUser.uid.takeIf { it.isNotBlank() },
            userId.trim().takeIf { it.isNotBlank() && !it.startsWith("USR_GUEST_") && it != "guest" },
            cleanPhone.takeIf { it.length >= 7 },
            userPhone.trim().takeIf { it.length >= 7 }
        ).distinct().take(10)

        // 2. Notifications (Scoped by role/identity to comply strictly with Firestore Rules)
        if (isStaffUser) {
            db.collection("notifications").orderBy("timestamp", Query.Direction.DESCENDING).limit(REALTIME_QUERY_LIMIT).addSnapshotListenerReg { snapshot, error ->
                if (error != null) {
                    android.util.Log.w("RealtimeSyncHelper", "Notifications listener error: ${error.message}", error)
                    return@addSnapshotListenerReg
                }
                if (snapshot != null) {
                    val fetched = snapshot.documents.mapNotNull { doc ->
                        try {
                            val obj = doc.toObject(NotificationEntity::class.java)
                            val finalObj = if (obj != null && obj.id.isEmpty()) obj.copy(id = doc.id) else obj
                            if (finalObj != null && finalObj.isValid()) finalObj else null
                        } catch (_: Exception) { null }
                    }.distinctBy { it.id.ifBlank { "${it.title}_${it.timestamp}" } }.sortedByDescending { it.timestamp }
                    appState._notifications.value = fetched
                }
            }
        } else {
            val notifLock = Any()
            var broadcastNotifs = emptyList<NotificationEntity>()
            var targetedNotifs = emptyList<NotificationEntity>()
            fun publishScopedNotifs() {
                synchronized(notifLock) {
                    val merged = (targetedNotifs + broadcastNotifs)
                        .distinctBy { it.id.ifBlank { "${it.title}_${it.timestamp}" } }
                        .sortedByDescending { it.timestamp }
                    appState._notifications.value = merged
                }
            }

            db.collection("notifications")
                .whereEqualTo("isBroadcast", true)
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .limit(10L)
                .addSnapshotListenerReg { snapshot, error ->
                    if (error != null) {
                        android.util.Log.w("RealtimeSyncHelper", "Broadcast notifications listener error: ${error.message}")
                        return@addSnapshotListenerReg
                    }
                    if (snapshot != null) {
                        broadcastNotifs = snapshot.documents.mapNotNull { doc ->
                            runCatching {
                                val obj = doc.toObject(NotificationEntity::class.java)
                                val finalObj = if (obj != null && obj.id.isEmpty()) obj.copy(id = doc.id) else obj
                                if (finalObj != null && finalObj.isValid()) finalObj else null
                            }.getOrNull()
                        }
                        publishScopedNotifs()
                    }
                }

            if (identityKeys.isNotEmpty()) {
                db.collection("notifications")
                    .whereIn("targetValue", identityKeys)
                    .orderBy("timestamp", Query.Direction.DESCENDING)
                    .limit(REALTIME_QUERY_LIMIT)
                    .addSnapshotListenerReg { snapshot, error ->
                        if (error != null) {
                            android.util.Log.w("RealtimeSyncHelper", "Targeted notifications listener error: ${error.message}")
                            return@addSnapshotListenerReg
                        }
                        if (snapshot != null) {
                            targetedNotifs = snapshot.documents.mapNotNull { doc ->
                                runCatching {
                                    val obj = doc.toObject(NotificationEntity::class.java)
                                    val finalObj = if (obj != null && obj.id.isEmpty()) obj.copy(id = doc.id) else obj
                                    if (finalObj != null && finalObj.isValid()) finalObj else null
                                }.getOrNull()
                            }
                            publishScopedNotifs()
                        }
                    }
            }
        }

        // 3. Chat Channels (Scoped to participant or staff)
        if (isStaffUser) {
            db.collection("chat_channels").orderBy("timestamp", Query.Direction.DESCENDING).limit(REALTIME_QUERY_LIMIT).addSnapshotListenerReg { snapshot, error ->
                appState._isChatChannelsLoading.value = false
                if (error != null) {
                    android.util.Log.w("RealtimeSyncHelper", "Chat channels listener error: ${error.message}", error)
                    return@addSnapshotListenerReg
                }
                if (snapshot != null) {
                    val fetched = snapshot.documents.mapNotNull { doc ->
                        try {
                            doc.toObject(ChatChannelEntity::class.java)?.copy(id = doc.id)?.toCanonicalChannel()
                        } catch (_: Exception) { null }
                    }.sortedByDescending { it.lastMessageTime.coerceAtLeast(it.timestamp) }
                    appState._chatChannels.value = fetched
                }
            }
        } else if (identityKeys.isNotEmpty()) {
            db.collection("chat_channels")
                .whereArrayContainsAny("participants", identityKeys)
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .limit(REALTIME_QUERY_LIMIT)
                .addSnapshotListenerReg { snapshot, error ->
                    appState._isChatChannelsLoading.value = false
                    if (error != null) {
                        android.util.Log.w("RealtimeSyncHelper", "User chat channels listener error: ${error.message}")
                        return@addSnapshotListenerReg
                    }
                    if (snapshot != null) {
                        val fetched = snapshot.documents.mapNotNull { doc ->
                            try {
                                doc.toObject(ChatChannelEntity::class.java)?.copy(id = doc.id)?.toCanonicalChannel()
                            } catch (_: Exception) { null }
                        }.sortedByDescending { it.lastMessageTime.coerceAtLeast(it.timestamp) }
                        appState._chatChannels.value = fetched
                    }
                }
        } else {
            appState._isChatChannelsLoading.value = false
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
    // Two-Layer Delta Sync Loading (meta/versions + updatedAt + Local Cache)
    // ============================================

    suspend fun loadOnDemandInitialData(appState: AppState, forceRefresh: Boolean = false) {
        val ctx = appContext
        try {
            // 0. قراءة مستند meta/versions مرة واحدة لهذه الدورة
            com.serviseyem.sync.FirestoreDeltaSyncManager.fetchRemoteVersions(db, force = forceRefresh)

            // 1. مستندات الإعدادات التفاضلية
            com.serviseyem.sync.FirestoreDeltaSyncManager.syncDocumentDelta(
                db, ctx, "settings", "booking_fields", "booking_fields", force = forceRefresh
            )?.let { m ->
                appState._bookingFormFields.value = BookingFormFields(
                    tripleName = (m["tripleName"] as? Boolean) ?: true,
                    phoneNumber = (m["phoneNumber"] as? Boolean) ?: true,
                    serviceType = (m["serviceType"] as? Boolean) ?: true,
                    residenceArea = (m["residenceArea"] as? Boolean) ?: true,
                    preferredTime = (m["preferredTime"] as? Boolean) ?: true,
                    description = (m["description"] as? Boolean) ?: false,
                    tripleNameRequired = (m["tripleNameRequired"] as? Boolean) ?: true,
                    phoneNumberRequired = (m["phoneNumberRequired"] as? Boolean) ?: true,
                    serviceTypeRequired = (m["serviceTypeRequired"] as? Boolean) ?: true,
                    residenceAreaRequired = (m["residenceAreaRequired"] as? Boolean) ?: true,
                    preferredTimeRequired = (m["preferredTimeRequired"] as? Boolean) ?: true,
                    descriptionRequired = (m["descriptionRequired"] as? Boolean) ?: false
                )
            }

            com.serviseyem.sync.FirestoreDeltaSyncManager.syncDocumentDelta(
                db, ctx, "settings", "distribution_mode", "distribution_mode", force = forceRefresh
            )?.get("mode")?.toString()?.let { modeStr ->
                try { appState._distributionMode.value = BookingDistributionMode.valueOf(modeStr) } catch (_: Exception) {}
            }

            com.serviseyem.sync.FirestoreDeltaSyncManager.syncDocumentDelta(
                db, ctx, "settings", "admin_permissions_matrix", "admin_permissions_matrix", force = forceRefresh
            )?.let { m ->
                val activePerms = (m["activePermissions"] as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
                val roleMap = mutableMapOf<String, List<String>>()
                val rawMatrices = m["roleMatrices"] as? Map<*, *>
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
            }

            com.serviseyem.sync.FirestoreDeltaSyncManager.syncDocumentDelta(
                db, ctx, "settings", "quick_service", "quick_service", force = forceRefresh
            )?.let { m ->
                appState._quickServiceConfig.value = QuickServiceConfig(
                    isQuickServiceActive = (m["isQuickServiceActive"] as? Boolean) ?: true,
                    quickServiceTitle = m["quickServiceTitle"]?.toString() ?: "اطلب خدمتك الفورية ⚡",
                    quickServiceDescription = m["quickServiceDescription"]?.toString()
                        ?: "أرسل طلبك وسيصلك أقرب مقدم خدمة معتمد في دقائق",
                    allowAudioRecording = (m["allowAudioRecording"] as? Boolean) ?: true,
                    allowImageUpload = (m["allowImageUpload"] as? Boolean) ?: true,
                    allowLiveLocation = (m["allowLiveLocation"] as? Boolean) ?: true,
                    maxImagesAllowed = m["maxImagesAllowed"]?.toString() ?: "3",
                    maxAudioSeconds = m["maxAudioSeconds"]?.toString() ?: "60",
                    broadcastRadiusKm = m["broadcastRadiusKm"]?.toString() ?: "10",
                    defaultResponseWindowMinutes = m["defaultResponseWindowMinutes"]?.toString() ?: "5"
                )
            }

            com.serviseyem.sync.FirestoreDeltaSyncManager.syncDocumentDelta(
                db, ctx, "settings", "payment_config", "payment_config", force = forceRefresh
            )?.let { m ->
                appState._paymentSystemConfig.value = PaymentSystemConfig(
                    systemEnabled = (m["systemEnabled"] as? Boolean) ?: true,
                    linkBookings = (m["linkBookings"] as? Boolean) ?: true,
                    linkStores = (m["linkStores"] as? Boolean) ?: true,
                    linkRestaurants = (m["linkRestaurants"] as? Boolean) ?: true,
                    linkMedical = (m["linkMedical"] as? Boolean) ?: true,
                    linkProperties = (m["linkProperties"] as? Boolean) ?: true,
                    linkJobs = (m["linkJobs"] as? Boolean) ?: true
                )
            }

            com.serviseyem.sync.FirestoreDeltaSyncManager.syncDocumentDelta(
                db, ctx, "settings", "auto_routing", "auto_routing", force = forceRefresh
            )?.let { m ->
                appState._autoRoutingConfig.value = AutoRoutingConfig(
                    isGeneralAutoRoutingEnabled = (m["isGeneralAutoRoutingEnabled"] as? Boolean) ?: true,
                    isStoresRoutingEnabled = (m["isStoresRoutingEnabled"] as? Boolean) ?: true,
                    storesCriteria = m["storesCriteria"]?.toString() ?: "الأقرب جغرافياً (GPS)",
                    storesRadiusKm = m["storesRadiusKm"]?.toString() ?: "15",
                    isMallsRoutingEnabled = (m["isMallsRoutingEnabled"] as? Boolean) ?: true,
                    mallsCriteria = m["mallsCriteria"]?.toString() ?: "الأقرب داخل نفس المدينة",
                    isRestaurantsRoutingEnabled = (m["isRestaurantsRoutingEnabled"] as? Boolean) ?: true,
                    restaurantsCriteria = m["restaurantsCriteria"]?.toString() ?: "أقرب مطعم مع أسرع تحضير",
                    restaurantsRadiusKm = m["restaurantsRadiusKm"]?.toString() ?: "10",
                    isMedicalRoutingEnabled = (m["isMedicalRoutingEnabled"] as? Boolean) ?: true,
                    medicalCriteria = m["medicalCriteria"]?.toString() ?: "أقرب طوارئ وتوفر التخصص",
                    isDeliveryRoutingEnabled = (m["isDeliveryRoutingEnabled"] as? Boolean) ?: true,
                    deliveryCriteria = m["deliveryCriteria"]?.toString() ?: "إسناد تلقائي لأقرب مندوب شاغر",
                    deliveryMaxRadiusKm = m["deliveryMaxRadiusKm"]?.toString() ?: "25"
                )
            }

            com.serviseyem.sync.FirestoreDeltaSyncManager.syncDocumentDelta(
                db, ctx, "settings", "registration_forms", "registration_forms", force = forceRefresh
            )?.let { m ->
                val termsMap = RegistrationFormsConfig.DEFAULT_TERMS.toMutableMap()
                val rawTerms = m["termsBySection"] as? Map<*, *>
                rawTerms?.forEach { (k, v) ->
                    val sec = k?.toString().orEmpty()
                    val valStr = v?.toString().orEmpty()
                    if (sec.isNotBlank() && valStr.isNotBlank()) termsMap[sec] = valStr
                }
                val fieldsList = mutableListOf<RegistrationCustomField>()
                val rawFields = m["customFields"] as? List<*>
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
            }

            com.serviseyem.sync.FirestoreDeltaSyncManager.syncDocumentDelta(
                db, ctx, "settings", "platform_sections", "platform_sections", force = forceRefresh
            )?.let { m ->
                val rawList = m["sections"] as? List<*>
                if (rawList != null && rawList.isNotEmpty()) {
                    val parsed = rawList.mapIndexedNotNull { idx, item ->
                        val sm = item as? Map<*, *> ?: return@mapIndexedNotNull null
                        val id = sm["id"]?.toString().orEmpty()
                        val titleAr = sm["titleAr"]?.toString().orEmpty()
                        if (id.isBlank() || titleAr.isBlank()) return@mapIndexedNotNull null
                        PlatformHomeSection(
                            id = id,
                            titleAr = titleAr,
                            titleEn = sm["titleEn"]?.toString().orEmpty(),
                            emoji = sm["emoji"]?.toString()?.ifBlank { "✨" } ?: "✨",
                            subtitleAr = sm["subtitleAr"]?.toString().orEmpty(),
                            routeKey = sm["routeKey"]?.toString() ?: id,
                            isVisible = (sm["isVisible"] as? Boolean) ?: true,
                            isBuiltIn = (sm["isBuiltIn"] as? Boolean) ?: false,
                            order = (sm["order"] as? Number)?.toInt() ?: idx,
                            linkToMap = (sm["linkToMap"] as? Boolean) ?: true,
                            linkToOrders = (sm["linkToOrders"] as? Boolean) ?: true,
                            linkToPayment = (sm["linkToPayment"] as? Boolean) ?: false,
                            enableBookings = (sm["enableBookings"] as? Boolean) ?: true,
                            sectionType = sm["sectionType"]?.toString() ?: "خدمات وصيانة"
                        )
                    }.sortedBy { it.order }
                    if (parsed.isNotEmpty()) {
                        appState._platformHomeSections.value = parsed
                    }
                }
            }

            // 2. المجموعات المرجعية شبه الثابتة
            appState._categories.value = com.serviseyem.sync.FirestoreDeltaSyncManager.syncCollectionDelta(
                db = db, context = ctx, collection = "categories", versionKey = "categories",
                clazz = CategoryEntity::class.java, idSelector = { it.id },
                sortComparator = compareByDescending<CategoryEntity> { it.isPinned }.thenBy { it.order },
                docParser = { doc ->
                    try {
                        val obj = doc.toObject(CategoryEntity::class.java)
                        if (obj != null && obj.id.isEmpty()) obj.copy(id = doc.id) else obj
                    } catch (_: Exception) { null }
                },
                force = forceRefresh, supportsHardDelete = true, limit = 50L
            )

            appState._cities.value = com.serviseyem.sync.FirestoreDeltaSyncManager.syncCollectionDelta(
                db = db, context = ctx, collection = "cities", versionKey = "cities",
                clazz = CityEntity::class.java, idSelector = { it.id },
                sortComparator = compareBy { it.sortOrder },
                docParser = { doc ->
                    try { doc.toObject(CityEntity::class.java)?.let { if (it.id.isEmpty()) it.copy(id = doc.id) else it } } catch (_: Exception) { null }
                },
                force = forceRefresh, supportsHardDelete = true, limit = 50L
            )

            // 3. الفنيون، المتاجر، والعقارات (مزامنة تفاضلية بحد 20)
            val allProviders = com.serviseyem.sync.FirestoreDeltaSyncManager.syncCollectionDelta(
                db = db, context = ctx, collection = "providers", versionKey = "providers",
                clazz = ProviderEntity::class.java, idSelector = { it.id },
                docParser = { parseProviderDoc(it) },
                force = forceRefresh, limit = ON_DEMAND_FETCH_LIMIT
            )
            val mergedProviders = synchronized(paginationLock) {
                appState._hasMoreProviders.value = allProviders.size.toLong() >= ON_DEMAND_FETCH_LIMIT
                (allProviders + paginatedProvidersExtra.values).distinctBy { it.id }
            }
            val rawProviders = mergedProviders.filter { !it.isDeleted }
            appState._allProvidersRaw.value = rawProviders
            appState._providers.value = rawProviders.filter {
                !it.isBlocked && (it.subscriptionStatus == "APPROVED" || it.subscriptionStatus == "ACTIVE" || it.subscriptionStatus.isBlank())
            }
            appState._deletedProviders.value = mergedProviders.filter { it.isDeleted }
            appState._isProvidersLoading.value = false

            val allStores = com.serviseyem.sync.FirestoreDeltaSyncManager.syncCollectionDelta(
                db = db, context = ctx, collection = "stores", versionKey = "stores",
                clazz = StoreEntity::class.java, idSelector = { it.id },
                docParser = { parseStoreDoc(it) },
                force = forceRefresh, limit = ON_DEMAND_FETCH_LIMIT
            )
            val mergedStores = synchronized(paginationLock) {
                appState._hasMoreStores.value = allStores.size.toLong() >= ON_DEMAND_FETCH_LIMIT
                (allStores + paginatedStoresExtra.values).distinctBy { it.id }
            }
            val rawStores = mergedStores.filter { !it.isDeleted }
            appState._allStoresRaw.value = rawStores
            appState._stores.value = rawStores.filter { it.isApproved && it.isActive && !it.isBlocked }

            val allProperties = com.serviseyem.sync.FirestoreDeltaSyncManager.syncCollectionDelta(
                db = db, context = ctx, collection = "properties", versionKey = "properties",
                clazz = PropertyEntity::class.java, idSelector = { it.id },
                docParser = { parsePropertyDoc(it) },
                force = forceRefresh, limit = ON_DEMAND_FETCH_LIMIT
            )
            val mergedProps = synchronized(paginationLock) {
                appState._hasMoreProperties.value = allProperties.size.toLong() >= ON_DEMAND_FETCH_LIMIT
                (allProperties + paginatedPropertiesExtra.values).distinctBy { it.id }
            }
            val rawProps = mergedProps.filter { !it.isDeleted }
            appState._allPropertiesRaw.value = rawProps
            appState._properties.value = rawProps.filter { it.isApproved && it.isActive && !it.isBlocked }

            // 4. البنرات والتبويبات والألوان والمنتجات والوظائف (بدون تكرار products)
            appState._banners.value = com.serviseyem.sync.FirestoreDeltaSyncManager.syncCollectionDelta(
                db = db, context = ctx, collection = "banners", versionKey = "banners",
                clazz = BannerEntity::class.java, idSelector = { it.id },
                sortComparator = compareBy { it.order },
                docParser = { doc -> try { doc.toObject(BannerEntity::class.java)?.copy(id = doc.id) } catch (_: Exception) { null } },
                force = forceRefresh, supportsHardDelete = true, limit = ON_DEMAND_FETCH_LIMIT
            )

            appState._customProfileTabs.value = com.serviseyem.sync.FirestoreDeltaSyncManager.syncCollectionDelta(
                db = db, context = ctx, collection = "custom_profile_tabs", versionKey = "custom_profile_tabs",
                clazz = CustomProfileTabEntity::class.java, idSelector = { it.id },
                sortComparator = compareBy { it.displayOrder },
                docParser = { doc -> try { doc.toObject(CustomProfileTabEntity::class.java)?.copy(id = doc.id) } catch (_: Exception) { null } },
                force = forceRefresh, supportsHardDelete = true, limit = ON_DEMAND_FETCH_LIMIT
            )

            appState._colorPalettes.value = com.serviseyem.sync.FirestoreDeltaSyncManager.syncCollectionDelta(
                db = db, context = ctx, collection = "color_themes", versionKey = "color_themes",
                clazz = ColorPaletteEntity::class.java, idSelector = { it.id },
                docParser = { doc -> try { doc.toObject(ColorPaletteEntity::class.java)?.copy(id = doc.id) } catch (_: Exception) { null } },
                force = forceRefresh, supportsHardDelete = true, limit = 50L
            )

            appState._products.value = com.serviseyem.sync.FirestoreDeltaSyncManager.syncCollectionDelta(
                db = db, context = ctx, collection = "products", versionKey = "products",
                clazz = ProductEntity::class.java, idSelector = { it.id },
                isDeletedSelector = { it.isDeleted },
                docParser = { doc ->
                    try {
                        val obj = doc.toObject(ProductEntity::class.java)
                        if (obj != null) {
                            val isDel = doc.getBoolean("isDeleted") == true || doc.getBoolean("deleted") == true
                            obj.copy(id = doc.id, isDeleted = isDel)
                        } else null
                    } catch (_: Exception) { null }
                },
                force = forceRefresh, limit = ON_DEMAND_FETCH_LIMIT
            )

            val syncedJobs = com.serviseyem.sync.FirestoreDeltaSyncManager.syncCollectionDelta(
                db = db, context = ctx, collection = "jobs", versionKey = "jobs",
                clazz = JobEntity::class.java, idSelector = { it.id },
                docParser = { doc ->
                    try {
                        val obj = doc.toObject(JobEntity::class.java)
                        if (obj != null) {
                            val isDel = doc.getBoolean("isDeleted") == true || doc.getBoolean("deleted") == true
                            val act = doc.getBoolean("isActive") ?: doc.getBoolean("active") ?: true
                            val pin = doc.getBoolean("isPinned") == true || doc.getBoolean("pinned") == true
                            obj.copy(id = doc.id, isDeleted = isDel, isActive = act, isPinned = pin)
                        } else null
                    } catch (_: Exception) { null }
                },
                force = forceRefresh, limit = ON_DEMAND_FETCH_LIMIT
            )

            val syncedJobListings = com.serviseyem.sync.FirestoreDeltaSyncManager.syncCollectionDelta(
                db = db, context = ctx, collection = "job_listings", versionKey = "job_listings",
                clazz = JobEntity::class.java, idSelector = { it.id },
                docParser = { doc ->
                    try {
                        val obj = doc.toObject(JobEntity::class.java)
                        if (obj != null) {
                            val isDel = doc.getBoolean("isDeleted") == true || doc.getBoolean("deleted") == true
                            val act = doc.getBoolean("isActive") ?: doc.getBoolean("active") ?: true
                            val pin = doc.getBoolean("isPinned") == true || doc.getBoolean("pinned") == true
                            obj.copy(id = doc.id, isDeleted = isDel, isActive = act, isPinned = pin)
                        } else null
                    } catch (_: Exception) { null }
                },
                force = forceRefresh, limit = ON_DEMAND_FETCH_LIMIT
            )
            appState._jobListings.value = syncedJobListings
            appState._jobs.value = (syncedJobs + syncedJobListings)
                .distinctBy { it.id }
                .sortedWith(compareByDescending<JobEntity> { it.isPinned }.thenByDescending { it.createdAt })

            appState._jobSeekers.value = com.serviseyem.sync.FirestoreDeltaSyncManager.syncMapCollectionDelta(
                db = db, context = ctx, collection = "job_seekers", versionKey = "job_seekers",
                force = forceRefresh, limit = ON_DEMAND_FETCH_LIMIT
            )
        } catch (e: Exception) {
            appState._isProvidersLoading.value = false
            android.util.Log.w("RealtimeSyncHelper", "Delta initial data fetch error: ${e.message}")
        }
    }

    suspend fun loadNextProvidersPage(appState: AppState, pageSize: Long = ON_DEMAND_FETCH_LIMIT): Boolean {
        val cursor = synchronized(paginationLock) { lastProviderDoc }
        val lastId = appState._allProvidersRaw.value.lastOrNull()?.id?.takeIf { it.isNotBlank() }
        if (!appState._hasMoreProviders.value || appState._isLoadingMore.value || (cursor == null && lastId == null)) return false
        appState._isLoadingMore.value = true
        return try {
            val snap = if (cursor != null) {
                db.collection("providers").orderBy(FieldPath.documentId()).startAfter(cursor).limit(pageSize).get().await()
            } else {
                db.collection("providers").orderBy(FieldPath.documentId()).startAfter(lastId).limit(pageSize).get().await()
            }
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
        val lastId = appState._allStoresRaw.value.lastOrNull()?.id?.takeIf { it.isNotBlank() }
        if (!appState._hasMoreStores.value || appState._isLoadingMore.value || (cursor == null && lastId == null)) return false
        appState._isLoadingMore.value = true
        return try {
            val snap = if (cursor != null) {
                db.collection("stores").orderBy(FieldPath.documentId()).startAfter(cursor).limit(pageSize).get().await()
            } else {
                db.collection("stores").orderBy(FieldPath.documentId()).startAfter(lastId).limit(pageSize).get().await()
            }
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
        val lastId = appState._allPropertiesRaw.value.lastOrNull()?.id?.takeIf { it.isNotBlank() }
        if (!appState._hasMoreProperties.value || appState._isLoadingMore.value || (cursor == null && lastId == null)) return false
        appState._isLoadingMore.value = true
        return try {
            val snap = if (cursor != null) {
                db.collection("properties").orderBy(FieldPath.documentId()).startAfter(cursor).limit(pageSize).get().await()
            } else {
                db.collection("properties").orderBy(FieldPath.documentId()).startAfter(lastId).limit(pageSize).get().await()
            }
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
                .limit(50)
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
                .limit(50)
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
