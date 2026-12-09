package com.serviseyem.navigation

/**
 * Compatibility polyline6 decoder used by diagnostic tests and security regression checks.
 */
object ValhallaRoutingEngine {
    fun decodePolyline6(encoded: String): List<RoutePoint> {
        val cleaned = encoded.trim()
        if (cleaned.isEmpty()) return emptyList()
        val poly = ArrayList<RoutePoint>()
        var index = 0
        val len = cleaned.length
        var lat = 0
        var lng = 0

        try {
            while (index < len) {
                var b: Int
                var shift = 0
                var result = 0
                do {
                    if (index >= len) return emptyList()
                    val ch = cleaned[index++].code
                    if (ch < 63 || ch > 126) return emptyList()
                    b = ch - 63
                    result = result or ((b and 0x1f) shl shift)
                    shift += 5
                } while (b >= 0x20)
                val dlat = if ((result and 1) != 0) (result shr 1).inv() else result shr 1
                lat += dlat

                shift = 0
                result = 0
                do {
                    if (index >= len) return emptyList()
                    val ch = cleaned[index++].code
                    if (ch < 63 || ch > 126) return emptyList()
                    b = ch - 63
                    result = result or ((b and 0x1f) shl shift)
                    shift += 5
                } while (b >= 0x20)
                val dlng = if ((result and 1) != 0) (result shr 1).inv() else result shr 1
                lng += dlng

                val latDeg = lat / 1E6
                val lonDeg = lng / 1E6
                if (latDeg !in -90.0..90.0 || lonDeg !in -180.0..180.0) return emptyList()
                poly.add(RoutePoint(latDeg, lonDeg))
            }
        } catch (_: Exception) {
            return emptyList()
        }
        return poly
    }
}
