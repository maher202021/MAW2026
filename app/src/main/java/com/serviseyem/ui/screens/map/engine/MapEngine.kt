package com.serviseyem.ui.screens.map.engine

enum class BaseStyle {
    STREETS,
    SATELLITE,
    TERRAIN
}

data class MapMarker(
    val id: String,
    val lat: Double,
    val lng: Double,
    val title: String,
    val kind: String,
    val subtitle: String = "",
    val badgeColor: String = "#00E5FF",
    val priority: Int = 0
)

data class RouteLine(
    val coords: List<Pair<Double, Double>>,
    val progressIndex: Int = 0,
    val approximate: Boolean = false,
    val destinationName: String = ""
)

data class UserPose(
    val lat: Double,
    val lng: Double,
    val bearing: Float = 0f,
    val speedKmh: Float = 0f,
    val accuracyM: Float? = null,
    val isReal: Boolean = true
)

interface MapEngineEvents {
    fun onMapReady() {}
    fun onLongPress(lat: Double, lng: Double) {}
    fun onTap(lat: Double, lng: Double) {}
    fun onMarkerClick(id: String, type: String) {}
    fun onUserGesture() {}
    fun onFatal(reason: String) {}
}

interface MapEngineController {
    fun zoomIn()
    fun zoomOut()
    fun flyTo(lat: Double, lng: Double, zoom: Double = 16.0, tilt: Double? = null)
    fun recenter(lat: Double, lng: Double, zoom: Double = 16.0, bearing: Double = 0.0, tilt: Double = 0.0)
    fun resetNorth()
    fun fitBounds(coords: List<Pair<Double, Double>>, paddingPx: Int = 90)
}
