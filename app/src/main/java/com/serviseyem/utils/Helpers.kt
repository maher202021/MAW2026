package com.serviseyem.utils

import com.serviseyem.utils.*

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.unit.dp
import com.serviseyem.data.AdminSettingsEntity
import com.serviseyem.data.ProviderEntity
import com.serviseyem.data.StoreEntity
import com.serviseyem.data.PropertyEntity
import java.io.ByteArrayOutputStream

data class VisualThemePalette(
    val activeId: String,
    val primary: Color,
    val secondary: Color,
    val background: Color,
    val surface: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val gradientBrush: Brush,
    val scheme: ColorScheme,
    val border: Color = Color(0xFF374151),
    // Token-based theming engine tokens
    val primaryDark: Color = primary,
    val primaryLight: Color = primary,
    val tint: Color = background,
    val onPrimary: Color = Color.White,
    val tabBg: Color = surface,
    val tabItem: Color = textSecondary,
    val isDark: Boolean = false
) {
    val bg: Color get() = background
    val text: Color get() = textPrimary
    val muted: Color get() = textSecondary

    // Runtime derivations per specification:
    // gradientPrimary = linear-gradient(165deg, primaryLight, primary 45%, primaryDark)
    val gradientPrimary: Brush get() = Brush.linearGradient(
        0.0f to primaryLight,
        0.45f to primary,
        1.0f to primaryDark
    )
    // shadowPrimary = 0 12px 26px rgba(primary, 0.4)
    val shadowPrimary: Color get() = primary.copy(alpha = 0.40f)
    // borderCard = border 1px solid rgba(primary, 0.25) in dark mode; subtle border in light mode
    val borderCard: BorderStroke get() = if (isDark) {
        BorderStroke(1.dp, primary.copy(alpha = 0.25f))
    } else {
        BorderStroke(1.dp, border)
    }
}

data class AppThemeSpec(
    val id: String,
    val name: String,
    val primaryHex: String,
    val primaryDarkHex: String,
    val primaryLightHex: String,
    val tintHex: String,
    val bgHex: String,
    val surfaceHex: String,
    val textHex: String,
    val mutedHex: String,
    val onPrimaryHex: String,
    val mode: String // "light" or "dark"
)

val BuiltInThemeRegistry = listOf(
    AppThemeSpec("royal_blue", "الأزرق الملكي", "#3A6BFF", "#2851D8", "#5B86FF", "#EEF1F8", "#F6F7FB", "#FFFFFF", "#1D2430", "#8A93A3", "#FFFFFF", "light"),
    AppThemeSpec("gold_black", "الأسود والذهب", "#E8B84B", "#B8860B", "#F6D77E", "#2A2415", "#0D0F14", "#171A22", "#F5EFE0", "#8B8574", "#3A2700", "dark"),
    AppThemeSpec("emerald", "الزمردي", "#10A37F", "#0A7A5E", "#3FC9A4", "#E7F6F1", "#F4FAF8", "#FFFFFF", "#132420", "#7E9A8F", "#FFFFFF", "light"),
    AppThemeSpec("royal_purple", "الأرجواني", "#8B5CF6", "#6D28D9", "#A78BFA", "#F1EBFD", "#F9F7FD", "#FFFFFF", "#211A30", "#948BA8", "#FFFFFF", "light"),
    AppThemeSpec("ocean", "المحيطي", "#0EA5E9", "#0369A1", "#38BDF8", "#E3F4FC", "#F2F9FD", "#FFFFFF", "#0F1F2A", "#7E97A8", "#FFFFFF", "light"),
    AppThemeSpec("rose_gold", "الوردي النحاسي", "#E86A8A", "#C24364", "#F49BB2", "#FCEBF0", "#FDF6F8", "#FFFFFF", "#2A1620", "#A88795", "#FFFFFF", "light")
)

data class PresetPalette(
    val name: String,
    val primaryHex: String,
    val secondaryHex: String,
    val bgHex: String,
    val surfaceHex: String
)

val colorsPresetsList = listOf(
    PresetPalette("🌌 الأزرق الملكي", "#3A6BFF", "#2851D8", "#F6F7FB", "#FFFFFF"),
    PresetPalette("✨ الأسود والذهب", "#E8B84B", "#B8860B", "#0D0F14", "#171A22"),
    PresetPalette("🟢 الزمردي", "#10A37F", "#0A7A5E", "#F4FAF8", "#FFFFFF"),
    PresetPalette("🟣 الأرجواني", "#8B5CF6", "#6D28D9", "#F9F7FD", "#FFFFFF"),
    PresetPalette("🌊 المحيطي", "#0EA5E9", "#0369A1", "#F2F9FD", "#FFFFFF"),
    PresetPalette("🌸 الوردي النحاسي", "#E86A8A", "#C24364", "#FDF6F8", "#FFFFFF")
)

fun getBookingTimestamp(): Long = System.currentTimeMillis()

fun resolveThemePalette(
    settings: AdminSettingsEntity,
    userThemeOverride: String = "AUTO"
): VisualThemePalette {
    val parseColorSafely = { hex: String, defaultColor: Color ->
        try {
            Color(android.graphics.Color.parseColor(hex))
        } catch (_: Exception) {
            defaultColor
        }
    }

    val requested = userThemeOverride.trim()
    val isForced = settings.forceAdminTheme && !requested.startsWith("PREVIEW:")
    val effectiveId = if (isForced) {
        settings.activeThemeId
    } else if (requested.startsWith("PREVIEW:")) {
        requested.removePrefix("PREVIEW:").trim()
    } else when (requested.uppercase()) {
        "AUTO", "" -> settings.activeThemeId
        else -> requested
    }

    val cleanId = effectiveId.lowercase().trim()

    return when (cleanId) {
        // 1. royal_blue (الأزرق الملكي - الثيم الافتراضي النشط)
        "royal_blue", "royal", "blue" -> {
            val primary = Color(0xFF3A6BFF)
            val primaryDark = Color(0xFF2851D8)
            val primaryLight = Color(0xFF5B86FF)
            val tint = Color(0xFFEEF1F8)
            val bg = Color(0xFFF6F7FB)
            val surface = Color(0xFFFFFFFF)
            val text = Color(0xFF1D2430)
            val muted = Color(0xFF8A93A3)
            val onPrimary = Color(0xFFFFFFFF)
            val border = Color(0xFFE2E8F0)
            val tabBg = Color(0xFFFFFFFF)
            val tabItem = Color(0xFF8A93A3)
            VisualThemePalette(
                activeId = "royal_blue",
                primary = primary,
                primaryDark = primaryDark,
                primaryLight = primaryLight,
                secondary = primaryDark,
                background = bg,
                surface = surface,
                textPrimary = text,
                textSecondary = muted,
                accent = primaryDark,
                border = border,
                tint = tint,
                onPrimary = onPrimary,
                tabBg = tabBg,
                tabItem = tabItem,
                isDark = false,
                gradientBrush = Brush.linearGradient(listOf(primaryLight, primary, primaryDark)),
                scheme = lightColorScheme(
                    primary = primary,
                    secondary = primaryDark,
                    background = bg,
                    surface = surface,
                    onPrimary = onPrimary,
                    onSecondary = Color.White,
                    onBackground = text,
                    onSurface = text
                )
            )
        }

        // 2. gold_black (الأسود والذهب - وضع داكن فخم بتوافقية نصوص عاجية AA)
        "gold_black", "gold", "black_gold" -> {
            val primary = Color(0xFFE8B84B)
            val primaryDark = Color(0xFFB8860B)
            val primaryLight = Color(0xFFF6D77E)
            val tint = Color(0xFF2A2415)
            val bg = Color(0xFF0D0F14)
            val surface = Color(0xFF171A22)
            val text = Color(0xFFF5EFE0) // Ivory text for high AA contrast
            val muted = Color(0xFF8B8574)
            val onPrimary = Color(0xFF3A2700)
            val border = Color(0xFF3A3425)
            val tabBg = Color(0xFF171A22)
            val tabItem = Color(0xFF8B8574)
            VisualThemePalette(
                activeId = "gold_black",
                primary = primary,
                primaryDark = primaryDark,
                primaryLight = primaryLight,
                secondary = primaryDark,
                background = bg,
                surface = surface,
                textPrimary = text,
                textSecondary = muted,
                accent = primary,
                border = border,
                tint = tint,
                onPrimary = onPrimary,
                tabBg = tabBg,
                tabItem = tabItem,
                isDark = true,
                gradientBrush = Brush.linearGradient(listOf(primaryLight, primary, primaryDark)),
                scheme = darkColorScheme(
                    primary = primary,
                    secondary = primaryDark,
                    background = bg,
                    surface = surface,
                    onPrimary = onPrimary,
                    onSecondary = Color.Black,
                    onBackground = text,
                    onSurface = text
                )
            )
        }

        // 3. emerald (الزمردي من الثيمات الستة)
        "emerald" -> {
            val primary = Color(0xFF10A37F)
            val primaryDark = Color(0xFF0A7A5E)
            val primaryLight = Color(0xFF3FC9A4)
            val tint = Color(0xFFE7F6F1)
            val bg = Color(0xFFF4FAF8)
            val surface = Color(0xFFFFFFFF)
            val text = Color(0xFF132420)
            val muted = Color(0xFF7E9A8F)
            val onPrimary = Color(0xFFFFFFFF)
            val border = Color(0xFFD1EBE2)
            val tabBg = Color(0xFFFFFFFF)
            val tabItem = Color(0xFF7E9A8F)
            VisualThemePalette(
                activeId = "emerald",
                primary = primary,
                primaryDark = primaryDark,
                primaryLight = primaryLight,
                secondary = primaryDark,
                background = bg,
                surface = surface,
                textPrimary = text,
                textSecondary = muted,
                accent = primaryDark,
                border = border,
                tint = tint,
                onPrimary = onPrimary,
                tabBg = tabBg,
                tabItem = tabItem,
                isDark = false,
                gradientBrush = Brush.linearGradient(listOf(primaryLight, primary, primaryDark)),
                scheme = lightColorScheme(
                    primary = primary,
                    secondary = primaryDark,
                    background = bg,
                    surface = surface,
                    onPrimary = onPrimary,
                    onSecondary = Color.White,
                    onBackground = text,
                    onSurface = text
                )
            )
        }

        // 3b. EMERALD_YEMEN (الثيم الزمردي التراثي السابق المحفوظ للرجوع إليه)
        "emerald_yemen", "yemen_emerald", "elite_emerald" -> {
            val primary = Color(0xFF059669)
            val primaryDark = Color(0xFF115E59)
            val primaryLight = Color(0xFF34D399)
            val tint = Color(0xFF142822)
            val bg = Color(0xFF0A0F0D)
            val surface = Color(0xFF121D18)
            val text = Color(0xFFFFFFFF)
            val muted = Color(0xFF9CA3AF)
            val accent = Color(0xFFD4A017)
            val border = Color(0xFF1F352D)
            VisualThemePalette(
                activeId = "EMERALD_YEMEN",
                primary = primary,
                primaryDark = primaryDark,
                primaryLight = primaryLight,
                secondary = primaryDark,
                background = bg,
                surface = surface,
                textPrimary = text,
                textSecondary = muted,
                accent = accent,
                border = border,
                tint = tint,
                onPrimary = Color.White,
                tabBg = primaryDark,
                tabItem = muted,
                isDark = true,
                gradientBrush = Brush.verticalGradient(listOf(primaryDark, bg)),
                scheme = darkColorScheme(
                    primary = primary,
                    secondary = primaryDark,
                    background = bg,
                    surface = surface,
                    onPrimary = Color.White,
                    onSecondary = Color.White,
                    onBackground = text,
                    onSurface = text
                )
            )
        }

        // 4. royal_purple (الأرجواني)
        "royal_purple", "purple" -> {
            val primary = Color(0xFF8B5CF6)
            val primaryDark = Color(0xFF6D28D9)
            val primaryLight = Color(0xFFA78BFA)
            val tint = Color(0xFFF1EBFD)
            val bg = Color(0xFFF9F7FD)
            val surface = Color(0xFFFFFFFF)
            val text = Color(0xFF211A30)
            val muted = Color(0xFF948BA8)
            val onPrimary = Color(0xFFFFFFFF)
            val border = Color(0xFFE9DDFD)
            val tabBg = Color(0xFFFFFFFF)
            val tabItem = Color(0xFF948BA8)
            VisualThemePalette(
                activeId = "royal_purple",
                primary = primary,
                primaryDark = primaryDark,
                primaryLight = primaryLight,
                secondary = primaryDark,
                background = bg,
                surface = surface,
                textPrimary = text,
                textSecondary = muted,
                accent = primaryDark,
                border = border,
                tint = tint,
                onPrimary = onPrimary,
                tabBg = tabBg,
                tabItem = tabItem,
                isDark = false,
                gradientBrush = Brush.linearGradient(listOf(primaryLight, primary, primaryDark)),
                scheme = lightColorScheme(
                    primary = primary,
                    secondary = primaryDark,
                    background = bg,
                    surface = surface,
                    onPrimary = onPrimary,
                    onSecondary = Color.White,
                    onBackground = text,
                    onSurface = text
                )
            )
        }

        // 5. ocean (المحيطي)
        "ocean" -> {
            val primary = Color(0xFF0EA5E9)
            val primaryDark = Color(0xFF0369A1)
            val primaryLight = Color(0xFF38BDF8)
            val tint = Color(0xFFE3F4FC)
            val bg = Color(0xFFF2F9FD)
            val surface = Color(0xFFFFFFFF)
            val text = Color(0xFF0F1F2A)
            val muted = Color(0xFF7E97A8)
            val onPrimary = Color(0xFFFFFFFF)
            val border = Color(0xFFCEECFA)
            val tabBg = Color(0xFFFFFFFF)
            val tabItem = Color(0xFF7E97A8)
            VisualThemePalette(
                activeId = "ocean",
                primary = primary,
                primaryDark = primaryDark,
                primaryLight = primaryLight,
                secondary = primaryDark,
                background = bg,
                surface = surface,
                textPrimary = text,
                textSecondary = muted,
                accent = primaryDark,
                border = border,
                tint = tint,
                onPrimary = onPrimary,
                tabBg = tabBg,
                tabItem = tabItem,
                isDark = false,
                gradientBrush = Brush.linearGradient(listOf(primaryLight, primary, primaryDark)),
                scheme = lightColorScheme(
                    primary = primary,
                    secondary = primaryDark,
                    background = bg,
                    surface = surface,
                    onPrimary = onPrimary,
                    onSecondary = Color.White,
                    onBackground = text,
                    onSurface = text
                )
            )
        }

        // 6. rose_gold (الوردي النحاسي)
        "rose_gold", "rose" -> {
            val primary = Color(0xFFE86A8A)
            val primaryDark = Color(0xFFC24364)
            val primaryLight = Color(0xFFF49BB2)
            val tint = Color(0xFFFCEBF0)
            val bg = Color(0xFFFDF6F8)
            val surface = Color(0xFFFFFFFF)
            val text = Color(0xFF2A1620)
            val muted = Color(0xFFA88795)
            val onPrimary = Color(0xFFFFFFFF)
            val border = Color(0xFFF7D5DF)
            val tabBg = Color(0xFFFFFFFF)
            val tabItem = Color(0xFFA88795)
            VisualThemePalette(
                activeId = "rose_gold",
                primary = primary,
                primaryDark = primaryDark,
                primaryLight = primaryLight,
                secondary = primaryDark,
                background = bg,
                surface = surface,
                textPrimary = text,
                textSecondary = muted,
                accent = primaryDark,
                border = border,
                tint = tint,
                onPrimary = onPrimary,
                tabBg = tabBg,
                tabItem = tabItem,
                isDark = false,
                gradientBrush = Brush.linearGradient(listOf(primaryLight, primary, primaryDark)),
                scheme = lightColorScheme(
                    primary = primary,
                    secondary = primaryDark,
                    background = bg,
                    surface = surface,
                    onPrimary = onPrimary,
                    onSecondary = Color.White,
                    onBackground = text,
                    onSurface = text
                )
            )
        }

        // Legacy & Accessibility Themes (AMOLED, SEPIA, LIGHT_DAYLIGHT, COSMIC_SILVER, etc.)
        "amoled_black", "amoled" -> {
            val primary = Color(0xFF0EA5E9)
            val secondary = Color(0xFF10B981)
            val background = Color(0xFF000000)
            val surface = Color(0xFF0A0A0C)
            val textPrimary = Color(0xFFFFFFFF)
            val textSecondary = Color(0xFFCBD5E1)
            val accent = Color(0xFFD4A017)
            VisualThemePalette(
                activeId = "AMOLED_BLACK",
                primary = primary,
                primaryDark = Color(0xFF0284C7),
                primaryLight = Color(0xFF38BDF8),
                secondary = secondary,
                background = background,
                surface = surface,
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                accent = accent,
                border = Color(0xFF1E293B),
                tint = Color(0xFF111827),
                onPrimary = Color.White,
                tabBg = surface,
                tabItem = textSecondary,
                isDark = true,
                gradientBrush = Brush.verticalGradient(listOf(Color(0xFF0A0A0C), Color(0xFF000000))),
                scheme = darkColorScheme(
                    primary = primary,
                    secondary = secondary,
                    background = background,
                    surface = surface,
                    onPrimary = Color.White,
                    onSecondary = Color.Black,
                    onBackground = Color.White,
                    onSurface = Color.White
                )
            )
        }

        "sepia_heritage", "sepia" -> {
            val primary = Color(0xFF8B5E34)
            val secondary = Color(0xFF6B4226)
            val background = Color(0xFFF5ECD7)
            val surface = Color(0xFFEADBC0)
            val textPrimary = Color(0xFF2B1D14)
            val textSecondary = Color(0xFF5D4636)
            val accent = Color(0xFFB45309)
            VisualThemePalette(
                activeId = "SEPIA_HERITAGE",
                primary = primary,
                primaryDark = secondary,
                primaryLight = Color(0xFFA77A4E),
                secondary = secondary,
                background = background,
                surface = surface,
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                accent = accent,
                border = Color(0xFFCBB696),
                tint = Color(0xFFF0E3CA),
                onPrimary = Color.White,
                tabBg = surface,
                tabItem = textSecondary,
                isDark = false,
                gradientBrush = Brush.verticalGradient(listOf(Color(0xFFFDF8EE), Color(0xFFF5ECD7))),
                scheme = lightColorScheme(
                    primary = primary,
                    secondary = secondary,
                    background = background,
                    surface = surface,
                    onPrimary = Color.White,
                    onSecondary = Color.White,
                    onBackground = textPrimary,
                    onSurface = textPrimary
                )
            )
        }

        "light_daylight", "light" -> {
            val primary = Color(0xFF0284C7)
            val secondary = Color(0xFF059669)
            val background = Color(0xFFF8FAFC)
            val surface = Color(0xFFFFFFFF)
            val textPrimary = Color(0xFF0F172A)
            val textSecondary = Color(0xFF475569)
            val accent = Color(0xFFD97706)
            VisualThemePalette(
                activeId = "LIGHT_DAYLIGHT",
                primary = primary,
                primaryDark = Color(0xFF0369A1),
                primaryLight = Color(0xFF38BDF8),
                secondary = secondary,
                background = background,
                surface = surface,
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                accent = accent,
                border = Color(0xFFE2E8F0),
                tint = Color(0xFFF1F5F9),
                onPrimary = Color.White,
                tabBg = surface,
                tabItem = textSecondary,
                isDark = false,
                gradientBrush = Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFF1F5F9))),
                scheme = lightColorScheme(
                    primary = primary,
                    secondary = secondary,
                    background = background,
                    surface = surface,
                    onPrimary = Color.White,
                    onSecondary = Color.White,
                    onBackground = textPrimary,
                    onSurface = textPrimary
                )
            )
        }

        "custom" -> {
            val primary = parseColorSafely(settings.customPrimaryHex, Color(0xFF3A6BFF))
            val secondary = parseColorSafely(settings.customSecondaryHex, Color(0xFF2851D8))
            val background = parseColorSafely(settings.customBackgroundHex, Color(0xFFF6F7FB))
            val surface = parseColorSafely(settings.customSurfaceHex, Color(0xFFFFFFFF))
            val textPrimary = Color(0xFF1D2430)
            val textSecondary = Color(0xFF8A93A3)
            val accent = Color(0xFF2851D8)
            VisualThemePalette(
                activeId = "CUSTOM",
                primary = primary,
                primaryDark = secondary,
                primaryLight = primary,
                secondary = secondary,
                background = background,
                surface = surface,
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                accent = accent,
                border = Color(0xFFE2E8F0),
                tint = background,
                onPrimary = Color.White,
                tabBg = surface,
                tabItem = textSecondary,
                isDark = false,
                gradientBrush = Brush.verticalGradient(listOf(surface, background)),
                scheme = lightColorScheme(primary = primary, secondary = secondary, background = background, surface = surface)
            )
        }

        // Default: الأزرق الملكي (Royal Blue) كما طُلب صراحة ليكون النشط
        else -> {
            val primary = Color(0xFF3A6BFF)
            val primaryDark = Color(0xFF2851D8)
            val primaryLight = Color(0xFF5B86FF)
            val tint = Color(0xFFEEF1F8)
            val bg = Color(0xFFF6F7FB)
            val surface = Color(0xFFFFFFFF)
            val text = Color(0xFF1D2430)
            val muted = Color(0xFF8A93A3)
            val onPrimary = Color(0xFFFFFFFF)
            val border = Color(0xFFE2E8F0)
            val tabBg = Color(0xFFFFFFFF)
            val tabItem = Color(0xFF8A93A3)
            VisualThemePalette(
                activeId = "royal_blue",
                primary = primary,
                primaryDark = primaryDark,
                primaryLight = primaryLight,
                secondary = primaryDark,
                background = bg,
                surface = surface,
                textPrimary = text,
                textSecondary = muted,
                accent = primaryDark,
                border = border,
                tint = tint,
                onPrimary = onPrimary,
                tabBg = tabBg,
                tabItem = tabItem,
                isDark = false,
                gradientBrush = Brush.linearGradient(listOf(primaryLight, primary, primaryDark)),
                scheme = lightColorScheme(
                    primary = primary,
                    secondary = primaryDark,
                    background = bg,
                    surface = surface,
                    onPrimary = onPrimary,
                    onSecondary = Color.White,
                    onBackground = text,
                    onSurface = text
                )
            )
        }
    }
}

fun getCityCenterCoords(cityId: String): Pair<Double, Double> {
    return when (cityId) {
        "ye_san" -> Pair(15.3694, 44.1910)
        "ye_ade" -> Pair(12.7855, 45.0186)
        "ye_tai" -> Pair(13.5794, 44.0205)
        "ye_hod" -> Pair(14.7979, 42.9530)
        else -> Pair(15.3694, 44.1910)
    }
}

fun calculateDistanceInMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Float {
    val results = FloatArray(1)
    return try {
        android.location.Location.distanceBetween(lat1, lon1, lat2, lon2, results)
        results[0]
    } catch (e: Exception) {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
                Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) *
                Math.sin(dLon / 2) * Math.sin(dLon / 2)
        val c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))
        (6371000 * c).toFloat()
    }
}

fun formatDistance(meters: Float): String {
    return if (meters < 1000f) {
        "${meters.toInt()} م"
    } else {
        val km = meters / 1000f
        String.format(java.util.Locale.US, "%.1f كم", km)
    }
}

fun getAreaCoords(areaName: String): Pair<Double, Double> {
    val norm = areaName.lowercase().trim()
    return when {
        norm.contains("تعز") || norm.contains("taiz") || norm.contains("ye_tai") -> Pair(13.5794, 44.0135)
        norm.contains("عدن") || norm.contains("aden") || norm.contains("ye_ade") -> Pair(12.7855, 45.0186)
        norm.contains("الحديدة") || norm.contains("hodeidah") || norm.contains("ye_hud") || norm.contains("hod") -> Pair(14.7979, 42.9530)
        norm.contains("حضرموت") || norm.contains("المكلا") || norm.contains("mukalla") || norm.contains("ye_had") -> Pair(14.5424, 49.1242)
        norm.contains("إب") || norm.contains("ibb") || norm.contains("ye_ibb") -> Pair(13.9667, 44.1833)
        norm.contains("ذمار") || norm.contains("dhamar") || norm.contains("ye_dha") -> Pair(14.5428, 44.4051)
        norm.contains("مأرب") || norm.contains("marib") || norm.contains("ye_mar") -> Pair(15.4542, 45.3262)
        norm.contains("شبوة") || norm.contains("عتق") || norm.contains("shabwah") || norm.contains("ye_sha") -> Pair(14.5377, 46.8319)
        norm.contains("صعدة") || norm.contains("saada") || norm.contains("ye_saa") -> Pair(16.9402, 43.7639)
        norm.contains("لحج") || norm.contains("lahej") || norm.contains("ye_lah") -> Pair(13.0582, 44.8838)
        norm.contains("أبين") || norm.contains("زنجبار") || norm.contains("abyan") || norm.contains("ye_aby") -> Pair(13.1287, 45.3807)
        norm.contains("المهرة") || norm.contains("الغيضة") || norm.contains("mahra") || norm.contains("ye_mah") -> Pair(16.2079, 52.1760)
        norm.contains("حجة") || norm.contains("hajja") || norm.contains("ye_haj") -> Pair(15.6917, 43.6028)
        norm.contains("البيضاء") || norm.contains("bayda") || norm.contains("ye_bay") -> Pair(13.9852, 45.5727)
        norm.contains("عمران") || norm.contains("amran") || norm.contains("ye_amr") -> Pair(15.6594, 43.9439)
        norm.contains("سيئون") || norm.contains("sayun") -> Pair(15.9432, 48.7871)
        else -> Pair(15.3694, 44.1910) // Sana'a default center
    }
}

fun getProviderCoords(provider: ProviderEntity): Pair<Double, Double> {
    if (provider.latitude != 0.0 && provider.longitude != 0.0) {
        return Pair(provider.latitude, provider.longitude)
    }
    val baseStr = when {
        provider.localNeighborhood.isNotEmpty() -> provider.localNeighborhood
        provider.area.isNotEmpty() -> provider.area
        provider.cityId.isNotEmpty() -> provider.cityId
        else -> "صنعاء"
    }
    val base = getAreaCoords(baseStr)
    // تطبيق الإزاحة الحتمية (Deterministic Hash Offset) بين 40 و 160 متر
    val idHash = (provider.id.ifEmpty { provider.name }).hashCode().toLong()
    val hashAngle = (kotlin.math.abs(idHash) % 360).toDouble() * (Math.PI / 180.0)
    val hashOffsetMeters = 40.0 + (kotlin.math.abs(idHash ushr 16) % 120)
    val metersPerDegreeLat = 110540.0
    val metersPerDegreeLng = 111320.0 * kotlin.math.cos(Math.toRadians(base.first))
    val offsetLat = (hashOffsetMeters * kotlin.math.sin(hashAngle)) / metersPerDegreeLat
    val offsetLng = (hashOffsetMeters * kotlin.math.cos(hashAngle)) / metersPerDegreeLng
    return Pair(base.first + offsetLat, base.second + offsetLng)
}

fun getStoreCoords(store: StoreEntity): Pair<Double, Double> {
    if (store.latitude != 0.0 && store.longitude != 0.0) {
        return Pair(store.latitude, store.longitude)
    }
    val baseStr = when {
        store.localNeighborhood.isNotEmpty() -> store.localNeighborhood
        store.cityId.isNotEmpty() -> store.cityId
        else -> "صنعاء"
    }
    val base = getAreaCoords(baseStr)
    // تطبيق الإزاحة الحتمية (Deterministic Hash Offset) بين 40 و 160 متر
    val idHash = (store.id.ifEmpty { store.name }).hashCode().toLong()
    val hashAngle = (kotlin.math.abs(idHash) % 360).toDouble() * (Math.PI / 180.0)
    val hashOffsetMeters = 40.0 + (kotlin.math.abs(idHash ushr 16) % 120)
    val metersPerDegreeLat = 110540.0
    val metersPerDegreeLng = 111320.0 * kotlin.math.cos(Math.toRadians(base.first))
    val offsetLat = (hashOffsetMeters * kotlin.math.sin(hashAngle)) / metersPerDegreeLat
    val offsetLng = (hashOffsetMeters * kotlin.math.cos(hashAngle)) / metersPerDegreeLng
    return Pair(base.first + offsetLat, base.second + offsetLng)
}

fun getPropertyCoords(property: PropertyEntity): Pair<Double, Double> {
    if (property.latitude != 0.0 && property.longitude != 0.0) {
        return Pair(property.latitude, property.longitude)
    }
    val baseStr = when {
        property.localNeighborhood.isNotEmpty() -> property.localNeighborhood
        property.cityId.isNotEmpty() -> property.cityId
        else -> "صنعاء"
    }
    val base = getAreaCoords(baseStr)
    // تطبيق الإزاحة الحتمية (Deterministic Hash Offset) بين 40 و 160 متر
    val idHash = (property.id.ifEmpty { property.title }).hashCode().toLong()
    val hashAngle = (kotlin.math.abs(idHash) % 360).toDouble() * (Math.PI / 180.0)
    val hashOffsetMeters = 40.0 + (kotlin.math.abs(idHash ushr 16) % 120)
    val metersPerDegreeLat = 110540.0
    val metersPerDegreeLng = 111320.0 * kotlin.math.cos(Math.toRadians(base.first))
    val offsetLat = (hashOffsetMeters * kotlin.math.sin(hashAngle)) / metersPerDegreeLat
    val offsetLng = (hashOffsetMeters * kotlin.math.cos(hashAngle)) / metersPerDegreeLng
    return Pair(base.first + offsetLat, base.second + offsetLng)
}

fun getProviderCoords(providerId: String): Pair<Double, Double> {
    return when (providerId) {
        "p_amin" -> Pair(15.3694, 44.1910)
        else -> {
            val idHash = providerId.hashCode().toLong()
            val hashAngle = (kotlin.math.abs(idHash) % 360).toDouble() * (Math.PI / 180.0)
            val hashOffsetMeters = 40.0 + (kotlin.math.abs(idHash ushr 16) % 120)
            val metersPerDegreeLat = 110540.0
            val metersPerDegreeLng = 111320.0 * kotlin.math.cos(Math.toRadians(15.3694))
            val offsetLat = (hashOffsetMeters * kotlin.math.sin(hashAngle)) / metersPerDegreeLat
            val offsetLng = (hashOffsetMeters * kotlin.math.cos(hashAngle)) / metersPerDegreeLng
            Pair(15.3694 + offsetLat, 44.1910 + offsetLng)
        }
    }
}

fun getDistance(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    return calculateDistanceInMeters(lat1, lon1, lat2, lon2) / 1000.0
}

@Deprecated("Use FirebaseStorageUploader.uploadImageUri instead")
fun convertUriToBase64(@Suppress("UNUSED_PARAMETER") context: Context, uri: Uri): String {
    return uri.toString()
}

fun Color.luminance(): Float {
    return (0.2126f * this.red + 0.7152f * this.green + 0.0722f * this.blue)
}

fun isMoreThan8HoursBefore(timestamp: Long): Boolean {
    val diff = timestamp - System.currentTimeMillis()
    return diff > (8 * 60 * 60 * 1000)
}

/**
 * ⏰ تنسيق ساعات العمل للغة العربية باتجاه RTL سليم وطبيعي (مثال: 9:00 ص - 10:00 م)
 */
fun formatArabicWorkingHours(raw: String, defaultVal: String = "9:00 ص - 10:00 م"): String {
    if (raw.isBlank() || raw.equals("default", ignoreCase = true) || raw.contains("null")) {
        return defaultVal
    }
    return raw.trim()
        .replace("AM", "ص", ignoreCase = true)
        .replace("PM", "م", ignoreCase = true)
        .replace("to", "-", ignoreCase = true)
        .replace("إلى", "-")
        .trim()
}

/**
 * 💰 محاذاة وتنسيق رموز العملات والأسعار للغة العربية
 */
fun formatPriceWithCurrency(price: Double, currency: String = "YER"): String {
    val cleanPrice = if (price % 1.0 == 0.0) price.toLong().toString() else String.format(java.util.Locale.US, "%.1f", price)
    val curLabel = if (currency.equals("YER", ignoreCase = true) || currency.contains("ريال")) "ر.ي" else currency
    return "\u200F$cleanPrice $curLabel"
}

