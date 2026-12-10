package com.serviseyem.ui.components

import android.content.Intent
import com.serviseyem.ui.*
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serviseyem.data.ProviderEntity
import com.serviseyem.ui.MainViewModel
import com.serviseyem.ui.dialogs.BookingDialog
import com.serviseyem.ui.screens.register.GuestRegistrationDialog
import com.serviseyem.utils.getStarsString
import com.serviseyem.utils.VisualThemePalette

@Composable
fun ProviderCard(
    provider: ProviderEntity,
    themeColors: VisualThemePalette,
    viewModel: MainViewModel,
    onChatOpen: (String) -> Unit
) {
    val context = LocalContext.current
    val settingsState by viewModel.settings.collectAsState()
    val currentUserIdState by viewModel.currentUserId.collectAsState()
    val userLat by viewModel.userLatitude.collectAsState()
    val userLng by viewModel.userLongitude.collectAsState()

    var showDetailsDialog by remember { mutableStateOf(false) }
    var showReviewsListDialog by remember { mutableStateOf(false) }
    var showGuestRegisterDialogForBooking by remember { mutableStateOf(false) }
    var showBookingDialog by remember { mutableStateOf(false) }

    var isPressed by remember { mutableStateOf(false) }
    val scaleFactor by animateFloatAsState(
        targetValue = if (settingsState.enableScaleAnimation && isPressed) settingsState.clickScaleRatio else 1.0f,
        label = "click_scale"
    )

    val isVerified = provider.isVerified || provider.subscriptionStatus == "APPROVED" || provider.isAvailable
    val coverImg = provider.coverImage.ifBlank { "" }
    val avatarImg = provider.profileImage.ifBlank { "" }

    val cardSettings by viewModel.cardSettings.collectAsState()
    val cardCornerDp = cardSettings.cornerRadius.coerceIn(4, 32).dp
    val coverHeightDp = settingsState.coverHeight.coerceIn(0, 220).dp
    val avatarSizeDp = settingsState.avatarSize.coerceIn(36, 92).dp
    val innerPadDp = settingsState.cardPadding.coerceIn(4, 24).dp
    val avatarShape = when (cardSettings.imageShape.lowercase()) {
        "square" -> RoundedCornerShape(8.dp)
        "rounded" -> RoundedCornerShape(14.dp)
        else -> CircleShape
    }
    val resolvedCardBg = remember(settingsState.cardBackgroundHex, cardSettings.backgroundColor) {
        try {
            val hex = if (settingsState.cardBackgroundHex != "#162A2D" && settingsState.cardBackgroundHex.isNotBlank()) {
                settingsState.cardBackgroundHex
            } else {
                cardSettings.backgroundColor.ifBlank { "#0F172A" }
            }
            Color(android.graphics.Color.parseColor(hex))
        } catch (_: Exception) {
            Color(0xFF0F172A)
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp, horizontal = 2.dp)
            .scale(scaleFactor)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        isPressed = true
                        tryAwaitRelease()
                        isPressed = false
                    },
                    onTap = {
                        com.serviseyem.utils.HapticFeedbackHelper.tick(context)
                        showDetailsDialog = true
                    }
                )
            },
        shape = RoundedCornerShape(cardCornerDp),
        colors = CardDefaults.cardColors(containerColor = resolvedCardBg),
        border = BorderStroke(1.dp, Color(0xFF334155)),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 1. Cover / Illustration Section
            if (coverHeightDp > 0.dp) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(coverHeightDp)
                        .background(Color(0xFF1E293B))
                ) {
                    if (coverImg.isNotBlank()) {
                        SmartAsyncImage(
                            model = coverImg,
                            contentDescription = provider.name,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color(0xFF1E293B), resolvedCardBg)
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Handyman,
                                contentDescription = null,
                                tint = Color(0xFF38BDF8).copy(alpha = 0.6f),
                                modifier = Modifier.size(38.dp)
                            )
                        }
                    }

                    // Subtle dark gradient overlay
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, resolvedCardBg.copy(alpha = 0.85f)),
                                    startY = 30f
                                )
                            )
                    )

                    // Badges in Header (Rating on left, Verified on right)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Rating Badge (⭐ 5.0 in capsule with gold star)
                        Surface(
                            color = Color(0xFF1E293B).copy(alpha = 0.95f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, Color(0xFF334155)),
                            shadowElevation = 2.dp,
                            modifier = Modifier.clickable { showReviewsListDialog = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(String.format("%.1f", provider.rating), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                Icon(Icons.Default.Star, contentDescription = "Rating", tint = Color(0xFFF59E0B), modifier = Modifier.size(13.dp))
                            }
                        }

                        // Verified / VIP / Diamond Crown Holographic Seal
                        val showVipNow = provider.isVip && settingsState.showVipBadge
                        val showVerNow = isVerified && settingsState.showVerifiedBadge
                        val isDiamond = isDiamondCrownTier(provider.rating, provider.numReviews, provider.isVip)
                        if (isDiamond || showVipNow || showVerNow) {
                            HolographicTrustSeal(
                                isDiamondCrown = isDiamond,
                                isVip = showVipNow,
                                isVerified = showVerNow
                            )
                        }
                    }
                }
            }

            // 2. Overlapping Avatar & Content Info
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = innerPadDp, vertical = 4.dp)
            ) {
                // Header with Overlapping Avatar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Box(
                        modifier = Modifier
                            .offset(y = if (coverHeightDp > 0.dp) (-20).dp else 0.dp)
                            .size(avatarSizeDp)
                            .clip(avatarShape)
                            .background(resolvedCardBg)
                            .border(2.dp, Color(0xFF2563EB), avatarShape)
                            .shadow(6.dp, avatarShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (avatarImg.isNotBlank()) {
                            SmartAsyncImage(
                                model = avatarImg,
                                contentDescription = provider.name,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(bottom = 2.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = provider.name,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (isVerified && settingsState.showVerifiedBadge) {
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Verified",
                                    tint = Color(0xFF10B981),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                        val profText = if (provider.profession.isBlank()) "صيانة فنية وخدمات متكاملة" else provider.profession
                        Text(
                            text = profText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF38BDF8),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Location & Availability Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .offset(y = if (coverHeightDp > 0.dp) (-10).dp else 0.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.LocationOn, contentDescription = null, tint = Color(0xFF94A3B8), modifier = Modifier.size(13.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        val baseCity = provider.area.ifBlank { provider.cityId }.ifBlank { "اليمن" }
                        val locBase = if (provider.localNeighborhood.isNotBlank()) "$baseCity - ${provider.localNeighborhood}" else baseCity
                        val distLabel = remember(userLat, userLng, provider.latitude, provider.longitude, baseCity) {
                            val userOk = com.serviseyem.utils.LandmarkAddress.isValid(userLat, userLng)
                            val provOk = com.serviseyem.ui.screens.map.utils.MapCoordinateResolver.hasVerifiedGps(provider.latitude, provider.longitude, baseCity)
                            if (userOk && provOk) {
                                val meters = com.serviseyem.ui.screens.map.utils.MapDistanceCalculator.calculateDistanceMeters(userLat, userLng, provider.latitude, provider.longitude)
                                " • ${com.serviseyem.ui.screens.map.utils.MapDistanceCalculator.formatDistance(meters)}"
                            } else ""
                        }
                        Text(
                            text = locBase + distLabel,
                            fontSize = 10.5.sp,
                            color = Color(0xFFCBD5E1),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = (if (provider.isAvailable) Color(0xFF10B981) else Color(0xFFE11D48)).copy(alpha = 0.15f),
                        border = BorderStroke(0.8.dp, if (provider.isAvailable) Color(0xFF10B981) else Color(0xFFE11D48))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .background(if (provider.isAvailable) Color(0xFF10B981) else Color(0xFFE11D48), CircleShape)
                            )
                            Text(
                                text = if (provider.isAvailable) "متاح الآن" else "مشغول",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (provider.isAvailable) Color(0xFF10B981) else Color(0xFFE11D48)
                            )
                        }
                    }
                }

                // 3. Action Buttons Row (Controlled by Admin CARD_CUSTOMIZER)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .offset(y = if (coverHeightDp > 0.dp) (-4).dp else 2.dp)
                        .padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // زر المفضلة (Star)
                    Surface(
                        onClick = { viewModel.toggleFavorite(provider.id) },
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF1E293B),
                        border = BorderStroke(1.dp, Color(0xFF334155)),
                        modifier = Modifier.sizeIn(minWidth = 44.dp, minHeight = 44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Star, contentDescription = "المفضلة", tint = Color(0xFFF59E0B), modifier = Modifier.size(18.dp))
                        }
                    }

                    if (settingsState.showCallButton && provider.phone.isNotBlank()) {
                        Surface(
                            onClick = {
                                try {
                                    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${provider.phone}")))
                                } catch (_: Exception) {
                                    Toast.makeText(context, "تعذر فتح تطبيق الاتصال", Toast.LENGTH_SHORT).show()
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF10B981).copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, Color(0xFF10B981)),
                            modifier = Modifier.sizeIn(minWidth = 44.dp, minHeight = 44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Call, contentDescription = "اتصال", tint = Color(0xFF10B981), modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    // زر حجز الموعد
                    if (settingsState.showBookButton) {
                        Button(
                            onClick = {
                                if (currentUserIdState.isEmpty()) {
                                    showGuestRegisterDialogForBooking = true
                                } else {
                                    showBookingDialog = true
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("📅", fontSize = 11.sp)
                                Text("حجز", color = Color.White, fontSize = 11.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold, maxLines = 2, softWrap = true, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            }
                        }
                    }

                    // زر التفاصيل الكاملة
                    if (settingsState.showDetailsButton) {
                        Button(
                            onClick = { showDetailsDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                            border = BorderStroke(0.8.dp, Color(0xFF334155)),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("📋", fontSize = 11.sp)
                                Text("التفاصيل", color = Color.White, fontSize = 11.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold, maxLines = 2, softWrap = true, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            }
                        }
                    }

                    // زر محادثة فورية
                    if (settingsState.showWhatsappButton) {
                        Button(
                            onClick = { onChatOpen(provider.id) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("💬", fontSize = 11.sp)
                                Text("محادثة", color = Color.White, fontSize = 11.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold, maxLines = 2, softWrap = true, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDetailsDialog) {
        ProviderDetailsDialog(
            provider = provider,
            themeColors = themeColors,
            viewModel = viewModel,
            onDismiss = { showDetailsDialog = false },
            onChatOpen = onChatOpen,
            onBookClick = {
                if (currentUserIdState.isEmpty()) {
                    showGuestRegisterDialogForBooking = true
                } else {
                    showBookingDialog = true
                }
            }
        )
    }

    if (showReviewsListDialog) {
        ProviderReviewsListDialog(
            provider = provider,
            themeColors = themeColors,
            viewModel = viewModel,
            onDismiss = { showReviewsListDialog = false }
        )
    }

    if (showGuestRegisterDialogForBooking) {
        GuestRegistrationDialog(
            viewModel = viewModel,
            themeColors = themeColors,
            onDismiss = { showGuestRegisterDialogForBooking = false },
            onRegisterCompleted = { _, _, _, _ ->
                showGuestRegisterDialogForBooking = false
                showBookingDialog = true
            }
        )
    }

    if (showBookingDialog) {
        BookingDialog(
            provider = provider,
            viewModel = viewModel,
            themeColors = themeColors,
            onDismiss = { showBookingDialog = false }
        )
    }
}
