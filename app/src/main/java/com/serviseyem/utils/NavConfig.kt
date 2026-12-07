package com.serviseyem.utils

enum class MapEngineType {
    MAPLIBRE,
    LEAFLET
}

object NavConfig {
    const val VALHALLA_DEFAULT_URL = "https://github.com/maher202021/Vela2026/releases/download/yemen-valhalla-1/yemen_valhalla_tiles.zip"
    const val PLACES_DB_URL = ""
    const val PLACES_DB_SHA256 = ""
    const val PLACES_DB_REAL_MB = 26 // الحجم الفعلي الحقيقي الدقيق لحزمة التحميل المضغوطة 25.9 ميجابايت
    const val PLACES_DB_APPROX_MB = 26
    const val REGIONS_MANIFEST_URL = ""

    @Volatile
    var MAP_ENGINE: MapEngineType = MapEngineType.MAPLIBRE

    // خادم الخرائط المتجهة الحرة (OpenFreeMap) — لا يعتمد على openstreetmap.org المحظور
    const val OPENFREEMAP_LIBERTY_STYLE = "https://tiles.openfreemap.org/styles/liberty"
}
