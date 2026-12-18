package com.serviseyem.sync

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * 🚀 محرك المزامنة التفاضلية ذو الطبقتين (Spark Free-Tier Optimization Engine)
 * الطبقة 1: مستند إصدار خفيف meta/versions (قراءة واحدة صغيرة لكل دورة مع Cooldown لحماية الحصة).
 * الطبقة 2: استعلام تفاضلي بحقل updatedAt بحد أقصى DEFAULT_DELTA_LIMIT = 20 ودمجه في الكاش المحلي.
 */
object FirestoreDeltaSyncManager {

    private const val TAG = "FirestoreDeltaSync"
    private const val PREFS_NAME = "yemen_delta_sync_v1"
    private const val META_COLLECTION = "meta"
    private const val VERSIONS_DOC = "versions"
    const val DEFAULT_DELTA_LIMIT: Long = 20L
    private const val VERSIONS_COOLDOWN_MS: Long = 180_000L // 3 دقائق بين قراءات meta/versions التلقائية
    private const val BASELINE_ZERO_VER_TTL_MS: Long = 20 * 60_000L // 20 دقيقة كفترة تهدئة عند وجود كاش وعدم وجود إصدار بعيد

    private val versionsMutex = Mutex()
    private val cachedRemoteVersions = ConcurrentHashMap<String, Long>()
    @Volatile
    private var lastVersionsFetchMs: Long = 0L

    private val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * خريطة تحويل اسم المجموعة في Firestore إلى مفتاح الإصدار داخل meta/versions
     */
    fun versionKeyForCollection(collection: String): String? = when (collection.trim().lowercase()) {
        "providers" -> "providers"
        "stores" -> "stores"
        "properties" -> "properties"
        "products" -> "products"
        "jobs" -> "jobs"
        "job_listings" -> "job_listings"
        "categories" -> "categories"
        "cities" -> "cities"
        "banners" -> "banners"
        "special_offers", "offers" -> "offers"
        "coupons" -> "coupons"
        "custom_profile_tabs" -> "custom_profile_tabs"
        "color_themes" -> "color_themes"
        "job_seekers" -> "job_seekers"
        "ai_guides" -> "ai_guides"
        "settings" -> "settings"
        else -> null
    }

    /**
     * الطبقة 1: قراءة مستند meta/versions (قراءة واحدة صغيرة مع فترة تهدئة 60 ثانية لتوفير الحصة)
     */
    suspend fun fetchRemoteVersions(
        db: FirebaseFirestore,
        force: Boolean = false
    ): Map<String, Long> = versionsMutex.withLock {
        val now = System.currentTimeMillis()
        if (!force && cachedRemoteVersions.isNotEmpty() && (now - lastVersionsFetchMs) < VERSIONS_COOLDOWN_MS) {
            return cachedRemoteVersions.toMap()
        }
        return try {
            val snap = db.collection(META_COLLECTION).document(VERSIONS_DOC).get().await()
            val result = mutableMapOf<String, Long>()
            snap.data?.forEach { (k, v) ->
                val num = when (v) {
                    is Number -> v.toLong()
                    else -> null
                }
                if (num != null) result[k] = num
            }
            cachedRemoteVersions.clear()
            cachedRemoteVersions.putAll(result)
            lastVersionsFetchMs = System.currentTimeMillis()
            result
        } catch (e: Exception) {
            Log.w(TAG, "Failed to read meta/versions (using local fallback): ${e.message}")
            cachedRemoteVersions.toMap()
        }
    }

    suspend fun isKeyChanged(
        db: FirebaseFirestore,
        context: Context,
        versionKey: String,
        force: Boolean = false
    ): Boolean {
        if (force) return true
        val versions = fetchRemoteVersions(db, force = false)
        val remoteVer = versions[versionKey] ?: 0L
        if (remoteVer <= 0L) return true
        val localVer = prefs(context).getLong("ver_$versionKey", 0L)
        return remoteVer != localVer
    }

    suspend fun markKeySyncedFromRemote(
        db: FirebaseFirestore,
        context: Context,
        versionKey: String
    ) {
        val versions = fetchRemoteVersions(db, force = false)
        val remoteVer = versions[versionKey] ?: 0L
        if (remoteVer > 0L) {
            prefs(context).edit().putLong("ver_$versionKey", remoteVer).apply()
        }
    }

    /**
     * زيادة رقم إصدار الفئة بـ FieldValue.increment(1) عند أي تعديل، إضافة، أو حذف
     */
    suspend fun bumpVersion(db: FirebaseFirestore, versionKey: String) {
        if (versionKey.isBlank()) return
        try {
            db.collection(META_COLLECTION)
                .document(VERSIONS_DOC)
                .set(
                    mapOf(
                        versionKey to FieldValue.increment(1),
                        "updatedAt" to System.currentTimeMillis()
                    ),
                    SetOptions.merge()
                )
                .await()
            val cur = cachedRemoteVersions[versionKey] ?: 0L
            cachedRemoteVersions[versionKey] = cur + 1L
        } catch (e: Exception) {
            Log.w(TAG, "Version bump skipped for $versionKey: ${e.message}")
        }
    }

    fun bumpVersionAsync(db: FirebaseFirestore, versionKey: String) {
        if (versionKey.isBlank()) return
        try {
            db.collection(META_COLLECTION)
                .document(VERSIONS_DOC)
                .set(
                    mapOf(
                        versionKey to FieldValue.increment(1),
                        "updatedAt" to System.currentTimeMillis()
                    ),
                    SetOptions.merge()
                )
            val cur = cachedRemoteVersions[versionKey] ?: 0L
            cachedRemoteVersions[versionKey] = cur + 1L
        } catch (e: Exception) {
            Log.w(TAG, "Async version bump skipped for $versionKey: ${e.message}")
        }
    }

    fun bumpVersionForCollectionAsync(db: FirebaseFirestore, collection: String) {
        versionKeyForCollection(collection)?.let { bumpVersionAsync(db, it) }
    }

    private const val BASELINE_SEED_TIMESTAMP: Long = 1733000000000L // 1 Dec 2026 Baseline

    @Suppress("UNCHECKED_CAST")
    fun <T : Any> getBundledSeedItems(context: Context?, versionKey: String, clazz: Class<T>): List<T> {
        try {
            when (versionKey.lowercase()) {
                "providers" -> {
                    val demo = com.serviseyem.data.helpers.DefaultDemoData.getDemoProviders()
                    if (demo.isNotEmpty() && clazz.isInstance(demo.first())) return demo as List<T>
                }
                "stores" -> {
                    val demo = com.serviseyem.data.helpers.DefaultDemoData.getDemoStores()
                    if (demo.isNotEmpty() && clazz.isInstance(demo.first())) return demo as List<T>
                }
                "properties" -> {
                    val demo = com.serviseyem.data.helpers.DefaultDemoData.getDemoProperties()
                    if (demo.isNotEmpty() && clazz.isInstance(demo.first())) return demo as List<T>
                }
                "products" -> {
                    val demo = com.serviseyem.data.helpers.DefaultDemoData.getDemoProducts()
                    if (demo.isNotEmpty() && clazz.isInstance(demo.first())) return demo as List<T>
                }
            }
        } catch (e: Exception) {
            Log.d(TAG, "Bundled seed data mapping error: ${e.message}")
        }

        if (context != null) {
            try {
                val assetPath = "seed_$versionKey.json"
                val json = context.assets.open(assetPath).bufferedReader().use { it.readText() }
                if (json.isNotBlank()) {
                    val type = Types.newParameterizedType(List::class.java, clazz)
                    val adapter = moshi.adapter<List<T>>(type)
                    val parsed = adapter.fromJson(json)
                    if (!parsed.isNullOrEmpty()) return parsed
                }
            } catch (_: Exception) {
                // Asset not bundled, safe fallback
            }
        }
        return emptyList()
    }

    /**
     * الطبقة 2: مزامنة تفاضلية فائقة التوفير لمجموعة كيانات مع الكاش المحلي
     * - تدعم قاعدة البيانات المسبقة المدمجة (Pre-bundled Seed) لخدمة آلاف المستخدمين الجدد بـ 0 قراءات
     * - تدعم الحزم التجميعية (Catalogs Bundle) لجلب مئات/آلاف السجلات بقراءة واحدة فقط
     * - تدعم الاستعلام التفاضلي بالـ updatedAt بالحد الأقصى للتعديلات
     */
    suspend fun <T : Any> syncCollectionDelta(
        db: FirebaseFirestore,
        context: Context?,
        collection: String,
        versionKey: String,
        clazz: Class<T>,
        idSelector: (T) -> String,
        isDeletedSelector: ((T) -> Boolean)? = null,
        sortComparator: Comparator<T>? = null,
        docParser: (DocumentSnapshot) -> T?,
        force: Boolean = false,
        supportsHardDelete: Boolean = false,
        limit: Long = DEFAULT_DELTA_LIMIT
    ): List<T> = withContext(Dispatchers.IO) {
        val sp = context?.let { prefs(it) }
        var cached = sp?.let { readCachedList(it, "cache_$versionKey", clazz) } ?: emptyList()

        // 0. درع المستخدم الجديد (Zero-Read New User Shield):
        // إذا كان الكاش المحلي فارغاً لأول مرة، يتم شحن البيانات الأولية المدمجة فوراً
        // ليعمل التطبيق بدون أي قراءة من Firestore ولتحديد خط الأساس الزمني
        if (cached.isEmpty() && context != null) {
            val seedItems = getBundledSeedItems(context, versionKey, clazz)
            if (seedItems.isNotEmpty()) {
                cached = seedItems
                sp?.let {
                    writeCachedList(it, "cache_$versionKey", clazz, cached)
                    if (it.getLong("ts_$versionKey", 0L) == 0L) {
                        it.edit().putLong("ts_$versionKey", BASELINE_SEED_TIMESTAMP).apply()
                    }
                }
            }
        }

        val versions = fetchRemoteVersions(db, force = force)
        val remoteVer = versions[versionKey] ?: 0L
        val localVer = sp?.getLong("ver_$versionKey", 0L) ?: 0L
        val lastSyncTime = sp?.getLong("ts_$versionKey", 0L) ?: 0L
        val lastAttemptTime = sp?.getLong("attempt_$versionKey", 0L) ?: 0L
        val now = System.currentTimeMillis()

        // 1. إذا تطابق الإصدار والكاش متوفر: 0 قراءات من المجموعة نهائياً!
        if (!force && remoteVer > 0L && remoteVer == localVer && cached.isNotEmpty()) {
            return@withContext if (sortComparator != null) cached.sortedWith(sortComparator) else cached
        }
        // 1-ب. درع التهدئة عند عدم تهيئة الإصدار عن بُعد (remoteVer == 0L) مع وجود كاش حديث
        if (!force && remoteVer == 0L && cached.isNotEmpty() && lastAttemptTime > 0L && (now - lastAttemptTime) < BASELINE_ZERO_VER_TTL_MS) {
            return@withContext if (sortComparator != null) cached.sortedWith(sortComparator) else cached
        }

        sp?.edit()?.putLong("attempt_$versionKey", now)?.apply()
        var mergedResult: List<T> = cached
        var newestTs: Long = lastSyncTime

        try {
            // 2. فحص الحزمة التجميعية في Firestore (Catalog Bundle - 1 Single Read Document!)
            // توفر 99.9% من القراءات عبر جلب مئات العناصر في قراءة مستند واحدة فقط
            var bundleLoaded = false
            if ((lastSyncTime <= BASELINE_SEED_TIMESTAMP && remoteVer > 0L) || force) {
                try {
                    val bundleSnap = db.collection("catalogs_bundle").document(versionKey).get().await()
                    if (bundleSnap.exists()) {
                        val itemsRaw = bundleSnap.get("items") as? List<*>
                        if (!itemsRaw.isNullOrEmpty()) {
                            val type = Types.newParameterizedType(List::class.java, clazz)
                            val adapter = moshi.adapter<List<T>>(type)
                            val jsonStr = moshi.adapter<Any>(Any::class.java).toJson(itemsRaw)
                            val parsedBundle = adapter.fromJson(jsonStr)
                            if (!parsedBundle.isNullOrEmpty()) {
                                mergedResult = parsedBundle
                                newestTs = extractUpdatedAtMs(bundleSnap)
                                bundleLoaded = true
                                Log.i(TAG, "Loaded $versionKey bundle with ${parsedBundle.size} items in 1 single Firestore read!")
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.d(TAG, "No bundle found for $versionKey: ${e.message}")
                }
            }

            if (!bundleLoaded) {
                if (lastSyncTime > 0L && cached.isNotEmpty()) {
                    // 3. استعلام تفاضلي بالحقل updatedAt (يدعم القيم الرقمية Long وطوابع Timestamp)
                    var deltaDocs = try {
                        db.collection(collection)
                            .whereGreaterThan("updatedAt", lastSyncTime)
                            .orderBy("updatedAt", Query.Direction.ASCENDING)
                            .limit(limit)
                            .get()
                            .await()
                            .documents
                    } catch (_: Exception) {
                        emptyList()
                    }

                    if (deltaDocs.isEmpty()) {
                        val tsDeltaDocs = try {
                            db.collection(collection)
                                .whereGreaterThan("updatedAt", Timestamp(java.util.Date(lastSyncTime)))
                                .orderBy("updatedAt", Query.Direction.ASCENDING)
                                .limit(limit)
                                .get()
                                .await()
                                .documents
                        } catch (_: Exception) {
                            emptyList()
                        }
                        if (tsDeltaDocs.isNotEmpty()) {
                            deltaDocs = tsDeltaDocs
                        }
                    }

                    if (deltaDocs.isNotEmpty()) {
                        val map = LinkedHashMap<String, T>(cached.size + deltaDocs.size)
                        cached.forEach { item ->
                            val id = idSelector(item)
                            if (id.isNotBlank()) map[id] = item
                        }
                        deltaDocs.forEach { doc ->
                            val ts = extractUpdatedAtMs(doc)
                            if (ts > newestTs) newestTs = ts
                            val parsed = docParser(doc)
                            val isDocDeleted = doc.getBoolean("isDeleted") == true || doc.getBoolean("deleted") == true
                            if (parsed != null) {
                                val id = idSelector(parsed).ifBlank { doc.id }
                                if (isDocDeleted && isDeletedSelector == null) {
                                    map.remove(id)
                                } else {
                                    map[id] = parsed
                                }
                            } else if (isDocDeleted) {
                                map.remove(doc.id)
                            }
                        }
                        mergedResult = map.values.toList()
                    } else if (supportsHardDelete || force) {
                        val fullDocs = db.collection(collection)
                            .orderBy(com.google.firebase.firestore.FieldPath.documentId())
                            .limit(limit)
                            .get()
                            .await()
                            .documents
                        newestTs = maxOf(newestTs, now)
                        fullDocs.lastOrNull()?.id?.let { lastId ->
                            sp?.edit()?.putString("last_doc_id_$versionKey", lastId)?.apply()
                        }
                        val parsedList = fullDocs.mapNotNull { doc ->
                            val ts = extractUpdatedAtMs(doc)
                            if (ts > newestTs) newestTs = ts
                            docParser(doc)
                        }.distinctBy { idSelector(it) }
                        mergedResult = parsedList
                    }
                } else {
                    // 4. الجلب المبدئي المحدود بالحد الأقصى (20 مستند)
                    val fullDocs = db.collection(collection)
                        .orderBy(com.google.firebase.firestore.FieldPath.documentId())
                        .limit(limit)
                        .get()
                        .await()
                        .documents
                    newestTs = now
                    fullDocs.lastOrNull()?.id?.let { lastId ->
                        sp?.edit()?.putString("last_doc_id_$versionKey", lastId)?.apply()
                    }
                    val parsedList = fullDocs.mapNotNull { doc ->
                        val ts = extractUpdatedAtMs(doc)
                        if (ts > newestTs) newestTs = ts
                        docParser(doc)
                    }.distinctBy { idSelector(it) }
                    if (parsedList.isNotEmpty() || cached.isEmpty()) {
                        mergedResult = parsedList
                    }
                }
            }

            if (isDeletedSelector != null) {
                mergedResult = mergedResult.filterNot(isDeletedSelector)
            }
            if (sortComparator != null) {
                mergedResult = mergedResult.sortedWith(sortComparator)
            }

            sp?.let {
                writeCachedList(it, "cache_$versionKey", clazz, mergedResult)
                it.edit().apply {
                    if (remoteVer > 0L) putLong("ver_$versionKey", remoteVer)
                    putLong("ts_$versionKey", if (newestTs > 0L) newestTs else now)
                }.apply()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Delta sync fallback to cache for $collection: ${e.message}")
            if (cached.isNotEmpty()) {
                mergedResult = if (sortComparator != null) cached.sortedWith(sortComparator) else cached
            }
        }

        return@withContext mergedResult
    }

    /**
     * نشر حزمة تجميعية مضغوطة لمجموعة كاملة في مستند واحد لتوفير 99.9% من قراءات المستخدمين
     */
    suspend fun <T : Any> publishCatalogBundle(
        db: FirebaseFirestore,
        versionKey: String,
        items: List<T>
    ) = withContext(Dispatchers.IO) {
        if (versionKey.isBlank() || items.isEmpty()) return@withContext
        try {
            val type = Types.newParameterizedType(List::class.java, items.first().javaClass)
            val adapter = moshi.adapter<List<T>>(type)
            val jsonStr = adapter.toJson(items)
            val listParsed = moshi.adapter<List<*>>(List::class.java).fromJson(jsonStr) ?: emptyList<Any>()

            db.collection("catalogs_bundle")
                .document(versionKey)
                .set(
                    mapOf(
                        "items" to listParsed,
                        "count" to items.size,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                )
                .await()
            bumpVersion(db, versionKey)
            Log.i(TAG, "Published catalog bundle for $versionKey with ${items.size} items")
        } catch (e: Exception) {
            Log.w(TAG, "Failed to publish bundle for $versionKey: ${e.message}")
        }
    }

    /**
     * مزامنة تفاضلية لمجموعات الخرائط المرنة مثل job_seekers
     */
    suspend fun syncMapCollectionDelta(
        db: FirebaseFirestore,
        context: Context?,
        collection: String,
        versionKey: String,
        force: Boolean = false,
        limit: Long = DEFAULT_DELTA_LIMIT
    ): List<Map<String, Any>> = withContext(Dispatchers.IO) {
        val sp = context?.let { prefs(it) }
        val versions = fetchRemoteVersions(db, force = force)
        val remoteVer = versions[versionKey] ?: 0L
        val localVer = sp?.getLong("ver_$versionKey", 0L) ?: 0L
        val lastSyncTime = sp?.getLong("ts_$versionKey", 0L) ?: 0L
        val lastAttemptTime = sp?.getLong("attempt_$versionKey", 0L) ?: 0L
        val now = System.currentTimeMillis()

        val cached = sp?.let { readCachedMapList(it, "cache_$versionKey") } ?: emptyList()
        if (!force && remoteVer > 0L && remoteVer == localVer && cached.isNotEmpty()) {
            return@withContext cached
        }
        if (!force && remoteVer == 0L && cached.isNotEmpty() && lastAttemptTime > 0L && (now - lastAttemptTime) < BASELINE_ZERO_VER_TTL_MS) {
            return@withContext cached
        }

        sp?.edit()?.putLong("attempt_$versionKey", now)?.apply()
        var merged = cached
        var newestTs = lastSyncTime
        try {
            val docs = if (lastSyncTime > 0L && cached.isNotEmpty()) {
                try {
                    db.collection(collection)
                        .whereGreaterThan("updatedAt", lastSyncTime)
                        .orderBy("updatedAt", Query.Direction.ASCENDING)
                        .limit(limit)
                        .get()
                        .await()
                        .documents
                } catch (_: Exception) {
                    db.collection(collection).limit(limit).get().await().documents
                }
            } else {
                db.collection(collection).limit(limit).get().await().documents
            }

            if (lastSyncTime > 0L && cached.isNotEmpty() && docs.isNotEmpty()) {
                val map = LinkedHashMap<String, Map<String, Any>>()
                cached.forEach { item ->
                    val id = item["id"]?.toString().orEmpty()
                    if (id.isNotBlank()) map[id] = item
                }
                docs.forEach { doc ->
                    val ts = extractUpdatedAtMs(doc)
                    if (ts > newestTs) newestTs = ts
                    val isDel = doc.getBoolean("isDeleted") == true || doc.getBoolean("deleted") == true
                    if (isDel) {
                        map.remove(doc.id)
                    } else {
                        val sanitized = sanitizeMap(doc.data)
                        sanitized["id"] = doc.id
                        map[doc.id] = sanitized
                    }
                }
                merged = map.values.toList()
            } else if (docs.isNotEmpty() || lastSyncTime == 0L) {
                newestTs = maxOf(newestTs, now)
                merged = docs.mapNotNull { doc ->
                    val ts = extractUpdatedAtMs(doc)
                    if (ts > newestTs) newestTs = ts
                    if (doc.getBoolean("isDeleted") == true || doc.getBoolean("deleted") == true) return@mapNotNull null
                    val sanitized = sanitizeMap(doc.data)
                    sanitized["id"] = doc.id
                    sanitized
                }
            }

            sp?.let {
                writeCachedMapList(it, "cache_$versionKey", merged)
                it.edit().apply {
                    if (remoteVer > 0L) putLong("ver_$versionKey", remoteVer)
                    putLong("ts_$versionKey", if (newestTs > 0L) newestTs else now)
                }.apply()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Map delta sync error for $collection: ${e.message}")
        }
        return@withContext merged
    }

    /**
     * مزامنة مستند إعدادات واحد مع الكاش المحلي المرتبط برقم الإصدار في meta/versions
     */
    suspend fun syncDocumentDelta(
        db: FirebaseFirestore,
        context: Context?,
        collection: String,
        docId: String,
        versionKey: String,
        force: Boolean = false
    ): Map<String, Any>? = withContext(Dispatchers.IO) {
        val sp = context?.let { prefs(it) }
        val cacheKey = "doc_${collection}_$docId"
        val verPrefKey = "ver_${versionKey}_$docId"
        val attemptPrefKey = "attempt_${versionKey}_$docId"

        val versions = fetchRemoteVersions(db, force = force)
        val remoteVer = versions[versionKey] ?: 0L
        val localVer = sp?.getLong(verPrefKey, 0L) ?: 0L
        val lastAttemptTime = sp?.getLong(attemptPrefKey, 0L) ?: 0L
        val now = System.currentTimeMillis()
        val cached = sp?.let { readCachedMap(it, cacheKey) }

        if (!force && remoteVer > 0L && remoteVer == localVer && cached != null) {
            return@withContext cached
        }
        if (!force && remoteVer == 0L && cached != null && lastAttemptTime > 0L && (now - lastAttemptTime) < BASELINE_ZERO_VER_TTL_MS) {
            return@withContext cached
        }

        sp?.edit()?.putLong(attemptPrefKey, now)?.apply()
        return@withContext try {
            val snap = db.collection(collection).document(docId).get().await()
            if (snap.exists()) {
                val sanitized = sanitizeMap(snap.data)
                sp?.let {
                    writeCachedMap(it, cacheKey, sanitized)
                    if (remoteVer > 0L) {
                        it.edit().putLong(verPrefKey, remoteVer).apply()
                    }
                }
                sanitized
            } else {
                cached
            }
        } catch (e: Exception) {
            Log.w(TAG, "Document delta sync fallback for $collection/$docId: ${e.message}")
            cached
        }
    }

    fun getCachedListDirect(context: Context?, versionKey: String): Boolean {
        val sp = context?.let { prefs(it) } ?: return false
        return !sp.getString("cache_$versionKey", null).isNullOrBlank()
    }

    fun clearAll(context: Context) {
        prefs(context).edit().clear().apply()
        cachedRemoteVersions.clear()
        lastVersionsFetchMs = 0L
    }

    private fun extractUpdatedAtMs(doc: DocumentSnapshot): Long {
        val raw = doc.get("updatedAt")
        return when (raw) {
            is Number -> raw.toLong()
            is Timestamp -> raw.toDate().time
            else -> doc.getLong("createdAt") ?: 0L
        }
    }

    private fun sanitizeMap(raw: Map<String, Any?>?): MutableMap<String, Any> {
        val out = LinkedHashMap<String, Any>()
        raw?.forEach { (k, v) ->
            val clean = sanitizeValue(v)
            if (clean != null) out[k] = clean
        }
        return out
    }

    private fun sanitizeValue(v: Any?): Any? = when (v) {
        null -> null
        is Timestamp -> v.toDate().time
        is Map<*, *> -> {
            val m = LinkedHashMap<String, Any>()
            v.forEach { (mk, mv) ->
                val cleanVal = sanitizeValue(mv)
                if (mk != null && cleanVal != null) m[mk.toString()] = cleanVal
            }
            m
        }
        is List<*> -> v.mapNotNull { sanitizeValue(it) }
        else -> v
    }

    private fun <T> readCachedList(sp: SharedPreferences, key: String, clazz: Class<T>): List<T> {
        val json = sp.getString(key, null) ?: return emptyList()
        return try {
            val type = Types.newParameterizedType(List::class.java, clazz)
            val adapter = moshi.adapter<List<T>>(type)
            adapter.fromJson(json) ?: emptyList()
        } catch (e: Exception) {
            Log.w(TAG, "Failed to parse cached list $key: ${e.message}")
            emptyList()
        }
    }

    private fun <T> writeCachedList(sp: SharedPreferences, key: String, clazz: Class<T>, items: List<T>) {
        try {
            val type = Types.newParameterizedType(List::class.java, clazz)
            val adapter = moshi.adapter<List<T>>(type)
            sp.edit().putString(key, adapter.toJson(items)).apply()
        } catch (e: Exception) {
            Log.w(TAG, "Failed to save cached list $key: ${e.message}")
        }
    }

    private fun readCachedMapList(sp: SharedPreferences, key: String): List<Map<String, Any>> {
        val json = sp.getString(key, null) ?: return emptyList()
        return try {
            val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
            val listType = Types.newParameterizedType(List::class.java, mapType)
            val adapter = moshi.adapter<List<Map<String, Any>>>(listType)
            adapter.fromJson(json) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun writeCachedMapList(sp: SharedPreferences, key: String, items: List<Map<String, Any>>) {
        try {
            val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
            val listType = Types.newParameterizedType(List::class.java, mapType)
            val adapter = moshi.adapter<List<Map<String, Any>>>(listType)
            sp.edit().putString(key, adapter.toJson(items)).apply()
        } catch (e: Exception) {
            Log.w(TAG, "Failed caching map list for $key: ${e.message}")
        }
    }

    private fun readCachedMap(sp: SharedPreferences, key: String): Map<String, Any>? {
        val json = sp.getString(key, null) ?: return null
        return try {
            val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
            val adapter = moshi.adapter<Map<String, Any>>(mapType)
            adapter.fromJson(json)
        } catch (_: Exception) {
            null
        }
    }

    private fun writeCachedMap(sp: SharedPreferences, key: String, item: Map<String, Any>) {
        try {
            val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
            val adapter = moshi.adapter<Map<String, Any>>(mapType)
            sp.edit().putString(key, adapter.toJson(item)).apply()
        } catch (e: Exception) {
            Log.w(TAG, "Failed caching map for $key: ${e.message}")
        }
    }
}
