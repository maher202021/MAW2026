@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.serviseyem.ui.screens.home

import android.content.Context
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.*

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serviseyem.data.*
import com.serviseyem.ui.*
import com.serviseyem.ui.components.AdminCustomBannerView
import com.serviseyem.ui.components.BannerSliderView
import com.serviseyem.utils.VisualThemePalette
import com.serviseyem.ui.theme.*
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.style.TextOverflow
import com.serviseyem.ui.components.*

import com.serviseyem.data.repositories.*
import com.serviseyem.ui.screens.home.sections.*
import com.serviseyem.*
import com.serviseyem.ui.dialogs.JobApplicationDialog
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.serviseyem.ui.screens.map.VoiceSearchDialog
import com.serviseyem.utils.VoiceSearchHelper
import com.serviseyem.utils.VoiceState
import com.serviseyem.utils.VoiceStatus

/**
 * 🏠 ServicesBrowserLayout - الشاشة الرئيسية لتصفح الخدمات والمتاجر باليمن
 * مفككة ومبنية وفق معمارية Clean Architecture و MVVM النظيفة (<250 سطر)
 */
@Composable
fun ServicesBrowserLayout(
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    activeSectionIdForCreation: String,
    onActiveSectionIdForCreationChange: (String) -> Unit,
    preselectedRegistrationType: String,
    onPreselectedRegistrationTypeChange: (String) -> Unit,
    onChatOpen: (String) -> Unit
) {
    val context = LocalContext.current
    val appContext = context.applicationContext

    val categories by viewModel.categories.collectAsState()
    val allProviders by viewModel.providers.collectAsState()
    val filteredProviders by viewModel.filteredProviders.collectAsState()
    val isProvidersLoading by viewModel.isProvidersLoading.collectAsState()
    val selectedCategory by viewModel.selectedCategoryId.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val stores by viewModel.stores.collectAsState()
    val properties by viewModel.properties.collectAsState()
    val products by viewModel.products.collectAsState()
    val isVipOnly by viewModel.filterVipOnly.collectAsState()
    val isAvailableOnly by viewModel.filterAvailableOnly.collectAsState()
    val citiesList by viewModel.cities.collectAsState()
    val activeCityId by viewModel.filterCityId.collectAsState()
    val radiusKm by viewModel.maxKmRadius.collectAsState()
    val neighborFilter by viewModel.filterNeighborhoodName.collectAsState()
    val phoneOrNameFilter by viewModel.phoneOrNameFilter.collectAsState()
    val bannersList by viewModel.banners.collectAsState()
    val settingsState by viewModel.settings.collectAsState()
    val paymentWallets by viewModel.paymentWallets.collectAsState()

    val filteredStores by viewModel.filteredStores.collectAsState()
    val filteredProperties by viewModel.filteredProperties.collectAsState()

    var showFiltersPanel by remember { mutableStateOf(false) }
    var selectedStoreForDetails by remember { mutableStateOf<StoreEntity?>(null) }
    var selectedPropertyForDetails by remember { mutableStateOf<PropertyEntity?>(null) }
    var selectedJobForDetails by remember { mutableStateOf<JobEntity?>(null) }
    var showJobApplicationForJob by remember { mutableStateOf<JobEntity?>(null) }
    var providersLimit by remember { mutableStateOf(10) }
    val activeTabName by viewModel.activeBrowserTab.collectAsState()
    var showOfflineWalletDialog by remember { mutableStateOf(false) }
    var showDailyChallengeDialog by remember { mutableStateOf(false) }

    var voiceState by remember { mutableStateOf(VoiceState()) }
    var searchFocusTick by remember { mutableIntStateOf(0) }
    val voiceHelper = remember(context) {
        VoiceSearchHelper(
            context = context,
            onFinal = { spoken ->
                viewModel.updateSearchQuery(spoken)
                voiceState = VoiceState(status = VoiceStatus.IDLE)
            },
            onState = { newState ->
                voiceState = newState
            }
        )
    }
    DisposableEffect(voiceHelper) {
        onDispose { voiceHelper.destroy() }
    }
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            voiceHelper.start()
        } else {
            voiceState = VoiceState(
                status = VoiceStatus.ERROR,
                message = "صلاحية الميكروفون مطلوبة للبحث الصوتي. يمكنك السماح بها أو استعمال ميكروفون لوحة المفاتيح.",
                canOpenSettings = true,
                canUseKeyboard = true
            )
        }
    }

    val platformSections by viewModel.platformHomeSections.collectAsState()

    val activeTabs = remember(settingsState, platformSections) {
        val list = mutableListOf("الرئيسية")
        platformSections
            .filter { it.isVisible && it.routeKey != "SERVICES_HOME" }
            .sortedBy { it.order }
            .forEach { sec ->
                when (sec.routeKey) {
                    "STORES" -> if (settingsState.isStoresEnabled) list.add("المحلات والمتاجر")
                    "RESTAURANTS" -> list.add("المطاعم والكافيهات")
                    "MEDICAL" -> list.add("المراكز الطبية")
                    "PROPERTIES" -> if (settingsState.isPropertiesEnabled) list.add("العقارات")
                    "JOBS" -> list.add("إعلانات الوظائف")
                    "FAVORITES" -> list.add("المفضلة")
                    else -> if (!sec.isBuiltIn) list.add("CUSTOM_${sec.id}")
                }
            }
        list.distinct()
    }

    val activeTabBg = Color.Transparent

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(activeTabBg),
        contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 16.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (activeTabName == "الرئيسية") {
            // 1. Top Custom Banner
            if (settingsState.bannerEnabled && settingsState.bannerLocation == "TOP") {
                item {
                    AdminCustomBannerView(settingsState = settingsState, themeColors = themeColors)
                }
            }

            // 2. Banner Slider or Signature 3D Theme Hero Banner
            if (bannersList.isNotEmpty()) {
                item {
                    BannerSliderView(banners = bannersList, themeColors = themeColors) { catTarget ->
                        if (catTarget.isNotEmpty()) viewModel.selectCategory(catTarget)
                    }
                }
            } else if (!(settingsState.bannerEnabled && settingsState.bannerLocation == "TOP")) {
                item {
                    Surface(
                        onClick = { viewModel.setActiveBrowserTab("المحلات والمتاجر") },
                        shape = RoundedCornerShape(18.dp),
                        color = themeColors.bannerStart,
                        border = BorderStroke(1.dp, themeColors.bevelHighlight),
                        shadowElevation = if (themeColors.isDark) 6.dp else 5.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(126.dp)
                            .padding(horizontal = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(themeColors.bannerStart, themeColors.bannerEnd)
                                    )
                                )
                        ) {
                            ThemeHeroArtworkBackdrop(themeColors = themeColors)
                            Column(
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.Start,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 18.dp, vertical = 14.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = themeColors.bannerText.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = "دليل اليمن • الأول في اليمن 🇾🇪",
                                        color = themeColors.bannerText,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "كل الخدمات التي تحتاجها في مكان واحد",
                                    color = themeColors.bannerText,
                                    fontSize = 15.5.sp,
                                    lineHeight = 22.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 2
                                )
                                Text(
                                    text = "دليلك الشامل للمتاجر والمطاعم والخدمات الموثوقة",
                                    color = themeColors.bannerText.copy(alpha = 0.86f),
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // 3. Search Bar - Floating Glassmorphic with Comprehensive Dropdown Results
            item {
                val isFilterActive = phoneOrNameFilter.isNotEmpty() || neighborFilter.isNotEmpty() || isVipOnly || isAvailableOnly
                val searchDropdownResults = remember(searchQuery, allProviders, stores, properties) {
                    if (searchQuery.trim().length >= 2) {
                        com.serviseyem.utils.CrossFuzzySearchEngine.searchEverything(
                            query = searchQuery,
                            providers = allProviders,
                            stores = stores,
                            properties = properties,
                            userLat = viewModel.userLatitude.value,
                            userLng = viewModel.userLongitude.value,
                            context = context
                        )
                    } else {
                        emptyList()
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                ) {
                    ServicesSearchBar(
                        searchQuery = searchQuery,
                        onSearchQueryChange = { 
                            viewModel.updateSearchQuery(it)
                        },
                        isFilterActive = isFilterActive,
                        onFilterClick = { showFiltersPanel = true },
                        isSpeechSearchEnabled = settingsState.isSpeechSearchEnabled,
                        onVoiceClick = {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                voiceHelper.start()
                            } else {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        themeColors = themeColors,
                        focusRequestTick = searchFocusTick
                    )

                    if (searchDropdownResults.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = themeColors.surface,
                            border = BorderStroke(1.dp, themeColors.primary.copy(alpha = 0.45f)),
                            shadowElevation = 8.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "نتائج البحث المفلترة بالمسافة (${searchDropdownResults.size})",
                                        color = themeColors.primary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "المسار والملاحة ↗",
                                        color = themeColors.textSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                                HorizontalDivider(color = themeColors.border)
                                searchDropdownResults.take(8).forEach { item ->
                                    val userLat = viewModel.userLatitude.value
                                    val userLng = viewModel.userLongitude.value
                                    val distMeters = com.serviseyem.ui.screens.map.utils.MapDistanceCalculator.calculateDistanceMeters(
                                        userLat, userLng, item.latitude, item.longitude
                                    )
                                    val distFormatted = if (distMeters > 0) com.serviseyem.ui.screens.map.utils.MapDistanceCalculator.formatDistance(distMeters) else ""
                                    val etaFormatted = if (distMeters > 0) com.serviseyem.ui.screens.map.utils.MapDistanceCalculator.computeEta(distMeters) else ""

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                viewModel.openNavigation(item.latitude, item.longitude, item.title)
                                            }
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        val iconBadge = when (item.type) {
                                            com.serviseyem.utils.CrossFuzzySearchEngine.SearchType.STORE -> "🏪"
                                            com.serviseyem.utils.CrossFuzzySearchEngine.SearchType.PERSON -> "🛠️"
                                            com.serviseyem.utils.CrossFuzzySearchEngine.SearchType.STREET -> "📍"
                                            com.serviseyem.utils.CrossFuzzySearchEngine.SearchType.PROPERTY -> "🏠"
                                            com.serviseyem.utils.CrossFuzzySearchEngine.SearchType.CITY -> "🇾🇪"
                                            com.serviseyem.utils.CrossFuzzySearchEngine.SearchType.AREA -> "📍"
                                            else -> "📍"
                                        }
                                        Text(text = iconBadge, fontSize = 18.sp)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.title,
                                                color = themeColors.textPrimary,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = if (distFormatted.isNotEmpty()) "${item.subtitle} • $distFormatted" else item.subtitle,
                                                color = themeColors.textSecondary,
                                                fontSize = 11.5.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (etaFormatted.isNotEmpty()) {
                                                Text(
                                                    text = etaFormatted,
                                                    color = themeColors.primary,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Medium
                                                )
                                            }
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = themeColors.tint,
                                            border = BorderStroke(1.dp, themeColors.primary.copy(alpha = 0.45f))
                                        ) {
                                            Text(
                                                text = "انطلق 📍",
                                                color = themeColors.primary,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            
            // 3.8 Custom Notification Card (تنبيه العروض الحصرية بتصميم 3D متناسق مع الثيم)
            item {
                val currentCategoryTitle = selectedCategory?.ifBlank { "جميع الأقسام" } ?: "جميع الأقسام"
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = themeColors.surface,
                    border = BorderStroke(1.dp, themeColors.primary.copy(alpha = 0.35f)),
                    shadowElevation = if (themeColors.isDark) 3.dp else 4.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.horizontalGradient(listOf(themeColors.surfaceHighlight, themeColors.tint)))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OrbSurface3D(
                            size = 44.dp,
                            shapeRadius = 13.dp,
                            themeColors = themeColors
                        ) {
                            Sculpted3DIcon(
                                kind = Icon3DKind.EXCLUSIVE_OFFERS,
                                themeColors = themeColors,
                                size = 30.dp,
                                contentDescription = "تنبيه العروض الحصرية"
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("تنبيه العروض الحصرية", color = themeColors.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Text("•", color = themeColors.textSecondary)
                                Text(currentCategoryTitle, color = themeColors.textSecondary, fontSize = 11.sp)
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "أحدث العروض والخصومات المتاحة الآن في فئة $currentCategoryTitle - استكشفها الآن!",
                                color = themeColors.textPrimary,
                                fontSize = 11.5.sp,
                                lineHeight = 19.sp,
                                maxLines = 4,
                                softWrap = true
                            )
                        }
                    }
                }
            }

            // 3.9 City Atmospheric Mood + Yemen Super-Hub Quick Strip
            item {
                val activeCityLabel = activeCityId?.ifBlank { "صنعاء" } ?: "صنعاء"
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                    Text(
                        text = com.serviseyem.ui.components.getCityAtmosphericBadge(activeCityLabel),
                        color = themeColors.accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            onClick = {
                                com.serviseyem.utils.HapticFeedbackHelper.click(context)
                                viewModel.navigateToScreen(AppScreens.COMMUNITY_HUB)
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = themeColors.chip1Bg,
                            border = BorderStroke(1.dp, themeColors.chip1Border),
                            shadowElevation = 2.dp,
                            modifier = Modifier.weight(1f).heightIn(min = 44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)) {
                                Text("🇾🇪 المجمع التعاوني", color = themeColors.chip1Fg, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                        Surface(
                            onClick = {
                                com.serviseyem.utils.HapticFeedbackHelper.click(context)
                                showOfflineWalletDialog = true
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = themeColors.chip2Bg,
                            border = BorderStroke(1.dp, themeColors.chip2Border),
                            shadowElevation = 2.dp,
                            modifier = Modifier.weight(1f).heightIn(min = 44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)) {
                                Text("💳 سند QR أوفلاين", color = themeColors.chip2Fg, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                        Surface(
                            onClick = {
                                com.serviseyem.utils.HapticFeedbackHelper.click(context)
                                showDailyChallengeDialog = true
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = themeColors.chip3Bg,
                            border = BorderStroke(1.dp, themeColors.chip3Border),
                            shadowElevation = 2.dp,
                            modifier = Modifier.weight(1f).heightIn(min = 44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)) {
                                Text("🏆 تحدي اليوم", color = themeColors.chip3Fg, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                    }
                }
            }

            // 4. Quick Category Grid (Real Sculpted 3D Icons + Adaptive Theme Cards)
            item {
                data class CategoryGridItem(
                    val title: String,
                    val icon3DKind: Icon3DKind,
                    val onClick: () -> Unit
                )

                val allCategoryItems = remember(platformSections, settingsState.isStoresEnabled, settingsState.isPropertiesEnabled, themeColors.primary, themeColors.primaryLight, themeColors.primaryDark) {
                    val items = mutableListOf<CategoryGridItem>()
                    val visibleOrdered = platformSections
                        .filter { it.isVisible && it.routeKey != "FAVORITES" && it.routeKey != "SERVICES_HOME" }
                        .sortedBy { it.order }

                    visibleOrdered.forEach { sec ->
                        when (sec.routeKey) {
                            "STORES" -> if (settingsState.isStoresEnabled) {
                                items.add(CategoryGridItem(sec.titleAr.ifBlank { "المتاجر" }, Icon3DKind.STORES) {
                                    viewModel.setActiveBrowserTab("المحلات والمتاجر")
                                })
                            }
                            "COMMERCIAL_CENTERS" -> if (settingsState.isStoresEnabled) {
                                items.add(CategoryGridItem(sec.titleAr.ifBlank { "المراكز التجارية" }, Icon3DKind.COMMERCIAL_CENTERS) {
                                    viewModel.setActiveBrowserTab("المحلات والمتاجر")
                                })
                            }
                            "RESTAURANTS" -> {
                                items.add(CategoryGridItem(sec.titleAr.ifBlank { "المطاعم" }, Icon3DKind.RESTAURANTS) {
                                    viewModel.setActiveBrowserTab("المطاعم والكافيهات")
                                })
                            }
                            "MEDICAL" -> {
                                items.add(CategoryGridItem(sec.titleAr.ifBlank { "المراكز الطبية" }, Icon3DKind.MEDICAL) {
                                    viewModel.setActiveBrowserTab("المراكز الطبية")
                                })
                            }
                            "PROPERTIES" -> if (settingsState.isPropertiesEnabled) {
                                items.add(CategoryGridItem(sec.titleAr.ifBlank { "العقارات" }, Icon3DKind.PROPERTIES) {
                                    viewModel.setActiveBrowserTab("العقارات")
                                })
                            }
                            "JOBS" -> {
                                items.add(CategoryGridItem(sec.titleAr.ifBlank { "الوظائف" }, Icon3DKind.JOBS) {
                                    viewModel.setActiveBrowserTab("إعلانات الوظائف")
                                })
                            }
                            "TECHNICIANS", "SERVICES" -> {
                                items.add(CategoryGridItem(sec.titleAr.ifBlank { "الفنيون" }, Icon3DKind.TECHNICIANS) {
                                    viewModel.setActiveBrowserTab("الفنيون")
                                })
                            }
                            "HOME_SERVICES" -> {
                                items.add(CategoryGridItem(sec.titleAr.ifBlank { "خدمات منزلية" }, Icon3DKind.HOME_SERVICES) {
                                    viewModel.setActiveBrowserTab("خدمات منزلية")
                                })
                            }
                            "DELIVERY" -> {
                                items.add(CategoryGridItem(sec.titleAr.ifBlank { "نقل وتوصيل" }, Icon3DKind.DELIVERY) {
                                    viewModel.setActiveBrowserTab("نقل وتوصيل")
                                })
                            }
                            else -> {
                                val customKind = when (sec.sectionType) {
                                    "DELIVERY" -> Icon3DKind.DELIVERY
                                    "WALLET" -> Icon3DKind.WALLET_FINANCE
                                    else -> Icon3DKind.HOME_SERVICES
                                }
                                items.add(CategoryGridItem(sec.titleAr, customKind) {
                                    viewModel.setActiveBrowserTab("CUSTOM_${sec.id}")
                                })
                            }
                        }
                    }

                    // Ensure Technicians/Home Services/Delivery remain available if default built-ins didn't list them separately
                    if (visibleOrdered.any { it.routeKey == "SERVICES_HOME" || it.id == "tab_services" } || platformSections.any { it.routeKey == "SERVICES_HOME" && it.isVisible }) {
                        if (items.none { it.title.contains("الفني") }) {
                            items.add(CategoryGridItem("الفنيون", Icon3DKind.TECHNICIANS) {
                                viewModel.setActiveBrowserTab("الفنيون")
                            })
                        }
                        if (items.none { it.title.contains("منزل") }) {
                            items.add(CategoryGridItem("خدمات منزلية", Icon3DKind.HOME_SERVICES) {
                                viewModel.setActiveBrowserTab("خدمات منزلية")
                            })
                        }
                        if (items.none { it.title.contains("توصيل") }) {
                            items.add(CategoryGridItem("نقل وتوصيل", Icon3DKind.DELIVERY) {
                                viewModel.setActiveBrowserTab("نقل وتوصيل")
                            })
                        }
                    }
                    items
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    val gridSpacing = 6.dp
                    val columns = (maxWidth / 80.dp).toInt().coerceAtLeast(1)
                    val rows = ((allCategoryItems.size + columns - 1) / columns).coerceAtLeast(1)
                    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)
                    val gridHeight = ((104f * fontScale).dp * rows) + (gridSpacing * (rows - 1))

                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 80.dp),
                        userScrollEnabled = false,
                        horizontalArrangement = Arrangement.spacedBy(gridSpacing),
                        verticalArrangement = Arrangement.spacedBy(gridSpacing),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(gridHeight)
                    ) {
                        items(allCategoryItems, key = { "${it.title}_${it.icon3DKind.name}" }) { item ->
                            Surface(
                                onClick = item.onClick,
                                shape = RoundedCornerShape(16.dp),
                                color = themeColors.surface,
                                tonalElevation = 2.dp,
                                shadowElevation = if (themeColors.isDark) 4.dp else 5.dp,
                                border = themeColors.borderCard,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 94.dp)
                                    .wrapContentHeight()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(themeColors.surfaceHighlight, themeColors.surface)
                                            )
                                        )
                                        .padding(vertical = 8.dp, horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    OrbSurface3D(
                                        size = 48.dp,
                                        shapeRadius = 15.dp,
                                        themeColors = themeColors
                                    ) {
                                        Sculpted3DIcon(
                                            kind = item.icon3DKind,
                                            themeColors = themeColors,
                                            size = 34.dp,
                                            contentDescription = item.title
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = item.title,
                                        fontSize = 11.sp,
                                        lineHeight = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = themeColors.textPrimary,
                                        maxLines = 2,
                                        softWrap = true,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 7. Quick Owner Dashboard Access (if user owns a registered business) + Join Banner
            item {
                val jobsList by viewModel.jobs.collectAsState()
                val curUserId by viewModel.currentUserId.collectAsState()
                val curUserPhone by viewModel.currentUserPhone.collectAsState()
                val ownedDestination = remember(curUserId, curUserPhone, allProviders, stores, properties, jobsList) {
                    viewModel.findOwnedBusinessDestination()
                }
                if (ownedDestination != null) {
                    Surface(
                        onClick = {
                            val (route, prepare) = ownedDestination
                            prepare()
                            viewModel.selectedDashboardInitialTab = 0
                            viewModel.navigateToScreen(route)
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = themeColors.surface,
                        border = BorderStroke(1.2.dp, themeColors.primary.copy(alpha = 0.55f)),
                        shadowElevation = 3.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                            .heightIn(min = 52.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                GemSurface3D(
                                    size = 36.dp,
                                    shapeRadius = 11.dp,
                                    themeColors = themeColors
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Settings,
                                        contentDescription = null,
                                        tint = themeColors.onPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = "لوحة تحكم نشاطك التجاري",
                                        color = themeColors.primary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = "إدارة الحجوزات، المنتجات، الأسعار، والإحصائيات مباشرة",
                                        color = themeColors.textSecondary,
                                        fontSize = 10.5.sp
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = themeColors.primary
                            ) {
                                Text(
                                    text = "دخول ↗",
                                    color = themeColors.onPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
                com.serviseyem.ui.components.BespokePremiumSystem.JoinAsProviderBanner(themeColors = themeColors) {
                    viewModel.navigateTo(AppScreens.REGISTER_FORM)
                }
            }

            // 8. Technicians & Providers Header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OrbSurface3D(
                            size = 32.dp,
                            shapeRadius = 10.dp,
                            themeColors = themeColors
                        ) {
                            Sculpted3DIcon(
                                kind = Icon3DKind.TECHNICIANS,
                                themeColors = themeColors,
                                size = 22.dp,
                                contentDescription = null
                            )
                        }
                        Text(
                            "الفنيون ومقدمو الخدمات المعتمدون",
                            color = themeColors.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = themeColors.tint,
                        border = BorderStroke(0.8.dp, themeColors.primary.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = "موثق ✓",
                            color = themeColors.primary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }

        // 5. Main Tab Content
        item {
            Column(modifier = Modifier.fillMaxWidth().padding(bottom = 100.dp)) {
                when (activeTabName) {
                    "الفنيون", "قسم الفنيين" -> {
                        TechniciansSectionView(
                            viewModel = viewModel,
                            themeColors = themeColors,
                            onChatOpen = onChatOpen
                        )
                    }
                    "خدمات منزلية" -> {
                        ComingSoonSectionView(
                            title = "الخدمات المنزلية",
                            subtitle = "نعمل على تجهيز باقة متكاملة من الخدمات المنزلية تشمل التنظيف الشامل، التعقيم، ورعاية الحدائق بأعلى معايير الجودة والأمان.",
                            iconEmoji = "🧹",
                            gradient = androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color(0xFF0284C7), Color(0xFF0D9488))),
                            onBackClick = { viewModel.setActiveBrowserTab("الرئيسية") },
                            onRegisterClick = {
                                viewModel.setTargetRegistrationType("home_services")
                                viewModel.navigateTo(AppScreens.REGISTER_FORM)
                            }
                        )
                    }
                    "نقل وتوصيل" -> {
                        ComingSoonSectionView(
                            title = "النقل والتوصيل",
                            subtitle = "نعمل على تجهيز أسطول النقل والتوصيل السريع لنقل البضائع، الطرود، والأثاث بين جميع المدن والمحافظات اليمنية.",
                            iconEmoji = "🚗",
                            gradient = androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color(0xFF6366F1), Color(0xFF8B5CF6))),
                            onBackClick = { viewModel.setActiveBrowserTab("الرئيسية") },
                            onRegisterClick = {
                                viewModel.setTargetRegistrationType("delivery")
                                viewModel.navigateTo(AppScreens.REGISTER_FORM)
                            }
                        )
                    }
                    "المفضلة" -> {
                        FavoritesScreenLayout(
                            viewModel = viewModel,
                            themeColors = themeColors,
                            onBackClick = { viewModel.setActiveBrowserTab("الرئيسية") },
                            onOpenProviderDetails = {
                                viewModel.selectedProvider = it
                                viewModel.navigateTo("DYNAMIC_PROFILE")
                            },
                            onOpenStoreDetails = { selectedStoreForDetails = it },
                            onOpenPropertyDetails = { selectedPropertyForDetails = it },
                            onOpenChat = onChatOpen
                        )
                    }
                    "المحلات والمتاجر", "المحلات", settingsState.storesTabName -> {
                        StoresSectionView(
                            viewModel = viewModel,
                            themeColors = themeColors,
                            onStoreClick = {
                                viewModel.selectedStore = it
                                viewModel.selectedProvider = null
                                viewModel.selectedProperty = null
                                viewModel.selectedJob = null
                                viewModel.navigateTo("STORE_DETAILS")
                            },
                            onCreateStoreClick = {
                                viewModel.setTargetRegistrationType("store")
                                viewModel.navigateTo(AppScreens.REGISTER_FORM)
                            }
                        )
                    }
                    "المطاعم والكافيهات", "المطاعم" -> {
                        RestaurantsSectionView(
                            viewModel = viewModel,
                            themeColors = themeColors,
                            onStoreClick = {
                                viewModel.selectedStore = it
                                viewModel.selectedProvider = null
                                viewModel.selectedProperty = null
                                viewModel.selectedJob = null
                                viewModel.navigateTo("STORE_DETAILS")
                            },
                            onCreateRestaurantClick = {
                                viewModel.setTargetRegistrationType("restaurant")
                                viewModel.navigateTo(AppScreens.REGISTER_FORM)
                            }
                        )
                    }
                    "المراكز الطبية", "المراكز" -> {
                        MedicalCentersSectionView(
                            viewModel = viewModel,
                            themeColors = themeColors,
                            onStoreClick = {
                                viewModel.selectedStore = it
                                viewModel.selectedProvider = null
                                viewModel.selectedProperty = null
                                viewModel.selectedJob = null
                                viewModel.navigateTo("STORE_DETAILS")
                            },
                            onCreateMedicalClick = {
                                viewModel.setTargetRegistrationType("medical")
                                viewModel.navigateTo(AppScreens.REGISTER_FORM)
                            }
                        )
                    }
                    "العقارات", settingsState.propertiesTabName -> {
                        PropertiesSectionView(
                            viewModel = viewModel,
                            themeColors = themeColors,
                            onPropertyClick = { selectedPropertyForDetails = it },
                            onCreatePropertyClick = {
                                viewModel.setTargetRegistrationType("property")
                                viewModel.navigateTo(AppScreens.REGISTER_FORM)
                            }
                        )
                    }
                    "إعلانات الوظائف", "الوظائف" -> {
                        JobsSectionView(
                            viewModel = viewModel,
                            themeColors = themeColors,
                            onJobClick = { selectedJobForDetails = it },
                            onCreateJobClick = {
                                viewModel.setTargetRegistrationType("job")
                                viewModel.navigateTo(AppScreens.REGISTER_FORM)
                            }
                        )
                    }
                    else -> {
                        val customSec = if (activeTabName.startsWith("CUSTOM_")) {
                            platformSections.find { "CUSTOM_${it.id}" == activeTabName }
                        } else null

                        if (customSec != null) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    color = themeColors.surface,
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, themeColors.primary.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                "${customSec.emoji} ${customSec.titleAr}",
                                                color = themeColors.primary,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            TextButton(onClick = { viewModel.setActiveBrowserTab("الرئيسية") }) {
                                                Text("↩ الرئيسية", color = themeColors.textPrimary, fontSize = 11.sp)
                                            }
                                        }
                                        if (customSec.subtitleAr.isNotBlank()) {
                                            Text(customSec.subtitleAr, color = themeColors.textSecondary, fontSize = 12.sp)
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                            if (customSec.linkToMap && settingsState.isMapFeatureEnabled) {
                                                OutlinedButton(
                                                    onClick = { viewModel.navigateToScreen(AppScreens.MAP_VIEW) },
                                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                                ) {
                                                    Text("الخريطة 🗺️", fontSize = 11.sp, color = themeColors.textPrimary)
                                                }
                                            }
                                            if (customSec.enableBookings) {
                                                Button(
                                                    onClick = {
                                                        viewModel.setTargetRegistrationType("provider")
                                                        viewModel.navigateTo(AppScreens.REGISTER_FORM)
                                                    },
                                                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.primary),
                                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                                ) {
                                                    Text("انضمام للقسم ➕", fontSize = 11.sp, color = themeColors.onPrimary, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                }
                                val sectionProviders = allProviders.filter {
                                    it.profession.contains(customSec.titleAr, ignoreCase = true) ||
                                        it.specialization.contains(customSec.titleAr, ignoreCase = true) ||
                                        it.customCategoryName.contains(customSec.titleAr, ignoreCase = true) ||
                                        it.categoryId.contains(customSec.titleAr, ignoreCase = true)
                                }
                                ServicesBrowserMainContent(
                                    viewModel = viewModel,
                                    themeColors = themeColors,
                                    displayProviders = sectionProviders.ifEmpty { allProviders.take(6) },
                                    displayStores = filteredStores,
                                    displayProperties = filteredProperties,
                                    isProvidersLoading = isProvidersLoading,
                                    categories = categories,
                                    selectedCategoryId = selectedCategory,
                                    onCategorySelected = { viewModel.selectCategory(it ?: "") },
                                    providersLimit = providersLimit,
                                    onLoadMore = { providersLimit += 10 },
                                    onStoreClick = {
                                        viewModel.selectedStore = it
                                        viewModel.navigateTo("STORE_DETAILS")
                                    },
                                    onPropertyClick = { selectedPropertyForDetails = it },
                                    onChatOpen = onChatOpen
                                )
                            }
                        } else {
                            val effectiveDisplayProviders = if (searchQuery.isBlank() &&
                                (selectedCategory.isNullOrBlank() || selectedCategory == "ALL" || selectedCategory == "الكل")) {
                                allProviders
                            } else {
                                filteredProviders
                            }

                            ServicesBrowserMainContent(
                                viewModel = viewModel,
                                themeColors = themeColors,
                                displayProviders = effectiveDisplayProviders,
                                displayStores = filteredStores,
                                displayProperties = filteredProperties,
                                isProvidersLoading = isProvidersLoading,
                                categories = categories,
                                selectedCategoryId = selectedCategory,
                                onCategorySelected = { viewModel.selectCategory(it ?: "") },
                                providersLimit = providersLimit,
                                onLoadMore = { providersLimit += 10 },
                                onStoreClick = {
                                    viewModel.selectedStore = it
                                    viewModel.navigateTo("STORE_DETAILS")
                                },
                                onPropertyClick = { selectedPropertyForDetails = it },
                                onChatOpen = onChatOpen
                            )
                        }
                    }
                }
            }
        }

    }


    // Dialogs & Payment Sheets
    if (showFiltersPanel) {
        FilterPanelDialog(
            cities = citiesList,
            selectedCityId = activeCityId ?: "",
            onSelectCity = { viewModel.setCityFilter(it) },
            categories = categories,
            selectedCategoryId = selectedCategory,
            onSelectCategory = { viewModel.selectCategory(it ?: "") },
            isVipOnly = isVipOnly,
            onToggleVip = { viewModel.toggleVipFilter() },
            isAvailableOnly = isAvailableOnly,
            onToggleAvailable = { viewModel.toggleAvailableFilter() },
            radiusKm = radiusKm,
            onRadiusChange = { viewModel.setRadiusKm(it) },
            neighborhood = neighborFilter,
            onNeighborhoodChange = { viewModel.setNeighborhoodFilter(it) },
            themeColors = themeColors,
            onDismiss = { showFiltersPanel = false }
        )
    }

    selectedStoreForDetails?.let { store ->
        StoreQuickDetailsDialog(
            store = store,
            context = context,
            themeColors = themeColors,
            onDismiss = { selectedStoreForDetails = null },
            onOpenDetails = {
                val storeToOpen = store
                selectedStoreForDetails = null
                viewModel.selectedStore = storeToOpen
                viewModel.selectedProvider = null
                viewModel.selectedProperty = null
                viewModel.selectedJob = null
                viewModel.navigateTo("STORE_DETAILS")
            }
        )
    }

    selectedPropertyForDetails?.let { prop ->
        PropertyQuickDetailsDialog(
            property = prop,
            context = context,
            themeColors = themeColors,
            onDismiss = { selectedPropertyForDetails = null },
            onOpenDetails = {
                val propToOpen = prop
                selectedPropertyForDetails = null
                viewModel.selectedProperty = propToOpen
                viewModel.selectedProvider = null
                viewModel.selectedStore = null
                viewModel.selectedJob = null
                viewModel.navigateTo(AppScreens.PROPERTY_DETAILS)
            }
        )
    }

    selectedJobForDetails?.let { job ->
        JobQuickDetailsDialog(
            job = job,
            context = context,
            themeColors = themeColors,
            onDismiss = { selectedJobForDetails = null },
            onApply = {
                val targetJob = job
                selectedJobForDetails = null
                showJobApplicationForJob = targetJob
            }
        )
    }

    showJobApplicationForJob?.let { job ->
        JobApplicationDialog(
            viewModel = viewModel,
            themeColors = themeColors,
            jobTitle = job.title,
            onDismiss = { showJobApplicationForJob = null }
        )
    }

    if (voiceState.status != VoiceStatus.IDLE) {
        VoiceSearchDialog(
            state = voiceState,
            onRetry = {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) {
                    voiceHelper.start()
                } else {
                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
            onDismiss = {
                voiceHelper.cancel()
                voiceState = VoiceState(status = VoiceStatus.IDLE)
            },
            onUseKeyboardMic = {
                voiceHelper.cancel()
                voiceState = VoiceState(status = VoiceStatus.IDLE)
                searchFocusTick++
            },
            onOpenSettings = {
                VoiceSearchHelper.openVoiceSettings(context)
            }
        )
    }

    if (showOfflineWalletDialog) {
        com.serviseyem.ui.dialogs.OfflineWalletAndReceiptDialog(
            viewModel = viewModel,
            themeColors = themeColors,
            onDismiss = { showOfflineWalletDialog = false }
        )
    }

    if (showDailyChallengeDialog) {
        com.serviseyem.ui.dialogs.DailyChallengeDialog(
            viewModel = viewModel,
            themeColors = themeColors,
            onDismiss = { showDailyChallengeDialog = false }
        )
    }
}
