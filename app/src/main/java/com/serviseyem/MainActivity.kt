package com.serviseyem

import android.content.Context
import android.content.Intent
import com.serviseyem.ui.*
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import com.serviseyem.data.*
import com.serviseyem.data.models.*
import com.serviseyem.ui.MainViewModel
import com.serviseyem.ui.AppNavigator
import com.serviseyem.ui.components.*
import com.serviseyem.ui.dialogs.*
import com.serviseyem.ui.screens.home.*
import com.serviseyem.ui.screens.map.*
import com.serviseyem.ui.screens.bookings.*
import com.serviseyem.ui.screens.admin.*
import com.serviseyem.ui.screens.assistant.*
import com.serviseyem.ui.screens.register.*
import com.serviseyem.ui.screens.status.*
import com.serviseyem.ui.screens.about.*
import com.serviseyem.utils.*
import com.serviseyem.ui.viewmodels.*

import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private var locationCallback: com.google.android.gms.location.LocationCallback? = null
    private var nativeLocationListener: LocationListener? = null
    private var networkCallback: android.net.ConnectivityManager.NetworkCallback? = null
    private var fallbackSpeechRecognizer: android.speech.SpeechRecognizer? = null
    private val pendingNavigationIntent = kotlinx.coroutines.flow.MutableStateFlow<Intent?>(null)
    private var lastBackPressTime = 0L
    
    private var voiceResultCallback: ((String) -> Unit)? = null
    private val showMicRationaleDialog = mutableStateOf(false)
    private val recordAudioPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            Toast.makeText(this, "🎙️ تم تفعيل الميكروفون بنجاح!", Toast.LENGTH_SHORT).show()
            voiceResultCallback?.let { callback ->
                startVoiceInput(callback)
            }
        } else {
            Toast.makeText(this, "❌ تم رفض إذن الميكروفون. يمكنك البحث بالكتابة.", Toast.LENGTH_SHORT).show()
        }
    }
    private val voiceRecognitionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val data = result.data
            val matches = data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)
            if (!matches.isNullOrEmpty()) {
                voiceResultCallback?.invoke(matches[0])
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingNavigationIntent.value = intent
    }

    fun startVoiceInput(onResult: (String) -> Unit) {
        voiceResultCallback = onResult
        if (androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            if (androidx.core.app.ActivityCompat.shouldShowRequestPermissionRationale(this, android.Manifest.permission.RECORD_AUDIO)) {
                showMicRationaleDialog.value = true
            } else {
                recordAudioPermissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
                Toast.makeText(this, "⚠️ فضلاً وافق على إذن استخدام المايك في النافذة المنبثقة لخدمتك بالكامل", Toast.LENGTH_LONG).show()
            }
            return
        }

        runOnUiThread {
            val intent = Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, "ar-YE")
                putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ar-YE")
                putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, "تحدث الآن باللغة العربية للبحث أو التحدث...")
            }
            try {
                voiceRecognitionLauncher.launch(intent)
            } catch (e: Exception) {
                android.util.Log.w("MainActivity", "Voice activity unavailable, falling back: ${e.message}")
                try {
                    try {
                        fallbackSpeechRecognizer?.destroy()
                    } catch (_: Exception) {}
                    val recognizer = android.speech.SpeechRecognizer.createSpeechRecognizer(this@MainActivity)
                    fallbackSpeechRecognizer = recognizer
                    recognizer.setRecognitionListener(object : android.speech.RecognitionListener {
                        override fun onReadyForSpeech(p0: Bundle?) {}
                        override fun onBeginningOfSpeech() {}
                        override fun onRmsChanged(p0: Float) {}
                        override fun onBufferReceived(p0: ByteArray?) {}
                        override fun onEndOfSpeech() {}
                        override fun onError(error: Int) {
                            runOnUiThread {
                                try {
                                    recognizer.destroy()
                                    if (fallbackSpeechRecognizer === recognizer) fallbackSpeechRecognizer = null
                                } catch (_: Exception) {}
                                Toast.makeText(this@MainActivity, "لم يتم التعرف على الصوت، يرجى المحاولة مجدداً بصوت مسموع", Toast.LENGTH_SHORT).show()
                            }
                        }
                        override fun onResults(results: Bundle?) {
                            val matchesList = results?.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION)
                            runOnUiThread {
                                try {
                                    recognizer.destroy()
                                    if (fallbackSpeechRecognizer === recognizer) fallbackSpeechRecognizer = null
                                } catch (_: Exception) {}
                                if (!matchesList.isNullOrEmpty()) {
                                    onResult(matchesList[0])
                                }
                            }
                        }
                        override fun onPartialResults(p0: Bundle?) {}
                        override fun onEvent(p0: Int, p1: Bundle?) {}
                    })
                    recognizer.startListening(intent)
                } catch (ex: Exception) {
                    android.util.Log.w("MainActivity", "SpeechRecognizer fallback unavailable: ${ex.message}")
                    Toast.makeText(this@MainActivity, "عذراً، نظام هاتفك لا يدعم التعرف الصوتي المباشر.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun startFusedLocationUpdates(activity: ComponentActivity, viewModel: MainViewModel) {
        try {
            val context = activity.applicationContext
            val fusedLocationClient = com.google.android.gms.location.LocationServices.getFusedLocationProviderClient(context)
            val hasFine = androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED
            val hasCoarse = androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_COARSE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (hasFine || hasCoarse) {
                val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

                fusedLocationClient.lastLocation.addOnSuccessListener { location ->
                    if (location != null) {
                        val acc = if (location.hasAccuracy() && location.accuracy > 0f) location.accuracy else 35f
                        viewModel.updateUserLocation(location.latitude, location.longitude, acc, location.time)
                    }
                }
                lm?.let { manager ->
                    val gpsLast = runCatching { manager.getLastKnownLocation(LocationManager.GPS_PROVIDER) }.getOrNull()
                    val netLast = runCatching { manager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER) }.getOrNull()
                    listOfNotNull(gpsLast, netLast).maxByOrNull { it.time }?.let { loc ->
                        val acc = if (loc.hasAccuracy() && loc.accuracy > 0f) loc.accuracy else 40f
                        viewModel.updateUserLocation(loc.latitude, loc.longitude, acc, loc.time)
                    }
                }

                locationCallback?.let { existingCallback ->
                    runCatching { fusedLocationClient.removeLocationUpdates(existingCallback) }
                }
                nativeLocationListener?.let { existingNative ->
                    runCatching { lm?.removeUpdates(existingNative) }
                }

                val locationRequest = com.google.android.gms.location.LocationRequest.Builder(
                    com.google.android.gms.location.Priority.PRIORITY_HIGH_ACCURACY, 12_000L
                ).setMinUpdateIntervalMillis(4_000L).setMinUpdateDistanceMeters(3f).build()

                locationCallback = object : com.google.android.gms.location.LocationCallback() {
                    override fun onLocationResult(result: com.google.android.gms.location.LocationResult) {
                        for (loc in result.locations) {
                            val acc = if (loc.hasAccuracy() && loc.accuracy > 0f) loc.accuracy else 25f
                            viewModel.updateUserLocation(loc.latitude, loc.longitude, acc, loc.time)
                        }
                    }
                }

                locationCallback?.let { callback ->
                    fusedLocationClient.requestLocationUpdates(
                        locationRequest,
                        callback,
                        android.os.Looper.getMainLooper()
                    )
                }

                val nativeListener = object : LocationListener {
                    override fun onLocationChanged(loc: Location) {
                        val acc = if (loc.hasAccuracy() && loc.accuracy > 0f) loc.accuracy else 25f
                        viewModel.updateUserLocation(loc.latitude, loc.longitude, acc, loc.time)
                    }
                    @Deprecated("Deprecated in API 29")
                    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                    override fun onProviderEnabled(provider: String) {}
                    override fun onProviderDisabled(provider: String) {}
                }
                nativeLocationListener = nativeListener
                lm?.let { manager ->
                    runCatching {
                        if (manager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                            manager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 5_000L, 2f, nativeListener, android.os.Looper.getMainLooper())
                        }
                    }
                    runCatching {
                        if (manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                            manager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 8_000L, 5f, nativeListener, android.os.Looper.getMainLooper())
                        }
                    }
                }
            }
        } catch (e: Exception) {
            android.util.Log.w("MainActivity", "Location update error: ${e.message}")
        }
    }

    override fun onDestroy() {
        try {
            // إلغاء تسجيل تحديثات الموقع
            locationCallback?.let { callback ->
                try {
                    val fusedLocationClient = com.google.android.gms.location.LocationServices.getFusedLocationProviderClient(applicationContext)
                    fusedLocationClient.removeLocationUpdates(callback)
                } catch (e: Exception) {
                    android.util.Log.w("MainActivity", "Remove location error: ${e.message}")
                }
            }
            locationCallback = null
            nativeLocationListener?.let { listener ->
                runCatching {
                    val lm = applicationContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                    lm?.removeUpdates(listener)
                }
            }
            nativeLocationListener = null

            // إلغاء تسجيل مستمع الشبكة لمنع تسريب الذاكرة
            networkCallback?.let { cb ->
                try {
                    val cm = applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
                    cm?.unregisterNetworkCallback(cb)
                } catch (e: Exception) {
                    android.util.Log.w("MainActivity", "Unregister network error: ${e.message}")
                }
            }
            networkCallback = null

            // تحرير محرك التعرف الصوتي الاحتياطي إن وجد
            try {
                fallbackSpeechRecognizer?.destroy()
                fallbackSpeechRecognizer = null
            } catch (e: Exception) {
                android.util.Log.w("MainActivity", "Destroy speech recognizer error: ${e.message}")
            }
            
            // تحرير TextToSpeech الموحد
            try {
                VoiceManager.shutdown()
            } catch (e: Exception) {
                android.util.Log.w("MainActivity", "VoiceManager shutdown error: ${e.message}")
            }
        } catch (e: Exception) {
            android.util.Log.w("MainActivity", "onDestroy cleanup error: ${e.message}")
        }
        super.onDestroy()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        splashScreen.setKeepOnScreenCondition { false }
        super.onCreate(savedInstanceState)
        pendingNavigationIntent.value = intent

        enableEdgeToEdge(
            statusBarStyle = androidx.activity.SystemBarStyle.dark(
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = androidx.activity.SystemBarStyle.dark(
                android.graphics.Color.TRANSPARENT
            )
        )
        androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        setContent {
            val viewModel: MainViewModel = hiltViewModel()
            val context = LocalContext.current
            val settingsState by viewModel.settings.collectAsState()

            LaunchedEffect(Unit) {
                try {
                    com.serviseyem.ui.LocaleManager.init(context.applicationContext)
                    initializeAdminVaultIfNeeded()
                    viewModel.loadUserThemeOverride(context)
                    viewModel.initializeUserIdentity(context)
                } catch (e: Exception) {
                    android.util.Log.w("MainActivity", "Startup init error: ${e.message}")
                }
                try {
                    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
                    if (cm != null) {
                        networkCallback?.let { oldCb ->
                            try { cm.unregisterNetworkCallback(oldCb) } catch (_: Exception) {}
                        }

                        val request = android.net.NetworkRequest.Builder()
                            .addCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
                            .build()
                        val newCb = object : android.net.ConnectivityManager.NetworkCallback() {
                            override fun onAvailable(network: android.net.Network) {
                                viewModel.updateOnlineStatus(true)
                            }
                            override fun onLost(network: android.net.Network) {
                                viewModel.updateOnlineStatus(false)
                            }
                        }
                        networkCallback = newCb
                        cm.registerNetworkCallback(request, newCb)
                    }
                } catch (e: Exception) {
                    android.util.Log.w("MainActivity", "Connectivity callback error: ${e.message}")
                }
                try {
                    kotlinx.coroutines.delay(500)
                    VoiceManager.init(context.applicationContext)
                } catch (e: Exception) {
                    android.util.Log.w("MainActivity", "VoiceManager init error: ${e.message}")
                }
            }

            val locationPermissions = arrayOf(
                android.Manifest.permission.ACCESS_FINE_LOCATION,
                android.Manifest.permission.ACCESS_COARSE_LOCATION
            )
            val permissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestMultiplePermissions()
            ) { results ->
                val granted = results.values.any { it }
                if (granted) {
                    viewModel.triggerNotification("📌 تم تفعيل تحديد الموقع التلقائي بدقة عالية!")
                    startFusedLocationUpdates(this@MainActivity, viewModel)
                } else {
                    viewModel.triggerNotification("⚠️ تم رفض إذن الموقع، يمكنك تحديد مدينتك يدوياً")
                }
            }

            val notificationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { granted ->
                if (granted) {
                    NotificationHelper.createNotificationChannels(context)
                    ChatNotificationHelper.createNotificationChannels(context)
                }
            }

            LaunchedEffect(Unit) {
                try {
                    val hasFine = androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED
                    val hasCoarse = androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_COARSE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED
                    if (hasFine || hasCoarse) {
                        startFusedLocationUpdates(this@MainActivity, viewModel)
                    }
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                        val hasNotifPerm = androidx.core.content.ContextCompat.checkSelfPermission(
                            context,
                            android.Manifest.permission.POST_NOTIFICATIONS
                        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                        if (!hasNotifPerm) {
                            val sp = context.getSharedPreferences("yemen_service_prefs", Context.MODE_PRIVATE)
                            if (!sp.getBoolean("asked_post_notifications_v1", false)) {
                                sp.edit().putBoolean("asked_post_notifications_v1", true).apply()
                                notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    }
                } catch (e: Exception) {
                    android.util.Log.w("MainActivity", "Location/Notif permission check error: ${e.message}")
                }
            }

            val userThemeOverride by viewModel.userThemeOverride.collectAsState()
            val rawColors = remember(settingsState, userThemeOverride) {
                resolveThemePalette(settingsState, userThemeOverride)
            }
            val colors = com.serviseyem.ui.theme.rememberAnimatedThemePalette(rawColors)
            val isLightPalette = !colors.isDark
            LaunchedEffect(isLightPalette) {
                androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = isLightPalette
                    isAppearanceLightNavigationBars = isLightPalette
                }
            }

            val isInitialized by viewModel.isInitialized.collectAsState()
            val currentLang by viewModel.currentLanguage.collectAsState()
            val navIntent by pendingNavigationIntent.collectAsState()

            LaunchedEffect(isInitialized, navIntent) {
                val activeIntent = navIntent
                if (isInitialized && activeIntent != null) {
                    try {
                        val openChatId = activeIntent.getStringExtra("openChatChannelId")
                            ?: activeIntent.getStringExtra(ChatNotificationHelper.EXTRA_CHANNEL_ID)
                        val openUrgentCode = activeIntent.getStringExtra("openUrgentRequestCode")
                            ?: activeIntent.getStringExtra("EXTRA_REQUEST_CODE")
                        val navigateTo = activeIntent.getStringExtra("navigate_to")
                            ?: activeIntent.getStringExtra("EXTRA_NAV_TARGET")
                        val targetScreen = activeIntent.getStringExtra("target_screen")

                        when {
                            !openChatId.isNullOrBlank() -> {
                                viewModel.targetChatChannelId = openChatId
                                viewModel.navigateToScreen(AppScreens.CHAT_DIRECT)
                            }
                            !openUrgentCode.isNullOrBlank() -> {
                                viewModel.selectedRequestId = openUrgentCode
                                viewModel.navigateToScreen(AppScreens.URGENT_REQUEST_DETAILS)
                            }
                            navigateTo == "instant_requests" -> {
                                viewModel.navigateToScreen(AppScreens.INSTANT_REQUESTS_VIEW)
                            }
                            navigateTo == "PASSWORD_RECOVERY_PANEL" || navigateTo == "ADMIN_PANEL" || targetScreen == "ADMIN_PANEL" -> {
                                viewModel.navigateToScreen(AppScreens.ADMIN_PANEL)
                            }
                            !targetScreen.isNullOrBlank() && targetScreen != "MAIN" && targetScreen != "HOME" -> {
                                viewModel.navigateToScreen(targetScreen)
                            }
                            !navigateTo.isNullOrBlank() && navigateTo != "MAIN" && navigateTo != "HOME" -> {
                                viewModel.navigateToScreen(navigateTo)
                            }
                        }
                    } catch (e: Exception) {
                        android.util.Log.w("MainActivity", "Deep link routing error: ${e.message}")
                    } finally {
                        pendingNavigationIntent.value = null
                    }
                }
            }

            BackHandler {
                val handled = viewModel.goBack()
                if (!handled) {
                    val now = System.currentTimeMillis()
                    if (now - lastBackPressTime < 2000) {
                        finish()
                    } else {
                        lastBackPressTime = now
                        Toast.makeText(context, "Press again to exit / اضغط مرة أخرى للخروج", Toast.LENGTH_SHORT).show()
                    }
                }
            }

            MaterialTheme(
                colorScheme = colors.scheme,
                typography = com.serviseyem.ui.theme.YemenTypography,
                shapes = com.serviseyem.ui.theme.YemenShapes
            ) {
                com.serviseyem.ui.LocalizationProvider(langCode = currentLang) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = colors.background
                    ) {
                        var showWelcomeSplash by remember { mutableStateOf(true) }
                        LaunchedEffect(navIntent) {
                            val active = navIntent
                            val hasDeepLink = active != null && (
                                !active.getStringExtra("openChatChannelId").isNullOrBlank() ||
                                !active.getStringExtra("openUrgentRequestCode").isNullOrBlank() ||
                                !active.getStringExtra("navigate_to").isNullOrBlank() ||
                                !active.getStringExtra("target_screen").isNullOrBlank()
                            )
                            if (hasDeepLink) {
                                showWelcomeSplash = false
                            } else if (showWelcomeSplash) {
                                kotlinx.coroutines.delay(2200)
                                showWelcomeSplash = false
                            }
                        }

                        Box(modifier = Modifier.fillMaxSize()) {
                            LivingSkyBackdrop(
                                viewModel = viewModel,
                                themeColors = colors,
                                modifier = Modifier.fillMaxSize()
                            )
                            AppNavigator(
                                viewModel = viewModel,
                                themeColors = colors,
                                permissionLauncher = permissionLauncher,
                                locationPermissions = locationPermissions
                            )
                            androidx.compose.animation.AnimatedVisibility(
                                visible = showWelcomeSplash,
                                exit = androidx.compose.animation.fadeOut(
                                    animationSpec = androidx.compose.animation.core.tween(400)
                                )
                            ) {
                                YemenSplashScreen(
                                    settingsState = settingsState,
                                    onSkip = { showWelcomeSplash = false }
                                )
                            }
                            com.serviseyem.ui.components.ConfirmationDialog(
                                isVisible = showMicRationaleDialog.value,
                                title = "🎙️ إذن الميكروفون",
                                message = "نحتاج إلى إذن الميكروفون لتمكين ميزة البحث الصوتي والأوامر الصوتية الذكية مع المساعد الذكي لمساعدتك بسرعة وسهولة.",
                                confirmLabel = "منح الإذن",
                                cancelLabel = "إلغاء",
                                onConfirm = {
                                    showMicRationaleDialog.value = false
                                    recordAudioPermissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
                                },
                                onDismiss = {
                                    showMicRationaleDialog.value = false
                                    Toast.makeText(context, "تم إلغاء منح إذن الصوت. يمكنك البحث بالكتابة بدلاً من ذلك.", Toast.LENGTH_SHORT).show()
                                },
                                themeColors = colors
                            )
                        }
                    }
                }
            }
        }
    }

    /**
     * 🔐 تهيئة Vault المالك والأدمن بشكل آمن عند التشغيل
     */
    private fun initializeAdminVaultIfNeeded() {
        lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                com.serviseyem.utils.SecureAdminStorage.ensureDefaultCredentialsIfMissing(this@MainActivity)
            } catch (e: Exception) {
                android.util.Log.e("MainActivity", "Vault init error: ${e.message}")
            }
        }
    }
}

@Composable
private fun LivingSkyBackdrop(
    viewModel: MainViewModel,
    themeColors: com.serviseyem.utils.VisualThemePalette,
    modifier: Modifier = Modifier
) {
    val selectedCity by viewModel.filterCityId.collectAsState()
    LivingSkyAtmosphere(
        cityName = selectedCity.orEmpty().ifBlank { "صنعاء" },
        themeColors = themeColors,
        modifier = modifier
    )
}
