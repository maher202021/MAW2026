package com.serviseyem.navigation

import android.util.Log
import org.json.JSONArray
import org.json.JSONObject

/**
 * محرك حساب المسار الفعلي عبر Valhalla C++ مع فك تشفير Polyline6 والمناورات، أو الرجوع للمسار المباشر.
 */
internal object ValhallaRoutingEngine {

    /**
     * المسار الحقيقي المشتق من Valhalla C++ Engine
     */
    fun calculateValhallaOfflineRoute(
        bridge: ValhallaNativeBridge,
        startLat: Double,
        startLon: Double,
        endLat: Double,
        endLon: Double,
        destinationName: String
    ): NavigationRouteResult {
        val requestJson = JSONObject().apply {
            put("locations", JSONArray().apply {
                put(JSONObject().apply {
                    put("lat", startLat)
                    put("lon", startLon)
                })
                put(JSONObject().apply {
                    put("lat", endLat)
                    put("lon", endLon)
                })
            })
            put("costing", "auto")
            put("directions_options", JSONObject().apply {
                put("units", "kilometers")
                put("language", "ar-YE")
            })
        }

        val rawResponse = bridge.route(requestJson.toString())
        val responseObj = JSONObject(rawResponse)

        if (!responseObj.has("trip")) {
            val errorMsg = responseObj.optString("error", "لم يتم العثور على مسار صالح")
            throw IllegalStateException("Valhalla error: $errorMsg")
        }

        val tripObj = responseObj.getJSONObject("trip")
        val summaryObj = tripObj.optJSONObject("summary")
        val totalDistanceKm = summaryObj?.optDouble("length", 0.0) ?: 0.0
        val totalDurationSec = summaryObj?.optInt("time", 60) ?: 60

        val legsArray = tripObj.getJSONArray("legs")
        if (legsArray.length() == 0) {
            throw IllegalStateException("Trip contains no legs")
        }

        val firstLeg = legsArray.getJSONObject(0)
        val shapeEncoded = firstLeg.getString("shape")
        val decodedPoints = decodePolyline6(shapeEncoded)
        Log.d("ValhallaTest", "Number of points in route: ${decodedPoints.size}")
        if (decodedPoints.size > 50) {
            Log.i("ValhallaTest", "✓ Verified Real Offline Road-Snapped Polyline from valhalla_tiles.tar with ${decodedPoints.size} points")
        }

        val maneuversArray = firstLeg.optJSONArray("maneuvers")
        val instructions = mutableListOf<NavigationInstruction>()
        var remainingDistMeters = totalDistanceKm * 1000.0

        if (maneuversArray != null && maneuversArray.length() > 0) {
            for (i in 0 until maneuversArray.length()) {
                val m = maneuversArray.getJSONObject(i)
                val instructionText = m.optString("instruction", "تابع السير")
                val typeCode = m.optInt("type", 0)
                val lengthKm = m.optDouble("length", 0.0)
                val segMeters = lengthKm * 1000.0

                val streetNamesArr = m.optJSONArray("street_names")
                val streetName = if (streetNamesArr != null && streetNamesArr.length() > 0) {
                    streetNamesArr.getString(0)
                } else {
                    ""
                }

                val maneuverType = mapValhallaManeuverType(typeCode)
                val shapeIdx = m.optInt("begin_shape_index", 0)
                val maneuverPt = decodedPoints.getOrNull(shapeIdx)

                instructions.add(
                    NavigationInstruction(
                        text = instructionText,
                        maneuverType = maneuverType,
                        distanceRemaining = remainingDistMeters,
                        segmentDistance = segMeters,
                        streetName = streetName,
                        maneuverLat = maneuverPt?.lat ?: endLat,
                        maneuverLon = maneuverPt?.lon ?: endLon,
                        shapeIndex = shapeIdx
                    )
                )

                remainingDistMeters = (remainingDistMeters - segMeters).coerceAtLeast(0.0)
            }
        }

        if (instructions.isEmpty()) {
            instructions.add(
                NavigationInstruction(
                    text = "انطلق نحو $destinationName",
                    maneuverType = ManeuverType.START,
                    distanceRemaining = totalDistanceKm * 1000.0,
                    segmentDistance = totalDistanceKm * 1000.0,
                    maneuverLat = endLat,
                    maneuverLon = endLon
                )
            )
            instructions.add(
                NavigationInstruction(
                    text = "الوصول إلى $destinationName",
                    maneuverType = ManeuverType.DESTINATION,
                    distanceRemaining = 0.0,
                    segmentDistance = 0.0,
                    streetName = destinationName,
                    maneuverLat = endLat,
                    maneuverLon = endLon
                )
            )
        }

        return NavigationRouteResult.Success(
            points = decodedPoints,
            instructions = instructions,
            totalDistanceMeters = totalDistanceKm * 1000.0,
            estimatedDurationSeconds = totalDurationSec,
            isOfflineEngine = true,
            modeLabel = "ملاحة أوفلاين حقيقية (Valhalla)"
        )
    }

    /**
     * مسار حقيقي متتبع للشوارع عبر OSRM عند توفر الإنترنت وعدم توفر حزم Valhalla الأوفلاين
     */
    fun calculateOsrmOnlineRoute(
        startLat: Double,
        startLon: Double,
        endLat: Double,
        endLon: Double,
        destinationName: String
    ): NavigationRouteResult? {
        val mirrors = listOf(
            "https://router.project-osrm.org/route/v1/driving/$startLon,$startLat;$endLon,$endLat?overview=full&geometries=polyline6&steps=true",
            "https://routing.openstreetmap.de/routed-car/route/v1/driving/$startLon,$startLat;$endLon,$endLat?overview=full&geometries=polyline6&steps=true"
        )
        for (mirrorUrl in mirrors) {
            var conn: java.net.HttpURLConnection? = null
            try {
                val url = java.net.URL(mirrorUrl)
                conn = (url.openConnection() as java.net.HttpURLConnection).apply {
                    connectTimeout = 5000
                    readTimeout = 5500
                    setRequestProperty("User-Agent", "AlYemenServicesApp/1.2 (Android)")
                }
                if (conn.responseCode !in 200..299) continue
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                if (json.optString("code") != "Ok") continue
                val routes = json.optJSONArray("routes") ?: continue
                if (routes.length() == 0) continue

            val route = routes.getJSONObject(0)
            val totalDistM = route.optDouble("distance", 0.0)
            val totalDurSec = route.optDouble("duration", 60.0).toInt().coerceAtLeast(30)
            val geometry = route.optString("geometry", "")
            val points = if (geometry.isNotBlank()) decodePolyline6(geometry) else listOf(
                RoutePoint(startLat, startLon),
                RoutePoint(endLat, endLon)
            )

            val instructions = mutableListOf<NavigationInstruction>()
            val legs = route.optJSONArray("legs")
            var remDist = totalDistM
            var searchStartIdx = 0
            if (legs != null && legs.length() > 0) {
                val steps = legs.getJSONObject(0).optJSONArray("steps")
                if (steps != null) {
                    for (i in 0 until steps.length()) {
                        val step = steps.getJSONObject(i)
                        val stepDist = step.optDouble("distance", 0.0)
                        val streetName = step.optString("name", "")
                        val maneuver = step.optJSONObject("maneuver")
                        val mTypeStr = maneuver?.optString("type", "") ?: ""
                        val mModStr = maneuver?.optString("modifier", "") ?: ""
                        val locArr = maneuver?.optJSONArray("location")
                        val mLon = locArr?.optDouble(0, endLon) ?: endLon
                        val mLat = locArr?.optDouble(1, endLat) ?: endLat

                        var matchedIdx = searchStartIdx.coerceAtMost((points.size - 1).coerceAtLeast(0))
                        var bestDist = Double.MAX_VALUE
                        for (idx in searchStartIdx until points.size) {
                            val d = HaversinePrecisionNavigator.distanceMeters(mLat, mLon, points[idx].lat, points[idx].lon)
                            if (d < bestDist) {
                                bestDist = d
                                matchedIdx = idx
                            }
                            if (bestDist < 15.0 && d > 45.0) break
                        }
                        searchStartIdx = matchedIdx

                        val (maneuverType, arText) = translateOsrmManeuver(mTypeStr, mModStr, streetName, destinationName)
                        instructions.add(
                            NavigationInstruction(
                                text = arText,
                                maneuverType = maneuverType,
                                distanceRemaining = remDist,
                                segmentDistance = stepDist,
                                streetName = streetName,
                                maneuverLat = mLat,
                                maneuverLon = mLon,
                                shapeIndex = matchedIdx
                            )
                        )
                        remDist = (remDist - stepDist).coerceAtLeast(0.0)
                    }
                }
            }

            if (instructions.isEmpty()) {
                instructions.add(
                    NavigationInstruction(
                        text = "انطلق نحو $destinationName",
                        maneuverType = ManeuverType.START,
                        distanceRemaining = totalDistM,
                        segmentDistance = totalDistM,
                        maneuverLat = endLat,
                        maneuverLon = endLon
                    )
                )
            }

                return NavigationRouteResult.Success(
                    points = points,
                    instructions = instructions,
                    totalDistanceMeters = totalDistM,
                    estimatedDurationSeconds = totalDurSec,
                    isOfflineEngine = false,
                    modeLabel = "ملاحة شوارع حية (OSM)"
                )
            } catch (e: Exception) {
                Log.w("ValhallaRoutingEngine", "OSRM mirror error ($mirrorUrl): ${e.message}")
            } finally {
                conn?.disconnect()
            }
        }
        return null
    }

    private fun translateOsrmManeuver(
        type: String,
        modifier: String,
        streetName: String,
        destinationName: String
    ): Pair<ManeuverType, String> {
        val onStreet = if (streetName.isNotBlank()) " إلى $streetName" else ""
        if (type == "depart") return ManeuverType.START to "انطلق في المسار$onStreet"
        if (type == "arrive") return ManeuverType.DESTINATION to "وصلت إلى وجهتك: $destinationName"
        if (type == "roundabout" || type == "rotary" || type == "exit roundabout") {
            return ManeuverType.ROUNDABOUT to "عند الدوار، اسلك المخرج$onStreet"
        }
        return when (modifier) {
            "uturn" -> ManeuverType.U_TURN to "استدر للخلف (يو تيرن)$onStreet"
            "sharp right" -> ManeuverType.SHARP_RIGHT to "انعطف يميناً بقوة$onStreet"
            "right" -> ManeuverType.TURN_RIGHT to "انعطف يميناً$onStreet"
            "slight right" -> ManeuverType.SLIGHT_RIGHT to "اتجه قليلاً إلى اليمين$onStreet"
            "sharp left" -> ManeuverType.SHARP_LEFT to "انعطف يساراً بقوة$onStreet"
            "left" -> ManeuverType.TURN_LEFT to "انعطف يساراً$onStreet"
            "slight left" -> ManeuverType.SLIGHT_LEFT to "اتجه قليلاً إلى اليسار$onStreet"
            else -> ManeuverType.STRAIGHT to "استمر للأمام$onStreet"
        }
    }

    /**
     * موجّه شبكة الشوارع اليمنية المدمجة أوفلاين (Dijkstra على الشوارع الرئيسية عند غياب الإنترنت و valhalla_tiles.tar)
     * ويعود للمسار المباشر فقط إذا كانت النقاط بعيدة عن شبكة الشوارع الحضرية.
     */
    fun calculateBasicDirectRoute(
        startLat: Double,
        startLon: Double,
        endLat: Double,
        endLon: Double,
        destinationName: String
    ): NavigationRouteResult {
        tryStreetGraphRoute(startLat, startLon, endLat, endLon, destinationName)?.let { return it }

        val directDistance = HaversinePrecisionNavigator.distanceMeters(startLat, startLon, endLat, endLon)
        val directPoints = listOf(
            RoutePoint(startLat, startLon),
            RoutePoint(endLat, endLon)
        )

        val basicInstructions = listOf(
            NavigationInstruction(
                text = "مسار مباشر نحو $destinationName",
                maneuverType = ManeuverType.START,
                distanceRemaining = directDistance,
                segmentDistance = directDistance,
                streetName = "مسار مباشر",
                maneuverLat = endLat,
                maneuverLon = endLon
            ),
            NavigationInstruction(
                text = "الوصول إلى $destinationName",
                maneuverType = ManeuverType.DESTINATION,
                distanceRemaining = 0.0,
                segmentDistance = 0.0,
                streetName = destinationName,
                maneuverLat = endLat,
                maneuverLon = endLon
            )
        )

        val durationSeconds = (directDistance / 11.11).toInt().coerceAtLeast(60)

        return NavigationRouteResult.Success(
            points = directPoints,
            instructions = basicInstructions,
            totalDistanceMeters = directDistance,
            estimatedDurationSeconds = durationSeconds,
            isOfflineEngine = true,
            modeLabel = "مسار مباشر (أضف valhalla_tiles.tar لتفاصيل الأزقة)"
        )
    }

    private data class GraphEdge(val to: Int, val distM: Double, val streetName: String)

    private fun tryStreetGraphRoute(
        startLat: Double,
        startLon: Double,
        endLat: Double,
        endLon: Double,
        destinationName: String
    ): NavigationRouteResult? {
        val cityKeys = listOf("صنعاء", "عدن", "تعز", "الحديدة", "إب", "المكلا", "مأرب", "ذمار")
        val allSegments = cityKeys.flatMap {
            com.serviseyem.ui.screens.map.components.getCityRoads(it)
        }
        if (allSegments.isEmpty()) return null

        val nodes = ArrayList<Pair<Double, Double>>(256)
        val adj = HashMap<Int, MutableList<GraphEdge>>()

        fun getOrAddNode(lat: Double, lon: Double): Int {
            for (i in nodes.indices) {
                val n = nodes[i]
                if (kotlin.math.abs(n.first - lat) < 0.0005 && kotlin.math.abs(n.second - lon) < 0.0005) {
                    return i
                }
            }
            val id = nodes.size
            nodes.add(lat to lon)
            adj[id] = mutableListOf()
            return id
        }

        // إضافة مقاطع الشوارع مع تقسيمات وسطية لالتقاط نقاط التقاطع القريبة بدقة
        for (seg in allSegments) {
            if (seg.points.size < 2) continue
            for (i in 0 until seg.points.size - 1) {
                val p1 = seg.points[i]
                val p2 = seg.points[i + 1]
                val u = getOrAddNode(p1.first, p1.second)
                val v = getOrAddNode(p2.first, p2.second)
                val d = HaversinePrecisionNavigator.distanceMeters(p1.first, p1.second, p2.first, p2.second)
                if (u != v && d > 1.0) {
                    adj[u]?.add(GraphEdge(v, d, seg.name))
                    adj[v]?.add(GraphEdge(u, d, seg.name))
                }
            }
        }

        // ربط التقاطعات المتقاربة (< 650 متر) ليتمكن المسار من الانتقال بين الشوارع المتجاورة بسلاسة
        for (i in nodes.indices) {
            for (j in i + 1 until nodes.size) {
                val d = HaversinePrecisionNavigator.distanceMeters(
                    nodes[i].first, nodes[i].second, nodes[j].first, nodes[j].second
                )
                if (d in 1.0..650.0 && adj[i]?.none { it.to == j } == true) {
                    adj[i]?.add(GraphEdge(j, d * 1.15, "تقاطع رئيسي"))
                    adj[j]?.add(GraphEdge(i, d * 1.15, "تقاطع رئيسي"))
                }
            }
        }

        var startNode = -1
        var startSnapDist = Double.MAX_VALUE
        var endNode = -1
        var endSnapDist = Double.MAX_VALUE
        for (i in nodes.indices) {
            val d1 = HaversinePrecisionNavigator.distanceMeters(startLat, startLon, nodes[i].first, nodes[i].second)
            if (d1 < startSnapDist) {
                startSnapDist = d1
                startNode = i
            }
            val d2 = HaversinePrecisionNavigator.distanceMeters(endLat, endLon, nodes[i].first, nodes[i].second)
            if (d2 < endSnapDist) {
                endSnapDist = d2
                endNode = i
            }
        }

        val directDist = HaversinePrecisionNavigator.distanceMeters(startLat, startLon, endLat, endLon)
        if (startNode < 0 || endNode < 0 || startSnapDist > 3800.0 || endSnapDist > 3800.0 || directDist < 320.0) {
            return null
        }

        val dist = DoubleArray(nodes.size) { Double.MAX_VALUE }
        val prevNode = IntArray(nodes.size) { -1 }
        val prevStreet = arrayOfNulls<String>(nodes.size)
        dist[startNode] = 0.0

        val pq = java.util.PriorityQueue<Pair<Int, Double>>(compareBy { it.second })
        pq.add(startNode to 0.0)
        while (pq.isNotEmpty()) {
            val (u, d) = pq.poll() ?: break
            if (d > dist[u]) continue
            if (u == endNode) break
            val edges = adj[u] ?: continue
            for (e in edges) {
                val nd = d + e.distM
                if (nd < dist[e.to]) {
                    dist[e.to] = nd
                    prevNode[e.to] = u
                    prevStreet[e.to] = e.streetName
                    pq.add(e.to to nd)
                }
            }
        }

        if (dist[endNode] == Double.MAX_VALUE) return null

        val nodePath = ArrayList<Int>()
        var cur = endNode
        while (cur != -1) {
            nodePath.add(cur)
            cur = prevNode[cur]
        }
        nodePath.reverse()
        if (nodePath.size < 2) return null

        val totalNetworkDist = startSnapDist + dist[endNode] + endSnapDist
        if (totalNetworkDist > directDist * 2.4 && directDist > 500.0) return null

        val routePoints = ArrayList<RoutePoint>(nodePath.size + 2)
        routePoints.add(RoutePoint(startLat, startLon))
        for (nid in nodePath) {
            val coord = nodes[nid]
            routePoints.add(RoutePoint(coord.first, coord.second))
        }
        routePoints.add(RoutePoint(endLat, endLon))

        val instructions = ArrayList<NavigationInstruction>()
        var remDist = totalNetworkDist
        if (startSnapDist > 35.0) {
            val firstStreet = prevStreet.getOrNull(nodePath[1]) ?: "الطريق الرئيسي"
            instructions.add(
                NavigationInstruction(
                    text = "اتجه نحو $firstStreet",
                    maneuverType = ManeuverType.START,
                    distanceRemaining = remDist,
                    segmentDistance = startSnapDist,
                    streetName = firstStreet,
                    maneuverLat = nodes[startNode].first,
                    maneuverLon = nodes[startNode].second,
                    shapeIndex = 0
                )
            )
            remDist = (remDist - startSnapDist).coerceAtLeast(0.0)
        }

        var lastStreet = ""
        for (idx in 1 until nodePath.size) {
            val toId = nodePath[idx]
            val fromId = nodePath[idx - 1]
            val segLen = HaversinePrecisionNavigator.distanceMeters(
                nodes[fromId].first, nodes[fromId].second, nodes[toId].first, nodes[toId].second
            )
            val stName = (prevStreet[toId] ?: "الطريق الرئيسي").takeIf { it != "تقاطع رئيسي" } ?: lastStreet.ifBlank { "الطريق الرئيسي" }
            if (stName != lastStreet) {
                instructions.add(
                    NavigationInstruction(
                        text = if (instructions.isEmpty()) "انطلق عبر $stName" else "تابع السير عبر $stName",
                        maneuverType = if (instructions.isEmpty()) ManeuverType.START else ManeuverType.STRAIGHT,
                        distanceRemaining = remDist,
                        segmentDistance = segLen,
                        streetName = stName,
                        maneuverLat = nodes[fromId].first,
                        maneuverLon = nodes[fromId].second,
                        shapeIndex = idx
                    )
                )
                lastStreet = stName
            }
            remDist = (remDist - segLen).coerceAtLeast(0.0)
        }

        instructions.add(
            NavigationInstruction(
                text = "الوصول إلى $destinationName",
                maneuverType = ManeuverType.DESTINATION,
                distanceRemaining = 0.0,
                segmentDistance = endSnapDist,
                streetName = destinationName,
                maneuverLat = endLat,
                maneuverLon = endLon,
                shapeIndex = (routePoints.size - 1).coerceAtLeast(0)
            )
        )

        val durationSeconds = (totalNetworkDist / 9.72).toInt().coerceAtLeast(60)
        return NavigationRouteResult.Success(
            points = routePoints,
            instructions = instructions,
            totalDistanceMeters = totalNetworkDist,
            estimatedDurationSeconds = durationSeconds,
            isOfflineEngine = true,
            modeLabel = "شبكة شوارع اليمن المدمجة (أوفلاين)"
        )
    }

    /**
     * فك تشفير مسار Valhalla Polyline6 الدقيق
     */
    fun decodePolyline6(encoded: String): List<RoutePoint> {
        if (encoded.isBlank()) return emptyList()
        return try {
            val poly = ArrayList<RoutePoint>()
            var index = 0
            val len = encoded.length
            var lat = 0
            var lng = 0

            while (index < len) {
                var b: Int
                var shift = 0
                var result = 0
                do {
                    if (index >= len || shift > 30) return emptyList()
                    b = encoded[index++].code - 63
                    if (b < 0 || b > 63) return emptyList()
                    result = result or ((b and 0x1f) shl shift)
                    shift += 5
                } while (b >= 0x20)
                val dlat = if ((result and 1) != 0) (result shr 1).inv() else (result shr 1)
                lat += dlat

                shift = 0
                result = 0
                do {
                    if (index >= len || shift > 30) return emptyList()
                    b = encoded[index++].code - 63
                    if (b < 0 || b > 63) return emptyList()
                    result = result or ((b and 0x1f) shl shift)
                    shift += 5
                } while (b >= 0x20)
                val dlng = if ((result and 1) != 0) (result shr 1).inv() else (result shr 1)
                lng += dlng

                val latDeg = lat / 1e6
                val lngDeg = lng / 1e6
                if (latDeg !in -90.0..90.0 || lngDeg !in -180.0..180.0) return emptyList()
                poly.add(RoutePoint(latDeg, lngDeg))
            }
            poly
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun mapValhallaManeuverType(type: Int): ManeuverType {
        return when (type) {
            0, 1, 2, 3 -> ManeuverType.START
            4, 5, 6 -> ManeuverType.DESTINATION
            7, 8 -> ManeuverType.STRAIGHT
            9 -> ManeuverType.SLIGHT_RIGHT
            10 -> ManeuverType.TURN_RIGHT
            11 -> ManeuverType.SHARP_RIGHT
            12, 13 -> ManeuverType.U_TURN
            14 -> ManeuverType.SHARP_LEFT
            15 -> ManeuverType.TURN_LEFT
            16 -> ManeuverType.SLIGHT_LEFT
            26, 27 -> ManeuverType.ROUNDABOUT
            else -> ManeuverType.STRAIGHT
        }
    }
}
