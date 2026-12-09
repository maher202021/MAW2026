package com.serviseyem.ui.screens.map.components

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serviseyem.VoiceManager
import com.serviseyem.navigation.CorridorPoi
import com.serviseyem.navigation.HaversinePrecisionNavigator
import com.serviseyem.navigation.RouteAlternative
import com.serviseyem.navigation.TravelMode
import com.serviseyem.ui.screens.map.utils.MapDistanceCalculator
import com.serviseyem.ui.screens.map.utils.StreetOrLandmark
import com.serviseyem.ui.screens.map.utils.YemeniNavigationHub
import com.serviseyem.utils.ValhallaDownloadManager
import com.serviseyem.utils.VisualThemePalette
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartNavigationPanel(
    userLat: Double,
    userLng: Double,
    themeColors: VisualThemePalette,
    initialDestination: StreetOrLandmark? = null,
    onDrawRouteOnMap: (lat1: Double, lng1: Double, lat2: Double, lng2: Double, destName: String) -> Unit,
    onClearRoute: () -> Unit,
    onCloseNavigation: () -> Unit,
    onPromptDownloadOffline: () -> Unit,
    onOpenDestinationChooser: (() -> Unit)? = null,
    onOpenPlacesDownload: (() -> Unit)? = null,
    onLaunchTurnByTurn: ((Double, Double, String) -> Unit)? = null,
    offlineStateKey: Int = 0,
    computedDistanceKm: Double? = null,
    computedDurationSeconds: Int? = null,
    travelMode: TravelMode = TravelMode.CAR,
    onSelectTravelMode: ((TravelMode) -> Unit)? = null,
    alternatives: List<RouteAlternative> = emptyList(),
    selectedAltIndex: Int = 0,
    onSelectAlternative: ((Int) -> Unit)? = null,
    corridorPois: List<CorridorPoi> = emptyList(),
    onSaveRouteOffline: (() -> Unit)? = null,
    onShareRoute: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isOfflineDownloaded = remember(offlineStateKey, initialDestination) {
        ValhallaDownloadManager.isDownloaded(context)
    }

    // Start collapsed by default so the map & route path are 100% visible to the user!
    var isCollapsed by remember { mutableStateOf(true) }

    // 0: ملاحة بين المدن والمحافظات (Inter-City)
    // 1: ملاحة الشوارع والأحياء والمحلات (Street & Urban)
    var selectedNavTab by remember { mutableIntStateOf(if (initialDestination != null || isOfflineDownloaded) 1 else 0) }

    // Voice announcer toggle
    var isVoiceEnabled by remember { mutableStateOf(true) }

    // Inter-City states
    var originCity by remember { mutableStateOf("صنعاء") }
    var destCity by remember { mutableStateOf("عدن") }

    // Street navigation states
    var streetSearchQuery by remember { mutableStateOf("") }
    var selectedStreetOrLandmark by remember { mutableStateOf<StreetOrLandmark?>(initialDestination) }

    LaunchedEffect(initialDestination) {
        if (initialDestination != null) {
            selectedNavTab = 1
            selectedStreetOrLandmark = initialDestination
        }
    }

    // Active Route Calculation
    val activeRoute = remember(selectedNavTab, originCity, destCity, selectedStreetOrLandmark, userLat, userLng) {
        if (selectedNavTab == 0) {
            YemeniNavigationHub.calculateInterCityRoute(originCity, destCity)
        } else {
            val target = selectedStreetOrLandmark ?: YemeniNavigationHub.POPULAR_STREETS_LANDMARKS.first()
            YemeniNavigationHub.calculateStreetRoute(userLat, userLng, target.lat, target.lng, target.name)
        }
    }

    // Auto-draw route whenever destination or travel mode changes
    LaunchedEffect(activeRoute, travelMode) {
        onDrawRouteOnMap(
            activeRoute.originCoords.first,
            activeRoute.originCoords.second,
            activeRoute.destCoords.first,
            activeRoute.destCoords.second,
            activeRoute.destinationName
        )
    }

    // Filtered streets and landmarks list for search
    val allLandmarks = remember { com.serviseyem.utils.CrossFuzzySearchEngine.getOrLoadLandmarks(context) }
    val filteredStreets = remember(streetSearchQuery, allLandmarks) {
        if (streetSearchQuery.isBlank()) {
            allLandmarks
        } else {
            allLandmarks.filter {
                it.name.contains(streetSearchQuery, ignoreCase = true) ||
                it.area.contains(streetSearchQuery, ignoreCase = true) ||
                it.city.contains(streetSearchQuery, ignoreCase = true) ||
                com.serviseyem.ui.screens.map.utils.YemeniLocalSearchEngine.matchesDialectQuery(
                    streetSearchQuery,
                    "${it.name} ${it.area} ${it.city} ${it.type}"
                )
            }
        }
    }

    val collapsedDistText = remember(computedDistanceKm, activeRoute.distanceKm) {
        val d = computedDistanceKm ?: activeRoute.distanceKm
        String.format(Locale.US, "%.1f", d)
    }
    val collapsedDurText = remember(computedDurationSeconds, activeRoute.durationText) {
        if (computedDurationSeconds != null) {
            val mins = max(1, (computedDurationSeconds / 60.0).roundToInt())
            if (mins >= 60) "${mins / 60} س ${mins % 60} د" else "$mins دقيقة"
        } else {
            activeRoute.durationText
        }
    }

    if (isCollapsed) {
        // ==================== COMPACT 2-ROW HUD BAR (Clean, Non-Wrapping) ====================
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xF80B1220)),
            border = BorderStroke(1.5.dp, Color(0xFF3A6BFF)),
            elevation = CardDefaults.cardElevation(defaultElevation = 12.dp),
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF3A6BFF).copy(alpha = 0.24f),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Navigation, contentDescription = null, tint = Color(0xFF00E5FF), modifier = Modifier.size(20.dp))
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = activeRoute.destinationName,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "📏 $collapsedDistText كم",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF00E5FF),
                                softWrap = false,
                                maxLines = 1
                            )
                            Text(text = "•", fontSize = 11.sp, color = Color(0xFF64748B))
                            Text(
                                text = "⏱️ $collapsedDurText",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF93C5FD),
                                softWrap = false,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (onSaveRouteOffline != null) {
                        IconButton(
                            onClick = onSaveRouteOffline,
                            modifier = Modifier
                                .size(48.dp)
                                .background(Color(0xFF064E3B).copy(alpha = 0.7f), CircleShape)
                        ) {
                            Icon(Icons.Default.BookmarkAdd, contentDescription = "حفظ المسار", tint = Color(0xFF34D399), modifier = Modifier.size(18.dp))
                        }
                    }
                    if (onShareRoute != null) {
                        IconButton(
                            onClick = onShareRoute,
                            modifier = Modifier
                                .size(48.dp)
                                .background(Color(0xFF0E455B).copy(alpha = 0.8f), CircleShape)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = "مشاركة المسار", tint = Color(0xFF38BDF8), modifier = Modifier.size(18.dp))
                        }
                    }
                    IconButton(
                        onClick = {
                            onClearRoute()
                            VoiceManager.stop()
                            onCloseNavigation()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .background(Color(0xFF7F1D1D).copy(alpha = 0.65f), CircleShape)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "إغلاق الملاحة", tint = Color(0xFFFCA5A5), modifier = Modifier.size(18.dp))
                    }
                }

                // Travel Mode & Multi-Route Alternative selector pills
                if (onSelectTravelMode != null) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(TravelMode.entries) { mode ->
                            val selected = travelMode == mode
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectTravelMode(mode) },
                                label = { Text("${mode.emoji} ${mode.labelAr}", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Color(0xFF0EA5E9),
                                    selectedLabelColor = Color.Black,
                                    containerColor = Color(0xFF162032),
                                    labelColor = Color.White
                                )
                            )
                        }
                    }
                }

                if (alternatives.isNotEmpty() && onSelectAlternative != null) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(alternatives.indices.toList()) { idx ->
                            val alt = alternatives[idx]
                            val active = idx == selectedAltIndex
                            val dStr = HaversinePrecisionNavigator.formatDistanceArabic(alt.result.totalDistanceMeters)
                            val tStr = HaversinePrecisionNavigator.formatDurationArabic(alt.result.estimatedDurationSeconds)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (active) Color(0xFF0E455B) else Color(0xFF162032),
                                border = BorderStroke(1.dp, if (active) Color(0xFF00E5FF) else Color(0xFF334155)),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 40.dp)
                                    .clickable { onSelectAlternative(idx) }
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)) {
                                    Text(
                                        text = "${alt.preference.emoji} ${alt.labelAr}",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (active) Color(0xFF00E5FF) else Color.White
                                    )
                                    Text(
                                        text = "$dStr • $tStr",
                                        fontSize = 9.5.sp,
                                        color = Color(0xFFCBD5E1)
                                    )
                                }
                            }
                        }
                    }
                }

                if (corridorPois.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(corridorPois.take(8)) { poi ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFF162032),
                                border = BorderStroke(1.dp, Color(0xFF1E3A5F))
                            ) {
                                Text(
                                    text = "${poi.emoji} ${poi.name}",
                                    color = Color(0xFFA7F3D0),
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onLaunchTurnByTurn != null) {
                        Button(
                            onClick = {
                                onLaunchTurnByTurn(
                                    activeRoute.destCoords.first,
                                    activeRoute.destCoords.second,
                                    activeRoute.destinationName
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1.25f)
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(Icons.Default.Navigation, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("تتبع وابدأ الملاحة", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, softWrap = false, maxLines = 1)
                        }
                    }

                    Button(
                        onClick = { isCollapsed = false },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B)),
                        border = BorderStroke(1.dp, Color(0xFF3A6BFF).copy(alpha = 0.7f)),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(0.85f)
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Default.ExpandLess, contentDescription = null, tint = Color(0xFF00E5FF), modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(2.dp))
                        Text("خيارات", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, softWrap = false, maxLines = 1)
                    }

                    if (onOpenDestinationChooser != null) {
                        OutlinedButton(
                            onClick = onOpenDestinationChooser,
                            border = BorderStroke(1.dp, Color(0xFF5B86FF)),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(0.85f)
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("الوجهة", color = Color(0xFF93C5FD), fontSize = 11.5.sp, fontWeight = FontWeight.Bold, softWrap = false, maxLines = 1)
                        }
                    }
                }
            }
        }
    } else {
        // ==================== EXPANDED PANEL ====================
        Card(
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xF90B132B)),
            border = BorderStroke(1.5.dp, Color(0xFF00E5FF)),
            elevation = CardDefaults.cardElevation(defaultElevation = 14.dp),
            modifier = modifier
                .fillMaxWidth()
                .heightIn(max = 500.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Collapse / Minimize Bar Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Navigation,
                            contentDescription = null,
                            tint = Color(0xFF00E5FF),
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "نظام الملاحة الذكي المتطور 🧭",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        // Voice Mute / Unmute Toggle
                        IconButton(
                            onClick = {
                                isVoiceEnabled = !isVoiceEnabled
                                if (!isVoiceEnabled) VoiceManager.stop()
                                else VoiceManager.speak(context, "تم تفعيل التوجيه الصوتي")
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = if (isVoiceEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                                contentDescription = if (isVoiceEnabled) "كتم الصوت" else "تفعيل الصوت",
                                tint = if (isVoiceEnabled) Color(0xFF00E5FF) else Color.Gray,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        // Minimize Button to let user see map fully
                        Button(
                            onClick = { isCollapsed = true },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B)),
                            border = BorderStroke(1.dp, Color(0xFF00E5FF)),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(Icons.Default.ExpandMore, contentDescription = null, tint = Color(0xFF00E5FF), modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(2.dp))
                            Text("تصغير", color = Color(0xFF00E5FF), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }

                        // Close Navigation
                        IconButton(
                            onClick = {
                                onClearRoute()
                                VoiceManager.stop()
                                onCloseNavigation()
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .background(Color(0xFF1E293B), CircleShape)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = Color(0xFFEF4444), modifier = Modifier.size(18.dp))
                        }
                    }
                }

                // Mode Tabs: Inter-City vs Urban Street
                TabRow(
                    selectedTabIndex = selectedNavTab,
                    containerColor = Color(0xFF111C30),
                    contentColor = Color(0xFF00E5FF),
                    divider = {}
                ) {
                    Tab(
                        selected = selectedNavTab == 0,
                        onClick = { selectedNavTab = 0 },
                        text = {
                            Text(
                                text = "🛣️ بين المدن والمحافظات",
                                fontSize = 11.sp,
                                fontWeight = if (selectedNavTab == 0) FontWeight.Bold else FontWeight.Normal,
                                color = if (selectedNavTab == 0) Color(0xFF00E5FF) else Color(0xFF94A3B8)
                            )
                        }
                    )
                    Tab(
                        selected = selectedNavTab == 1,
                        onClick = {
                            if (!isOfflineDownloaded) {
                                onPromptDownloadOffline()
                            }
                            selectedNavTab = 1
                        },
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "🏙️ الشوارع والأحياء",
                                    fontSize = 11.sp,
                                    fontWeight = if (selectedNavTab == 1) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selectedNavTab == 1) Color(0xFF10B981) else Color(0xFF94A3B8)
                                )
                                if (isOfflineDownloaded) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("✓", color = Color(0xFF10B981), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    )
                    Tab(
                        selected = selectedNavTab == 2,
                        onClick = {
                            selectedNavTab = 2
                            if (isVoiceEnabled) {
                                VoiceManager.speak(context, "تم تفعيل وضع المشي لعرض أقرب المساجد ونقاط الخدمات")
                            }
                        },
                        text = {
                            Text(
                                text = "🚶 وضع المشي اليمني",
                                fontSize = 11.sp,
                                fontWeight = if (selectedNavTab == 2) FontWeight.Bold else FontWeight.Normal,
                                color = if (selectedNavTab == 2) Color(0xFFF59E0B) else Color(0xFF94A3B8)
                            )
                        }
                    )
                }

                // Dynamic nearest POIs relative to current GPS for walking mode
                val nearestMosqueText = remember(userLat, userLng, allLandmarks) {
                    if (userLat == 0.0 && userLng == 0.0) return@remember "حدد GPS"
                    val m = allLandmarks
                        .filter { it.name.contains("جامع") || it.name.contains("مسجد") }
                        .map { it to MapDistanceCalculator.calculateDistanceMeters(userLat, userLng, it.lat, it.lng) }
                        .minByOrNull { it.second }
                    if (m != null) "${m.first.name} (${MapDistanceCalculator.formatDistance(m.second)})" else "لا مساجد مسجلة قريبة"
                }
                val nearestSupplyText = remember(userLat, userLng, allLandmarks) {
                    if (userLat == 0.0 && userLng == 0.0) return@remember "حدد GPS"
                    val s = allLandmarks
                        .filter { it.name.contains("سوق") || it.name.contains("مركز") || it.name.contains("مستشفى") || it.type.contains("تجاري") || it.type.contains("ماء") }
                        .map { it to MapDistanceCalculator.calculateDistanceMeters(userLat, userLng, it.lat, it.lng) }
                        .minByOrNull { it.second }
                    if (s != null) "${s.first.name} (${MapDistanceCalculator.formatDistance(s.second)})" else "ابحث بالاسم للخدمات"
                }
                val walkingTimeText = remember(activeRoute.distanceKm) {
                    val mins = max(1, ((activeRoute.distanceKm / 4.2) * 60).roundToInt())
                    if (mins >= 60) "${mins / 60} س ${mins % 60} د" else "$mins دقيقة سيراً"
                }

                // Main Tab Body
                if (selectedNavTab == 2) {
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF162032)),
                        border = BorderStroke(1.dp, Color(0xFFF59E0B))
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "🚶 مميزات مسار المشي في محيطك:",
                                color = Color(0xFFF59E0B),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFF1E293B), modifier = Modifier.weight(1f).padding(2.dp)) {
                                    Column(modifier = Modifier.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("🕌 أقرب مسجد", fontSize = 10.sp, color = Color.LightGray)
                                        Text(nearestMosqueText, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFF1E293B), modifier = Modifier.weight(1f).padding(2.dp)) {
                                    Column(modifier = Modifier.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("🛒 أقرب خدمة/سوق", fontSize = 10.sp, color = Color.LightGray)
                                        Text(nearestSupplyText, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF00E5FF), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFF1E293B), modifier = Modifier.weight(1f).padding(2.dp)) {
                                    Column(modifier = Modifier.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("⏱️ زمن المشي", fontSize = 10.sp, color = Color.LightGray)
                                        Text(walkingTimeText, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF10B981), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                } else if (selectedNavTab == 0) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            var showOriginMenu by remember { mutableStateOf(false) }
                            OutlinedButton(
                                onClick = { showOriginMenu = true },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, Color(0xFF334155)),
                                colors = ButtonDefaults.outlinedButtonColors(containerColor = Color(0xFF162032)),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(horizontalAlignment = Alignment.Start) {
                                    Text("نقطة الانطلاق 📍", fontSize = 9.sp, color = Color(0xFF94A3B8))
                                    Text(originCity, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                            DropdownMenu(
                                expanded = showOriginMenu,
                                onDismissRequest = { showOriginMenu = false }
                            ) {
                                YemeniNavigationHub.CITIES.forEach { city ->
                                    DropdownMenuItem(
                                        text = { Text(city.name) },
                                        onClick = {
                                            originCity = city.name
                                            showOriginMenu = false
                                        }
                                    )
                                }
                            }

                            Box(modifier = Modifier.align(Alignment.CenterVertically)) {
                                Icon(Icons.Default.SwapHoriz, contentDescription = null, tint = Color(0xFF00E5FF))
                            }

                            var showDestMenu by remember { mutableStateOf(false) }
                            OutlinedButton(
                                onClick = { showDestMenu = true },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, Color(0xFF10B981)),
                                colors = ButtonDefaults.outlinedButtonColors(containerColor = Color(0xFF162032)),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(horizontalAlignment = Alignment.Start) {
                                    Text("مدينة الوصول 🏁", fontSize = 9.sp, color = Color(0xFF10B981))
                                    Text(destCity, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                            DropdownMenu(
                                expanded = showDestMenu,
                                onDismissRequest = { showDestMenu = false }
                            ) {
                                YemeniNavigationHub.CITIES.forEach { city ->
                                    DropdownMenuItem(
                                        text = { Text(city.name) },
                                        onClick = {
                                            destCity = city.name
                                            showDestMenu = false
                                        }
                                    )
                                }
                            }
                        }

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(listOf("عدن", "تعز", "الحديدة", "إب", "المكلا", "مأرب", "ذمار")) { city ->
                                FilterChip(
                                    selected = destCity == city,
                                    onClick = { destCity = city },
                                    label = { Text(city, fontSize = 11.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Color(0xFF10B981),
                                        selectedLabelColor = Color.Black,
                                        containerColor = Color(0xFF1E293B),
                                        labelColor = Color.White
                                    )
                                )
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = streetSearchQuery,
                            onValueChange = { streetSearchQuery = it },
                            placeholder = { Text("ابحث عن الشارع، الحي، المستشفى، أو المعلم...", fontSize = 12.sp, color = Color.White.copy(alpha = 0.6f)) },
                            textStyle = androidx.compose.ui.text.TextStyle(
                                color = Color.White,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Color(0xFF10B981)) },
                            trailingIcon = {
                                if (streetSearchQuery.isNotEmpty()) {
                                    IconButton(onClick = { streetSearchQuery = "" }) {
                                        Icon(Icons.Default.Clear, contentDescription = "مسح", tint = Color.Gray)
                                    }
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Color(0xFF162032),
                                unfocusedContainerColor = Color(0xFF162032),
                                focusedBorderColor = Color(0xFF10B981),
                                unfocusedBorderColor = Color(0xFF334155),
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                cursorColor = Color(0xFF10B981)
                            ),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 52.dp)
                        )

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(filteredStreets.take(8)) { street ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selectedStreetOrLandmark?.name == street.name) Color(0xFF10B981) else Color(0xFF1E293B),
                                    border = BorderStroke(1.dp, Color(0xFF334155)),
                                    modifier = Modifier.clickable {
                                        selectedStreetOrLandmark = street
                                        if (isVoiceEnabled) {
                                            VoiceManager.speak(context, "تم اختيار الوجهة: ${street.name}، ${street.area}")
                                        }
                                    }
                                ) {
                                    Text(
                                        text = street.name,
                                        fontSize = 11.sp,
                                        color = if (selectedStreetOrLandmark?.name == street.name) Color.Black else Color.White,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Multi-route Selector (الأسهل 🛣️، الأقصر 📏، الأبسط ⚡)
                if (alternatives.isNotEmpty() && onSelectAlternative != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        alternatives.forEachIndexed { idx, alt ->
                            val isSelected = selectedAltIndex == idx
                            val dStr = HaversinePrecisionNavigator.formatDistanceArabic(alt.result.totalDistanceMeters)
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSelected) Color(0xFF10B981) else Color(0xFF1E293B),
                                border = BorderStroke(1.dp, if (isSelected) Color(0xFF10B981) else Color(0xFF334155)),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clickable {
                                        onSelectAlternative(idx)
                                        if (isVoiceEnabled) {
                                            VoiceManager.speak(context, "تم اختيار ${alt.labelAr}")
                                        }
                                    }
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = "${alt.preference.emoji} ${alt.labelAr}",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) Color.Black else Color.White
                                    )
                                    Text(
                                        text = dStr,
                                        fontSize = 9.sp,
                                        color = if (isSelected) Color.Black.copy(alpha = 0.8f) else Color(0xFF94A3B8)
                                    )
                                }
                            }
                        }
                    }
                }

                // Route Metrics Summary (Distance & Duration scaled cleanly)
                val selectedAlt = alternatives.getOrNull(selectedAltIndex)
                val baseDistKm = selectedAlt?.let { it.result.totalDistanceMeters / 1000.0 }
                    ?: computedDistanceKm
                    ?: activeRoute.distanceKm
                val displayDistance = String.format(Locale.US, "%.1f", baseDistKm)
                val scaledMinutes = selectedAlt?.let { max(1, (it.result.estimatedDurationSeconds / 60.0).roundToInt()) }
                    ?: if (computedDurationSeconds != null) {
                        max(1, (computedDurationSeconds / 60.0).roundToInt())
                    } else {
                        val speed = when (travelMode) {
                            TravelMode.WALK -> 4.5
                            TravelMode.MOTORCYCLE -> 34.0
                            TravelMode.CAR -> if (selectedNavTab == 0) 68.0 else 36.0
                        }
                        max(1, ((baseDistKm / speed) * 60.0).roundToInt())
                    }
                val displayDurationText = if (scaledMinutes >= 60) {
                    "${scaledMinutes / 60} ساعة و ${scaledMinutes % 60} دقيقة"
                } else {
                    "$scaledMinutes دقيقة"
                }

                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF111E38)),
                    border = BorderStroke(1.dp, Color(0xFF1E3A5F))
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Route, contentDescription = null, tint = Color(0xFF00E5FF), modifier = Modifier.size(16.dp))
                                Text(text = "المسافة: $displayDistance كم", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF00E5FF))
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Timer, contentDescription = null, tint = Color(0xFF10B981), modifier = Modifier.size(16.dp))
                                Text(text = "الوقت: $displayDurationText", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF10B981))
                            }
                        }
                        Text(
                            text = "🛣️ ${activeRoute.highwayOrStreetName} • ${travelMode.emoji} ${travelMode.labelAr}",
                            fontSize = 11.sp,
                            color = Color(0xFFCBD5E1),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onOpenDestinationChooser != null) {
                        OutlinedButton(
                            onClick = onOpenDestinationChooser,
                            border = BorderStroke(1.dp, Color(0xFF38BDF8)),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("تغيير الوجهة 🎯", color = Color(0xFF38BDF8), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Button(
                        onClick = {
                            val speechText = "مسار الملاحة إلى ${activeRoute.destinationName}. المسافة $displayDistance كم، والزمن المقدر $displayDurationText. رافقتكم السلامة."
                            VoiceManager.speak(context, speechText)
                            Toast.makeText(context, "🗣️ جاري نطق التوجيهات...", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B)),
                        border = BorderStroke(1.dp, Color(0xFF00E5FF)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Default.VolumeUp, contentDescription = null, tint = Color(0xFF00E5FF), modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("نطق الإرشادات", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    if (onLaunchTurnByTurn != null) {
                        Button(
                            onClick = {
                                onLaunchTurnByTurn(
                                    activeRoute.destCoords.first,
                                    activeRoute.destCoords.second,
                                    activeRoute.destinationName
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3A6BFF)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(Icons.Default.Navigation, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("ملاحة تفصيلية", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Button(
                            onClick = {
                                val arrivalSpeech = "لقد وصلت إلى وجهتك: ${activeRoute.destinationName} بنجاح!"
                                VoiceManager.speak(context, arrivalSpeech)
                                Toast.makeText(context, "🏁 تم إعلان الوصول بنجاح!", Toast.LENGTH_LONG).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(Icons.Default.Celebration, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("إعلان الوصول", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
