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
    AppThemeSpec("EMERALD_YEMEN", "الزمردي التراثي", "#10B981", "#065F46", "#34D399", "#0D2B22", "#071A14", "#0E2C22", "#FFFFFF", "#A7F3D0", "#FFFFFF", "dark"),
    AppThemeSpec("royal_blue", "الأزرق الملكي", "#3A6BFF", "#1D4ED8", "#60A5FA", "#152244", "#090E21", "#131C38", "#FFFFFF", "#BFDBFE", "#FFFFFF", "dark"),
    AppThemeSpec("gold_black", "الأسود والذهب", "#E8B84B", "#B8860B", "#F6D77E", "#2A2415", "#0B0C10", "#171A24", "#FFFBEB", "#D4AF37", "#3A2700", "dark"),
    AppThemeSpec("royal_purple", "الأرجواني الملكي", "#9333EA", "#6B21A8", "#C084FC", "#22123B", "#0F0A1E", "#1B1233", "#FFFFFF", "#E9D5FF", "#FFFFFF", "dark"),
    AppThemeSpec("ocean", "المحيطي السيان", "#0EA5E9", "#0284C7", "#38BDF8", "#0C2B40", "#051826", "#0B283D", "#FFFFFF", "#BAE6FD", "#FFFFFF", "dark"),
    AppThemeSpec("rose_gold", "الياقوتي الفاخر", "#F43F5E", "#BE123C", "#FB7185", "#2F121E", "#1A0A12", "#2A121E", "#FFF1F2", "#FECDD3", "#FFFFFF", "dark"),
    AppThemeSpec("yemen_red", "اليمن الأحمر", "#DC2626", "#991B1B", "#EF4444", "#2B1212", "#170A0A", "#261212", "#FFFFFF", "#FECACA", "#FFFFFF", "dark"),
    AppThemeSpec("cosmic_silver", "كوزميك سيلفر", "#94A3B8", "#475569", "#E2E8F0", "#1E2430", "#0E1116", "#171B22", "#F8FAFC", "#94A3B8", "#FFFFFF", "dark"),
    AppThemeSpec("mint_breeze", "النعناعي الثلجي الفاتح", "#14B8A6", "#0D9488", "#5EEAD4", "#D6F1F1", "#E8F7F7", "#FFFFFF", "#0F3D3E", "#3D6F72", "#FFFFFF", "light"),
    AppThemeSpec("sage_olive", "المريمية الزيتونية الفاتحة", "#557C58", "#3B5B3E", "#7FA682", "#DCE8D6", "#E7EFE2", "#F7FAF4", "#1E3A24", "#4A6B50", "#FFFFFF", "light"),
    AppThemeSpec("royal_navy_gold", "البحري الملكي والذهب", "#E3BE57", "#A67C00", "#F6DF8E", "#14387C", "#071D49", "#0E2C66", "#FFFBEB", "#E5CC82", "#0A1D42", "dark"),
    AppThemeSpec("petrol_cyan", "الأزرق البترولي الفاخر", "#00B4D8", "#0077B6", "#48CAE4", "#0F354D", "#051C2C", "#0B2A3E", "#FFFFFF", "#90E0EF", "#FFFFFF", "dark"),
    AppThemeSpec("emerald_peacock", "الزمردي الطاووسي الداكن", "#14B8A6", "#0F766E", "#2DD4BF", "#0E3440", "#041820", "#0A2630", "#FFFFFF", "#99E6DC", "#FFFFFF", "dark")
)

data class PresetPalette(
    val name: String,
    val primaryHex: String,
    val secondaryHex: String,
    val bgHex: String,
    val surfaceHex: String
)

val colorsPresetsList = listOf(
    PresetPalette("🟢 الزمردي التراثي", "#10B981", "#065F46", "#071A14", "#0E2C22"),
    PresetPalette("🌌 الأزرق الملكي", "#3A6BFF", "#1D4ED8", "#090E21", "#131C38"),
    PresetPalette("✨ الأسود والذهب", "#E8B84B", "#B8860B", "#0B0C10", "#171A24"),
    PresetPalette("🟣 الأرجواني الملكي", "#9333EA", "#6B21A8", "#0F0A1E", "#1B1233"),
    PresetPalette("🌊 المحيطي السيان", "#0EA5E9", "#0284C7", "#051826", "#0B283D"),
    PresetPalette("🌹 الياقوتي الفاخر", "#F43F5E", "#BE123C", "#1A0A12", "#2A121E"),
    PresetPalette("🇾🇪 اليمن الأحمر", "#DC2626", "#991B1B", "#170A0A", "#261212"),
    PresetPalette("❄️ النعناعي الثلجي الفاتح", "#14B8A6", "#0D9488", "#E8F7F7", "#FFFFFF"),
    PresetPalette("🌿 المريمية الزيتونية الفاتحة", "#557C58", "#3B5B3E", "#E7EFE2", "#F7FAF4"),
    PresetPalette("👑 البحري الملكي والذهب", "#E3BE57", "#A67C00", "#071D49", "#0E2C66"),
    PresetPalette("💠 الأزرق البترولي الفاخر", "#00B4D8", "#0077B6", "#051C2C", "#0B2A3E"),
    PresetPalette("🦚 الزمردي الطاووسي الداكن", "#14B8A6", "#0F766E", "#041820", "#0A2630")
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
        // 1. royal_blue (الأزرق الملكي الفاخر)
        "royal_blue", "royal", "blue" -> {
            val primary = Color(0xFF3A6BFF)
            val primaryDark = Color(0xFF1D4ED8)
            val primaryLight = Color(0xFF60A5FA)
            val tint = Color(0xFF152244)
            val bg = Color(0xFF090E21)
            val surface = Color(0xFF131C38)
            val text = Color(0xFFFFFFFF)
            val muted = Color(0xFFBFDBFE)
            val onPrimary = Color(0xFFFFFFFF)
            val border = Color(0xFF1E3466)
            val tabBg = Color(0xFF0D1630)
            val tabItem = Color(0xFF93C5FD)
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
                accent = Color(0xFF38BDF8),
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
                    onSecondary = Color.White,
                    onBackground = text,
                    onSurface = text
                )
            )
        }

        // 2. gold_black (الأسود والذهب الفاخر)
        "gold_black", "gold", "black_gold" -> {
            val primary = Color(0xFFE8B84B)
            val primaryDark = Color(0xFFB8860B)
            val primaryLight = Color(0xFFF6D77E)
            val tint = Color(0xFF2A2415)
            val bg = Color(0xFF0B0C10)
            val surface = Color(0xFF171A24)
            val text = Color(0xFFFFFBEB)
            val muted = Color(0xFFD4AF37)
            val onPrimary = Color(0xFF3A2700)
            val border = Color(0xFF3A3425)
            val tabBg = Color(0xFF13151D)
            val tabItem = Color(0xFFD4AF37)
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

        // 3. EMERALD_YEMEN (الزمردي التراثي اليماني الفاخر)
        "emerald", "emerald_yemen", "yemen_emerald", "elite_emerald" -> {
            val primary = Color(0xFF10B981)
            val primaryDark = Color(0xFF065F46)
            val primaryLight = Color(0xFF34D399)
            val tint = Color(0xFF0D2B22)
            val bg = Color(0xFF071A14)
            val surface = Color(0xFF0E2C22)
            val text = Color(0xFFFFFFFF)
            val muted = Color(0xFFA7F3D0)
            val accent = Color(0xFFF59E0B)
            val border = Color(0xFF1F4D3E)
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
                tabBg = Color(0xFF09231B),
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

        // 4. royal_purple (الأرجواني الملكي)
        "royal_purple", "purple" -> {
            val primary = Color(0xFF9333EA)
            val primaryDark = Color(0xFF6B21A8)
            val primaryLight = Color(0xFFC084FC)
            val tint = Color(0xFF22123B)
            val bg = Color(0xFF0F0A1E)
            val surface = Color(0xFF1B1233)
            val text = Color(0xFFFFFFFF)
            val muted = Color(0xFFE9D5FF)
            val onPrimary = Color(0xFFFFFFFF)
            val border = Color(0xFF3B2261)
            val tabBg = Color(0xFF150D27)
            val tabItem = Color(0xFFC084FC)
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
                accent = Color(0xFFF43F5E),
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
                    onSecondary = Color.White,
                    onBackground = text,
                    onSurface = text
                )
            )
        }

        // 5. ocean (المحيطي السيان)
        "ocean" -> {
            val primary = Color(0xFF0EA5E9)
            val primaryDark = Color(0xFF0284C7)
            val primaryLight = Color(0xFF38BDF8)
            val tint = Color(0xFF0C2B40)
            val bg = Color(0xFF051826)
            val surface = Color(0xFF0B283D)
            val text = Color(0xFFFFFFFF)
            val muted = Color(0xFFBAE6FD)
            val onPrimary = Color(0xFFFFFFFF)
            val border = Color(0xFF174766)
            val tabBg = Color(0xFF081E2F)
            val tabItem = Color(0xFF7DD3FC)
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
                accent = Color(0xFF06B6D4),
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
                    onSecondary = Color.White,
                    onBackground = text,
                    onSurface = text
                )
            )
        }

        // 6. rose_gold (الياقوتي الفاخر)
        "rose_gold", "rose", "ruby" -> {
            val primary = Color(0xFFF43F5E)
            val primaryDark = Color(0xFFBE123C)
            val primaryLight = Color(0xFFFB7185)
            val tint = Color(0xFF2F121E)
            val bg = Color(0xFF1A0A12)
            val surface = Color(0xFF2A121E)
            val text = Color(0xFFFFF1F2)
            val muted = Color(0xFFFECDD3)
            val onPrimary = Color(0xFFFFFFFF)
            val border = Color(0xFF4C1D30)
            val tabBg = Color(0xFF200B16)
            val tabItem = Color(0xFFFDA4AF)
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
                accent = Color(0xFFE11D48),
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
                    onSecondary = Color.White,
                    onBackground = text,
                    onSurface = text
                )
            )
        }

        // 7. yemen_red (اليمن الأحمر التراثي)
        "yemen_red" -> {
            val primary = Color(0xFFDC2626)
            val primaryDark = Color(0xFF991B1B)
            val primaryLight = Color(0xFFEF4444)
            val tint = Color(0xFF2B1212)
            val bg = Color(0xFF170A0A)
            val surface = Color(0xFF261212)
            val text = Color(0xFFFFFFFF)
            val muted = Color(0xFFFECACA)
            val onPrimary = Color(0xFFFFFFFF)
            val border = Color(0xFF421A1A)
            val tabBg = Color(0xFF1C0B0B)
            val tabItem = Color(0xFFF87171)
            VisualThemePalette(
                activeId = "yemen_red",
                primary = primary,
                primaryDark = primaryDark,
                primaryLight = primaryLight,
                secondary = primaryDark,
                background = bg,
                surface = surface,
                textPrimary = text,
                textSecondary = muted,
                accent = Color(0xFFF59E0B),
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
                    onSecondary = Color.White,
                    onBackground = text,
                    onSurface = text
                )
            )
        }

        // 8. cosmic_silver (كوزميك سيلفر التيتانيوم)
        "cosmic_silver" -> {
            val primary = Color(0xFF94A3B8)
            val primaryDark = Color(0xFF475569)
            val primaryLight = Color(0xFFE2E8F0)
            val tint = Color(0xFF1E2430)
            val bg = Color(0xFF0E1116)
            val surface = Color(0xFF171B22)
            val text = Color(0xFFF8FAFC)
            val muted = Color(0xFF94A3B8)
            val onPrimary = Color(0xFFFFFFFF)
            val border = Color(0xFF2E3543)
            val tabBg = Color(0xFF12151B)
            val tabItem = Color(0xFFCBD5E1)
            VisualThemePalette(
                activeId = "cosmic_silver",
                primary = primary,
                primaryDark = primaryDark,
                primaryLight = primaryLight,
                secondary = primaryDark,
                background = bg,
                surface = surface,
                textPrimary = text,
                textSecondary = muted,
                accent = Color(0xFF38BDF8),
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
                    onSecondary = Color.White,
                    onBackground = text,
                    onSurface = text
                )
            )
        }

        // 9. mint_breeze (النعناعي الثلجي الفاتح - مستوحى من الثيم الفاتح الثلجي)
        "mint_breeze", "ice_mint", "mint_light" -> {
            val primary = Color(0xFF14B8A6)
            val primaryDark = Color(0xFF0D9488)
            val primaryLight = Color(0xFF5EEAD4)
            val tint = Color(0xFFD6F1F1)
            val bg = Color(0xFFE8F7F7)
            val surface = Color(0xFFFFFFFF)
            val text = Color(0xFF0F3D3E)
            val muted = Color(0xFF3D6F72)
            val onPrimary = Color(0xFFFFFFFF)
            val border = Color(0xFFBCE5E5)
            val tabBg = Color(0xFFF3FBFB)
            val tabItem = Color(0xFF1E5B5E)
            VisualThemePalette(
                activeId = "mint_breeze",
                primary = primary,
                primaryDark = primaryDark,
                primaryLight = primaryLight,
                secondary = Color(0xFF0284C7),
                background = bg,
                surface = surface,
                textPrimary = text,
                textSecondary = muted,
                accent = Color(0xFFF97316),
                border = border,
                tint = tint,
                onPrimary = onPrimary,
                tabBg = tabBg,
                tabItem = tabItem,
                isDark = false,
                gradientBrush = Brush.verticalGradient(listOf(Color(0xFFF1FBFB), bg)),
                scheme = lightColorScheme(
                    primary = primary,
                    secondary = Color(0xFF0284C7),
                    background = bg,
                    surface = surface,
                    onPrimary = onPrimary,
                    onSecondary = Color.White,
                    onBackground = text,
                    onSurface = text
                )
            )
        }

        // 10. sage_olive (المريمية الزيتونية الفاتحة - مستوحى من ثيم أوراق المريمية)
        "sage_olive", "sage_cream", "olive_sage" -> {
            val primary = Color(0xFF557C58)
            val primaryDark = Color(0xFF3B5B3E)
            val primaryLight = Color(0xFF7FA682)
            val tint = Color(0xFFDCE8D6)
            val bg = Color(0xFFE7EFE2)
            val surface = Color(0xFFF7FAF4)
            val text = Color(0xFF1E3A24)
            val muted = Color(0xFF4A6B50)
            val onPrimary = Color(0xFFFFFFFF)
            val border = Color(0xFFC4D7BF)
            val tabBg = Color(0xFFEFF6EB)
            val tabItem = Color(0xFF2D4F33)
            VisualThemePalette(
                activeId = "sage_olive",
                primary = primary,
                primaryDark = primaryDark,
                primaryLight = primaryLight,
                secondary = Color(0xFF6B8E6E),
                background = bg,
                surface = surface,
                textPrimary = text,
                textSecondary = muted,
                accent = Color(0xFFD97706),
                border = border,
                tint = tint,
                onPrimary = onPrimary,
                tabBg = tabBg,
                tabItem = tabItem,
                isDark = false,
                gradientBrush = Brush.verticalGradient(listOf(Color(0xFFF3F8EF), bg)),
                scheme = lightColorScheme(
                    primary = primary,
                    secondary = Color(0xFF6B8E6E),
                    background = bg,
                    surface = surface,
                    onPrimary = onPrimary,
                    onSecondary = Color.White,
                    onBackground = text,
                    onSurface = text
                )
            )
        }

        // 11. royal_navy_gold (البحري الملكي والذهب - مستوحى من الثيم الأزرق الكحلي والذهبي الملكي)
        "royal_navy_gold", "navy_gold", "luxury_gold" -> {
            val primary = Color(0xFFE3BE57)
            val primaryDark = Color(0xFFA67C00)
            val primaryLight = Color(0xFFF6DF8E)
            val tint = Color(0xFF14387C)
            val bg = Color(0xFF071D49)
            val surface = Color(0xFF0E2C66)
            val text = Color(0xFFFFFBEB)
            val muted = Color(0xFFE5CC82)
            val onPrimary = Color(0xFF0A1D42)
            val border = Color(0xFF9A7B2C)
            val tabBg = Color(0xFF06173A)
            val tabItem = Color(0xFFE8C96D)
            VisualThemePalette(
                activeId = "royal_navy_gold",
                primary = primary,
                primaryDark = primaryDark,
                primaryLight = primaryLight,
                secondary = Color(0xFFB91C1C),
                background = bg,
                surface = surface,
                textPrimary = text,
                textSecondary = muted,
                accent = Color(0xFFF5C84B),
                border = border,
                tint = tint,
                onPrimary = onPrimary,
                tabBg = tabBg,
                tabItem = tabItem,
                isDark = true,
                gradientBrush = Brush.linearGradient(listOf(primaryLight, primary, primaryDark)),
                scheme = darkColorScheme(
                    primary = primary,
                    secondary = Color(0xFFB91C1C),
                    background = bg,
                    surface = surface,
                    onPrimary = onPrimary,
                    onSecondary = Color.White,
                    onBackground = text,
                    onSurface = text
                )
            )
        }

        // 12. petrol_cyan (الأزرق البترولي الفاخر - مستوحى من ثيم البترولي السماوي والبرتقالي)
        "petrol_cyan", "petrol_night", "deep_petrol" -> {
            val primary = Color(0xFF00B4D8)
            val primaryDark = Color(0xFF0077B6)
            val primaryLight = Color(0xFF48CAE4)
            val tint = Color(0xFF0F354D)
            val bg = Color(0xFF051C2C)
            val surface = Color(0xFF0B2A3E)
            val text = Color(0xFFFFFFFF)
            val muted = Color(0xFF90E0EF)
            val onPrimary = Color(0xFFFFFFFF)
            val border = Color(0xFF164863)
            val tabBg = Color(0xFF041724)
            val tabItem = Color(0xFF90E0EF)
            VisualThemePalette(
                activeId = "petrol_cyan",
                primary = primary,
                primaryDark = primaryDark,
                primaryLight = primaryLight,
                secondary = Color(0xFFF97316),
                background = bg,
                surface = surface,
                textPrimary = text,
                textSecondary = muted,
                accent = Color(0xFFF97316),
                border = border,
                tint = tint,
                onPrimary = onPrimary,
                tabBg = tabBg,
                tabItem = tabItem,
                isDark = true,
                gradientBrush = Brush.linearGradient(listOf(primaryLight, primary, primaryDark)),
                scheme = darkColorScheme(
                    primary = primary,
                    secondary = Color(0xFFF97316),
                    background = bg,
                    surface = surface,
                    onPrimary = onPrimary,
                    onSecondary = Color.White,
                    onBackground = text,
                    onSurface = text
                )
            )
        }

        // 13. emerald_peacock (الزمردي الطاووسي الداكن - مستوحى من ثيم الفيروزي الطاووسي المتوهج)
        "emerald_peacock", "peacock_teal", "peacock_dark" -> {
            val primary = Color(0xFF14B8A6)
            val primaryDark = Color(0xFF0F766E)
            val primaryLight = Color(0xFF2DD4BF)
            val tint = Color(0xFF0E3440)
            val bg = Color(0xFF041820)
            val surface = Color(0xFF0A2630)
            val text = Color(0xFFFFFFFF)
            val muted = Color(0xFF99E6DC)
            val onPrimary = Color(0xFFFFFFFF)
            val border = Color(0xFF154A58)
            val tabBg = Color(0xFF051D26)
            val tabItem = Color(0xFF81E6D9)
            VisualThemePalette(
                activeId = "emerald_peacock",
                primary = primary,
                primaryDark = primaryDark,
                primaryLight = primaryLight,
                secondary = Color(0xFFF59E0B),
                background = bg,
                surface = surface,
                textPrimary = text,
                textSecondary = muted,
                accent = Color(0xFFF59E0B),
                border = border,
                tint = tint,
                onPrimary = onPrimary,
                tabBg = tabBg,
                tabItem = tabItem,
                isDark = true,
                gradientBrush = Brush.linearGradient(listOf(primaryLight, primary, primaryDark)),
                scheme = darkColorScheme(
                    primary = primary,
                    secondary = Color(0xFFF59E0B),
                    background = bg,
                    surface = surface,
                    onPrimary = onPrimary,
                    onSecondary = Color.White,
                    onBackground = text,
                    onSurface = text
                )
            )
        }

        // Legacy & Accessibility Themes (AMOLED, SEPIA, LIGHT_DAYLIGHT, etc.)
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
            val primary = Color(0xFF1E40AF)
            val secondary = Color(0xFF059669)
            val background = Color(0xFFEDF2F7)
            val surface = Color(0xFFFFFFFF)
            val textPrimary = Color(0xFF0A0F1D)
            val textSecondary = Color(0xFF334155)
            val accent = Color(0xFFD97706)
            VisualThemePalette(
                activeId = "LIGHT_DAYLIGHT",
                primary = primary,
                primaryDark = Color(0xFF172554),
                primaryLight = Color(0xFF3B82F6),
                secondary = secondary,
                background = background,
                surface = surface,
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                accent = accent,
                border = Color(0xFFCBD5E1),
                tint = Color(0xFFE2E8F0),
                onPrimary = Color.White,
                tabBg = Color(0xFFF8FAFC),
                tabItem = textSecondary,
                isDark = false,
                gradientBrush = Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFEDF2F7))),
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
            val primary = parseColorSafely(settings.customPrimaryHex, Color(0xFF10B981))
            val secondary = parseColorSafely(settings.customSecondaryHex, Color(0xFF065F46))
            val background = parseColorSafely(settings.customBackgroundHex, Color(0xFF071A14))
            val surface = parseColorSafely(settings.customSurfaceHex, Color(0xFF0E2C22))
            val textPrimary = Color(0xFFFFFFFF)
            val textSecondary = Color(0xFFA7F3D0)
            val accent = Color(0xFFF59E0B)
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
                border = Color(0xFF1F4D3E),
                tint = background,
                onPrimary = Color.White,
                tabBg = surface,
                tabItem = textSecondary,
                isDark = true,
                gradientBrush = Brush.verticalGradient(listOf(surface, background)),
                scheme = darkColorScheme(primary = primary, secondary = secondary, background = background, surface = surface)
            )
        }

        // Default Fallback: الزمردي التراثي اليماني الفاخر
        else -> {
            val primary = Color(0xFF10B981)
            val primaryDark = Color(0xFF065F46)
            val primaryLight = Color(0xFF34D399)
            val tint = Color(0xFF0D2B22)
            val bg = Color(0xFF071A14)
            val surface = Color(0xFF0E2C22)
            val text = Color(0xFFFFFFFF)
            val muted = Color(0xFFA7F3D0)
            val border = Color(0xFF1F4D3E)
            val tabBg = Color(0xFF09231B)
            val tabItem = muted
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
                accent = Color(0xFFF59E0B),
                border = border,
                tint = tint,
                onPrimary = Color.White,
                tabBg = tabBg,
                tabItem = tabItem,
                isDark = true,
                gradientBrush = Brush.linearGradient(listOf(primaryLight, primary, primaryDark)),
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

