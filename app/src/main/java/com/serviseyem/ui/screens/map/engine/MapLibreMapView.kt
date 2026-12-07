package com.serviseyem.ui.screens.map.engine

import android.graphics.PointF
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.serviseyem.data.PropertyEntity
import com.serviseyem.data.ProviderEntity
import com.serviseyem.data.StoreEntity
import com.serviseyem.navigation.CorridorPoi
import com.serviseyem.ui.screens.map.MapMode
import com.serviseyem.ui.screens.map.utils.OfflineMapManager
import com.serviseyem.utils.LocalTileServer
import com.serviseyem.utils.OfflineTileInterceptor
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
import org.maplibre.android.style.layers.HeatmapLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.RasterLayer
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonOptions
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.android.style.sources.RasterSource
import org.maplibre.android.style.sources.TileSet
import org.maplibre.geojson.FeatureCollection

/**
 * محرك الخريطة الرئيسي المبني على MapLibre Native (ثابت وسريع ويدعم 2D/3D والتجمع العنقودي والأوفلاين):
 * - يفتح بوضوح عادي 2D على صور Esri + تسميات الشوارع والمعالم اليمنية
 * - زر 2D/3D يميل الكاميرا بسلاسة ويظهر مجسمات المباني 3D الحقيقية
 * - يدعم أزرار + / - والبحث والمدن والضغط المطول والتقاط الوجهة وكافة طبقات الأقمار الصناعية والطقس والزلازل
 */
@Composable
fun MapLibreMapView(
    userCoords: Pair<Double, Double>,
    nearbyProviders: List<ProviderEntity>,
    nearbyStores: List<StoreEntity>,
    nearbyProperties: List<PropertyEntity>,
    dynamicOffsets: Map<String, Pair<Double, Double>>,
    selectedCity: String,
    mapMode: MapMode = MapMode.STANDARD_2D,
    currentMapLayer: String = "esri_world_imagery",
    maxZoom: Int = 22,
    tiltAngle: Float = 0f,
    onProviderSelected: (ProviderEntity) -> Unit,
    onStoreSelected: (StoreEntity) -> Unit,
    onPropertySelected: (PropertyEntity) -> Unit,
    onDeselect: () -> Unit,
    isEarthquakeLayerActive: Boolean = false,
    earthquakeUpdateTrigger: Int = 0,
    onEarthquakeDataLoaded: (Long, Int) -> Unit = { _, _ -> },
    onEarthquakeDataError: (String) -> Unit = {},
    isNasaGibsActive: Boolean = false,
    gibsProduct: String = "viirs_noaa20",
    isEoxCloudlessActive: Boolean = false,
    isEsriImageryActive: Boolean = false,
    eumetEnabled: Boolean = false,
    eumetLayer: String = "",
    isDataSaverActive: Boolean = false,
    isLabelsOverlayActive: Boolean = true,
    isNightModeActive: Boolean = false,
    isHeatmapActive: Boolean = false,
    isDeadZoneOverlayActive: Boolean = false,
    isReliabilityLayerActive: Boolean = false,
    isRoadSafetyActive: Boolean = false,
    recenterTrigger: Int = 0,
    pickMode: Boolean = false,
    onMapPicked: (Double, Double) -> Unit = { _, _ -> },
    onMapLongPress: (Double, Double) -> Unit = { _, _ -> },
    onMapTap: () -> Unit = {},
    waypointMarkers: List<Triple<String, Double, Double>> = emptyList(),
    routeCoords: List<Pair<Double, Double>> = emptyList(),
    routeDestinationName: String = "",
    corridorPois: List<CorridorPoi> = emptyList(),
    hasRealLocation: Boolean = true,
    hasBottomOverlay: Boolean = false,
    onControllerReady: (MapEngineController) -> Unit = {},
    onFatal: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val currentProviders by rememberUpdatedState(nearbyProviders)
    val currentStores by rememberUpdatedState(nearbyStores)
    val currentProperties by rememberUpdatedState(nearbyProperties)
    val currentPickMode by rememberUpdatedState(pickMode)
    val currentOnPicked by rememberUpdatedState(onMapPicked)
    val currentOnLongPress by rememberUpdatedState(onMapLongPress)
    val currentOnTap by rememberUpdatedState(onMapTap)
    val currentOnProvider by rememberUpdatedState(onProviderSelected)
    val currentOnStore by rememberUpdatedState(onStoreSelected)
    val currentOnProperty by rememberUpdatedState(onPropertySelected)
    val currentOnDeselect by rememberUpdatedState(onDeselect)

    var mapViewRef by remember { mutableStateOf<MapView?>(null) }
    var mapRef by remember { mutableStateOf<MapLibreMap?>(null) }
    var styleReady by remember { mutableStateOf(false) }

    val activeBucket = remember(currentMapLayer, isEoxCloudlessActive, isEsriImageryActive) {
        when {
            isEsriImageryActive -> "sat"
            isEoxCloudlessActive -> "eox"
            currentMapLayer == "osm_ar" -> "streets"
            currentMapLayer == "opentopomap" -> "topo"
            currentMapLayer == "esri_wayback" -> "wayback"
            else -> "sat"
        }
    }

    // بناء تحكم المحرك المباشر لأزرار + / - والبحث وإعادة التمركز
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
                        .zoom(zoom.coerceIn(3.0, maxZoom.toDouble()))
                        .apply { if (tilt != null) tilt(tilt) }
                        .build()
                    m.animateCamera(CameraUpdateFactory.newCameraPosition(pos), 650)
                }

                override fun recenter(lat: Double, lng: Double, zoom: Double, bearing: Double, tilt: Double) {
                    val pos = CameraPosition.Builder()
                        .target(LatLng(lat, lng))
                        .zoom(zoom.coerceIn(3.0, maxZoom.toDouble()))
                        .bearing(bearing)
                        .tilt(tilt)
                        .build()
                    m.animateCamera(CameraUpdateFactory.newCameraPosition(pos), 600)
                }

                override fun resetNorth() {
                    val cur = m.cameraPosition
                    val pos = CameraPosition.Builder(cur).bearing(0.0).build()
                    m.animateCamera(CameraUpdateFactory.newCameraPosition(pos), 350)
                }

                override fun fitBounds(coords: List<Pair<Double, Double>>, paddingPx: Int) {
                    if (coords.size < 2) return
                    val builder = LatLngBounds.Builder()
                    coords.forEach { (la, lo) -> builder.include(LatLng(la, lo)) }
                    runCatching { m.animateCamera(CameraUpdateFactory.newLatLngBounds(builder.build(), paddingPx), 700) }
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

    // مزامنة طبقة الأساس + الطبقات الإضافية (Sat / Streets / Topo / EOX / Wayback / GIBS / EUMETSAT)
    LaunchedEffect(
        styleReady,
        activeBucket,
        isDataSaverActive,
        isLabelsOverlayActive,
        isNightModeActive,
        isNasaGibsActive,
        gibsProduct,
        eumetEnabled,
        eumetLayer
    ) {
        val style = mapRef?.style ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect

        val allowNet = !isDataSaverActive
        val baseUrl = LocalTileServer.tileUrlTemplate(context, activeBucket, allowNetwork = allowNet)
        val labelsUrl = LocalTileServer.tileUrlTemplate(context, "esri_labels", allowNetwork = allowNet)

        // تحديث مصدر طبقة الأساس عند التغيير
        runCatching {
            style.removeLayer("base-raster-layer")
            style.removeSource("base-raster-src")
            val ts = TileSet("2.2.0", baseUrl).apply {
                setMinZoom(0f)
                setMaxZoom(if (activeBucket == "topo") 17f else 19f)
            }
            style.addSource(RasterSource("base-raster-src", ts, 256))
            val rasterLayer = RasterLayer("base-raster-layer", "base-raster-src").withProperties(
                PropertyFactory.rasterBrightnessMax(if (isNightModeActive) 0.45f else 1.0f),
                PropertyFactory.rasterSaturation(if (isNightModeActive) -0.35f else 0.08f)
            )
            style.addLayerAbove(rasterLayer, "bg-base")
        }

        // طبقة التسميات المرجعية (فوق الصور الجوية)
        runCatching {
            style.removeLayer("labels-raster-layer")
            style.removeSource("labels-raster-src")
            val showRefLabels = isLabelsOverlayActive && activeBucket in setOf("sat", "eox", "wayback")
            if (showRefLabels) {
                val lts = TileSet("2.2.0", labelsUrl).apply { setMinZoom(0f); setMaxZoom(18f) }
                style.addSource(RasterSource("labels-raster-src", lts, 256))
                style.addLayerAbove(
                    RasterLayer("labels-raster-layer", "labels-raster-src").withProperties(
                        PropertyFactory.rasterOpacity(0.92f)
                    ),
                    "base-raster-layer"
                )
            }
        }

        // طبقة NASA GIBS
        runCatching {
            style.removeLayer("gibs-raster-layer")
            style.removeSource("gibs-raster-src")
            if (isNasaGibsActive && !isDataSaverActive) {
                val gUrl = LocalTileServer.tileUrlTemplate(context, "gibs", allowNetwork = true, gibsProduct = gibsProduct)
                val gts = TileSet("2.2.0", gUrl).apply {
                    setMinZoom(0f)
                    setMaxZoom(if (gibsProduct == "landtemp") 7f else 9f)
                }
                style.addSource(RasterSource("gibs-raster-src", gts, 256))
                style.addLayerAbove(
                    RasterLayer("gibs-raster-layer", "gibs-raster-src").withProperties(
                        PropertyFactory.rasterOpacity(0.86f)
                    ),
                    "base-raster-layer"
                )
            }
        }

        // طبقة EUMETSAT Meteosat
        runCatching {
            style.removeLayer("eumet-raster-layer")
            style.removeSource("eumet-raster-src")
            if (eumetEnabled && eumetLayer.isNotBlank() && !isDataSaverActive) {
                val eUrl = LocalTileServer.tileUrlTemplate(context, "eumet", allowNetwork = true, eumetLayer = eumetLayer)
                val ets = TileSet("2.2.0", eUrl).apply { setMinZoom(0f); setMaxZoom(11f) }
                style.addSource(RasterSource("eumet-raster-src", ets, 256))
                style.addLayerAbove(
                    RasterLayer("eumet-raster-layer", "eumet-raster-src").withProperties(
                        PropertyFactory.rasterOpacity(0.74f)
                    ),
                    "base-raster-layer"
                )
            }
        }
    }

    // مزامنة الإمالة 2D/3D وظهور مجسمات المباني ثلاثية الأبعاد
    LaunchedEffect(styleReady, tiltAngle, mapMode) {
        val m = mapRef ?: return@LaunchedEffect
        val targetTilt = if (mapMode == MapMode.VELA_3D || tiltAngle > 0f) {
            if (tiltAngle > 0f) tiltAngle.toDouble() else 46.0
        } else 0.0
        val cam = m.cameraPosition
        if (kotlin.math.abs(cam.tilt - targetTilt) > 1.0) {
            m.animateCamera(
                CameraUpdateFactory.newCameraPosition(
                    CameraPosition.Builder(cam).tilt(targetTilt).build()
                ),
                450
            )
        }
        m.style?.getLayer("buildings-3d-layer")?.setProperties(
            PropertyFactory.visibility(if (targetTilt > 2.0) Property.VISIBLE else Property.NONE)
        )
    }

    // مزامنة نقطة البداية عند تحديد مدينة أو الضغط على إعادة التمركز
    LaunchedEffect(styleReady, selectedCity) {
        val m = mapRef ?: return@LaunchedEffect
        if (selectedCity.isNotBlank() && selectedCity != "الكل") {
            val c = OfflineMapManager.getCityCoordinates(selectedCity)
            m.animateCamera(
                CameraUpdateFactory.newCameraPosition(
                    CameraPosition.Builder().target(LatLng(c.latitude, c.longitude)).zoom(c.defaultZoom.toDouble()).build()
                ),
                600
            )
        }
    }

    LaunchedEffect(styleReady, recenterTrigger) {
        if (recenterTrigger <= 0) return@LaunchedEffect
        val m = mapRef ?: return@LaunchedEffect
        m.animateCamera(
            CameraUpdateFactory.newCameraPosition(
                CameraPosition.Builder()
                    .target(LatLng(userCoords.first, userCoords.second))
                    .zoom(16.2)
                    .build()
            ),
            550
        )
    }

    // تحديث موقع المستخدم على الخريطة
    LaunchedEffect(styleReady, userCoords, hasRealLocation) {
        val style = mapRef?.style ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect
        val fc = YemenVectorGeoJsonBuilder.buildUserPointGeoJson(userCoords.first, userCoords.second)
        style.getSourceAs<GeoJsonSource>("user-src")?.setGeoJson(fc)
        style.getLayer("user-halo-layer")?.setProperties(
            PropertyFactory.visibility(if (hasRealLocation) Property.VISIBLE else Property.NONE)
        )
        style.getLayer("user-puck-layer")?.setProperties(
            PropertyFactory.visibility(if (hasRealLocation) Property.VISIBLE else Property.NONE)
        )
    }

    // تحديث المعالم + الشوارع + المباني 3D في الخلفية بدون حجب واجهة المستخدم
    LaunchedEffect(styleReady, userCoords.first, userCoords.second, isNightModeActive, isLabelsOverlayActive) {
        val style = mapRef?.style ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect

        val halo = if (isNightModeActive) "#0F172A" else "#FFFFFF"
        val textHex = if (isNightModeActive) "#F8FAFC" else "#0F172A"

        val (landmarksWithBadges, lmBitmaps, buildingsFc, roadMidsPair) = withContext(Dispatchers.Default) {
            val rawLm = YemenVectorGeoJsonBuilder.buildLandmarksGeoJson(context, userCoords.first, userCoords.second, 0.30)
            val lmBadged = MapLibreStyleHelper.attachLabelBadges(context, rawLm, textHex, halo, 11f, maxBadges = 120)
            val blds = YemenVectorGeoJsonBuilder.buildBuildings3DGeoJson(context, userCoords.first, userCoords.second)
            val rMids = MapLibreStyleHelper.buildRoadMidpointsGeoJson(
                context,
                YemenVectorGeoJsonBuilder.buildRoadsGeoJson(),
                darkMode = true
            )
            QuadData(lmBadged.first, lmBadged.second, blds, rMids)
        }

        if (!style.isFullyLoaded) return@LaunchedEffect
        MapLibreStyleHelper.registerBitmaps(style, lmBitmaps)
        MapLibreStyleHelper.registerBitmaps(style, roadMidsPair.second)
        style.getSourceAs<GeoJsonSource>("landmarks-src")?.setGeoJson(landmarksWithBadges)
        style.getSourceAs<GeoJsonSource>("buildings-3d-src")?.setGeoJson(buildingsFc)
        style.getSourceAs<GeoJsonSource>("road-labels-src")?.setGeoJson(roadMidsPair.first)
        style.getLayer("landmarks-labels-layer")?.setProperties(
            PropertyFactory.visibility(if (isLabelsOverlayActive) Property.VISIBLE else Property.NONE)
        )
        style.getLayer("road-labels-layer")?.setProperties(
            PropertyFactory.visibility(if (isLabelsOverlayActive) Property.VISIBLE else Property.NONE)
        )
    }

    // تحديث نقاط الفنيين والمتاجر والعقارات مع التجميع الذكي Clustering
    LaunchedEffect(styleReady, nearbyProviders, nearbyStores, nearbyProperties, dynamicOffsets, isNightModeActive) {
        val style = mapRef?.style ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect
        val halo = if (isNightModeActive) "#0F172A" else "#FFFFFF"
        val (entitiesFc, badges) = withContext(Dispatchers.Default) {
            val raw = YemenVectorGeoJsonBuilder.buildEntitiesGeoJson(
                nearbyProviders, nearbyStores, nearbyProperties, dynamicOffsets
            )
            MapLibreStyleHelper.attachLabelBadges(context, raw, "#0F172A", halo, 10.5f, maxBadges = 120)
        }
        if (!style.isFullyLoaded) return@LaunchedEffect
        MapLibreStyleHelper.registerBitmaps(style, badges)
        style.getSourceAs<GeoJsonSource>("entities-src")?.setGeoJson(entitiesFc)
    }

    // تحديث المسار + المعالم على المسار + الدبابيس المحددة
    LaunchedEffect(styleReady, routeCoords, routeDestinationName, corridorPois, waypointMarkers) {
        val style = mapRef?.style ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect
        val bundle = withContext(Dispatchers.Default) {
            YemenVectorGeoJsonBuilder.buildRouteGeoJson(routeCoords, 0, routeDestinationName)
        }
        val cPois = withContext(Dispatchers.Default) {
            YemenVectorGeoJsonBuilder.buildCorridorPoisGeoJson(corridorPois)
        }
        val wps = withContext(Dispatchers.Default) {
            YemenVectorGeoJsonBuilder.buildWaypointsGeoJson(waypointMarkers)
        }
        if (!style.isFullyLoaded) return@LaunchedEffect
        style.getSourceAs<GeoJsonSource>("route-remaining-src")?.setGeoJson(bundle.remaining)
        style.getSourceAs<GeoJsonSource>("route-chevrons-src")?.setGeoJson(bundle.chevrons)
        style.getSourceAs<GeoJsonSource>("route-dest-src")?.setGeoJson(bundle.destination)
        style.getSourceAs<GeoJsonSource>("corridor-pois-src")?.setGeoJson(cPois)
        style.getSourceAs<GeoJsonSource>("waypoints-src")?.setGeoJson(wps)
    }

    // تحديث الطبقات التحليلية (خريطة حرارية، مناطق ضعيفة، موثوقية، سلامة الطريق)
    LaunchedEffect(
        styleReady,
        isHeatmapActive,
        isDeadZoneOverlayActive,
        isReliabilityLayerActive,
        isRoadSafetyActive,
        nearbyProviders,
        nearbyStores,
        nearbyProperties
    ) {
        val style = mapRef?.style ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect

        val heatFc = if (isHeatmapActive) {
            withContext(Dispatchers.Default) {
                YemenVectorGeoJsonBuilder.buildHeatmapGeoJson(nearbyProviders, nearbyStores, nearbyProperties)
            }
        } else FeatureCollection.fromFeatures(emptyList())
        style.getSourceAs<GeoJsonSource>("heatmap-src")?.setGeoJson(heatFc)

        val deadFc = if (isDeadZoneOverlayActive) {
            withContext(Dispatchers.Default) { YemenVectorGeoJsonBuilder.buildDeadZonesGeoJson(nearbyProviders) }
        } else FeatureCollection.fromFeatures(emptyList())
        style.getSourceAs<GeoJsonSource>("deadzones-src")?.setGeoJson(deadFc)

        val relFc = if (isReliabilityLayerActive) {
            withContext(Dispatchers.Default) {
                YemenVectorGeoJsonBuilder.buildReliabilityZonesGeoJson(nearbyProviders, userCoords.first, userCoords.second)
            }
        } else FeatureCollection.fromFeatures(emptyList())
        style.getSourceAs<GeoJsonSource>("reliability-src")?.setGeoJson(relFc)

        val safetyFc = if (isRoadSafetyActive) {
            withContext(Dispatchers.Default) { YemenVectorGeoJsonBuilder.buildRoadSafetyGeoJson(nearbyProviders) }
        } else FeatureCollection.fromFeatures(emptyList())
        style.getSourceAs<GeoJsonSource>("roadsafety-src")?.setGeoJson(safetyFc)
    }

    // طبقة الزلازل الحية USGS
    LaunchedEffect(styleReady, isEarthquakeLayerActive, earthquakeUpdateTrigger) {
        val style = mapRef?.style ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect
        if (!isEarthquakeLayerActive) {
            style.getSourceAs<GeoJsonSource>("earthquakes-src")?.setGeoJson(FeatureCollection.fromFeatures(emptyList()))
            return@LaunchedEffect
        }
        val res = withContext(Dispatchers.IO) { YemenVectorGeoJsonBuilder.fetchEarthquakesGeoJson() }
        if (style.isFullyLoaded) {
            style.getSourceAs<GeoJsonSource>("earthquakes-src")?.setGeoJson(res.collection)
            if (res.count > 0) onEarthquakeDataLoaded(res.timestamp, res.count)
            else onEarthquakeDataError("لا توجد بيانات زلازل حالياً")
        }
    }

    // حارس فشل أقصى في حال عدم جاهزية MapLibre خلال 6 ثوانٍ
    LaunchedEffect(styleReady) {
        if (!styleReady) {
            delay(6_000L)
            if (!styleReady) {
                onFatal("انتهت مهلة تحميل محرك MapLibre Native")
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
                            map.setMaxZoomPreference(maxZoom.toDouble())
                            map.setMinZoomPreference(4.0)

                            val initPos = CameraPosition.Builder()
                                .target(LatLng(userCoords.first, userCoords.second))
                                .zoom(14.5)
                                .tilt(if (mapMode == MapMode.VELA_3D || tiltAngle > 0f) 46.0 else 0.0)
                                .build()
                            map.cameraPosition = initPos

                            val baseJson = MapLibreStyleHelper.buildBaseStyleJson(ctx, "#101827")
                            map.setStyle(Style.Builder().fromJson(baseJson)) { style ->
                                MapLibreIconAtlas.registerAll(ctx, style)
                                initAllMapLayers(style, ctx, isNightModeActive)
                                styleReady = true
                            }

                            map.addOnMapClickListener { latLng ->
                                val screenPt: PointF = map.projection.toScreenLocation(latLng)
                                // 1) فحص النقر على عنقود تجميعي لتكبيره
                                val clusterFeats = map.queryRenderedFeatures(screenPt, "entities-clusters-layer")
                                if (clusterFeats.isNotEmpty()) {
                                    map.animateCamera(
                                        CameraUpdateFactory.newLatLngZoom(
                                            latLng,
                                            (map.cameraPosition.zoom + 2.2).coerceAtMost(maxZoom.toDouble())
                                        ),
                                        380
                                    )
                                    return@addOnMapClickListener true
                                }
                                // 2) فحص النقر على مزود خدمة / متجر / عقار
                                val entityFeats = map.queryRenderedFeatures(screenPt, "entities-pins-layer")
                                if (entityFeats.isNotEmpty()) {
                                    val feat = entityFeats.first()
                                    val eid = feat.getStringProperty("entityId").orEmpty()
                                    val etype = feat.getStringProperty("entityType").orEmpty()
                                    when (etype) {
                                        "provider" -> currentProviders.firstOrNull { it.id == eid }?.let {
                                            currentOnProvider(it); return@addOnMapClickListener true
                                        }
                                        "store" -> currentStores.firstOrNull { it.id == eid }?.let {
                                            currentOnStore(it); return@addOnMapClickListener true
                                        }
                                        "property" -> currentProperties.firstOrNull { it.id == eid }?.let {
                                            currentOnProperty(it); return@addOnMapClickListener true
                                        }
                                    }
                                }
                                if (currentPickMode) {
                                    currentOnPicked(latLng.latitude, latLng.longitude)
                                    return@addOnMapClickListener true
                                }
                                currentOnDeselect()
                                currentOnTap()
                                true
                            }

                            map.addOnMapLongClickListener { latLng ->
                                currentOnLongPress(latLng.latitude, latLng.longitude)
                                true
                            }
                        }
                    }
                }.getOrElse { err ->
                    onFatal(err.message ?: "MapLibre init error")
                    android.view.View(ctx)
                }
            }
        )

        // شارة حقوق الخرائط المدمجة دون إعاقة الأزرار
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = Color(0x990F172A),
            border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.16f)),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .padding(start = 10.dp, bottom = if (hasBottomOverlay) 148.dp else 10.dp)
        ) {
            Text(
                text = "© Esri • OpenFreeMap • OSM",
                color = Color(0xFFE2E8F0),
                fontSize = 9.5.sp,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
            )
        }
    }
}

private data class QuadData<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

private fun initAllMapLayers(style: Style, context: android.content.Context, darkMode: Boolean) {
    val emptyFc = FeatureCollection.fromFeatures(emptyList())

    // 1) طبقة الأساس Raster
    val initUrl = LocalTileServer.tileUrlTemplate(context, "sat", allowNetwork = true)
    style.addSource(RasterSource("base-raster-src", TileSet("2.2.0", initUrl).apply { minZoom = 0f; maxZoom = 19f }, 256))
    style.addLayer(RasterLayer("base-raster-layer", "base-raster-src"))

    // 2) الحدائق والمسطحات المائية (تبرز في نمط الشوارع وتندمج بنعومة في الستلايت)
    style.addSource(GeoJsonSource("parks-src", YemenVectorGeoJsonBuilder.buildParksGeoJson()))
    style.addLayer(
        FillLayer("parks-layer", "parks-src").withProperties(
            PropertyFactory.fillColor(
                Expression.match(
                    Expression.get("kind"),
                    Expression.literal("#10B981"),
                    Expression.stop("water", Expression.literal("#38BDF8"))
                )
            ),
            PropertyFactory.fillOpacity(0.16f)
        )
    )

    // 3) خطوط الشوارع اليمنية الرئيسية والفرعية
    style.addSource(GeoJsonSource("roads-src", YemenVectorGeoJsonBuilder.buildRoadsGeoJson()))
    style.addLayer(
        LineLayer("roads-layer", "roads-src").withProperties(
            PropertyFactory.lineColor(
                Expression.switchCase(
                    Expression.get("hw"),
                    Expression.literal("#FBBF24"),
                    Expression.literal("#E2E8F0")
                )
            ),
            PropertyFactory.lineWidth(
                Expression.interpolate(
                    Expression.linear(),
                    Expression.zoom(),
                    Expression.stop(10, 1.4f),
                    Expression.stop(14, 3.2f),
                    Expression.stop(17, 5.8f)
                )
            ),
            PropertyFactory.lineOpacity(0.55f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
        )
    )

    // 4) مباني ثلاثية الأبعاد حقيقية (تظهر عند تفعيل 3D)
    style.addSource(GeoJsonSource("buildings-3d-src", emptyFc))
    style.addLayer(
        FillExtrusionLayer("buildings-3d-layer", "buildings-3d-src").withProperties(
            PropertyFactory.fillExtrusionColor(Expression.get("color")),
            PropertyFactory.fillExtrusionHeight(Expression.get("height")),
            PropertyFactory.fillExtrusionBase(0f),
            PropertyFactory.fillExtrusionOpacity(0.78f),
            PropertyFactory.visibility(Property.NONE)
        )
    )

    // 5) مناطق التغطية الضعيفة والموثوقية والزلازل والخريطة الحرارية
    style.addSource(GeoJsonSource("deadzones-src", emptyFc))
    style.addLayer(
        FillLayer("deadzones-layer", "deadzones-src").withProperties(
            PropertyFactory.fillColor("#EF4444"),
            PropertyFactory.fillOpacity(0.22f)
        )
    )
    style.addSource(GeoJsonSource("reliability-src", emptyFc))
    style.addLayer(
        FillLayer("reliability-layer", "reliability-src").withProperties(
            PropertyFactory.fillColor(Expression.get("color")),
            PropertyFactory.fillOpacity(0.24f)
        )
    )
    style.addSource(GeoJsonSource("heatmap-src", emptyFc))
    style.addLayer(
        HeatmapLayer("heatmap-layer", "heatmap-src").withProperties(
            PropertyFactory.heatmapRadius(24f),
            PropertyFactory.heatmapIntensity(1.2f),
            PropertyFactory.heatmapOpacity(0.75f)
        )
    )

    // 6) المسار النشط + أسهم الاتجاه + نقطة الوجهة
    style.addSource(GeoJsonSource("route-remaining-src", emptyFc))
    style.addLayer(
        LineLayer("route-casing-layer", "route-remaining-src").withProperties(
            PropertyFactory.lineColor("#1E3A8A"),
            PropertyFactory.lineWidth(10.5f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
        )
    )
    style.addLayer(
        LineLayer("route-core-layer", "route-remaining-src").withProperties(
            PropertyFactory.lineColor("#00E5FF"),
            PropertyFactory.lineWidth(6.2f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
        )
    )
    style.addSource(GeoJsonSource("route-chevrons-src", emptyFc))
    style.addLayer(
        SymbolLayer("route-chevrons-layer", "route-chevrons-src").withProperties(
            PropertyFactory.iconImage(MapLibreIconAtlas.ICON_ROUTE_CHEVRON),
            PropertyFactory.iconRotate(Expression.get("bearing")),
            PropertyFactory.iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_MAP),
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconSize(0.8f)
        )
    )

    // 7) أسماء الشوارع والمعالم والجولات
    style.addSource(GeoJsonSource("road-labels-src", emptyFc))
    style.addLayer(
        SymbolLayer("road-labels-layer", "road-labels-src").withProperties(
            PropertyFactory.iconImage(Expression.get("labelImg")),
            PropertyFactory.iconAllowOverlap(false),
            PropertyFactory.iconIgnorePlacement(false),
            PropertyFactory.iconSize(0.72f)
        )
    )

    style.addSource(GeoJsonSource("landmarks-src", emptyFc))
    style.addLayer(
        SymbolLayer("landmarks-pins-layer", "landmarks-src").withProperties(
            PropertyFactory.iconImage(Expression.get("icon")),
            PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
            PropertyFactory.iconAllowOverlap(false),
            PropertyFactory.iconPadding(3f),
            PropertyFactory.iconSize(0.75f)
        )
    )
    style.addLayer(
        SymbolLayer("landmarks-labels-layer", "landmarks-src").withProperties(
            PropertyFactory.iconImage(Expression.get("labelImg")),
            PropertyFactory.iconAnchor(Property.ICON_ANCHOR_TOP),
            PropertyFactory.iconOffset(arrayOf(0f, 2f)),
            PropertyFactory.iconOptional(true),
            PropertyFactory.iconAllowOverlap(false),
            PropertyFactory.iconSize(0.78f)
        )
    )

    // 8) التجمعات الذكية للمزودين والمتاجر والعقارات (Cluster)
    style.addSource(
        GeoJsonSource(
            "entities-src",
            emptyFc,
            GeoJsonOptions().withCluster(true).withClusterRadius(48).withClusterMaxZoom(15)
        )
    )
    style.addLayer(
        CircleLayer("entities-clusters-layer", "entities-src")
            .withFilter(Expression.has("point_count"))
            .withProperties(
                PropertyFactory.circleColor(
                    Expression.step(
                        Expression.get("point_count"),
                        Expression.literal("#2563EB"),
                        Expression.stop(10, Expression.literal("#10B981")),
                        Expression.stop(40, Expression.literal("#F59E0B"))
                    )
                ),
                PropertyFactory.circleRadius(
                    Expression.step(
                        Expression.get("point_count"),
                        Expression.literal(17f),
                        Expression.stop(10, Expression.literal(21f)),
                        Expression.stop(40, Expression.literal(25f))
                    )
                ),
                PropertyFactory.circleStrokeColor("#FFFFFF"),
                PropertyFactory.circleStrokeWidth(2.4f)
            )
    )
    style.addLayer(
        SymbolLayer("entities-cluster-count-layer", "entities-src")
            .withFilter(Expression.has("point_count"))
            .withProperties(
                PropertyFactory.textField(Expression.toString(Expression.get("point_count"))),
                PropertyFactory.textFont(arrayOf("Noto Sans Bold")),
                PropertyFactory.textSize(12.5f),
                PropertyFactory.textColor("#FFFFFF"),
                PropertyFactory.textIgnorePlacement(true),
                PropertyFactory.textAllowOverlap(true)
            )
    )
    style.addLayer(
        SymbolLayer("entities-pins-layer", "entities-src")
            .withFilter(Expression.not(Expression.has("point_count")))
            .withProperties(
                PropertyFactory.iconImage(Expression.get("icon")),
                PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconSize(0.92f)
            )
    )

    // 9) معالم المسار + سلامة الطريق + الزلازل + الوجهة + نقطة المستخدم
    style.addSource(GeoJsonSource("corridor-pois-src", emptyFc))
    style.addLayer(
        SymbolLayer("corridor-pois-layer", "corridor-pois-src").withProperties(
            PropertyFactory.iconImage(Expression.get("icon")),
            PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconSize(0.85f)
        )
    )

    style.addSource(GeoJsonSource("roadsafety-src", emptyFc))
    style.addLayer(
        SymbolLayer("roadsafety-layer", "roadsafety-src").withProperties(
            PropertyFactory.iconImage(MapLibreIconAtlas.ICON_HAZARD),
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconSize(0.88f)
        )
    )

    style.addSource(GeoJsonSource("earthquakes-src", emptyFc))
    style.addLayer(
        CircleLayer("earthquakes-layer", "earthquakes-src").withProperties(
            PropertyFactory.circleColor("#F97316"),
            PropertyFactory.circleRadius(8f),
            PropertyFactory.circleOpacity(0.72f),
            PropertyFactory.circleStrokeColor("#FFFFFF"),
            PropertyFactory.circleStrokeWidth(1.5f)
        )
    )

    style.addSource(GeoJsonSource("route-dest-src", emptyFc))
    style.addLayer(
        SymbolLayer("route-dest-layer", "route-dest-src").withProperties(
            PropertyFactory.iconImage(MapLibreIconAtlas.ICON_DEST_FLAG),
            PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconSize(1.05f)
        )
    )

    style.addSource(GeoJsonSource("waypoints-src", emptyFc))
    style.addLayer(
        SymbolLayer("waypoints-layer", "waypoints-src").withProperties(
            PropertyFactory.iconImage(MapLibreIconAtlas.ICON_DEST_FLAG),
            PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconSize(1.05f)
        )
    )

    style.addSource(GeoJsonSource("user-src", emptyFc))
    style.addLayer(
        CircleLayer("user-halo-layer", "user-src").withProperties(
            PropertyFactory.circleColor("#3B82F6"),
            PropertyFactory.circleRadius(20f),
            PropertyFactory.circleOpacity(0.24f),
            PropertyFactory.circlePitchAlignment(Property.CIRCLE_PITCH_ALIGNMENT_MAP)
        )
    )
    style.addLayer(
        SymbolLayer("user-puck-layer", "user-src").withProperties(
            PropertyFactory.iconImage(MapLibreIconAtlas.ICON_USER_PUCK),
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconIgnorePlacement(true),
            PropertyFactory.iconSize(0.95f)
        )
    )

    @Suppress("UNUSED_VARIABLE")
    val unusedDark = darkMode
}
