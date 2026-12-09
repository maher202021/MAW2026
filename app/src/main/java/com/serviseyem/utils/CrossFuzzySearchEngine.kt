package com.serviseyem.utils

import android.content.Context
import com.serviseyem.data.PropertyEntity
import com.serviseyem.data.ProviderEntity
import com.serviseyem.data.StoreEntity
import com.serviseyem.ui.screens.map.utils.CityAliases
import com.serviseyem.ui.screens.map.utils.OfflineMapManager
import com.serviseyem.ui.screens.map.utils.StreetOrLandmark
import com.serviseyem.ui.screens.map.utils.YemeniNavigationHub
import com.serviseyem.ui.screens.map.visualaddress.LandmarkRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.util.*
import kotlin.math.*

/**
 * 🔍 CrossFuzzySearchEngine
 * محرك البحث الذكي الهجين والشامل (Universal Search Engine):
 * 1. المعالم اليمنية من yemen_landmarks.json + LandmarkRepository + إضافات المجتمع (مساجد، مدارس، صرافات، مستشفيات، جولات، جامعات)
 * 2. المتاجر والخدمات والمراكز من التطبيق
 * 3. الشوارع والأحياء مع خوارزمية Levenshtein المحسّنة والسريعة للتسامح مع الأخطاء الإملائية
 * 4. دعم لهجات اليمن (صنعاني، عدني، حضرمي، تعزي) والمترادفات المحلية
 * 5. حساب مسافة Haversine من موقع GPS الحالي للمستخدم والترتيب الذكي حسب القرب الجغرافي
 */
object CrossFuzzySearchEngine {

    data class SearchResult(
        val id: String,
        val title: String,
        val subtitle: String,
        val type: SearchType,
        val latitude: Double,
        val longitude: Double,
        val originalItem: Any? = null,
        val score: Int = 0,
        val distanceKm: Double? = null
    )

    enum class SearchType {
        CITY, AREA, STREET, PROVIDER, STORE, PROPERTY, PERSON, LANDMARK
    }

    @Volatile
    private var cachedLandmarks: List<StreetOrLandmark>? = null

    fun invalidateCache() {
        cachedLandmarks = null
    }

    /**
     * تحميل معالم اليمن وفهرستها من أصول التطبيق + المستودع الدائم + مساهمات المستخدمين
     */
    fun getOrLoadLandmarks(context: Context? = null): List<StreetOrLandmark> {
        cachedLandmarks?.let { return it }
        val list = mutableListOf<StreetOrLandmark>()

        if (context != null) {
            try {
                val jsonStr = context.assets.open("yemen_landmarks.json").bufferedReader().use { it.readText() }
                val jsonArray = JSONArray(jsonStr)
                for (i in 0 until jsonArray.length()) {
                    val obj = jsonArray.getJSONObject(i)
                    list.add(
                        StreetOrLandmark(
                            name = obj.getString("name"),
                            type = obj.optString("type", "معلم شهير"),
                            city = obj.optString("city", "اليمن"),
                            area = obj.optString("area", ""),
                            lat = obj.getDouble("lat"),
                            lng = obj.getDouble("lng")
                        )
                    )
                }
            } catch (_: Exception) {
                // Fallback to in-memory popular streets
            }

            try {
                OsmContributionManager.getPendingLandmarks(context).forEach { node ->
                    val typeAr = when (node.category) {
                        "mosque" -> "مسجد"
                        "house" -> "منزل / مبنى"
                        "shop" -> "متجر / محل"
                        "wedding_hall" -> "صالة أفراح"
                        "post_office" -> "مكتب بريد"
                        "police" -> "قسم شرطة"
                        "school" -> "مدرسة"
                        "market" -> "سوق شعبي"
                        "water_well" -> "بئر مياه"
                        "fuel" -> "محطة وقود"
                        "workshop" -> "ورشة"
                        else -> "معلم مجتمعي"
                    }
                    val areaDesc = listOfNotNull(
                        node.ownerName.takeIf { it.isNotBlank() }?.let { "المالك: $it" },
                        node.notes.takeIf { it.isNotBlank() }
                    ).joinToString(" • ").ifBlank { "مضاف من المجتمع" }
                    list.add(
                        StreetOrLandmark(
                            name = node.name,
                            type = typeAr,
                            city = node.city.ifBlank { "اليمن" },
                            area = areaDesc,
                            lat = node.latitude,
                            lng = node.longitude
                        )
                    )
                }
            } catch (_: Exception) {
            }
        }

        // دمج معالم LandmarkRepository (جولات، مساجد، أسواق، جامعات، مستشفيات)
        LandmarkRepository.getAllLandmarks().forEach { lm ->
            list.add(
                StreetOrLandmark(
                    name = lm.name,
                    type = lm.category.labelArabic,
                    city = lm.cityId,
                    area = lm.aliases.joinToString(" / "),
                    lat = lm.latitude,
                    lng = lm.longitude
                )
            )
        }

        list.addAll(YemeniNavigationHub.POPULAR_STREETS_LANDMARKS)
        val distinctList = list.distinctBy { normalizeText(it.name) + "_" + String.format(Locale.US, "%.3f_%.3f", it.lat, it.lng) }
        cachedLandmarks = distinctList
        return distinctList
    }

    /**
     * حساب مسافة الدائرة العظمى (Haversine Formula) بدقة الكيلومتر
     */
    fun computeHaversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        if (lat1 == 0.0 || lon1 == 0.0 || lat2 == 0.0 || lon2 == 0.0) return Double.MAX_VALUE
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return r * c
    }

    private fun formatDistance(distKm: Double): String {
        return if (distKm < 1.0) {
            "${(distKm * 1000).toInt()} م"
        } else {
            String.format(Locale.US, "%.1f كم", distKm)
        }
    }

    suspend fun searchEverythingAsync(
        query: String,
        providers: List<ProviderEntity>,
        stores: List<StoreEntity>,
        properties: List<PropertyEntity>,
        userLat: Double = 0.0,
        userLng: Double = 0.0,
        context: Context? = null
    ): List<SearchResult> = withContext(Dispatchers.Default) {
        searchEverything(query, providers, stores, properties, userLat, userLng, context)
    }

    /**
     * تنفيذ البحث الذكي الشامل searchEverything
     */
    fun searchEverything(
        query: String,
        providers: List<ProviderEntity>,
        stores: List<StoreEntity>,
        properties: List<PropertyEntity>,
        userLat: Double = 0.0,
        userLng: Double = 0.0,
        context: Context? = null
    ): List<SearchResult> {
        val rawQuery = query.trim()
        if (rawQuery.isEmpty()) return emptyList()

        val cleanQuery = normalizeText(rawQuery)
        val dialectVariants = DialectSynonyms.expand(rawQuery).map { normalizeText(it) }.filter { it.isNotBlank() }
        val results = mutableListOf<SearchResult>()
        val hasGps = userLat != 0.0 && userLng != 0.0

        // 1. البحث في المدن والمحافظات الرئيسية (أولوية جغرافية)
        OfflineMapManager.MAJOR_YEMENI_CITIES.forEach { city ->
            val scoreAr = calculateMatchScore(cleanQuery, normalizeText(city.nameAr))
            if (scoreAr > 25) {
                val dist = if (hasGps) computeHaversineKm(userLat, userLng, city.latitude, city.longitude) else null
                val distText = dist?.let { " • يبعد ${formatDistance(it)}" } ?: ""
                results.add(
                    SearchResult(
                        id = "city_${city.nameAr}",
                        title = city.nameAr,
                        subtitle = "محافظة / عاصمة يمنية 🇾🇪$distText",
                        type = SearchType.CITY,
                        latitude = city.latitude,
                        longitude = city.longitude,
                        originalItem = city,
                        score = scoreAr + 30,
                        distanceKm = dist
                    )
                )
            }
        }

        // 2. البحث في المديريات والمناطق والأحياء بإحداثياتها الحقيقية
        val areaStrippedQuery = cleanQuery
            .removePrefix("منطقه ")
            .removePrefix("حي ")
            .removePrefix("مديريه ")
            .trim()
            .ifBlank { cleanQuery }
        CityAliases.ALIASES.forEach { (cityName, aliases) ->
            aliases.forEach { alias ->
                val normAlias = normalizeText(alias)
                val score = maxOf(
                    calculateMatchScore(cleanQuery, normAlias),
                    calculateMatchScore(areaStrippedQuery, normAlias)
                )
                if (score > 35 && normAlias != normalizeText(cityName)) {
                    val districtCoords = CityAliases.DISTRICT_COORDINATES[alias]
                    val matchingCity = OfflineMapManager.MAJOR_YEMENI_CITIES.find { it.nameAr == cityName }
                    val lat = districtCoords?.first ?: matchingCity?.latitude ?: 15.3694
                    val lng = districtCoords?.second ?: matchingCity?.longitude ?: 44.1910
                    val dist = if (hasGps) computeHaversineKm(userLat, userLng, lat, lng) else null
                    val distText = dist?.let { " • يبعد ${formatDistance(it)}" } ?: ""
                    results.add(
                        SearchResult(
                            id = "area_${cityName}_$alias",
                            title = alias,
                            subtitle = "منطقة / حي في $cityName 📍$distText",
                            type = SearchType.AREA,
                            latitude = lat,
                            longitude = lng,
                            originalItem = StreetOrLandmark(
                                name = alias,
                                type = "منطقة / حي",
                                city = cityName,
                                area = cityName,
                                lat = lat,
                                lng = lng
                            ),
                            score = score + 28,
                            distanceKm = dist
                        )
                    )
                }
            }
        }

        // 3. البحث في المعالم اليمنية (مساجد، مدارس، صرافات، مكاتب بريد، أقسام شرطة، صالات، أسواق، جولات، شوارع، منازل)
        val allLandmarks = getOrLoadLandmarks(context)
        allLandmarks.forEach { landmark ->
            val rawTarget = "${landmark.name} ${landmark.area} ${landmark.city} ${landmark.type}"
            val combinedTarget = normalizeText(rawTarget)
            val isDialectMatch = dialectVariants.any { variant -> variant.length >= 2 && combinedTarget.contains(variant) }
            val scoreName = fuzzyTokenMatchScore(rawQuery, landmark.name)
            val scoreCombined = fuzzyTokenMatchScore(rawQuery, rawTarget)
            val nameBonus = if (scoreName >= 80) 35 else if (scoreName >= 60) 20 else 0

            val effectiveScore = maxOf(
                scoreName + nameBonus,
                scoreCombined,
                if (isDialectMatch && scoreCombined >= 50) scoreCombined + 15 else 0
            )

            if (effectiveScore >= 50) {
                val dist = if (hasGps) computeHaversineKm(userLat, userLng, landmark.lat, landmark.lng) else null
                val distText = dist?.let { " • يبعد ${formatDistance(it)}" } ?: ""
                val typeIcon = when {
                    landmark.type.contains("صراف") || landmark.type.contains("بنك") || landmark.name.contains("كريمي", true) || landmark.name.contains("صراف") -> "💱"
                    landmark.type.contains("بريد") || landmark.name.contains("بريد") -> "📮"
                    landmark.type.contains("شرط") || landmark.name.contains("شرطة") || landmark.name.contains("مخفر") -> "🚔"
                    landmark.type.contains("جامعة") || landmark.name.contains("جامعة") || landmark.name.contains("كلية") -> "🎓"
                    landmark.type.contains("مسجد") || (landmark.type.contains("جامع") && !landmark.type.contains("جامعة")) || (landmark.name.contains("جامع") && !landmark.name.contains("جامعة")) || landmark.name.contains("مسجد") -> "🕌"
                    landmark.type.contains("مستشفى") || landmark.name.contains("مستشفى") || landmark.name.contains("طبي") -> "🏥"
                    landmark.type.contains("مدرسة") || landmark.name.contains("مدرسة") -> "🎓"
                    landmark.type.contains("جولة") || landmark.type.contains("دوار") || landmark.name.contains("جولة") -> "🔄"
                    landmark.type.contains("شارع") || landmark.name.contains("شارع") || landmark.name.contains("خط") -> "🛣️"
                    landmark.type.contains("مطعم") || landmark.name.contains("مطعم") || landmark.name.contains("كافيه") -> "🍽️"
                    landmark.type.contains("سوق") || landmark.type.contains("متجر") || landmark.type.contains("محل") || landmark.name.contains("سوق") || landmark.name.contains("متجر") -> "🛍️"
                    landmark.type.contains("صالة") || landmark.name.contains("صالة") || landmark.name.contains("قاعة") || landmark.name.contains("افراح") -> "🎊"
                    landmark.type.contains("منزل") || landmark.type.contains("بيت") || landmark.type.contains("مبنى") || landmark.area.contains("المالك:") -> "🏠"
                    landmark.type.contains("وقود") -> "⛽"
                    else -> "🏛️"
                }

                results.add(
                    SearchResult(
                        id = "landmark_${landmark.name}_${landmark.lat}",
                        title = landmark.name,
                        subtitle = "$typeIcon ${landmark.type} - ${landmark.area} (${landmark.city})$distText",
                        type = SearchType.LANDMARK,
                        latitude = landmark.lat,
                        longitude = landmark.lng,
                        originalItem = landmark,
                        score = effectiveScore + 20,
                        distanceKm = dist
                    )
                )
            }
        }

        // 3.5. البحث الفوري في قاعدة الأماكن الأوفلاين SQLite (مساجد، مدارس، جولات، أحياء، مناطق اليمن)
        if (context != null && rawQuery.length >= 2) {
            try {
                OfflinePlacesDb.search(context, rawQuery, userLat, userLng, limit = 25).forEach { dbItem ->
                    val dist = if (hasGps) computeHaversineKm(userLat, userLng, dbItem.latitude, dbItem.longitude) else null
                    val distText = dist?.let { " • يبعد ${formatDistance(it)}" } ?: ""
                    val sType = when {
                        dbItem.displayName.contains("مدينة") || dbItem.displayName.contains("بلدة") -> SearchType.CITY
                        dbItem.displayName.contains("حي") || dbItem.displayName.contains("منطقة") -> SearchType.AREA
                        dbItem.displayName.contains("شارع") -> SearchType.STREET
                        else -> SearchType.LANDMARK
                    }
                    val fScore = fuzzyTokenMatchScore(rawQuery, dbItem.shortName).coerceAtLeast(68)
                    val lmObj = StreetOrLandmark(
                        name = dbItem.shortName,
                        type = dbItem.displayName,
                        city = "اليمن",
                        area = dbItem.displayName,
                        lat = dbItem.latitude,
                        lng = dbItem.longitude
                    )
                    results.add(
                        SearchResult(
                            id = "db_${dbItem.shortName}_${dbItem.latitude}",
                            title = dbItem.shortName,
                            subtitle = "${dbItem.icon} ${dbItem.displayName}$distText",
                            type = sType,
                            latitude = dbItem.latitude,
                            longitude = dbItem.longitude,
                            originalItem = lmObj,
                            score = fScore + 25,
                            distanceKm = dist
                        )
                    )
                }
            } catch (_: Exception) {
            }
        }

        // 4. البحث عن الفنيين ومزودي الخدمات (الأشخاص)
        providers.forEach { p ->
            val providerRaw = "${p.name} ${p.profession} ${p.specialization} ${p.customCategoryName} ${p.area} ${p.localNeighborhood}"
            val providerTarget = normalizeText(providerRaw)
            val isDialectMatch = dialectVariants.any { variant -> variant.length >= 2 && providerTarget.contains(variant) }
            val scoreName = fuzzyTokenMatchScore(rawQuery, p.name)
            val scoreProf = fuzzyTokenMatchScore(rawQuery, providerRaw)
            val maxScore = maxOf(scoreName, scoreProf, if (isDialectMatch) 72 else 0)

            if (maxScore >= 52) {
                val dist = if (hasGps) computeHaversineKm(userLat, userLng, p.latitude, p.longitude) else null
                val distText = dist?.let { " • يبعد ${formatDistance(it)}" } ?: ""
                results.add(
                    SearchResult(
                        id = p.id,
                        title = p.name,
                        subtitle = "👤 ${p.profession} - ${p.area}$distText",
                        type = SearchType.PERSON,
                        latitude = p.latitude,
                        longitude = p.longitude,
                        originalItem = p,
                        score = maxScore + 20,
                        distanceKm = dist
                    )
                )
            }
        }

        // 5. البحث في المتاجر والمراكز الطبية والمطاعم
        stores.forEach { s ->
            val storeRaw = "${s.name} ${s.categoryId} ${s.description} ${s.localNeighborhood} ${s.sectionId}"
            val storeTarget = normalizeText(storeRaw)
            val isDialectMatch = dialectVariants.any { variant -> variant.length >= 2 && storeTarget.contains(variant) }
            val scoreName = fuzzyTokenMatchScore(rawQuery, s.name)
            val scoreCat = fuzzyTokenMatchScore(rawQuery, storeRaw)
            val maxScore = maxOf(scoreName, scoreCat, if (isDialectMatch) 72 else 0)

            if (maxScore >= 52) {
                val dist = if (hasGps) computeHaversineKm(userLat, userLng, s.latitude, s.longitude) else null
                val distText = dist?.let { " • يبعد ${formatDistance(it)}" } ?: ""
                val category = when {
                    s.sectionId.contains("medical") -> "🏥 مركز طبي"
                    s.sectionId.contains("restaurant") -> "🍔 مطعم/بوفيه"
                    else -> "🏪 متجر"
                }
                results.add(
                    SearchResult(
                        id = s.id,
                        title = s.name,
                        subtitle = "$category - ${s.localNeighborhood}$distText",
                        type = SearchType.STORE,
                        latitude = s.latitude,
                        longitude = s.longitude,
                        originalItem = s,
                        score = maxScore,
                        distanceKm = dist
                    )
                )
            }
        }

        // 6. البحث في العقارات والمنازل وأسماء المالكين
        properties.forEach { pr ->
            val propRaw = "${pr.title} ${pr.ownerName} ${pr.localNeighborhood} ${pr.propertyType} ${pr.description}"
            val propTarget = normalizeText(propRaw)
            val isDialectMatch = dialectVariants.any { variant -> variant.length >= 2 && propTarget.contains(variant) }
            val scoreOwner = if (pr.ownerName.isNotBlank()) fuzzyTokenMatchScore(rawQuery, pr.ownerName) else 0
            val scoreTitle = fuzzyTokenMatchScore(rawQuery, pr.title)
            val scoreCombined = fuzzyTokenMatchScore(rawQuery, propRaw)
            val maxScore = maxOf(scoreOwner, scoreTitle, scoreCombined, if (isDialectMatch) 70 else 0)

            if (maxScore >= 52) {
                val dist = if (hasGps) computeHaversineKm(userLat, userLng, pr.latitude, pr.longitude) else null
                val distText = dist?.let { " • يبعد ${formatDistance(it)}" } ?: ""
                val ownerPart = if (pr.ownerName.isNotBlank()) " • المالك: ${pr.ownerName}" else ""
                val displayTitle = if (scoreOwner > scoreTitle && pr.ownerName.isNotBlank()) {
                    "${pr.title} (${pr.ownerName})"
                } else {
                    pr.title
                }
                results.add(
                    SearchResult(
                        id = pr.id,
                        title = displayTitle,
                        subtitle = "🏠 ${pr.localNeighborhood}$ownerPart$distText",
                        type = SearchType.PROPERTY,
                        latitude = pr.latitude,
                        longitude = pr.longitude,
                        originalItem = pr,
                        score = maxScore + if (scoreOwner >= 70) 15 else 0,
                        distanceKm = dist
                    )
                )
            }
        }

        // 7. البحث في العناوين والمنازل المحفوظة محلياً وأسماء أصحابها
        if (context != null) {
            try {
                LandmarkAddressStore(context).all().forEach { addr ->
                    val rawAddr = "${addr.label} ${addr.landmarkName} ${addr.notes}"
                    val score = fuzzyTokenMatchScore(rawQuery, rawAddr)
                    if (score >= 54) {
                        val dist = if (hasGps) computeHaversineKm(userLat, userLng, addr.pointLat, addr.pointLng) else null
                        val distText = dist?.let { " • يبعد ${formatDistance(it)}" } ?: ""
                        results.add(
                            SearchResult(
                                id = "saved_addr_${addr.id}",
                                title = addr.label,
                                subtitle = "🏠 ${addr.describe()}$distText",
                                type = SearchType.PROPERTY,
                                latitude = addr.pointLat,
                                longitude = addr.pointLng,
                                originalItem = StreetOrLandmark(
                                    name = addr.label,
                                    type = "منزل / عنوان محفوظ",
                                    city = "محفوظ",
                                    area = addr.describe(),
                                    lat = addr.pointLat,
                                    lng = addr.pointLng
                                ),
                                score = score + 15,
                                distanceKm = dist
                            )
                        )
                    }
                }
            } catch (_: Exception) {
            }
        }

        val distinct = results.distinctBy {
            "${normalizeText(it.title)}_${it.type.name}_${String.format(Locale.US, "%.3f_%.3f", it.latitude, it.longitude)}"
        }

        val hasYemenGps = hasGps && userLat in 11.5..19.5 && userLng in 41.5..54.5
        return distinct.sortedWith(
            compareByDescending<SearchResult> { it.score }
                .thenBy {
                    if (hasYemenGps && it.distanceKm != null && it.distanceKm < 80.0) it.distanceKm else Double.MAX_VALUE
                }
        ).take(40)
    }

    fun search(
        query: String,
        providers: List<ProviderEntity>,
        stores: List<StoreEntity>,
        properties: List<PropertyEntity>
    ): List<SearchResult> {
        return searchEverything(
            query = query,
            providers = providers,
            stores = stores,
            properties = properties
        )
    }

    private fun normalizeText(text: String): String {
        if (text.isBlank()) return ""
        val sb = StringBuilder(text.length)
        var prevSpace = false
        for (raw in text.trim().lowercase(Locale.getDefault())) {
            if (raw in '\u064B'..'\u065F' || raw == '\u0640') continue
            val ch = when (raw) {
                'أ', 'إ', 'آ', 'ٱ' -> 'ا'
                'ة' -> 'ه'
                'ى' -> 'ي'
                'ؤ' -> 'و'
                'ئ' -> 'ي'
                else -> raw
            }
            if (ch.isWhitespace()) {
                if (!prevSpace) {
                    sb.append(' ')
                    prevSpace = true
                }
            } else {
                sb.append(ch)
                prevSpace = false
            }
        }
        return sb.toString().trim()
    }

    private fun calculateMatchScore(query: String, target: String): Int {
        if (query.isEmpty() || target.isEmpty()) return 0
        if (target == query) return 100
        if (target.startsWith(query)) return 92
        if (target.contains(query)) return 78
        return fuzzyTokenMatchScore(query, target)
    }

    private fun normalizeConfusable(text: String): String {
        if (text.isBlank()) return ""
        val base = ArabicNormalizer.normalizeSquashed(text)
        val sb = StringBuilder(base.length)
        var prev = '\u0000'
        for (ch in base) {
            val mapped = when (ch) {
                'ط' -> 'ت'
                'ض' -> 'د'
                'ص' -> 'س'
                'ذ', 'ظ' -> 'ز'
                'غ' -> 'ق'
                else -> ch
            }
            if (mapped != prev) {
                sb.append(mapped)
                prev = mapped
            }
        }
        return sb.toString()
    }

    private fun isOrderedSubsequence(query: String, target: String): Boolean {
        if (query.length < 4 || target.length < query.length) return false
        var qi = 0
        for (ch in target) {
            if (ch == query[qi]) {
                qi++
                if (qi == query.length) return true
            }
        }
        return false
    }

    /**
     * مطابقة ذكية متسامحة مع الأخطاء الإملائية (حرف إلى 3 حروف + تشابه الحروف العربية) وتدعم الإكمال التلقائي من 5 أحرف فأكثر
     */
    fun fuzzyTokenMatchScore(rawQuery: String, rawTarget: String): Int {
        val q = normalizeText(rawQuery)
        val t = normalizeText(rawTarget)
        if (q.isEmpty() || t.isEmpty()) return 0
        if (t == q) return 100
        if (t.startsWith(q)) return 94
        if (t.contains(q)) return 84

        val qSq = ArabicNormalizer.normalizeSquashed(q)
        val tSq = ArabicNormalizer.normalizeSquashed(t)
        if (tSq == qSq) return 94
        if (tSq.startsWith(qSq)) return 88
        if (qSq.length >= 3 && tSq.contains(qSq)) return 78

        val qConf = normalizeConfusable(q)
        val tConf = normalizeConfusable(t)
        if (qConf.length >= 3) {
            if (tConf == qConf) return 91
            if (tConf.startsWith(qConf)) return 86
            if (tConf.contains(qConf)) return 79
            if (qConf.length >= 5 && isOrderedSubsequence(qConf, tConf)) return 74
        }

        val qTokens = ArabicNormalizer.normalizeLoose(rawQuery)
            .split(' ', '-', '•', '/', '_', ',')
            .map { it.trim().let { tk -> if (tk.startsWith("ال") && tk.length > 4) tk.drop(2) else tk } }
            .filter { it.length >= 2 }
        if (qTokens.isEmpty()) return 0

        val tTokens = ArabicNormalizer.normalizeLoose(rawTarget)
            .split(' ', '-', '•', '/', '_', ',')
            .map { it.trim().let { tk -> if (tk.startsWith("ال") && tk.length > 4) tk.drop(2) else tk } }
            .filter { it.length >= 2 }
        if (tTokens.isEmpty()) return 0

        val tokenScores = IntArray(qTokens.size)
        for (idx in qTokens.indices) {
            val qt = qTokens[idx]
            val qtSq = ArabicNormalizer.normalizeSquashed(qt)
            val qtConf = normalizeConfusable(qt)
            var best = 0
            for (tt in tTokens) {
                if (tt == qt) {
                    best = 100
                    break
                }
                if (tt.startsWith(qt)) {
                    if (88 > best) best = 88
                    continue
                }
                if (qt.length >= 3 && tt.contains(qt)) {
                    if (78 > best) best = 78
                }
                val ttSq = ArabicNormalizer.normalizeSquashed(tt)
                if (ttSq == qtSq || (qtSq.length >= 2 && ttSq.startsWith(qtSq))) {
                    if (84 > best) best = 84
                }
                val ttConf = normalizeConfusable(tt)
                if (qtConf.length >= 3 && (ttConf == qtConf || ttConf.startsWith(qtConf))) {
                    if (83 > best) best = 83
                }
                if (qt.length >= 3) {
                    val maxDist = if (qt.length <= 4) 1 else (qt.length / 4).coerceIn(2, 3)
                    if (abs(qt.length - tt.length) <= maxDist) {
                        val d = levenshtein(qt, tt)
                        if (d <= maxDist) {
                            val s = maxOf(66, 92 - d * 11)
                            if (s > best) best = s
                        }
                    }
                    if (tt.length >= qt.length) {
                        val pref = tt.substring(0, qt.length)
                        val dPref = levenshtein(qt, pref)
                        if (dPref <= (if (qt.length >= 5) 2 else 1)) {
                            val s = 80 - dPref * 5
                            if (s > best) best = s
                        }
                    }
                    if (abs(qtSq.length - ttSq.length) <= maxDist) {
                        val dSq = levenshtein(qtSq, ttSq)
                        if (dSq <= maxDist) {
                            val s = maxOf(64, 88 - dSq * 11)
                            if (s > best) best = s
                        }
                    }
                    if (qtConf.length >= 4 && abs(qtConf.length - ttConf.length) <= maxDist) {
                        val dConf = levenshtein(qtConf, ttConf)
                        if (dConf <= maxDist) {
                            val s = maxOf(66, 87 - dConf * 10)
                            if (s > best) best = s
                        }
                    }
                    if (qtConf.length >= 5 && ttConf.length > qtConf.length) {
                        val w = qtConf.length
                        var step = 0
                        while (step + w <= ttConf.length) {
                            val slice = ttConf.substring(step, step + w)
                            val dWin = levenshtein(qtConf, slice)
                            if (dWin <= 2) {
                                val s = 78 - dWin * 6
                                if (s > best) best = s
                            }
                            step++
                        }
                    }
                }
            }
            tokenScores[idx] = best
        }

        val matchedCount = tokenScores.count { it >= 62 }
        if (matchedCount == 0) return 0

        return when (qTokens.size) {
            1 -> tokenScores[0]
            2 -> if (matchedCount == 2) {
                (tokenScores[0] + tokenScores[1]) / 2
            } else if (tokenScores.max() >= 84 && qTokens.any { it.length >= 4 }) {
                60
            } else {
                0
            }
            else -> {
                val ratio = (matchedCount * 100) / qTokens.size
                if (ratio >= 55) {
                    tokenScores.filter { it >= 62 }.average().toInt()
                } else {
                    0
                }
            }
        }
    }

    private fun levenshtein(s1: String, s2: String): Int {
        var prev = IntArray(s2.length + 1) { it }
        var curr = IntArray(s2.length + 1)
        for (i in 1..s1.length) {
            curr[0] = i
            val c1 = s1[i - 1]
            for (j in 1..s2.length) {
                val cost = if (c1 == s2[j - 1]) 0 else 1
                curr[j] = minOf(prev[j] + 1, curr[j - 1] + 1, prev[j - 1] + cost)
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[s2.length]
    }
}
