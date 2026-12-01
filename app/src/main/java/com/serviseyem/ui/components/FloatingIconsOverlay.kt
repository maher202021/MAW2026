package com.serviseyem.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serviseyem.data.AdminSettingsEntity
import com.serviseyem.utils.VisualThemePalette

/**
 * 🌟 Circular Elegant Floating Action Buttons (FABs)
 * - أزرار دائرية فاخرة بالكامل دون أي شكل مستطيل يعيق رؤية العناوين أو الأقسام.
 * - «المساعد الذكي» في جهة البداية (BottomStart) بشكل دائري متوهج أزرق/سماوي أنيق.
 * - «اطلب خدمتك» في جهة النهاية (BottomEnd) بشكل دائري متوهج وردي/ذهبي أنيق.
 */
@Composable
fun BoxScope.FloatingIconsOverlay(
    settings: AdminSettingsEntity,
    themeColors: VisualThemePalette,
    isClientUser: Boolean = true,
    onAssistantClick: () -> Unit,
    onRequestServiceClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current

    val infiniteTransition = rememberInfiniteTransition(label = "floating_anim")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val showLabels = maxWidth >= 360.dp

        // 1. «المساعد الذكي» - جوهرة دائرية 3D في الزاوية اليسرى
        if (!settings.assistantHidden) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 14.dp, bottom = 12.dp)
            ) {
                com.serviseyem.ui.theme.GemSurface3D(
                    size = 52.dp,
                    shapeRadius = 26.dp,
                    themeColors = themeColors,
                    overridePrimary = Color(0xFF0284C7),
                    overrideLight = Color(0xFF38BDF8),
                    overrideDark = Color(0xFF0369A1),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onAssistantClick()
                    },
                    modifier = Modifier
                        .scale(pulseScale)
                        .testTag("fab_smart_assistant")
                ) {
                    Text("🤖", fontSize = 23.sp)
                }
                if (showLabels) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Surface(
                        shape = CircleShape,
                        color = themeColors.surface.copy(alpha = 0.94f),
                        border = BorderStroke(1.dp, Color(0xFF0284C7).copy(alpha = 0.45f)),
                        shadowElevation = 3.dp
                    ) {
                        Text(
                            text = "المساعد الذكي",
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (themeColors.isDark) Color(0xFFBAE6FD) else Color(0xFF0369A1),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }

        // 2. «اطلب خدمتك» - جوهرة دائرية 3D في الزاوية اليمنى
        if (!settings.footerMessage.contains("hide_urgent_fab")) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 14.dp, bottom = 12.dp)
            ) {
                com.serviseyem.ui.theme.GemSurface3D(
                    size = 52.dp,
                    shapeRadius = 26.dp,
                    themeColors = themeColors,
                    overridePrimary = Color(0xFFE11D48),
                    overrideLight = Color(0xFFFB7185),
                    overrideDark = Color(0xFF9F1239),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onRequestServiceClick()
                    },
                    modifier = Modifier
                        .scale(pulseScale)
                        .testTag("fab_urgent_request")
                ) {
                    Text("⚡", fontSize = 23.sp)
                }
                if (showLabels) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Surface(
                        shape = CircleShape,
                        color = themeColors.surface.copy(alpha = 0.94f),
                        border = BorderStroke(1.dp, Color(0xFFE11D48).copy(alpha = 0.45f)),
                        shadowElevation = 3.dp
                    ) {
                        Text(
                            text = "اطلب خدمتك",
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (themeColors.isDark) Color(0xFFFFE4E6) else Color(0xFFBE123C),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}
