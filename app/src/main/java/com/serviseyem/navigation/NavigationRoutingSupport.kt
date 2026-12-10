package com.serviseyem.navigation

import android.content.Context
import com.serviseyem.ui.screens.map.utils.OfflineYemenGazetteer
import com.serviseyem.utils.NetworkUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

data class RouteAlternativeOption(
    val index: Int,
    val label: String,
    val points: List<RoutePoint>,
    val instructions: List<NavigationInstruction>,
    val totalDistanceMeters: Double,
    val estimatedDurationSeconds: Int,
    val isOfflineEngine: Boolean
)

data class RoadTapInfo(
    val streetOrLandmarkName: String,
    val remainingDistanceText: String,
    val coordinatesText: String,
    val timestampMs: Long = System.currentTimeMillis()
)

object NavigationRoutingSupport {

    /**
     * يزيل أي كلمات إنجليزية أو "unnamed" أو "now" ويحول التوجيه لعربية نقية 100%.
     */
    fun sanitizeArabicInstruction(rawText: String, streetName: String = ""): String {
        val cleanStreet = sanitizeRoadName(streetName)
        var text = rawText.trim()
        if (text.isEmpty()) {
            return if (cleanStreet.isNotBlank()) "تابع السير عبر $cleanStreet" else "تابع السير للأمام"
        }

        val replacements = listOf(
            "unnamed road" to "طريق محلي",
            "unnamed" to "",
            " right now" to "",
            " now" to "",
            "turn sharp right" to "انعطاف حاد لليمين",
            "turn slight right" to "انحرف قليلاً لليمين",
            "turn right" to "انعطف يميناً",
            "turn sharp left" to "انعطاف حاد لليسار",
            "turn slight left" to "انحرف قليلاً لليسار",
            "turn left" to "انعطف يساراً",
            "make a u-turn" to "قم بالدوران للخلف",
            "u-turn" to "دوران للخلف",
            "enter the roundabout" to "ادخل الدوار",
            "exit the roundabout" to "اخرج من الدوار",
            "roundabout" to "الدوار",
            "continue straight" to "تابع السير للأمام",
            "continue" to "تابع السير",
            "head north" to "اتجه شمالاً",
            "head south" to "اتجه جنوباً",
            "head east" to "اتجه شرقاً",
            "head west" to "اتجه غرباً",
            "keep right" to "الزم اليمين",
            "keep left" to "الزم اليسار",
            "you have arrived" to "وصلت إلى وجهتك",
            "arrive at" to "الوصول إلى",
            " onto " to " نحو ",
            " on " to " عبر "
        )
        for ((eng, ar) in replacements) {
            text = text.replace(eng, ar, ignoreCase = true)
        }
        // إزالة أي كلمات إنجليزية متبقية أو رموز غير مفيدة مع إبقاء الأرقام وعلامات الترقيم العربية
        text = text.replace(Regex("\\b[A-Za-z]+\\b"), "").replace(Regex("\\s{2,}"), " ").trim()
        text = text.removeSuffix("عبر").removeSuffix("نحو").trim()

        if (text.isBlank()) {
            text = "تابع السير للأمام"
        }
        if (cleanStreet.isNotBlank() && !text.contains(cleanStreet) && !text.contains("وصول") && !text.contains("وصلت")) {
            text = "$text عبر $cleanStreet"
        }
        return text
    }

    fun sanitizeRoadName(rawStreet: String): String {
        val s = rawStreet.trim()
        if (s.isEmpty() || s.equals("unnamed", ignoreCase = true) || s.equals("unnamed road", ignoreCase = true)) {
            return ""
        }
        val cleaned = s.replace("unnamed", "", ignoreCase = true).trim()
        return cleaned
    }

    suspend fun computeAlternativeRoutes(
        context: Context,
        realNavigator: RealValhallaNavigator,
        startLat: Double,
        startLon: Double,
        endLat: Double,
        endLon: Double,
        destName: String
    ): List<RouteAlternativeOption> = withContext(Dispatchers.IO) {
        if (NetworkUtils.hasInternetTransport(context)) {
            val osrmRoutes = fetchOsrmAlternatives(startLat, startLon, endLat, endLon, destName)
            if (osrmRoutes.isNotEmpty()) {
                return@withContext osrmRoutes
            }
        }

        // مسار بديل أوفلاين بدون تلفيق منعطفات وهمية
        val primary = realNavigator.calculateRoute(startLat, startLon, endLat, endLon, destName)
        if (primary is NavigationRouteResult.Success) {
            return@withContext listOf(
                RouteAlternativeOption(
                    index = 0,
                    label = if (primary.isOfflineEngine) "أوفلاين مباشر" else "المسار المباشر",
                    points = primary.points,
                    instructions = primary.instructions.map {
                        it.copy(text = sanitizeArabicInstruction(it.text, it.streetName))
                    },
                    totalDistanceMeters = primary.totalDistanceMeters,
                    estimatedDurationSeconds = primary.estimatedDurationSeconds,
                    isOfflineEngine = primary.isOfflineEngine
                )
            )
        }

        emptyList()
    }

    private fun fetchOsrmAlternatives(
        startLat: Double,
        startLon: Double,
        endLat: Double,
        endLon: Double,
        destName: String
    ): List<RouteAlternativeOption> {
        val mirrors = listOf(
            com.serviseyem.utils.NavConfig.ROUTING_PRIMARY_URL,
            com.serviseyem.utils.NavConfig.ROUTING_FALLBACK_URL
        )

        for (baseUrl in mirrors) {
            var conn: HttpURLConnection? = null
            try {
                val cleanBase = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
                val url = URL(
                    cleanBase +
                        "$startLon,$startLat;$endLon,$endLat" +
                        "?overview=full&geometries=geojson&steps=true&alternatives=3"
                )
                conn = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 3_000
                    readTimeout = 4_000
                    setRequestProperty("User-Agent", "AlYemenServicesApp/1.3 (Android)")
                }
                if (conn.responseCode !in 200..299) continue
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                val routesArr = json.optJSONArray("routes") ?: continue
                if (routesArr.length() == 0) continue

                val parsed = mutableListOf<RouteAlternativeOption>()
                val count = minOf(3, routesArr.length())
                for (i in 0 until count) {
                    val rObj = routesArr.getJSONObject(i)
                    val distance = rObj.optDouble("distance", 0.0)
                    val duration = rObj.optDouble("duration", 60.0).toInt().coerceAtLeast(30)
                    val geom = rObj.optJSONObject("geometry")?.optJSONArray("coordinates") ?: continue
                    val points = ArrayList<RoutePoint>(geom.length())
                    for (pIdx in 0 until geom.length()) {
                        val coord = geom.getJSONArray(pIdx)
                        points.add(RoutePoint(coord.getDouble(1), coord.getDouble(0)))
                    }
                    if (points.size < 2) continue

                    val instructions = mutableListOf<NavigationInstruction>()
                    val legs = rObj.optJSONArray("legs")
                    var remDist = distance
                    if (legs != null && legs.length() > 0) {
                        val steps = legs.getJSONObject(0).optJSONArray("steps")
                        if (steps != null) {
                            for (sIdx in 0 until steps.length()) {
                                val st = steps.getJSONObject(sIdx)
                                val stDist = st.optDouble("distance", 0.0)
                                val roadName = st.optString("name", "")
                                val maneuver = st.optJSONObject("maneuver")
                                val mType = maneuver?.optString("type", "") ?: ""
                                val mMod = maneuver?.optString("modifier", "") ?: ""
                                val (maneuverEnum, arAction) = translateOsrmManeuver(mType, mMod, destName)
                                val fullText = sanitizeArabicInstruction(arAction, roadName)
                                instructions.add(
                                    NavigationInstruction(
                                        text = fullText,
                                        maneuverType = maneuverEnum,
                                        distanceRemaining = remDist.coerceAtLeast(0.0),
                                        segmentDistance = stDist,
                                        streetName = sanitizeRoadName(roadName)
                                    )
                                )
                                remDist = (remDist - stDist).coerceAtLeast(0.0)
                            }
                        }
                    }
                    if (instructions.isEmpty()) {
                        instructions.add(
                            NavigationInstruction(
                                text = "انطلق نحو $destName",
                                maneuverType = ManeuverType.START,
                                distanceRemaining = distance,
                                segmentDistance = distance
                            )
                        )
                    }

                    parsed.add(
                        RouteAlternativeOption(
                            index = i,
                            label = when (i) {
                                0 -> "الأسرع"
                                1 -> "الأقصر"
                                else -> "البديل"
                            },
                            points = points,
                            instructions = instructions,
                            totalDistanceMeters = distance,
                            estimatedDurationSeconds = duration,
                            isOfflineEngine = false
                        )
                    )
                }

                // ضبط تسمية "الأقصر" إذا كان أحد البدائل أقصر مسافة بوضوح
                if (parsed.size >= 2) {
                    val shortestIdx = parsed.indices.minByOrNull { parsed[it].totalDistanceMeters } ?: 0
                    if (shortestIdx != 0) {
                        return parsed.mapIndexed { idx, opt ->
                            when {
                                idx == 0 -> opt.copy(label = "الأسرع")
                                idx == shortestIdx -> opt.copy(label = "الأقصر")
                                else -> opt.copy(label = "البديل")
                            }
                        }
                    }
                }
                if (parsed.isNotEmpty()) {
                    return parsed
                }
            } catch (_: Exception) {
                // Try fallback mirror
            } finally {
                runCatching { conn?.disconnect() }
            }
        }
        return emptyList()
    }

    private fun translateOsrmManeuver(type: String, modifier: String, destName: String): Pair<ManeuverType, String> {
        val m = modifier.lowercase()
        return when (type.lowercase()) {
            "depart" -> ManeuverType.START to "انطلق على المسار"
            "arrive" -> ManeuverType.DESTINATION to "وصلت إلى وجهتك: $destName"
            "roundabout", "rotary" -> ManeuverType.ROUNDABOUT to "ادخل الدوار واتخذ المخرج"
            else -> when {
                m.contains("sharp right") -> ManeuverType.SHARP_RIGHT to "انعطاف حاد إلى اليمين"
                m.contains("slight right") -> ManeuverType.SLIGHT_RIGHT to "انحرف قليلاً إلى اليمين"
                m.contains("right") -> ManeuverType.TURN_RIGHT to "انعطف يميناً"
                m.contains("sharp left") -> ManeuverType.SHARP_LEFT to "انعطاف حاد إلى اليسار"
                m.contains("slight left") -> ManeuverType.SLIGHT_LEFT to "انحرف قليلاً إلى اليسار"
                m.contains("left") -> ManeuverType.TURN_LEFT to "انعطف يساراً"
                m.contains("uturn") -> ManeuverType.U_TURN to "قم بالدوران للخلف"
                else -> ManeuverType.STRAIGHT to "تابع السير للأمام"
            }
        }
    }

    fun resolveRoadTapInfo(
        context: Context,
        tappedLat: Double,
        tappedLng: Double,
        targetLat: Double,
        targetLng: Double
    ): RoadTapInfo {
        val nearest = OfflineYemenGazetteer.nearestLandmark(context, tappedLat, tappedLng, maxMeters = 4_000.0)
        val streetLabel = nearest?.first ?: "طريق في نطاق المسار"
        val remMeters = HaversinePrecisionNavigator.distanceMeters(tappedLat, tappedLng, targetLat, targetLng)
        val remText = HaversinePrecisionNavigator.formatDistanceArabic(remMeters)
        val coordsText = String.format(Locale.US, "%.4f, %.4f", tappedLat, tappedLng)
        return RoadTapInfo(
            streetOrLandmarkName = streetLabel,
            remainingDistanceText = remText,
            coordinatesText = coordsText
        )
    }

    data class RouteProgressSnapshot(
        val progressFraction: Float,
        val remainingDistanceMeters: Double,
        val activeInstructionIndex: Int,
        val distanceToNextManeuverMeters: Double
    )

    fun computeRouteProgress(
        currentLat: Double,
        currentLon: Double,
        route: RouteAlternativeOption
    ): RouteProgressSnapshot {
        val pts = route.points
        if (pts.size < 2) {
            return RouteProgressSnapshot(0f, route.totalDistanceMeters, 0, route.totalDistanceMeters)
        }

        val cumDist = DoubleArray(pts.size)
        var totalPolylineDist = 0.0
        for (i in 0 until pts.lastIndex) {
            totalPolylineDist += HaversinePrecisionNavigator.distanceMeters(
                pts[i].lat, pts[i].lon, pts[i + 1].lat, pts[i + 1].lon
            )
            cumDist[i + 1] = totalPolylineDist
        }

        if (totalPolylineDist <= 1.0) {
            return RouteProgressSnapshot(1f, 0.0, route.instructions.lastIndex.coerceAtLeast(0), 0.0)
        }

        var bestCrossDist = Double.MAX_VALUE
        var bestTraveledDist = 0.0

        for (i in 0 until pts.lastIndex) {
            val a = pts[i]
            val b = pts[i + 1]
            val segLen = cumDist[i + 1] - cumDist[i]
            if (segLen <= 0.1) continue

            val along = HaversinePrecisionNavigator.alongTrackDistance(
                currentLat, currentLon, a.lat, a.lon, b.lat, b.lon
            ).coerceIn(0.0, segLen)

            val bearing = HaversinePrecisionNavigator.initialBearing(a.lat, a.lon, b.lat, b.lon)
            val proj = HaversinePrecisionNavigator.destinationPoint(a.lat, a.lon, bearing, along)
            val distToSeg = HaversinePrecisionNavigator.distanceMeters(currentLat, currentLon, proj.first, proj.second)

            if (distToSeg < bestCrossDist) {
                bestCrossDist = distToSeg
                bestTraveledDist = cumDist[i] + along
            }
        }

        val fraction = (bestTraveledDist / totalPolylineDist).toFloat().coerceIn(0f, 1f)
        val remainingMeters = (totalPolylineDist - bestTraveledDist).coerceAtLeast(0.0)

        var activeIdx = 0
        var distToNext = remainingMeters
        if (route.instructions.isNotEmpty()) {
            var accStepDist = 0.0
            for (idx in route.instructions.indices) {
                val seg = route.instructions[idx].segmentDistance.coerceAtLeast(0.0)
                accStepDist += seg
                if (bestTraveledDist <= accStepDist || idx == route.instructions.lastIndex) {
                    activeIdx = idx
                    distToNext = (accStepDist - bestTraveledDist).coerceAtLeast(0.0)
                    break
                }
            }
        }

        return RouteProgressSnapshot(
            progressFraction = fraction,
            remainingDistanceMeters = remainingMeters,
            activeInstructionIndex = activeIdx,
            distanceToNextManeuverMeters = distToNext
        )
    }
}
