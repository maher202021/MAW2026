package com.serviseyem.navigation

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.provider.Settings
import android.view.WindowManager
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.serviseyem.ui.MainViewModel
import com.serviseyem.ui.screens.map.components.OfflineInteractiveMap
import com.serviseyem.ui.screens.map.engine.YemenVectorGeoJsonBuilder
import com.serviseyem.utils.LandmarkAddressStore
import com.serviseyem.utils.LocationHealth
import com.serviseyem.utils.LocationStatus
import com.serviseyem.utils.PlaceSearch
import com.serviseyem.utils.PlaceSearchOutcome
import com.serviseyem.utils.RecentDestinations
import com.serviseyem.utils.VisualThemePalette
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import java.util.Locale

/**
 * 🧭 NavigationScreen
 * الشاشة الموحدة للملاحة المباشرة (تنسيق محرك الموقع، الصوت، حساب المسار، وعرض الخريطة واللوحات).
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun NavigationScreen(
    themeColors: VisualThemePalette,
    viewModel: MainViewModel? = null,
    initialTargetLat: Double = 15.3547,
    initialTargetLng: Double = 44.2066,
    initialTargetName: String = "المركز الطبي الاستشاري - شارع حدة",
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val coroutineScope = rememberCoroutineScope()

    // 1. Production Location Engine & Sensors
    val locationEngine = remember { LocationEngine(context) }
    val locationFix by locationEngine.locationFlow.collectAsState()
    val compassHeading by locationEngine.compassHeadingFlow.collectAsState()
    val isGpsWeak by locationEngine.isGpsLostFlow.collectAsState()

    // 2. Production Voice Guidance Engine
    val navigationVoice = remember { NavigationVoice(context) }
    val isVoiceMuted by navigationVoice.isMuted.collectAsState()
    val isArabicVoiceSupported by navigationVoice.isArabicSupported.collectAsState()
    val isTtsInitialized by navigationVoice.isTtsInitialized.collectAsState()

    // Screen-on and Foreground Service management
    DisposableEffect(Unit) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        locationEngine.startNavigationTracking()
        val hasFineLoc = androidx.core.content.ContextCompat.checkSelfPermission(
            context, android.Manifest.permission.ACCESS_FINE_LOCATION
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (hasFineLoc) {
            NavigationForegroundService.startService(context, "جاري بدء الملاحة إلى $initialTargetName", "", "--:--")
        }

        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            locationEngine.destroy()
            navigationVoice.destroy()
            NavigationForegroundService.stopService(context)
        }
    }

    // Destinations & Pickers
    var targetLat by remember { mutableDoubleStateOf(initialTargetLat) }
    var targetLng by remember { mutableDoubleStateOf(initialTargetLng) }
    var targetName by remember { mutableStateOf(initialTargetName) }
    var showDestChooser by remember { mutableStateOf(false) }
    var showValhallaDialog by remember { mutableStateOf(false) }
    var showPlacesDownload by remember { mutableStateOf(false) }
    var pickingOnNavMap by remember { mutableStateOf(false) }
    var pickedNavPoint by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var statusBannerText by remember { mutableStateOf<String?>(null) }
    var hasAnnouncedArrival by remember { mutableStateOf(false) }
    var is3DModeActive by remember { mutableStateOf(true) }
    var showReportHazardDialog by remember { mutableStateOf(false) }

    val providersList = viewModel?.providers?.collectAsState()?.value ?: emptyList()
    val storesList = viewModel?.stores?.collectAsState()?.value ?: emptyList()
    val propertiesList = viewModel?.properties?.collectAsState()?.value ?: emptyList()
    val addressStore = remember { LandmarkAddressStore(context) }
    var savedAddresses by remember { mutableStateOf(addressStore.all()) }

    // Corridor POIs, map style, and camera-follow state
    var corridorPois by remember { mutableStateOf<List<CorridorPoi>>(emptyList()) }
    var userAlongMeters by remember { mutableDoubleStateOf(0.0) }
    var selectedCorridorPoiId by remember { mutableStateOf<String?>(null) }
    var navMapStyle by remember { mutableStateOf("osm_streets") }
    var isFollowingUser by remember { mutableStateOf(true) }
    var corridorLookupJob by remember { mutableStateOf<Job?>(null) }

    // Offline / Valhalla State
    var hasValhallaFiles by remember { mutableStateOf(OfflineMapLifecycleManager.getInstance(context).isOfflineDataAvailable()) }
    val realNavigator = remember { RealValhallaNavigator(context) }

    // Active Route State
    var routeResult by remember { mutableStateOf<NavigationRouteResult?>(null) }
    var activeInstructionIndex by remember { mutableIntStateOf(0) }
    var currentInstruction by remember { mutableStateOf("انطلق نحو مسار الرحلة") }
    var nextTurnManeuver by remember { mutableStateOf(ManeuverType.START) }
    var distanceToNextTurnMeters by remember { mutableDoubleStateOf(0.0) }
    var remainingDistanceText by remember { mutableStateOf("جاري الحساب...") }
    var estimatedTimeText by remember { mutableStateOf("جاري الحساب...") }
    var estimatedArrivalClock by remember { mutableStateOf("--:--") }
    var totalTripDistanceMeters by remember { mutableDoubleStateOf(1000.0) }
    var tripProgressFraction by remember { mutableFloatStateOf(0.0f) }

    // Off-route tracking
    var offRouteConsecutiveSeconds by remember { mutableIntStateOf(0) }
    var isRerouting by remember { mutableStateOf(false) }

    // Search state
    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<NavigationSearchResult>>(emptyList()) }
    var searchMessage by remember { mutableStateOf<String?>(null) }
    var canDownloadPlacesFromSearch by remember { mutableStateOf(false) }
    var isSearching by remember { mutableStateOf(false) }
    var searchJob by remember { mutableStateOf<Job?>(null) }

    // [نظام خرائط وملاحة عالمي - ملكنا]
    fun isValidGps(lat: Double, lng: Double): Boolean =
        lat != 0.0 && lng != 0.0 && !lat.isNaN() && !lng.isNaN() && lat in -90.0..90.0 && lng in -180.0..180.0

    val hasValidStartGps = isValidGps(locationFix.latitude, locationFix.longitude)
    var useSimulatedYemenOrigin by remember { mutableStateOf(false) }
    var userOverrodeOutOfRegionGps by remember { mutableStateOf(false) }
    LaunchedEffect(
        hasValidStartGps,
        locationFix.latitude,
        locationFix.longitude,
        targetLat,
        targetLng,
        userOverrodeOutOfRegionGps
    ) {
        if (hasValidStartGps &&
            !userOverrodeOutOfRegionGps &&
            !YemenVectorGeoJsonBuilder.isInYemen(locationFix.latitude, locationFix.longitude) &&
            YemenVectorGeoJsonBuilder.isInYemen(targetLat, targetLng)
        ) {
            useSimulatedYemenOrigin = true
        }
    }
    val simStartLat = (targetLat - 0.014).coerceIn(11.6, 19.4)
    val simStartLng = (targetLng - 0.011).coerceIn(41.6, 54.4)
    val effectiveStartLat = if (useSimulatedYemenOrigin) simStartLat else locationFix.latitude
    val effectiveStartLng = if (useSimulatedYemenOrigin) simStartLng else locationFix.longitude
    val hasEffectiveStart = useSimulatedYemenOrigin || hasValidStartGps
    val vmLat by (viewModel?.userLatitude?.collectAsState() ?: remember { mutableDoubleStateOf(0.0) })
    val vmLng by (viewModel?.userLongitude?.collectAsState() ?: remember { mutableDoubleStateOf(0.0) })
    val vmAcc by (viewModel?.userAccuracyMeters?.collectAsState() ?: remember { mutableFloatStateOf(30f) })
    LaunchedEffect(viewModel, vmLat, vmLng) {
        if (!hasValidStartGps && isValidGps(vmLat, vmLng)) {
            locationEngine.seedInitialLocation(vmLat, vmLng, vmAcc)
        }
        viewModel?.startLocationUpdates()
    }
    val locationStatus = remember(
        locationFix.latitude,
        locationFix.longitude,
        locationFix.accuracyMeters,
        locationFix.timestamp
    ) {
        LocationHealth.evaluate(
            context = context,
            lat = locationFix.latitude,
            lng = locationFix.longitude,
            accuracyM = locationFix.accuracyMeters,
            timestampMs = locationFix.timestamp
        )
    }

    val navPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        if (perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        ) {
            locationEngine.startNavigationTracking()
            NavigationForegroundService.startService(
                context,
                currentInstruction,
                remainingDistanceText,
                estimatedArrivalClock
            )
        }
    }

    // Multi-route, travel modes, preview tracker & share states
    var travelMode by remember { mutableStateOf(TravelMode.CAR) }
    var routeAlternatives by remember { mutableStateOf<List<RouteAlternative>>(emptyList()) }
    var selectedAltIndex by remember { mutableIntStateOf(0) }
    val alternativeRouteCoords = remember(routeAlternatives, selectedAltIndex) {
        routeAlternatives.mapIndexedNotNull { idx, alt ->
            if (idx == selectedAltIndex) null else alt.result.points.map { it.lat to it.lon }
        }
    }
    var isPreviewTracking by remember { mutableStateOf(false) }
    var previewFraction by remember { mutableFloatStateOf(0f) }
    var isPreviewPlaying by remember { mutableStateOf(false) }
    var previewSpeed by remember { mutableIntStateOf(1) }
    var showShareDialog by remember { mutableStateOf(false) }

    BackHandler(enabled = true) {
        when {
            showShareDialog -> showShareDialog = false
            isPreviewTracking -> {
                isPreviewPlaying = false
                isPreviewTracking = false
            }
            showReportHazardDialog -> showReportHazardDialog = false
            showDestChooser -> showDestChooser = false
            showValhallaDialog -> showValhallaDialog = false
            showPlacesDownload -> showPlacesDownload = false
            pickingOnNavMap -> {
                pickingOnNavMap = false
                pickedNavPoint = null
            }
            searchQuery.isNotEmpty() -> {
                searchQuery = ""
                searchResults = emptyList()
                searchMessage = null
            }
            else -> onBackClick()
        }
    }

    // Map engine & resilience
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var navEngineController by remember { mutableStateOf<com.serviseyem.ui.screens.map.engine.MapEngineController?>(null) }
    var useLegacyNavFallback by remember { mutableStateOf(false) }
    var activeRouteCoords by remember { mutableStateOf<List<Pair<Double, Double>>>(emptyList()) }
    var activeRouteProgressIdx by remember { mutableIntStateOf(0) }
    var activeHazards by remember { mutableStateOf<List<com.serviseyem.utils.RoadHazard>>(emptyList()) }
    var isHudCompact by remember { mutableStateOf(false) }
    var tappedRoadPoint by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var hasTilesLoaded by remember { mutableStateOf(false) }
    var hasWebError by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        activeHazards = com.serviseyem.utils.RoadHazardManager.getActiveHazards(context)
    }

    DisposableEffect(Unit) {
        onDispose {
            searchJob?.cancel()
            searchJob = null
            corridorLookupJob?.cancel()
            corridorLookupJob = null
            runCatching {
                webViewRef?.apply {
                    stopLoading()
                    removeJavascriptInterface("NavBridge")
                    loadUrl("about:blank")
                    removeAllViews()
                    destroy()
                }
            }
            webViewRef = null
        }
    }

    LaunchedEffect(hasTilesLoaded, hasWebError) {
        if (!hasTilesLoaded && !hasWebError) {
            delay(7_000L)
            if (!hasTilesLoaded && statusBannerText == null) {
                statusBannerText = "تحميل البلاطات بطيء — الخريطة تعتمد المسار المحلي أو المخابئ المتوفرة"
            }
        }
    }

    LaunchedEffect(isTtsInitialized, isArabicVoiceSupported) {
        if (isTtsInitialized && !isArabicVoiceSupported && statusBannerText == null) {
            statusBannerText = "تنبيه: صوت اللغة العربية غير مثبّت في محرك النطق بالهاتف — فعّله من إعدادات إمكانية الوصول/النطق."
        }
    }

    fun applySelectedRoute(
        result: NavigationRouteResult.Success,
        originLat: Double,
        originLng: Double,
        announce: Boolean
    ) {
        routeResult = result
        totalTripDistanceMeters = result.totalDistanceMeters.coerceAtLeast(1.0)
        tripProgressFraction = 0.02f
        activeRouteCoords = result.points.map { it.lat to it.lon }
        activeRouteProgressIdx = 0
        remainingDistanceText = HaversinePrecisionNavigator.formatDistanceArabic(result.totalDistanceMeters)
        estimatedTimeText = HaversinePrecisionNavigator.formatDurationArabic(result.estimatedDurationSeconds)

        val arrivalTimeMillis = System.currentTimeMillis() + (result.estimatedDurationSeconds * 1000L)
        val sdf = java.text.SimpleDateFormat("hh:mm a", Locale("ar"))
        estimatedArrivalClock = sdf.format(java.util.Date(arrivalTimeMillis))

        if (result.instructions.isNotEmpty()) {
            activeInstructionIndex = 0
            val first = result.instructions.first()
            currentInstruction = first.text
            nextTurnManeuver = first.maneuverType
            distanceToNextTurnMeters = first.segmentDistance

            if (announce) {
                navigationVoice.speak(
                    "بدء الملاحة إلى $targetName. ${first.text}",
                    queueMode = android.speech.tts.TextToSpeech.QUEUE_FLUSH
                )
            }
        } else {
            distanceToNextTurnMeters = 0.0
        }

        NavigationForegroundService.updateNotification(
            context,
            currentInstruction,
            remainingDistanceText,
            estimatedArrivalClock
        )

        val coordsJson = JSONArray().apply {
            result.points.forEach { pt ->
                put(JSONArray().apply {
                    put(pt.lat)
                    put(pt.lon)
                })
            }
        }.toString()

        val maneuversJson = JSONArray().apply {
            result.instructions
                .asSequence()
                .mapNotNull { step ->
                    val pt = when {
                        isValidGps(step.maneuverLat, step.maneuverLon) ->
                            RoutePoint(step.maneuverLat, step.maneuverLon)
                        step.shapeIndex in result.points.indices ->
                            result.points[step.shapeIndex]
                        else -> null
                    } ?: return@mapNotNull null
                    if (step.maneuverType == ManeuverType.START && step.streetName.isBlank()) {
                        return@mapNotNull null
                    }
                    Triple(step, pt.lat, pt.lon)
                }
                .take(24)
                .forEach { (step, la, lo) ->
                    put(org.json.JSONObject().apply {
                        put("lat", la)
                        put("lng", lo)
                        put("type", step.maneuverType.name)
                        put("street", step.streetName)
                        put("text", step.text)
                    })
                }
        }.toString()

        val argsObj = org.json.JSONObject().apply {
            put("sLat", originLat)
            put("sLng", originLng)
            put("eLat", targetLat)
            put("eLng", targetLng)
            put("coords", JSONArray(coordsJson))
            put("title", targetName)
        }.toString()
        val script = "if (window.renderNavigationRouteSafe) { window.renderNavigationRouteSafe($argsObj); } else if (window.renderNavigationRoute) { window.renderNavigationRoute($originLat, $originLng, $targetLat, $targetLng, $coordsJson, ${org.json.JSONObject.quote(targetName)}); } if (window.renderNavigationManeuvers) { window.renderNavigationManeuvers($maneuversJson); }"
        webViewRef?.post { webViewRef?.evaluateJavascript(script, null) }

        userAlongMeters = 0.0
        selectedCorridorPoiId = null
        corridorLookupJob?.cancel()
        corridorLookupJob = coroutineScope.launch {
            val found = RouteCorridorPoiFinder.findCorridorPois(
                context = context,
                routePoints = result.points,
                instructions = result.instructions,
                providers = providersList,
                stores = storesList,
                properties = propertiesList,
                savedAddresses = savedAddresses
            )
            corridorPois = found
            val poisJson = RouteCorridorPoiFinder.toJsonArray(found)
            webViewRef?.post {
                webViewRef?.evaluateJavascript(
                    "if (window.renderCorridorPois) { window.renderCorridorPois($poisJson); }",
                    null
                )
            }
        }
    }

    fun recalculateRoute(announce: Boolean = false) {
        hasAnnouncedArrival = false
        if (!hasEffectiveStart || !isValidGps(effectiveStartLat, effectiveStartLng)) {
            remainingDistanceText = "في انتظار GPS"
            estimatedTimeText = "--"
            currentInstruction = "جاري تحديد موقعك عبر GPS للانطلاق نحو $targetName"
            nextTurnManeuver = ManeuverType.START
            webViewRef?.post {
                webViewRef?.evaluateJavascript(
                    "if (window.centerOnDestination) { window.centerOnDestination($targetLat, $targetLng); }",
                    null
                )
            }
            isRerouting = false
            return
        }
        val originLat = effectiveStartLat
        val originLng = effectiveStartLng
        coroutineScope.launch {
            when (val outcome = realNavigator.calculateAlternativeRoutes(
                originLat,
                originLng,
                targetLat,
                targetLng,
                targetName,
                travelMode
            )) {
                is AlternativeRoutesOutcome.Success -> {
                    val alts = outcome.alternatives
                    routeAlternatives = alts
                    val clampedIdx = selectedAltIndex.coerceIn(0, alts.lastIndex)
                    selectedAltIndex = clampedIdx
                    applySelectedRoute(alts[clampedIdx].result, originLat, originLng, announce)
                }
                is AlternativeRoutesOutcome.Error -> {
                    routeAlternatives = emptyList()
                    routeResult = NavigationRouteResult.Error(
                        message = outcome.message,
                        isOutOfRegion = outcome.isOutOfRegion,
                        directDistanceMeters = outcome.directDistanceMeters
                    )
                    activeRouteCoords = emptyList()
                    activeRouteProgressIdx = 0
                    tripProgressFraction = 0.0f
                    remainingDistanceText = if (outcome.isOutOfRegion) "خارج النطاق" else "تعذر الحساب"
                    estimatedTimeText = "--"
                    estimatedArrivalClock = "--:--"
                    currentInstruction = outcome.message
                    nextTurnManeuver = ManeuverType.START
                    distanceToNextTurnMeters = 0.0
                }
            }
            isRerouting = false
        }
    }

    LaunchedEffect(targetLat, targetLng, travelMode, hasValhallaFiles, hasEffectiveStart, useSimulatedYemenOrigin) {
        previewFraction = 0f
        isPreviewPlaying = false
        recalculateRoute(announce = hasEffectiveStart && !isPreviewTracking)
    }

    LaunchedEffect(isPreviewTracking, isPreviewPlaying, previewSpeed, activeRouteCoords) {
        if (!isPreviewTracking || !isPreviewPlaying || activeRouteCoords.size < 2) return@LaunchedEffect
        val stepFraction = 0.0032f * previewSpeed.coerceIn(1, 2)
        while (isPreviewPlaying && isPreviewTracking) {
            delay(65L)
            val next = (previewFraction + stepFraction).coerceAtMost(1f)
            previewFraction = next
            val sample = samplePointAlongRoute(activeRouteCoords, next)
            navEngineController?.recenter(
                lat = sample.lat,
                lng = sample.lng,
                zoom = 16.5,
                bearing = sample.bearingDeg.toDouble(),
                tilt = if (is3DModeActive) 45.0 else 0.0
            )
            if (next >= 1f) {
                isPreviewPlaying = false
                break
            }
        }
    }

    LaunchedEffect(locationFix.latitude, locationFix.longitude, useSimulatedYemenOrigin) {
        val trackLat = if (useSimulatedYemenOrigin) simStartLat else locationFix.latitude
        val trackLng = if (useSimulatedYemenOrigin) simStartLng else locationFix.longitude
        if (!isValidGps(trackLat, trackLng)) return@LaunchedEffect
        val res = routeResult
        var distToNextTurn = 999.0
        if (res is NavigationRouteResult.Success && YemenVectorGeoJsonBuilder.isInYemen(trackLat, trackLng)) {
            // 1) تحديث المسافة المتبقية والتقدم والوقت المتوقع للوصول لحظياً عبر الإسقاط الهندسي على المسار
            val directRemaining = HaversinePrecisionNavigator.distanceMeters(
                trackLat, trackLng,
                targetLat, targetLng
            )
            val projection = if (res.points.size >= 2) {
                HaversinePrecisionNavigator.projectOntoRoute(
                    trackLat, trackLng,
                    res.points
                )
            } else null

            val remainingMeters = if (res.points.size > 2 && projection != null) {
                projection.remainingRouteMeters
            } else {
                directRemaining
            }
            userAlongMeters = projection?.alongMeters
                ?: (totalTripDistanceMeters - directRemaining).coerceAtLeast(0.0)
            if (projection != null && res.points.size >= 2) {
                val frac = (projection.alongMeters / projection.totalRouteMeters.coerceAtLeast(1.0)).coerceIn(0.0, 1.0)
                activeRouteProgressIdx = (frac * res.points.lastIndex).toInt().coerceIn(0, res.points.lastIndex)
            }

            remainingDistanceText = HaversinePrecisionNavigator.formatDistanceArabic(remainingMeters)
            tripProgressFraction = HaversinePrecisionNavigator.calculateTripProgress(totalTripDistanceMeters, remainingMeters)

            val estRemainingSeconds = if (res.points.size > 2 && res.totalDistanceMeters > 1.0 && locationFix.speedKmh < 8f) {
                ((res.estimatedDurationSeconds * (remainingMeters / res.totalDistanceMeters)).toInt()).coerceAtLeast(15)
            } else {
                val speedMps = (locationFix.speedKmh.coerceAtLeast(22f) * 1000.0) / 3600.0
                (remainingMeters / speedMps).toInt().coerceAtLeast(15)
            }
            estimatedTimeText = HaversinePrecisionNavigator.formatDurationArabic(estRemainingSeconds)
            val arrivalMillis = System.currentTimeMillis() + (estRemainingSeconds * 1000L)
            estimatedArrivalClock = java.text.SimpleDateFormat("hh:mm a", Locale("ar")).format(java.util.Date(arrivalMillis))

            // 2) اكتشاف الانحراف وإعادة التوجيه إذا كان المسار شارعياً (أكثر من نقطتين)
            if (res.points.size > 2) {
                val offRoute = realNavigator.isOffRoute(
                    trackLat,
                    trackLng,
                    locationFix.accuracyMeters,
                    res.points
                )
                if (offRoute) {
                    offRouteConsecutiveSeconds++
                    if (offRouteConsecutiveSeconds >= 3 && !isRerouting) {
                        isRerouting = true
                        currentInstruction = "جارٍ إعادة حساب المسار..."
                        com.serviseyem.utils.HapticFeedbackHelper.warning(context)
                        navigationVoice.announceReroute()
                        recalculateRoute(announce = false)
                        offRouteConsecutiveSeconds = 0
                    }
                } else {
                    offRouteConsecutiveSeconds = 0
                }
            }

            // 3) التدرج الحقيقي لخطوات الانعطاف والتنبيه الصوتي المسبق
            if (res.instructions.isNotEmpty() && activeInstructionIndex < res.instructions.size) {
                var idx = activeInstructionIndex
                while (idx < res.instructions.size - 1) {
                    val step = res.instructions[idx]
                    if (step.maneuverLat != 0.0 && step.maneuverLon != 0.0) {
                        val d = HaversinePrecisionNavigator.distanceMeters(
                            trackLat, trackLng,
                            step.maneuverLat, step.maneuverLon
                        )
                        if (d < 22.0) {
                            idx++
                            continue
                        }
                    }
                    break
                }
                if (idx != activeInstructionIndex) {
                    activeInstructionIndex = idx
                }

                val currentStep = res.instructions[activeInstructionIndex]
                currentInstruction = currentStep.text
                nextTurnManeuver = currentStep.maneuverType

                distToNextTurn = if (currentStep.maneuverLat != 0.0 && currentStep.maneuverLon != 0.0) {
                    HaversinePrecisionNavigator.distanceMeters(
                        trackLat, trackLng,
                        currentStep.maneuverLat, currentStep.maneuverLon
                    )
                } else {
                    directRemaining.coerceAtMost(currentStep.segmentDistance.coerceAtLeast(30.0))
                }
                distanceToNextTurnMeters = distToNextTurn

                if (!res.isApproximate && res.points.size > 2) {
                    navigationVoice.processTurnAnnouncement(
                        instructionKey = "${activeInstructionIndex}_${currentStep.maneuverType}",
                        instructionText = currentStep.text,
                        distanceToTurnMeters = distToNextTurn,
                        currentSpeedKmh = locationFix.speedKmh
                    )
                }
            }

            NavigationForegroundService.updateNotification(
                context,
                currentInstruction,
                remainingDistanceText,
                estimatedArrivalClock
            )

            // 4) إعلان الوصول في كافة أوضاع الملاحة
            val arrivalCheckDist = minOf(directRemaining, remainingMeters)
            if (arrivalCheckDist <= 35.0 && !hasAnnouncedArrival) {
                hasAnnouncedArrival = true
                currentInstruction = "وصلت إلى وجهتك: $targetName"
                nextTurnManeuver = ManeuverType.DESTINATION
                navigationVoice.announceArrival(targetName)
            }
        }

        val smartZoom = if (distToNextTurn < 200.0) 18 else 15
        val effectiveHeading = if (locationFix.speedKmh > 4f && locationFix.bearingDegrees > 0f) {
            locationFix.bearingDegrees
        } else {
            compassHeading
        }
        val script = "if (window.updateUserPosition) { window.updateUserPosition($trackLat, $trackLng, $effectiveHeading); } if (window.applySmartZoom) { window.applySmartZoom($smartZoom); }"
        webViewRef?.post { webViewRef?.evaluateJavascript(script, null) }
    }

    LaunchedEffect(compassHeading) {
        if (hasEffectiveStart && isValidGps(effectiveStartLat, effectiveStartLng) && locationFix.speedKmh <= 4f) {
            val script = "if (window.updateUserPosition) { window.updateUserPosition($effectiveStartLat, $effectiveStartLng, $compassHeading); }"
            webViewRef?.post { webViewRef?.evaluateJavascript(script, null) }
        }
    }

    LaunchedEffect(searchQuery) {
        if (searchQuery.trim().length < 2) {
            searchResults = emptyList()
            searchMessage = null
            canDownloadPlacesFromSearch = false
            isSearching = false
            return@LaunchedEffect
        }
        searchJob?.cancel()
        searchJob = coroutineScope.launch {
            delay(220)
            isSearching = true
            searchMessage = null
            canDownloadPlacesFromSearch = false
            val query = searchQuery.trim()
            val anchorLat = if (isValidGps(locationFix.latitude, locationFix.longitude)) locationFix.latitude else targetLat
            val anchorLng = if (isValidGps(locationFix.latitude, locationFix.longitude)) locationFix.longitude else targetLng
            when (val outcome = PlaceSearch.search(
                context = context,
                query = query,
                providers = providersList,
                stores = storesList,
                userLat = anchorLat,
                userLng = anchorLng
            )) {
                is PlaceSearchOutcome.Results -> {
                    searchResults = outcome.items.map { res ->
                        NavigationSearchResult(
                            title = res.shortName,
                            subtitle = res.displayName,
                            lat = res.latitude,
                            lng = res.longitude,
                            isLocal = outcome.source != "online" || res.category == "provider" || res.category == "store"
                        )
                    }.distinctBy { "${it.lat},${it.lng}" }
                }
                is PlaceSearchOutcome.Message -> {
                    searchResults = emptyList()
                    searchMessage = outcome.text
                    canDownloadPlacesFromSearch = outcome.canDownloadPlaces
                }
            }
            isSearching = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF14202E))
    ) {
        LaunchedEffect(pickingOnNavMap) {
            webViewRef?.evaluateJavascript("if (window.setPickMode) { window.setPickMode($pickingOnNavMap); }", null)
        }

        if (hasWebError) {
            OfflineInteractiveMap(
                userCoords = Pair(
                    if (hasEffectiveStart) effectiveStartLat else targetLat,
                    if (hasEffectiveStart) effectiveStartLng else targetLng
                ),
                nearbyProviders = providersList,
                nearbyStores = storesList,
                nearbyProperties = emptyList(),
                dynamicOffsets = emptyMap(),
                selectedCity = "صنعاء",
                zoomScale = 1.0f,
                onZoomScaleChange = {},
                panOffset = androidx.compose.ui.geometry.Offset.Zero,
                onPanOffsetChange = {},
                selectedEntity = null,
                onProviderSelected = {},
                onStoreSelected = {},
                onPropertySelected = {},
                onDeselect = {},
                pickMode = pickingOnNavMap,
                onMapPicked = { la, lo ->
                    if (pickingOnNavMap) pickedNavPoint = la to lo
                },
                modifier = Modifier.fillMaxSize()
            )
        } else if (com.serviseyem.utils.NavConfig.MAP_ENGINE == com.serviseyem.utils.MapEngineType.MAPLIBRE && !useLegacyNavFallback) {
            val effectiveHeading = if (locationFix.speedKmh > 4f && locationFix.bearingDegrees > 0f) {
                locationFix.bearingDegrees
            } else {
                compassHeading
            }
            val previewSample = if (isPreviewTracking && activeRouteCoords.size >= 2) {
                samplePointAlongRoute(activeRouteCoords, previewFraction)
            } else null
            MapLibreNavigationView(
                userLat = previewSample?.lat ?: effectiveStartLat,
                userLng = previewSample?.lng ?: effectiveStartLng,
                hasValidUserGps = (previewSample != null) || hasEffectiveStart,
                headingDeg = previewSample?.bearingDeg ?: effectiveHeading,
                speedKmh = locationFix.speedKmh,
                targetLat = targetLat,
                targetLng = targetLng,
                targetName = targetName,
                routeCoords = activeRouteCoords,
                alternativeRouteCoords = alternativeRouteCoords,
                routeProgressIndex = previewSample?.pointIndex ?: activeRouteProgressIdx,
                distanceToNextTurnMeters = distanceToNextTurnMeters,
                corridorPois = corridorPois,
                hazards = activeHazards,
                navMapStyle = navMapStyle,
                is3DMode = is3DModeActive,
                isFollowingUser = if (isPreviewTracking) false else isFollowingUser,
                pickMode = pickingOnNavMap,
                isHudCompact = isHudCompact,
                onFollowingChanged = { following -> isFollowingUser = following },
                onMapPicked = { la, lo ->
                    if (pickingOnNavMap) pickedNavPoint = la to lo
                },
                onRoadTapped = { la, lo ->
                    tappedRoadPoint = la to lo
                },
                onAlternativeRouteTapped = { tappedAltIdx ->
                    val origIndices = routeAlternatives.indices.filter { it != selectedAltIndex }
                    val pickedOrigIdx = origIndices.getOrNull(tappedAltIdx)
                    if (pickedOrigIdx != null && pickedOrigIdx in routeAlternatives.indices) {
                        selectedAltIndex = pickedOrigIdx
                        applySelectedRoute(
                            routeAlternatives[pickedOrigIdx].result,
                            effectiveStartLat,
                            effectiveStartLng,
                            announce = false
                        )
                        android.widget.Toast.makeText(
                            context,
                            "تم التبديل إلى: ${routeAlternatives[pickedOrigIdx].labelAr}",
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    }
                },
                onCorridorPoiTapped = { poi ->
                    selectedCorridorPoiId = poi.id
                    isFollowingUser = false
                    navEngineController?.flyTo(poi.lat, poi.lng, 17.5)
                },
                onTilesReady = {
                    hasTilesLoaded = true
                    if (statusBannerText?.startsWith("تحميل البلاطات بطيء") == true) {
                        statusBannerText = null
                    }
                },
                onControllerReady = { navEngineController = it },
                onFatal = { _ ->
                    navEngineController = null
                    useLegacyNavFallback = true
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        webViewRef = this
                        setLayerType(android.view.View.LAYER_TYPE_HARDWARE, null)
                        setBackgroundColor(android.graphics.Color.parseColor("#14202E"))
                        if (com.serviseyem.utils.OfflineTileInterceptor.migrateCacheIfNeeded(ctx)) {
                            clearCache(true)
                        }
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.useWideViewPort = true
                        settings.cacheMode = WebSettings.LOAD_DEFAULT
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        @Suppress("DEPRECATION")
                        settings.allowFileAccessFromFileURLs = false
                        @Suppress("DEPRECATION")
                        settings.allowUniversalAccessFromFileURLs = false
                        addJavascriptInterface(
                            object {
                                @android.webkit.JavascriptInterface
                                fun onNavMapPicked(lat: Double, lng: Double) {
                                    post {
                                        if (pickingOnNavMap) {
                                            pickedNavPoint = lat to lng
                                        }
                                    }
                                }

                                @android.webkit.JavascriptInterface
                                fun onTilesLoaded() {
                                    post { hasTilesLoaded = true }
                                }

                                @android.webkit.JavascriptInterface
                                fun onTilesFailed() {
                                    post {
                                        if (!hasTilesLoaded && !com.serviseyem.utils.OfflineTileInterceptor.hasAnyInstalledRegions(ctx)) {
                                            statusBannerText = "تعذر تحميل بلاطات الإنترنت — جاري استخدام مسار التوجيه المحلي"
                                        }
                                    }
                                }

                                @android.webkit.JavascriptInterface
                                fun onFollowStateChanged(following: Boolean) {
                                    post { isFollowingUser = following }
                                }
                            },
                            "NavBridge"
                        )
                        webViewClient = object : WebViewClient() {
                            override fun shouldInterceptRequest(
                                view: WebView?,
                                request: android.webkit.WebResourceRequest?
                            ): android.webkit.WebResourceResponse? {
                                return com.serviseyem.utils.OfflineTileInterceptor.intercept(ctx, request)
                                    ?: super.shouldInterceptRequest(view, request)
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                view?.evaluateJavascript("if (window.setPickMode) { window.setPickMode($pickingOnNavMap); }", null)
                                view?.evaluateJavascript("if (window.set3DNavigationMode) { window.set3DNavigationMode($is3DModeActive); }", null)
                                view?.evaluateJavascript("if (window.setNavMapStyle) { window.setNavMapStyle('$navMapStyle'); }", null)
                                if (corridorPois.isNotEmpty()) {
                                    val poisJson = RouteCorridorPoiFinder.toJsonArray(corridorPois)
                                    view?.evaluateJavascript("if (window.renderCorridorPois) { window.renderCorridorPois($poisJson); }", null)
                                }
                                coroutineScope.launch {
                                    val hazards = com.serviseyem.utils.RoadHazardManager.getActiveHazards(ctx)
                                    if (hazards.isNotEmpty()) {
                                        val arr = org.json.JSONArray()
                                        hazards.forEach { h ->
                                            arr.put(org.json.JSONObject().apply {
                                                put("lat", h.latitude)
                                                put("lng", h.longitude)
                                                put("title", h.typeLabelArabic)
                                                put("desc", h.description)
                                                put("icon", when (h.type) {
                                                    "ROAD_BLOCK" -> "🚫"
                                                    "FLOOD" -> "🌊"
                                                    "ACCIDENT" -> "💥"
                                                    "TRAFFIC" -> "🚗"
                                                    else -> "⚠️"
                                                })
                                            })
                                        }
                                        view?.post {
                                            view.evaluateJavascript("if (window.renderRoadHazards) { window.renderRoadHazards(${arr}); }", null)
                                        }
                                    }
                                }
                                recalculateRoute()
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: android.webkit.WebResourceRequest?,
                                error: android.webkit.WebResourceError?
                            ) {
                                super.onReceivedError(view, request, error)
                                if (request?.isForMainFrame == true) {
                                    hasWebError = true
                                }
                            }
                        }
                        val htmlContent = buildNavigationLeafletHtml(
                            effectiveStartLat,
                            effectiveStartLng,
                            targetLat,
                            targetLng,
                            targetName,
                            preferOsmOffline = com.serviseyem.utils.OfflineTileInterceptor.hasAnyInstalledRegions(ctx)
                        )
                        loadDataWithBaseURL("https://openstreetmap.org", htmlContent, "text/html", "UTF-8", null)
                    }
                },
                update = { view -> webViewRef = view }
            )
        }

        if (is3DModeActive && navMapStyle == "osm_streets") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0x66CFE2F3), Color.Transparent)
                        )
                    )
            )
        }

        val nextStepObj = (routeResult as? NavigationRouteResult.Success)
            ?.instructions
            ?.getOrNull(activeInstructionIndex + 1)

        NavigationTopHudColumn(
            hasValhallaFiles = hasValhallaFiles,
            isVoiceMuted = isVoiceMuted,
            statusBannerText = statusBannerText,
            isGpsWeak = isGpsWeak,
            searchQuery = searchQuery,
            isSearching = isSearching,
            searchResults = searchResults,
            searchMessage = searchMessage,
            canDownloadPlacesFromSearch = canDownloadPlacesFromSearch,
            nextTurnManeuver = nextTurnManeuver,
            currentInstruction = currentInstruction,
            distanceToNextTurnMeters = distanceToNextTurnMeters,
            targetName = targetName,
            onBackClick = onBackClick,
            onOpenValhallaDialog = { showValhallaDialog = true },
            onOpenDestChooser = { showDestChooser = true },
            onToggleMute = { navigationVoice.toggleMute() },
            onDismissBanner = { statusBannerText = null },
            onSearchQueryChange = { searchQuery = it },
            onClearSearch = { searchQuery = "" },
            onSelectSearchResult = { result ->
                RecentDestinations(context).add(result.title, result.lat, result.lng)
                targetLat = result.lat
                targetLng = result.lng
                targetName = result.title
                searchQuery = ""
                searchResults = emptyList()
                searchMessage = null
                recalculateRoute(announce = true)
            },
            onOpenPlacesDownload = { showPlacesDownload = true },
            locationStatus = locationStatus,
            onLocationStatusAction = {
                when (locationStatus) {
                    is LocationStatus.NoPermission -> navPermissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                    is LocationStatus.ProviderOff -> runCatching {
                        context.startActivity(
                            Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                    else -> locationEngine.startNavigationTracking()
                }
            },
            corridorPois = corridorPois,
            onFocusPoi = { poi ->
                selectedCorridorPoiId = poi.id
                isFollowingUser = false
                navEngineController?.flyTo(poi.lat, poi.lng, 17.5)
                val quotedId = org.json.JSONObject.quote(poi.id)
                val script = "if (window.focusCorridorPoi) { window.focusCorridorPoi(${poi.lat}, ${poi.lng}, $quotedId); }"
                webViewRef?.post { webViewRef?.evaluateJavascript(script, null) }
            },
            onFocusDestination = {
                isFollowingUser = false
                navEngineController?.flyTo(targetLat, targetLng, 16.5, if (is3DModeActive) 52.0 else 0.0)
                webViewRef?.post {
                    webViewRef?.evaluateJavascript(
                        "if (window.centerOnDestination) { window.centerOnDestination($targetLat, $targetLng); }",
                        null
                    )
                }
            },
            isHudCompact = isHudCompact,
            onToggleHudCompact = { isHudCompact = !isHudCompact },
            nextStepInstruction = nextStepObj?.text,
            nextStepDistanceMeters = nextStepObj?.segmentDistance ?: 0.0,
            navMapStyle = navMapStyle
        )

        NavigationFloatingWidgets(
            is3DMode = is3DModeActive,
            navMapStyle = navMapStyle,
            isFollowingUser = isFollowingUser,
            onCycleMapStyle = {
                navMapStyle = when (navMapStyle) {
                    "osm_streets" -> "satellite_hybrid"
                    "satellite_hybrid" -> "night"
                    else -> "osm_streets"
                }
                com.serviseyem.utils.HapticFeedbackHelper.tick(context)
                webViewRef?.post {
                    webViewRef?.evaluateJavascript("if (window.setNavMapStyle) { window.setNavMapStyle('$navMapStyle'); }", null)
                }
            },
            onToggle3D = {
                is3DModeActive = !is3DModeActive
                com.serviseyem.utils.HapticFeedbackHelper.tick(context)
                val script = "if (window.set3DNavigationMode) { window.set3DNavigationMode($is3DModeActive); }"
                webViewRef?.post { webViewRef?.evaluateJavascript(script, null) }
            },
            onZoomIn = {
                com.serviseyem.utils.HapticFeedbackHelper.tick(context)
                val ctrl = navEngineController
                if (ctrl != null) ctrl.zoomIn()
                else webViewRef?.post { webViewRef?.evaluateJavascript("if (window.zoomIn) { window.zoomIn(); }", null) }
            },
            onZoomOut = {
                com.serviseyem.utils.HapticFeedbackHelper.tick(context)
                val ctrl = navEngineController
                if (ctrl != null) ctrl.zoomOut()
                else webViewRef?.post { webViewRef?.evaluateJavascript("if (window.zoomOut) { window.zoomOut(); }", null) }
            },
            onRecenterClick = {
                com.serviseyem.utils.HapticFeedbackHelper.click(context)
                isFollowingUser = true
                tappedRoadPoint = null
                if (hasEffectiveStart && isValidGps(effectiveStartLat, effectiveStartLng)) {
                    val hdg = if (locationFix.speedKmh > 4f && locationFix.bearingDegrees > 0f) locationFix.bearingDegrees else compassHeading
                    navEngineController?.recenter(
                        lat = effectiveStartLat,
                        lng = effectiveStartLng,
                        zoom = 17.0,
                        bearing = if (is3DModeActive) hdg.toDouble() else 0.0,
                        tilt = if (is3DModeActive) 58.0 else 0.0
                    )
                    val script = "if (window.centerOnUser) { window.centerOnUser($effectiveStartLat, $effectiveStartLng); }"
                    webViewRef?.post { webViewRef?.evaluateJavascript(script, null) }
                } else {
                    locationEngine.startNavigationTracking()
                    viewModel?.startLocationUpdates()
                    statusBannerText = "جاري التقاط إشارة GPS لتحديد موقعك..."
                }
            },
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 12.dp, top = 76.dp, bottom = 92.dp)
        )

        NavigationSideTelemetryWidgets(
            speedKmh = locationFix.speedKmh.toInt(),
            onReportHazardClick = {
                com.serviseyem.utils.HapticFeedbackHelper.click(context)
                showReportHazardDialog = true
            },
            onFocusDestinationClick = {
                com.serviseyem.utils.HapticFeedbackHelper.click(context)
                isFollowingUser = false
                navEngineController?.flyTo(targetLat, targetLng, 16.5, if (is3DModeActive) 52.0 else 0.0)
                webViewRef?.post {
                    webViewRef?.evaluateJavascript(
                        "if (window.centerOnDestination) { window.centerOnDestination($targetLat, $targetLng); }",
                        null
                    )
                }
            },
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 12.dp, top = 76.dp, bottom = 92.dp)
        )

        if (pickingOnNavMap) {
            NavigationPickOnMapBar(
                context = context,
                pickedNavPoint = pickedNavPoint,
                onCancel = {
                    pickingOnNavMap = false
                    pickedNavPoint = null
                },
                onConfirmStart = { label, la, lo ->
                    pickingOnNavMap = false
                    pickedNavPoint = null
                    RecentDestinations(context).add(label, la, lo)
                    targetLat = la
                    targetLng = lo
                    targetName = label
                    recalculateRoute(announce = true)
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(14.dp)
                    .fillMaxWidth()
            )
        } else if (tappedRoadPoint != null) {
            tappedRoadPoint?.let { (rLat, rLng) ->
                val userBaseLat = if (hasEffectiveStart) effectiveStartLat else targetLat
                val userBaseLng = if (hasEffectiveStart) effectiveStartLng else targetLng
                NavigationRoadTapCard(
                    context = context,
                    lat = rLat,
                    lng = rLng,
                    fromUserMeters = HaversinePrecisionNavigator.distanceMeters(userBaseLat, userBaseLng, rLat, rLng),
                    toDestMeters = HaversinePrecisionNavigator.distanceMeters(rLat, rLng, targetLat, targetLng),
                    routeCoords = activeRouteCoords,
                    corridorPois = corridorPois,
                    onSetDestination = { label, la, lo ->
                        tappedRoadPoint = null
                        RecentDestinations(context).add(label, la, lo)
                        targetLat = la
                        targetLng = lo
                        targetName = label
                        isFollowingUser = true
                        recalculateRoute(announce = true)
                    },
                    onDismiss = { tappedRoadPoint = null },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(14.dp)
                        .fillMaxWidth()
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val errorResult = routeResult as? NavigationRouteResult.Error
                if (errorResult != null) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xFF0F172A).copy(alpha = 0.96f),
                        border = BorderStroke(1.2.dp, Color(0xFFF59E0B).copy(alpha = 0.85f)),
                        shadowElevation = 12.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("navigation_out_of_region_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = errorResult.message,
                                color = Color.White,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        userOverrodeOutOfRegionGps = false
                                        useSimulatedYemenOrigin = true
                                        isFollowingUser = true
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5FF)),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("nav_simulate_yemen_origin_btn")
                                ) {
                                    Text(
                                        text = "محاكاة الانطلاق من صنعاء",
                                        color = Color(0xFF0F172A),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        userOverrodeOutOfRegionGps = true
                                        useSimulatedYemenOrigin = false
                                        locationEngine.startNavigationTracking()
                                        recalculateRoute(announce = false)
                                    },
                                    border = BorderStroke(1.dp, Color(0xFF38BDF8)),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("nav_retry_route_btn")
                                ) {
                                    Text("إعادة المحاولة", color = Color.White, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }

                if (!isHudCompact) {
                    NavigationRouteModesBar(
                        travelMode = travelMode,
                        alternatives = routeAlternatives,
                        selectedAltIndex = selectedAltIndex,
                        isPreviewTracking = isPreviewTracking,
                        onSelectTravelMode = { newMode ->
                            travelMode = newMode
                            com.serviseyem.utils.HapticFeedbackHelper.tick(context)
                        },
                        onSelectAlternative = { idx ->
                            if (idx in routeAlternatives.indices) {
                                selectedAltIndex = idx
                                previewFraction = 0f
                                isPreviewPlaying = false
                                applySelectedRoute(
                                    routeAlternatives[idx].result,
                                    effectiveStartLat,
                                    effectiveStartLng,
                                    announce = false
                                )
                            }
                        },
                        onTogglePreviewTracking = {
                            if (activeRouteCoords.size < 2) {
                                android.widget.Toast.makeText(context, "انتظر حساب المسار أولاً", android.widget.Toast.LENGTH_SHORT).show()
                            } else {
                                isPreviewTracking = !isPreviewTracking
                                if (isPreviewTracking) {
                                    isPreviewPlaying = true
                                    isFollowingUser = false
                                } else {
                                    isPreviewPlaying = false
                                    isFollowingUser = true
                                }
                            }
                        },
                        onSaveRouteOffline = {
                            val okRoute = routeResult as? NavigationRouteResult.Success
                            if (okRoute != null) {
                                val pref = routeAlternatives.getOrNull(selectedAltIndex)?.preference ?: RoutePreference.EASIEST
                                SavedRoutesManager.saveRoute(
                                    context = context,
                                    title = targetName,
                                    startLat = effectiveStartLat,
                                    startLng = effectiveStartLng,
                                    targetLat = targetLat,
                                    targetLng = targetLng,
                                    travelMode = travelMode,
                                    preference = pref,
                                    route = okRoute
                                )
                                android.widget.Toast.makeText(
                                    context,
                                    "💾 تم حفظ خط السير إلى «$targetName» للعمل بدون إنترنت",
                                    android.widget.Toast.LENGTH_LONG
                                ).show()
                            } else {
                                android.widget.Toast.makeText(context, "لا يوجد مسار جاهز للحفظ بعد", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        },
                        onShareRoute = {
                            if (routeResult is NavigationRouteResult.Success) {
                                showShareDialog = true
                            } else {
                                android.widget.Toast.makeText(context, "انتظر اكتمال حساب المسار للمشاركة", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                }

                if (isPreviewTracking && activeRouteCoords.size >= 2) {
                    val sample = samplePointAlongRoute(activeRouteCoords, previewFraction)
                    PreDepartureRouteTrackerBar(
                        fraction = previewFraction,
                        isPlaying = isPreviewPlaying,
                        speedMultiplier = previewSpeed,
                        sample = sample,
                        corridorPois = corridorPois,
                        onFractionChange = { newF ->
                            isPreviewPlaying = false
                            previewFraction = newF.coerceIn(0f, 1f)
                            val s = samplePointAlongRoute(activeRouteCoords, previewFraction)
                            navEngineController?.recenter(
                                lat = s.lat,
                                lng = s.lng,
                                zoom = 16.5,
                                bearing = s.bearingDeg.toDouble(),
                                tilt = if (is3DModeActive) 45.0 else 0.0
                            )
                        },
                        onTogglePlay = {
                            if (previewFraction >= 0.99f) previewFraction = 0f
                            isPreviewPlaying = !isPreviewPlaying
                        },
                        onToggleSpeed = {
                            previewSpeed = if (previewSpeed == 1) 2 else 1
                        },
                        onClose = {
                            isPreviewPlaying = false
                            isPreviewTracking = false
                            isFollowingUser = true
                        }
                    )
                }

                if (!isHudCompact) {
                    NavigationCorridorPoiStrip(
                        corridorPois = corridorPois,
                        userAlongMeters = userAlongMeters,
                        selectedPoiId = selectedCorridorPoiId,
                        onFocusPoi = { poi ->
                            selectedCorridorPoiId = poi.id
                            isFollowingUser = false
                            navEngineController?.flyTo(poi.lat, poi.lng, 17.5)
                            val quotedId = org.json.JSONObject.quote(poi.id)
                            val script = "if (window.focusCorridorPoi) { window.focusCorridorPoi(${poi.lat}, ${poi.lng}, $quotedId); }"
                            webViewRef?.post { webViewRef?.evaluateJavascript(script, null) }
                        },
                        onNavigateToPoi = { poi ->
                            selectedCorridorPoiId = null
                            RecentDestinations(context).add(poi.name, poi.lat, poi.lng)
                            targetLat = poi.lat
                            targetLng = poi.lng
                            targetName = poi.name
                            isFollowingUser = true
                            recalculateRoute(announce = true)
                        }
                    )
                }

                RealtimeNavigationProgressComponent(
                    isOfflineMode = hasValhallaFiles,
                    progressPercentage = tripProgressFraction,
                    remainingDistanceText = remainingDistanceText,
                    estimatedDurationText = estimatedTimeText,
                    estimatedArrivalTimeText = estimatedArrivalClock,
                    currentSpeedKmh = locationFix.speedKmh.toInt(),
                    currentInstruction = currentInstruction,
                    nextManeuver = nextTurnManeuver,
                    destinationName = targetName,
                    isVoiceMuted = isVoiceMuted,
                    onToggleVoice = { navigationVoice.toggleMute() },
                    onRecenterClick = {
                        isFollowingUser = true
                        if (hasEffectiveStart && isValidGps(effectiveStartLat, effectiveStartLng)) {
                            val hdg = if (locationFix.speedKmh > 4f && locationFix.bearingDegrees > 0f) locationFix.bearingDegrees else compassHeading
                            navEngineController?.recenter(
                                lat = effectiveStartLat,
                                lng = effectiveStartLng,
                                zoom = 17.2,
                                bearing = if (is3DModeActive) hdg.toDouble() else 0.0,
                                tilt = if (is3DModeActive) 58.0 else 0.0
                            )
                            val script = "if (window.centerOnUser) { window.centerOnUser($effectiveStartLat, $effectiveStartLng); }"
                            webViewRef?.post { webViewRef?.evaluateJavascript(script, null) }
                        } else {
                            locationEngine.startNavigationTracking()
                            viewModel?.startLocationUpdates()
                            statusBannerText = "جاري التقاط إشارة GPS لتحديد موقعك..."
                        }
                    },
                    onEndNavigationClick = {
                        navigationVoice.speak("تم إنهاء رحلة الملاحة بنجاح")
                        onBackClick()
                    }
                )
            }
        }
    }

    if (showShareDialog) {
        val okRoute = routeResult as? NavigationRouteResult.Success
        val pref = routeAlternatives.getOrNull(selectedAltIndex)?.preference ?: RoutePreference.EASIEST
        val shareBody = SavedRoutesManager.buildShareText(
            destinationTitle = targetName,
            startLat = effectiveStartLat,
            startLng = effectiveStartLng,
            targetLat = targetLat,
            targetLng = targetLng,
            distanceMeters = okRoute?.totalDistanceMeters ?: totalTripDistanceMeters,
            durationSeconds = okRoute?.estimatedDurationSeconds ?: 600,
            travelMode = travelMode,
            preference = pref,
            prominentLandmarks = corridorPois.take(5).map { it.name }
        )
        RouteShareChooserDialog(
            context = context,
            shareText = shareBody,
            destinationTitle = targetName,
            onDismiss = { showShareDialog = false }
        )
    }

    if (showReportHazardDialog) {
        com.serviseyem.ui.dialogs.ReportHazardDialog(
            latitude = if (hasEffectiveStart) effectiveStartLat else targetLat,
            longitude = if (hasEffectiveStart) effectiveStartLng else targetLng,
            onDismiss = { showReportHazardDialog = false },
            onHazardReported = {
                coroutineScope.launch {
                    val hazards = com.serviseyem.utils.RoadHazardManager.getActiveHazards(context)
                    activeHazards = hazards
                    if (hazards.isNotEmpty()) {
                        val arr = org.json.JSONArray()
                        hazards.forEach { h ->
                            arr.put(org.json.JSONObject().apply {
                                put("lat", h.latitude)
                                put("lng", h.longitude)
                                put("title", h.typeLabelArabic)
                                put("desc", h.description)
                                put("icon", when (h.type) {
                                    "ROAD_BLOCK" -> "🚫"
                                    "FLOOD" -> "🌊"
                                    "ACCIDENT" -> "💥"
                                    "TRAFFIC" -> "🚗"
                                    else -> "⚠️"
                                })
                            })
                        }
                        webViewRef?.post {
                            webViewRef?.evaluateJavascript("if (window.renderRoadHazards) { window.renderRoadHazards(${arr.toString()}); }", null)
                        }
                    }
                }
            }
        )
    }

    NavigationDialogsHost(
        context = context,
        showDestChooser = showDestChooser,
        showValhallaDialog = showValhallaDialog,
        showPlacesDownload = showPlacesDownload,
        userLat = if (hasEffectiveStart) effectiveStartLat else targetLat,
        userLng = if (hasEffectiveStart) effectiveStartLng else targetLng,
        providersList = providersList,
        storesList = storesList,
        savedAddresses = savedAddresses,
        addressStore = addressStore,
        onSavedAddressesUpdated = { savedAddresses = it },
        onDismissDestChooser = { showDestChooser = false },
        onPickDestination = { name, la, lo ->
            showDestChooser = false
            targetLat = la
            targetLng = lo
            targetName = name
            recalculateRoute(announce = true)
        },
        onStartMapPick = {
            showDestChooser = false
            pickedNavPoint = null
            pickingOnNavMap = true
        },
        onOpenPlacesDownload = {
            showDestChooser = false
            showPlacesDownload = true
        },
        onDismissValhallaDialog = { showValhallaDialog = false },
        onValhallaFilesUpdated = { msg, announce ->
            realNavigator.refreshEngine()
            hasValhallaFiles = OfflineMapLifecycleManager.getInstance(context).isOfflineDataAvailable()
            if (msg != null) statusBannerText = msg
            recalculateRoute(announce = announce)
        },
        onDismissPlacesDownload = { showPlacesDownload = false },
        onPlacesDownloadCompleted = { msg -> statusBannerText = msg }
    )
}

data class NavigationSearchResult(
    val title: String,
    val subtitle: String,
    val lat: Double,
    val lng: Double,
    val isLocal: Boolean
)
