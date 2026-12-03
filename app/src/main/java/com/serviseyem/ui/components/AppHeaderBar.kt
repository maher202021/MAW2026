package com.serviseyem.ui.components

import androidx.compose.foundation.BorderStroke
import com.serviseyem.ui.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serviseyem.ui.MainViewModel
import com.serviseyem.ui.theme.AdminThemeManagerDialog
import com.serviseyem.ui.theme.Icon3DKind
import com.serviseyem.ui.theme.OrbSurface3D
import com.serviseyem.ui.theme.QuickThemePickerDialog
import com.serviseyem.ui.theme.Sculpted3DIcon
import com.serviseyem.utils.VisualThemePalette

@Composable
fun AppHeaderBar(
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onNotificationsClick: () -> Unit,
    onChatsClick: () -> Unit,
    chatReadTrigger: Int = 0,
    onMenuClick: () -> Unit
) {
    val settingsState by viewModel.settings.collectAsState()
    val currentScreen by viewModel.currentScreen.collectAsState()
    val allNotifications by viewModel.notifications.collectAsState()
    val userPhoneState by viewModel.currentUserPhone.collectAsState()
    val adminRoleState by viewModel.adminRole.collectAsState()
    val currentUserId by viewModel.currentUserId.collectAsState()
    val currentUserPhone by viewModel.currentUserPhone.collectAsState()
    val chatChannels by viewModel.chatChannels.collectAsState()
    val providers by viewModel.providers.collectAsState()
    val currentLang by viewModel.currentLanguage.collectAsState()
    val isEn = currentLang == "en"

    val myProvider = providers.find { it.phone == currentUserPhone }

    val cleanUserId = currentUserId.trim()
    val cleanUserPhone = currentUserPhone.trim().replace(" ", "").replace("+", "")
    val isAdminUser = cleanUserId == "admin" || cleanUserId.startsWith("super_") || adminRoleState != "GUEST"

    val myChannels = remember(chatChannels, cleanUserId, cleanUserPhone, myProvider, isAdminUser) {
        if (isAdminUser) {
            chatChannels
        } else if (cleanUserId.isEmpty() && cleanUserPhone.isEmpty()) {
            emptyList()
        } else {
            chatChannels.filter { ch ->
                val isMySupport = ch.id.startsWith("support_") || (cleanUserId.isNotEmpty() && ch.participants.contains(cleanUserId))
                val isMyUser = cleanUserId.isNotEmpty() && ch.participants.contains(cleanUserId)
                val isMyProvider = myProvider != null && ch.participants.contains(myProvider.id)

                isMySupport || isMyUser || isMyProvider
            }
        }
    }

    val headerContext = LocalContext.current
    val headerSp = remember(headerContext) { headerContext.getSharedPreferences("yemen_service_prefs", android.content.Context.MODE_PRIVATE) }
    val readNotificationIds by viewModel.readNotificationIds.collectAsState()
    
    // Calculate unread notifications count
    val filteredNotifs = remember(allNotifications, userPhoneState, adminRoleState) {
        val cleanPhone = userPhoneState.trim().replace(" ", "").replace("+", "")
        allNotifications.filter { notif ->
            // Filter sensitive notifications (password recovery, private orders)
            val isSensitive = notif.title.contains("كلمة مرور") || notif.message.contains("كلمة المرور") || notif.title.contains("استعادة") || notif.title.contains("طلب عاجل")
            if (isSensitive) {
                val isAdmin = adminRoleState != "GUEST"
                val isMyTarget = cleanPhone.isNotEmpty() && notif.targetValue.contains(cleanPhone)
                if (!isAdmin && !isMyTarget) return@filter false
            }

            when (notif.targetType) {
                "ALL" -> notif.targetAudience != "ADMIN_ONLY"
                "USER", "PROVIDER" -> notif.targetValue.isEmpty() || (cleanPhone.isNotEmpty() && notif.targetValue.contains(cleanPhone))
                "SUPERVISOR", "ADMIN_ONLY" -> adminRoleState != "GUEST"
                else -> true
            }
        }
    }
    val unreadNotifCount = remember(filteredNotifs, readNotificationIds) {
        if (filteredNotifs.isEmpty()) 0 else filteredNotifs.count { it.id !in readNotificationIds }
    }

    // Calculate unread chats count (تفضيل unreadCount من ChatChannel أولاً ثم fallback لـ SharedPreferences)
    val unreadChatsCount = remember(myChannels, chatChannels, headerSp, chatReadTrigger) {
        if (myChannels.isEmpty()) 0 else myChannels.count { ch ->
            val channelUnread = ch.unreadCount[currentUserId] ?: 0
            if (channelUnread > 0) {
                true
            } else {
                val lastMsg = ch.messages.lastOrNull()
                if (lastMsg == null) {
                    false
                } else {
                    val isMe = lastMsg.senderId == currentUserId || (myProvider != null && lastMsg.senderId == myProvider.id)
                    val readTime = headerSp.getLong("chat_read_${ch.id}", 0L)
                    !isMe && lastMsg.timestamp > readTime
                }
            }
        }
    }

    val screenBackStack by viewModel.screenBackStack.collectAsState()
    val showBackButton = screenBackStack.size > 1 || currentScreen != "USER_BROWSE"
    var showQuickThemePicker by remember { mutableStateOf(false) }
    var showAdminThemeManager by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("app_header_bar"),
        color = themeColors.background
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Row 1: Unified Header Bar with App Logo / Title & Action Buttons
            if (!settingsState.hideTopHeaderBar) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val defaultTitle = if (isEn) "Yemen Services Directory" else "دليل خدمات اليمن"
                    val customTitle = settingsState.customAppName.ifEmpty { settingsState.appName.ifEmpty { defaultTitle } }

                    val titleText = when (currentScreen) {
                        "REGISTER_FORM" -> if (isEn) "Join & Register" else "الانضمام والتسجيل"
                        "JOIN_REQUEST_STATUS" -> if (isEn) "Request Status" else "حالة طلب الانضمام"
                        "ADMIN_PANEL" -> if (isEn) "Admin Panel" else "لوحة التحكم والإدارة"
                        "OWNER_PANEL" -> if (isEn) "Owner Backdoor" else "البوابة الخلفية"
                        "ABOUT_APP" -> if (isEn) "About App" else "عن التطبيق"
                        "BOOKINGS_VIEW" -> if (isEn) "Bookings & Orders" else "الحجوزات والطلبات"
                        "MAP_VIEW" -> if (isEn) "Services Map" else "خريطة الخدمات"
                        else -> customTitle
                    }

                    // 1. الجهة اليمنى في RTL (البداية): زر الرجوع عند التفرع + زر الإشعارات
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (showBackButton) {
                            IconButton(
                                onClick = { viewModel.goBack() },
                                modifier = Modifier.testTag("header_back_button")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .background(themeColors.surface, CircleShape)
                                        .border(1.dp, themeColors.border, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = if (isEn) "Back" else "رجوع",
                                        tint = themeColors.textPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        val isDeepTopOrb = themeColors.activeId.equals("peach_coral_teal", true)
                        if (!settingsState.forceAdminTheme || isAdminUser) {
                            IconButton(
                                onClick = { showQuickThemePicker = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("header_theme_switcher_button")
                            ) {
                                OrbSurface3D(
                                    themeColors = themeColors,
                                    size = 36.dp,
                                    shapeRadius = 12.dp,
                                    overrideStart = if (isDeepTopOrb) themeColors.topOrbBg else null,
                                    overrideEnd = if (isDeepTopOrb) themeColors.primaryDark else null
                                ) {
                                    Sculpted3DIcon(
                                        kind = Icon3DKind.PALETTE,
                                        themeColors = themeColors,
                                        size = 24.dp,
                                        contentDescription = if (isEn) "Themes" else "تغيير الثيم"
                                    )
                                }
                            }
                        }
                    }

                    // 2. المنتصف: اسم التطبيق والعلم في Row وسطية بوزن 1f مع Ellipsis
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 6.dp)
                    ) {
                        Text(
                            text = titleText,
                            color = themeColors.textPrimary,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = themeColors.surface,
                            border = BorderStroke(1.dp, themeColors.border)
                        ) {
                            Text(
                                text = "🇾🇪",
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }

                    // 3. الجهة اليسرى في RTL (النهاية): زر البحث + طلباتي + تحديث
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        val isOrdersActive = currentScreen == "ORDERS_VIEW"
                        val isDeepTopOrb = themeColors.activeId.equals("peach_coral_teal", true)
                        Surface(
                            onClick = { viewModel.navigateTo("ORDERS_VIEW") },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isOrdersActive) themeColors.primary else themeColors.ordersBg,
                            border = BorderStroke(1.dp, if (isOrdersActive) themeColors.primaryDark else themeColors.ordersBorder),
                            shadowElevation = 3.dp,
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .wrapContentWidth()
                                .testTag("header_my_orders_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Sculpted3DIcon(
                                    kind = Icon3DKind.ORDERS,
                                    themeColors = themeColors,
                                    size = 16.dp,
                                    contentDescription = null
                                )
                                Text(
                                    text = if (isEn) "Orders" else "طلباتي",
                                    fontSize = 11.5.sp,
                                    lineHeight = 17.sp,
                                    fontWeight = FontWeight.Black,
                                    color = if (isOrdersActive) themeColors.onPrimary else themeColors.ordersText,
                                    softWrap = true,
                                    maxLines = 2
                                )
                            }
                        }

                        val isRefreshingHeader by viewModel.isRefreshing.collectAsState()
                        IconButton(
                            onClick = { viewModel.refreshData(showNotification = true) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("header_refresh_button")
                        ) {
                            OrbSurface3D(
                                themeColors = themeColors,
                                size = 34.dp,
                                shapeRadius = 11.dp,
                                overrideStart = if (isDeepTopOrb) themeColors.topOrbBg else null,
                                overrideEnd = if (isDeepTopOrb) themeColors.primaryDark else null
                            ) {
                                if (isRefreshingHeader) {
                                    CircularProgressIndicator(
                                        color = if (isDeepTopOrb) Color.White else themeColors.primary,
                                        strokeWidth = 1.5.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Sculpted3DIcon(
                                        kind = Icon3DKind.REFRESH,
                                        themeColors = themeColors,
                                        size = 20.dp,
                                        contentDescription = if (isEn) "Refresh" else "تحديث البيانات"
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = { viewModel.navigateToScreen(AppScreens.UNIFIED_SEARCH) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("header_search_button")
                        ) {
                            OrbSurface3D(
                                themeColors = themeColors,
                                size = 34.dp,
                                shapeRadius = 11.dp,
                                overrideStart = if (isDeepTopOrb) themeColors.topOrbBg else null,
                                overrideEnd = if (isDeepTopOrb) themeColors.primaryDark else null
                            ) {
                                Sculpted3DIcon(
                                    kind = Icon3DKind.SEARCH,
                                    themeColors = themeColors,
                                    size = 20.dp,
                                    contentDescription = if (isEn) "Search" else "بحث"
                                )
                            }
                        }
                    }
                }
            }

        // Row 2: Clean 4-Element Navigation Bar (weight 1f each, 32dp icons, full Arabic text):
        // 1. الخرائط | 2. الانضمام | 3. الإشعارات (جرس + عداد) | 4. المحادثات (مغلف + عداد)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (settingsState.hideTopHeaderBar) Modifier.statusBarsPadding() else Modifier)
                .padding(horizontal = 6.dp, vertical = 3.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.verticalGradient(listOf(themeColors.surfaceHighlight, themeColors.surface)))
                .border(BorderStroke(1.dp, themeColors.border), RoundedCornerShape(14.dp))
                .padding(vertical = 4.dp)
                .wrapContentHeight(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 1. الخرائط (خريطة) — تخضع لقرار الأدمن بتفعيل الخرائط وإظهارها للزوار
            val canShowMapNav = isAdminUser || (
                settingsState.isMapsIconVisible &&
                    settingsState.isMapFeatureEnabled &&
                    (settingsState.showMapToVisitors || cleanUserId != "guest")
                )
            if (canShowMapNav) {
                val isMap = currentScreen == AppScreens.MAP_VIEW
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Luxury3DNavIcon(
                        emojiIcon = settingsState.topMapsIcon.ifEmpty { "🗺️" },
                        vectorIcon = Icons.Default.Place,
                        label = if (isEn) "Maps" else "الخرائط",
                        isSelected = isMap,
                        iconSizeDp = 34,
                        iconStyle = settingsState.topNavIconStyle,
                        themeColors = themeColors,
                        icon3DKind = Icon3DKind.MAPS,
                        onClick = { viewModel.navigateToScreen(AppScreens.MAP_VIEW) }
                    )
                }
            }

            // 2. الانضمام (شخص)
            val isJoin = currentScreen == AppScreens.REGISTER_FORM || currentScreen == AppScreens.JOIN_REQUEST_STATUS
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Luxury3DNavIcon(
                    emojiIcon = settingsState.topJoinIcon.ifEmpty { "👤" },
                    vectorIcon = Icons.Default.Person,
                    label = if (isEn) "Join" else "الانضمام",
                    isSelected = isJoin,
                    iconSizeDp = 34,
                    iconStyle = settingsState.topNavIconStyle,
                    themeColors = themeColors,
                    icon3DKind = Icon3DKind.JOIN,
                    onClick = { viewModel.navigateToScreen(AppScreens.REGISTER_FORM) }
                )
            }

            // 3. الإشعارات (جرس + نقطة حمراء نابضة)
            val isNotifScreen = currentScreen == AppScreens.NOTIFICATIONS_VIEW
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Luxury3DNavIcon(
                    emojiIcon = settingsState.topNotifIcon.ifEmpty { "🔔" },
                    vectorIcon = Icons.Default.Notifications,
                    label = if (isEn) "Alerts" else "الإشعارات",
                    isSelected = isNotifScreen,
                    badgeCount = unreadNotifCount,
                    iconSizeDp = 34,
                    iconStyle = settingsState.topNavIconStyle,
                    themeColors = themeColors,
                    icon3DKind = Icon3DKind.NOTIFICATIONS,
                    onClick = {
                        onNotificationsClick()
                    }
                )
            }

            // 4. المحادثات (مغلف + شارة عداد)
            val isChatsScreen = currentScreen == AppScreens.CHAT_LIST || currentScreen == AppScreens.CHAT_DIRECT
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Luxury3DNavIcon(
                    emojiIcon = settingsState.topChatsIcon.ifEmpty { "✉️" },
                    vectorIcon = Icons.Default.Email,
                    label = if (isEn) "Chats" else "المحادثات",
                    isSelected = isChatsScreen,
                    badgeCount = unreadChatsCount,
                    iconSizeDp = 34,
                    iconStyle = settingsState.topNavIconStyle,
                    themeColors = themeColors,
                    icon3DKind = Icon3DKind.CHATS,
                    onClick = { onChatsClick() }
                )
            }
        }
        }
    }

    if (showQuickThemePicker) {
        QuickThemePickerDialog(
            viewModel = viewModel,
            themeColors = themeColors,
            isAdminUser = isAdminUser,
            onOpenAdminThemeManager = { showAdminThemeManager = true },
            onDismiss = { showQuickThemePicker = false }
        )
    }

    if (showAdminThemeManager) {
        AdminThemeManagerDialog(
            viewModel = viewModel,
            themeColors = themeColors,
            onDismiss = { showAdminThemeManager = false }
        )
    }
}
