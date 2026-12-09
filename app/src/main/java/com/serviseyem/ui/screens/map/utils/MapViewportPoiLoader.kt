package com.serviseyem.ui.screens.map.utils

import android.content.Context
import com.serviseyem.utils.OfflinePlacesDb
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.abs

/**
 * 📍 MapViewportPoiLoader
 * يحمل أهم معالم اليمن داخل نطاق الكاميرا مع منع التداخل البصري (Spatial Collision Filter)
 * حتى لا تتكدس الأسماء فوق بعضها على الشاشة وتبقى الخريطة نظيفة وواضحة مثل Google Maps.
 */
object MapViewportPoiLoader {

    private const val MIN_POI_ZOOM = 13.5

    fun loadViewportPoisJson(
        context: Context,
        south: Double,
        north: Double,
        west: Double,
        east: Double,
        zoom: Double
    ): String {
        if (zoom < MIN_POI_ZOOM) return "[]"

        // تقليص العدد الأقصى وتحديد مسافة التباعد الدنيا بين أي معلمين حسب مستوى التكبير
        val maxItems: Int
        val minSpacingDeg: Double
        val minPriority: Int
        when {
            zoom >= 17.0 -> {
                maxItems = 40
                minSpacingDeg = 0.0018 // ~200m
                minPriority = 5
            }
            zoom >= 15.5 -> {
                maxItems = 26
                minSpacingDeg = 0.0045 // ~500m
                minPriority = 7
            }
            else -> {
                maxItems = 14
                minSpacingDeg = 0.0095 // ~1km
                minPriority = 8
            }
        }

        val collected = LinkedHashMap<String, PoiItem>()

        OfflineYemenGazetteer.getAll(context).forEach { entry ->
            if (entry.lat in south..north && entry.lng in west..east && entry.priority >= minPriority) {
                val key = "${entry.name}_${String.format(Locale.US, "%.3f_%.3f", entry.lat, entry.lng)}"
                collected.putIfAbsent(
                    key,
                    PoiItem(
                        name = entry.name,
                        type = entry.categoryAr,
                        icon = entry.icon,
                        color = entry.badgeColor,
                        lat = entry.lat,
                        lng = entry.lng,
                        priority = entry.priority
                    )
                )
            }
        }

        if (collected.size < maxItems * 2) {
            runCatching {
                OfflinePlacesDb.queryInBounds(context, south, north, west, east, limit = 80).forEach { sp ->
                    val (icon, color, prio) = OfflineYemenGazetteer.classifyStyle(sp.kind, sp.name)
                    val effectivePrio = prio + (sp.importance / 25)
                    if (effectivePrio >= minPriority) {
                        val key = "${sp.name}_${String.format(Locale.US, "%.3f_%.3f", sp.lat, sp.lng)}"
                        collected.putIfAbsent(
                            key,
                            PoiItem(
                                name = sp.name,
                                type = sp.kind,
                                icon = icon,
                                color = color,
                                lat = sp.lat,
                                lng = sp.lng,
                                priority = effectivePrio
                            )
                        )
                    }
                }
            }
        }

        // فرز حسب الأهمية ثم تطبيق فلتر منع تداخل المسافات (Collision Avoidance)
        val candidates = collected.values.sortedByDescending { it.priority }
        val accepted = ArrayList<PoiItem>(maxItems)
        for (item in candidates) {
            if (accepted.size >= maxItems) break
            val overlaps = accepted.any { existing ->
                abs(existing.lat - item.lat) < minSpacingDeg &&
                    abs(existing.lng - item.lng) < (minSpacingDeg * 1.4)
            }
            if (!overlaps) {
                accepted.add(item)
            }
        }

        val arr = JSONArray()
        accepted.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("name", item.name)
                    put("type", item.type)
                    put("icon", item.icon)
                    put("color", item.color)
                    put("lat", item.lat)
                    put("lng", item.lng)
                }
            )
        }
        return arr.toString()
    }

    private data class PoiItem(
        val name: String,
        val type: String,
        val icon: String,
        val color: String,
        val lat: Double,
        val lng: Double,
        val priority: Int
    )
}
