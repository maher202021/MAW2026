package com.serviseyem.navigation

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serviseyem.utils.CrossFuzzySearchEngine
import com.serviseyem.utils.OfflinePlacesDb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

data class ResolvedRoadLandmark(
    val title: String,
    val subtitle: String,
    val lat: Double,
    val lng: Double
)

data class RoutePreviewSample(
    val lat: Double,
    val lng: Double,
    val bearingDeg: Float,
    val alongMeters: Double,
    val totalMeters: Double,
    val pointIndex: Int
)

/**
 * يستنتج أشهر معلم مجاور لأي نقطة يضغط عليها المستخدم على الطريق أو المسار.
 * يطابق النقطة مع المسار إن كانت قريبة (≤ 300م)، ثم يبحث في معالم المسار + SQLite + قاعدة المعالم المحلية.
 */
suspend fun resolveFamousRoadLandmark(
    context: Context,
    lat: Double,
    lng: Double,
    routeCoords: List<Pair<Double, Double>> = emptyList(),
    corridorPois: List<CorridorPoi> = emptyList()
): ResolvedRoadLandmark = withContext(Dispatchers.IO) {
    var queryLat = lat
    var queryLng = lng
    var snappedToRoute = false

    if (routeCoords.size >= 2) {
        val routePts = routeCoords.map { RoutePoint(it.first, it.second) }
        val proj = HaversinePrecisionNavigator.projectOntoRoute(lat, lng, routePts)
        if (proj != null && proj.crossTrackMeters <= 300.0) {
            val f = (proj.alongMeters / proj.totalRouteMeters.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f)
            val snapped = samplePointAlongRoute(routeCoords, f)
            queryLat = snapped.lat
            queryLng = snapped.lng
            snappedToRoute = true
        }
    }

    // 1) البحث أولاً في المعالم المكتشفة على المسار (تمنح أولوية للجولات والجامعات والمدارس والمساجد)
    val scoredCorridor = corridorPois
        .map { poi ->
            val d = HaversinePrecisionNavigator.distanceMeters(queryLat, queryLng, poi.lat, poi.lng)
            val bonus = when (poi.category) {
                CorridorPoiCategory.ROUNDABOUT -> 220.0
                CorridorPoiCategory.UNIVERSITY_SCHOOL -> 200.0
                CorridorPoiCategory.MOSQUE -> 160.0
                CorridorPoiCategory.AREA -> 150.0
                CorridorPoiCategory.LANDMARK -> 140.0
                else -> 60.0
            }
            Triple(poi, d, bonus - d)
        }
        .filter { it.second <= 850.0 }
        .maxByOrNull { it.third }

    // 2) قاعدة الأماكن المثبتة SQLite
    val dbPlace = runCatching { OfflinePlacesDb.nearest(context, queryLat, queryLng, 850.0) }.getOrNull()

    // 3) قاعدة المعالم والأحياء المدمجة (CrossFuzzySearchEngine)
    val landmarks = runCatching { CrossFuzzySearchEngine.getOrLoadLandmarks(context) }.getOrDefault(emptyList())
    val scoredBuiltin = landmarks
        .asSequence()
        .map { lm ->
            val d = HaversinePrecisionNavigator.distanceMeters(queryLat, queryLng, lm.lat, lm.lng)
            val t = lm.type
            val bonus = when {
                t.contains("جولة") || lm.name.contains("جولة") -> 240.0
                t.contains("جامعة") || t.contains("كلية") || lm.name.contains("جامعة") -> 220.0
                t.contains("مدرسة") || t.contains("معهد") || lm.name.contains("مدرسة") -> 190.0
                t.contains("مستشفى") || t.contains("جامع") || t.contains("مسجد") -> 175.0
                t.contains("منطقة") || t.contains("حي") || t.contains("مديرية") -> 150.0
                else -> 90.0
            }
            Triple(lm, d, bonus - d)
        }
        .filter { it.second <= 950.0 }
        .maxByOrNull { it.third }

    val bestCorridorScore = scoredCorridor?.third ?: Double.NEGATIVE_INFINITY
    val bestBuiltinScore = scoredBuiltin?.third ?: Double.NEGATIVE_INFINITY

    when {
        scoredCorridor != null && bestCorridorScore >= bestBuiltinScore -> {
            val poi = scoredCorridor.first
            val distM = scoredCorridor.second.roundToInt()
            ResolvedRoadLandmark(
                title = "${poi.emoji} ${poi.name}",
                subtitle = "${poi.category.labelAr} • على بُعد $distM م" +
                    if (poi.subtitle.isNotBlank()) " (${poi.subtitle})" else "",
                lat = queryLat,
                lng = queryLng
            )
        }
        scoredBuiltin != null -> {
            val lm = scoredBuiltin.first
            val distM = scoredBuiltin.second.roundToInt()
            val areaInfo = listOf(lm.type, lm.area, lm.city).filter { it.isNotBlank() }.joinToString(" • ")
            ResolvedRoadLandmark(
                title = lm.name,
                subtitle = "$areaInfo (يبعد $distM م)",
                lat = queryLat,
                lng = queryLng
            )
        }
        !dbPlace.isNullOrBlank() -> {
            ResolvedRoadLandmark(
                title = "قرب $dbPlace",
                subtitle = if (snappedToRoute) "نقطة على خط السير" else "معلم قريب من النقطة",
                lat = queryLat,
                lng = queryLng
            )
        }
        else -> {
            ResolvedRoadLandmark(
                title = if (snappedToRoute) "نقطة على خط السير" else "نقطة على الطريق",
                subtitle = String.format(Locale.US, "%.4f, %.4f", queryLat, queryLng),
                lat = queryLat,
                lng = queryLng
            )
        }
    }
}

/**
 * يحسب الموضع والاتجاه على المسار عند نسبة التقدم [0f..1f] للمعاينة التفاعلية قبل الانطلاق.
 */
fun samplePointAlongRoute(coords: List<Pair<Double, Double>>, fraction: Float): RoutePreviewSample {
    if (coords.isEmpty()) return RoutePreviewSample(0.0, 0.0, 0f, 0.0, 0.0, 0)
    if (coords.size == 1) return RoutePreviewSample(coords[0].first, coords[0].second, 0f, 0.0, 0.0, 0)

    val cumDist = DoubleArray(coords.size)
    for (i in 1 until coords.size) {
        val seg = HaversinePrecisionNavigator.distanceMeters(
            coords[i - 1].first, coords[i - 1].second,
            coords[i].first, coords[i].second
        )
        cumDist[i] = cumDist[i - 1] + seg
    }
    val total = cumDist.last().coerceAtLeast(1.0)
    val f = fraction.coerceIn(0f, 1f)
    val targetM = total * f

    var idx = 0
    while (idx < coords.lastIndex - 1 && cumDist[idx + 1] < targetM) {
        idx++
    }
    val segStart = cumDist[idx]
    val segEnd = cumDist[idx + 1]
    val segLen = (segEnd - segStart).coerceAtLeast(0.01)
    val t = ((targetM - segStart) / segLen).coerceIn(0.0, 1.0)

    val lat1 = coords[idx].first
    val lng1 = coords[idx].second
    val lat2 = coords[idx + 1].first
    val lng2 = coords[idx + 1].second
    val curLat = lat1 + (lat2 - lat1) * t
    val curLng = lng1 + (lng2 - lng1) * t

    val dLon = Math.toRadians(lng2 - lng1)
    val y = sin(dLon) * cos(Math.toRadians(lat2))
    val x = cos(Math.toRadians(lat1)) * sin(Math.toRadians(lat2)) -
        sin(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * cos(dLon)
    val bearing = (((Math.toDegrees(atan2(y, x)) % 360.0) + 360.0) % 360.0).toFloat()

    return RoutePreviewSample(
        lat = curLat,
        lng = curLng,
        bearingDeg = bearing,
        alongMeters = targetM,
        totalMeters = total,
        pointIndex = idx
    )
}

@Composable
internal fun NavigationRouteModesBar(
    travelMode: TravelMode,
    alternatives: List<RouteAlternative>,
    selectedAltIndex: Int,
    isPreviewTracking: Boolean,
    onSelectTravelMode: (TravelMode) -> Unit,
    onSelectAlternative: (Int) -> Unit,
    onTogglePreviewTracking: () -> Unit,
    onSaveRouteOffline: () -> Unit,
    onShareRoute: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF0B1220).copy(alpha = 0.95f),
        border = BorderStroke(1.dp, Color(0xFF334155)),
        shadowElevation = 10.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // صف وسائل النقل + تتبع / حفظ / مشاركة
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TravelMode.entries.forEach { mode ->
                    val selected = travelMode == mode
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) Color(0xFF0EA5E9) else Color(0xFF162032),
                        border = BorderStroke(1.dp, if (selected) Color(0xFF38BDF8) else Color(0xFF334155)),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectTravelMode(mode) }
                            .testTag("nav_mode_${mode.name.lowercase(Locale.US)}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "${mode.emoji} ${mode.labelAr}",
                                color = if (selected) Color.Black else Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                IconButton(
                    onClick = onTogglePreviewTracking,
                    modifier = Modifier
                        .size(40.dp)
                        .background(
                            if (isPreviewTracking) Color(0xFF10B981) else Color(0xFF1E293B),
                            CircleShape
                        )
                        .clip(CircleShape)
                        .testTag("nav_preview_track_btn")
                ) {
                    Icon(
                        imageVector = if (isPreviewTracking) Icons.Default.Stop else Icons.Default.Timeline,
                        contentDescription = "تتبع مسار الرحلة قبل التحرك",
                        tint = if (isPreviewTracking) Color.Black else Color(0xFF00E5FF),
                        modifier = Modifier.size(19.dp)
                    )
                }

                IconButton(
                    onClick = onSaveRouteOffline,
                    modifier = Modifier
                        .size(40.dp)
                        .background(Color(0xFF1E293B), CircleShape)
                        .clip(CircleShape)
                        .testTag("nav_save_offline_route_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.BookmarkAdd,
                        contentDescription = "حفظ خط السير للعمل بدون إنترنت",
                        tint = Color(0xFF34D399),
                        modifier = Modifier.size(19.dp)
                    )
                }

                IconButton(
                    onClick = onShareRoute,
                    modifier = Modifier
                        .size(40.dp)
                        .background(Color(0xFF1E293B), CircleShape)
                        .clip(CircleShape)
                        .testTag("nav_share_route_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "مشاركة خط السير",
                        tint = Color(0xFF38BDF8),
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            // صف الطرق البديلة (الأسهل، الأقصر، الأبسط)
            if (alternatives.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(alternatives, key = { idx, item -> "${item.id}_$idx" }) { idx, alt ->
                        val active = idx == selectedAltIndex
                        val distLabel = HaversinePrecisionNavigator.formatDistanceArabic(alt.result.totalDistanceMeters)
                        val durLabel = HaversinePrecisionNavigator.formatDurationArabic(alt.result.estimatedDurationSeconds)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) Color(0xFF0E455B) else Color(0xFF162032),
                            border = BorderStroke(
                                1.2.dp,
                                if (active) Color(0xFF00E5FF) else Color(0xFF334155)
                            ),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectAlternative(idx) }
                                .testTag("nav_alt_route_$idx")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "${alt.preference.emoji} ${alt.labelAr}",
                                    color = if (active) Color(0xFF00E5FF) else Color.White,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "$distLabel • $durLabel",
                                    color = if (active) Color(0xFFE0F2FE) else Color(0xFF94A3B8),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Medium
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
internal fun PreDepartureRouteTrackerBar(
    fraction: Float,
    isPlaying: Boolean,
    speedMultiplier: Int,
    sample: RoutePreviewSample,
    corridorPois: List<CorridorPoi>,
    onFractionChange: (Float) -> Unit,
    onTogglePlay: () -> Unit,
    onToggleSpeed: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val upcomingPoi = corridorPois.firstOrNull { it.alongMeters >= sample.alongMeters - 80.0 }
        ?: corridorPois.lastOrNull()
    val traveledLabel = HaversinePrecisionNavigator.formatDistanceArabic(sample.alongMeters)
    val remainingM = (sample.totalMeters - sample.alongMeters).coerceAtLeast(0.0)
    val remainingLabel = HaversinePrecisionNavigator.formatDistanceArabic(remainingM)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF0F172A).copy(alpha = 0.96f),
        border = BorderStroke(1.5.dp, Color(0xFF10B981)),
        shadowElevation = 12.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = onTogglePlay,
                        modifier = Modifier
                            .size(48.dp)
                            .background(Color(0xFF10B981), CircleShape)
                            .clip(CircleShape)
                            .testTag("nav_tracker_play_pause")
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "إيقاف التتبع" else "تشغيل تتبع المسار",
                            tint = Color.Black
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "معاينة وتتبّع خط السير (${(fraction * 100).roundToInt()}%)",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "مقطوع: $traveledLabel • متبقٍ: $remainingLabel",
                            color = Color(0xFF38BDF8),
                            fontSize = 10.5.sp
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF1E293B),
                        border = BorderStroke(1.dp, Color(0xFF38BDF8)),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 36.dp)
                            .clickable(onClick = onToggleSpeed)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                            Text("${speedMultiplier}x", color = Color(0xFF00E5FF), fontSize = 11.sp, fontWeight = FontWeight.Black)
                        }
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "إغلاق المعاينة", tint = Color(0xFF94A3B8))
                    }
                }
            }

            Slider(
                value = fraction.coerceIn(0f, 1f),
                onValueChange = onFractionChange,
                colors = SliderDefaults.colors(
                    thumbColor = Color(0xFF10B981),
                    activeTrackColor = Color(0xFF00E5FF),
                    inactiveTrackColor = Color(0xFF334155)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("nav_tracker_slider")
            )

            if (upcomingPoi != null) {
                val deltaM = (upcomingPoi.alongMeters - sample.alongMeters).coerceAtLeast(0.0)
                val distStr = HaversinePrecisionNavigator.formatDistanceArabic(deltaM)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF162032),
                    border = BorderStroke(1.dp, Color(0xFF1E3A5F)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(upcomingPoi.emoji, fontSize = 14.sp)
                        Text(
                            text = "المعلم القادم: ${upcomingPoi.name} • بعد $distStr",
                            color = Color(0xFFA7F3D0),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RouteShareChooserDialog(
    context: Context,
    shareText: String,
    destinationTitle: String,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0F172A),
        titleContentColor = Color.White,
        textContentColor = Color(0xFFCBD5E1),
        title = {
            Text(
                text = "مشاركة خط السير إلى $destinationTitle",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "اختر وسيلة الإرسال لصديقك مع المسافة والوقت وأبرز المعالم:",
                    fontSize = 12.5.sp,
                    color = Color(0xFF94A3B8)
                )
                Button(
                    onClick = {
                        onDismiss()
                        SavedRoutesManager.shareViaWhatsApp(context, shareText)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("share_route_whatsapp")
                ) {
                    Icon(Icons.Default.Chat, contentDescription = null, tint = Color.White)
                    Spacer(Modifier.width(8.dp))
                    Text("إرسال عبر واتساب", color = Color.White, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = {
                        onDismiss()
                        SavedRoutesManager.shareViaTelegram(context, shareText)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("share_route_telegram")
                ) {
                    Icon(Icons.Default.Send, contentDescription = null, tint = Color.White)
                    Spacer(Modifier.width(8.dp))
                    Text("إرسال عبر تليجرام", color = Color.White, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = {
                        onDismiss()
                        SavedRoutesManager.shareViaSystemChooser(context, shareText)
                    },
                    border = BorderStroke(1.dp, Color(0xFF38BDF8)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("share_route_system")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, tint = Color(0xFF38BDF8))
                    Spacer(Modifier.width(8.dp))
                    Text("مشاركة عبر تطبيقات أخرى", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                    cm?.setPrimaryClip(android.content.ClipData.newPlainText("route", shareText))
                    Toast.makeText(context, "تم نسخ تفاصيل المسار", Toast.LENGTH_SHORT).show()
                    onDismiss()
                },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("نسخ النص", color = Color(0xFF10B981))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("إغلاق", color = Color(0xFF94A3B8))
            }
        }
    )
}
