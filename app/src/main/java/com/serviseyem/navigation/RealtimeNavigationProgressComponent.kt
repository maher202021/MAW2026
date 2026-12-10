package com.serviseyem.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class NavTravelMode(
    val label: String,
    val emoji: String,
    val durationFactor: Double
) {
    CAR("سيارة", "🚗", 1.0),
    BIKE("دراجة", "🏍", 1.35),
    WALK("مشي", "🚶", 4.5)
}

/**
 * 🧭 RealtimeNavigationProgressComponent
 * شريط الملاحة السفلي النظيف بأسلوب Google/Amap (#0B1F33):
 * - الوضع المصغّر (الافتراضي): مقبض سحب علوي، زر إنهاء دائري أحمر، الوقت المتبقي بالأخضر (#10B981)، المسافة ووقت الوصول، وزر التوسيع/التصغير.
 * - الوضع الموسّع: اختيار وسيلة التنقل (سيارة/دراجة/مشي)، شريط تقدم المسار، المسارات البديلة، وتجربة المسار.
 */
@Composable
fun RealtimeNavigationProgressComponent(
    isOfflineMode: Boolean,
    progressPercentage: Float,
    remainingDistanceText: String,
    estimatedDurationText: String,
    estimatedArrivalTimeText: String,
    currentSpeedKmh: Int = 0,
    currentInstruction: String,
    nextManeuver: ManeuverType,
    destinationName: String,
    selectedTravelMode: NavTravelMode = NavTravelMode.CAR,
    onSelectTravelMode: (NavTravelMode) -> Unit = {},
    isExpanded: Boolean = false,
    onToggleExpanded: () -> Unit = {},
    alternativeRoutes: List<RouteAlternativeOption> = emptyList(),
    selectedRouteIndex: Int = 0,
    onSelectRoute: (Int) -> Unit = {},
    isSimulating: Boolean = false,
    onToggleSimulate: () -> Unit = {},
    isVoiceMuted: Boolean = false,
    onToggleVoice: () -> Unit = {},
    onRecenterClick: () -> Unit = {},
    onEndNavigationClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progressPercentage.coerceIn(0f, 1f),
        label = "nav_progress"
    )

    Surface(
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = Color(0xFF0B1F33).copy(alpha = 0.97f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
        shadowElevation = 18.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // مقبض علوي ناعم للتوسيع/التصغير بالضغط
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleExpanded() }
                    .padding(bottom = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.25f))
                )
            }

            // الصف المصغّر الدائم (زر إنهاء + ETA باللون الأخضر + مسافة/وصول + سهم التوسيع)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                IconButton(
                    onClick = onEndNavigationClick,
                    modifier = Modifier
                        .size(48.dp)
                        .background(Color(0xFFEF4444), CircleShape)
                        .testTag("nav_end_trip_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "إنهاء الرحلة",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onToggleExpanded() }
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = estimatedDurationText,
                        color = Color(0xFF10B981),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$remainingDistanceText • الوصول $estimatedArrivalTimeText",
                        color = Color(0xFFCBD5E1),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onToggleExpanded,
                    modifier = Modifier
                        .size(48.dp)
                        .background(Color.White.copy(alpha = 0.10f), CircleShape)
                        .testTag("nav_bottom_collapse_toggle")
                ) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,
                        contentDescription = if (isExpanded) "تصغير الشريط" else "توسيع التفاصيل",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            // التفاصيل الموسّعة عند الطلب فقط
            AnimatedVisibility(
                visible = isExpanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
                ) {
                    HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

                    // أزرار وسيلة التنقل (سيارة / دراجة / مشي)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NavTravelMode.entries.forEach { mode ->
                            val isSelected = selectedTravelMode == mode
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) Color(0xFF00E5FF).copy(alpha = 0.18f) else Color.White.copy(alpha = 0.06f),
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) Color(0xFF00E5FF) else Color.White.copy(alpha = 0.12f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSelectTravelMode(mode) }
                                    .testTag("nav_travel_mode_${mode.name}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Text(mode.emoji, fontSize = 14.sp)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = mode.label,
                                        color = if (isSelected) Color(0xFF00E5FF) else Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }

                    // الوجهة وحالة الاتصال
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "الوجهة: $destinationName",
                            color = Color.White,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isOfflineMode) Color(0xFF064E3B) else Color(0xFF0C4A6E)
                        ) {
                            Text(
                                text = if (isOfflineMode) "أوفلاين" else "متصل",
                                color = if (isOfflineMode) Color(0xFF10B981) else Color(0xFF00E5FF),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    // شريط تقدم الرحلة
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("تقدم المسار", color = Color(0xFF94A3B8), fontSize = 11.sp)
                            Text(
                                text = "${(animatedProgress * 100).toInt()}% مكتمل",
                                color = Color(0xFF00E5FF),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        LinearProgressIndicator(
                            progress = { animatedProgress },
                            color = Color(0xFF10B981),
                            trackColor = Color.White.copy(alpha = 0.12f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                        )
                    }

                    // المسارات البديلة إن وجدت
                    if (alternativeRoutes.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            alternativeRoutes.forEachIndexed { idx, opt ->
                                val isSelected = idx == selectedRouteIndex
                                val modeDuration = (opt.estimatedDurationSeconds * selectedTravelMode.durationFactor).toInt().coerceAtLeast(30)
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isSelected) Color(0xFF1D4ED8) else Color.White.copy(alpha = 0.08f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSelected) Color(0xFF00E5FF) else Color.White.copy(alpha = 0.14f)
                                    ),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 44.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onSelectRoute(idx) }
                                        .testTag("nav_route_option_$idx")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    ) {
                                        Text(
                                            text = opt.label,
                                            color = Color.White,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${HaversinePrecisionNavigator.formatDurationArabic(modeDuration)} • ${HaversinePrecisionNavigator.formatDistanceArabic(opt.totalDistanceMeters)}",
                                            color = Color(0xFFCBD5E1),
                                            fontSize = 10.5.sp
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // أزرار سريعة (تجربة المسار + موقعي)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onToggleSimulate,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isSimulating) Color(0xFFEF4444) else Color(0xFF0284C7)
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1.3f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("nav_simulate_button")
                        ) {
                            Text(
                                text = if (isSimulating) "⏹ إيقاف التجربة" else "▶ تجربة المسار",
                                color = Color.White,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        OutlinedButton(
                            onClick = onRecenterClick,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(Icons.Default.MyLocation, contentDescription = null, tint = Color(0xFF00E5FF), modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("موقعي", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
