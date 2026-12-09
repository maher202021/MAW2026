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
import org.maplibre.android.style.layers.BackgroundLayer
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
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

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
    alternativeRouteCoords: List<List<Pair<Double, Double>>> = emptyList(),
    routeDestinationName: String = "",
    corridorPois: List<CorridorPoi> = emptyList(),
    hasRealLocation: Boolean = true,
    isLiveGpsLocation: Boolean = hasRealLocation,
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

    val focusCenter = remember(userCoords, hasRealLocation, selectedCity, waypointMarkers, routeCoords) {
        val wp = waypointMarkers.firstOrNull()
        when {
            wp != null && YemenVectorGeoJsonBuilder.isInYemen(wp.second, wp.third) -> wp.second to wp.third
            routeCoords.isNotEmpty() && YemenVectorGeoJsonBuilder.isInYemen(routeCoords.last().first, routeCoords.last().second) ->
                routeCoords.last()
            selectedCity.isNotBlank() && selectedCity != "الكل" -> {
                val c = OfflineMapManager.getCityCoordinates(selectedCity)
                c.latitude to c.longitude
            }
            hasRealLocation && YemenVectorGeoJsonBuilder.isInYemen(userCoords.first, userCoords.second) -> userCoords
            else -> 15.3694 to 44.1910
        }
    }
    var cameraCenterYemen by remember { mutableStateOf(focusCenter) }
    LaunchedEffect(focusCenter) {
        cameraCenterYemen = focusCenter
    }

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
                        .zoom(zoom.coerceIn(0.0, maxZoom.coerceAtLeast(22).toDouble()))
                        .apply { if (tilt != null) tilt(tilt) }
                        .build()
                    m.animateCamera(CameraUpdateFactory.newCameraPosition(pos), 650)
                }

                override fun recenter(lat: Double, lng: Double, zoom: Double, bearing: Double, tilt: Double) {
                    val pos = CameraPosition.Builder()
                        .target(LatLng(lat, lng))
                        .zoom(zoom.coerceIn(0.0, maxZoom.coerceAtLeast(22).toDouble()))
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

    var appliedBaseBucket by remember { mutableStateOf("sat") }
    var appliedAllowNet by remember { mutableStateOf(true) }
    var appliedLabelsKey by remember { mutableStateOf("") }
    var appliedGibsKey by remember { mutableStateOf("") }
    var appliedEumetKey by remember { mutableStateOf("") }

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

        val isStreetsBucket = activeBucket == "streets" || activeBucket == "topo"
        val bgHex = when {
            isNightModeActive -> "#0F172A"
            activeBucket == "topo" -> "#CFE5F2"
            activeBucket == "streets" -> "#BBD9EC"
            else -> "#1E4D7B"
        }
        runCatching {
            mapViewRef?.setBackgroundColor(android.graphics.Color.parseColor(bgHex))
            style.getLayerAs<BackgroundLayer>("bg-base")?.setProperties(
                PropertyFactory.backgroundColor(bgHex)
            )
            style.getLayerAs<FillLayer>("parks-layer")?.setProperties(
                PropertyFactory.fillOpacity(if (isStreetsBucket) 0.78f else 0.24f)
            )
            style.getLayerAs<LineLayer>("local-roads-casing")?.setProperties(
                PropertyFactory.lineOpacity(if (isStreetsBucket) 0.86f else 0.42f)
            )
            style.getLayerAs<LineLayer>("local-roads-core")?.setProperties(
                PropertyFactory.lineOpacity(if (isStreetsBucket) 0.96f else 0.62f)
            )
            style.getLayerAs<LineLayer>("roads-casing")?.setProperties(
                PropertyFactory.lineOpacity(if (isStreetsBucket) 0.92f else 0.55f)
            )
            style.getLayerAs<LineLayer>("roads-layer")?.setProperties(
                PropertyFactory.lineOpacity(if (isStreetsBucket) 0.98f else 0.80f)
            )
        }

        val baseChanged = activeBucket != appliedBaseBucket || allowNet != appliedAllowNet
        if (baseChanged) {
            appliedBaseBucket = activeBucket
            appliedAllowNet = allowNet
            runCatching {
                style.removeLayer("base-raster-layer")
                style.removeSource("base-raster-src")
                val ts = TileSet("2.2.0", baseUrl).apply {
                    setMinZoom(0f)
                    setMaxZoom(if (activeBucket == "topo") 17f else 18f)
                }
                style.addSource(RasterSource("base-raster-src", ts, 256))
                val rasterLayer = RasterLayer("base-raster-layer", "base-raster-src").withProperties(
                    PropertyFactory.rasterFadeDuration(0f),
                    PropertyFactory.rasterBrightnessMax(if (isNightModeActive) 0.45f else 1.0f),
                    PropertyFactory.rasterSaturation(if (isNightModeActive) -0.35f else 0.08f)
                )
                style.addLayerAbove(rasterLayer, "bg-base")
            }
        } else {
            runCatching {
                style.getLayerAs<RasterLayer>("base-raster-layer")?.setProperties(
                    PropertyFactory.rasterFadeDuration(0f),
                    PropertyFactory.rasterBrightnessMax(if (isNightModeActive) 0.45f else 1.0f),
                    PropertyFactory.rasterSaturation(if (isNightModeActive) -0.35f else 0.08f)
                )
            }
        }

        val showRefLabels = isLabelsOverlayActive && activeBucket in setOf("sat", "eox", "wayback")
        val showGibs = isNasaGibsActive && !isDataSaverActive
        val showEumet = eumetEnabled && eumetLayer.isNotBlank() && !isDataSaverActive
        val labelsKey = "${showRefLabels}_$allowNet"
        val gibsKey = "${showGibs}_$gibsProduct"
        val eumetKey = "${showEumet}_$eumetLayer"

        // طبقة NASA GIBS
        if (baseChanged || gibsKey != appliedGibsKey) {
            appliedGibsKey = gibsKey
            runCatching {
                style.removeLayer("gibs-raster-layer")
                style.removeSource("gibs-raster-src")
                if (showGibs) {
                    val gUrl = LocalTileServer.tileUrlTemplate(context, "gibs", allowNetwork = true, gibsProduct = gibsProduct)
                    val gts = TileSet("2.2.0", gUrl).apply {
                        setMinZoom(0f)
                        setMaxZoom(if (gibsProduct == "landtemp") 7f else 9f)
                    }
                    style.addSource(RasterSource("gibs-raster-src", gts, 256))
                    style.addLayerAbove(
                        RasterLayer("gibs-raster-layer", "gibs-raster-src").withProperties(
                            PropertyFactory.rasterFadeDuration(0f),
                            PropertyFactory.rasterOpacity(0.86f)
                        ),
                        "base-raster-layer"
                    )
                }
            }
        }

        // طبقة EUMETSAT Meteosat
        if (baseChanged || eumetKey != appliedEumetKey) {
            appliedEumetKey = eumetKey
            runCatching {
                style.removeLayer("eumet-raster-layer")
                style.removeSource("eumet-raster-src")
                if (showEumet) {
                    val eUrl = LocalTileServer.tileUrlTemplate(context, "eumet", allowNetwork = true, eumetLayer = eumetLayer)
                    val ets = TileSet("2.2.0", eUrl).apply { setMinZoom(0f); setMaxZoom(11f) }
                    style.addSource(RasterSource("eumet-raster-src", ets, 256))
                    val anchor = if (style.getLayer("gibs-raster-layer") != null) "gibs-raster-layer" else "base-raster-layer"
                    style.addLayerAbove(
                        RasterLayer("eumet-raster-layer", "eumet-raster-src").withProperties(
                            PropertyFactory.rasterFadeDuration(0f),
                            PropertyFactory.rasterOpacity(0.74f)
                        ),
                        anchor
                    )
                }
            }
        }

        // طبقة التسميات المرجعية (تبقى دائماً فوق الصور الجوية والطقس)
        if (baseChanged || labelsKey != appliedLabelsKey || gibsKey != appliedGibsKey || eumetKey != appliedEumetKey) {
            appliedLabelsKey = labelsKey
            runCatching {
                style.removeLayer("labels-raster-layer")
                style.removeSource("labels-raster-src")
                if (showRefLabels) {
                    val lts = TileSet("2.2.0", labelsUrl).apply { setMinZoom(0f); setMaxZoom(18f) }
                    style.addSource(RasterSource("labels-raster-src", lts, 256))
                    val anchor = when {
                        style.getLayer("eumet-raster-layer") != null -> "eumet-raster-layer"
                        style.getLayer("gibs-raster-layer") != null -> "gibs-raster-layer"
                        else -> "base-raster-layer"
                    }
                    style.addLayerAbove(
                        RasterLayer("labels-raster-layer", "labels-raster-src").withProperties(
                            PropertyFactory.rasterFadeDuration(0f),
                            PropertyFactory.rasterOpacity(0.92f)
                        ),
                        anchor
                    )
                }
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
        val target = if (hasRealLocation && YemenVectorGeoJsonBuilder.isInYemen(userCoords.first, userCoords.second)) {
            userCoords
        } else {
            focusCenter
        }
        m.animateCamera(
            CameraUpdateFactory.newCameraPosition(
                CameraPosition.Builder()
                    .target(LatLng(target.first, target.second))
                    .zoom(16.2)
                    .build()
            ),
            550
        )
    }

    var didAutoCenterYemenGps by remember { mutableStateOf(false) }

    // تحديث نقطة موقع المستخدم (خضراء لـ GPS الحي / زرقاء للموقع النشط) وإظهارها دائماً داخل اليمن
    LaunchedEffect(styleReady, userCoords, hasRealLocation, isLiveGpsLocation) {
        val m = mapRef
        val style = m?.style ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect
        val inYemen = YemenVectorGeoJsonBuilder.isInYemen(userCoords.first, userCoords.second)
        val dotLat = if (inYemen) userCoords.first else focusCenter.first
        val dotLng = if (inYemen) userCoords.second else focusCenter.second
        val fc = YemenVectorGeoJsonBuilder.buildUserPointGeoJson(dotLat, dotLng)
        style.getSourceAs<GeoJsonSource>("user-src")?.setGeoJson(fc)
        val showUser = hasRealLocation || inYemen
        val dotHex = if (isLiveGpsLocation) "#10B981" else "#2563EB"
        val haloHex = if (isLiveGpsLocation) "#10B981" else "#3B82F6"
        val iconId = if (isLiveGpsLocation) MapLibreIconAtlas.ICON_USER_PUCK_GREEN else MapLibreIconAtlas.ICON_USER_PUCK
        style.getLayerAs<CircleLayer>("user-halo-layer")?.setProperties(
            PropertyFactory.circleColor(haloHex),
            PropertyFactory.visibility(if (showUser) Property.VISIBLE else Property.NONE)
        )
        style.getLayerAs<CircleLayer>("user-dot-core-layer")?.setProperties(
            PropertyFactory.circleColor(dotHex),
            PropertyFactory.visibility(if (showUser) Property.VISIBLE else Property.NONE)
        )
        style.getLayerAs<SymbolLayer>("user-puck-layer")?.setProperties(
            PropertyFactory.iconImage(iconId),
            PropertyFactory.visibility(if (showUser) Property.VISIBLE else Property.NONE)
        )
        if (isLiveGpsLocation && inYemen && !didAutoCenterYemenGps && selectedCity == "الكل" && waypointMarkers.isEmpty()) {
            didAutoCenterYemenGps = true
            m.animateCamera(
                CameraUpdateFactory.newCameraPosition(
                    CameraPosition.Builder()
                        .target(LatLng(dotLat, dotLng))
                        .zoom(15.2)
                        .build()
                ),
                550
            )
        }
    }

    // تحديث المعالم + الشوارع + المباني 3D في الخلفية بدون حجب واجهة المستخدم
    LaunchedEffect(styleReady, cameraCenterYemen.first, cameraCenterYemen.second, isNightModeActive, isLabelsOverlayActive) {
        val style = mapRef?.style ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect

        val halo = if (isNightModeActive) "#0F172A" else "#FFFFFF"
        val textHex = if (isNightModeActive) "#F8FAFC" else "#0F172A"

        val bundle = withContext(Dispatchers.Default) {
            val rawLm = YemenVectorGeoJsonBuilder.buildLandmarksGeoJson(
                context, cameraCenterYemen.first, cameraCenterYemen.second, 0.30
            )
            val lmBadged = MapLibreStyleHelper.attachLabelBadges(context, rawLm, textHex, halo, 11f, maxBadges = 120)
            val blds = YemenVectorGeoJsonBuilder.buildBuildings3DGeoJson(
                context, cameraCenterYemen.first, cameraCenterYemen.second
            )
            val localRoads = YemenVectorGeoJsonBuilder.buildLocalRoadDetailsGeoJson(
                cameraCenterYemen.first, cameraCenterYemen.second
            )
            val rMids = MapLibreStyleHelper.buildRoadMidpointsGeoJson(
                context,
                YemenVectorGeoJsonBuilder.buildRoadsGeoJson(),
                darkMode = isNightModeActive
            )
            MapVectorBundle(lmBadged.first, lmBadged.second, blds, localRoads, rMids)
        }

        if (!style.isFullyLoaded) return@LaunchedEffect
        MapLibreStyleHelper.registerBitmaps(style, bundle.lmBitmaps)
        MapLibreStyleHelper.registerBitmaps(style, bundle.roadMids.second)
        style.getSourceAs<GeoJsonSource>("landmarks-src")?.setGeoJson(bundle.landmarks)
        style.getSourceAs<GeoJsonSource>("buildings-3d-src")?.setGeoJson(bundle.buildings)
        style.getSourceAs<GeoJsonSource>("local-roads-src")?.setGeoJson(bundle.localRoads)
        style.getSourceAs<GeoJsonSource>("road-labels-src")?.setGeoJson(bundle.roadMids.first)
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

    // تحديث المسار + المسارات البديلة + المعالم على المسار + الدبابيس المحددة
    LaunchedEffect(styleReady, routeCoords, alternativeRouteCoords, routeDestinationName, corridorPois, waypointMarkers) {
        val style = mapRef?.style ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect
        val bundle = withContext(Dispatchers.Default) {
            YemenVectorGeoJsonBuilder.buildRouteGeoJson(routeCoords, 0, routeDestinationName)
        }
        val altFc = withContext(Dispatchers.Default) {
            val features = alternativeRouteCoords.mapIndexedNotNull { idx, pts ->
                if (pts.size < 2) null
                else Feature.fromGeometry(
                    LineString.fromLngLats(pts.map { (la, lo) -> Point.fromLngLat(lo, la) })
                ).apply { addNumberProperty("routeIndex", idx) }
            }
            FeatureCollection.fromFeatures(features)
        }
        val cPois = withContext(Dispatchers.Default) {
            YemenVectorGeoJsonBuilder.buildCorridorPoisGeoJson(corridorPois)
        }
        val (wpsFc, wpBadges) = withContext(Dispatchers.Default) {
            val rawWps = YemenVectorGeoJsonBuilder.buildWaypointsGeoJson(waypointMarkers)
            MapLibreStyleHelper.attachLabelBadges(
                context = context,
                fc = rawWps,
                fontSizeSp = 12f,
                maxBadges = 16,
                pillStyle = true,
                pillBorderHex = "#00E5FF"
            )
        }
        if (!style.isFullyLoaded) return@LaunchedEffect
        MapLibreStyleHelper.registerBitmaps(style, wpBadges)
        style.getSourceAs<GeoJsonSource>("alt-routes-src")?.setGeoJson(altFc)
        style.getSourceAs<GeoJsonSource>("route-remaining-src")?.setGeoJson(bundle.remaining)
        style.getSourceAs<GeoJsonSource>("route-chevrons-src")?.setGeoJson(bundle.chevrons)
        style.getSourceAs<GeoJsonSource>("route-dest-src")?.setGeoJson(bundle.destination)
        style.getSourceAs<GeoJsonSource>("corridor-pois-src")?.setGeoJson(cPois)
        style.getSourceAs<GeoJsonSource>("waypoints-src")?.setGeoJson(wpsFc)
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
                            map.setMaxZoomPreference(maxZoom.coerceAtLeast(22).toDouble())
                            map.setMinZoomPreference(0.0)

                            val initPos = CameraPosition.Builder()
                                .target(LatLng(focusCenter.first, focusCenter.second))
                                .zoom(14.8)
                                .tilt(if (mapMode == MapMode.VELA_3D || tiltAngle > 0f) 46.0 else 0.0)
                                .build()
                            map.cameraPosition = initPos

                            val initBg = when {
                                isNightModeActive -> "#0F172A"
                                activeBucket == "topo" -> "#CFE5F2"
                                activeBucket == "streets" -> "#BBD9EC"
                                else -> "#1E4D7B"
                            }
                            setBackgroundColor(android.graphics.Color.parseColor(initBg))
                            val baseJson = MapLibreStyleHelper.buildBaseStyleJson(ctx, initBg)
                            map.setStyle(Style.Builder().fromJson(baseJson)) { style ->
                                MapLibreIconAtlas.registerAll(ctx, style)
                                initAllMapLayers(style, ctx, isNightModeActive, activeBucket)
                                styleReady = true
                            }

                            map.addOnCameraIdleListener {
                                val tgt = map.cameraPosition.target ?: return@addOnCameraIdleListener
                                if (YemenVectorGeoJsonBuilder.isInYemen(tgt.latitude, tgt.longitude)) {
                                    val moved = kotlin.math.abs(tgt.latitude - cameraCenterYemen.first) > 0.02 ||
                                        kotlin.math.abs(tgt.longitude - cameraCenterYemen.second) > 0.02
                                    if (moved) {
                                        cameraCenterYemen = tgt.latitude to tgt.longitude
                                    }
                                }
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

private data class MapVectorBundle(
    val landmarks: FeatureCollection,
    val lmBitmaps: Map<String, android.graphics.Bitmap>,
    val buildings: FeatureCollection,
    val localRoads: FeatureCollection,
    val roadMids: Pair<FeatureCollection, Map<String, android.graphics.Bitmap>>
)

private fun initAllMapLayers(
    style: Style,
    context: android.content.Context,
    darkMode: Boolean,
    initialBucket: String
) {
    val emptyFc = FeatureCollection.fromFeatures(emptyList())
    val isStreetsInit = initialBucket == "streets" || initialBucket == "topo"

    // 1) طبقة الأساس Raster
    val initUrl = LocalTileServer.tileUrlTemplate(context, initialBucket, allowNetwork = true)
    style.addSource(
        RasterSource(
            "base-raster-src",
            TileSet("2.2.0", initUrl).apply {
                minZoom = 0f
                maxZoom = if (initialBucket == "topo") 17f else 18f
            },
            256
        )
    )
    style.addLayer(
        RasterLayer("base-raster-layer", "base-raster-src").withProperties(
            PropertyFactory.rasterFadeDuration(0f)
        )
    )

    // 2) الحدائق والمسطحات المائية (تبرز في نمط الشوارع وتندمج بنعومة في الستلايت)
    style.addSource(GeoJsonSource("parks-src", YemenVectorGeoJsonBuilder.buildParksGeoJson()))
    style.addLayer(
        FillLayer("parks-layer", "parks-src").withProperties(
            PropertyFactory.fillColor(
                Expression.match(
                    Expression.get("kind"),
                    Expression.literal("#DCE8D5"),
                    Expression.stop("water", Expression.literal("#AADAFF"))
                )
            ),
            PropertyFactory.fillOpacity(if (isStreetsInit) 0.78f else 0.24f)
        )
    )

    // 3) شبكة الشوارع الفرعية والرئيسية (Casing + Core واضحة كلياً أوفلاين وأونلاين)
    style.addSource(GeoJsonSource("local-roads-src", emptyFc))
    style.addLayer(
        LineLayer("local-roads-casing", "local-roads-src").withProperties(
            PropertyFactory.lineColor(if (darkMode) "#334155" else "#D4CFC3"),
            PropertyFactory.lineWidth(
                Expression.interpolate(
                    Expression.linear(),
                    Expression.zoom(),
                    Expression.stop(11, 0.8f),
                    Expression.stop(14, 4.2f),
                    Expression.stop(17, 9.0f)
                )
            ),
            PropertyFactory.lineOpacity(if (isStreetsInit) 0.86f else 0.42f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
        )
    )
    style.addLayer(
        LineLayer("local-roads-core", "local-roads-src").withProperties(
            PropertyFactory.lineColor(if (darkMode) "#1E293B" else "#FFFFFF"),
            PropertyFactory.lineWidth(
                Expression.interpolate(
                    Expression.linear(),
                    Expression.zoom(),
                    Expression.stop(11, 0.5f),
                    Expression.stop(14, 2.6f),
                    Expression.stop(17, 6.2f)
                )
            ),
            PropertyFactory.lineOpacity(if (isStreetsInit) 0.96f else 0.62f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
        )
    )

    style.addSource(GeoJsonSource("roads-src", YemenVectorGeoJsonBuilder.buildRoadsGeoJson()))
    style.addLayer(
        LineLayer("roads-casing", "roads-src").withProperties(
            PropertyFactory.lineColor(if (darkMode) "#334155" else "#D4CFC3"),
            PropertyFactory.lineWidth(
                Expression.interpolate(
                    Expression.linear(),
                    Expression.zoom(),
                    Expression.stop(10, 2.6f),
                    Expression.stop(14, 6.2f),
                    Expression.stop(17, 10.5f)
                )
            ),
            PropertyFactory.lineOpacity(if (isStreetsInit) 0.92f else 0.55f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
        )
    )
    style.addLayer(
        LineLayer("roads-layer", "roads-src").withProperties(
            PropertyFactory.lineColor(
                Expression.switchCase(
                    Expression.get("hw"),
                    Expression.literal(if (darkMode) "#475569" else "#FEF3C7"),
                    Expression.literal(if (darkMode) "#334155" else "#FFFFFF")
                )
            ),
            PropertyFactory.lineWidth(
                Expression.interpolate(
                    Expression.linear(),
                    Expression.zoom(),
                    Expression.stop(10, 1.8f),
                    Expression.stop(14, 4.4f),
                    Expression.stop(17, 7.8f)
                )
            ),
            PropertyFactory.lineOpacity(if (isStreetsInit) 0.98f else 0.80f),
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

    // 6) المسارات البديلة + المسار النشط + أسهم الاتجاه + نقطة الوجهة
    style.addSource(GeoJsonSource("alt-routes-src", emptyFc))
    style.addLayer(
        LineLayer("alt-routes-layer", "alt-routes-src").withProperties(
            PropertyFactory.lineColor("#64748B"),
            PropertyFactory.lineWidth(6.5f),
            PropertyFactory.lineOpacity(0.68f),
            PropertyFactory.lineDasharray(arrayOf(2.0f, 1.5f)),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
        )
    )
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
            PropertyFactory.iconIgnorePlacement(true),
            PropertyFactory.iconSize(1.12f)
        )
    )
    style.addLayer(
        SymbolLayer("waypoints-labels-layer", "waypoints-src").withProperties(
            PropertyFactory.iconImage(Expression.get("labelImg")),
            PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
            PropertyFactory.iconOffset(arrayOf(0f, -44f)),
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconIgnorePlacement(true),
            PropertyFactory.iconSize(0.92f)
        )
    )

    style.addSource(GeoJsonSource("user-src", emptyFc))
    style.addLayer(
        CircleLayer("user-halo-layer", "user-src").withProperties(
            PropertyFactory.circleColor("#3B82F6"),
            PropertyFactory.circleRadius(24f),
            PropertyFactory.circleOpacity(0.24f),
            PropertyFactory.circleStrokeColor("#60A5FA"),
            PropertyFactory.circleStrokeWidth(1.2f),
            PropertyFactory.circlePitchAlignment(Property.CIRCLE_PITCH_ALIGNMENT_MAP)
        )
    )
    style.addLayer(
        CircleLayer("user-dot-core-layer", "user-src").withProperties(
            PropertyFactory.circleColor("#2563EB"),
            PropertyFactory.circleRadius(8.5f),
            PropertyFactory.circleStrokeColor("#FFFFFF"),
            PropertyFactory.circleStrokeWidth(2.8f),
            PropertyFactory.circlePitchAlignment(Property.CIRCLE_PITCH_ALIGNMENT_MAP)
        )
    )
    style.addLayer(
        SymbolLayer("user-puck-layer", "user-src").withProperties(
            PropertyFactory.iconImage(MapLibreIconAtlas.ICON_USER_PUCK),
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconIgnorePlacement(true),
            PropertyFactory.iconSize(1.0f)
        )
    )

    @Suppress("UNUSED_VARIABLE")
    val unusedDark = darkMode
}
