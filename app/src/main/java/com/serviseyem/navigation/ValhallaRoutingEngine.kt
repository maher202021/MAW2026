package com.serviseyem.navigation

import android.util.Log
import org.json.JSONArray
import org.json.JSONObject

/**
 * محرك حساب المسار الفعلي عبر Valhalla C++ مع فك تشفير Polyline6 والمناورات، أو الرجوع للمسار المباشر.
 */
internal object ValhallaRoutingEngine {

    /**
     * المسار الحقيقي المشتق من Valhalla C++ Engine (أحادي أو بدائل متعددة)
     */
    fun calculateValhallaOfflineRoute(
        bridge: ValhallaNativeBridge,
        startLat: Double,
        startLon: Double,
        endLat: Double,
        endLon: Double,
        destinationName: String,
        travelMode: TravelMode = TravelMode.CAR
    ): NavigationRouteResult {
        val list = calculateValhallaOfflineAlternatives(bridge, startLat, startLon, endLat, endLon, destinationName, travelMode)
        return list.firstOrNull()?.result
            ?: throw IllegalStateException("Valhalla returned no usable trip")
    }

    fun calculateValhallaOfflineAlternatives(
        bridge: ValhallaNativeBridge,
        startLat: Double,
        startLon: Double,
        endLat: Double,
        endLon: Double,
        destinationName: String,
        travelMode: TravelMode = TravelMode.CAR
    ): List<RouteAlternative> {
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
            put("costing", travelMode.valhallaCosting)
            put("alternates", 2)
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

        val parsedTrips = ArrayList<NavigationRouteResult.Success>(3)
        parseValhallaTrip(
            tripObj = responseObj.getJSONObject("trip"),
            endLat = endLat,
            endLon = endLon,
            destinationName = destinationName,
            travelMode = travelMode
        )?.let { parsedTrips.add(it) }

        val altsArr = responseObj.optJSONArray("alternates")
        if (altsArr != null) {
            for (i in 0 until altsArr.length()) {
                val altTrip = altsArr.optJSONObject(i)?.optJSONObject("trip") ?: continue
                parseValhallaTrip(
                    tripObj = altTrip,
                    endLat = endLat,
                    endLon = endLon,
                    destinationName = destinationName,
                    travelMode = travelMode
                )?.let { parsedTrips.add(it) }
            }
        }
        return rankAlternatives(parsedTrips)
    }

    private fun parseValhallaTrip(
        tripObj: JSONObject,
        endLat: Double,
        endLon: Double,
        destinationName: String,
        travelMode: TravelMode
    ): NavigationRouteResult.Success? {
        val summaryObj = tripObj.optJSONObject("summary")
        val totalDistanceKm = summaryObj?.optDouble("length", 0.0) ?: 0.0
        val totalDurationSec = summaryObj?.optInt("time", 60) ?: 60

        val legsArray = tripObj.optJSONArray("legs") ?: return null
        if (legsArray.length() == 0) return null

        val firstLeg = legsArray.getJSONObject(0)
        val shapeEncoded = firstLeg.optString("shape", "")
        val decodedPoints = decodePolyline6(shapeEncoded)
        if (decodedPoints.size < 2) return null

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
                } else ""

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
            modeLabel = "ملاحة أوفلاين (${travelMode.labelAr})"
        )
    }

    /**
     * مسار حقيقي متتبع للشوارع عبر OSRM عند توفر الإنترنت (مع بدائل متعددة الأسهل/الأقصر/الأبسط)
     */
    fun calculateOsrmOnlineRoute(
        startLat: Double,
        startLon: Double,
        endLat: Double,
        endLon: Double,
        destinationName: String,
        travelMode: TravelMode = TravelMode.CAR
    ): NavigationRouteResult? {
        return calculateOsrmOnlineAlternatives(
            startLat, startLon, endLat, endLon, destinationName, travelMode
        ).firstOrNull()?.result
    }

    fun calculateOsrmOnlineAlternatives(
        startLat: Double,
        startLon: Double,
        endLat: Double,
        endLon: Double,
        destinationName: String,
        travelMode: TravelMode = TravelMode.CAR
    ): List<RouteAlternative> {
        val mirrors = if (travelMode == TravelMode.WALK) {
            listOf(
                "https://routing.openstreetmap.de/routed-foot/route/v1/foot/$startLon,$startLat;$endLon,$endLat?overview=full&geometries=polyline6&steps=true&alternatives=true" to false,
                "https://router.project-osrm.org/route/v1/foot/$startLon,$startLat;$endLon,$endLat?overview=full&geometries=polyline6&steps=true&alternatives=true" to true
            )
        } else {
            listOf(
                "https://router.project-osrm.org/route/v1/driving/$startLon,$startLat;$endLon,$endLat?overview=full&geometries=polyline6&steps=true&alternatives=true" to false,
                "https://routing.openstreetmap.de/routed-car/route/v1/driving/$startLon,$startLat;$endLon,$endLat?overview=full&geometries=polyline6&steps=true&alternatives=true" to false
            )
        }
        for ((mirrorUrl, needsWalkSpeedAdjust) in mirrors) {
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

                val parsed = ArrayList<NavigationRouteResult.Success>(routes.length())
                for (rIdx in 0 until routes.length().coerceAtMost(3)) {
                    val route = routes.getJSONObject(rIdx)
                    val totalDistM = route.optDouble("distance", 0.0)
                    val rawDurSec = route.optDouble("duration", 60.0).toInt().coerceAtLeast(30)
                    val adjustedDurSec = when (travelMode) {
                        TravelMode.WALK -> if (needsWalkSpeedAdjust) (totalDistM / TravelMode.WALK.defaultSpeedMps).toInt().coerceAtLeast(60) else rawDurSec
                        TravelMode.MOTORCYCLE -> (rawDurSec * 0.85).toInt().coerceAtLeast(45)
                        TravelMode.CAR -> rawDurSec
                    }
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

                    parsed.add(
                        NavigationRouteResult.Success(
                            points = points,
                            instructions = instructions,
                            totalDistanceMeters = totalDistM,
                            estimatedDurationSeconds = adjustedDurSec,
                            isOfflineEngine = false,
                            modeLabel = "ملاحة شوارع حية (${travelMode.labelAr})"
                        )
                    )
                }
                if (parsed.isNotEmpty()) {
                    return rankAlternatives(parsed)
                }
            } catch (e: Exception) {
                Log.w("ValhallaRoutingEngine", "OSRM mirror error ($mirrorUrl): ${e.message}")
            } finally {
                conn?.disconnect()
            }
        }
        return emptyList()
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
        destinationName: String,
        travelMode: TravelMode = TravelMode.CAR
    ): NavigationRouteResult {
        return calculateBasicDirectAlternatives(startLat, startLon, endLat, endLon, destinationName, travelMode).first().result
    }

    fun calculateBasicDirectAlternatives(
        startLat: Double,
        startLon: Double,
        endLat: Double,
        endLon: Double,
        destinationName: String,
        travelMode: TravelMode = TravelMode.CAR
    ): List<RouteAlternative> {
        val streetAlts = tryStreetGraphAlternatives(startLat, startLon, endLat, endLon, destinationName, travelMode)
        if (streetAlts.isNotEmpty()) return streetAlts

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

        val durationSeconds = (directDistance / travelMode.defaultSpeedMps).toInt().coerceAtLeast(60)
        val res = NavigationRouteResult.Success(
            points = directPoints,
            instructions = basicInstructions,
            totalDistanceMeters = directDistance,
            estimatedDurationSeconds = durationSeconds,
            isOfflineEngine = true,
            modeLabel = "مسار مباشر (${travelMode.labelAr})",
            isApproximate = true
        )
        return listOf(
            RouteAlternative(
                id = "direct_0",
                preference = RoutePreference.SHORTEST,
                labelAr = RoutePreference.SHORTEST.labelAr,
                summaryTag = "المسار الأقصر",
                result = res
            )
        )
    }

    private data class GraphEdge(
        val to: Int,
        val distM: Double,
        val streetName: String,
        val isHighway: Boolean
    )

    private fun tryStreetGraphAlternatives(
        startLat: Double,
        startLon: Double,
        endLat: Double,
        endLon: Double,
        destinationName: String,
        travelMode: TravelMode
    ): List<RouteAlternative> {
        val cityKeys = listOf("صنعاء", "عدن", "تعز", "الحديدة", "إب", "المكلا", "مأرب", "ذمار")
        val allSegments = cityKeys.flatMap {
            com.serviseyem.ui.screens.map.components.getCityRoads(it)
        }
        if (allSegments.isEmpty()) return emptyList()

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

        for (seg in allSegments) {
            if (seg.points.size < 2) continue
            for (i in 0 until seg.points.size - 1) {
                val p1 = seg.points[i]
                val p2 = seg.points[i + 1]
                val u = getOrAddNode(p1.first, p1.second)
                val v = getOrAddNode(p2.first, p2.second)
                val d = HaversinePrecisionNavigator.distanceMeters(p1.first, p1.second, p2.first, p2.second)
                if (u != v && d > 1.0) {
                    adj[u]?.add(GraphEdge(v, d, seg.name, seg.isHighway))
                    adj[v]?.add(GraphEdge(u, d, seg.name, seg.isHighway))
                }
            }
        }

        for (i in nodes.indices) {
            for (j in i + 1 until nodes.size) {
                val d = HaversinePrecisionNavigator.distanceMeters(
                    nodes[i].first, nodes[i].second, nodes[j].first, nodes[j].second
                )
                if (d in 1.0..650.0 && adj[i]?.none { it.to == j } == true) {
                    adj[i]?.add(GraphEdge(j, d * 1.15, "تقاطع رئيسي", false))
                    adj[j]?.add(GraphEdge(i, d * 1.15, "تقاطع رئيسي", false))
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
            return emptyList()
        }

        fun runDijkstra(
            penalizedEdges: Set<Long>,
            weightFn: (GraphEdge, Int, Int) -> Double
        ): Pair<NavigationRouteResult.Success, Set<Long>>? {
            val cost = DoubleArray(nodes.size) { Double.MAX_VALUE }
            val realDist = DoubleArray(nodes.size) { 0.0 }
            val prevNode = IntArray(nodes.size) { -1 }
            val prevStreet = arrayOfNulls<String>(nodes.size)
            cost[startNode] = 0.0

            val pq = java.util.PriorityQueue<Pair<Int, Double>>(compareBy { it.second })
            pq.add(startNode to 0.0)
            while (pq.isNotEmpty()) {
                val (u, c) = pq.poll() ?: break
                if (c > cost[u]) continue
                if (u == endNode) break
                val edges = adj[u] ?: continue
                for (e in edges) {
                    val key = edgeKey(u, e.to)
                    val mult = if (key in penalizedEdges) 1.85 else 1.0
                    val nc = c + weightFn(e, u, e.to) * mult
                    if (nc < cost[e.to]) {
                        cost[e.to] = nc
                        realDist[e.to] = realDist[u] + e.distM
                        prevNode[e.to] = u
                        prevStreet[e.to] = e.streetName
                        pq.add(e.to to nc)
                    }
                }
            }

            if (cost[endNode] == Double.MAX_VALUE) return null
            val nodePath = ArrayList<Int>()
            var cur = endNode
            while (cur != -1) {
                nodePath.add(cur)
                cur = prevNode[cur]
            }
            nodePath.reverse()
            if (nodePath.size < 2) return null

            val totalNetworkDist = startSnapDist + realDist[endNode] + endSnapDist
            if (totalNetworkDist > directDist * 2.5 && directDist > 500.0) return null

            val usedEdgeKeys = HashSet<Long>(nodePath.size)
            val routePoints = ArrayList<RoutePoint>(nodePath.size + 2)
            routePoints.add(RoutePoint(startLat, startLon))
            for (k in nodePath.indices) {
                val nid = nodePath[k]
                routePoints.add(RoutePoint(nodes[nid].first, nodes[nid].second))
                if (k > 0) usedEdgeKeys.add(edgeKey(nodePath[k - 1], nid))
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
                val stName = (prevStreet[toId] ?: "الطريق الرئيسي").takeIf { it != "تقاطع رئيسي" }
                    ?: lastStreet.ifBlank { "الطريق الرئيسي" }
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

            val speedMps = when (travelMode) {
                TravelMode.WALK -> TravelMode.WALK.defaultSpeedMps
                TravelMode.MOTORCYCLE -> 8.6
                TravelMode.CAR -> 9.72
            }
            val durationSeconds = (totalNetworkDist / speedMps).toInt().coerceAtLeast(60)
            val result = NavigationRouteResult.Success(
                points = routePoints,
                instructions = instructions,
                totalDistanceMeters = totalNetworkDist,
                estimatedDurationSeconds = durationSeconds,
                isOfflineEngine = true,
                modeLabel = "شبكة شوارع اليمن (${travelMode.labelAr})"
            )
            return result to usedEdgeKeys
        }

        val candidates = ArrayList<NavigationRouteResult.Success>(3)
        val penalized = HashSet<Long>()

        // 1) الأقصر مسافة
        runDijkstra(emptySet()) { e, _, _ -> e.distM }?.let { (res, edges) ->
            candidates.add(res)
            if (edges.size > 2) penalized.addAll(edges.drop(1).dropLast(1))
        }
        // 2) الأسهل (يفضل الشوارع الرئيسية الواسعة)
        runDijkstra(emptySet()) { e, _, _ ->
            if (e.isHighway) e.distM * 0.72 else e.distM * 1.32
        }?.let { (res, edges) ->
            candidates.add(res)
            if (edges.size > 2) penalized.addAll(edges.drop(1).dropLast(1))
        }
        // 3) الأبسط / بديل متفرع
        runDijkstra(penalized) { e, _, _ ->
            e.distM + if (e.streetName == "تقاطع رئيسي") 120.0 else 0.0
        }?.let { (res, _) ->
            candidates.add(res)
        }

        return rankAlternatives(candidates)
    }

    private fun edgeKey(a: Int, b: Int): Long {
        val lo = minOf(a, b).toLong()
        val hi = maxOf(a, b).toLong()
        return (lo shl 32) or (hi and 0xFFFFFFFFL)
    }

    private fun routeSignature(points: List<RoutePoint>): String {
        val step = (points.size / 6).coerceAtLeast(1)
        return points.filterIndexed { idx, _ -> idx % step == 0 || idx == points.lastIndex }
            .joinToString("|") { "%.3f,%.3f".format(java.util.Locale.US, it.lat, it.lon) }
    }

    fun rankAlternatives(raw: List<NavigationRouteResult.Success>): List<RouteAlternative> {
        if (raw.isEmpty()) return emptyList()
        val unique = raw.distinctBy { routeSignature(it.points) }
        val shortest = unique.minByOrNull { it.totalDistanceMeters } ?: unique.first()
        val easiest = unique.minByOrNull { it.estimatedDurationSeconds } ?: unique.first()
        val simplest = unique.minByOrNull { it.instructions.size * 1000.0 + it.totalDistanceMeters * 0.05 } ?: unique.last()

        val ordered = LinkedHashMap<RoutePreference, NavigationRouteResult.Success>()
        ordered[RoutePreference.EASIEST] = easiest
        if (routeSignature(shortest.points) != routeSignature(easiest.points)) {
            ordered[RoutePreference.SHORTEST] = shortest
        }
        if (unique.size >= 2) {
            val unused = unique.firstOrNull { cand ->
                val sig = routeSignature(cand.points)
                ordered.values.none { routeSignature(it.points) == sig }
            }
            if (unused != null) {
                ordered[RoutePreference.SIMPLEST] = unused
            } else if (!ordered.containsKey(RoutePreference.SHORTEST) && routeSignature(simplest.points) != routeSignature(easiest.points)) {
                ordered[RoutePreference.SIMPLEST] = simplest
            }
        }
        return ordered.entries.mapIndexed { idx, (pref, res) ->
            val tag = when (pref) {
                RoutePreference.EASIEST -> "طريق سلس وأسرع زمن"
                RoutePreference.SHORTEST -> "أقصر مسافة بالكيلومتر"
                RoutePreference.SIMPLEST -> "أقل منعطفات ومسار بديل"
            }
            RouteAlternative(
                id = "alt_${pref.name}_$idx",
                preference = pref,
                labelAr = pref.labelAr,
                summaryTag = tag,
                result = res
            )
        }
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
