package com.serviseyem.navigation

import android.content.Context
import android.graphics.PointF
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.serviseyem.ui.screens.map.engine.MapEngineController
import com.serviseyem.ui.screens.map.engine.MapLibreIconAtlas
import com.serviseyem.ui.screens.map.engine.MapLibreStyleHelper
import com.serviseyem.ui.screens.map.engine.YemenVectorGeoJsonBuilder
import com.serviseyem.utils.LocalTileServer
import com.serviseyem.utils.OfflineTileInterceptor
import com.serviseyem.utils.RoadHazard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillExtrusionLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.RasterLayer
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.android.style.sources.RasterSource
import org.maplibre.android.style.sources.TileSet
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

/**
 * شاشة الملاحة ثلاثية الأبعاد (MapLibre Native 3D):
 * - تفتح بثيم شوارع نهاري نظيف مشابة لخرائط جوجل وعلي بابا مع مباني 3D حقيقية وشوارع واضحة
 * - تدعم التبديل بين الشوارع النظيفة / الأقمار الصناعية الهجينة / الوضع الليلي
 * - مسار مضيء مشطور (مقطوع / متبقٍ) مع أسهم اتجاه متجهة وسهم مستخدم 3D متحرك مع البوصلة والسرعة
 */
@Composable
fun MapLibreNavigationView(
    userLat: Double,
    userLng: Double,
    hasValidUserGps: Boolean,
    headingDeg: Float,
    speedKmh: Float,
    targetLat: Double,
    targetLng: Double,
    targetName: String,
    routeCoords: List<Pair<Double, Double>>,
    alternativeRouteCoords: List<List<Pair<Double, Double>>> = emptyList(),
    routeProgressIndex: Int = 0,
    distanceToNextTurnMeters: Double = 999.0,
    corridorPois: List<CorridorPoi> = emptyList(),
    hazards: List<RoadHazard> = emptyList(),
    navMapStyle: String = "osm_streets",
    is3DMode: Boolean = true,
    isFollowingUser: Boolean = true,
    pickMode: Boolean = false,
    isHudCompact: Boolean = false,
    onFollowingChanged: (Boolean) -> Unit = {},
    onMapPicked: (Double, Double) -> Unit = { _, _ -> },
    onRoadTapped: (Double, Double) -> Unit = { _, _ -> },
    onAlternativeRouteTapped: (Int) -> Unit = {},
    onCorridorPoiTapped: (CorridorPoi) -> Unit = {},
    onTilesReady: () -> Unit = {},
    onControllerReady: (MapEngineController) -> Unit = {},
    onFatal: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val currentPickMode by rememberUpdatedState(pickMode)
    val currentOnPicked by rememberUpdatedState(onMapPicked)
    val currentOnRoadTap by rememberUpdatedState(onRoadTapped)
    val currentOnAltTap by rememberUpdatedState(onAlternativeRouteTapped)
    val currentOnCorridorTap by rememberUpdatedState(onCorridorPoiTapped)
    val currentOnFollowing by rememberUpdatedState(onFollowingChanged)
    val currentPois by rememberUpdatedState(corridorPois)

    var mapViewRef by remember { mutableStateOf<MapView?>(null) }
    var mapRef by remember { mutableStateOf<MapLibreMap?>(null) }
    var styleReady by remember { mutableStateOf(false) }
    var styleApplySeq by remember { mutableStateOf(0) }
    var lastTapMs by remember { mutableLongStateOf(0L) }

    val gpsInYemen = hasValidUserGps && YemenVectorGeoJsonBuilder.isInYemen(userLat, userLng)
    val startLat = when {
        gpsInYemen -> userLat
        routeCoords.isNotEmpty() -> routeCoords.first().first
        else -> targetLat
    }
    val startLng = when {
        gpsInYemen -> userLng
        routeCoords.isNotEmpty() -> routeCoords.first().second
        else -> targetLng
    }

    // تصدير وحدة التحكم المباشرة (+ / - / Recenter / Focus)
    LaunchedEffect(mapRef) {
        val m = mapRef ?: return@LaunchedEffect
        onControllerReady(
            object : MapEngineController {
                override fun zoomIn() {
                    m.animateCamera(CameraUpdateFactory.zoomBy(1.0), 220)
                }

                override fun zoomOut() {
                    m.animateCamera(CameraUpdateFactory.zoomBy(-1.0), 220)
                }

                override fun flyTo(lat: Double, lng: Double, zoom: Double, tilt: Double?) {
                    val pos = CameraPosition.Builder()
                        .target(LatLng(lat, lng))
                        .zoom(zoom.coerceIn(0.0, 22.0))
                        .apply { if (tilt != null) tilt(tilt) }
                        .build()
                    m.animateCamera(CameraUpdateFactory.newCameraPosition(pos), 600)
                }

                override fun recenter(lat: Double, lng: Double, zoom: Double, bearing: Double, tilt: Double) {
                    val pos = CameraPosition.Builder()
                        .target(LatLng(lat, lng))
                        .zoom(zoom.coerceIn(0.0, 22.0))
                        .bearing(bearing)
                        .tilt(tilt)
                        .build()
                    m.animateCamera(CameraUpdateFactory.newCameraPosition(pos), 750)
                }

                override fun resetNorth() {
                    val cur = m.cameraPosition
                    m.animateCamera(
                        CameraUpdateFactory.newCameraPosition(CameraPosition.Builder(cur).bearing(0.0).build()),
                        350
                    )
                }

                override fun fitBounds(coords: List<Pair<Double, Double>>, paddingPx: Int) {
                    if (coords.size < 2) return
                    val b = LatLngBounds.Builder()
                    coords.forEach { (la, lo) -> b.include(LatLng(la, lo)) }
                    runCatching { m.animateCamera(CameraUpdateFactory.newLatLngBounds(b.build(), paddingPx), 650) }
                }
            }
        )
    }

    DisposableEffect(lifecycleOwner, mapViewRef) {
        val mv = mapViewRef
        var didDestroy = false
        val observer = LifecycleEventObserver { _, event ->
            if (mv == null || didDestroy) return@LifecycleEventObserver
            runCatching {
                when (event) {
                    Lifecycle.Event.ON_START -> mv.onStart()
                    Lifecycle.Event.ON_RESUME -> mv.onResume()
                    Lifecycle.Event.ON_PAUSE -> mv.onPause()
                    Lifecycle.Event.ON_STOP -> mv.onStop()
                    Lifecycle.Event.ON_DESTROY -> {
                        didDestroy = true
                        mv.onDestroy()
                    }
                    else -> {}
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (!didDestroy) {
                didDestroy = true
                runCatching {
                    mv?.onPause()
                    mv?.onStop()
                    mv?.onDestroy()
                }
            }
        }
    }

    // تطبيق نمط الملاحة الفوري محلياً بدون انتظار أنماط خارجية قد تسبب تعليق الخريطة
    LaunchedEffect(mapRef, navMapStyle) {
        val m = mapRef ?: return@LaunchedEffect
        styleReady = false
        val isDark = navMapStyle == "night"
        val isSat = navMapStyle == "satellite_hybrid"
        val bgHex = when {
            isDark -> "#0F172A"
            isSat -> "#1E4D7B"
            else -> "#BBD9EC"
        }
        mapViewRef?.setBackgroundColor(android.graphics.Color.parseColor(bgHex))
        val baseStyleJson = MapLibreStyleHelper.buildBaseStyleJson(context, bgHex)

        m.setStyle(Style.Builder().fromJson(baseStyleJson)) { style ->
            MapLibreIconAtlas.registerAll(context, style)
            setupNavigationLayers(style, context, navMapStyle)
            styleReady = true
            styleApplySeq++
            onTilesReady()
        }
    }

    // تعبئة المعالم والشوارع والمباني 3D في الخلفية فور جاهزية الستايل (عند الموقع والوجهة)
    LaunchedEffect(styleApplySeq, startLat, startLng, targetLat, targetLng, navMapStyle) {
        if (!styleReady) return@LaunchedEffect
        val style = mapRef?.style ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect

        val isDark = navMapStyle == "night" || navMapStyle == "satellite_hybrid"

        val bundle = withContext(Dispatchers.Default) {
            val lmCenterLat = if (YemenVectorGeoJsonBuilder.isInYemen(targetLat, targetLng)) targetLat else startLat
            val lmCenterLng = if (YemenVectorGeoJsonBuilder.isInYemen(targetLat, targetLng)) targetLng else startLng
            val rawLm = YemenVectorGeoJsonBuilder.buildLandmarksGeoJson(context, lmCenterLat, lmCenterLng, 0.30)
            val lmBadged = MapLibreStyleHelper.attachLabelBadges(
                context = context,
                fc = rawLm,
                fontSizeSp = 11.5f,
                maxBadges = 120,
                pillStyle = true,
                pillBorderHex = if (isDark) "#38BDF8" else "#334155"
            )
            val startBlds = YemenVectorGeoJsonBuilder.buildBuildings3DGeoJson(context, startLat, startLng)
            val farFromTarget = HaversinePrecisionNavigator.distanceMeters(
                startLat, startLng, targetLat, targetLng
            ) > 1_500.0
            val blds = if (farFromTarget) {
                val targetBlds = YemenVectorGeoJsonBuilder.buildBuildings3DGeoJson(context, targetLat, targetLng)
                FeatureCollection.fromFeatures(
                    startBlds.features().orEmpty() + targetBlds.features().orEmpty()
                )
            } else {
                startBlds
            }
            val startLocalRoads = YemenVectorGeoJsonBuilder.buildLocalRoadDetailsGeoJson(startLat, startLng)
            val localRoads = if (farFromTarget) {
                val tgtLocal = YemenVectorGeoJsonBuilder.buildLocalRoadDetailsGeoJson(targetLat, targetLng)
                FeatureCollection.fromFeatures(
                    startLocalRoads.features().orEmpty() + tgtLocal.features().orEmpty()
                )
            } else {
                startLocalRoads
            }
            val rMids = MapLibreStyleHelper.buildRoadMidpointsGeoJson(
                context,
                YemenVectorGeoJsonBuilder.buildRoadsGeoJson(),
                darkMode = isDark
            )
            NavAssetBundle(lmBadged.first, lmBadged.second, blds, localRoads, rMids)
        }

        if (!style.isFullyLoaded) return@LaunchedEffect
        MapLibreStyleHelper.registerBitmaps(style, bundle.landmarkBitmaps)
        MapLibreStyleHelper.registerBitmaps(style, bundle.roadMidpoints.second)
        style.getSourceAs<GeoJsonSource>("nav-landmarks-src")?.setGeoJson(bundle.landmarks)
        style.getSourceAs<GeoJsonSource>("nav-buildings-3d-src")?.setGeoJson(bundle.buildings3d)
        style.getSourceAs<GeoJsonSource>("nav-local-roads-src")?.setGeoJson(bundle.localRoads)
        style.getSourceAs<GeoJsonSource>("nav-road-labels-src")?.setGeoJson(bundle.roadMidpoints.first)
    }

    // مزامنة المسار المقطوع والمتبقي + البدائل + الأسهم + المعالم على المسار + العوائق
    LaunchedEffect(styleApplySeq, routeCoords, alternativeRouteCoords, routeProgressIndex, targetName, corridorPois, hazards, navMapStyle) {
        if (!styleReady) return@LaunchedEffect
        val style = mapRef?.style ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect

        val bundle = withContext(Dispatchers.Default) {
            YemenVectorGeoJsonBuilder.buildRouteGeoJson(routeCoords, routeProgressIndex, targetName)
        }
        val altFc = withContext(Dispatchers.Default) {
            val feats = alternativeRouteCoords.mapIndexedNotNull { idx, pts ->
                if (pts.size < 2) null
                else Feature.fromGeometry(
                    LineString.fromLngLats(pts.map { (la, lo) -> Point.fromLngLat(lo, la) })
                ).apply { addNumberProperty("routeIndex", idx) }
            }
            FeatureCollection.fromFeatures(feats)
        }
        val (corridorFc, cBadges) = withContext(Dispatchers.Default) {
            val raw = YemenVectorGeoJsonBuilder.buildCorridorPoisGeoJson(corridorPois)
            val isDark = navMapStyle == "night" || navMapStyle == "satellite_hybrid"
            MapLibreStyleHelper.attachLabelBadges(
                context,
                raw,
                if (isDark) "#F8FAFC" else "#0F172A",
                if (isDark) "#0F172A" else "#FFFFFF",
                10.5f,
                maxBadges = 40
            )
        }
        val hazardsFc = withContext(Dispatchers.Default) {
            YemenVectorGeoJsonBuilder.buildHazardsGeoJson(hazards)
        }

        if (!style.isFullyLoaded) return@LaunchedEffect
        MapLibreStyleHelper.registerBitmaps(style, cBadges)
        style.getSourceAs<GeoJsonSource>("nav-alt-routes-src")?.setGeoJson(altFc)
        style.getSourceAs<GeoJsonSource>("nav-route-traveled-src")?.setGeoJson(bundle.traveled)
        style.getSourceAs<GeoJsonSource>("nav-route-remaining-src")?.setGeoJson(bundle.remaining)
        style.getSourceAs<GeoJsonSource>("nav-route-chevrons-src")?.setGeoJson(bundle.chevrons)
        style.getSourceAs<GeoJsonSource>("nav-route-dest-src")?.setGeoJson(bundle.destination)
        style.getSourceAs<GeoJsonSource>("nav-corridor-src")?.setGeoJson(corridorFc)
        style.getSourceAs<GeoJsonSource>("nav-hazards-src")?.setGeoJson(hazardsFc)
    }

    val quantizedHeading = ((headingDeg / 3f).toInt() * 3f + 360f) % 360f

    // تحديث سهم المستخدم 3D ونقطة الموقع الزرقاء/الخضراء فوراً
    LaunchedEffect(styleApplySeq, startLat, startLng, gpsInYemen, routeCoords.isNotEmpty(), quantizedHeading) {
        val style = mapRef?.style ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect
        val validInYemen = YemenVectorGeoJsonBuilder.isInYemen(startLat, startLng)
        if (!gpsInYemen && !validInYemen && routeCoords.isEmpty()) return@LaunchedEffect
        val arrowFc = YemenVectorGeoJsonBuilder.buildUserArrow3DGeoJson(startLat, startLng, quantizedHeading)
        val ptFc = YemenVectorGeoJsonBuilder.buildUserPointGeoJson(startLat, startLng)
        style.getSourceAs<GeoJsonSource>("nav-user-arrow-src")?.setGeoJson(arrowFc)
        style.getSourceAs<GeoJsonSource>("nav-user-pt-src")?.setGeoJson(ptFc)
        val dotHex = if (gpsInYemen) "#10B981" else "#2563EB"
        val iconId = if (gpsInYemen) MapLibreIconAtlas.ICON_USER_PUCK_GREEN else MapLibreIconAtlas.ICON_USER_PUCK
        style.getLayerAs<CircleLayer>("nav-user-dot-core-layer")?.setProperties(
            PropertyFactory.circleColor(dotHex)
        )
        style.getLayerAs<SymbolLayer>("nav-user-puck-layer")?.setProperties(
            PropertyFactory.iconImage(iconId)
        )
    }

    var lastCamLat by remember { mutableStateOf(0.0) }
    var lastCamLng by remember { mutableStateOf(0.0) }
    var lastCamHeading by remember { mutableStateOf(-999f) }
    var lastCamZoom by remember { mutableStateOf(0.0) }
    var lastCamTilt by remember { mutableStateOf(-1.0) }

    // تحريك الكاميرا بسلاسة عند تغيّر الموقع أو المنعطف دون تقطع
    LaunchedEffect(styleApplySeq, startLat, startLng, gpsInYemen, quantizedHeading, speedKmh, distanceToNextTurnMeters, is3DMode, isFollowingUser) {
        if (!styleReady) return@LaunchedEffect
        val m = mapRef ?: return@LaunchedEffect

        if (isFollowingUser && (gpsInYemen || routeCoords.isNotEmpty())) {
            val adaptiveZoom = when {
                distanceToNextTurnMeters < 200.0 -> 18.0
                speedKmh > 65f -> 16.4
                else -> 17.2
            }
            val tilt = if (is3DMode) 58.0 else 0.0
            val brg = if (is3DMode) quantizedHeading.toDouble() else 0.0
            val movedMeters = if (lastCamLat == 0.0 && lastCamLng == 0.0) 999.0
            else HaversinePrecisionNavigator.distanceMeters(lastCamLat, lastCamLng, startLat, startLng)
            val headDelta = kotlin.math.abs(quantizedHeading - lastCamHeading)
            val shouldAnimate = movedMeters >= 2.5 ||
                (is3DMode && headDelta >= 6f) ||
                kotlin.math.abs(adaptiveZoom - lastCamZoom) > 0.25 ||
                kotlin.math.abs(tilt - lastCamTilt) > 1.0

            if (shouldAnimate) {
                lastCamLat = startLat
                lastCamLng = startLng
                lastCamHeading = quantizedHeading
                lastCamZoom = adaptiveZoom
                lastCamTilt = tilt
                val camPos = CameraPosition.Builder()
                    .target(LatLng(startLat, startLng))
                    .zoom(adaptiveZoom)
                    .tilt(tilt)
                    .bearing(brg)
                    .build()
                m.animateCamera(CameraUpdateFactory.newCameraPosition(camPos), 650)
            }
        } else if (isFollowingUser && lastCamLat == 0.0) {
            lastCamLat = targetLat
            lastCamLng = targetLng
            val camPos = CameraPosition.Builder()
                .target(LatLng(targetLat, targetLng))
                .zoom(15.8)
                .tilt(if (is3DMode) 52.0 else 0.0)
                .build()
            m.animateCamera(CameraUpdateFactory.newCameraPosition(camPos), 650)
        }
    }

    // مزامنة بروز المباني 3D فوراً عند ضغط زر 2D/3D
    LaunchedEffect(styleApplySeq, is3DMode) {
        val m = mapRef ?: return@LaunchedEffect
        val cur = m.cameraPosition
        val targetTilt = if (is3DMode) 58.0 else 0.0
        if (kotlin.math.abs(cur.tilt - targetTilt) > 2.0) {
            m.animateCamera(
                CameraUpdateFactory.newCameraPosition(
                    CameraPosition.Builder(cur)
                        .tilt(targetTilt)
                        .bearing(if (is3DMode) headingDeg.toDouble() else 0.0)
                        .build()
                ),
                450
            )
        }
        m.style?.getLayer("nav-buildings-3d-layer")?.setProperties(
            PropertyFactory.visibility(if (is3DMode) Property.VISIBLE else Property.NONE)
        )
    }

    // مؤقت استئناف التتبع تلقائياً بعد 8 ثوانٍ إذا ترك المستخدم الشاشة بدون تحريك
    LaunchedEffect(isFollowingUser) {
        if (!isFollowingUser && !currentPickMode) {
            delay(8_000L)
            currentOnFollowing(true)
        }
    }

    // حارس فشل أقصى في حال عدم جاهزية MapLibre
    LaunchedEffect(styleReady) {
        if (!styleReady) {
            delay(6_500L)
            if (!styleReady) {
                onFatal("تعذر تهيئة محرك الملاحة MapLibre")
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                runCatching {
                    MapLibre.getInstance(ctx)
                    OfflineTileInterceptor.migrateCacheIfNeeded(ctx)
                    LocalTileServer.ensureStarted(ctx)
                    val opts = MapLibreMapOptions.createFromAttributes(ctx)
                        .textureMode(true)
                        .attributionEnabled(false)
                        .logoEnabled(false)
                        .compassEnabled(false)
                    MapView(ctx, opts).apply {
                        mapViewRef = this
                        val initBgHex = when (navMapStyle) {
                            "night" -> "#0F172A"
                            "satellite_hybrid" -> "#1E4D7B"
                            else -> "#BBD9EC"
                        }
                        setBackgroundColor(android.graphics.Color.parseColor(initBgHex))
                        onCreate(null)
                        onStart()
                        onResume()
                        getMapAsync { map ->
                            mapRef = map
                            map.uiSettings.apply {
                                isCompassEnabled = false
                                isLogoEnabled = false
                                isAttributionEnabled = false
                                isTiltGesturesEnabled = true
                                isRotateGesturesEnabled = true
                            }
                            map.setMinZoomPreference(0.0)
                            map.setMaxZoomPreference(22.0)
                            map.cameraPosition = CameraPosition.Builder()
                                .target(LatLng(startLat, startLng))
                                .zoom(17.2)
                                .tilt(if (is3DMode) 58.0 else 0.0)
                                .bearing(if (is3DMode) headingDeg.toDouble() else 0.0)
                                .build()

                            map.addOnCameraMoveStartedListener { reason ->
                                if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) {
                                    currentOnFollowing(false)
                                }
                            }

                            map.addOnMapClickListener { latLng ->
                                val now = android.os.SystemClock.elapsedRealtime()
                                if (now - lastTapMs < 300L) return@addOnMapClickListener true
                                lastTapMs = now

                                if (currentPickMode) {
                                    currentOnPicked(latLng.latitude, latLng.longitude)
                                    return@addOnMapClickListener true
                                }

                                val screenPt: PointF = map.projection.toScreenLocation(latLng)
                                val poiFeats = map.queryRenderedFeatures(screenPt, "nav-corridor-pins-layer")
                                if (poiFeats.isNotEmpty()) {
                                    val pid = poiFeats.first().getStringProperty("id").orEmpty()
                                    currentPois.firstOrNull { it.id == pid }?.let { poi ->
                                        currentOnCorridorTap(poi)
                                        return@addOnMapClickListener true
                                    }
                                }
                                val altFeats = map.queryRenderedFeatures(screenPt, "nav-alt-routes-layer")
                                if (altFeats.isNotEmpty()) {
                                    val idx = altFeats.first().getNumberProperty("routeIndex")?.toInt()
                                    if (idx != null) {
                                        currentOnAltTap(idx)
                                        return@addOnMapClickListener true
                                    }
                                }

                                currentOnRoadTap(latLng.latitude, latLng.longitude)
                                true
                            }
                        }
                    }
                }.getOrElse { err ->
                    onFatal(err.message ?: "Nav MapLibre error")
                    android.view.View(ctx)
                }
            }
        )

        Surface(
            shape = RoundedCornerShape(8.dp),
            color = Color(0x880F172A),
            border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.16f)),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 10.dp, bottom = if (isHudCompact) 174.dp else 228.dp)
        ) {
            Text(
                text = "© Esri • OSM",
                color = Color(0xFFE2E8F0),
                fontSize = 9.sp,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

private data class NavAssetBundle(
    val landmarks: FeatureCollection,
    val landmarkBitmaps: Map<String, android.graphics.Bitmap>,
    val buildings3d: FeatureCollection,
    val localRoads: FeatureCollection,
    val roadMidpoints: Pair<FeatureCollection, Map<String, android.graphics.Bitmap>>
)

private fun setupNavigationLayers(style: Style, context: Context, navMapStyle: String) {
    val emptyFc = FeatureCollection.fromFeatures(emptyList())
    val isDark = navMapStyle == "night"
    val isSat = navMapStyle == "satellite_hybrid"

    // 1) طبقة الأساس عبر LocalTileServer (شوارع Esri النظيفة / القمر الصناعي / الوضع الليلي + كاش وأوفلاين)
    val bucket = if (isSat) "sat" else "streets"
    val baseUrl = LocalTileServer.tileUrlTemplate(context, bucket, allowNetwork = true)
    style.addSource(RasterSource("nav-base-src", TileSet("2.2.0", baseUrl).apply { setMinZoom(0f); setMaxZoom(18f) }, 256))
    style.addLayer(
        RasterLayer("nav-base-layer", "nav-base-src").withProperties(
            PropertyFactory.rasterFadeDuration(0f),
            PropertyFactory.rasterBrightnessMax(if (isDark) 0.36f else 1.0f),
            PropertyFactory.rasterSaturation(if (isDark) -0.55f else 0.08f),
            PropertyFactory.rasterContrast(if (isDark) 0.15f else 0.05f),
            PropertyFactory.rasterOpacity(if (isSat || isDark) 1.0f else 0.72f)
        )
    )
    if (isSat) {
        val lUrl = LocalTileServer.tileUrlTemplate(context, "esri_labels", allowNetwork = true)
        style.addSource(RasterSource("nav-sat-labels-src", TileSet("2.2.0", lUrl).apply { setMinZoom(0f); setMaxZoom(18f) }, 256))
        style.addLayer(
            RasterLayer("nav-sat-labels-layer", "nav-sat-labels-src").withProperties(
                PropertyFactory.rasterFadeDuration(0f)
            )
        )
    }

    // حدائق ومساحات خضراء نظيفة مطابقة للتصميم (#DCE8D5)
    style.addSource(GeoJsonSource("nav-parks-src", YemenVectorGeoJsonBuilder.buildParksGeoJson()))
    style.addLayer(
        FillLayer("nav-parks-layer", "nav-parks-src").withProperties(
            PropertyFactory.fillColor(
                Expression.match(
                    Expression.get("kind"),
                    Expression.literal(if (isDark) "#064E3B" else "#DCE8D5"),
                    Expression.stop("water", Expression.literal(if (isDark) "#0C4A6E" else "#AADAFF"))
                )
            ),
            PropertyFactory.fillOpacity(if (isSat) 0.22f else 0.85f)
        )
    )

    // 2) شبكة الشوارع الفرعية والرئيسية بوضوح 3D (Casing + Core بيضاء مطابقة للتصميم)
    style.addSource(GeoJsonSource("nav-local-roads-src", emptyFc))
    style.addLayer(
        LineLayer("nav-local-roads-casing", "nav-local-roads-src").withProperties(
            PropertyFactory.lineColor(if (isDark) "#334155" else if (isSat) "#0F172A" else "#D4CFC3"),
            PropertyFactory.lineWidth(8.0f),
            PropertyFactory.lineOpacity(if (isSat) 0.45f else 0.92f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
        )
    )
    style.addLayer(
        LineLayer("nav-local-roads-core", "nav-local-roads-src").withProperties(
            PropertyFactory.lineColor(if (isDark) "#1E293B" else "#FFFFFF"),
            PropertyFactory.lineWidth(5.8f),
            PropertyFactory.lineOpacity(if (isSat) 0.65f else 0.98f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
        )
    )

    style.addSource(GeoJsonSource("nav-roads-src", YemenVectorGeoJsonBuilder.buildRoadsGeoJson()))
    style.addLayer(
        LineLayer("nav-roads-casing", "nav-roads-src").withProperties(
            PropertyFactory.lineColor(if (isDark) "#334155" else if (isSat) "#0F172A" else "#D4CFC3"),
            PropertyFactory.lineWidth(
                Expression.switchCase(
                    Expression.get("hw"),
                    Expression.literal(13.5f),
                    Expression.literal(9.5f)
                )
            ),
            PropertyFactory.lineOpacity(if (isSat) 0.65f else 0.94f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
        )
    )
    style.addLayer(
        LineLayer("nav-roads-core", "nav-roads-src").withProperties(
            PropertyFactory.lineColor(
                Expression.switchCase(
                    Expression.get("hw"),
                    Expression.literal(if (isDark) "#475569" else "#FFFFFF"),
                    Expression.literal(if (isDark) "#1E293B" else "#FFFFFF")
                )
            ),
            PropertyFactory.lineWidth(
                Expression.switchCase(
                    Expression.get("hw"),
                    Expression.literal(10.5f),
                    Expression.literal(7.2f)
                )
            ),
            PropertyFactory.lineOpacity(0.98f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
        )
    )

    // 3) مجسمات المباني ثلاثية الأبعاد
    style.addSource(GeoJsonSource("nav-buildings-3d-src", emptyFc))
    style.addLayer(
        FillExtrusionLayer("nav-buildings-3d-layer", "nav-buildings-3d-src").withProperties(
            if (isDark) PropertyFactory.fillExtrusionColor("#1E293B") else PropertyFactory.fillExtrusionColor(Expression.get("color")),
            PropertyFactory.fillExtrusionHeight(Expression.get("height")),
            PropertyFactory.fillExtrusionBase(0f),
            PropertyFactory.fillExtrusionOpacity(if (isSat) 0.56f else 0.90f)
        )
    )

    // 4) المسارات البديلة + المسار المقطوع والمتبقي + أسهم التوجيه المضيئة
    style.addSource(GeoJsonSource("nav-alt-routes-src", emptyFc))
    style.addLayer(
        LineLayer("nav-alt-routes-layer", "nav-alt-routes-src").withProperties(
            PropertyFactory.lineColor(if (isDark || isSat) "#94A3B8" else "#64748B"),
            PropertyFactory.lineWidth(7.5f),
            PropertyFactory.lineOpacity(0.76f),
            PropertyFactory.lineDasharray(arrayOf(2.2f, 1.5f)),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
        )
    )

    style.addSource(GeoJsonSource("nav-route-traveled-src", emptyFc))
    style.addLayer(
        LineLayer("nav-route-traveled-layer", "nav-route-traveled-src").withProperties(
            PropertyFactory.lineColor("#94A3B8"),
            PropertyFactory.lineWidth(8.5f),
            PropertyFactory.lineOpacity(0.65f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
        )
    )

    style.addSource(GeoJsonSource("nav-route-remaining-src", emptyFc))
    style.addLayer(
        LineLayer("nav-route-casing-layer", "nav-route-remaining-src").withProperties(
            PropertyFactory.lineColor("#0B1220"),
            PropertyFactory.lineWidth(15.0f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
        )
    )
    style.addLayer(
        LineLayer("nav-route-core-layer", "nav-route-remaining-src").withProperties(
            PropertyFactory.lineColor("#00E5FF"),
            PropertyFactory.lineWidth(9.6f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
        )
    )

    style.addSource(GeoJsonSource("nav-route-chevrons-src", emptyFc))
    style.addLayer(
        SymbolLayer("nav-route-chevrons-layer", "nav-route-chevrons-src").withProperties(
            PropertyFactory.iconImage(MapLibreIconAtlas.ICON_ROUTE_CHEVRON),
            PropertyFactory.iconRotate(Expression.get("bearing")),
            PropertyFactory.iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_MAP),
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconIgnorePlacement(true),
            PropertyFactory.iconSize(0.88f)
        )
    )

    // 5) تسميات الشوارع والمعالم اليمنية الحقيقية
    style.addSource(GeoJsonSource("nav-road-labels-src", emptyFc))
    style.addLayer(
        SymbolLayer("nav-road-labels-layer", "nav-road-labels-src").withProperties(
            PropertyFactory.iconImage(Expression.get("labelImg")),
            PropertyFactory.iconAllowOverlap(false),
            PropertyFactory.iconSize(0.75f)
        )
    )

    style.addSource(GeoJsonSource("nav-landmarks-src", emptyFc))
    style.addLayer(
        SymbolLayer("nav-landmarks-pins-layer", "nav-landmarks-src").withProperties(
            PropertyFactory.iconImage(Expression.get("icon")),
            PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
            PropertyFactory.iconAllowOverlap(false),
            PropertyFactory.iconPadding(3f),
            PropertyFactory.iconSize(0.75f)
        )
    )
    style.addLayer(
        SymbolLayer("nav-landmarks-labels-layer", "nav-landmarks-src").withProperties(
            PropertyFactory.iconImage(Expression.get("labelImg")),
            PropertyFactory.iconAnchor(Property.ICON_ANCHOR_TOP),
            PropertyFactory.iconOffset(arrayOf(0f, 2f)),
            PropertyFactory.iconOptional(true),
            PropertyFactory.iconAllowOverlap(false),
            PropertyFactory.iconSize(0.76f)
        )
    )

    // 6) معالم المسار + العوائق + راية الوجهة
    style.addSource(GeoJsonSource("nav-corridor-src", emptyFc))
    style.addLayer(
        SymbolLayer("nav-corridor-pins-layer", "nav-corridor-src").withProperties(
            PropertyFactory.iconImage(Expression.get("icon")),
            PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconSize(0.92f)
        )
    )
    style.addLayer(
        SymbolLayer("nav-corridor-labels-layer", "nav-corridor-src").withProperties(
            PropertyFactory.iconImage(Expression.get("labelImg")),
            PropertyFactory.iconAnchor(Property.ICON_ANCHOR_TOP),
            PropertyFactory.iconOffset(arrayOf(0f, 2f)),
            PropertyFactory.iconOptional(true),
            PropertyFactory.iconAllowOverlap(false),
            PropertyFactory.iconSize(0.78f)
        )
    )

    style.addSource(GeoJsonSource("nav-hazards-src", emptyFc))
    style.addLayer(
        SymbolLayer("nav-hazards-layer", "nav-hazards-src").withProperties(
            PropertyFactory.iconImage(MapLibreIconAtlas.ICON_HAZARD),
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconSize(0.95f)
        )
    )

    style.addSource(GeoJsonSource("nav-route-dest-src", emptyFc))
    style.addLayer(
        SymbolLayer("nav-route-dest-layer", "nav-route-dest-src").withProperties(
            PropertyFactory.iconImage(MapLibreIconAtlas.ICON_DEST_FLAG),
            PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconSize(1.1f)
        )
    )

    // 7) سهم المستخدم ثلاثي الأبعاد (FillExtrusionLayer) + هالة دقة GPS + نقطة تأكيد
    style.addSource(GeoJsonSource("nav-user-pt-src", emptyFc))
    style.addLayer(
        CircleLayer("nav-user-halo-layer", "nav-user-pt-src").withProperties(
            PropertyFactory.circleColor("#00E5FF"),
            PropertyFactory.circleRadius(32f),
            PropertyFactory.circleOpacity(0.18f),
            PropertyFactory.circleStrokeColor("#00E5FF"),
            PropertyFactory.circleStrokeWidth(1.5f),
            PropertyFactory.circlePitchAlignment(Property.CIRCLE_PITCH_ALIGNMENT_MAP)
        )
    )
    style.addLayer(
        CircleLayer("nav-user-dot-core-layer", "nav-user-pt-src").withProperties(
            PropertyFactory.circleColor("#2563EB"),
            PropertyFactory.circleRadius(8.5f),
            PropertyFactory.circleStrokeColor("#FFFFFF"),
            PropertyFactory.circleStrokeWidth(2.8f),
            PropertyFactory.circlePitchAlignment(Property.CIRCLE_PITCH_ALIGNMENT_MAP)
        )
    )
    style.addLayer(
        SymbolLayer("nav-user-puck-layer", "nav-user-pt-src").withProperties(
            PropertyFactory.iconImage(MapLibreIconAtlas.ICON_USER_PUCK),
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconIgnorePlacement(true),
            PropertyFactory.iconSize(0.9f)
        )
    )

    style.addSource(GeoJsonSource("nav-user-arrow-src", emptyFc))
    style.addLayer(
        FillExtrusionLayer("nav-user-arrow-3d-layer", "nav-user-arrow-src").withProperties(
            PropertyFactory.fillExtrusionColor("#00E5FF"),
            PropertyFactory.fillExtrusionHeight(Expression.get("height")),
            PropertyFactory.fillExtrusionBase(0.5f),
            PropertyFactory.fillExtrusionOpacity(0.95f)
        )
    )
}
