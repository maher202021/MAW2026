package com.serviseyem.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 🧭 RealtimeNavigationProgressComponent
 * لوحة معلومات سفلية مدمجة وأنيقة للملاحة المباشرة:
 * حالة الاتصال + نسبة التقدم + المسافة والوقت المتبقي + وقت الوصول + أزرار إعادة التمركز والإنهاء.
 */
@Composable
fun RealtimeNavigationProgressComponent(
    isOfflineMode: Boolean,
    progressPercentage: Float, // 0.0f .. 1.0f
    remainingDistanceText: String,
    estimatedDurationText: String,
    estimatedArrivalTimeText: String,
    @Suppress("UNUSED_PARAMETER") currentSpeedKmh: Int = 42,
    @Suppress("UNUSED_PARAMETER") currentInstruction: String,
    @Suppress("UNUSED_PARAMETER") nextManeuver: ManeuverType,
    destinationName: String,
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
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFF0F172A).copy(alpha = 0.96f),
        border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.12f)),
        shadowElevation = 16.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // 1. Trip Metrics Row (Distance, Duration, Green Arrival Time)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(remainingDistanceText, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Black)
                    Text("المسافة", color = Color(0xFF94A3B8), fontSize = 10.5.sp)
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(estimatedDurationText, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Black)
                    Text("المدة", color = Color(0xFF94A3B8), fontSize = 10.5.sp)
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(estimatedArrivalTimeText, color = Color(0xFF10B981), fontSize = 17.sp, fontWeight = FontWeight.Black)
                    Text("الوصول", color = Color(0xFF94A3B8), fontSize = 10.5.sp)
                }
            }

            // 2. Slim Cyan Real-Time Progress Bar
            LinearProgressIndicator(
                progress = { animatedProgress },
                color = Color(0xFF00E5FF),
                trackColor = Color.White.copy(alpha = 0.12f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
            )

            // 3. Connection Badge + Destination + Mute
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (isOfflineMode) Color(0xFF064E3B).copy(alpha = 0.72f) else Color(0xFF1E3A8A).copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, if (isOfflineMode) Color(0xFF10B981) else Color(0xFF5B86FF))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (isOfflineMode) Color(0xFF10B981) else Color(0xFF00E5FF))
                        )
                        Text(
                            text = if (isOfflineMode) "أوفلاين" else "متصل",
                            color = Color.White,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Text(
                    text = destinationName,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp)
                )

                Text(
                    text = "${(animatedProgress * 100).toInt()}%",
                    color = Color(0xFF00E5FF),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.padding(end = 6.dp)
                )

                IconButton(
                    onClick = onToggleVoice,
                    modifier = Modifier
                        .size(48.dp)
                        .background(Color.White.copy(alpha = 0.08f), CircleShape)
                        .testTag("nav_bottom_mute_toggle")
                ) {
                    Icon(
                        imageVector = if (isVoiceMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                        contentDescription = "تبديل التوجيه الصوتي",
                        tint = if (isVoiceMuted) Color.Gray else Color(0xFF00E5FF),
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            // 4. Actions: Recenter & Red Pill End Navigation
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onRecenterClick,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.45f)),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("nav_bottom_recenter")
                ) {
                    Icon(Icons.Default.MyLocation, contentDescription = null, tint = Color(0xFF00E5FF), modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("موقعي", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                Box(
                    modifier = Modifier
                        .weight(1.2f)
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFFEF4444))
                        .clickable(onClick = onEndNavigationClick)
                        .testTag("nav_bottom_end"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("إنهاء", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
    }
}
