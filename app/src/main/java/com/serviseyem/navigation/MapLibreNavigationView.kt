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
import org.maplibre.geojson.FeatureCollection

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
    routeProgressIndex: Int = 0,
    distanceToNextTurnMeters: Double = 999.0,
    corridorPois: List<CorridorPoi> = emptyList(),
    hazards: List<RoadHazard> = emptyList(),
    navMapStyle: String = "osm_streets",
    is3DMode: Boolean = true,
    isFollowingUser: Boolean = true,
    pickMode: Boolean = false,
    onFollowingChanged: (Boolean) -> Unit = {},
    onMapPicked: (Double, Double) -> Unit = { _, _ -> },
    onRoadTapped: (Double, Double) -> Unit = { _, _ -> },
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
    val currentOnCorridorTap by rememberUpdatedState(onCorridorPoiTapped)
    val currentOnFollowing by rememberUpdatedState(onFollowingChanged)
    val currentPois by rememberUpdatedState(corridorPois)

    var mapViewRef by remember { mutableStateOf<MapView?>(null) }
    var mapRef by remember { mutableStateOf<MapLibreMap?>(null) }
    var styleReady by remember { mutableStateOf(false) }
    var styleApplySeq by remember { mutableStateOf(0) }
    var lastTapMs by remember { mutableLongStateOf(0L) }

    val startLat = if (hasValidUserGps) userLat else targetLat
    val startLng = if (hasValidUserGps) userLng else targetLng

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
                        .zoom(zoom.coerceIn(4.0, 20.5))
                        .apply { if (tilt != null) tilt(tilt) }
                        .build()
                    m.animateCamera(CameraUpdateFactory.newCameraPosition(pos), 600)
                }

                override fun recenter(lat: Double, lng: Double, zoom: Double, bearing: Double, tilt: Double) {
                    val pos = CameraPosition.Builder()
                        .target(LatLng(lat, lng))
                        .zoom(zoom.coerceIn(4.0, 20.5))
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
        val observer = LifecycleEventObserver { _, event ->
            if (mv == null) return@LifecycleEventObserver
            runCatching {
                when (event) {
                    Lifecycle.Event.ON_CREATE -> mv.onCreate(null)
                    Lifecycle.Event.ON_START -> mv.onStart()
                    Lifecycle.Event.ON_RESUME -> mv.onResume()
                    Lifecycle.Event.ON_PAUSE -> mv.onPause()
                    Lifecycle.Event.ON_STOP -> mv.onStop()
                    Lifecycle.Event.ON_DESTROY -> mv.onDestroy()
                    else -> {}
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching {
                mv?.onPause()
                mv?.onStop()
                mv?.onDestroy()
            }
        }
    }

    // تطبيق نمط الملاحة عند تغييره (شوارع نظيفة / أقمار صناعية هجينة / ليلي)
    LaunchedEffect(mapRef, navMapStyle) {
        val m = mapRef ?: return@LaunchedEffect
        styleReady = false
        val isDark = navMapStyle == "night"
        val isSat = navMapStyle == "satellite_hybrid"

        val baseStyleJson = if (!isDark && !isSat) {
            // محاولة سريعة جداً لنمط OpenFreeMap Liberty المتجهي؛ وإن لم يتوفر يعود فورا للنمط المحلي السريع
            MapLibreStyleHelper.loadCleanStreetsStyleJsonOrNull(context)
                ?: MapLibreStyleHelper.buildBaseStyleJson(context, "#F1F3F4")
        } else {
            MapLibreStyleHelper.buildBaseStyleJson(context, if (isDark) "#0B1220" else "#101827")
        }

        m.setStyle(Style.Builder().fromJson(baseStyleJson)) { style ->
            MapLibreIconAtlas.registerAll(context, style)
            setupNavigationLayers(style, context, navMapStyle)
            styleReady = true
            styleApplySeq++
            onTilesReady()
        }
    }

    // تعبئة المعالم والشوارع والمباني 3D في الخلفية فور جاهزية الستايل
    LaunchedEffect(styleApplySeq, startLat, startLng, navMapStyle) {
        if (!styleReady) return@LaunchedEffect
        val style = mapRef?.style ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect

        val isDark = navMapStyle == "night" || navMapStyle == "satellite_hybrid"
        val halo = if (isDark) "#0F172A" else "#FFFFFF"
        val textCol = if (isDark) "#F8FAFC" else "#1E293B"

        val (landmarksFc, lmBadges, buildingsFc, roadLabelsPair) = withContext(Dispatchers.Default) {
            val rawLm = YemenVectorGeoJsonBuilder.buildLandmarksGeoJson(context, startLat, startLng, 0.28)
            val lmBadged = MapLibreStyleHelper.attachLabelBadges(context, rawLm, textCol, halo, 11f, maxBadges = 120)
            val blds = YemenVectorGeoJsonBuilder.buildBuildings3DGeoJson(context, startLat, startLng)
            val rMids = MapLibreStyleHelper.buildRoadMidpointsGeoJson(
                context,
                YemenVectorGeoJsonBuilder.buildRoadsGeoJson(),
                darkMode = isDark
            )
            NavAssetBundle(lmBadged.first, lmBadged.second, blds, rMids)
        }

        if (!style.isFullyLoaded) return@LaunchedEffect
        MapLibreStyleHelper.registerBitmaps(style, lmBadges)
        MapLibreStyleHelper.registerBitmaps(style, roadLabelsPair.second)
        style.getSourceAs<GeoJsonSource>("nav-landmarks-src")?.setGeoJson(landmarksFc)
        style.getSourceAs<GeoJsonSource>("nav-buildings-3d-src")?.setGeoJson(buildingsFc)
        style.getSourceAs<GeoJsonSource>("nav-road-labels-src")?.setGeoJson(roadLabelsPair.first)
    }

    // مزامنة المسار المقطوع والمتبقي + الأسهم + المعالم على المسار + العوائق
    LaunchedEffect(styleApplySeq, routeCoords, routeProgressIndex, targetName, corridorPois, hazards, navMapStyle) {
        if (!styleReady) return@LaunchedEffect
        val style = mapRef?.style ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect

        val bundle = withContext(Dispatchers.Default) {
            YemenVectorGeoJsonBuilder.buildRouteGeoJson(routeCoords, routeProgressIndex, targetName)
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
        style.getSourceAs<GeoJsonSource>("nav-route-traveled-src")?.setGeoJson(bundle.traveled)
        style.getSourceAs<GeoJsonSource>("nav-route-remaining-src")?.setGeoJson(bundle.remaining)
        style.getSourceAs<GeoJsonSource>("nav-route-chevrons-src")?.setGeoJson(bundle.chevrons)
        style.getSourceAs<GeoJsonSource>("nav-route-dest-src")?.setGeoJson(bundle.destination)
        style.getSourceAs<GeoJsonSource>("nav-corridor-src")?.setGeoJson(corridorFc)
        style.getSourceAs<GeoJsonSource>("nav-hazards-src")?.setGeoJson(hazardsFc)
    }

    // تحديث سهم المستخدم 3D والكاميرا بسلاسة أثناء القيادة
    LaunchedEffect(styleApplySeq, userLat, userLng, hasValidUserGps, headingDeg, speedKmh, distanceToNextTurnMeters, is3DMode, isFollowingUser) {
        val style = mapRef?.style
        val m = mapRef ?: return@LaunchedEffect

        if (style != null && style.isFullyLoaded && hasValidUserGps) {
            val arrowFc = withContext(Dispatchers.Default) {
                YemenVectorGeoJsonBuilder.buildUserArrow3DGeoJson(userLat, userLng, headingDeg)
            }
            val ptFc = YemenVectorGeoJsonBuilder.buildUserPointGeoJson(userLat, userLng)
            style.getSourceAs<GeoJsonSource>("nav-user-arrow-src")?.setGeoJson(arrowFc)
            style.getSourceAs<GeoJsonSource>("nav-user-pt-src")?.setGeoJson(ptFc)
        }

        if (isFollowingUser && hasValidUserGps) {
            val adaptiveZoom = when {
                distanceToNextTurnMeters < 200.0 -> 18.0
                speedKmh > 65f -> 16.2
                else -> 17.2
            }
            val tilt = if (is3DMode) 58.0 else 0.0
            val brg = if (is3DMode) headingDeg.toDouble() else 0.0
            val camPos = CameraPosition.Builder()
                .target(LatLng(userLat, userLng))
                .zoom(adaptiveZoom)
                .tilt(tilt)
                .bearing(brg)
                .build()
            m.animateCamera(CameraUpdateFactory.newCameraPosition(camPos), 900)
        } else if (isFollowingUser && !hasValidUserGps) {
            val camPos = CameraPosition.Builder()
                .target(LatLng(targetLat, targetLng))
                .zoom(15.5)
                .tilt(if (is3DMode) 48.0 else 0.0)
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
                    OfflineTileInterceptor.migrateCacheIfNeeded(ctx)
                    LocalTileServer.ensureStarted(ctx)
                    val opts = MapLibreMapOptions.createFromAttributes(ctx)
                        .attributionEnabled(false)
                        .logoEnabled(false)
                        .compassEnabled(false)
                    MapView(ctx, opts).apply {
                        mapViewRef = this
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
                            map.setMinZoomPreference(4.0)
                            map.setMaxZoomPreference(20.5)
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
                .padding(start = 10.dp, bottom = 148.dp)
        ) {
            Text(
                text = "© Esri • OpenFreeMap • OSM",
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
    val roadMidpoints: Pair<FeatureCollection, Map<String, android.graphics.Bitmap>>
)

private fun setupNavigationLayers(style: Style, context: Context, navMapStyle: String) {
    val emptyFc = FeatureCollection.fromFeatures(emptyList())
    val hasExternalStyleLayers = style.layers.size > 3
    val isDark = navMapStyle == "night"
    val isSat = navMapStyle == "satellite_hybrid"

    // 1) طبقة الأساس عند غياب طبقات OpenFreeMap أو في أوضاع القمر الصناعي والليل
    if (!hasExternalStyleLayers) {
        val bucket = if (isSat) "sat" else "streets"
        val baseUrl = LocalTileServer.tileUrlTemplate(context, bucket, allowNetwork = true)
        style.addSource(RasterSource("nav-base-src", TileSet("2.2.0", baseUrl).apply { minZoom = 0f; maxZoom = 19f }, 256))
        style.addLayer(
            RasterLayer("nav-base-layer", "nav-base-src").withProperties(
                PropertyFactory.rasterBrightnessMax(if (isDark) 0.36f else 1.0f),
                PropertyFactory.rasterSaturation(if (isDark) -0.55f else 0.05f),
                PropertyFactory.rasterContrast(if (isDark) 0.15f else 0.05f)
            )
        )
        if (isSat) {
            val lUrl = LocalTileServer.tileUrlTemplate(context, "esri_labels", allowNetwork = true)
            style.addSource(RasterSource("nav-sat-labels-src", TileSet("2.2.0", lUrl).apply { minZoom = 0f; maxZoom = 18f }, 256))
            style.addLayer(RasterLayer("nav-sat-labels-layer", "nav-sat-labels-src"))
        }

        // حدائق ومساحات خضراء نظيفة مطابقة للصور
        style.addSource(GeoJsonSource("nav-parks-src", YemenVectorGeoJsonBuilder.buildParksGeoJson()))
        style.addLayer(
            FillLayer("nav-parks-layer", "nav-parks-src").withProperties(
                PropertyFactory.fillColor(
                    Expression.match(
                        Expression.get("kind"),
                        Expression.literal(if (isDark) "#064E3B" else "#C8E6C9"),
                        Expression.stop("water", Expression.literal(if (isDark) "#0C4A6E" else "#AADAFF"))
                    )
                ),
                PropertyFactory.fillOpacity(if (isSat) 0.14f else 0.72f)
            )
        )
    }

    // 2) شبكة الشوارع اليمنية بوضوح 3D (Casing + Core)
    style.addSource(GeoJsonSource("nav-roads-src", YemenVectorGeoJsonBuilder.buildRoadsGeoJson()))
    style.addLayer(
        LineLayer("nav-roads-casing", "nav-roads-src").withProperties(
            PropertyFactory.lineColor(if (isDark) "#334155" else if (isSat) "#0F172A" else "#D97706"),
            PropertyFactory.lineWidth(
                Expression.switchCase(
                    Expression.get("hw"),
                    Expression.literal(8.5f),
                    Expression.literal(5.5f)
                )
            ),
            PropertyFactory.lineOpacity(if (hasExternalStyleLayers) 0.32f else 0.78f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
        )
    )
    style.addLayer(
        LineLayer("nav-roads-core", "nav-roads-src").withProperties(
            PropertyFactory.lineColor(
                Expression.switchCase(
                    Expression.get("hw"),
                    Expression.literal(if (isDark) "#475569" else "#FDE68A"),
                    Expression.literal(if (isDark) "#1E293B" else "#FFFFFF")
                )
            ),
            PropertyFactory.lineWidth(
                Expression.switchCase(
                    Expression.get("hw"),
                    Expression.literal(6.0f),
                    Expression.literal(3.6f)
                )
            ),
            PropertyFactory.lineOpacity(if (hasExternalStyleLayers) 0.45f else 0.90f),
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
            PropertyFactory.fillExtrusionOpacity(if (isSat) 0.52f else 0.76f)
        )
    )

    // 4) المسار المقطوع والمتبقي + أسهم التوجيه المضيئة
    style.addSource(GeoJsonSource("nav-route-traveled-src", emptyFc))
    style.addLayer(
        LineLayer("nav-route-traveled-layer", "nav-route-traveled-src").withProperties(
            PropertyFactory.lineColor("#94A3B8"),
            PropertyFactory.lineWidth(8.0f),
            PropertyFactory.lineOpacity(0.65f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
        )
    )

    style.addSource(GeoJsonSource("nav-route-remaining-src", emptyFc))
    style.addLayer(
        LineLayer("nav-route-casing-layer", "nav-route-remaining-src").withProperties(
            PropertyFactory.lineColor("#1E3A8A"),
            PropertyFactory.lineWidth(13.5f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
        )
    )
    style.addLayer(
        LineLayer("nav-route-core-layer", "nav-route-remaining-src").withProperties(
            PropertyFactory.lineColor(if (isDark || isSat) "#00E5FF" else "#2563EB"),
            PropertyFactory.lineWidth(8.8f),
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
            PropertyFactory.iconSize(0.85f)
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

    // 7) سهم المستخدم ثلاثي الأبعاد (FillExtrusionLayer) + هالة دقة GPS
    style.addSource(GeoJsonSource("nav-user-pt-src", emptyFc))
    style.addLayer(
        CircleLayer("nav-user-halo-layer", "nav-user-pt-src").withProperties(
            PropertyFactory.circleColor("#38BDF8"),
            PropertyFactory.circleRadius(24f),
            PropertyFactory.circleOpacity(0.24f),
            PropertyFactory.circlePitchAlignment(Property.CIRCLE_PITCH_ALIGNMENT_MAP)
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
