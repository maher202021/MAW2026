package com.serviseyem.ui.screens.map.utils

import android.content.Context
import com.serviseyem.navigation.HaversinePrecisionNavigator
import com.serviseyem.ui.screens.map.visualaddress.LandmarkRepository
import com.serviseyem.utils.ArabicNormalizer
import com.serviseyem.utils.OfflinePlacesDb
import com.serviseyem.utils.OsmContributionManager
import org.json.JSONArray
import java.util.Locale

/**
 * 🇾🇪 OfflineYemenGazetteer
 * معجم يمني مدمج وفوري بالكامل بدون إنترنت:
 * - يدمج 376+ معلم من assets/yemen_landmarks.json
 * - معالم LandmarkRepository + شوارع YemeniNavigationHub + المديريات + المدن + إضافات المجتمع
 * - فهرس بحث سريع في الذاكرة + lookup لأقرب شارع أو معلم بالعربية عند النقر على الطريق
 */
object OfflineYemenGazetteer {

    data class GazetteerEntry(
        val name: String,
        val normName: String,
        val categoryAr: String,
        val city: String,
        val area: String,
        val icon: String,
        val badgeColor: String,
        val lat: Double,
        val lng: Double,
        val priority: Int = 5
    )

    @Volatile
    private var cachedEntries: List<GazetteerEntry>? = null
    private val loadLock = Any()

    fun invalidate() {
        cachedEntries = null
    }

    fun warmUp(context: Context) {
        getAll(context)
    }

    fun getAll(context: Context): List<GazetteerEntry> {
        cachedEntries?.let { return it }
        synchronized(loadLock) {
            cachedEntries?.let { return it }
            val list = ArrayList<GazetteerEntry>(600)
            val appCtx = context.applicationContext

            // 1. أصول yemen_landmarks.json (مساجد، مدارس، مستشفيات، بريد، شرطة، جولات، شوارع)
            runCatching {
                val jsonStr = appCtx.assets.open("yemen_landmarks.json").bufferedReader().use { it.readText() }
                val arr = JSONArray(jsonStr)
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val name = obj.optString("name", "").trim()
                    val lat = obj.optDouble("lat", 0.0)
                    val lng = obj.optDouble("lng", 0.0)
                    if (name.isEmpty() || lat == 0.0 || lng == 0.0) continue
                    val type = obj.optString("type", "معلم")
                    val city = obj.optString("city", "اليمن")
                    val area = obj.optString("area", "")
                    val (icon, color, prio) = classifyStyle(type, name)
                    list.add(
                        GazetteerEntry(
                            name = name,
                            normName = normalize(name),
                            categoryAr = type,
                            city = city,
                            area = area,
                            icon = icon,
                            badgeColor = color,
                            lat = lat,
                            lng = lng,
                            priority = prio
                        )
                    )
                }
            }

            // 2. مستودع المعالم الرسمي + شوارع Hub
            LandmarkRepository.getAllLandmarks().forEach { lm ->
                val (icon, color, prio) = classifyStyle(lm.category.labelArabic, lm.name)
                list.add(
                    GazetteerEntry(
                        name = lm.name,
                        normName = normalize(lm.name),
                        categoryAr = lm.category.labelArabic,
                        city = lm.cityId,
                        area = lm.aliases.joinToString(" / "),
                        icon = lm.iconEmoji.ifBlank { icon },
                        badgeColor = color,
                        lat = lm.latitude,
                        lng = lm.longitude,
                        priority = prio + 2
                    )
                )
            }

            YemeniNavigationHub.POPULAR_STREETS_LANDMARKS.forEach { st ->
                val (icon, color, prio) = classifyStyle(st.type, st.name)
                list.add(
                    GazetteerEntry(
                        name = st.name,
                        normName = normalize(st.name),
                        categoryAr = st.type,
                        city = st.city,
                        area = st.area,
                        icon = icon,
                        badgeColor = color,
                        lat = st.lat,
                        lng = st.lng,
                        priority = prio + 1
                    )
                )
            }

            // 3. المديريات والأحياء والمحافظات
            CityAliases.DISTRICT_COORDINATES.forEach { (district, coords) ->
                list.add(
                    GazetteerEntry(
                        name = district,
                        normName = normalize(district),
                        categoryAr = "حي / منطقة",
                        city = "اليمن",
                        area = district,
                        icon = "📍",
                        badgeColor = "#0284C7",
                        lat = coords.first,
                        lng = coords.second,
                        priority = 6
                    )
                )
            }

            OfflineMapManager.MAJOR_YEMENI_CITIES.forEach { city ->
                list.add(
                    GazetteerEntry(
                        name = city.nameAr,
                        normName = normalize(city.nameAr),
                        categoryAr = "مدينة رئيسية",
                        city = city.nameAr,
                        area = city.nameAr,
                        icon = "🇾🇪",
                        badgeColor = "#0F766E",
                        lat = city.latitude,
                        lng = city.longitude,
                        priority = 10
                    )
                )
            }

            // 4. مساهمات المستخدمين المضافة محلياً
            runCatching {
                OsmContributionManager.getPendingLandmarks(appCtx).forEach { node ->
                    val (icon, color, prio) = classifyStyle(node.category, node.name)
                    list.add(
                        GazetteerEntry(
                            name = node.name,
                            normName = normalize(node.name),
                            categoryAr = node.category,
                            city = node.city.ifBlank { "اليمن" },
                            area = node.notes,
                            icon = icon,
                            badgeColor = color,
                            lat = node.latitude,
                            lng = node.longitude,
                            priority = prio
                        )
                    )
                }
            }

            val deduped = list.distinctBy {
                "${it.normName}_${String.format(Locale.US, "%.3f_%.3f", it.lat, it.lng)}"
            }
            cachedEntries = deduped
            return deduped
        }
    }

    /**
     * أقرب شارع أو معلم عربي عند النقر على الطريق أو الخريطة (أوفلاين 100%).
     */
    fun nearestLandmark(
        context: Context,
        lat: Double,
        lng: Double,
        maxMeters: Double = 3_500.0
    ): Pair<String, Double>? {
        var bestName: String? = null
        var bestDist = maxMeters

        // 1. البحث في OfflinePlacesDb إن وجد (أكثر تفصيلاً للشوارع)
        runCatching {
            val dbName = OfflinePlacesDb.nearest(context, lat, lng, maxMeters = 900.0)
            if (!dbName.isNullOrBlank()) {
                bestName = dbName
                bestDist = 120.0
            }
        }

        // 2. البحث في المعجم اليمني المدمج
        for (entry in getAll(context)) {
            val d = HaversinePrecisionNavigator.distanceMeters(lat, lng, entry.lat, entry.lng)
            if (d < bestDist) {
                bestDist = d
                bestName = if (entry.city.isNotBlank() && !entry.name.contains(entry.city)) {
                    "${entry.name} (${entry.city})"
                } else {
                    entry.name
                }
            }
        }

        return bestName?.let { it to bestDist }
    }

    fun classifyStyle(type: String, name: String): Triple<String, String, Int> {
        val combined = "$type $name"
        return when {
            combined.contains("مستشفى") || combined.contains("مركز صحي") || combined.contains("مستوصف") || combined.contains("طبي") ->
                Triple("🏥", "#EF4444", 9)
            combined.contains("جامع") && !combined.contains("جامعة") || combined.contains("مسجد") ->
                Triple("🕌", "#059669", 8)
            combined.contains("جامعة") || combined.contains("كلية") || combined.contains("مدرسة") || combined.contains("معهد") ->
                Triple("🎓", "#2563EB", 8)
            combined.contains("جولة") || combined.contains("دوار") ->
                Triple("🔄", "#7C3AED", 9)
            combined.contains("شارع") || combined.contains("طريق") || combined.contains("جسر") || combined.contains("خط") ->
                Triple("🛣️", "#0284C7", 8)
            combined.contains("بريد") ->
                Triple("📮", "#D97706", 7)
            combined.contains("شرط") || combined.contains("مخفر") || combined.contains("أمن") ->
                Triple("🚔", "#1D4ED8", 7)
            combined.contains("صراف") || combined.contains("بنك") || combined.contains("كريمي") ->
                Triple("💱", "#047857", 7)
            combined.contains("سوق") || combined.contains("مول") || combined.contains("متجر") ->
                Triple("🛍️", "#EA580C", 7)
            combined.contains("وقود") || combined.contains("محطة") ->
                Triple("⛽", "#B45309", 6)
            else ->
                Triple("🏛️", "#0F766E", 6)
        }
    }

    private fun normalize(text: String): String = ArabicNormalizer.normalize(text)
}
