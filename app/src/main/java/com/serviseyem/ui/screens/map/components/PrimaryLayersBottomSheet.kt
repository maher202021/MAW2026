@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.serviseyem.ui.screens.map.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class MapLayerOption(
    val key: String,
    val title: String,
    val subtitle: String,
    val badge: String,
    val accentColor: Color,
    val icon: ImageVector,
    val isRecommendedFree: Boolean
)

/**
 * 🗂️ PrimaryLayersBottomSheet
 * نافذة موحدة لاختيار طبقات الخريطة:
 * - تضم النمطين العالميين المجانيين والمرخصين 100% (Tactical Light & Esri Clarity + Esri Streets)
 * - تحافظ على جميع الطبقات الموجودة مسبقاً (Google Hybrid / Google Streets / Esri Imagery / OSM AR / Navigation)
 * - تضم مفاتيح إظهار المعالم اليمنية، الرادار الذكي، والخريطة الحرارية.
 */
@Composable
fun PrimaryLayersBottomSheet(
    currentLayer: String,
    isRadarMode: Boolean,
    isHeatmapActive: Boolean,
    showPoisLayer: Boolean,
    onSelectLayer: (String) -> Unit,
    onToggleRadar: (Boolean) -> Unit,
    onToggleHeatmap: (Boolean) -> Unit,
    onTogglePois: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val recommendedLayers = listOf(
        MapLayerOption(
            key = "esri_clarity",
            title = "الأقمار الصناعية فائقة الدقة (Esri Clarity)",
            subtitle = "صور فضائية نقية للمدن والطرق اليمنية مع مسميات الشوارع",
            badge = "مرخص • افتراضي",
            accentColor = Color(0xFF059669),
            icon = Icons.Default.SatelliteAlt,
            isRecommendedFree = true
        ),
        MapLayerOption(
            key = "tactical_light",
            title = "شوارع الملاحة الفاتحة (Tactical Light)",
            subtitle = "نمط واضح ومريح للعين، مفتوح المصدر بدون مفاتيح",
            badge = "مجاني • شوارع",
            accentColor = Color(0xFF0284C7),
            icon = Icons.Default.Map,
            isRecommendedFree = true
        ),
        MapLayerOption(
            key = "esri_streets",
            title = "خريطة طرق Esri العالمية",
            subtitle = "تفاصيل دقيقة للطرق السريعة والأحياء والخدمات",
            badge = "مجاني • عالمي",
            accentColor = Color(0xFF7C3AED),
            icon = Icons.Default.Directions,
            isRecommendedFree = true
        )
    )

    val classicLayers = listOf(
        MapLayerOption(
            key = "google_hybrid",
            title = "قمر صناعي هجين (Google Hybrid)",
            subtitle = "صور جوية مدمجة بالأسماء العربية للشوارع",
            badge = "كلاسيكي",
            accentColor = Color(0xFF10B981),
            icon = Icons.Default.Public,
            isRecommendedFree = false
        ),
        MapLayerOption(
            key = "google_streets",
            title = "شوارع جوجل بالعربية",
            subtitle = "خريطة شوارع تفصيلية باللغة العربية",
            badge = "كلاسيكي",
            accentColor = Color(0xFF3B82F6),
            icon = Icons.Default.AddRoad,
            isRecommendedFree = false
        ),
        MapLayerOption(
            key = "imagery",
            title = "صور فضائية نقية (Esri Imagery)",
            subtitle = "عرض جوي بدون طبقات كتابة إضافية",
            badge = "كلاسيكي",
            accentColor = Color(0xFF0EA5E9),
            icon = Icons.Default.Terrain,
            isRecommendedFree = false
        ),
        MapLayerOption(
            key = "osm_ar",
            title = "خريطة OSM البديلة",
            subtitle = "خادم OpenStreetMap البديل للتصفح الاحتياطي",
            badge = "كلاسيكي",
            accentColor = Color(0xFFF59E0B),
            icon = Icons.Default.Layers,
            isRecommendedFree = false
        ),
        MapLayerOption(
            key = "navigation",
            title = "طبقة الملاحة والقيادة",
            subtitle = "تخطيط واضح لتوجيه السائق والطرق الرئيسية",
            badge = "ملاحة",
            accentColor = Color(0xFF14B8A6),
            icon = Icons.Default.Navigation,
            isRecommendedFree = false
        )
    )

    val normalizedActive = when (currentLayer) {
        "google_satellite", "hybrid" -> "google_hybrid"
        "streets" -> "google_streets"
        "osm" -> "tactical_light"
        else -> currentLayer
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0F172A),
        dragHandle = { BottomSheetDefaults.DragHandle(color = Color.White.copy(alpha = 0.35f)) },
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "طبقات وأنماط الخريطة",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "خرائط قانونية مجانية 100% + جميع الطبقات المتوفرة",
                        color = Color(0xFF94A3B8),
                        fontSize = 12.sp
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("layers_sheet_close_button")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "إغلاق نافذة الطبقات", tint = Color.White)
                }
            }

            Text(
                text = "الأنماط العالمية الموصى بها (سريعة ومجانية للأبد)",
                color = Color(0xFF38BDF8),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )

            recommendedLayers.forEach { layer ->
                LayerOptionRow(
                    option = layer,
                    isSelected = normalizedActive == layer.key && !isRadarMode,
                    onClick = {
                        if (isRadarMode) onToggleRadar(false)
                        onSelectLayer(layer.key)
                        onDismiss()
                    }
                )
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.1f), modifier = Modifier.padding(vertical = 4.dp))

            Text(
                text = "الطبقات الكلاسيكية المتوفرة",
                color = Color(0xFF94A3B8),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )

            classicLayers.forEach { layer ->
                LayerOptionRow(
                    option = layer,
                    isSelected = normalizedActive == layer.key && !isRadarMode,
                    onClick = {
                        if (isRadarMode) onToggleRadar(false)
                        onSelectLayer(layer.key)
                        onDismiss()
                    }
                )
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.1f), modifier = Modifier.padding(vertical = 4.dp))

            Text(
                text = "أدوات العرض والتحليل",
                color = Color(0xFF94A3B8),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )

            LayerToggleRow(
                icon = Icons.Default.Place,
                title = "إظهار المعالم اليمنية (مساجد، مدارس، مستشفيات، جولات)",
                subtitle = "عرض تلقائي داخل نطاق الكاميرا بدون إنترنت",
                checked = showPoisLayer,
                accent = Color(0xFF0EA5E9),
                testTag = "toggle_pois_switch",
                onCheckedChange = onTogglePois
            )

            LayerToggleRow(
                icon = Icons.Default.Explore,
                title = "وضع الرادار التفاعلي",
                subtitle = "رصد أقرب مقدمي الخدمات والمتاجر على شبكة رادار",
                checked = isRadarMode,
                accent = Color(0xFF10B981),
                testTag = "toggle_radar_switch",
                onCheckedChange = onToggleRadar
            )

            LayerToggleRow(
                icon = Icons.Default.Whatshot,
                title = "الخريطة الحرارية للكثافة",
                subtitle = "إبراز مناطق تركز الخدمات والطلب العالي",
                checked = isHeatmapActive,
                accent = Color(0xFFF59E0B),
                testTag = "toggle_heatmap_switch",
                onCheckedChange = onToggleHeatmap
            )
        }
    }
}

@Composable
private fun LayerOptionRow(
    option: MapLayerOption,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) option.accentColor.copy(alpha = 0.18f) else Color(0xFF1E293B).copy(alpha = 0.72f),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) option.accentColor else Color.White.copy(alpha = 0.08f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("layer_option_${option.key}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(option.accentColor.copy(alpha = 0.2f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = option.icon,
                    contentDescription = option.title,
                    tint = option.accentColor,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = option.title,
                        color = Color.White,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = option.accentColor.copy(alpha = 0.22f)
                    ) {
                        Text(
                            text = option.badge,
                            color = option.accentColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = option.subtitle,
                    color = Color(0xFF94A3B8),
                    fontSize = 11.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isSelected) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "محدد",
                    tint = option.accentColor,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun LayerToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    accent: Color,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF1E293B).copy(alpha = 0.6f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable { onCheckedChange(!checked) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(imageVector = icon, contentDescription = title, tint = accent, modifier = Modifier.size(22.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(text = subtitle, color = Color(0xFF94A3B8), fontSize = 11.sp)
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.testTag(testTag),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = accent
                )
            )
        }
    }
}
