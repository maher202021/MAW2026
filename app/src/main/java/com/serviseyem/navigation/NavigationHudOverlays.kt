package com.serviseyem.navigation

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serviseyem.utils.LocationStatus
import com.serviseyem.utils.OfflinePlacesDb

@Composable
internal fun NavigationTopHudColumn(
    hasValhallaFiles: Boolean,
    isVoiceMuted: Boolean,
    statusBannerText: String?,
    isGpsWeak: Boolean,
    searchQuery: String,
    isSearching: Boolean,
    searchResults: List<NavigationSearchResult>,
    searchMessage: String?,
    canDownloadPlacesFromSearch: Boolean,
    nextTurnManeuver: ManeuverType,
    currentInstruction: String,
    distanceToNextTurnMeters: Double = 0.0,
    targetName: String,
    onBackClick: () -> Unit,
    onOpenValhallaDialog: () -> Unit,
    onOpenDestChooser: () -> Unit,
    onToggleMute: () -> Unit,
    onDismissBanner: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onClearSearch: () -> Unit,
    onSelectSearchResult: (NavigationSearchResult) -> Unit,
    onOpenPlacesDownload: () -> Unit,
    locationStatus: LocationStatus? = null,
    onLocationStatusAction: () -> Unit = {},
    corridorPois: List<CorridorPoi> = emptyList(),
    onFocusPoi: (CorridorPoi) -> Unit = {},
    onFocusDestination: () -> Unit = {},
    isHudCompact: Boolean = false,
    onToggleHudCompact: () -> Unit = {},
    nextStepInstruction: String? = null,
    nextStepDistanceMeters: Double = 0.0,
    @Suppress("UNUSED_PARAMETER") navMapStyle: String = "osm_streets"
) {
    var isSearchExpanded by remember { mutableStateOf(false) }
    val showSearchPanel = isSearchExpanded || searchQuery.isNotEmpty() || searchResults.isNotEmpty() || searchMessage != null

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Action bar: Back, Mode Badge, Change Dest & Mute
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier
                    .size(48.dp)
                    .background(Color(0xFF0B1220).copy(alpha = 0.92f), RoundedCornerShape(14.dp))
            ) {
                Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = Color.White)
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (hasValhallaFiles) Color(0xFF064E3B).copy(alpha = 0.85f) else Color(0xFF1E3A8A).copy(alpha = 0.85f),
                border = BorderStroke(1.dp, if (hasValhallaFiles) Color(0xFF10B981) else Color(0xFF5B86FF)),
                modifier = Modifier.defaultMinSize(minHeight = 40.dp).clickable(onClick = onOpenValhallaDialog)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (hasValhallaFiles) Color(0xFF10B981) else Color(0xFF00E5FF))
                    )
                    Text(
                        text = if (hasValhallaFiles) "ملاحة أوفلاين (فالدالا)" else "تقريبي • أضف أوفلاين 📥",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IconButton(
                    onClick = { isSearchExpanded = !showSearchPanel },
                    modifier = Modifier
                        .size(48.dp)
                        .background(
                            if (showSearchPanel) Color(0xFF1D4ED8).copy(alpha = 0.94f) else Color(0xFF0B1220).copy(alpha = 0.92f),
                            RoundedCornerShape(14.dp)
                        )
                        .testTag("nav_search_toggle")
                ) {
                    Icon(
                        imageVector = if (showSearchPanel) Icons.Default.SearchOff else Icons.Default.Search,
                        contentDescription = "البحث عن وجهة",
                        tint = if (showSearchPanel) Color.White else Color(0xFF00E5FF)
                    )
                }

                IconButton(
                    onClick = onOpenDestChooser,
                    modifier = Modifier
                        .size(48.dp)
                        .background(Color(0xFF0B1220).copy(alpha = 0.92f), RoundedCornerShape(14.dp))
                        .testTag("nav_change_dest_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.AltRoute,
                        contentDescription = "تغيير الوجهة",
                        tint = Color(0xFF5B86FF)
                    )
                }

                IconButton(
                    onClick = onToggleHudCompact,
                    modifier = Modifier
                        .size(48.dp)
                        .background(Color(0xFF0B1220).copy(alpha = 0.92f), RoundedCornerShape(14.dp))
                        .testTag("nav_hud_compact_toggle")
                ) {
                    Icon(
                        imageVector = if (isHudCompact) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                        contentDescription = if (isHudCompact) "وضع مفصّل" else "وضع مبسّط",
                        tint = Color(0xFFA7F3D0)
                    )
                }

                IconButton(
                    onClick = onToggleMute,
                    modifier = Modifier
                        .size(48.dp)
                        .background(Color(0xFF0B1220).copy(alpha = 0.92f), RoundedCornerShape(14.dp))
                        .testTag("nav_mute_toggle")
                ) {
                    Icon(
                        imageVector = if (isVoiceMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                        contentDescription = "الصوت",
                        tint = if (isVoiceMuted) Color.Gray else Color(0xFF00E5FF)
                    )
                }
            }
        }

        statusBannerText?.let { banner ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF065F46).copy(alpha = 0.92f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(banner, color = Color.White, fontSize = 11.5.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = onDismissBanner) {
                        Text("حسناً", color = Color(0xFFA7F3D0), fontSize = 11.sp)
                    }
                }
            }
        }

        // GPS / LocationHealth Status Warning Banner
        if (locationStatus != null && locationStatus !is LocationStatus.Good) {
            val (msg, bg, clickable) = when (locationStatus) {
                is LocationStatus.NoPermission -> Triple("فعّل إذن الموقع للانطلاق من موقعك الفعلي", Color(0xFFB45309), true)
                is LocationStatus.ProviderOff -> Triple("خدمة GPS متوقفة — اضغط لتشغيلها", Color(0xFFB91C1C), true)
                is LocationStatus.Searching -> Triple("جاري البحث عن إشارة GPS لتحديد نقطة البداية...", Color(0xFF1E3A8A), false)
                is LocationStatus.Weak -> Triple("إشارة GPS ضعيفة (±${locationStatus.accuracyM.toInt()}م)", Color(0xFFB45309), false)
                is LocationStatus.Good -> Triple("", Color.Transparent, false)
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = bg.copy(alpha = 0.92f),
                modifier = Modifier
                    .fillMaxWidth()
                    .let { if (clickable) it.clickable(onClick = onLocationStatusAction) else it }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.GpsNotFixed, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Text(msg, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    if (clickable) {
                        Text("تفعيل", color = Color(0xFF00E5FF), fontSize = 11.5.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        } else if (isGpsWeak) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFEF4444).copy(alpha = 0.9f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Text("إشارة GPS ضعيفة - جاري المتابعة بالتقدير الملاحي", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Collapsible Search Bar
        AnimatedVisibility(visible = showSearchPanel) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF0B1220).copy(alpha = 0.95f),
                border = BorderStroke(1.dp, Color(0xFF3A6BFF).copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = { Text("ابحث عن جولة، محل، جامع، بريد، أو شخص...", color = Color.White.copy(alpha = 0.6f), fontSize = 12.5.sp) },
                        textStyle = androidx.compose.ui.text.TextStyle(
                            color = Color.White,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Color(0xFF00E5FF)) },
                        trailingIcon = {
                            if (isSearching) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color(0xFF00E5FF))
                            } else {
                                IconButton(
                                    onClick = {
                                        if (searchQuery.isNotEmpty()) {
                                            onClearSearch()
                                        } else {
                                            isSearchExpanded = false
                                        }
                                    }
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "إغلاق البحث", tint = Color.Gray)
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
                            unfocusedTextColor = Color.White,
                            cursorColor = Color(0xFF00E5FF)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 50.dp)
                            .testTag("nav_search_input")
                    )

                    if (searchResults.isNotEmpty()) {
                        HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 200.dp)
                        ) {
                            items(searchResults) { result ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            isSearchExpanded = false
                                            onSelectSearchResult(result)
                                        }
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = if (result.isLocal) Icons.Default.Place else Icons.Default.LocationSearching,
                                        contentDescription = null,
                                        tint = if (result.isLocal) Color(0xFF10B981) else Color(0xFF38BDF8),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(text = result.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(text = result.subtitle, color = Color.Gray, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                HorizontalDivider(color = Color.White.copy(alpha = 0.05f))
                            }
                        }
                    } else if (searchMessage != null) {
                        HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = searchMessage,
                                color = Color(0xFFF59E0B),
                                fontSize = 12.sp
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = onOpenDestChooser,
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Text("اختر وجهة بديلة 🎯", color = Color.White, fontSize = 11.5.sp)
                                }
                                if (canDownloadPlacesFromSearch) {
                                    Button(
                                        onClick = onOpenPlacesDownload,
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                    ) {
                                        Text("تحميل الأماكن", color = Color.Black, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Dynamic Turn-by-Turn Banner (#0F172A card, #0E455B/#00E5FF maneuver box, next-step preview)
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFF0F172A).copy(alpha = 0.96f),
            border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.12f)),
            shadowElevation = 12.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .background(Color(0xFF0E455B), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when (nextTurnManeuver) {
                                ManeuverType.TURN_RIGHT, ManeuverType.SLIGHT_RIGHT, ManeuverType.SHARP_RIGHT -> Icons.Default.TurnRight
                                ManeuverType.TURN_LEFT, ManeuverType.SLIGHT_LEFT, ManeuverType.SHARP_LEFT -> Icons.Default.TurnLeft
                                ManeuverType.U_TURN -> Icons.Default.Refresh
                                ManeuverType.ROUNDABOUT -> Icons.Default.ChangeCircle
                                ManeuverType.DESTINATION -> Icons.Default.Flag
                                else -> Icons.Default.ArrowUpward
                            },
                            contentDescription = null,
                            tint = Color(0xFF00E5FF),
                            modifier = Modifier.size(34.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (distanceToNextTurnMeters > 0.0) {
                                Text(
                                    text = HaversinePrecisionNavigator.formatDistanceArabic(distanceToNextTurnMeters),
                                    color = Color.White,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                            Text(
                                text = "🏁 $targetName",
                                color = Color(0xFF38BDF8),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .clickable { onFocusDestination() }
                            )
                        }
                        Text(
                            text = currentInstruction,
                            color = Color.White,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = onToggleHudCompact,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = if (isHudCompact) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = if (isHudCompact) "توسيع التفاصيل" else "طي التفاصيل",
                            tint = Color(0xFFCBD5E1)
                        )
                    }
                }

                if (!nextStepInstruction.isNullOrBlank()) {
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                    val nextDistLabel = if (nextStepDistanceMeters > 0.0) {
                        "بعد ${HaversinePrecisionNavigator.formatDistanceArabic(nextStepDistanceMeters)} — "
                    } else ""
                    Text(
                        text = "ثم: $nextDistLabel$nextStepInstruction",
                        color = Color(0xFF94A3B8),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Route Itinerary / Street Corridor Flow Strip (تسلسل الشوارع والمعالم على المسار - مخفي في الوضع المبسّط)
        if (!isHudCompact && corridorPois.isNotEmpty()) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF0F172A).copy(alpha = 0.94f),
                        border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.55f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("🛣️ الشوارع والمعالم:", color = Color(0xFF38BDF8), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                items(corridorPois.take(14)) { poi ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF162032).copy(alpha = 0.94f),
                        border = BorderStroke(1.dp, Color(0xFF1E293B)),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 30.dp)
                            .clickable { onFocusPoi(poi) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(poi.emoji, fontSize = 12.sp)
                            Text(
                                text = poi.name,
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (poi.sideAr.isNotEmpty()) {
                                Text(
                                    text = "• ${poi.sideAr}",
                                    color = Color(0xFF94A3B8),
                                    fontSize = 9.5.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun NavigationFloatingWidgets(
    is3DMode: Boolean = true,
    navMapStyle: String = "osm_streets",
    isFollowingUser: Boolean = true,
    onCycleMapStyle: () -> Unit = {},
    onToggle3D: () -> Unit = {},
    onZoomIn: () -> Unit = {},
    onZoomOut: () -> Unit = {},
    onRecenterClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        IconButton(
            onClick = onZoomIn,
            modifier = Modifier
                .size(42.dp)
                .background(Color(0xFF0F172A).copy(alpha = 0.94f), CircleShape)
                .clip(CircleShape)
                .testTag("nav_zoom_in_btn")
        ) {
            Icon(Icons.Default.Add, contentDescription = "تكبير الخريطة", tint = Color.White, modifier = Modifier.size(20.dp))
        }

        IconButton(
            onClick = onZoomOut,
            modifier = Modifier
                .size(42.dp)
                .background(Color(0xFF0F172A).copy(alpha = 0.94f), CircleShape)
                .clip(CircleShape)
                .testTag("nav_zoom_out_btn")
        ) {
            Icon(Icons.Default.Remove, contentDescription = "تصغير الخريطة", tint = Color.White, modifier = Modifier.size(20.dp))
        }

        Surface(
            shape = CircleShape,
            color = Color(0xFF0F172A).copy(alpha = 0.94f),
            border = BorderStroke(
                1.5.dp,
                when (navMapStyle) {
                    "satellite_hybrid" -> Color(0xFF10B981)
                    "night" -> Color(0xFF818CF8)
                    else -> Color(0xFF38BDF8)
                }
            ),
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .clickable { onCycleMapStyle() }
                .testTag("nav_style_toggle")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = when (navMapStyle) {
                        "satellite_hybrid" -> Icons.Default.SatelliteAlt
                        "night" -> Icons.Default.Bedtime
                        else -> Icons.Default.Map
                    },
                    contentDescription = "تبديل نمط الخريطة",
                    tint = when (navMapStyle) {
                        "satellite_hybrid" -> Color(0xFF10B981)
                        "night" -> Color(0xFF818CF8)
                        else -> Color(0xFF38BDF8)
                    },
                    modifier = Modifier.size(19.dp)
                )
            }
        }

        Surface(
            shape = CircleShape,
            color = Color(0xFF0F172A).copy(alpha = 0.94f),
            border = BorderStroke(1.5.dp, if (is3DMode) Color(0xFF00E5FF) else Color(0xFF64748B)),
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .clickable { onToggle3D() }
                .testTag("nav_3d_toggle")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = if (is3DMode) "3D" else "2D",
                    color = if (is3DMode) Color(0xFF00E5FF) else Color.White,
                    fontWeight = FontWeight.Black,
                    fontSize = 11.5.sp
                )
            }
        }

        IconButton(
            onClick = onRecenterClick,
            modifier = Modifier
                .size(44.dp)
                .background(
                    if (isFollowingUser) Color(0xFF0B1220).copy(alpha = 0.94f) else Color(0xFF1D4ED8).copy(alpha = 0.96f),
                    CircleShape
                )
                .clip(CircleShape)
                .testTag("nav_recenter_fab")
        ) {
            Icon(
                imageVector = Icons.Default.MyLocation,
                contentDescription = "إعادة التمركز على موقعي",
                tint = if (isFollowingUser) Color(0xFF00E5FF) else Color.White,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
internal fun NavigationSideTelemetryWidgets(
    speedKmh: Int,
    onReportHazardClick: () -> Unit,
    onFocusDestinationClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val speedColor = when {
            speedKmh > 90 -> Color(0xFFEF4444)
            speedKmh > 65 -> Color(0xFFF59E0B)
            else -> Color(0xFF00E5FF)
        }
        Surface(
            shape = CircleShape,
            color = Color(0xFF0F172A).copy(alpha = 0.92f),
            border = BorderStroke(1.5.dp, speedColor),
            modifier = Modifier.size(48.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "$speedKmh",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black
                )
                Text("كم/س", color = speedColor, fontSize = 8.sp, fontWeight = FontWeight.Bold)
            }
        }

        IconButton(
            onClick = onReportHazardClick,
            modifier = Modifier
                .size(42.dp)
                .background(Color(0xFF7F1D1D).copy(alpha = 0.94f), CircleShape)
                .clip(CircleShape)
                .testTag("nav_hazard_button")
        ) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = "إبلاغ عن تنبيه أو عائق في الطريق",
                tint = Color(0xFFFCD34D),
                modifier = Modifier.size(19.dp)
            )
        }

        IconButton(
            onClick = onFocusDestinationClick,
            modifier = Modifier
                .size(42.dp)
                .background(Color(0xFF0F172A).copy(alpha = 0.94f), CircleShape)
                .clip(CircleShape)
                .testTag("nav_focus_dest_button")
        ) {
            Icon(
                imageVector = Icons.Default.Flag,
                contentDescription = "معاينة الوجهة على الخريطة",
                tint = Color(0xFF34D399),
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
internal fun NavigationCorridorPoiStrip(
    corridorPois: List<CorridorPoi>,
    userAlongMeters: Double,
    selectedPoiId: String?,
    onFocusPoi: (CorridorPoi) -> Unit,
    onNavigateToPoi: (CorridorPoi) -> Unit,
    modifier: Modifier = Modifier
) {
    if (corridorPois.isEmpty()) return

    var isExpanded by remember { mutableStateOf(false) }
    var filterTab by remember { mutableStateOf("ALL") } // ALL, ROUNDS_AREAS, SHOPS_SERVICES

    val upcomingPois = remember(corridorPois, userAlongMeters, filterTab) {
        val base = corridorPois.filter { it.alongMeters >= (userAlongMeters - 120.0) }
            .ifEmpty { corridorPois }
        when (filterTab) {
            "ROUNDS_AREAS" -> base.filter {
                it.category == CorridorPoiCategory.ROUNDABOUT ||
                    it.category == CorridorPoiCategory.UNIVERSITY_SCHOOL ||
                    it.category == CorridorPoiCategory.AREA ||
                    it.category == CorridorPoiCategory.LANDMARK
            }
            "SHOPS_SERVICES" -> base.filter {
                it.category == CorridorPoiCategory.STORE ||
                    it.category == CorridorPoiCategory.PROVIDER ||
                    it.category == CorridorPoiCategory.FUEL ||
                    it.category == CorridorPoiCategory.MEDICAL ||
                    it.category == CorridorPoiCategory.MOSQUE ||
                    it.category == CorridorPoiCategory.RESTAURANT
            }
            else -> base
        }
    }

    val selectedPoi = remember(corridorPois, selectedPoiId) {
        selectedPoiId?.let { id -> corridorPois.firstOrNull { it.id == id } }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF0B1220).copy(alpha = 0.95f),
        border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.4f)),
        shadowElevation = 10.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clickable { isExpanded = !isExpanded }
                    .testTag("nav_corridor_strip_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Signpost,
                        contentDescription = null,
                        tint = Color(0xFFF59E0B),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "معالم وجولات على المسار (${upcomingPois.size})",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = if (isExpanded) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                    contentDescription = if (isExpanded) "طي الشريط" else "توسيع الشريط",
                    tint = Color(0xFF94A3B8),
                    modifier = Modifier.size(20.dp)
                )
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "ALL" to "الكل (${corridorPois.size})",
                            "ROUNDS_AREAS" to "🔄 جولات ومعالم",
                            "SHOPS_SERVICES" to "🛍️ محلات وخدمات"
                        ).forEach { (key, label) ->
                            val active = filterTab == key
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (active) Color(0xFF3A6BFF) else Color(0xFF162032),
                                border = BorderStroke(
                                    1.dp,
                                    if (active) Color(0xFF93C5FD) else Color.White.copy(alpha = 0.1f)
                                ),
                                modifier = Modifier
                                    .clickable { filterTab = key }
                                    .defaultMinSize(minHeight = 32.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = label,
                                        color = Color.White,
                                        fontSize = 10.5.sp,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }

                    if (upcomingPois.isEmpty()) {
                        Text(
                            text = "لا توجد نقاط مطابقة لهذا التصنيف في الجزء المتبقي من المسار.",
                            color = Color(0xFF94A3B8),
                            fontSize = 11.sp,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    } else {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(upcomingPois, key = { it.id }) { poi ->
                                val aheadM = (poi.alongMeters - userAlongMeters).coerceAtLeast(0.0)
                                val aheadLabel = if (aheadM < 60.0 && poi.alongMeters < userAlongMeters) {
                                    "قربك"
                                } else {
                                    "بعد ${HaversinePrecisionNavigator.formatDistanceArabic(aheadM)}"
                                }
                                val isSel = selectedPoiId == poi.id
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSel) Color(0xFF1E3A8A).copy(alpha = 0.85f) else Color(0xFF14202E),
                                    border = BorderStroke(
                                        1.2.dp,
                                        if (isSel) Color(0xFF00E5FF) else Color.White.copy(alpha = 0.14f)
                                    ),
                                    modifier = Modifier
                                        .widthIn(min = 138.dp, max = 210.dp)
                                        .clickable { onFocusPoi(poi) }
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Text(text = poi.emoji, fontSize = 13.sp)
                                            Text(
                                                text = poi.name,
                                                color = Color.White,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = "$aheadLabel • ${poi.sideAr}",
                                            color = Color(0xFF38BDF8),
                                            fontSize = 10.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (selectedPoi != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF162032), RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "${selectedPoi.emoji} ${selectedPoi.name}",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = selectedPoi.subtitle,
                                    color = Color(0xFF94A3B8),
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(
                                onClick = { onNavigateToPoi(selectedPoi) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.defaultMinSize(minHeight = 36.dp)
                            ) {
                                Text("توجيه له", color = Color(0xFF10B981), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun NavigationPickOnMapBar(
    context: Context,
    pickedNavPoint: Pair<Double, Double>?,
    onCancel: () -> Unit,
    onConfirmStart: (label: String, lat: Double, lng: Double) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xF50F172A),
        border = BorderStroke(1.5.dp, Color(0xFF00E5FF)),
        modifier = modifier
    ) {
        if (pickedNavPoint == null) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "اضغط على الخريطة لتحديد الوجهة الجديدة 🎯",
                    color = Color.White,
                    fontSize = 12.5.sp,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onCancel) {
                    Text("إلغاء", color = Color(0xFFEF4444))
                }
            }
        } else {
            val (la, lo) = pickedNavPoint
            val nearest by produceState<String?>(initialValue = null, key1 = la, key2 = lo) {
                value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    OfflinePlacesDb.nearest(context, la, lo)
                }
            }
            val label = nearest?.let { "قرب $it" } ?: "نقطة على الخريطة"
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("الوجهة: $label", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onConfirmStart(label, la, lo) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("ابدأ الملاحة", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("إلغاء", color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
internal fun NavigationRoadTapCard(
    context: Context,
    lat: Double,
    lng: Double,
    fromUserMeters: Double,
    toDestMeters: Double,
    routeCoords: List<Pair<Double, Double>> = emptyList(),
    corridorPois: List<CorridorPoi> = emptyList(),
    onSetDestination: (label: String, lat: Double, lng: Double) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val resolved by produceState<ResolvedRoadLandmark?>(
        initialValue = null,
        key1 = lat,
        key2 = lng
    ) {
        value = resolveFamousRoadLandmark(
            context = context,
            lat = lat,
            lng = lng,
            routeCoords = routeCoords,
            corridorPois = corridorPois
        )
    }
    val placeLabel = resolved?.title ?: "جاري تحديد أشهر معلم..."
    val placeSubtitle = resolved?.subtitle.orEmpty()
    val effectiveLat = resolved?.lat ?: lat
    val effectiveLng = resolved?.lng ?: lng

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xF50B1220),
        border = BorderStroke(1.5.dp, Color(0xFF38BDF8)),
        shadowElevation = 12.dp,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "📍 $placeLabel",
                        color = Color.White,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (placeSubtitle.isNotBlank()) {
                        Text(
                            text = placeSubtitle,
                            color = Color(0xFFA7F3D0),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = Color(0xFF94A3B8))
                }
            }
            Text(
                text = "عنك: ${HaversinePrecisionNavigator.formatDistanceArabic(fromUserMeters)} • للوجهة: ${HaversinePrecisionNavigator.formatDistanceArabic(toDestMeters)}",
                color = Color(0xFF38BDF8),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onSetDestination(placeLabel, effectiveLat, effectiveLng) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("توجيه لهذه النقطة 🎯", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                }
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("إغلاق", color = Color.White)
                }
            }
        }
    }
}
