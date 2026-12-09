package com.serviseyem.navigation

import android.content.Context
import com.serviseyem.data.PropertyEntity
import com.serviseyem.data.ProviderEntity
import com.serviseyem.data.StoreEntity
import com.serviseyem.utils.ArabicNormalizer
import com.serviseyem.utils.CrossFuzzySearchEngine
import com.serviseyem.utils.LandmarkAddress
import com.serviseyem.utils.NetworkUtils
import com.serviseyem.utils.OfflinePlacesDb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

enum class CorridorPoiCategory(
    val labelAr: String,
    val emoji: String,
    val colorHex: String,
    val priorityWeight: Int
) {
    ROUNDABOUT("جولة / دوار", "🔄", "#F59E0B", 5),
    UNIVERSITY_SCHOOL("جامعة / مدرسة", "🎓", "#A855F7", 5),
    AREA("منطقة / حي", "📍", "#38BDF8", 4),
    STORE("محل / متجر", "🛍️", "#10B981", 4),
    PROVIDER("مزود خدمة", "👷", "#6366F1", 3),
    FUEL("محطة وقود", "⛽", "#F97316", 4),
    MEDICAL("صحة / صيدلية", "🏥", "#EF4444", 3),
    MOSQUE("مسجد / جامع", "🕌", "#22C55E", 3),
    RESTAURANT("مطعم / كافيه", "🍽️", "#EC4899", 2),
    LANDMARK("معلم / عقار", "🏛️", "#A855F7", 3)
}

data class CorridorPoi(
    val id: String,
    val name: String,
    val category: CorridorPoiCategory,
    val emoji: String,
    val colorHex: String,
    val lat: Double,
    val lng: Double,
    val alongMeters: Double,
    val crossTrackMeters: Double,
    val sideAr: String,
    val subtitle: String = ""
) {
    val categoryLabelAr: String get() = category.labelAr
}

/**
 * 🧭 RouteCorridorPoiFinder
 * يكتشف ويرتب المناطق والجولات والمحلات ومزودي الخدمات والمعالم الواقعة على امتداد مسار الرحلة
 * من نقطة الانطلاق وحتى نقطة الوصول باستخدام مصادر محلية فورية + Overpass المخزن مؤقتاً.
 */
object RouteCorridorPoiFinder {

    private val overpassCache = object : LinkedHashMap<String, List<RawCandidate>>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<RawCandidate>>?): Boolean = size > 16
    }

    private data class RawCandidate(
        val id: String,
        val name: String,
        val category: CorridorPoiCategory,
        val lat: Double,
        val lng: Double,
        val subtitle: String,
        val sourceBonus: Int = 0
    )

    private fun isValidCoord(lat: Double, lng: Double): Boolean =
        !lat.isNaN() && !lng.isNaN() && !(lat == 0.0 && lng == 0.0) &&
            lat in -90.0..90.0 && lng in -180.0..180.0

    private fun classifyTextCategory(text: String, kindHint: String = ""): CorridorPoiCategory {
        val t = "$text $kindHint".lowercase(Locale.US)
        return when {
            t.contains("roundabout") || t.contains("rotary") || t.contains("جول") || t.contains("دوار") || t.contains("تقاطع") ->
                CorridorPoiCategory.ROUNDABOUT
            t.contains("university") || t.contains("college") || t.contains("school") || t.contains("institute") ||
                t.contains("جامعة") || t.contains("كلية") || t.contains("مدرسة") || t.contains("معهد") ->
                CorridorPoiCategory.UNIVERSITY_SCHOOL
            t.contains("suburb") || t.contains("neighbourhood") || t.contains("quarter") || t.contains("city") ||
                t.contains("town") || t.contains("village") || t.contains("hamlet") ||
                t.contains("حي") || t.contains("منطقة") || t.contains("قرية") || t.contains("مديرية") || t.contains("ضاحية") ->
                CorridorPoiCategory.AREA
            t.contains("fuel") || t.contains("gas") || t.contains("وقود") || t.contains("بترول") || t.contains("محطة") ->
                CorridorPoiCategory.FUEL
            t.contains("hospital") || t.contains("clinic") || t.contains("pharmacy") || t.contains("medical") ||
                t.contains("مستشف") || t.contains("عياد") || t.contains("صيدلي") || t.contains("طبي") ->
                CorridorPoiCategory.MEDICAL
            t.contains("mosque") || t.contains("place_of_worship") || t.contains("مسجد") ||
                (t.contains("جامع") && !t.contains("جامعة")) ->
                CorridorPoiCategory.MOSQUE
            t.contains("restaurant") || t.contains("cafe") || t.contains("fast_food") ||
                t.contains("مطعم") || t.contains("كافيه") || t.contains("بوفيه") ->
                CorridorPoiCategory.RESTAURANT
            t.contains("shop") || t.contains("store") || t.contains("supermarket") || t.contains("mall") ||
                t.contains("market") || t.contains("متجر") || t.contains("محل") || t.contains("بقال") ||
                t.contains("سوق") || t.contains("مركز تجاري") || t.contains("صراف") || t.contains("كريمي") ->
                CorridorPoiCategory.STORE
            else -> CorridorPoiCategory.LANDMARK
        }
    }

    private fun sampleRoutePolyline(points: List<RoutePoint>, maxVertices: Int = 110): List<RoutePoint> {
        if (points.size <= maxVertices) return points
        val out = ArrayList<RoutePoint>(maxVertices + 2)
        val step = (points.size - 1).toDouble() / (maxVertices - 1).toDouble()
        var lastIdx = -1
        for (i in 0 until maxVertices) {
            val idx = (i * step).toInt().coerceIn(0, points.lastIndex)
            if (idx != lastIdx) {
                out.add(points[idx])
                lastIdx = idx
            }
        }
        if (out.last() != points.last()) out.add(points.last())
        return out
    }

    suspend fun findCorridorPois(
        context: Context,
        routePoints: List<RoutePoint>,
        instructions: List<NavigationInstruction> = emptyList(),
        providers: List<ProviderEntity> = emptyList(),
        stores: List<StoreEntity> = emptyList(),
        properties: List<PropertyEntity> = emptyList(),
        savedAddresses: List<LandmarkAddress> = emptyList(),
        includeOnlineOverpass: Boolean = true,
        maxResults: Int = 48
    ): List<CorridorPoi> = withContext(Dispatchers.IO) {
        if (routePoints.size < 2) return@withContext emptyList()

        val sampled = sampleRoutePolyline(routePoints)
        val segLens = DoubleArray(sampled.size - 1)
        val cumDists = DoubleArray(sampled.size)
        var totalMeters = 0.0
        var minLat = 90.0
        var maxLat = -90.0
        var minLng = 180.0
        var maxLng = -180.0

        for (i in sampled.indices) {
            val pt = sampled[i]
            minLat = min(minLat, pt.lat)
            maxLat = max(maxLat, pt.lat)
            minLng = min(minLng, pt.lon)
            maxLng = max(maxLng, pt.lon)
            if (i < sampled.size - 1) {
                val next = sampled[i + 1]
                val d = HaversinePrecisionNavigator.distanceMeters(pt.lat, pt.lon, next.lat, next.lon)
                segLens[i] = d
                totalMeters += d
                cumDists[i + 1] = totalMeters
            }
        }

        if (totalMeters < 20.0) return@withContext emptyList()

        // Corridor width adapts to urban vs inter-city route
        val corridorRadiusMeters = when {
            totalMeters <= 8_000.0 -> 380.0
            totalMeters <= 30_000.0 -> 550.0
            totalMeters <= 120_000.0 -> 1_100.0
            else -> 1_800.0
        }
        val bboxMarginDeg = (corridorRadiusMeters / 111_000.0) + 0.008
        val bMinLat = minLat - bboxMarginDeg
        val bMaxLat = maxLat + bboxMarginDeg
        val bMinLng = minLng - bboxMarginDeg
        val bMaxLng = maxLng + bboxMarginDeg

        fun inBbox(lat: Double, lng: Double): Boolean =
            isValidCoord(lat, lng) && lat in bMinLat..bMaxLat && lng in bMinLng..bMaxLng

        val candidates = ArrayList<RawCandidate>(200)

        // 1) App entities: Stores, Providers, Properties, Saved Addresses
        stores.forEach { st ->
            if (!st.isDeleted && inBbox(st.latitude, st.longitude)) {
                val cat = classifyTextCategory("${st.name} ${st.sectionId} ${st.categoryId}", "store")
                candidates.add(
                    RawCandidate(
                        id = "st_${st.id}",
                        name = st.name.trim(),
                        category = if (cat == CorridorPoiCategory.LANDMARK) CorridorPoiCategory.STORE else cat,
                        lat = st.latitude,
                        lng = st.longitude,
                        subtitle = listOfNotNull(
                            st.localNeighborhood.takeIf { it.isNotBlank() },
                            st.workingHours.takeIf { it.isNotBlank() }
                        ).joinToString(" • "),
                        sourceBonus = 2
                    )
                )
            }
        }

        providers.forEach { pr ->
            if (inBbox(pr.latitude, pr.longitude)) {
                val sub = listOfNotNull(
                    pr.profession.takeIf { it.isNotBlank() },
                    pr.area.ifBlank { pr.localNeighborhood }.takeIf { it.isNotBlank() }
                ).joinToString(" • ")
                candidates.add(
                    RawCandidate(
                        id = "pr_${pr.id}",
                        name = pr.name.trim(),
                        category = CorridorPoiCategory.PROVIDER,
                        lat = pr.latitude,
                        lng = pr.longitude,
                        subtitle = sub,
                        sourceBonus = 1
                    )
                )
            }
        }

        properties.forEach { prop ->
            if (prop.isActive && inBbox(prop.latitude, prop.longitude)) {
                candidates.add(
                    RawCandidate(
                        id = "prop_${prop.id}",
                        name = prop.title.trim(),
                        category = CorridorPoiCategory.LANDMARK,
                        lat = prop.latitude,
                        lng = prop.longitude,
                        subtitle = prop.localNeighborhood.ifBlank { "عقار قريب من المسار" },
                        sourceBonus = 1
                    )
                )
            }
        }

        savedAddresses.forEach { addr ->
            if (inBbox(addr.pointLat, addr.pointLng)) {
                candidates.add(
                    RawCandidate(
                        id = "addr_${addr.id}",
                        name = addr.label.ifBlank { addr.landmarkName },
                        category = classifyTextCategory("${addr.label} ${addr.landmarkName}"),
                        lat = addr.pointLat,
                        lng = addr.pointLng,
                        subtitle = addr.describe(),
                        sourceBonus = 2
                    )
                )
            }
        }

        // 2) Bundled Yemeni Landmarks & Roundabouts (CrossFuzzySearchEngine)
        CrossFuzzySearchEngine.getOrLoadLandmarks(context).forEachIndexed { idx, lm ->
            if (inBbox(lm.lat, lm.lng)) {
                candidates.add(
                    RawCandidate(
                        id = "lm_$idx",
                        name = lm.name.trim(),
                        category = classifyTextCategory("${lm.name} ${lm.type}", lm.area),
                        lat = lm.lat,
                        lng = lm.lng,
                        subtitle = listOfNotNull(
                            lm.type.takeIf { it.isNotBlank() },
                            lm.area.takeIf { it.isNotBlank() }
                        ).joinToString(" • "),
                        sourceBonus = 2
                    )
                )
            }
        }

        // 3) Offline SQLite Places DB (if downloaded)
        OfflinePlacesDb.queryInBounds(context, bMinLat, bMaxLat, bMinLng, bMaxLng, limit = 160).forEachIndexed { idx, sp ->
            if (inBbox(sp.lat, sp.lng)) {
                candidates.add(
                    RawCandidate(
                        id = "db_$idx",
                        name = sp.name.trim(),
                        category = classifyTextCategory(sp.name, sp.kind),
                        lat = sp.lat,
                        lng = sp.lng,
                        subtitle = when (sp.kind) {
                            "suburb", "neighbourhood" -> "حي / منطقة على المسار"
                            "city", "town" -> "مدينة / مركز على المسار"
                            "village", "hamlet" -> "قرية / عزلة"
                            "road" -> "شارع متقاطع"
                            else -> "معلم محلي"
                        },
                        sourceBonus = if (sp.kind in setOf("suburb", "neighbourhood", "city", "town")) 2 else 1
                    )
                )
            }
        }

        // 4) Roundabouts / Named Intersections from route instructions themselves
        instructions.forEachIndexed { idx, inst ->
            if (isValidCoord(inst.maneuverLat, inst.maneuverLon)) {
                val isRoundabout = inst.maneuverType == ManeuverType.ROUNDABOUT ||
                    inst.text.contains("جولة") || inst.text.contains("دوار") ||
                    inst.streetName.contains("جولة") || inst.streetName.contains("دوار")
                if (isRoundabout) {
                    val label = inst.streetName.takeIf { it.isNotBlank() } ?: "دوار / جولة على المسار"
                    candidates.add(
                        RawCandidate(
                            id = "inst_rb_$idx",
                            name = label,
                            category = CorridorPoiCategory.ROUNDABOUT,
                            lat = inst.maneuverLat,
                            lng = inst.maneuverLon,
                            subtitle = inst.text,
                            sourceBonus = 3
                        )
                    )
                }
            }
        }

        // 5) Optional lightweight cached Overpass query (only when internet is available, respects data cap)
        if (includeOnlineOverpass && totalMeters <= 180_000.0 && NetworkUtils.hasInternetTransport(context)) {
            val online = fetchOverpassCorridorCached(sampled, totalMeters)
            candidates.addAll(online)
        }

        // Project every candidate onto route polyline with bounded distance
        val projected = ArrayList<CorridorPoi>(candidates.size)
        val seenKeys = HashSet<String>()

        for (cand in candidates) {
            if (cand.name.isBlank()) continue
            var bestDist = Double.MAX_VALUE
            var bestSignedXt = 0.0
            var bestAlong = 0.0

            for (i in 0 until sampled.size - 1) {
                val p1 = sampled[i]
                val p2 = sampled[i + 1]
                val segLen = segLens[i]
                if (segLen < 0.5) {
                    val d = HaversinePrecisionNavigator.distanceMeters(cand.lat, cand.lng, p1.lat, p1.lon)
                    if (d < bestDist) {
                        bestDist = d
                        bestSignedXt = d
                        bestAlong = cumDists[i]
                    }
                    continue
                }
                val rawAlong = HaversinePrecisionNavigator.alongTrackDistance(
                    cand.lat, cand.lng, p1.lat, p1.lon, p2.lat, p2.lon
                )
                val rawXt = HaversinePrecisionNavigator.crossTrackDistance(
                    cand.lat, cand.lng, p1.lat, p1.lon, p2.lat, p2.lon
                )
                val (dist, clampedAlong) = when {
                    rawAlong < 0.0 -> HaversinePrecisionNavigator.distanceMeters(cand.lat, cand.lng, p1.lat, p1.lon) to 0.0
                    rawAlong > segLen -> HaversinePrecisionNavigator.distanceMeters(cand.lat, cand.lng, p2.lat, p2.lon) to segLen
                    else -> abs(rawXt) to rawAlong
                }
                if (dist < bestDist) {
                    bestDist = dist
                    bestSignedXt = rawXt
                    bestAlong = cumDists[i] + clampedAlong
                }
            }

            if (bestDist <= corridorRadiusMeters) {
                val normName = ArabicNormalizer.normalize(cand.name)
                val cellKey = "${normName}_${String.format(Locale.US, "%.3f_%.3f", cand.lat, cand.lng)}"
                if (!seenKeys.add(cellKey)) continue

                val sideAr = when {
                    bestDist <= 30.0 -> "على المسار"
                    bestSignedXt > 0 -> "يمين المسار"
                    else -> "يسار المسار"
                }
                projected.add(
                    CorridorPoi(
                        id = cand.id,
                        name = cand.name,
                        category = cand.category,
                        emoji = cand.category.emoji,
                        colorHex = cand.category.colorHex,
                        lat = cand.lat,
                        lng = cand.lng,
                        alongMeters = bestAlong.coerceIn(0.0, totalMeters),
                        crossTrackMeters = bestDist,
                        sideAr = sideAr,
                        subtitle = cand.subtitle.ifBlank { "${cand.category.labelAr} • $sideAr" }
                    )
                )
            }
        }

        // Prioritize keeping diverse roundabouts, areas, and stores evenly distributed along the route
        val sorted = projected.sortedWith(
            compareBy<CorridorPoi> { it.alongMeters }
                .thenBy { it.crossTrackMeters }
        )

        if (sorted.size <= maxResults) return@withContext sorted

        // Keep top high-priority items per bucket along the route so early segments don't starve later segments
        val buckets = 6
        val bucketSize = (totalMeters / buckets).coerceAtLeast(1.0)
        val perBucketLimit = (maxResults / buckets).coerceAtLeast(5)
        val balanced = ArrayList<CorridorPoi>(maxResults)
        for (b in 0 until buckets) {
            val lo = b * bucketSize
            val hi = if (b == buckets - 1) totalMeters + 1.0 else (b + 1) * bucketSize
            val itemsInBucket = sorted.filter { it.alongMeters in lo..hi }
                .sortedWith(
                    compareByDescending<CorridorPoi> { it.category.priorityWeight }
                        .thenBy { it.crossTrackMeters }
                )
                .take(perBucketLimit)
            balanced.addAll(itemsInBucket)
        }
        balanced.sortedBy { it.alongMeters }.take(maxResults)
    }

    private fun fetchOverpassCorridorCached(
        sampled: List<RoutePoint>,
        totalMeters: Double
    ): List<RawCandidate> {
        if (sampled.size < 2) return emptyList()
        val first = sampled.first()
        val last = sampled.last()
        val cacheKey = String.format(
            Locale.US,
            "%.3f,%.3f->%.3f,%.3f",
            first.lat, first.lon, last.lat, last.lon
        )
        synchronized(overpassCache) {
            overpassCache[cacheKey]?.let { return it }
        }

        // Sample up to 5 anchor points along the route (skip exact origin to focus ahead)
        val anchorCount = when {
            totalMeters < 3_000.0 -> 3
            totalMeters < 15_000.0 -> 4
            else -> 5
        }
        val anchors = ArrayList<RoutePoint>(anchorCount)
        for (i in 1..anchorCount) {
            val idx = ((sampled.lastIndex) * i / (anchorCount + 1)).coerceIn(0, sampled.lastIndex)
            anchors.add(sampled[idx])
        }
        val aroundMeters = if (totalMeters <= 25_000.0) 320 else 480
        val coordPairs = anchors.joinToString(",") {
            String.format(Locale.US, "%.5f,%.5f", it.lat, it.lon)
        }

        val ql = "[out:json][timeout:6];(" +
            "node(around:$aroundMeters,$coordPairs)[\"place\"~\"suburb|neighbourhood|quarter|village|town\"][\"name\"];" +
            "node(around:$aroundMeters,$coordPairs)[\"junction\"=\"roundabout\"];" +
            "way(around:$aroundMeters,$coordPairs)[\"junction\"=\"roundabout\"][\"name\"];" +
            "node(around:$aroundMeters,$coordPairs)[\"shop\"][\"name\"];" +
            "node(around:$aroundMeters,$coordPairs)[\"amenity\"~\"place_of_worship|fuel|hospital|clinic|pharmacy|restaurant|cafe|bank|bureau_de_change\"][\"name\"];" +
            ");out center 60;"

        var conn: HttpURLConnection? = null
        val results = try {
            val body = "data=" + URLEncoder.encode(ql, "UTF-8")
            val url = URL("https://overpass-api.de/api/interpreter")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 4500
                readTimeout = 5500
                setRequestProperty("User-Agent", "AlYemenServicesApp/1.2 (Android)")
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
            }
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            if (conn.responseCode !in 200..299) {
                emptyList()
            } else {
                val resp = conn.inputStream.bufferedReader().use { it.readText() }
                parseOverpassElements(resp)
            }
        } catch (_: Exception) {
            emptyList()
        } finally {
            try { conn?.disconnect() } catch (_: Exception) {}
        }

        if (results.isNotEmpty()) {
            synchronized(overpassCache) {
                overpassCache[cacheKey] = results
            }
        }
        return results
    }

    private fun parseOverpassElements(jsonStr: String): List<RawCandidate> {
        val out = ArrayList<RawCandidate>()
        try {
            val root = JSONObject(jsonStr)
            val elements = root.optJSONArray("elements") ?: return out
            for (i in 0 until elements.length()) {
                val el = elements.optJSONObject(i) ?: continue
                val tags = el.optJSONObject("tags") ?: continue
                val center = el.optJSONObject("center")
                val lat = el.optDouble("lat", center?.optDouble("lat", Double.NaN) ?: Double.NaN)
                val lng = el.optDouble("lon", center?.optDouble("lon", Double.NaN) ?: Double.NaN)
                if (!isValidCoord(lat, lng)) continue

                val junction = tags.optString("junction", "")
                val place = tags.optString("place", "")
                val shop = tags.optString("shop", "")
                val amenity = tags.optString("amenity", "")
                val rawName = tags.optString("name:ar", "")
                    .ifBlank { tags.optString("name", "") }
                    .ifBlank { if (junction == "roundabout") "جولة مرورية" else "" }
                if (rawName.isBlank()) continue

                val category = when {
                    junction == "roundabout" || rawName.contains("جولة") || rawName.contains("دوار") -> CorridorPoiCategory.ROUNDABOUT
                    amenity in setOf("university", "college", "school") ||
                        rawName.contains("جامعة") || rawName.contains("كلية") || rawName.contains("مدرسة") || rawName.contains("معهد") ->
                        CorridorPoiCategory.UNIVERSITY_SCHOOL
                    place.isNotBlank() -> CorridorPoiCategory.AREA
                    amenity == "fuel" -> CorridorPoiCategory.FUEL
                    amenity in setOf("hospital", "clinic", "pharmacy") -> CorridorPoiCategory.MEDICAL
                    amenity == "place_of_worship" -> CorridorPoiCategory.MOSQUE
                    amenity in setOf("restaurant", "cafe", "fast_food") -> CorridorPoiCategory.RESTAURANT
                    shop.isNotBlank() || amenity in setOf("bank", "bureau_de_change") -> CorridorPoiCategory.STORE
                    else -> classifyTextCategory(rawName, "$place $shop $amenity")
                }

                val sub = when (category) {
                    CorridorPoiCategory.ROUNDABOUT -> "جولة / تقاطع على المسار"
                    CorridorPoiCategory.UNIVERSITY_SCHOOL -> "جامعة / كلية / مدرسة"
                    CorridorPoiCategory.AREA -> "منطقة / حي سكني"
                    CorridorPoiCategory.STORE -> "محل / متجر قريب"
                    CorridorPoiCategory.FUEL -> "محطة وقود"
                    CorridorPoiCategory.MEDICAL -> "منشأة صحية"
                    CorridorPoiCategory.MOSQUE -> "مسجد / جامع"
                    CorridorPoiCategory.RESTAURANT -> "مطعم / استراحة"
                    else -> "معلم على الطريق"
                }

                out.add(
                    RawCandidate(
                        id = "ovp_${el.optLong("id", i.toLong())}",
                        name = rawName.trim(),
                        category = category,
                        lat = lat,
                        lng = lng,
                        subtitle = sub,
                        sourceBonus = 1
                    )
                )
            }
        } catch (_: Exception) {
        }
        return out
    }

    fun toJsonArray(pois: List<CorridorPoi>): String {
        val arr = JSONArray()
        pois.forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("category", p.category.name)
                    put("categoryLabel", p.categoryLabelAr)
                    put("emoji", p.emoji)
                    put("color", p.colorHex)
                    put("lat", p.lat)
                    put("lng", p.lng)
                    put("alongMeters", p.alongMeters.toInt())
                    put("crossTrackMeters", p.crossTrackMeters.toInt())
                    put("sideAr", p.sideAr)
                    put("subtitle", p.subtitle)
                }
            )
        }
        return arr.toString()
    }
}
