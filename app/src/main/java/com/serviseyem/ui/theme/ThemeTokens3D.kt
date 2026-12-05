package com.serviseyem.ui.theme

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.serviseyem.data.AdminSettingsEntity
import com.serviseyem.ui.MainViewModel
import com.serviseyem.utils.*

/**
 * 🌈 rememberAnimatedThemePalette
 * انتقال ألوان فوري وناعم (250ms) عند التبديل بين الثيمات.
 */
@Composable
fun rememberAnimatedThemePalette(target: VisualThemePalette): VisualThemePalette {
    val animSpec = tween<Color>(durationMillis = 250)
    val animPrimary by animateColorAsState(target.primary, animSpec, label = "theme_primary")
    val animPrimaryDark by animateColorAsState(target.primaryDark, animSpec, label = "theme_primary_dark")
    val animPrimaryLight by animateColorAsState(target.primaryLight, animSpec, label = "theme_primary_light")
    val animAccent by animateColorAsState(target.accent, animSpec, label = "theme_accent")
    val animBg by animateColorAsState(target.background, animSpec, label = "theme_bg")
    val animSurface by animateColorAsState(target.surface, animSpec, label = "theme_surface")
    val animSurfaceHighlight by animateColorAsState(target.surfaceHighlight, animSpec, label = "theme_surface_hi")
    val animText by animateColorAsState(target.textPrimary, animSpec, label = "theme_text")
    val animMuted by animateColorAsState(target.textSecondary, animSpec, label = "theme_muted")
    val animBorder by animateColorAsState(target.border, animSpec, label = "theme_border")
    val animTint by animateColorAsState(target.tint, animSpec, label = "theme_tint")
    val animTabBg by animateColorAsState(target.tabBg, animSpec, label = "theme_tab_bg")
    val animTabItem by animateColorAsState(target.tabItem, animSpec, label = "theme_tab_item")
    val animOrdersBg by animateColorAsState(target.ordersBg, animSpec, label = "theme_orders_bg")
    val animOrdersBorder by animateColorAsState(target.ordersBorder, animSpec, label = "theme_orders_border")
    val animOrdersText by animateColorAsState(target.ordersText, animSpec, label = "theme_orders_text")
    val animBannerStart by animateColorAsState(target.bannerStart, animSpec, label = "theme_banner_start")
    val animBannerEnd by animateColorAsState(target.bannerEnd, animSpec, label = "theme_banner_end")
    val animBannerText by animateColorAsState(target.bannerText, animSpec, label = "theme_banner_text")
    val animBannerArtTint by animateColorAsState(target.bannerArtTint, animSpec, label = "theme_banner_art")
    val animChip1Bg by animateColorAsState(target.chip1Bg, animSpec, label = "theme_chip1_bg")
    val animChip1Fg by animateColorAsState(target.chip1Fg, animSpec, label = "theme_chip1_fg")
    val animChip1Border by animateColorAsState(target.chip1Border, animSpec, label = "theme_chip1_border")
    val animChip2Bg by animateColorAsState(target.chip2Bg, animSpec, label = "theme_chip2_bg")
    val animChip2Fg by animateColorAsState(target.chip2Fg, animSpec, label = "theme_chip2_fg")
    val animChip2Border by animateColorAsState(target.chip2Border, animSpec, label = "theme_chip2_border")
    val animChip3Bg by animateColorAsState(target.chip3Bg, animSpec, label = "theme_chip3_bg")
    val animChip3Fg by animateColorAsState(target.chip3Fg, animSpec, label = "theme_chip3_fg")
    val animChip3Border by animateColorAsState(target.chip3Border, animSpec, label = "theme_chip3_border")
    val animDockActive by animateColorAsState(target.dockActive, animSpec, label = "theme_dock_active")
    val animHeroOrbBg by animateColorAsState(target.heroOrbBg, animSpec, label = "theme_hero_orb_bg")
    val animHeroOrbDark by animateColorAsState(target.heroOrbDark, animSpec, label = "theme_hero_orb_dark")
    val animHeroOrbContent by animateColorAsState(target.heroOrbContent, animSpec, label = "theme_hero_orb_content")
    val animHeroOrbGlow by animateColorAsState(target.heroOrbGlow, animSpec, label = "theme_hero_orb_glow")
    val animTopOrbBg by animateColorAsState(target.topOrbBg, animSpec, label = "theme_top_orb_bg")
    val animTopOrbIcon by animateColorAsState(target.topOrbIconColor, animSpec, label = "theme_top_orb_icon")
    return target.copy(
        primary = animPrimary,
        primaryDark = animPrimaryDark,
        primaryLight = animPrimaryLight,
        accent = animAccent,
        background = animBg,
        surface = animSurface,
        surfaceHighlight = animSurfaceHighlight,
        textPrimary = animText,
        textSecondary = animMuted,
        border = animBorder,
        tint = animTint,
        tabBg = animTabBg,
        tabItem = animTabItem,
        ordersBg = animOrdersBg,
        ordersBorder = animOrdersBorder,
        ordersText = animOrdersText,
        bannerStart = animBannerStart,
        bannerEnd = animBannerEnd,
        bannerText = animBannerText,
        bannerArtTint = animBannerArtTint,
        chip1Bg = animChip1Bg,
        chip1Fg = animChip1Fg,
        chip1Border = animChip1Border,
        chip2Bg = animChip2Bg,
        chip2Fg = animChip2Fg,
        chip2Border = animChip2Border,
        chip3Bg = animChip3Bg,
        chip3Fg = animChip3Fg,
        chip3Border = animChip3Border,
        dockActive = animDockActive,
        heroOrbBg = animHeroOrbBg,
        heroOrbDark = animHeroOrbDark,
        heroOrbContent = animHeroOrbContent,
        heroOrbGlow = animHeroOrbGlow,
        topOrbBg = animTopOrbBg,
        topOrbIconColor = animTopOrbIcon
    )
}

/**
 * 💎 GemSurface3D
 * نظام الأيقونات 3D الفاخر المعتمد في كل الثيمات:
 * - سطح gradientPrimary
 * - لمعان أبيض قطري أعلى-يمين (radial ellipse)
 * - إطار داخلي rgba(255,255,255,.3)
 * - ظل خارجي ناعم بلون primary
 */
@Composable
fun GemSurface3D(
    modifier: Modifier = Modifier,
    themeColors: VisualThemePalette,
    size: Dp = 48.dp,
    shapeRadius: Dp = 14.dp,
    overridePrimary: Color? = null,
    overrideLight: Color? = null,
    overrideDark: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val prim = overridePrimary ?: themeColors.primary
    val primLight = overrideLight ?: themeColors.primaryLight
    val primDark = overrideDark ?: themeColors.primaryDark

    val gradient = remember(primLight, prim, primDark) {
        Brush.linearGradient(
            0.0f to primLight,
            0.45f to prim,
            1.0f to primDark,
            start = Offset(0f, 0f),
            end = Offset.Infinite
        )
    }

    val shape = RoundedCornerShape(shapeRadius)
    var boxModifier = modifier
        .size(size)
        .shadow(
            elevation = 8.dp,
            shape = shape,
            ambientColor = prim.copy(alpha = 0.35f),
            spotColor = prim.copy(alpha = 0.45f)
        )
        .clip(shape)
        .background(gradient)
        .border(1.dp, Color.White.copy(alpha = 0.35f), shape)
        .drawBehind {
            // White diagonal radial highlight at top-right
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.55f), Color.Transparent),
                    center = Offset(this.size.width * 0.82f, this.size.height * 0.18f),
                    radius = this.size.width * 0.46f
                ),
                topLeft = Offset(this.size.width * 0.40f, -this.size.height * 0.10f),
                size = Size(this.size.width * 0.70f, this.size.height * 0.55f)
            )
            // Subtle dark bottom inner shadow
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.28f)),
                    startY = this.size.height * 0.65f,
                    endY = this.size.height
                )
            )
        }

    if (onClick != null) {
        boxModifier = boxModifier.clickable { onClick() }
    }

    Box(
        modifier = boxModifier,
        contentAlignment = Alignment.Center,
        content = content
    )
}

/**
 * ⚪ OrbSurface3D
 * كبسولة/دائرة متباينة:
 * - في الثيمات الفاتحة: أبيض -> tint
 * - في الثيمات الداكنة: #242833 -> surface
 */
@Composable
fun OrbSurface3D(
    modifier: Modifier = Modifier,
    themeColors: VisualThemePalette,
    size: Dp = 44.dp,
    shapeRadius: Dp = 12.dp,
    overrideStart: Color? = null,
    overrideEnd: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val orbGradient = remember(
        themeColors.isDark,
        themeColors.surfaceHighlight,
        themeColors.tint,
        themeColors.surface,
        overrideStart,
        overrideEnd
    ) {
        if (overrideStart != null && overrideEnd != null) {
            Brush.verticalGradient(listOf(overrideStart, overrideEnd))
        } else if (themeColors.isDark) {
            Brush.verticalGradient(listOf(themeColors.surfaceHighlight, themeColors.surface))
        } else {
            Brush.verticalGradient(listOf(themeColors.surfaceHighlight, themeColors.surface))
        }
    }

    val rimColor = if (overrideStart != null) {
        themeColors.bevelHighlight
    } else if (themeColors.isDark) {
        themeColors.primary.copy(alpha = 0.28f)
    } else {
        themeColors.border
    }

    val shape = RoundedCornerShape(shapeRadius)
    var boxModifier = modifier
        .size(size)
        .shadow(
            elevation = if (themeColors.isDark) 6.dp else 5.dp,
            shape = shape,
            ambientColor = themeColors.bevelShadow,
            spotColor = themeColors.primary.copy(alpha = 0.26f)
        )
        .clip(shape)
        .background(orbGradient)
        .border(1.dp, rimColor, shape)
        .drawBehind {
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(themeColors.bevelHighlight.copy(alpha = if (themeColors.isDark) 0.26f else 0.78f), Color.Transparent),
                    center = Offset(this.size.width * 0.3f, this.size.height * 0.18f),
                    radius = this.size.width * 0.55f
                ),
                topLeft = Offset(0f, -this.size.height * 0.08f),
                size = Size(this.size.width * 0.8f, this.size.height * 0.48f)
            )
            // Subtle bottom bevel depth
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = if (themeColors.isDark) 0.22f else 0.07f)),
                    startY = this.size.height * 0.65f,
                    endY = this.size.height
                )
            )
        }

    if (onClick != null) {
        boxModifier = boxModifier.clickable { onClick() }
    }

    Box(
        modifier = boxModifier,
        contentAlignment = Alignment.Center,
        content = content
    )
}

/**
 * 🏷️ CategoryTileGem3D
 * بطاقة قسم 3D Gem بمتغير لوني متناغم داخل عائلة الثيم
 */
@Composable
fun CategoryTileGem3D(
    title: String,
    icon: ImageVector,
    themeColors: VisualThemePalette,
    variantIndex: Int = 0,
    onClick: () -> Unit
) {
    // Variations within the theme family
    val tintShift = when (variantIndex % 6) {
        0 -> themeColors.primary
        1 -> themeColors.primaryDark
        2 -> themeColors.accent
        3 -> themeColors.primaryLight
        4 -> Color(0xFF0D9488) // Emerald touch
        else -> Color(0xFF6366F1) // Indigo touch
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .width(68.dp)
            .clickable { onClick() }
    ) {
        GemSurface3D(
            size = 52.dp,
            shapeRadius = 16.dp,
            themeColors = themeColors,
            overridePrimary = tintShift,
            overrideLight = tintShift.copy(alpha = 0.85f),
            overrideDark = tintShift
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = themeColors.onPrimary,
                modifier = Modifier.size(24.dp)
            )
        }
        Text(
            text = title,
            fontSize = 11.5.sp,
            color = themeColors.textPrimary,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

/**
 * 📱 MockupThemePreviewCard
 * مصغّر حي لواجهة التطبيق يعرض ترويسة، بطاقة، أزرار، والشريط السفلي بالثيم المختار
 */
@Composable
fun MockupThemePreviewCard(
    themeSpec: AppThemeSpec,
    isActive: Boolean,
    isPrevious: Boolean,
    onSelectPreview: () -> Unit,
    onPublishDefault: () -> Unit
) {
    val tempSettings = remember(themeSpec.id) {
        AdminSettingsEntity(activeThemeId = themeSpec.id)
    }
    val samplePalette = remember(themeSpec.id) {
        resolveThemePalette(tempSettings, themeSpec.id)
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = samplePalette.surface),
        border = BorderStroke(
            if (isActive) 2.5.dp else 1.2.dp,
            if (isActive) samplePalette.primary else samplePalette.border
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isActive) 8.dp else 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(samplePalette.background)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header Row with badges
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(samplePalette.primary)
                    )
                    Text(
                        text = themeSpec.name,
                        color = samplePalette.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "(${themeSpec.id})",
                        color = samplePalette.textSecondary,
                        fontSize = 10.sp
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (isActive) {
                        Surface(
                            color = samplePalette.primary,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                "النشط حالياً ✨",
                                color = samplePalette.onPrimary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (isPrevious) {
                        Surface(
                            color = Color(0xFF64748B),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                "السابق ↩️",
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            // Mini App Screen Mockup
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(102.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(samplePalette.background)
                    .border(1.dp, samplePalette.border, RoundedCornerShape(12.dp))
                    .padding(8.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Mini Top Bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(samplePalette.topOrbBg))
                            Box(modifier = Modifier.width(36.dp).height(6.dp).clip(RoundedCornerShape(3.dp)).background(samplePalette.textPrimary))
                        }
                        Box(modifier = Modifier.width(34.dp).height(11.dp).clip(RoundedCornerShape(4.dp)).background(samplePalette.ordersBg))
                    }

                    // Mini Hero Banner
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(20.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Brush.horizontalGradient(listOf(samplePalette.bannerStart, samplePalette.bannerEnd)))
                            .padding(horizontal = 6.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Box(modifier = Modifier.width(56.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(samplePalette.bannerText.copy(alpha = 0.85f)))
                    }

                    // Mini Card
                    Surface(
                        color = samplePalette.surface,
                        shape = RoundedCornerShape(8.dp),
                        border = samplePalette.borderCard,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(samplePalette.gradientPrimary)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Box(modifier = Modifier.width(54.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(samplePalette.textPrimary))
                                    Box(modifier = Modifier.width(34.dp).height(3.dp).clip(RoundedCornerShape(2.dp)).background(samplePalette.textSecondary))
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = samplePalette.primary
                            ) {
                                Box(modifier = Modifier.size(14.dp, 10.dp))
                            }
                        }
                    }

                    // Mini Tab Bar with prominent center Gem
                    Surface(
                        color = samplePalette.tabBg,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 3.dp, horizontal = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(samplePalette.tabItem))
                            Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(samplePalette.tabItem))
                            // Center Prominent Gem
                            Box(
                                modifier = Modifier
                                    .size(15.dp)
                                    .clip(CircleShape)
                                    .background(Brush.verticalGradient(listOf(samplePalette.heroOrbBg, samplePalette.heroOrbDark)))
                            )
                            Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(samplePalette.tabItem))
                            Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(samplePalette.tabItem))
                        }
                    }
                }
            }

            // Action Buttons: Live Preview & Publish Default
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onSelectPreview,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, samplePalette.primary),
                    modifier = Modifier.weight(1f).height(38.dp)
                ) {
                    Text("👁️ معاينة حية", color = samplePalette.primary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = onPublishDefault,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = samplePalette.primary),
                    modifier = Modifier.weight(1f).height(38.dp)
                ) {
                    Text("🚀 تعيين كافتراضي", color = samplePalette.onPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/**
 * 🎨 AdminThemeManagerDialog
 * نافذة إدارة ومزامنة الثيمات المتقدمة للمدير:
 * - شبكة الثيمات الستة مع معاينة مصغرة حية
 * - زر الرجوع للثيم السابق ومزامنته
 * - زر تفعيل فرض الثيم على الجميع
 * - معاينة فورية أو نشر سحابي فوري
 */
@Composable
fun AdminThemeManagerDialog(
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val settingsState by viewModel.settings.collectAsState()
    var forceThemeState by remember { mutableStateOf(settingsState.forceAdminTheme) }
    var activeIdState by remember { mutableStateOf(settingsState.activeThemeId) }
    val previousId = settingsState.previousThemeId.ifBlank { "EMERALD_YEMEN" }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            border = BorderStroke(1.5.dp, themeColors.accent),
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.90f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "🎨 لوحة إدارة ومزامنة الثيمات",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = themeColors.textPrimary
                        )
                        Text(
                            text = "التبديل الفوري بين ${BuiltInThemeRegistry.size} ثيماً فاخراً مع المزامنة السحابية",
                            fontSize = 11.sp,
                            color = themeColors.textSecondary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = themeColors.textPrimary)
                    }
                }

                // Previous Theme Revert Banner
                Surface(
                    color = themeColors.background,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, themeColors.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("الثيم السابق المحفوظ:", fontSize = 10.sp, color = themeColors.textSecondary)
                            Text(
                                text = when {
                                    previousId.equals("EMERALD_YEMEN", ignoreCase = true) -> "زمرد اليمن الأصلي (EMERALD_YEMEN)"
                                    else -> BuiltInThemeRegistry.firstOrNull { it.id.equals(previousId, ignoreCase = true) }?.name ?: previousId
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = themeColors.accent
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = {
                                    HapticFeedbackHelper.tick(context)
                                    viewModel.setUserThemeOverride(context, "PREVIEW:$previousId")
                                    viewModel.triggerNotification("👁️ معاينة حية للثيم السابق: $previousId")
                                },
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Text("👁️", fontSize = 12.sp)
                            }
                            Button(
                                onClick = {
                                    HapticFeedbackHelper.success(context)
                                    viewModel.settingsViewModel.publishTheme(
                                        themeId = previousId,
                                        forceAllUsers = forceThemeState
                                    )
                                    activeIdState = previousId
                                    viewModel.setUserThemeOverride(context, "AUTO")
                                },
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF64748B)),
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Text("↩️ الرجوع ومزامنته", fontSize = 10.5.sp, color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Force Theme Switch
                Surface(
                    color = themeColors.background,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("فرض الثيم على جميع المستخدمين", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)
                            Text("إلغاء خيار التخصيص للمستخدمين واعتماد الثيم المختار إلزامياً", fontSize = 10.sp, color = themeColors.textSecondary)
                        }
                        Switch(
                            checked = forceThemeState,
                            onCheckedChange = {
                                forceThemeState = it
                                viewModel.settingsViewModel.publishTheme(
                                    themeId = activeIdState,
                                    forceAllUsers = it
                                )
                            }
                        )
                    }
                }

                HorizontalDivider(color = themeColors.border)

                // List of Themes
                Text("اختر ثيماً للمعاينة أو التعيين والنشر كافتراضي (${BuiltInThemeRegistry.size}):", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(BuiltInThemeRegistry, key = { it.id }) { spec ->
                        val isCurr = activeIdState.equals(spec.id, ignoreCase = true)
                        val isPrev = previousId.equals(spec.id, ignoreCase = true)
                        MockupThemePreviewCard(
                            themeSpec = spec,
                            isActive = isCurr,
                            isPrevious = isPrev,
                            onSelectPreview = {
                                HapticFeedbackHelper.tick(context)
                                viewModel.setUserThemeOverride(context, "PREVIEW:${spec.id}")
                                viewModel.triggerNotification("👁️ تم تفعيل المعاينة الحية لثيم ${spec.name}")
                            },
                            onPublishDefault = {
                                HapticFeedbackHelper.success(context)
                                viewModel.settingsViewModel.publishTheme(
                                    themeId = spec.id,
                                    forceAllUsers = forceThemeState
                                )
                                activeIdState = spec.id
                                viewModel.setUserThemeOverride(context, "AUTO")
                            }
                        )
                    }
                }

                // Bottom Close Button
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                    modifier = Modifier.fillMaxWidth().height(44.dp)
                ) {
                    Text("إغلاق لوحة الثيمات", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/**
 * 🎨 QuickThemePickerDialog
 * منتقي الثيمات الستة السريع مباشرة من الشريط العلوي مع معاينة أيقونات 3D لكل ثيم
 */
@Composable
fun QuickThemePickerDialog(
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    isAdminUser: Boolean,
    onOpenAdminThemeManager: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val settingsState by viewModel.settings.collectAsState()
    val userOverride by viewModel.userThemeOverride.collectAsState()
    val effectiveId = themeColors.activeId

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            border = BorderStroke(1.5.dp, themeColors.primary.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
                .testTag("quick_theme_picker_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        OrbSurface3D(
                            size = 40.dp,
                            shapeRadius = 12.dp,
                            themeColors = themeColors
                        ) {
                            Sculpted3DIcon(
                                kind = Icon3DKind.PALETTE,
                                themeColors = themeColors,
                                size = 24.dp
                            )
                        }
                        Column {
                            Text(
                                text = "مظهر التطبيق والثيمات 3D",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = themeColors.textPrimary
                            )
                            Text(
                                text = "اختر من بين ${BuiltInThemeRegistry.size} ثيماً فاخراً (داكنة وفاتحة) بأيقونات 3D",
                                fontSize = 11.sp,
                                color = themeColors.textSecondary
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "إغلاق",
                            tint = themeColors.textPrimary
                        )
                    }
                }

                HorizontalDivider(color = themeColors.border)

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(BuiltInThemeRegistry, key = { it.id }) { spec ->
                        val tempPalette = remember(spec.id) {
                            resolveThemePalette(AdminSettingsEntity(activeThemeId = spec.id), spec.id)
                        }
                        val isSelected = effectiveId.equals(spec.id, ignoreCase = true)

                        Surface(
                            onClick = {
                                HapticFeedbackHelper.tick(context)
                                val modeToSet = if (settingsState.forceAdminTheme) "PREVIEW:${spec.id}" else spec.id
                                viewModel.setUserThemeOverride(context, modeToSet)
                                viewModel.triggerNotification("🎨 تم تفعيل ثيم ${spec.name}")
                                onDismiss()
                            },
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) themeColors.tint else themeColors.background,
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) tempPalette.primary else themeColors.border
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .testTag("quick_theme_option_${spec.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                GemSurface3D(
                                    size = 40.dp,
                                    shapeRadius = 12.dp,
                                    themeColors = tempPalette
                                ) {
                                    Icon(
                                        imageVector = if (tempPalette.isDark) Icons.Default.DarkMode else Icons.Default.AutoAwesome,
                                        contentDescription = spec.name,
                                        tint = tempPalette.onPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = spec.name,
                                        color = themeColors.textPrimary,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (spec.mode == "dark") "وضع داكن فاخر" else "وضع فاتح مشرق",
                                        color = themeColors.textSecondary,
                                        fontSize = 11.sp
                                    )
                                }

                                if (isSelected) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = tempPalette.primary
                                    ) {
                                        Text(
                                            text = "نشط ✓",
                                            color = tempPalette.onPrimary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(tempPalette.primary)
                                            .border(1.dp, themeColors.border, CircleShape)
                                    )
                                }
                            }
                        }
                    }
                }

                if (userOverride != "AUTO") {
                    OutlinedButton(
                        onClick = {
                            HapticFeedbackHelper.tick(context)
                            viewModel.setUserThemeOverride(context, "AUTO")
                            viewModel.triggerNotification("↩️ تم الرجوع إلى ثيم المنصة التلقائي")
                            onDismiss()
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, themeColors.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                            .testTag("quick_theme_reset_auto")
                    ) {
                        Text(
                            text = "↩️ العودة للثيم التلقائي الافتراضي",
                            color = themeColors.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (isAdminUser) {
                    Button(
                        onClick = {
                            onDismiss()
                            onOpenAdminThemeManager()
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = themeColors.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                            .testTag("quick_theme_open_admin_manager")
                    ) {
                        Text(
                            text = "🚀 إدارة ونشر الثيم الافتراضي للجميع",
                            color = themeColors.onPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

