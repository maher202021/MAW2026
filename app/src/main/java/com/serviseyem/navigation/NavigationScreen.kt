package com.serviseyem.navigation

import android.annotation.SuppressLint
import android.app.Activity
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.serviseyem.ui.MainViewModel
import com.serviseyem.ui.screens.map.utils.OfflineYemenGazetteer
import com.serviseyem.utils.OfflineTileInterceptor
import com.serviseyem.utils.VisualThemePalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

/**
 * 🧭 NavigationScreen
 * شاشة ملاحة نظيفة بأسلوب خرائط جوجل (85%+ خريطة مفتوحة):
 * - بطاقة توجيه علوية واحدة أنيقة بلون أخضر داكن مع زر القائمة المنسدلة الموحّدة لكل الأدوات
 * - شريط سفلي مصغّر افتراضياً مع زر تصغير/توسيع لعرض التقدم والمسارات البديلة وتجربة المسار
 * - رسم مؤكد للمسار الأزرق والأسهم والمعالم المحلية عبر nav3d.html سواء أونلاين أو أوفلاين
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

    val initialSeedLat = viewModel?.userLatitude?.value?.takeIf { it != 0.0 && !it.isNaN() } ?: 15.3694
    val initialSeedLng = viewModel?.userLongitude?.value?.takeIf { it != 0.0 && !it.isNaN() } ?: 44.1910
    val locationEngine = remember { LocationEngine(context, initialLat = initialSeedLat, initialLon = initialSeedLng) }
    val locationFix by locationEngine.locationFlow.collectAsState()
    val isGpsWeak by locationEngine.isGpsLostFlow.collectAsState()

    val navigationVoice = remember { NavigationVoice(context) }
    val isVoiceMuted by navigationVoice.isMuted.collectAsState()

    DisposableEffect(Unit) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        locationEngine.startNavigationTracking()
        OfflineYemenGazetteer.warmUp(context)

        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            locationEngine.destroy()
            navigationVoice.destroy()
            NavigationForegroundService.stopService(context)
        }
    }

    var targetLat by remember { mutableDoubleStateOf(initialTargetLat) }
    var targetLng by remember { mutableDoubleStateOf(initialTargetLng) }
    var targetName by remember { mutableStateOf(initialTargetName) }
    var hasAnnouncedArrival by remember { mutableStateOf(false) }
    var lastVoiceStepIndex by remember { mutableIntStateOf(-1) }
    var isFollowCameraEnabled by remember { mutableStateOf(true) }

    val hasValhallaFiles by remember {
        mutableStateOf(OfflineMapLifecycleManager.getInstance(context).isOfflineDataAvailable())
    }
    val realNavigator = remember { RealValhallaNavigator(context) }

    var alternativeRoutes by remember { mutableStateOf<List<RouteAlternativeOption>>(emptyList()) }
    var selectedRouteIndex by remember { mutableIntStateOf(0) }
    var activeInstructionIndex by remember { mutableIntStateOf(0) }
    var currentInstruction by remember { mutableStateOf("انطلق نحو مسار الرحلة") }
    var nextStepDistanceText by remember { mutableStateOf("الآن") }
    var currentStreetName by remember { mutableStateOf("") }
    var nextAfterInstruction by remember { mutableStateOf<Pair<ManeuverType, String>?>(null) }
    var nextTurnManeuver by remember { mutableStateOf(ManeuverType.START) }
    var remainingDistanceText by remember { mutableStateOf("جاري الحساب...") }
    var estimatedTimeText by remember { mutableStateOf("جاري الحساب...") }
    var estimatedArrivalClock by remember { mutableStateOf("--:--") }
    var tripProgressFraction by remember { mutableFloatStateOf(0.05f) }
    var selectedTravelMode by remember { mutableStateOf(NavTravelMode.CAR) }

    val configuredBaseLayer = remember(viewModel) {
        when (viewModel?.settings?.value?.defaultMapBaseLayer?.lowercase()) {
            "tactical_light", "streets" -> "tactical_light"
            "esri_streets" -> "esri_streets"
            "imagery", "esri_world_imagery" -> "imagery"
            else -> "esri_clarity"
        }
    }
    var navMapLayer by remember { mutableStateOf(configuredBaseLayer) }
    var is3DMode by remember { mutableStateOf(false) }
    var isSimulating by remember { mutableStateOf(false) }
    var isBottomExpanded by remember { mutableStateOf(false) }
    var isToolsMenuExpanded by remember { mutableStateOf(false) }
    var isSearchBarVisible by remember { mutableStateOf(false) }
    var roadTapInfo by remember { mutableStateOf<RoadTapInfo?>(null) }

    var offRouteConsecutiveSeconds by remember { mutableIntStateOf(0) }
    var isRerouting by remember { mutableStateOf(false) }
    var invalidDestinationNotice by remember { mutableStateOf(false) }

    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<NavigationSearchResult>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    var searchJob by remember { mutableStateOf<Job?>(null) }

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var isNavMapReady by remember { mutableStateOf(false) }

    val selectedRoute = alternativeRoutes.getOrNull(selectedRouteIndex) ?: alternativeRoutes.firstOrNull()

    fun pushRoutesToWebView(
        routes: List<RouteAlternativeOption>,
        selectedIdx: Int,
        fitBounds: Boolean = true
    ) {
        if (!isNavMapReady || webViewRef == null || routes.isEmpty()) return
        val allRoutesArr = JSONArray().apply {
            routes.forEach { opt ->
                put(JSONArray().apply {
                    opt.points.forEach { pt ->
                        put(JSONArray().apply {
                            put(pt.lat)
                            put(pt.lon)
                        })
                    }
                })
            }
        }
        val quotedTarget = JSONObject.quote(targetName)
        val quotedRoutes = JSONObject.quote(allRoutesArr.toString())
        val script = "if (window.renderRoutes) { window.renderRoutes(${locationFix.latitude}, ${locationFix.longitude}, $targetLat, $targetLng, $quotedRoutes, $selectedIdx, $quotedTarget, $fitBounds); }"
        webViewRef?.post { webViewRef?.evaluateJavascript(script, null) }
    }

    fun pushCorridorLandmarks() {
        if (!isNavMapReady || webViewRef == null) return
        coroutineScope.launch {
            val landmarksJson = withContext(Dispatchers.Default) {
                val midLat = (locationFix.latitude + targetLat) / 2.0
                val midLng = (locationFix.longitude + targetLng) / 2.0
                val nearby = OfflineYemenGazetteer.getAll(context).filter {
                    kotlin.math.abs(it.lat - midLat) < 0.09 && kotlin.math.abs(it.lng - midLng) < 0.09
                }.take(35)
                val arr = JSONArray()
                nearby.forEach { entry ->
                    arr.put(JSONObject().apply {
                        put("name", entry.name)
                        put("lat", entry.lat)
                        put("lng", entry.lng)
                    })
                }
                arr.toString()
            }
            val quoted = JSONObject.quote(landmarksJson)
            webViewRef?.post {
                webViewRef?.evaluateJavascript("if (window.setNavLandmarks) { window.setNavLandmarks($quoted); }", null)
            }
        }
    }

    fun applySelectedRoute(index: Int, announce: Boolean = false, fitBounds: Boolean = true) {
        val chosen = alternativeRoutes.getOrNull(index) ?: return
        selectedRouteIndex = index
        activeInstructionIndex = 0
        tripProgressFraction = 0.04f
        remainingDistanceText = HaversinePrecisionNavigator.formatDistanceArabic(chosen.totalDistanceMeters)
        val effectiveSeconds = (chosen.estimatedDurationSeconds * selectedTravelMode.durationFactor).toInt().coerceAtLeast(30)
        estimatedTimeText = HaversinePrecisionNavigator.formatDurationArabic(effectiveSeconds)

        val arrivalTimeMillis = System.currentTimeMillis() + (effectiveSeconds * 1000L)
        val sdf = java.text.SimpleDateFormat("hh:mm a", Locale("ar"))
        estimatedArrivalClock = sdf.format(java.util.Date(arrivalTimeMillis))

        val firstInstr = chosen.instructions.firstOrNull()
        if (firstInstr != null) {
            currentInstruction = NavigationRoutingSupport.sanitizeArabicInstruction(firstInstr.text, firstInstr.streetName)
            nextTurnManeuver = firstInstr.maneuverType
            currentStreetName = NavigationRoutingSupport.sanitizeRoadName(firstInstr.streetName)
            nextStepDistanceText = if (firstInstr.segmentDistance >= 20.0) {
                HaversinePrecisionNavigator.formatDistanceArabic(firstInstr.segmentDistance)
            } else {
                remainingDistanceText
            }
            val secondInstr = chosen.instructions.getOrNull(1)
            nextAfterInstruction = secondInstr?.let {
                it.maneuverType to NavigationRoutingSupport.sanitizeArabicInstruction(it.text, it.streetName)
            }
            if (announce) {
                navigationVoice.speak("بدء الملاحة إلى $targetName. $currentInstruction", queueMode = android.speech.tts.TextToSpeech.QUEUE_FLUSH)
            }
        }

        NavigationForegroundService.updateNotification(
            context,
            currentInstruction,
            remainingDistanceText,
            estimatedArrivalClock
        )
        pushRoutesToWebView(alternativeRoutes, index, fitBounds = fitBounds)
    }

    LaunchedEffect(selectedTravelMode) {
        val chosen = selectedRoute ?: return@LaunchedEffect
        val effectiveSeconds = (chosen.estimatedDurationSeconds * selectedTravelMode.durationFactor * (1.0 - tripProgressFraction)).toInt().coerceAtLeast(30)
        estimatedTimeText = HaversinePrecisionNavigator.formatDurationArabic(effectiveSeconds)
        val arrivalTimeMillis = System.currentTimeMillis() + (effectiveSeconds * 1000L)
        val sdf = java.text.SimpleDateFormat("hh:mm a", Locale("ar"))
        estimatedArrivalClock = sdf.format(java.util.Date(arrivalTimeMillis))
    }

    fun recalculateRoute(announce: Boolean = false) {
        if (!com.serviseyem.utils.LandmarkAddress.isValid(targetLat, targetLng)) {
            invalidDestinationNotice = true
            isSearchBarVisible = true
            currentInstruction = "اختر وجهة صالحة من البحث أعلاه"
            remainingDistanceText = "--"
            estimatedTimeText = "--"
            isRerouting = false
            return
        }
        invalidDestinationNotice = false
        hasAnnouncedArrival = false
        lastVoiceStepIndex = -1
        coroutineScope.launch {
            isSimulating = false
            val routes = NavigationRoutingSupport.computeAlternativeRoutes(
                context = context,
                realNavigator = realNavigator,
                startLat = locationFix.latitude,
                startLon = locationFix.longitude,
                endLat = targetLat,
                endLon = targetLng,
                destName = targetName
            )
            if (routes.isNotEmpty()) {
                alternativeRoutes = routes
                applySelectedRoute(0, announce = announce, fitBounds = true)
            }
            isRerouting = false
        }
    }

    // حساب المسارات عند بدء الشاشة أو تغيير الوجهة
    LaunchedEffect(targetLat, targetLng, hasValhallaFiles) {
        NavigationForegroundService.startService(context, currentInstruction, remainingDistanceText, estimatedArrivalClock)
        recalculateRoute(announce = true)
    }

    // رسم المسارات والمعالم وتطبيق الطبقة المختارة فور جهوزية nav3d.html
    LaunchedEffect(isNavMapReady, alternativeRoutes) {
        if (isNavMapReady) {
            webViewRef?.post {
                webViewRef?.evaluateJavascript("if (window.switchNavLayer) { window.switchNavLayer('$navMapLayer'); }", null)
            }
            pushCorridorLandmarks()
            if (alternativeRoutes.isNotEmpty()) {
                pushRoutesToWebView(alternativeRoutes, selectedRouteIndex, fitBounds = true)
            }
        }
    }

    // إخفاء بطاقة الطريق المنبثقة تلقائياً بعد 5 ثوانٍ
    LaunchedEffect(roadTapInfo) {
        if (roadTapInfo != null) {
            delay(5_000L)
            roadTapInfo = null
        }
    }

    // حلقة محاكاة تجربة المسار التفاعلية ("▶ تجربة المسار")
    LaunchedEffect(isSimulating, selectedRoute) {
        val route = selectedRoute
        if (!isSimulating || route == null || route.points.size < 2) {
            webViewRef?.post { webViewRef?.evaluateJavascript("if (window.clearSimulation) { window.clearSimulation(); }", null) }
            return@LaunchedEffect
        }

        val densePoints = buildList {
            for (i in 0 until route.points.lastIndex) {
                val a = route.points[i]
                val b = route.points[i + 1]
                val steps = 4
                for (s in 0 until steps) {
                    val f = s.toDouble() / steps
                    add(RoutePoint(a.lat + (b.lat - a.lat) * f, a.lon + (b.lon - a.lon) * f))
                }
            }
            add(route.points.last())
        }

        val totalPts = densePoints.size.coerceAtLeast(2)
        for (idx in densePoints.indices) {
            if (!isSimulating) break
            val pt = densePoints[idx]
            val nextPt = densePoints[(idx + 1).coerceAtMost(densePoints.lastIndex)]
            val heading = HaversinePrecisionNavigator.initialBearing(pt.lat, pt.lon, nextPt.lat, nextPt.lon)

            webViewRef?.post {
                webViewRef?.evaluateJavascript(
                    "if (window.updateSimPosition) { window.updateSimPosition(${pt.lat}, ${pt.lon}, $heading, true); }",
                    null
                )
            }

            val progress = (idx.toFloat() / (totalPts - 1).toFloat()).coerceIn(0f, 1f)
            tripProgressFraction = progress
            val remDist = (route.totalDistanceMeters * (1.0 - progress)).coerceAtLeast(0.0)
            val remDur = (route.estimatedDurationSeconds * selectedTravelMode.durationFactor * (1.0 - progress)).toInt().coerceAtLeast(0)
            remainingDistanceText = HaversinePrecisionNavigator.formatDistanceArabic(remDist)
            estimatedTimeText = HaversinePrecisionNavigator.formatDurationArabic(remDur)

            if (route.instructions.isNotEmpty()) {
                val instrIdx = (progress * (route.instructions.size - 1)).toInt().coerceIn(0, route.instructions.lastIndex)
                if (instrIdx != activeInstructionIndex) {
                    activeInstructionIndex = instrIdx
                    val instr = route.instructions[instrIdx]
                    currentInstruction = NavigationRoutingSupport.sanitizeArabicInstruction(instr.text, instr.streetName)
                    nextTurnManeuver = instr.maneuverType
                    currentStreetName = NavigationRoutingSupport.sanitizeRoadName(instr.streetName)
                    nextStepDistanceText = if (instr.segmentDistance >= 20.0) {
                        HaversinePrecisionNavigator.formatDistanceArabic(instr.segmentDistance)
                    } else {
                        remainingDistanceText
                    }
                    val nextInstr = route.instructions.getOrNull(instrIdx + 1)
                    nextAfterInstruction = nextInstr?.let {
                        it.maneuverType to NavigationRoutingSupport.sanitizeArabicInstruction(it.text, it.streetName)
                    }
                    if (!isVoiceMuted && instrIdx > 0) {
                        navigationVoice.speak(currentInstruction)
                    }
                }
            }
            delay(260L)
        }

        if (isSimulating) {
            currentInstruction = "وصلت إلى وجهتك: $targetName"
            nextTurnManeuver = ManeuverType.DESTINATION
            nextStepDistanceText = "0 م"
            nextAfterInstruction = null
            tripProgressFraction = 1f
            remainingDistanceText = "0 م"
            if (!isVoiceMuted) navigationVoice.announceArrival(targetName)
            delay(1_500L)
            isSimulating = false
        }
    }

    // تحديث موقع GPS الحقيقي وتقدّم الرحلة وتنبيهات الانعطاف وإعادة المسار لجميع المسارات (أونلاين وأوفلاين)
    LaunchedEffect(locationFix.latitude, locationFix.longitude, selectedRoute) {
        if (isSimulating) return@LaunchedEffect
        val route = selectedRoute
        if (route != null && com.serviseyem.utils.LandmarkAddress.isValid(targetLat, targetLng)) {
            val snap = NavigationRoutingSupport.computeRouteProgress(
                currentLat = locationFix.latitude,
                currentLon = locationFix.longitude,
                route = route
            )
            tripProgressFraction = snap.progressFraction
            val remDistMeters = snap.remainingDistanceMeters
            val ratio = if (route.totalDistanceMeters > 1.0) {
                (remDistMeters / route.totalDistanceMeters).coerceIn(0.0, 1.0)
            } else 0.0
            val remDurSec = (route.estimatedDurationSeconds * selectedTravelMode.durationFactor * ratio).toInt().coerceAtLeast(0)

            remainingDistanceText = HaversinePrecisionNavigator.formatDistanceArabic(remDistMeters)
            estimatedTimeText = HaversinePrecisionNavigator.formatDurationArabic(remDurSec)
            val arrivalTimeMillis = System.currentTimeMillis() + (remDurSec * 1000L)
            val sdf = java.text.SimpleDateFormat("hh:mm a", Locale("ar"))
            estimatedArrivalClock = sdf.format(java.util.Date(arrivalTimeMillis))

            if (route.instructions.isNotEmpty()) {
                val idx = snap.activeInstructionIndex.coerceIn(0, route.instructions.lastIndex)
                val instr = route.instructions[idx]
                activeInstructionIndex = idx
                currentInstruction = NavigationRoutingSupport.sanitizeArabicInstruction(instr.text, instr.streetName)
                nextTurnManeuver = instr.maneuverType
                currentStreetName = NavigationRoutingSupport.sanitizeRoadName(instr.streetName)
                nextStepDistanceText = if (snap.distanceToNextManeuverMeters >= 20.0) {
                    HaversinePrecisionNavigator.formatDistanceArabic(snap.distanceToNextManeuverMeters)
                } else {
                    "الآن"
                }
                val after = route.instructions.getOrNull(idx + 1)
                nextAfterInstruction = after?.let {
                    it.maneuverType to NavigationRoutingSupport.sanitizeArabicInstruction(it.text, it.streetName)
                }
                if (!isVoiceMuted && idx > 0 && idx != lastVoiceStepIndex && snap.distanceToNextManeuverMeters <= 120.0) {
                    lastVoiceStepIndex = idx
                    navigationVoice.speak(currentInstruction)
                }
            }

            NavigationForegroundService.updateNotification(
                context,
                currentInstruction,
                remainingDistanceText,
                estimatedArrivalClock
            )

            // كشف الانحراف عن المسار لجميع أنواع المسارات (OSRM + Offline)
            val offRoute = realNavigator.isOffRoute(
                locationFix.latitude,
                locationFix.longitude,
                locationFix.accuracyMeters,
                route.points
            )
            if (offRoute) {
                offRouteConsecutiveSeconds++
                if (offRouteConsecutiveSeconds >= 5 && !isRerouting) {
                    isRerouting = true
                    currentInstruction = "جارٍ إعادة حساب المسار..."
                    if (!isVoiceMuted) navigationVoice.announceReroute()
                    recalculateRoute(announce = false)
                    offRouteConsecutiveSeconds = 0
                }
            } else {
                offRouteConsecutiveSeconds = 0
            }

            val distToEnd = HaversinePrecisionNavigator.distanceMeters(
                locationFix.latitude, locationFix.longitude,
                targetLat, targetLng
            )
            if (distToEnd <= 35.0 && !hasAnnouncedArrival) {
                hasAnnouncedArrival = true
                currentInstruction = "وصلت إلى وجهتك: $targetName"
                nextTurnManeuver = ManeuverType.DESTINATION
                nextStepDistanceText = "0 م"
                remainingDistanceText = "0 م"
                tripProgressFraction = 1f
                if (!isVoiceMuted) navigationVoice.announceArrival(targetName)
            }
        }

        val script = "if (window.updateUserPosition) { window.updateUserPosition(${locationFix.latitude}, ${locationFix.longitude}, ${locationFix.bearingDegrees}, $isFollowCameraEnabled); }"
        webViewRef?.post { webViewRef?.evaluateJavascript(script, null) }
    }

    // بحث تغيير الوجهة (محلي + Nominatim)
    LaunchedEffect(searchQuery) {
        if (searchQuery.trim().length < 2) {
            searchResults = emptyList()
            isSearching = false
            return@LaunchedEffect
        }
        searchJob?.cancel()
        searchJob = coroutineScope.launch {
            delay(400)
            isSearching = true
            val query = searchQuery.trim()

            val localResults = mutableListOf<NavigationSearchResult>()
            OfflineYemenGazetteer.getAll(context).filter {
                it.name.contains(query, ignoreCase = true) || it.area.contains(query, ignoreCase = true)
            }.take(4).forEach { entry ->
                localResults.add(
                    NavigationSearchResult(
                        title = entry.name,
                        subtitle = "${entry.icon} ${entry.categoryAr} - ${entry.city}",
                        lat = entry.lat,
                        lng = entry.lng,
                        isLocal = true
                    )
                )
            }

            viewModel?.stores?.value?.filter {
                it.name.contains(query, ignoreCase = true) || it.localNeighborhood.contains(query, ignoreCase = true)
            }?.take(3)?.forEach { s ->
                localResults.add(
                    NavigationSearchResult(
                        title = s.name,
                        subtitle = s.localNeighborhood.ifBlank { s.cityId }.ifBlank { "متجر / خدمة" },
                        lat = s.latitude,
                        lng = s.longitude,
                        isLocal = true
                    )
                )
            }

            val onlineResults = withContext(Dispatchers.IO) { fetchNominatimPlaces(query) }
            searchResults = (localResults + onlineResults).distinctBy { "${it.lat},${it.lng}" }
            isSearching = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFEEF2F6))
    ) {
        // 1. خريطة nav3d.html بملء الشاشة
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    webViewRef = this
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    setLayerType(android.view.View.LAYER_TYPE_HARDWARE, null)
                    setBackgroundColor(android.graphics.Color.parseColor("#EEF2F6"))
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        databaseEnabled = true
                        cacheMode = WebSettings.LOAD_DEFAULT
                        setSupportZoom(true)
                        builtInZoomControls = false
                        displayZoomControls = false
                        loadWithOverviewMode = true
                        useWideViewPort = true
                        allowFileAccess = true
                        allowContentAccess = false
                        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        userAgentString = "AlYemenServicesApp/1.3 (Android; Nav3D)"
                    }

                    addJavascriptInterface(object {
                        @JavascriptInterface
                        fun onNavMapReady() {
                            post {
                                isNavMapReady = true
                                pushCorridorLandmarks()
                                if (alternativeRoutes.isNotEmpty()) {
                                    pushRoutesToWebView(alternativeRoutes, selectedRouteIndex, fitBounds = true)
                                } else {
                                    recalculateRoute(announce = false)
                                }
                            }
                        }

                        @JavascriptInterface
                        fun onAlternativeRouteSelected(idx: Int) {
                            post {
                                applySelectedRoute(idx, announce = false, fitBounds = false)
                            }
                        }

                        @JavascriptInterface
                        fun onRoadTapped(lat: Double, lng: Double) {
                            coroutineScope.launch {
                                val info = withContext(Dispatchers.Default) {
                                    NavigationRoutingSupport.resolveRoadTapInfo(ctx, lat, lng, targetLat, targetLng)
                                }
                                roadTapInfo = info
                            }
                        }
                    }, "AndroidBridge")

                    webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): WebResourceResponse? {
                            return OfflineTileInterceptor.intercept(ctx, request)
                                ?: super.shouldInterceptRequest(view, request)
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            isNavMapReady = true
                            if (navMapLayer != "esri_clarity") {
                                view?.evaluateJavascript("if (window.switchNavLayer) { window.switchNavLayer('$navMapLayer'); }", null)
                            }
                            pushCorridorLandmarks()
                            if (alternativeRoutes.isNotEmpty()) {
                                pushRoutesToWebView(alternativeRoutes, selectedRouteIndex, fitBounds = true)
                            }
                        }
                    }

                    loadUrl("file:///android_asset/nav3d.html")
                }
            },
            update = { view -> webViewRef = view }
        )

        // 2. بانر التوجيه العلوي النظيف (#0B1F33) بأسلوب Google/Amap — يترك 80%+ من الخريطة مفتوحة
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(bottomStart = 26.dp, bottomEnd = 26.dp),
                color = Color(0xFF0B1F33).copy(alpha = 0.96f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                shadowElevation = 14.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier
                            .size(48.dp)
                            .background(Color.White.copy(alpha = 0.08f), CircleShape)
                            .testTag("nav_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "رجوع",
                            tint = Color.White
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .background(Color(0xFF00E5FF).copy(alpha = 0.14f), RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = navManeuverIcon(nextTurnManeuver),
                            contentDescription = "اتجاه المنعطف القادم",
                            tint = Color(0xFF00E5FF),
                            modifier = Modifier.size(32.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = nextStepDistanceText,
                                color = Color(0xFF00E5FF),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 1
                            )
                            val subLocation = currentStreetName.ifBlank { targetName }
                            Text(
                                text = "• $subLocation",
                                color = Color(0xFF94A3B8),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }
                        Text(
                            text = currentInstruction,
                            color = Color.White,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // شارة "ثم" للمنعطف التالي فقط عند وجود أكثر من خطوة
            nextAfterInstruction?.let { (afterType, afterText) ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF0B1F33).copy(alpha = 0.90f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .padding(horizontal = 14.dp)
                        .align(Alignment.Start)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "ثم",
                            color = Color(0xFF94A3B8),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Icon(
                            imageVector = navManeuverIcon(afterType),
                            contentDescription = null,
                            tint = Color(0xFF00E5FF),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = afterText,
                            color = Color.White,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 220.dp)
                        )
                    }
                }
            }

            // شريط البحث يظهر فقط عند طلبه من قائمة الأدوات
            AnimatedVisibility(
                visible = isSearchBarVisible,
                modifier = Modifier.padding(horizontal = 14.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF0B1F33).copy(alpha = 0.96f),
                    border = BorderStroke(1.dp, Color(0xFF00E5FF).copy(alpha = 0.45f)),
                    shadowElevation = 10.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("ابحث عن شارع أو معلم لتغيير الوجهة...", color = Color(0xFF94A3B8), fontSize = 12.sp) },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "بحث", tint = Color(0xFF00E5FF)) },
                            trailingIcon = {
                                if (isSearching) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color(0xFF00E5FF))
                                } else {
                                    IconButton(onClick = {
                                        if (searchQuery.isNotEmpty()) searchQuery = "" else isSearchBarVisible = false
                                    }) {
                                        Icon(Icons.Default.Close, contentDescription = "إغلاق البحث", tint = Color.LightGray)
                                    }
                                }
                            },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("nav_destination_search_input")
                        )

                        if (searchResults.isNotEmpty()) {
                            HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 190.dp)
                            ) {
                                items(searchResults, key = { "${it.title}_${it.lat}_${it.lng}" }) { result ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                targetLat = result.lat
                                                targetLng = result.lng
                                                targetName = result.title
                                                searchQuery = ""
                                                searchResults = emptyList()
                                                isSearchBarVisible = false
                                                recalculateRoute(announce = true)
                                            }
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (result.isLocal) Icons.Default.Place else Icons.Default.LocationSearching,
                                            contentDescription = null,
                                            tint = if (result.isLocal) Color(0xFF10B981) else Color(0xFF00E5FF),
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(text = result.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(text = result.subtitle, color = Color(0xFF94A3B8), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                    HorizontalDivider(color = Color.White.copy(alpha = 0.05f))
                                }
                            }
                        }
                    }
                }
            }

            // تحذير GPS يظهر فقط عند ضعف الإشارة الحقيقية
            AnimatedVisibility(
                visible = isGpsWeak && !isSimulating,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFEF4444).copy(alpha = 0.90f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                        Text("GPS ضعيف — تقدير ملاحي", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 3. أزرار التحكم الزجاجية المدمجة على الطرف (الصوت + موقعي + القائمة المنسدلة ⋮)
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = CircleShape,
                color = Color(0xFF0B1F33).copy(alpha = 0.88f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                shadowElevation = 8.dp
            ) {
                IconButton(
                    onClick = { navigationVoice.toggleMute() },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("nav_voice_toggle_button")
                ) {
                    Icon(
                        imageVector = if (isVoiceMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = if (isVoiceMuted) "تفعيل الصوت" else "كتم الصوت",
                        tint = if (isVoiceMuted) Color(0xFF94A3B8) else Color(0xFF00E5FF)
                    )
                }
            }

            Surface(
                shape = CircleShape,
                color = Color(0xFF0B1F33).copy(alpha = 0.88f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                shadowElevation = 8.dp
            ) {
                IconButton(
                    onClick = {
                        isFollowCameraEnabled = true
                        val script = "if (window.centerOnUser) { window.centerOnUser(${locationFix.latitude}, ${locationFix.longitude}); }"
                        webViewRef?.post { webViewRef?.evaluateJavascript(script, null) }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("nav_recenter_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.MyLocation,
                        contentDescription = "موقعي",
                        tint = Color(0xFF00E5FF)
                    )
                }
            }

            Box {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF0B1F33).copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                    shadowElevation = 8.dp
                ) {
                    IconButton(
                        onClick = { isToolsMenuExpanded = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("nav_tools_dropdown_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "خيارات الملاحة",
                            tint = Color.White
                        )
                    }
                }

                DropdownMenu(
                    expanded = isToolsMenuExpanded,
                    onDismissRequest = { isToolsMenuExpanded = false },
                    modifier = Modifier
                        .background(Color(0xFF0B1F33))
                        .widthIn(min = 240.dp)
                ) {
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Color(0xFF00E5FF)) },
                        text = {
                            Text(
                                text = if (isSearchBarVisible) "إخفاء البحث عن وجهة" else "تغيير الوجهة (بحث)",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        onClick = {
                            isToolsMenuExpanded = false
                            isSearchBarVisible = !isSearchBarVisible
                        }
                    )

                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.ViewInAr,
                                contentDescription = null,
                                tint = if (is3DMode) Color(0xFF00E5FF) else Color.White
                            )
                        },
                        text = {
                            Text(
                                text = if (is3DMode) "التبديل إلى عرض 2D" else "التبديل إلى عرض 3D",
                                color = Color.White,
                                fontSize = 13.sp
                            )
                        },
                        onClick = {
                            isToolsMenuExpanded = false
                            is3DMode = !is3DMode
                            webViewRef?.post {
                                webViewRef?.evaluateJavascript("if (window.setPerspective3D) { window.setPerspective3D($is3DMode); }", null)
                            }
                        }
                    )

                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(
                                imageVector = if (isSimulating) Icons.Default.Stop else Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = if (isSimulating) Color(0xFFEF4444) else Color(0xFF00E5FF)
                            )
                        },
                        text = {
                            Text(
                                text = if (isSimulating) "إيقاف تجربة المسار" else "تجربة المسار (محاكاة)",
                                color = if (isSimulating) Color(0xFFFCA5A5) else Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        onClick = {
                            isToolsMenuExpanded = false
                            isSimulating = !isSimulating
                        }
                    )

                    HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

                    Text(
                        text = "نمط الخريطة",
                        color = Color(0xFF94A3B8),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                    )

                    listOf(
                        "esri_clarity" to "أقمار صناعية عالية الدقة",
                        "esri_streets" to "شوارع الملاحة + المعالم العربية",
                        "tactical_light" to "خريطة OSM العربية المفتوحة",
                        "imagery" to "صور فضائية نقية"
                    ).forEach { (key, label) ->
                        val selected = navMapLayer == key
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = label,
                                    color = if (selected) Color(0xFF10B981) else Color.White,
                                    fontSize = 12.5.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            trailingIcon = {
                                if (selected) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = Color(0xFF10B981), modifier = Modifier.size(18.dp))
                                }
                            },
                            onClick = {
                                isToolsMenuExpanded = false
                                navMapLayer = key
                                webViewRef?.post {
                                    webViewRef?.evaluateJavascript("if (window.switchNavLayer) { window.switchNavLayer('$key'); }", null)
                                }
                            }
                        )
                    }

                    if (alternativeRoutes.isNotEmpty()) {
                        HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
                        Text(
                            text = "المسارات المتاحة",
                            color = Color(0xFF94A3B8),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                        )
                        alternativeRoutes.forEachIndexed { idx, opt ->
                            val isChosen = idx == selectedRouteIndex
                            val modeDur = (opt.estimatedDurationSeconds * selectedTravelMode.durationFactor).toInt().coerceAtLeast(30)
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "${opt.label} (${HaversinePrecisionNavigator.formatDurationArabic(modeDur)} • ${HaversinePrecisionNavigator.formatDistanceArabic(opt.totalDistanceMeters)})",
                                        color = if (isChosen) Color(0xFF00E5FF) else Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = if (isChosen) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                trailingIcon = {
                                    if (isChosen) {
                                        Icon(Icons.Default.Check, contentDescription = null, tint = Color(0xFF00E5FF), modifier = Modifier.size(18.dp))
                                    }
                                },
                                onClick = {
                                    isToolsMenuExpanded = false
                                    isSimulating = false
                                    applySelectedRoute(idx, announce = false, fitBounds = true)
                                }
                            )
                        }
                    }
                }
            }
        }

        // 4. بطاقة معلومات الطريق المنبثقة عند النقر على طريق (تختفي خلال 5 ثوانٍ)
        AnimatedVisibility(
            visible = roadTapInfo != null,
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut(),
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 24.dp)
        ) {
            roadTapInfo?.let { info ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFF0B1F33).copy(alpha = 0.96f),
                    border = BorderStroke(1.5.dp, Color(0xFF00E5FF)),
                    shadowElevation = 14.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddRoad,
                            contentDescription = "معلومات الطريق",
                            tint = Color(0xFF00E5FF),
                            modifier = Modifier.size(26.dp)
                        )
                        Column {
                            Text(
                                text = info.streetOrLandmarkName,
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "المتبقي للوجهة من هنا: ${info.remainingDistanceText}",
                                color = Color(0xFF10B981),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        // 5. المنطقة السفلية: عداد السرعة الدائري + شريط الرحلة النظيف القابل للتوسيع
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF0B1F33).copy(alpha = 0.92f),
                    border = BorderStroke(1.5.dp, Color(0xFF00E5FF).copy(alpha = 0.45f)),
                    shadowElevation = 8.dp,
                    modifier = Modifier.size(54.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "${locationFix.speedKmh.toInt()}",
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Black
                        )
                        Text("كم/س", color = Color(0xFF94A3B8), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                }

                AnimatedVisibility(visible = isSimulating) {
                    Button(
                        onClick = { isSimulating = false },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                        shape = RoundedCornerShape(22.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                    ) {
                        Text("⏹ إيقاف التجربة", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            RealtimeNavigationProgressComponent(
                isOfflineMode = selectedRoute?.isOfflineEngine ?: hasValhallaFiles,
                progressPercentage = tripProgressFraction,
                remainingDistanceText = remainingDistanceText,
                estimatedDurationText = estimatedTimeText,
                estimatedArrivalTimeText = estimatedArrivalClock,
                currentSpeedKmh = locationFix.speedKmh.toInt(),
                currentInstruction = currentInstruction,
                nextManeuver = nextTurnManeuver,
                destinationName = targetName,
                selectedTravelMode = selectedTravelMode,
                onSelectTravelMode = { selectedTravelMode = it },
                isExpanded = isBottomExpanded,
                onToggleExpanded = { isBottomExpanded = !isBottomExpanded },
                alternativeRoutes = alternativeRoutes,
                selectedRouteIndex = selectedRouteIndex,
                onSelectRoute = { idx ->
                    isSimulating = false
                    applySelectedRoute(idx, announce = false, fitBounds = true)
                },
                isSimulating = isSimulating,
                onToggleSimulate = { isSimulating = !isSimulating },
                isVoiceMuted = isVoiceMuted,
                onToggleVoice = { navigationVoice.toggleMute() },
                onRecenterClick = {
                    val script = "if (window.centerOnUser) { window.centerOnUser(${locationFix.latitude}, ${locationFix.longitude}); }"
                    webViewRef?.post { webViewRef?.evaluateJavascript(script, null) }
                },
                onEndNavigationClick = {
                    isSimulating = false
                    navigationVoice.speak("تم إنهاء رحلة الملاحة بنجاح")
                    onBackClick()
                }
            )
        }
    }
}

private fun navManeuverIcon(type: ManeuverType) = when (type) {
    ManeuverType.TURN_RIGHT, ManeuverType.SLIGHT_RIGHT, ManeuverType.SHARP_RIGHT -> Icons.Default.TurnRight
    ManeuverType.TURN_LEFT, ManeuverType.SLIGHT_LEFT, ManeuverType.SHARP_LEFT -> Icons.Default.TurnLeft
    ManeuverType.U_TURN -> Icons.Default.Refresh
    ManeuverType.ROUNDABOUT -> Icons.Default.ChangeCircle
    ManeuverType.DESTINATION -> Icons.Default.Flag
    else -> Icons.Default.ArrowUpward
}

data class NavigationSearchResult(
    val title: String,
    val subtitle: String,
    val lat: Double,
    val lng: Double,
    val isLocal: Boolean
)

private fun fetchNominatimPlaces(query: String): List<NavigationSearchResult> {
    return try {
        val encoded = URLEncoder.encode("$query, Yemen", "UTF-8")
        val url = URL("https://nominatim.openstreetmap.org/search?format=json&q=$encoded&countrycodes=ye&limit=5&addressdetails=1")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 4000
            readTimeout = 4500
            setRequestProperty("User-Agent", "YemenServicesGuide/1.3 (Android)")
        }

        if (conn.responseCode == 200) {
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            val array = JSONArray(text)
            val list = mutableListOf<NavigationSearchResult>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val displayName = obj.optString("display_name", "")
                val parts = displayName.split(",")
                val title = parts.firstOrNull()?.trim() ?: displayName
                val subtitle = parts.drop(1).take(2).joinToString(", ").trim()
                val lat = obj.optDouble("lat", 0.0)
                val lon = obj.optDouble("lon", 0.0)
                if (lat != 0.0 && lon != 0.0) {
                    list.add(NavigationSearchResult(title = title, subtitle = subtitle, lat = lat, lng = lon, isLocal = false))
                }
            }
            list
        } else {
            emptyList()
        }
    } catch (_: Exception) {
        emptyList()
    }
}
