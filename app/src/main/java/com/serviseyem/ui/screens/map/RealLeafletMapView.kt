package com.serviseyem.ui.screens.map

import android.annotation.SuppressLint
import android.content.Context
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.serviseyem.data.AdminSettingsEntity
import com.serviseyem.data.PropertyEntity
import com.serviseyem.data.ProviderEntity
import com.serviseyem.data.StoreEntity
import com.serviseyem.ui.screens.map.components.OfflineInteractiveMap
import com.serviseyem.ui.screens.map.utils.MapJsonBuilder
import com.serviseyem.ui.screens.map.utils.MapViewportPoiLoader
import com.serviseyem.ui.screens.map.utils.OfflineMapManager
import com.serviseyem.utils.OfflineTileInterceptor
import com.serviseyem.utils.VisualThemePalette
import com.serviseyem.utils.resolveThemePalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * 🗺️ RealLeafletMapView (100% Free OpenStreetMap + Fast-Path Offline Tile Cache Engine)
 * - تحميل خريطة OpenStreetMap و Esri Clarity الرسمية المجانية بدون أي مفتاح API
 * - Anti-Blackout #F1F3F4 لتفادي المربعات السوداء أثناء السحب والتكبير
 * - اعتراض فوري للبلاطات عبر OfflineTileInterceptor (RAM + Q-Disk + Over-zoom)
 * - عرض معالم اليمن في نطاق الكاميرا (مساجد، مدارس، مستشفيات، جولات، شوارع)
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun RealLeafletMapView(
    userCoords: Pair<Double, Double>,
    nearbyProviders: List<ProviderEntity>,
    nearbyStores: List<StoreEntity>,
    nearbyProperties: List<PropertyEntity>,
    dynamicOffsets: Map<String, Pair<Double, Double>>,
    selectedCity: String = "الكل",
    zoomScale: Float = 1.0f,
    onZoomScaleChange: (Float) -> Unit = {},
    panOffset: Offset = Offset.Zero,
    onPanOffsetChange: (Offset) -> Unit = {},
    selectedEntity: Any? = null,
    mapMode: MapMode = MapMode.VELA_3D,
    currentMapLayer: String = "esri_clarity",
    tiltAngle: Float = 0f,
    showPois: Boolean = true,
    onPoiClicked: (name: String, type: String, lat: Double, lng: Double) -> Unit = { _, _, _, _ -> },
    onMapLongPressed: (lat: Double, lng: Double) -> Unit = { _, _ -> },
    onMapCoordinatesClicked: ((lat: Double, lng: Double) -> Unit)? = null,
    initialZoom: Int = 14,
    suppressAutoCityCenter: Boolean = false,
    onProviderSelected: (ProviderEntity) -> Unit,
    onStoreSelected: (StoreEntity) -> Unit,
    onPropertySelected: (PropertyEntity) -> Unit,
    onDeselect: () -> Unit = {},
    onSwitchToRadar: (() -> Unit)? = null,
    onMapLoadFailed: (() -> Unit)? = null,
    onWebViewCreated: (WebView) -> Unit = {},
    themeColors: VisualThemePalette = resolveThemePalette(AdminSettingsEntity()),
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    var isMapReady by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var hasLoadError by remember { mutableStateOf(false) }

    // تحويل البيانات إلى JSON مهيأ للبلاطات والعلامات
    val markersJson = remember(nearbyProviders, nearbyStores, nearbyProperties, selectedCity) {
        MapJsonBuilder.buildMarkersJson(
            nearbyProviders = nearbyProviders,
            nearbyStores = nearbyStores,
            nearbyProperties = nearbyProperties,
            dynamicOffsets = dynamicOffsets,
            safeUserLat = userCoords.first,
            safeUserLng = userCoords.second
        )
    }

    // إرسال العلامات للخريطة عند اكتمال الجاهزية أو تغير البيانات
    LaunchedEffect(isMapReady, markersJson) {
        if (isMapReady && webViewRef != null) {
            val quoted = JSONObject.quote(markersJson)
            val script = "if (window.setMarkers) { window.setMarkers($quoted); }"
            webViewRef?.evaluateJavascript(script, null)
        }
    }

    LaunchedEffect(isMapReady, showPois) {
        if (isMapReady && webViewRef != null) {
            val script = "if (window.setShowPois) { window.setShowPois($showPois); }"
            webViewRef?.evaluateJavascript(script, null)
        }
    }

    // تحديث موقع المستخدم الفعلي على الخريطة
    LaunchedEffect(isMapReady, userCoords) {
        if (isMapReady && webViewRef != null && userCoords.first != 0.0 && userCoords.second != 0.0) {
            val script = "if (window.updateUserLocation) { window.updateUserLocation(${userCoords.first}, ${userCoords.second}, 30, false); }"
            webViewRef?.evaluateJavascript(script, null)
        }
    }

    // تمركز الخريطة عند تغيير المدينة (ما لم يوجد تركيز مخصص على نقطة محددة)
    var initialCityApplied by remember { mutableStateOf(false) }
    LaunchedEffect(isMapReady, selectedCity) {
        if (isMapReady && webViewRef != null) {
            if (!initialCityApplied && suppressAutoCityCenter) {
                initialCityApplied = true
                return@LaunchedEffect
            }
            initialCityApplied = true
            if (selectedCity == "الكل" && userCoords.first != 0.0 && userCoords.second != 0.0) {
                val script = "if (window.flyToLocation) { window.flyToLocation(${userCoords.first}, ${userCoords.second}, $initialZoom); }"
                webViewRef?.evaluateJavascript(script, null)
            } else {
                val cityCoords = OfflineMapManager.getCityCoordinates(selectedCity)
                val quotedCity = JSONObject.quote(cityCoords.nameAr)
                val zoomToUse = if (selectedCity == "الكل") initialZoom else cityCoords.defaultZoom
                val script = "if (window.setCity) { window.setCity($quotedCity, ${cityCoords.latitude}, ${cityCoords.longitude}, $zoomToUse); }"
                webViewRef?.evaluateJavascript(script, null)
            }
        }
    }

    // تبديل أوضاع خريطة Vela وطبقات الخريطة
    LaunchedEffect(isMapReady, mapMode, currentMapLayer) {
        if (isMapReady && webViewRef != null) {
            val script = """
                if (window.setVelaMode) { window.setVelaMode('${mapMode.name}'); }
                if (window.switchLayer) { window.switchLayer('$currentMapLayer'); }
            """.trimIndent()
            webViewRef?.evaluateJavascript(script, null)
        }
    }

    // إمالة الكاميرا التفاعلية للوضع ثلاثي الأبعاد 3D Tilt
    LaunchedEffect(isMapReady, tiltAngle, mapMode) {
        if (isMapReady && webViewRef != null) {
            val effectiveTilt = if (mapMode == MapMode.VELA_3D) tiltAngle else 0f
            val script = "if (window.setTilt) { window.setTilt($effectiveTilt); }"
            webViewRef?.evaluateJavascript(script, null)
        }
    }

    // التحكم في التكبير/التصغير وإعادة التمركز يتم مباشرة عبر أوامر JS من أزرار الخريطة حتى لا تتعارض مع البحث أو تغيير المدينة

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFFF1F3F4))
    ) {
        if (!hasLoadError) {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        setLayerType(android.view.View.LAYER_TYPE_HARDWARE, null)
                        setBackgroundColor(android.graphics.Color.parseColor("#F1F3F4"))

                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            databaseEnabled = true
                            cacheMode = WebSettings.LOAD_DEFAULT
                            userAgentString = "AlYemenServicesApp/1.3 (Android; OpenStreetMap)"
                            setSupportZoom(true)
                            builtInZoomControls = false
                            displayZoomControls = false
                            loadWithOverviewMode = true
                            useWideViewPort = true
                            allowFileAccess = true
                            allowContentAccess = false
                            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        }

                        addJavascriptInterface(object {
                            @JavascriptInterface
                            fun onMapReady() {
                                isMapReady = true
                            }

                            @JavascriptInterface
                            fun onMapClicked() {
                                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                onDeselect()
                            }

                            @JavascriptInterface
                            fun onMapCoordinatesClicked(lat: Double, lng: Double) {
                                post {
                                    onMapCoordinatesClicked?.invoke(lat, lng)
                                }
                            }

                            @JavascriptInterface
                            fun onViewportChanged(south: Double, north: Double, west: Double, east: Double, zoom: Double) {
                                coroutineScope.launch {
                                    val poiJson = withContext(Dispatchers.Default) {
                                        MapViewportPoiLoader.loadViewportPoisJson(ctx, south, north, west, east, zoom)
                                    }
                                    val quoted = JSONObject.quote(poiJson)
                                    webViewRef?.post {
                                        webViewRef?.evaluateJavascript("if (window.setViewportPois) { window.setViewportPois($quoted); }", null)
                                    }
                                }
                            }

                            @JavascriptInterface
                            fun onPoiClicked(name: String, type: String, lat: Double, lng: Double) {
                                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                post {
                                    onPoiClicked(name, type, lat, lng)
                                }
                            }

                            @JavascriptInterface
                            fun onMapLongPressed(lat: Double, lng: Double) {
                                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                post {
                                    onMapLongPressed(lat, lng)
                                }
                            }

                            @JavascriptInterface
                            fun onMarkerClicked(id: String, type: String) {
                                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                when (type.uppercase()) {
                                    "PROVIDER" -> {
                                        nearbyProviders.find { it.id == id }?.let { onProviderSelected(it) }
                                    }
                                    "STORE", "RESTAURANT", "MEDICAL" -> {
                                        nearbyStores.find { it.id == id }?.let { onStoreSelected(it) }
                                    }
                                    "PROPERTY" -> {
                                        nearbyProperties.find { it.id == id }?.let { onPropertySelected(it) }
                                    }
                                }
                            }

                            @JavascriptInterface
                            fun switchLayer(layerKey: String) {
                                val safeKey = layerKey.trim()
                                if (!safeKey.matches(Regex("^[a-zA-Z0-9_-]{1,32}$"))) return
                                val quoted = org.json.JSONObject.quote(safeKey)
                                webViewRef?.post {
                                    webViewRef?.evaluateJavascript("if (window.switchLayer) { window.switchLayer($quoted); }", null)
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

                            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                return true
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                isMapReady = true
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                errorCode: Int,
                                description: String?,
                                failingUrl: String?
                            ) {
                                super.onReceivedError(view, errorCode, description, failingUrl)
                                if (failingUrl?.contains("map.html") == true) {
                                    hasLoadError = true
                                    onMapLoadFailed?.invoke()
                                }
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: android.webkit.WebResourceError?
                            ) {
                                super.onReceivedError(view, request, error)
                                if (request?.isForMainFrame == true) {
                                    hasLoadError = true
                                    onMapLoadFailed?.invoke()
                                }
                            }
                        }

                        loadUrl("file:///android_asset/map.html")
                        webViewRef = this
                        onWebViewCreated(this)
                    }
                },
                update = { webView ->
                    webViewRef = webView
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            OfflineInteractiveMap(
                userCoords = userCoords,
                nearbyProviders = nearbyProviders,
                nearbyStores = nearbyStores,
                nearbyProperties = nearbyProperties,
                dynamicOffsets = dynamicOffsets,
                selectedCity = selectedCity,
                zoomScale = zoomScale,
                onZoomScaleChange = onZoomScaleChange,
                panOffset = panOffset,
                onPanOffsetChange = onPanOffsetChange,
                selectedEntity = selectedEntity,
                onProviderSelected = onProviderSelected,
                onStoreSelected = onStoreSelected,
                onPropertySelected = onPropertySelected,
                onDeselect = onDeselect,
                onSwitchToRadar = onSwitchToRadar,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

object MapAssetMemoryCache {
    fun isCached(): Boolean = true
    fun invalidate() {}
    fun getOrLoadSync(context: Context): String = ""
    suspend fun getOrLoadAsync(context: Context): String = ""
}
