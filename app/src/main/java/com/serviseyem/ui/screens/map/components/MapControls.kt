package com.serviseyem.ui.screens.map.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serviseyem.ui.screens.map.MapMode
import com.serviseyem.utils.VisualThemePalette

/**
 * 🎮 MapControls
 * شريط عائم مضغوط وأنيق بـ 5 أزرار فقط:
 * 1) تحديد موقعي
 * 2) قائمة طبقات الخريطة
 * 3) تكبير (+)
 * 4) تصغير (-)
 * 5) قائمة منسدلة (DropdownMenu) تجمع الأوضاع والأدوات المتناسقة (الملاحة، 3D، الرادار، الحرارية، أوفلاين، الواقع المعزز، Aleph)
 */
@Composable
fun MapControls(
    isRadarMode: Boolean,
    onToggleRadarMode: () -> Unit,
    isHeatmapActive: Boolean,
    onToggleHeatmap: () -> Unit,
    currentLayer: String = "esri_clarity",
    onSwitchLayer: (String) -> Unit,
    onOpenLayersSheet: (() -> Unit)? = null,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onRecenterLocation: () -> Unit,
    onDownloadValhallaClick: () -> Unit = {},
    isGpsActive: Boolean,
    currentMode: MapMode,
    onModeChange: (MapMode) -> Unit,
    tiltAngle: Float,
    onToggleTilt: () -> Unit,
    onOpenAleph: () -> Unit,
    showPoisLayer: Boolean = true,
    onTogglePoisLayer: (() -> Unit)? = null,
    themeColors: VisualThemePalette,
    modifier: Modifier = Modifier
) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    var isToolsMenuExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = Color(0xFF0F172A).copy(alpha = 0.92f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
        shadowElevation = 12.dp,
        modifier = modifier
            .width(54.dp)
            .padding(vertical = 8.dp)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. تحديد موقعي
            IconButton(
                onClick = {
                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                    onRecenterLocation()
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("map_recenter_button")
            ) {
                Icon(
                    imageVector = Icons.Default.MyLocation,
                    contentDescription = "تحديد موقعي",
                    tint = if (isGpsActive) Color(0xFF10B981) else Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(21.dp)
                )
            }

            // 2. طبقات الخريطة (الأقمار الصناعية / الشوارع / إلخ)
            IconButton(
                onClick = {
                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                    if (onOpenLayersSheet != null) {
                        onOpenLayersSheet()
                    } else {
                        val nextLayer = when (currentLayer) {
                            "esri_clarity" -> "tactical_light"
                            "tactical_light" -> "esri_streets"
                            "esri_streets" -> "google_hybrid"
                            "google_hybrid", "google_satellite" -> "google_streets"
                            else -> "esri_clarity"
                        }
                        onSwitchLayer(nextLayer)
                    }
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("map_layers_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Layers,
                    contentDescription = "طبقات الخريطة",
                    tint = Color(0xFF38BDF8),
                    modifier = Modifier.size(22.dp)
                )
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.14f), modifier = Modifier.width(30.dp))

            // 3. تكبير
            IconButton(
                onClick = {
                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                    onZoomIn()
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("map_zoom_in_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = "تكبير الخريطة", tint = Color.White)
            }

            // 4. تصغير
            IconButton(
                onClick = {
                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                    onZoomOut()
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("map_zoom_out_button")
            ) {
                Icon(Icons.Default.Remove, contentDescription = "تصغير الخريطة", tint = Color.White)
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.14f), modifier = Modifier.width(30.dp))

            // 5. قائمة منسدلة موحدة للأوضاع والأدوات
            Box {
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                        isToolsMenuExpanded = true
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("map_tools_dropdown_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = "قائمة الأوضاع والأدوات",
                        tint = if (isToolsMenuExpanded || isRadarMode || currentMode == MapMode.NAVIGATION) {
                            Color(0xFF10B981)
                        } else {
                            Color.White
                        },
                        modifier = Modifier.size(22.dp)
                    )
                }

                DropdownMenu(
                    expanded = isToolsMenuExpanded,
                    onDismissRequest = { isToolsMenuExpanded = false },
                    modifier = Modifier
                        .background(Color(0xFF0F172A))
                        .widthIn(min = 230.dp)
                ) {
                    Text(
                        text = "الأوضاع الذكية",
                        color = Color(0xFF38BDF8),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )

                    MapMode.values().forEach { mode ->
                        val isSelected = currentMode == mode
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "${mode.icon} ${mode.label}",
                                    color = if (isSelected) Color(0xFF10B981) else Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            trailingIcon = {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "نشط",
                                        tint = Color(0xFF10B981),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            },
                            onClick = {
                                isToolsMenuExpanded = false
                                if (mode == MapMode.ALEPH_AI) {
                                    onOpenAleph()
                                } else {
                                    onModeChange(mode)
                                }
                            }
                        )
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

                    Text(
                        text = "الأدوات والطبقات المساعدة",
                        color = Color(0xFF94A3B8),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )

                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.ViewInAr,
                                contentDescription = null,
                                tint = if (tiltAngle > 0f) Color(0xFF10B981) else Color.White
                            )
                        },
                        text = {
                            Text(
                                text = if (tiltAngle > 0f) "إلغاء الإمالة ثلاثية الأبعاد (2D)" else "تفعيل المنظور ثلاثي الأبعاد (3D)",
                                color = Color.White,
                                fontSize = 13.sp
                            )
                        },
                        onClick = {
                            isToolsMenuExpanded = false
                            onToggleTilt()
                        }
                    )

                    if (onTogglePoisLayer != null) {
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Place,
                                    contentDescription = null,
                                    tint = if (showPoisLayer) Color(0xFF38BDF8) else Color.Gray
                                )
                            },
                            text = {
                                Text(
                                    text = if (showPoisLayer) "إخفاء المعالم والشوارع" else "إظهار المعالم اليمنية",
                                    color = Color.White,
                                    fontSize = 13.sp
                                )
                            },
                            onClick = {
                                isToolsMenuExpanded = false
                                onTogglePoisLayer()
                            }
                        )
                    }

                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Explore,
                                contentDescription = null,
                                tint = if (isRadarMode) Color(0xFF10B981) else Color.White
                            )
                        },
                        text = {
                            Text(
                                text = if (isRadarMode) "العودة من الرادار للخريطة" else "فتح وضع الرادار الذكي",
                                color = Color.White,
                                fontSize = 13.sp
                            )
                        },
                        onClick = {
                            isToolsMenuExpanded = false
                            onToggleRadarMode()
                        }
                    )

                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Whatshot,
                                contentDescription = null,
                                tint = if (isHeatmapActive) Color(0xFFF59E0B) else Color.White
                            )
                        },
                        text = {
                            Text(
                                text = if (isHeatmapActive) "إيقاف الخريطة الحرارية" else "تفعيل الخريطة الحرارية",
                                color = Color.White,
                                fontSize = 13.sp
                            )
                        },
                        onClick = {
                            isToolsMenuExpanded = false
                            onToggleHeatmap()
                        }
                    )

                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = null,
                                tint = Color(0xFF10B981)
                            )
                        },
                        text = {
                            Text(
                                text = "تنزيل خرائط الملاحة أوفلاين",
                                color = Color(0xFF10B981),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        onClick = {
                            isToolsMenuExpanded = false
                            onDownloadValhallaClick()
                        }
                    )
                }
            }
        }
    }
}
