package com.serviseyem.navigation

sealed class NavigationRouteResult {
    data class Success(
        val points: List<RoutePoint>,
        val instructions: List<NavigationInstruction>,
        val totalDistanceMeters: Double,
        val estimatedDurationSeconds: Int,
        val isOfflineEngine: Boolean = false,
        val modeLabel: String = "",
        val isApproximate: Boolean = false
    ) : NavigationRouteResult()

    data class Error(
        val message: String,
        val isOutOfRegion: Boolean = false,
        val directDistanceMeters: Double = 0.0
    ) : NavigationRouteResult()
}

data class RoutePoint(val lat: Double, val lon: Double)

data class NavigationInstruction(
    val text: String,
    val maneuverType: ManeuverType,
    val distanceRemaining: Double,
    val segmentDistance: Double,
    val streetName: String = "",
    val maneuverLat: Double = 0.0,
    val maneuverLon: Double = 0.0,
    val shapeIndex: Int = 0
)

enum class ManeuverType {
    START,
    STRAIGHT,
    SLIGHT_RIGHT,
    TURN_RIGHT,
    SHARP_RIGHT,
    SLIGHT_LEFT,
    TURN_LEFT,
    SHARP_LEFT,
    U_TURN,
    ROUNDABOUT,
    DESTINATION
}

enum class TravelMode(
    val labelAr: String,
    val emoji: String,
    val valhallaCosting: String,
    val osrmProfile: String,
    val defaultSpeedMps: Double
) {
    CAR("سيارة", "🚗", "auto", "driving", 11.11),
    MOTORCYCLE("دراجة نارية", "🏍️", "motorcycle", "driving", 9.8),
    WALK("مشي", "🚶", "pedestrian", "foot", 1.35)
}

enum class RoutePreference(val labelAr: String, val emoji: String) {
    EASIEST("الأسهل", "🛣️"),
    SHORTEST("الأقصر", "📏"),
    SIMPLEST("الأبسط", "⚡")
}

data class RouteAlternative(
    val id: String,
    val preference: RoutePreference,
    val labelAr: String,
    val summaryTag: String,
    val result: NavigationRouteResult.Success
)

sealed class AlternativeRoutesOutcome {
    data class Success(val alternatives: List<RouteAlternative>) : AlternativeRoutesOutcome()
    data class Error(
        val message: String,
        val isOutOfRegion: Boolean = false,
        val directDistanceMeters: Double = 0.0
    ) : AlternativeRoutesOutcome()
}

data class SavedRouteRecord(
    val id: String,
    val title: String,
    val startLat: Double,
    val startLng: Double,
    val targetLat: Double,
    val targetLng: Double,
    val travelMode: TravelMode,
    val preference: RoutePreference,
    val totalDistanceMeters: Double,
    val estimatedDurationSeconds: Int,
    val savedAtMillis: Long,
    val points: List<RoutePoint>,
    val instructions: List<NavigationInstruction>
)
