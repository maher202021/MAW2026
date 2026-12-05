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
    val isDark: Boolean = false,
    // Tactile 3D neumorphic & chrome hierarchy tokens
    val surfaceHighlight: Color = surface,
    val ordersBg: Color = accent,
    val ordersBorder: Color = border,
    val ordersText: Color = Color.White,
    val bannerStart: Color = primary,
    val bannerEnd: Color = primaryDark,
    val bannerText: Color = Color.White,
    val bannerArtTint: Color = primaryDark,
    val bannerArtStyle: String = "SKYLINE",
    val chip1Bg: Color = surface,
    val chip1Fg: Color = primary,
    val chip1Border: Color = primary.copy(alpha = 0.50f),
    val chip2Bg: Color = surface,
    val chip2Fg: Color = accent,
    val chip2Border: Color = accent.copy(alpha = 0.50f),
    val chip3Bg: Color = surface,
    val chip3Fg: Color = accent,
    val chip3Border: Color = accent.copy(alpha = 0.50f),
    val dockActive: Color = primary,
    val heroOrbBg: Color = primary,
    val heroOrbDark: Color = primaryDark,
    val heroOrbContent: Color = onPrimary,
    val heroOrbGlow: Color = primaryLight,
    val topOrbBg: Color = tint,
    val topOrbIconColor: Color = primary
) {
    val bg: Color get() = background
    val text: Color get() = textPrimary
    val muted: Color get() = textSecondary

    val bevelHighlight: Color
        get() = if (isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.85f)
    val bevelShadow: Color
        get() = if (isDark) Color.Black.copy(alpha = 0.52f) else border.copy(alpha = 0.45f)

    // Runtime derivations per specification:
    // gradientPrimary = linear-gradient(165deg, primaryLight, primary 45%, primaryDark)
    val gradientPrimary: Brush get() = Brush.linearGradient(
        0.0f to primaryLight,
        0.45f to primary,
        1.0f to primaryDark
    )
    // shadowPrimary = 0 12px 26px rgba(primary, 0.4)
    val shadowPrimary: Color get() = primary.copy(alpha = 0.40f)
    // borderCard = crisp tactile rim stroke
    val borderCard: BorderStroke get() = if (isDark) {
        BorderStroke(1.dp, border.copy(alpha = 0.72f))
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
    AppThemeSpec("royal_burgundy_gold", "العنابي الملكي والذهب (الأساسي)", "#E5B769", "#9A6F21", "#FCE09B", "#4B0B1E", "#2B0410", "#4A0B1E", "#FFFBF2", "#F0CA86", "#2B0410", "dark"),
    AppThemeSpec("midnight_navy_amber", "الأزرق الليلي والعنبر المضيء", "#38BDF8", "#0284C7", "#7DD3FC", "#0F2752", "#06132B", "#0C1F42", "#FFFFFF", "#FDE68A", "#06132B", "dark"),
    AppThemeSpec("platinum_silver_chrome", "البلاتيني الفضي المصقول", "#64748B", "#334155", "#CBD5E1", "#E2E8F0", "#DCE2E9", "#EEF2F6", "#1E293B", "#475569", "#FFFFFF", "light"),
    AppThemeSpec("lavender_amethyst", "اللافندر والجمشت الملكي", "#6D28D9", "#4C1D95", "#A78BFA", "#E8DCF5", "#EFE7F8", "#F9F5FE", "#2E1065", "#6B21A8", "#FFFFFF", "light"),
    AppThemeSpec("imperial_gold_ivory", "الذهبي الإمبراطوري والعاج", "#C5891C", "#8C5A08", "#F4C95D", "#F4E4C0", "#E8CA82", "#FAF0D7", "#2E1A04", "#6B4411", "#FFFFFF", "light"),
    AppThemeSpec("sapphire_gold_trim", "الياقوت الأزرق والحواف الذهبية", "#E5B84B", "#A67C10", "#FDE68A", "#0D314F", "#05192D", "#0A2942", "#FFFFFF", "#F5C451", "#05192D", "dark"),
    AppThemeSpec("copper_obsidian_glow", "البرونز الداكن وتوهج النحاس", "#F97316", "#B44709", "#FDBA74", "#36181D", "#1A0B0E", "#2C1418", "#FFF7ED", "#FDBA74", "#1A0B0E", "dark"),
    AppThemeSpec("ancient_olive_gold", "الزيتوني العتيق والذهب التراثي", "#D4A438", "#8C6812", "#F6D77E", "#2D381F", "#161C0E", "#242E18", "#FAF8F0", "#DEC070", "#161C0E", "dark"),
    AppThemeSpec("deep_teal_emerald_gold", "الزمرد المحيطي والذهب", "#10B981", "#065F46", "#34D399", "#0B464D", "#03262A", "#0A3E45", "#FFFFFF", "#F3D06B", "#03262A", "dark"),
    AppThemeSpec("aqua_crystal_frost", "الأكوا الكريستالي المثلج", "#1B8CA1", "#0E6273", "#5CD2E6", "#DCF6FA", "#C8EEF4", "#F0FCFE", "#073542", "#1B5E70", "#FFFFFF", "light"),
    AppThemeSpec("dark_bronze_carbon", "البرونز الكربوني والذهب المعتق", "#E5B84B", "#9A7414", "#FBE08A", "#272A1B", "#14150E", "#212417", "#FBF9F2", "#D9B95B", "#14150E", "dark"),
    AppThemeSpec("EMERALD_YEMEN", "الزمردي التراثي", "#10B981", "#065F46", "#34D399", "#0D2B22", "#071A14", "#0E2C22", "#FFFFFF", "#A7F3D0", "#FFFFFF", "dark"),
    AppThemeSpec("royal_navy_gold", "البحري الملكي والذهب", "#E3BE57", "#A67C00", "#F6DF8E", "#1B244D", "#101633", "#1C244D", "#FFFBEB", "#E5CC82", "#0F1530", "dark"),
    AppThemeSpec("sage_olive", "المريمية الزيتونية الفاتحة", "#557C58", "#3B5B3E", "#7FA682", "#DCE5D0", "#E4EAD9", "#DCE4CF", "#1E3A24", "#4A6B50", "#FFFFFF", "light"),
    AppThemeSpec("desert_sand_gold", "الصحراوي الذهبي الدافئ", "#D4861C", "#9E5E08", "#F4B956", "#F5E7CC", "#FBF3E2", "#FFFDF8", "#2D1E0E", "#6E5233", "#FFFFFF", "light"),
    AppThemeSpec("sky_cyan_ice", "السماوي الثلجي النقي", "#0EA5B7", "#0284C7", "#5CE1E6", "#E3F6FB", "#D9F2F8", "#FFFFFF", "#083344", "#2B6275", "#FFFFFF", "light"),
    AppThemeSpec("plum_orchid", "البرقوقي واللافندر الفاخر", "#C78AF0", "#7B3FA3", "#E8C7FF", "#4B1844", "#3B0E35", "#581F50", "#FFFFFF", "#F0CEF7", "#2B0927", "dark"),
    AppThemeSpec("peach_coral_teal", "المرجاني والتيل الدافئ", "#337F83", "#20585C", "#56A8AC", "#FAD0C0", "#FCD4C4", "#F8B6A0", "#381812", "#69362B", "#FFFFFF", "light"),
    AppThemeSpec("royal_blue", "الأزرق الملكي", "#3A6BFF", "#1D4ED8", "#60A5FA", "#152244", "#090E21", "#131C38", "#FFFFFF", "#BFDBFE", "#FFFFFF", "dark"),
    AppThemeSpec("gold_black", "الأسود والذهب", "#E8B84B", "#B8860B", "#F6D77E", "#2A2415", "#0B0C10", "#171A24", "#FFFBEB", "#D4AF37", "#3A2700", "dark"),
    AppThemeSpec("royal_purple", "الأرجواني الملكي", "#9333EA", "#6B21A8", "#C084FC", "#22123B", "#0F0A1E", "#1B1233", "#FFFFFF", "#E9D5FF", "#FFFFFF", "dark"),
    AppThemeSpec("ocean", "المحيطي السيان", "#0EA5E9", "#0284C7", "#38BDF8", "#0C2B40", "#051826", "#0B283D", "#FFFFFF", "#BAE6FD", "#FFFFFF", "dark"),
    AppThemeSpec("rose_gold", "الياقوتي الفاخر", "#F43F5E", "#BE123C", "#FB7185", "#2F121E", "#1A0A12", "#2A121E", "#FFF1F2", "#FECDD3", "#FFFFFF", "dark"),
    AppThemeSpec("yemen_red", "اليمن الأحمر", "#DC2626", "#991B1B", "#EF4444", "#2B1212", "#170A0A", "#261212", "#FFFFFF", "#FECACA", "#FFFFFF", "dark"),
    AppThemeSpec("cosmic_silver", "كوزميك سيلفر", "#94A3B8", "#475569", "#E2E8F0", "#1E2430", "#0E1116", "#171B22", "#F8FAFC", "#CBD5E1", "#0F172A", "dark"),
    AppThemeSpec("mint_breeze", "النعناعي الثلجي الفاتح", "#14B8A6", "#0D9488", "#5EEAD4", "#D6F1F1", "#E8F7F7", "#FFFFFF", "#0F3D3E", "#3D6F72", "#FFFFFF", "light"),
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
    PresetPalette("🍷 العنابي الملكي والذهب", "#E5B769", "#9A6F21", "#2B0410", "#4A0B1E"),
    PresetPalette("🌌 الأزرق الليلي والعنبر", "#38BDF8", "#0284C7", "#06132B", "#0C1F42"),
    PresetPalette("🪙 البلاتيني الفضي المصقول", "#64748B", "#334155", "#DCE2E9", "#EEF2F6"),
    PresetPalette("🪻 اللافندر والجمشت الملكي", "#6D28D9", "#4C1D95", "#EFE7F8", "#F9F5FE"),
    PresetPalette("👑 الذهبي الإمبراطوري والعاج", "#C5891C", "#8C5A08", "#E8CA82", "#FAF0D7"),
    PresetPalette("💎 الياقوت الأزرق والذهب", "#E5B84B", "#A67C10", "#05192D", "#0A2942"),
    PresetPalette("🔥 البرونز الداكن والنحاس", "#F97316", "#B44709", "#1A0B0E", "#2C1418"),
    PresetPalette("🫒 الزيتوني العتيق والذهب", "#D4A438", "#8C6812", "#161C0E", "#242E18"),
    PresetPalette("🦚 الزمرد المحيطي والذهب", "#10B981", "#065F46", "#03262A", "#0A3E45"),
    PresetPalette("🧊 الأكوا الكريستالي المثلج", "#1B8CA1", "#0E6273", "#C8EEF4", "#F0FCFE"),
    PresetPalette("🏺 البرونز الكربوني المعتق", "#E5B84B", "#9A7414", "#14150E", "#212417"),
    PresetPalette("🟢 الزمردي التراثي", "#10B981", "#065F46", "#071A14", "#0E2C22"),
    PresetPalette("👑 البحري الملكي والذهب", "#E3BE57", "#A67C00", "#101633", "#1C244D"),
    PresetPalette("🌿 المريمية الزيتونية الفاتحة", "#557C58", "#3B5B3E", "#E4EAD9", "#DCE4CF"),
    PresetPalette("🏜️ الصحراوي الذهبي الدافئ", "#D4861C", "#9E5E08", "#FBF3E2", "#FFFDF8"),
    PresetPalette("🩵 السماوي الثلجي النقي", "#0EA5B7", "#0284C7", "#D9F2F8", "#FFFFFF"),
    PresetPalette("🪻 البرقوقي واللافندر الفاخر", "#C78AF0", "#7B3FA3", "#3B0E35", "#581F50"),
    PresetPalette("🪸 المرجاني والتيل الدافئ", "#337F83", "#20585C", "#FCD4C4", "#F8B6A0"),
    PresetPalette("🌌 الأزرق الملكي", "#3A6BFF", "#1D4ED8", "#090E21", "#131C38"),
    PresetPalette("✨ الأسود والذهب", "#E8B84B", "#B8860B", "#0B0C10", "#171A24"),
    PresetPalette("🟣 الأرجواني الملكي", "#9333EA", "#6B21A8", "#0F0A1E", "#1B1233"),
    PresetPalette("🌊 المحيطي السيان", "#0EA5E9", "#0284C7", "#051826", "#0B283D"),
    PresetPalette("🌹 الياقوتي الفاخر", "#F43F5E", "#BE123C", "#1A0A12", "#2A121E"),
    PresetPalette("🇾🇪 اليمن الأحمر", "#DC2626", "#991B1B", "#170A0A", "#261212"),
    PresetPalette("🪙 كوزميك سيلفر", "#94A3B8", "#475569", "#0E1116", "#171B22"),
    PresetPalette("❄️ النعناعي الثلجي الفاتح", "#14B8A6", "#0D9488", "#E8F7F7", "#FFFFFF"),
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
            val border = Color(0xFF284688)
            val tabBg = Color(0xFF0C1530)
            val tabItem = Color(0xFF93C5FD)
            VisualThemePalette(
                activeId = "royal_blue",
                primary = primary,
                primaryDark = primaryDark,
                primaryLight = primaryLight,
                secondary = primaryDark,
                background = bg,
                surface = surface,
                surfaceHighlight = Color(0xFF1C2950),
                textPrimary = text,
                textSecondary = muted,
                accent = Color(0xFF38BDF8),
                border = border,
                tint = tint,
                onPrimary = onPrimary,
                tabBg = tabBg,
                tabItem = tabItem,
                dockActive = primaryLight,
                isDark = true,
                ordersBg = Color(0xFF2563EB),
                ordersBorder = Color(0xFF60A5FA),
                ordersText = Color.White,
                bannerStart = Color(0xFF2563EB),
                bannerEnd = Color(0xFF1E3A8A),
                bannerText = Color.White,
                bannerArtTint = Color(0xFF93C5FD),
                bannerArtStyle = "SKYLINE",
                chip1Bg = Color(0xFF132248), chip1Fg = Color(0xFF6EE7B7), chip1Border = Color(0xFF10B981),
                chip2Bg = Color(0xFF132248), chip2Fg = Color(0xFF7DD3FC), chip2Border = Color(0xFF38BDF8),
                chip3Bg = Color(0xFF132248), chip3Fg = Color(0xFFFCD34D), chip3Border = Color(0xFFF59E0B),
                heroOrbBg = primary, heroOrbDark = primaryDark, heroOrbContent = Color.White, heroOrbGlow = primaryLight,
                topOrbBg = tint, topOrbIconColor = primaryLight,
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
            val bg = Color(0xFF0A0B0F)
            val surface = Color(0xFF171A24)
            val text = Color(0xFFFFFBEB)
            val muted = Color(0xFFE5C467)
            val onPrimary = Color(0xFF261800)
            val border = Color(0xFF5A481E)
            val tabBg = Color(0xFF14161F)
            val tabItem = Color(0xFFE8C568)
            VisualThemePalette(
                activeId = "gold_black",
                primary = primary,
                primaryDark = primaryDark,
                primaryLight = primaryLight,
                secondary = primaryDark,
                background = bg,
                surface = surface,
                surfaceHighlight = Color(0xFF222634),
                textPrimary = text,
                textSecondary = muted,
                accent = primary,
                border = border,
                tint = tint,
                onPrimary = onPrimary,
                tabBg = tabBg,
                tabItem = tabItem,
                dockActive = primaryLight,
                isDark = true,
                ordersBg = Color(0xFFD4A024),
                ordersBorder = primaryLight,
                ordersText = Color(0xFF1F1400),
                bannerStart = Color(0xFFE8C468),
                bannerEnd = Color(0xFFB08018),
                bannerText = Color(0xFF171206),
                bannerArtTint = Color(0xFF231B0A),
                bannerArtStyle = "SKYLINE",
                chip1Bg = Color(0xFF1C1F2B), chip1Fg = Color(0xFFF6D77E), chip1Border = Color(0xFFB8860B),
                chip2Bg = Color(0xFF1C1F2B), chip2Fg = Color(0xFFFDE68A), chip2Border = Color(0xFFD4AF37),
                chip3Bg = Color(0xFF1C1F2B), chip3Fg = Color(0xFFF6D77E), chip3Border = Color(0xFFB8860B),
                heroOrbBg = primary, heroOrbDark = primaryDark, heroOrbContent = Color(0xFF1F1400), heroOrbGlow = primaryLight,
                topOrbBg = tint, topOrbIconColor = primaryLight,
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
            val tint = Color(0xFF0E3227)
            val bg = Color(0xFF061812)
            val surface = Color(0xFF0E2C22)
            val text = Color(0xFFFFFFFF)
            val muted = Color(0xFFA7F3D0)
            val accent = Color(0xFFF59E0B)
            val border = Color(0xFF225C49)
            VisualThemePalette(
                activeId = "EMERALD_YEMEN",
                primary = primary,
                primaryDark = primaryDark,
                primaryLight = primaryLight,
                secondary = primaryDark,
                background = bg,
                surface = surface,
                surfaceHighlight = Color(0xFF143C2F),
                textPrimary = text,
                textSecondary = muted,
                accent = accent,
                border = border,
                tint = tint,
                onPrimary = Color.White,
                tabBg = Color(0xFF09231B),
                tabItem = muted,
                dockActive = primaryLight,
                isDark = true,
                ordersBg = Color(0xFFD97706),
                ordersBorder = Color(0xFFFBBF24),
                ordersText = Color.White,
                bannerStart = Color(0xFF0F7657),
                bannerEnd = Color(0xFF064E3B),
                bannerText = Color.White,
                bannerArtTint = Color(0xFFA7F3D0),
                bannerArtStyle = "SKYLINE",
                chip1Bg = Color(0xFF0D2E23), chip1Fg = Color(0xFF6EE7B7), chip1Border = Color(0xFF10B981),
                chip2Bg = Color(0xFF0D2E23), chip2Fg = Color(0xFF7DD3FC), chip2Border = Color(0xFF38BDF8),
                chip3Bg = Color(0xFF0D2E23), chip3Fg = Color(0xFFFCD34D), chip3Border = Color(0xFFF59E0B),
                heroOrbBg = primary, heroOrbDark = primaryDark, heroOrbContent = Color.White, heroOrbGlow = primaryLight,
                topOrbBg = tint, topOrbIconColor = primaryLight,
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
            val tint = Color(0xFF251442)
            val bg = Color(0xFF0F0A1E)
            val surface = Color(0xFF1C1336)
            val text = Color(0xFFFFFFFF)
            val muted = Color(0xFFE9D5FF)
            val onPrimary = Color(0xFFFFFFFF)
            val border = Color(0xFF47297A)
            val tabBg = Color(0xFF150E2B)
            val tabItem = Color(0xFFD8B4FE)
            VisualThemePalette(
                activeId = "royal_purple",
                primary = primary,
                primaryDark = primaryDark,
                primaryLight = primaryLight,
                secondary = primaryDark,
                background = bg,
                surface = surface,
                surfaceHighlight = Color(0xFF271B4B),
                textPrimary = text,
                textSecondary = muted,
                accent = Color(0xFFF43F5E),
                border = border,
                tint = tint,
                onPrimary = onPrimary,
                tabBg = tabBg,
                tabItem = tabItem,
                dockActive = primaryLight,
                isDark = true,
                ordersBg = Color(0xFF7E22CE),
                ordersBorder = primaryLight,
                ordersText = Color.White,
                bannerStart = Color(0xFF7C3AED),
                bannerEnd = Color(0xFF4C1D95),
                bannerText = Color.White,
                bannerArtTint = Color(0xFFE9D5FF),
                bannerArtStyle = "SKYLINE",
                chip1Bg = Color(0xFF1F143D), chip1Fg = Color(0xFF6EE7B7), chip1Border = Color(0xFF10B981),
                chip2Bg = Color(0xFF1F143D), chip2Fg = Color(0xFF7DD3FC), chip2Border = Color(0xFF38BDF8),
                chip3Bg = Color(0xFF1F143D), chip3Fg = Color(0xFFFDA4AF), chip3Border = Color(0xFFF43F5E),
                heroOrbBg = primary, heroOrbDark = primaryDark, heroOrbContent = Color.White, heroOrbGlow = primaryLight,
                topOrbBg = tint, topOrbIconColor = primaryLight,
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
            val tint = Color(0xFF0E3047)
            val bg = Color(0xFF051826)
            val surface = Color(0xFF0B283D)
            val text = Color(0xFFFFFFFF)
            val muted = Color(0xFFBAE6FD)
            val onPrimary = Color(0xFFFFFFFF)
            val border = Color(0xFF1B5378)
            val tabBg = Color(0xFF081F31)
            val tabItem = Color(0xFF7DD3FC)
            VisualThemePalette(
                activeId = "ocean",
                primary = primary,
                primaryDark = primaryDark,
                primaryLight = primaryLight,
                secondary = primaryDark,
                background = bg,
                surface = surface,
                surfaceHighlight = Color(0xFF123650),
                textPrimary = text,
                textSecondary = muted,
                accent = Color(0xFF22D3EE),
                border = border,
                tint = tint,
                onPrimary = onPrimary,
                tabBg = tabBg,
                tabItem = tabItem,
                dockActive = primaryLight,
                isDark = true,
                ordersBg = Color(0xFF0284C7),
                ordersBorder = Color(0xFF38BDF8),
                ordersText = Color.White,
                bannerStart = Color(0xFF0284C7),
                bannerEnd = Color(0xFF0C4A6E),
                bannerText = Color.White,
                bannerArtTint = Color(0xFFBAE6FD),
                bannerArtStyle = "WAVES",
                chip1Bg = Color(0xFF0D2E46), chip1Fg = Color(0xFF5EEAD4), chip1Border = Color(0xFF14B8A6),
                chip2Bg = Color(0xFF0D2E46), chip2Fg = Color(0xFF7DD3FC), chip2Border = Color(0xFF38BDF8),
                chip3Bg = Color(0xFF0D2E46), chip3Fg = Color(0xFFFCD34D), chip3Border = Color(0xFFF59E0B),
                heroOrbBg = primary, heroOrbDark = primaryDark, heroOrbContent = Color.White, heroOrbGlow = primaryLight,
                topOrbBg = tint, topOrbIconColor = primaryLight,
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
            val tint = Color(0xFF331422)
            val bg = Color(0xFF1A0A12)
            val surface = Color(0xFF2B1320)
            val text = Color(0xFFFFF1F2)
            val muted = Color(0xFFFECDD3)
            val onPrimary = Color(0xFFFFFFFF)
            val border = Color(0xFF5C233B)
            val tabBg = Color(0xFF210C17)
            val tabItem = Color(0xFFFDA4AF)
            VisualThemePalette(
                activeId = "rose_gold",
                primary = primary,
                primaryDark = primaryDark,
                primaryLight = primaryLight,
                secondary = primaryDark,
                background = bg,
                surface = surface,
                surfaceHighlight = Color(0xFF3B1A2B),
                textPrimary = text,
                textSecondary = muted,
                accent = Color(0xFFFDA4AF),
                border = border,
                tint = tint,
                onPrimary = onPrimary,
                tabBg = tabBg,
                tabItem = tabItem,
                dockActive = primaryLight,
                isDark = true,
                ordersBg = Color(0xFFBE123C),
                ordersBorder = Color(0xFFFB7185),
                ordersText = Color.White,
                bannerStart = Color(0xFFBE123C),
                bannerEnd = Color(0xFF881337),
                bannerText = Color.White,
                bannerArtTint = Color(0xFFFECDD3),
                bannerArtStyle = "SKYLINE",
                chip1Bg = Color(0xFF2F1423), chip1Fg = Color(0xFF6EE7B7), chip1Border = Color(0xFF10B981),
                chip2Bg = Color(0xFF2F1423), chip2Fg = Color(0xFF7DD3FC), chip2Border = Color(0xFF38BDF8),
                chip3Bg = Color(0xFF2F1423), chip3Fg = Color(0xFFFECDD3), chip3Border = Color(0xFFFB7185),
                heroOrbBg = primary, heroOrbDark = primaryDark, heroOrbContent = Color.White, heroOrbGlow = primaryLight,
                topOrbBg = tint, topOrbIconColor = primaryLight,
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
            val tint = Color(0xFF2F1414)
            val bg = Color(0xFF170A0A)
            val surface = Color(0xFF271313)
            val text = Color(0xFFFFFFFF)
            val muted = Color(0xFFFECACA)
            val onPrimary = Color(0xFFFFFFFF)
            val border = Color(0xFF572222)
            val tabBg = Color(0xFF1C0C0C)
            val tabItem = Color(0xFFFCA5A5)
            VisualThemePalette(
                activeId = "yemen_red",
                primary = primary,
                primaryDark = primaryDark,
                primaryLight = primaryLight,
                secondary = primaryDark,
                background = bg,
                surface = surface,
                surfaceHighlight = Color(0xFF361A1A),
                textPrimary = text,
                textSecondary = muted,
                accent = Color(0xFFF59E0B),
                border = border,
                tint = tint,
                onPrimary = onPrimary,
                tabBg = tabBg,
                tabItem = tabItem,
                dockActive = primaryLight,
                isDark = true,
                ordersBg = Color(0xFFB91C1C),
                ordersBorder = Color(0xFFF87171),
                ordersText = Color.White,
                bannerStart = Color(0xFFB91C1C),
                bannerEnd = Color(0xFF7F1D1D),
                bannerText = Color.White,
                bannerArtTint = Color(0xFFFEE2E2),
                bannerArtStyle = "SKYLINE",
                chip1Bg = Color(0xFF2B1414), chip1Fg = Color(0xFF6EE7B7), chip1Border = Color(0xFF10B981),
                chip2Bg = Color(0xFF2B1414), chip2Fg = Color(0xFF7DD3FC), chip2Border = Color(0xFF38BDF8),
                chip3Bg = Color(0xFF2B1414), chip3Fg = Color(0xFFFCD34D), chip3Border = Color(0xFFF59E0B),
                heroOrbBg = primary, heroOrbDark = primaryDark, heroOrbContent = Color.White, heroOrbGlow = primaryLight,
                topOrbBg = tint, topOrbIconColor = primaryLight,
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
            val primary = Color(0xFFCBD5E1)
            val primaryDark = Color(0xFF64748B)
            val primaryLight = Color(0xFFF8FAFC)
            val tint = Color(0xFF222834)
            val bg = Color(0xFF0E1116)
            val surface = Color(0xFF181D26)
            val text = Color(0xFFF8FAFC)
            val muted = Color(0xFFCBD5E1)
            val onPrimary = Color(0xFF0F172A)
            val border = Color(0xFF3A4354)
            val tabBg = Color(0xFF13171F)
            val tabItem = Color(0xFFCBD5E1)
            VisualThemePalette(
                activeId = "cosmic_silver",
                primary = primary,
                primaryDark = primaryDark,
                primaryLight = primaryLight,
                secondary = primaryDark,
                background = bg,
                surface = surface,
                surfaceHighlight = Color(0xFF242B38),
                textPrimary = text,
                textSecondary = muted,
                accent = Color(0xFF38BDF8),
                border = border,
                tint = tint,
                onPrimary = onPrimary,
                tabBg = tabBg,
                tabItem = tabItem,
                dockActive = primaryLight,
                isDark = true,
                ordersBg = Color(0xFF334155),
                ordersBorder = Color(0xFF94A3B8),
                ordersText = Color.White,
                bannerStart = Color(0xFF334155),
                bannerEnd = Color(0xFF1E293B),
                bannerText = Color.White,
                bannerArtTint = Color(0xFFE2E8F0),
                bannerArtStyle = "GEOMETRIC",
                chip1Bg = Color(0xFF1E2430), chip1Fg = Color(0xFF6EE7B7), chip1Border = Color(0xFF10B981),
                chip2Bg = Color(0xFF1E2430), chip2Fg = Color(0xFF7DD3FC), chip2Border = Color(0xFF38BDF8),
                chip3Bg = Color(0xFF1E2430), chip3Fg = Color(0xFFF8FAFC), chip3Border = Color(0xFF94A3B8),
                heroOrbBg = primaryLight, heroOrbDark = primaryDark, heroOrbContent = Color(0xFF0F172A), heroOrbGlow = primaryLight,
                topOrbBg = tint, topOrbIconColor = primaryLight,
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

        // 9. mint_breeze (النعناعي الثلجي الفاتح)
        "mint_breeze", "ice_mint", "mint_light" -> {
            val primary = Color(0xFF14B8A6)
            val primaryDark = Color(0xFF0D9488)
            val primaryLight = Color(0xFF5EEAD4)
            val tint = Color(0xFFD9F3F2)
            val bg = Color(0xFFEAF7F6)
            val surface = Color(0xFFFFFFFF)
            val text = Color(0xFF0F3D3E)
            val muted = Color(0xFF3A6C6F)
            val onPrimary = Color(0xFFFFFFFF)
            val border = Color(0xFFB5E3E1)
            val tabBg = Color(0xFFF3FBFB)
            val tabItem = Color(0xFF1A585B)
            VisualThemePalette(
                activeId = "mint_breeze",
                primary = primary,
                primaryDark = primaryDark,
                primaryLight = primaryLight,
                secondary = Color(0xFF0284C7),
                background = bg,
                surface = surface,
                surfaceHighlight = Color.White,
                textPrimary = text,
                textSecondary = muted,
                accent = Color(0xFFF97316),
                border = border,
                tint = tint,
                onPrimary = onPrimary,
                tabBg = tabBg,
                tabItem = tabItem,
                dockActive = primaryDark,
                isDark = false,
                ordersBg = Color(0xFF0D9488),
                ordersBorder = Color(0xFF0F766E),
                ordersText = Color.White,
                bannerStart = Color(0xFF7CE7DC),
                bannerEnd = Color(0xFFA9F1EA),
                bannerText = Color(0xFF0B3839),
                bannerArtTint = Color.White,
                bannerArtStyle = "WAVES",
                chip1Bg = Color(0xFF0D9488), chip1Fg = Color.White, chip1Border = Color(0xFF0F766E),
                chip2Bg = Color(0xFF0284C7), chip2Fg = Color.White, chip2Border = Color(0xFF0369A1),
                chip3Bg = Color(0xFFF97316), chip3Fg = Color.White, chip3Border = Color(0xFFEA580C),
                heroOrbBg = primary, heroOrbDark = primaryDark, heroOrbContent = Color.White, heroOrbGlow = primaryLight,
                topOrbBg = Color.White, topOrbIconColor = primaryDark,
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

        // 10. sage_olive (المريمية الزيتونية الفاتحة - مستوحى من صورة أوراق المريمية)
        "sage_olive", "sage_cream", "olive_sage" -> {
            val primary = Color(0xFF557C58)
            val primaryDark = Color(0xFF3B5B3E)
            val primaryLight = Color(0xFF83A886)
            val tint = Color(0xFFD9E3CE)
            val bg = Color(0xFFE4EAD9)
            val surface = Color(0xFFDCE4CF)
            val text = Color(0xFF1C3620)
            val muted = Color(0xFF47664C)
            val onPrimary = Color(0xFFFFFFFF)
            val border = Color(0xFFB9CCB2)
            val tabBg = Color(0xFFDCE4CF)
            val tabItem = Color(0xFF244329)
            VisualThemePalette(
                activeId = "sage_olive",
                primary = primary,
                primaryDark = primaryDark,
                primaryLight = primaryLight,
                secondary = Color(0xFF6B8E6E),
                background = bg,
                surface = surface,
                surfaceHighlight = Color(0xFFF0F4E8),
                textPrimary = text,
                textSecondary = muted,
                accent = Color(0xFFD97C38),
                border = border,
                tint = tint,
                onPrimary = onPrimary,
                tabBg = tabBg,
                tabItem = tabItem,
                dockActive = primaryDark,
                isDark = false,
                ordersBg = Color(0xFFD97C38),
                ordersBorder = Color(0xFFB96020),
                ordersText = Color.White,
                bannerStart = Color(0xFFC4D6BA),
                bannerEnd = Color(0xFFDCE7D2),
                bannerText = Color(0xFF1C3620),
                bannerArtTint = Color(0xFF5F8462),
                bannerArtStyle = "LEAVES",
                chip1Bg = Color(0xFFE7EDE0), chip1Fg = Color(0xFF1C3620), chip1Border = Color(0xFF8BA488),
                chip2Bg = Color(0xFFE7EDE0), chip2Fg = Color(0xFF1C3620), chip2Border = Color(0xFF8BA488),
                chip3Bg = Color(0xFFE7EDE0), chip3Fg = Color(0xFF1C3620), chip3Border = Color(0xFF8BA488),
                heroOrbBg = Color(0xFFDFE8D3), heroOrbDark = Color(0xFFB9C9AB), heroOrbContent = Color(0xFF223E26), heroOrbGlow = Color.White,
                topOrbBg = Color(0xFFEAEEE2), topOrbIconColor = primaryDark,
                gradientBrush = Brush.verticalGradient(listOf(Color(0xFFECF1E4), bg)),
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

        // 11. royal_navy_gold (البحري الملكي والذهب - مطابق للصورة 1)
        "royal_navy_gold", "navy_gold", "luxury_gold" -> {
            val primary = Color(0xFFE3BE57)
            val primaryDark = Color(0xFFA67C00)
            val primaryLight = Color(0xFFF6DF8E)
            val tint = Color(0xFF1D2652)
            val bg = Color(0xFF101633)
            val surface = Color(0xFF1B234A)
            val text = Color(0xFFFFFBEB)
            val muted = Color(0xFFE5CC82)
            val onPrimary = Color(0xFF101633)
            val border = Color(0xFFB38D39)
            val tabBg = Color(0xFFD5AB4E)
            val tabItem = Color(0xFF111736)
            VisualThemePalette(
                activeId = "royal_navy_gold",
                primary = primary,
                primaryDark = primaryDark,
                primaryLight = primaryLight,
                secondary = Color(0xFFB91C1C),
                background = bg,
                surface = surface,
                surfaceHighlight = Color(0xFF273266),
                textPrimary = text,
                textSecondary = muted,
                accent = Color(0xFFF5C84B),
                border = border,
                tint = tint,
                onPrimary = onPrimary,
                tabBg = tabBg,
                tabItem = tabItem,
                dockActive = Color(0xFF0A0F26),
                isDark = true,
                ordersBg = Color(0xFF202A57),
                ordersBorder = Color(0xFFD4AF37),
                ordersText = Color(0xFFF7DF90),
                bannerStart = Color(0xFFE8C66D),
                bannerEnd = Color(0xFFC29334),
                bannerText = Color(0xFF101633),
                bannerArtTint = Color(0xFF17224F),
                bannerArtStyle = "SKYLINE",
                chip1Bg = Color(0xFF1B234A), chip1Fg = Color(0xFFF7DF90), chip1Border = Color(0xFFC8A248),
                chip2Bg = Color(0xFF1B234A), chip2Fg = Color(0xFFF7DF90), chip2Border = Color(0xFFC8A248),
                chip3Bg = Color(0xFF1B234A), chip3Fg = Color(0xFFF7DF90), chip3Border = Color(0xFFC8A248),
                heroOrbBg = Color(0xFF242E60), heroOrbDark = Color(0xFF101633), heroOrbContent = Color(0xFFF6DF8E), heroOrbGlow = Color(0xFFF7DF90),
                topOrbBg = Color(0xFF1D2652), topOrbIconColor = primaryLight,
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

        // 12. petrol_cyan (الأزرق البترولي الفاخر)
        "petrol_cyan", "petrol_night", "deep_petrol" -> {
            val primary = Color(0xFF00B4D8)
            val primaryDark = Color(0xFF0077B6)
            val primaryLight = Color(0xFF48CAE4)
            val tint = Color(0xFF113850)
            val bg = Color(0xFF051C2C)
            val surface = Color(0xFF0C2D42)
            val text = Color(0xFFFFFFFF)
            val muted = Color(0xFF90E0EF)
            val onPrimary = Color(0xFFFFFFFF)
            val border = Color(0xFF1A5270)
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
                surfaceHighlight = Color(0xFF133B55),
                textPrimary = text,
                textSecondary = muted,
                accent = Color(0xFFF97316),
                border = border,
                tint = tint,
                onPrimary = onPrimary,
                tabBg = tabBg,
                tabItem = tabItem,
                dockActive = primaryLight,
                isDark = true,
                ordersBg = Color(0xFFEA580C),
                ordersBorder = Color(0xFFFB923C),
                ordersText = Color.White,
                bannerStart = Color(0xFF0088B8),
                bannerEnd = Color(0xFF073B59),
                bannerText = Color.White,
                bannerArtTint = Color(0xFF90E0EF),
                bannerArtStyle = "WAVES",
                chip1Bg = Color(0xFF0E3249), chip1Fg = Color(0xFF6EE7B7), chip1Border = Color(0xFF10B981),
                chip2Bg = Color(0xFF0E3249), chip2Fg = Color(0xFF7DD3FC), chip2Border = Color(0xFF38BDF8),
                chip3Bg = Color(0xFF0E3249), chip3Fg = Color(0xFFFDBA74), chip3Border = Color(0xFFF97316),
                heroOrbBg = primary, heroOrbDark = primaryDark, heroOrbContent = Color.White, heroOrbGlow = primaryLight,
                topOrbBg = tint, topOrbIconColor = primaryLight,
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

        // 13. emerald_peacock (الزمردي الطاووسي الداكن)
        "emerald_peacock", "peacock_teal", "peacock_dark" -> {
            val primary = Color(0xFF14B8A6)
            val primaryDark = Color(0xFF0F766E)
            val primaryLight = Color(0xFF2DD4BF)
            val tint = Color(0xFF0F3844)
            val bg = Color(0xFF041820)
            val surface = Color(0xFF0B2934)
            val text = Color(0xFFFFFFFF)
            val muted = Color(0xFF99E6DC)
            val onPrimary = Color(0xFFFFFFFF)
            val border = Color(0xFF185566)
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
                surfaceHighlight = Color(0xFF123745),
                textPrimary = text,
                textSecondary = muted,
                accent = Color(0xFFF59E0B),
                border = border,
                tint = tint,
                onPrimary = onPrimary,
                tabBg = tabBg,
                tabItem = tabItem,
                dockActive = primaryLight,
                isDark = true,
                ordersBg = Color(0xFFD97706),
                ordersBorder = Color(0xFFFBBF24),
                ordersText = Color.White,
                bannerStart = Color(0xFF0F766E),
                bannerEnd = Color(0xFF083344),
                bannerText = Color.White,
                bannerArtTint = Color(0xFF99F6E4),
                bannerArtStyle = "SKYLINE",
                chip1Bg = Color(0xFF0C2E3A), chip1Fg = Color(0xFF5EEAD4), chip1Border = Color(0xFF14B8A6),
                chip2Bg = Color(0xFF0C2E3A), chip2Fg = Color(0xFF7DD3FC), chip2Border = Color(0xFF38BDF8),
                chip3Bg = Color(0xFF0C2E3A), chip3Fg = Color(0xFFFCD34D), chip3Border = Color(0xFFF59E0B),
                heroOrbBg = primary, heroOrbDark = primaryDark, heroOrbContent = Color.White, heroOrbGlow = primaryLight,
                topOrbBg = tint, topOrbIconColor = primaryLight,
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

        // 14. desert_sand_gold (الصحراوي الذهبي الدافئ - مطابق للصورة 3 و 5)
        "desert_sand_gold", "desert_gold", "sand_gold" -> {
            val primary = Color(0xFFD4861C)
            val primaryDark = Color(0xFF9E5E08)
            val primaryLight = Color(0xFFF4B956)
            val tint = Color(0xFFF5E7CC)
            val bg = Color(0xFFFBF3E2)
            val surface = Color(0xFFFFFDF8)
            val text = Color(0xFF2D1E0E)
            val muted = Color(0xFF6E5233)
            val onPrimary = Color(0xFFFFFFFF)
            val border = Color(0xFFE3CFA9)
            val tabBg = Color(0xFFFBF2E0)
            val tabItem = Color(0xFF4A3319)
            VisualThemePalette(
                activeId = "desert_sand_gold",
                primary = primary,
                primaryDark = primaryDark,
                primaryLight = primaryLight,
                secondary = Color(0xFFBA7A22),
                background = bg,
                surface = surface,
                surfaceHighlight = Color(0xFFFFFFFF),
                textPrimary = text,
                textSecondary = muted,
                accent = Color(0xFFC6831A),
                border = border,
                tint = tint,
                onPrimary = onPrimary,
                tabBg = tabBg,
                tabItem = tabItem,
                dockActive = primaryDark,
                isDark = false,
                ordersBg = Color(0xFFD4861C),
                ordersBorder = Color(0xFFB36A0B),
                ordersText = Color.White,
                bannerStart = Color(0xFFF9E9C8),
                bannerEnd = Color(0xFFE8CE9D),
                bannerText = Color(0xFF2B1B0A),
                bannerArtTint = Color(0xFFA97A3E),
                bannerArtStyle = "DESERT_PALACE",
                chip1Bg = Color(0xFFC98C2B), chip1Fg = Color.White, chip1Border = Color(0xFFA87018),
                chip2Bg = Color(0xFFD4861C), chip2Fg = Color.White, chip2Border = Color(0xFFB36A0B),
                chip3Bg = Color(0xFFD9C096), chip3Fg = Color(0xFF2D1E0E), chip3Border = Color(0xFFB89A6A),
                heroOrbBg = Color(0xFFE59B2C), heroOrbDark = Color(0xFFB86E0B), heroOrbContent = Color.White, heroOrbGlow = Color(0xFFF4B956),
                topOrbBg = Color(0xFFFFFBF2), topOrbIconColor = primaryDark,
                gradientBrush = Brush.verticalGradient(listOf(Color(0xFFFEFAF1), Color(0xFFF3E5C8))),
                scheme = lightColorScheme(
                    primary = primary,
                    secondary = Color(0xFFBA7A22),
                    background = bg,
                    surface = surface,
                    onPrimary = onPrimary,
                    onSecondary = Color.White,
                    onBackground = text,
                    onSurface = text
                )
            )
        }

        // 15. sky_cyan_ice (السماوي الثلجي النقي - مطابق للصورة 4)
        "sky_cyan_ice", "glacial_sky", "sky_ice" -> {
            val primary = Color(0xFF0EA5B7)
            val primaryDark = Color(0xFF0284C7)
            val primaryLight = Color(0xFF5CE1E6)
            val tint = Color(0xFFE3F6FB)
            val bg = Color(0xFFD9F2F8)
            val surface = Color(0xFFFFFFFF)
            val text = Color(0xFF083344)
            val muted = Color(0xFF2B6275)
            val onPrimary = Color(0xFFFFFFFF)
            val border = Color(0xFFB6E3F0)
            val tabBg = Color(0xFFDFF4FA)
            val tabItem = Color(0xFF0E4559)
            VisualThemePalette(
                activeId = "sky_cyan_ice",
                primary = primary,
                primaryDark = primaryDark,
                primaryLight = primaryLight,
                secondary = Color(0xFF2589C9),
                background = bg,
                surface = surface,
                surfaceHighlight = Color(0xFFFFFFFF),
                textPrimary = text,
                textSecondary = muted,
                accent = Color(0xFFFF8C24),
                border = border,
                tint = tint,
                onPrimary = onPrimary,
                tabBg = tabBg,
                tabItem = tabItem,
                dockActive = primaryDark,
                isDark = false,
                ordersBg = Color(0xFFFF8C24),
                ordersBorder = Color(0xFFEA6D06),
                ordersText = Color.White,
                bannerStart = Color(0xFF6CD9EA),
                bannerEnd = Color(0xFF9EEBF5),
                bannerText = Color(0xFF073342),
                bannerArtTint = Color.White,
                bannerArtStyle = "WAVES",
                chip1Bg = Color(0xFF0EA5B7), chip1Fg = Color.White, chip1Border = Color(0xFF088999),
                chip2Bg = Color(0xFF2589C9), chip2Fg = Color.White, chip2Border = Color(0xFF1D70A6),
                chip3Bg = Color(0xFF3E83D6), chip3Fg = Color.White, chip3Border = Color(0xFF2E6AB3),
                heroOrbBg = Color(0xFF11B5CC), heroOrbDark = Color(0xFF0284C7), heroOrbContent = Color.White, heroOrbGlow = Color(0xFF7CE7F5),
                topOrbBg = Color(0xFFF3FCFE), topOrbIconColor = primaryDark,
                gradientBrush = Brush.verticalGradient(listOf(Color(0xFFEDF9FC), bg)),
                scheme = lightColorScheme(
                    primary = primary,
                    secondary = Color(0xFF2589C9),
                    background = bg,
                    surface = surface,
                    onPrimary = onPrimary,
                    onSecondary = Color.White,
                    onBackground = text,
                    onSurface = text
                )
            )
        }

        // 16. plum_orchid (البرقوقي واللافندر الفاخر - مطابق للصورة 6)
        "plum_orchid", "plum_lavender", "aubergine_orchid" -> {
            val primary = Color(0xFFC78AF0)
            val primaryDark = Color(0xFF7B3FA3)
            val primaryLight = Color(0xFFE8C7FF)
            val tint = Color(0xFF4B1844)
            val bg = Color(0xFF3B0E35)
            val surface = Color(0xFF581F50)
            val text = Color(0xFFFFFFFF)
            val muted = Color(0xFFF0CEF7)
            val onPrimary = Color(0xFF2B0927)
            val border = Color(0xFF965792)
            val tabBg = Color(0xFF7A3D73)
            val tabItem = Color(0xFFFFFFFF)
            VisualThemePalette(
                activeId = "plum_orchid",
                primary = primary,
                primaryDark = primaryDark,
                primaryLight = primaryLight,
                secondary = Color(0xFFB680D6),
                background = bg,
                surface = surface,
                surfaceHighlight = Color(0xFF6E2B64),
                textPrimary = text,
                textSecondary = muted,
                accent = Color(0xFFE0A8FF),
                border = border,
                tint = tint,
                onPrimary = onPrimary,
                tabBg = tabBg,
                tabItem = tabItem,
                dockActive = Color(0xFFFCEEFF),
                isDark = true,
                ordersBg = Color(0xFF692860),
                ordersBorder = Color(0xFFAD6EAA),
                ordersText = Color(0xFFFCEEFF),
                bannerStart = Color(0xFFB680D6),
                bannerEnd = Color(0xFFD4ABF0),
                bannerText = Color(0xFF2E092C),
                bannerArtTint = Color(0xFF5E225D),
                bannerArtStyle = "SKYLINE",
                chip1Bg = Color(0xFF4A1743), chip1Fg = Color(0xFFF8DCFF), chip1Border = Color(0xFFA565A2),
                chip2Bg = Color(0xFF4A1743), chip2Fg = Color(0xFFF8DCFF), chip2Border = Color(0xFFA565A2),
                chip3Bg = Color(0xFF4A1743), chip3Fg = Color(0xFFF8DCFF), chip3Border = Color(0xFFA565A2),
                heroOrbBg = Color(0xFFE4BDFD), heroOrbDark = Color(0xFF9E5BC9), heroOrbContent = Color(0xFF340C30), heroOrbGlow = Color(0xFFF3DCFF),
                topOrbBg = Color(0xFF612358), topOrbIconColor = Color(0xFFF6E2FF),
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

        // 17. peach_coral_teal (المرجاني والتيل الدافئ - مطابق للصورة 7)
        "peach_coral_teal", "peach_coral", "coral_teal" -> {
            val primary = Color(0xFF337F83)
            val primaryDark = Color(0xFF20585C)
            val primaryLight = Color(0xFF56A8AC)
            val tint = Color(0xFFFAD0C0)
            val bg = Color(0xFFFCD4C4)
            val surface = Color(0xFFF8B6A0)
            val text = Color(0xFF381812)
            val muted = Color(0xFF69362B)
            val onPrimary = Color(0xFFFFFFFF)
            val border = Color(0xFFEB9C84)
            val tabBg = Color(0xFFF9C3B1)
            val tabItem = Color(0xFF381812)
            VisualThemePalette(
                activeId = "peach_coral_teal",
                primary = primary,
                primaryDark = primaryDark,
                primaryLight = primaryLight,
                secondary = Color(0xFFE06B4F),
                background = bg,
                surface = surface,
                surfaceHighlight = Color(0xFFFFDCD0),
                textPrimary = text,
                textSecondary = muted,
                accent = Color(0xFFE06B4F),
                border = border,
                tint = tint,
                onPrimary = onPrimary,
                tabBg = tabBg,
                tabItem = tabItem,
                dockActive = primaryDark,
                isDark = false,
                ordersBg = Color(0xFFEE8569),
                ordersBorder = Color(0xFFD9694C),
                ordersText = Color.White,
                bannerStart = Color(0xFF4E9A9E),
                bannerEnd = Color(0xFF367B7F),
                bannerText = Color.White,
                bannerArtTint = Color(0xFFF6B9A6),
                bannerArtStyle = "SKYLINE",
                chip1Bg = Color(0xFFF7B19B), chip1Fg = Color(0xFF381812), chip1Border = Color(0xFFFFE2D6),
                chip2Bg = Color(0xFFF7B19B), chip2Fg = Color(0xFF381812), chip2Border = Color(0xFFFFE2D6),
                chip3Bg = Color(0xFFF7B19B), chip3Fg = Color(0xFF381812), chip3Border = Color(0xFFFFE2D6),
                heroOrbBg = Color(0xFF3A888C), heroOrbDark = Color(0xFF235D60), heroOrbContent = Color.White, heroOrbGlow = Color(0xFF6BC0C4),
                topOrbBg = Color(0xFF337F83), topOrbIconColor = Color.White,
                gradientBrush = Brush.verticalGradient(listOf(Color(0xFFFEE2D6), Color(0xFFF6BEAA))),
                scheme = lightColorScheme(
                    primary = primary,
                    secondary = Color(0xFFE06B4F),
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
            val surface = Color(0xFF0B0D12)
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
                surfaceHighlight = Color(0xFF151923),
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                accent = accent,
                border = Color(0xFF253248),
                tint = Color(0xFF111827),
                onPrimary = Color.White,
                tabBg = surface,
                tabItem = textSecondary,
                dockActive = Color(0xFF38BDF8),
                isDark = true,
                ordersBg = Color(0xFF0284C7),
                ordersBorder = Color(0xFF38BDF8),
                ordersText = Color.White,
                bannerStart = Color(0xFF111827),
                bannerEnd = Color(0xFF020617),
                bannerText = Color.White,
                bannerArtTint = Color(0xFF38BDF8),
                bannerArtStyle = "GEOMETRIC",
                chip1Bg = Color(0xFF0D131F), chip1Fg = Color(0xFF6EE7B7), chip1Border = Color(0xFF10B981),
                chip2Bg = Color(0xFF0D131F), chip2Fg = Color(0xFF7DD3FC), chip2Border = Color(0xFF38BDF8),
                chip3Bg = Color(0xFF0D131F), chip3Fg = Color(0xFFFCD34D), chip3Border = Color(0xFFD4A017),
                heroOrbBg = primary, heroOrbDark = Color(0xFF0284C7), heroOrbContent = Color.White, heroOrbGlow = Color(0xFF38BDF8),
                topOrbBg = Color(0xFF111827), topOrbIconColor = Color(0xFF38BDF8),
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
            val surface = Color(0xFFFBF5E8)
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
                surfaceHighlight = Color(0xFFFFFCF5),
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                accent = accent,
                border = Color(0xFFCBB696),
                tint = Color(0xFFF0E3CA),
                onPrimary = Color.White,
                tabBg = Color(0xFFEADBC0),
                tabItem = textPrimary,
                dockActive = secondary,
                isDark = false,
                ordersBg = Color(0xFFB45309),
                ordersBorder = Color(0xFF92400E),
                ordersText = Color.White,
                bannerStart = Color(0xFFEAD7B5),
                bannerEnd = Color(0xFFD4B88A),
                bannerText = Color(0xFF2B1D14),
                bannerArtTint = Color(0xFF7C4E26),
                bannerArtStyle = "DESERT_PALACE",
                chip1Bg = Color(0xFFF5E8CF), chip1Fg = Color(0xFF2B1D14), chip1Border = Color(0xFFA77A4E),
                chip2Bg = Color(0xFFF5E8CF), chip2Fg = Color(0xFF2B1D14), chip2Border = Color(0xFFA77A4E),
                chip3Bg = Color(0xFFF5E8CF), chip3Fg = Color(0xFF7C4E26), chip3Border = Color(0xFFB45309),
                heroOrbBg = primary, heroOrbDark = secondary, heroOrbContent = Color.White, heroOrbGlow = Color(0xFFD4A77A),
                topOrbBg = Color(0xFFFDF8EE), topOrbIconColor = secondary,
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
                surfaceHighlight = Color.White,
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                accent = accent,
                border = Color(0xFFCBD5E1),
                tint = Color(0xFFE2E8F0),
                onPrimary = Color.White,
                tabBg = Color(0xFFF8FAFC),
                tabItem = textSecondary,
                dockActive = primary,
                isDark = false,
                ordersBg = Color(0xFFEA580C),
                ordersBorder = Color(0xFFC2410C),
                ordersText = Color.White,
                bannerStart = Color(0xFF2563EB),
                bannerEnd = Color(0xFF1E40AF),
                bannerText = Color.White,
                bannerArtTint = Color(0xFFDBEAFE),
                bannerArtStyle = "SKYLINE",
                chip1Bg = Color(0xFF059669), chip1Fg = Color.White, chip1Border = Color(0xFF047857),
                chip2Bg = Color(0xFF0284C7), chip2Fg = Color.White, chip2Border = Color(0xFF0369A1),
                chip3Bg = Color(0xFFD97706), chip3Fg = Color.White, chip3Border = Color(0xFFB45309),
                heroOrbBg = primary, heroOrbDark = Color(0xFF172554), heroOrbContent = Color.White, heroOrbGlow = Color(0xFF60A5FA),
                topOrbBg = Color.White, topOrbIconColor = primary,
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
                surfaceHighlight = surface,
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                accent = accent,
                border = Color(0xFF1F4D3E),
                tint = background,
                onPrimary = Color.White,
                tabBg = surface,
                tabItem = textSecondary,
                dockActive = primary,
                isDark = true,
                ordersBg = accent,
                ordersBorder = primary,
                ordersText = Color.White,
                bannerStart = primary,
                bannerEnd = secondary,
                bannerText = Color.White,
                bannerArtTint = textSecondary,
                bannerArtStyle = "SKYLINE",
                heroOrbBg = primary, heroOrbDark = secondary, heroOrbContent = Color.White, heroOrbGlow = primary,
                topOrbBg = surface, topOrbIconColor = primary,
                gradientBrush = Brush.verticalGradient(listOf(surface, background)),
                scheme = darkColorScheme(primary = primary, secondary = secondary, background = background, surface = surface)
            )
        }

        // 18. midnight_navy_amber (الأزرق الليلي والعنبر المضيء - الصورة 1)
        "midnight_navy_amber" -> {
            val primary = Color(0xFF38BDF8)
            val primaryDark = Color(0xFF0284C7)
            val primaryLight = Color(0xFF7DD3FC)
            val tint = Color(0xFF0F2752)
            val bg = Color(0xFF06132B)
            val surface = Color(0xFF0C1F42)
            val text = Color(0xFFFFFFFF)
            val muted = Color(0xFFFDE68A)
            val onPrimary = Color(0xFF06132B)
            val border = Color(0xFF8C6D32)
            val tabBg = Color(0xFF071633)
            val tabItem = Color(0xFFCBD5E1)
            VisualThemePalette(
                activeId = "midnight_navy_amber",
                primary = primary,
                primaryDark = primaryDark,
                primaryLight = primaryLight,
                secondary = Color(0xFFF59E0B),
                background = bg,
                surface = surface,
                surfaceHighlight = Color(0xFF132C5C),
                textPrimary = text,
                textSecondary = muted,
                accent = Color(0xFFF97316),
                border = border,
                tint = tint,
                onPrimary = onPrimary,
                tabBg = tabBg,
                tabItem = tabItem,
                dockActive = Color(0xFFFBBF24),
                isDark = true,
                ordersBg = Color(0xFFF97316),
                ordersBorder = Color(0xFFFDBA74),
                ordersText = Color(0xFF1F0E02),
                bannerStart = Color(0xFF0E3A66),
                bannerEnd = Color(0xFF071D3D),
                bannerText = Color.White,
                bannerArtTint = Color(0xFFE2C37B),
                bannerArtStyle = "LEAVES",
                chip1Bg = Color(0xFF0E234B), chip1Fg = Color(0xFFFFFFFF), chip1Border = Color(0xFFB68F40),
                chip2Bg = Color(0xFF0E234B), chip2Fg = Color(0xFFFDE68A), chip2Border = Color(0xFFB68F40),
                chip3Bg = Color(0xFF0E234B), chip3Fg = Color(0xFFFBBF24), chip3Border = Color(0xFFB68F40),
                heroOrbBg = Color(0xFFF59E0B), heroOrbDark = Color(0xFFB45309), heroOrbContent = Color.White, heroOrbGlow = Color(0xFFFDE68A),
                topOrbBg = tint, topOrbIconColor = primaryLight,
                gradientBrush = Brush.verticalGradient(listOf(Color(0xFF081A3B), bg)),
                scheme = darkColorScheme(primary = primary, secondary = Color(0xFFF59E0B), background = bg, surface = surface, onPrimary = onPrimary, onBackground = text, onSurface = text)
            )
        }

        // 19. platinum_silver_chrome (البلاتيني الفضي المصقول - الصورة 2)
        "platinum_silver_chrome" -> {
            val primary = Color(0xFF475569)
            val primaryDark = Color(0xFF1E293B)
            val primaryLight = Color(0xFF94A3B8)
            val tint = Color(0xFFE2E8F0)
            val bg = Color(0xFFDCE2E9)
            val surface = Color(0xFFEEF2F6)
            val text = Color(0xFF1E293B)
            val muted = Color(0xFF475569)
            val onPrimary = Color(0xFFFFFFFF)
            val border = Color(0xFF94A3B8)
            val tabBg = Color(0xFFD5DCE4)
            val tabItem = Color(0xFF334155)
            VisualThemePalette(
                activeId = "platinum_silver_chrome",
                primary = primary,
                primaryDark = primaryDark,
                primaryLight = primaryLight,
                secondary = Color(0xFFC26D32),
                background = bg,
                surface = surface,
                surfaceHighlight = Color(0xFFFFFFFF),
                textPrimary = text,
                textSecondary = muted,
                accent = Color(0xFFC26D32),
                border = border,
                tint = tint,
                onPrimary = onPrimary,
                tabBg = tabBg,
                tabItem = tabItem,
                dockActive = primaryDark,
                isDark = false,
                ordersBg = Color(0xFFB8632B),
                ordersBorder = Color(0xFF8C4618),
                ordersText = Color.White,
                bannerStart = Color(0xFFCFD7E0),
                bannerEnd = Color(0xFFE5EAF0),
                bannerText = Color(0xFF1E293B),
                bannerArtTint = Color(0xFF64748B),
                bannerArtStyle = "GEOMETRIC",
                chip1Bg = Color(0xFF7B8B9C), chip1Fg = Color.White, chip1Border = Color(0xFFCBD5E1),
                chip2Bg = Color(0xFF8A99A8), chip2Fg = Color.White, chip2Border = Color(0xFFCBD5E1),
                chip3Bg = Color(0xFF7B8B9C), chip3Fg = Color.White, chip3Border = Color(0xFFCBD5E1),
                heroOrbBg = Color(0xFFE2C87B), heroOrbDark = Color(0xFFB89642), heroOrbContent = Color(0xFF1E293B), heroOrbGlow = Color(0xFFFFF3C4),
                topOrbBg = Color(0xFFE9EEF4), topOrbIconColor = primaryDark,
                gradientBrush = Brush.verticalGradient(listOf(Color(0xFFF1F5F9), bg)),
                scheme = lightColorScheme(primary = primary, secondary = Color(0xFFC26D32), background = bg, surface = surface, onPrimary = onPrimary, onBackground = text, onSurface = text)
            )
        }

        // 20. royal_burgundy_gold (العنابي الملكي والذهب - الثيم الثالث والأساسي الافتراضي)
        "royal_burgundy_gold", "burgundy_gold", "maroon_gold" -> {
            val primary = Color(0xFFE5B769)
            val primaryDark = Color(0xFF9A6F21)
            val primaryLight = Color(0xFFFCE09B)
            val tint = Color(0xFF4B0B1E)
            val bg = Color(0xFF2B0410)
            val surface = Color(0xFF4A0B1E)
            val text = Color(0xFFFFFBF2)
            val muted = Color(0xFFF0CA86)
            val onPrimary = Color(0xFF2B0410)
            val border = Color(0xFFD4A44A)
            val tabBg = Color(0xFF320513)
            val tabItem = Color(0xFFE8C88C)
            VisualThemePalette(
                activeId = "royal_burgundy_gold",
                primary = primary,
                primaryDark = primaryDark,
                primaryLight = primaryLight,
                secondary = Color(0xFFD97706),
                background = bg,
                surface = surface,
                surfaceHighlight = Color(0xFF5C1027),
                textPrimary = text,
                textSecondary = muted,
                accent = Color(0xFFF59E0B),
                border = border,
                tint = tint,
                onPrimary = onPrimary,
                tabBg = tabBg,
                tabItem = tabItem,
                dockActive = primaryLight,
                isDark = true,
                ordersBg = Color(0xFFD98218),
                ordersBorder = Color(0xFFFCD34D),
                ordersText = Color(0xFF2B0410),
                bannerStart = Color(0xFF5E0F27),
                bannerEnd = Color(0xFF360615),
                bannerText = Color(0xFFFFF8E8),
                bannerArtTint = Color(0xFFE5B769),
                bannerArtStyle = "LEAVES",
                chip1Bg = Color(0xFF43091B), chip1Fg = Color(0xFFFFF8E8), chip1Border = Color(0xFFC99B42),
                chip2Bg = Color(0xFF43091B), chip2Fg = Color(0xFFFDE68A), chip2Border = Color(0xFFC99B42),
                chip3Bg = Color(0xFF43091B), chip3Fg = Color(0xFFFCE09B), chip3Border = Color(0xFFC99B42),
                heroOrbBg = Color(0xFFB91C1C), heroOrbDark = Color(0xFF6B0A18), heroOrbContent = Color(0xFFFCE09B), heroOrbGlow = Color(0xFFF59E0B),
                topOrbBg = Color(0xFF560E23), topOrbIconColor = primaryLight,
                gradientBrush = Brush.verticalGradient(listOf(Color(0xFF3F0718), bg)),
                scheme = darkColorScheme(primary = primary, secondary = Color(0xFFF59E0B), background = bg, surface = surface, onPrimary = onPrimary, onSecondary = Color.White, onBackground = text, onSurface = text)
            )
        }

        // 21. lavender_amethyst (اللافندر والجمشت الملكي - الصورة 4)
        "lavender_amethyst" -> {
            val primary = Color(0xFF6D28D9)
            val primaryDark = Color(0xFF4C1D95)
            val primaryLight = Color(0xFFA78BFA)
            val tint = Color(0xFFE8DCF5)
            val bg = Color(0xFFEFE7F8)
            val surface = Color(0xFFF9F5FE)
            val text = Color(0xFF2E1065)
            val muted = Color(0xFF6B21A8)
            val onPrimary = Color(0xFFFFFFFF)
            val border = Color(0xFF9F7AEA)
            val tabBg = Color(0xFF431869)
            val tabItem = Color(0xFFEDE9FE)
            VisualThemePalette(
                activeId = "lavender_amethyst",
                primary = primary,
                primaryDark = primaryDark,
                primaryLight = primaryLight,
                secondary = Color(0xFFE5A93B),
                background = bg,
                surface = surface,
                surfaceHighlight = Color(0xFFFFFFFF),
                textPrimary = text,
                textSecondary = muted,
                accent = Color(0xFFE5A93B),
                border = border,
                tint = tint,
                onPrimary = onPrimary,
                tabBg = tabBg,
                tabItem = tabItem,
                dockActive = Color(0xFFFDE68A),
                isDark = false,
                ordersBg = Color(0xFFE5A93B),
                ordersBorder = Color(0xFFB47812),
                ordersText = Color(0xFF2E1065),
                bannerStart = Color(0xFFDCD0EE),
                bannerEnd = Color(0xFFEDE4F8),
                bannerText = Color(0xFF2E1065),
                bannerArtTint = Color(0xFF6D28D9),
                bannerArtStyle = "SKYLINE",
                chip1Bg = Color(0xFFF4ECFC), chip1Fg = Color(0xFF2E1065), chip1Border = Color(0xFF9F7AEA),
                chip2Bg = Color(0xFFF4ECFC), chip2Fg = Color(0xFF2E1065), chip2Border = Color(0xFF9F7AEA),
                chip3Bg = Color(0xFFF4ECFC), chip3Fg = Color(0xFF4C1D95), chip3Border = Color(0xFF9F7AEA),
                heroOrbBg = Color(0xFF6D28D9), heroOrbDark = Color(0xFF4C1D95), heroOrbContent = Color(0xFFFBBF24), heroOrbGlow = Color(0xFFA78BFA),
                topOrbBg = Color(0xFF5B21B6), topOrbIconColor = Color.White,
                gradientBrush = Brush.verticalGradient(listOf(Color(0xFFF7F2FC), bg)),
                scheme = lightColorScheme(primary = primary, secondary = Color(0xFFE5A93B), background = bg, surface = surface, onPrimary = onPrimary, onBackground = text, onSurface = text)
            )
        }

        // 22. imperial_gold_ivory (الذهبي الإمبراطوري والعاج - الصورة 5)
        "imperial_gold_ivory" -> {
            val primary = Color(0xFFC5891C)
            val primaryDark = Color(0xFF8C5A08)
            val primaryLight = Color(0xFFF4C95D)
            val tint = Color(0xFFF4E4C0)
            val bg = Color(0xFFE8CA82)
            val surface = Color(0xFFFAF0D7)
            val text = Color(0xFF2E1A04)
            val muted = Color(0xFF6B4411)
            val onPrimary = Color(0xFFFFFFFF)
            val border = Color(0xFFC9983A)
            val tabBg = Color(0xFFD6AE52)
            val tabItem = Color(0xFF3A2206)
            VisualThemePalette(
                activeId = "imperial_gold_ivory",
                primary = primary,
                primaryDark = primaryDark,
                primaryLight = primaryLight,
                secondary = Color(0xFF9E6822),
                background = bg,
                surface = surface,
                surfaceHighlight = Color(0xFFFFF8E6),
                textPrimary = text,
                textSecondary = muted,
                accent = Color(0xFF9E6822),
                border = border,
                tint = tint,
                onPrimary = onPrimary,
                tabBg = tabBg,
                tabItem = tabItem,
                dockActive = Color(0xFF2E1A04),
                isDark = false,
                ordersBg = Color(0xFF9E6822),
                ordersBorder = Color(0xFFF4C95D),
                ordersText = Color.White,
                bannerStart = Color(0xFFF6E7C3),
                bannerEnd = Color(0xFFEAD196),
                bannerText = Color(0xFF2E1A04),
                bannerArtTint = Color(0xFF9E6822),
                bannerArtStyle = "LEAVES",
                chip1Bg = Color(0xFFF7E8C6), chip1Fg = Color(0xFF2E1A04), chip1Border = Color(0xFFC9983A),
                chip2Bg = Color(0xFFF7E8C6), chip2Fg = Color(0xFF2E1A04), chip2Border = Color(0xFFC9983A),
                chip3Bg = Color(0xFFF7E8C6), chip3Fg = Color(0xFF2E1A04), chip3Border = Color(0xFFC9983A),
                heroOrbBg = Color(0xFFEAC776), heroOrbDark = Color(0xFFA87618), heroOrbContent = Color(0xFF2E1A04), heroOrbGlow = Color(0xFFFFF3C4),
                topOrbBg = Color(0xFFFDF3D8), topOrbIconColor = primaryDark,
                gradientBrush = Brush.verticalGradient(listOf(Color(0xFFF1D896), bg)),
                scheme = lightColorScheme(primary = primary, secondary = Color(0xFF9E6822), background = bg, surface = surface, onPrimary = onPrimary, onBackground = text, onSurface = text)
            )
        }

        // 23. sapphire_gold_trim (الياقوت الأزرق والحواف الذهبية - الصورة 6)
        "sapphire_gold_trim" -> {
            val primary = Color(0xFFE5B84B)
            val primaryDark = Color(0xFFA67C10)
            val primaryLight = Color(0xFFFDE68A)
            val tint = Color(0xFF0D314F)
            val bg = Color(0xFF05192D)
            val surface = Color(0xFF0A2942)
            val text = Color(0xFFFFFFFF)
            val muted = Color(0xFFF5C451)
            val onPrimary = Color(0xFF05192D)
            val border = Color(0xFFB38B32)
            val tabBg = Color(0xFF061E35)
            val tabItem = Color(0xFF93C5FD)
            VisualThemePalette(
                activeId = "sapphire_gold_trim",
                primary = primary,
                primaryDark = primaryDark,
                primaryLight = primaryLight,
                secondary = Color(0xFF0EA5E9),
                background = bg,
                surface = surface,
                surfaceHighlight = Color(0xFF103757),
                textPrimary = text,
                textSecondary = muted,
                accent = Color(0xFFEA8C1E),
                border = border,
                tint = tint,
                onPrimary = onPrimary,
                tabBg = tabBg,
                tabItem = tabItem,
                dockActive = primaryLight,
                isDark = true,
                ordersBg = Color(0xFFEA8C1E),
                ordersBorder = Color(0xFFFCD34D),
                ordersText = Color(0xFF05192D),
                bannerStart = Color(0xFF0D3859),
                bannerEnd = Color(0xFF061D33),
                bannerText = Color.White,
                bannerArtTint = Color(0xFFE5B84B),
                bannerArtStyle = "LEAVES",
                chip1Bg = Color(0xFF0B2C47), chip1Fg = Color.White, chip1Border = Color(0xFFB38B32),
                chip2Bg = Color(0xFF0B2C47), chip2Fg = Color(0xFFFDE68A), chip2Border = Color(0xFFB38B32),
                chip3Bg = Color(0xFF0B2C47), chip3Fg = Color(0xFFF5C451), chip3Border = Color(0xFFB38B32),
                heroOrbBg = Color(0xFF1D4ED8), heroOrbDark = Color(0xFF0A2347), heroOrbContent = Color(0xFFFDE68A), heroOrbGlow = Color(0xFFE5B84B),
                topOrbBg = tint, topOrbIconColor = primaryLight,
                gradientBrush = Brush.verticalGradient(listOf(Color(0xFF08223C), bg)),
                scheme = darkColorScheme(primary = primary, secondary = Color(0xFF0EA5E9), background = bg, surface = surface, onPrimary = onPrimary, onBackground = text, onSurface = text)
            )
        }

        // 24. copper_obsidian_glow (البرونز الداكن وتوهج النحاس - الصورة 7)
        "copper_obsidian_glow" -> {
            val primary = Color(0xFFF97316)
            val primaryDark = Color(0xFFB44709)
            val primaryLight = Color(0xFFFDBA74)
            val tint = Color(0xFF36181D)
            val bg = Color(0xFF1A0B0E)
            val surface = Color(0xFF2C1418)
            val text = Color(0xFFFFF7ED)
            val muted = Color(0xFFFDBA74)
            val onPrimary = Color(0xFF1A0B0E)
            val border = Color(0xFFBA6536)
            val tabBg = Color(0xFF210E12)
            val tabItem = Color(0xFFEAB38F)
            VisualThemePalette(
                activeId = "copper_obsidian_glow",
                primary = primary,
                primaryDark = primaryDark,
                primaryLight = primaryLight,
                secondary = Color(0xFFE6824B),
                background = bg,
                surface = surface,
                surfaceHighlight = Color(0xFF3C1B21),
                textPrimary = text,
                textSecondary = muted,
                accent = Color(0xFFEB8220),
                border = border,
                tint = tint,
                onPrimary = onPrimary,
                tabBg = tabBg,
                tabItem = tabItem,
                dockActive = primaryLight,
                isDark = true,
                ordersBg = Color(0xFFEB8220),
                ordersBorder = Color(0xFFFDBA74),
                ordersText = Color(0xFF1A0B0E),
                bannerStart = Color(0xFF471C22),
                bannerEnd = Color(0xFF230E12),
                bannerText = Color(0xFFFFF7ED),
                bannerArtTint = Color(0xFFFDBA74),
                bannerArtStyle = "LEAVES",
                chip1Bg = Color(0xFF2D1418), chip1Fg = Color(0xFFFFF7ED), chip1Border = Color(0xFFBA6536),
                chip2Bg = Color(0xFF2D1418), chip2Fg = Color(0xFFFDBA74), chip2Border = Color(0xFFBA6536),
                chip3Bg = Color(0xFF2D1418), chip3Fg = Color(0xFFFED7AA), chip3Border = Color(0xFFBA6536),
                heroOrbBg = Color(0xFFEA580C), heroOrbDark = Color(0xFF7C2D12), heroOrbContent = Color(0xFFFDE68A), heroOrbGlow = Color(0xFFFB923C),
                topOrbBg = tint, topOrbIconColor = primaryLight,
                gradientBrush = Brush.verticalGradient(listOf(Color(0xFF261014), bg)),
                scheme = darkColorScheme(primary = primary, secondary = Color(0xFFE6824B), background = bg, surface = surface, onPrimary = onPrimary, onBackground = text, onSurface = text)
            )
        }

        // 25. ancient_olive_gold (الزيتوني العتيق والذهب التراثي - الصورة 8)
        "ancient_olive_gold" -> {
            val primary = Color(0xFFD4A438)
            val primaryDark = Color(0xFF8C6812)
            val primaryLight = Color(0xFFF6D77E)
            val tint = Color(0xFF2D381F)
            val bg = Color(0xFF161C0E)
            val surface = Color(0xFF242E18)
            val text = Color(0xFFFAF8F0)
            val muted = Color(0xFFDEC070)
            val onPrimary = Color(0xFF161C0E)
            val border = Color(0xFFA68635)
            val tabBg = Color(0xFF1B2311)
            val tabItem = Color(0xFFD4C592)
            VisualThemePalette(
                activeId = "ancient_olive_gold",
                primary = primary,
                primaryDark = primaryDark,
                primaryLight = primaryLight,
                secondary = Color(0xFFE58C24),
                background = bg,
                surface = surface,
                surfaceHighlight = Color(0xFF324022),
                textPrimary = text,
                textSecondary = muted,
                accent = Color(0xFFE58C24),
                border = border,
                tint = tint,
                onPrimary = onPrimary,
                tabBg = tabBg,
                tabItem = tabItem,
                dockActive = primaryLight,
                isDark = true,
                ordersBg = Color(0xFFE58C24),
                ordersBorder = Color(0xFFF6D77E),
                ordersText = Color(0xFF161C0E),
                bannerStart = Color(0xFF354224),
                bannerEnd = Color(0xFF1D2613),
                bannerText = Color(0xFFFAF8F0),
                bannerArtTint = Color(0xFFD4A438),
                bannerArtStyle = "LEAVES",
                chip1Bg = Color(0xFF253019), chip1Fg = Color(0xFFFAF8F0), chip1Border = Color(0xFFA68635),
                chip2Bg = Color(0xFF253019), chip2Fg = Color(0xFFF6D77E), chip2Border = Color(0xFFA68635),
                chip3Bg = Color(0xFF253019), chip3Fg = Color(0xFFDEC070), chip3Border = Color(0xFFA68635),
                heroOrbBg = Color(0xFFD97706), heroOrbDark = Color(0xFF78350F), heroOrbContent = Color(0xFFFEF08A), heroOrbGlow = Color(0xFFF6D77E),
                topOrbBg = tint, topOrbIconColor = primaryLight,
                gradientBrush = Brush.verticalGradient(listOf(Color(0xFF212915), bg)),
                scheme = darkColorScheme(primary = primary, secondary = Color(0xFFE58C24), background = bg, surface = surface, onPrimary = onPrimary, onBackground = text, onSurface = text)
            )
        }

        // 26. deep_teal_emerald_gold (الزمرد المحيطي والذهب - الصورة 9)
        "deep_teal_emerald_gold" -> {
            val primary = Color(0xFF10B981)
            val primaryDark = Color(0xFF065F46)
            val primaryLight = Color(0xFF34D399)
            val tint = Color(0xFF0B464D)
            val bg = Color(0xFF03262A)
            val surface = Color(0xFF0A3E45)
            val text = Color(0xFFFFFFFF)
            val muted = Color(0xFFF3D06B)
            val onPrimary = Color(0xFF03262A)
            val border = Color(0xFFBFA04B)
            val tabBg = Color(0xFF053036)
            val tabItem = Color(0xFF9CE8DC)
            VisualThemePalette(
                activeId = "deep_teal_emerald_gold",
                primary = primary,
                primaryDark = primaryDark,
                primaryLight = primaryLight,
                secondary = Color(0xFFE58D25),
                background = bg,
                surface = surface,
                surfaceHighlight = Color(0xFF0E4F58),
                textPrimary = text,
                textSecondary = muted,
                accent = Color(0xFFE58D25),
                border = border,
                tint = tint,
                onPrimary = onPrimary,
                tabBg = tabBg,
                tabItem = tabItem,
                dockActive = Color(0xFFF3D06B),
                isDark = true,
                ordersBg = Color(0xFFE58D25),
                ordersBorder = Color(0xFFFDE68A),
                ordersText = Color(0xFF03262A),
                bannerStart = Color(0xFF0E535C),
                bannerEnd = Color(0xFF052E33),
                bannerText = Color.White,
                bannerArtTint = Color(0xFFD6B254),
                bannerArtStyle = "LEAVES",
                chip1Bg = Color(0xFF0A4047), chip1Fg = Color.White, chip1Border = Color(0xFFBFA04B),
                chip2Bg = Color(0xFF0A4047), chip2Fg = Color(0xFF9CE8DC), chip2Border = Color(0xFFBFA04B),
                chip3Bg = Color(0xFF0A4047), chip3Fg = Color(0xFFF3D06B), chip3Border = Color(0xFFBFA04B),
                heroOrbBg = Color(0xFF0D9488), heroOrbDark = Color(0xFF064E3B), heroOrbContent = Color(0xFFFDE68A), heroOrbGlow = Color(0xFF34D399),
                topOrbBg = tint, topOrbIconColor = Color(0xFFF3D06B),
                gradientBrush = Brush.verticalGradient(listOf(Color(0xFF05383E), bg)),
                scheme = darkColorScheme(primary = primary, secondary = Color(0xFFE58D25), background = bg, surface = surface, onPrimary = onPrimary, onBackground = text, onSurface = text)
            )
        }

        // 27. aqua_crystal_frost (الأكوا الكريستالي المثلج - الصورة 10)
        "aqua_crystal_frost" -> {
            val primary = Color(0xFF1B8CA1)
            val primaryDark = Color(0xFF0E6273)
            val primaryLight = Color(0xFF5CD2E6)
            val tint = Color(0xFFDCF6FA)
            val bg = Color(0xFFC8EEF4)
            val surface = Color(0xFFF0FCFE)
            val text = Color(0xFF073542)
            val muted = Color(0xFF1B5E70)
            val onPrimary = Color(0xFFFFFFFF)
            val border = Color(0xFF7ACCE0)
            val tabBg = Color(0xFF3792A3)
            val tabItem = Color(0xFFFFFFFF)
            VisualThemePalette(
                activeId = "aqua_crystal_frost",
                primary = primary,
                primaryDark = primaryDark,
                primaryLight = primaryLight,
                secondary = Color(0xFFEB721C),
                background = bg,
                surface = surface,
                surfaceHighlight = Color(0xFFFFFFFF),
                textPrimary = text,
                textSecondary = muted,
                accent = Color(0xFFEB721C),
                border = border,
                tint = tint,
                onPrimary = onPrimary,
                tabBg = tabBg,
                tabItem = tabItem,
                dockActive = Color(0xFFFFFFFF),
                isDark = false,
                ordersBg = Color(0xFFEB721C),
                ordersBorder = Color(0xFFFDBA74),
                ordersText = Color.White,
                bannerStart = Color(0xFF9BE1EC),
                bannerEnd = Color(0xFFC7F0F6),
                bannerText = Color(0xFF073542),
                bannerArtTint = Color(0xFF1B8CA1),
                bannerArtStyle = "LEAVES",
                chip1Bg = Color(0xFFE4F8FB), chip1Fg = Color(0xFF073542), chip1Border = Color(0xFF7ACCE0),
                chip2Bg = Color(0xFFE4F8FB), chip2Fg = Color(0xFF073542), chip2Border = Color(0xFF7ACCE0),
                chip3Bg = Color(0xFFE4F8FB), chip3Fg = Color(0xFF073542), chip3Border = Color(0xFF7ACCE0),
                heroOrbBg = Color(0xFF3CD0E8), heroOrbDark = Color(0xFF0E7490), heroOrbContent = Color.White, heroOrbGlow = Color(0xFFA5F3FC),
                topOrbBg = Color(0xFFEBF9FC), topOrbIconColor = primaryDark,
                gradientBrush = Brush.verticalGradient(listOf(Color(0xFFDDF6FA), bg)),
                scheme = lightColorScheme(primary = primary, secondary = Color(0xFFEB721C), background = bg, surface = surface, onPrimary = onPrimary, onBackground = text, onSurface = text)
            )
        }

        // 28. dark_bronze_carbon (البرونز الكربوني والذهب المعتق - الصورة 11)
        "dark_bronze_carbon" -> {
            val primary = Color(0xFFE5B84B)
            val primaryDark = Color(0xFF9A7414)
            val primaryLight = Color(0xFFFBE08A)
            val tint = Color(0xFF272A1B)
            val bg = Color(0xFF14150E)
            val surface = Color(0xFF212417)
            val text = Color(0xFFFBF9F2)
            val muted = Color(0xFFD9B95B)
            val onPrimary = Color(0xFF14150E)
            val border = Color(0xFFA38838)
            val tabBg = Color(0xFF191B12)
            val tabItem = Color(0xFFD9C99B)
            VisualThemePalette(
                activeId = "dark_bronze_carbon",
                primary = primary,
                primaryDark = primaryDark,
                primaryLight = primaryLight,
                secondary = Color(0xFFD97706),
                background = bg,
                surface = surface,
                surfaceHighlight = Color(0xFF2E3221),
                textPrimary = text,
                textSecondary = muted,
                accent = Color(0xFFF59E0B),
                border = border,
                tint = tint,
                onPrimary = onPrimary,
                tabBg = tabBg,
                tabItem = tabItem,
                dockActive = primaryLight,
                isDark = true,
                ordersBg = Color(0xFFD98218),
                ordersBorder = Color(0xFFFBE08A),
                ordersText = Color(0xFF14150E),
                bannerStart = Color(0xFF2D311F),
                bannerEnd = Color(0xFF181A11),
                bannerText = Color(0xFFFBF9F2),
                bannerArtTint = Color(0xFFE5B84B),
                bannerArtStyle = "LEAVES",
                chip1Bg = Color(0xFF222518), chip1Fg = Color(0xFFFBF9F2), chip1Border = Color(0xFFA38838),
                chip2Bg = Color(0xFF222518), chip2Fg = Color(0xFFFBE08A), chip2Border = Color(0xFFA38838),
                chip3Bg = Color(0xFF222518), chip3Fg = Color(0xFFD9B95B), chip3Border = Color(0xFFA38838),
                heroOrbBg = Color(0xFFE5B84B), heroOrbDark = Color(0xFF78570A), heroOrbContent = Color(0xFF14150E), heroOrbGlow = Color(0xFFFBE08A),
                topOrbBg = tint, topOrbIconColor = primaryLight,
                gradientBrush = Brush.verticalGradient(listOf(Color(0xFF1E2014), bg)),
                scheme = darkColorScheme(primary = primary, secondary = Color(0xFFD97706), background = bg, surface = surface, onPrimary = onPrimary, onBackground = text, onSurface = text)
            )
        }

        // Default Fallback: العنابي الملكي والذهب (الثيم الثالث الأساسي)
        else -> {
            val primary = Color(0xFFE5B769)
            val primaryDark = Color(0xFF9A6F21)
            val primaryLight = Color(0xFFFCE09B)
            val tint = Color(0xFF4B0B1E)
            val bg = Color(0xFF2B0410)
            val surface = Color(0xFF4A0B1E)
            val text = Color(0xFFFFFBF2)
            val muted = Color(0xFFF0CA86)
            val onPrimary = Color(0xFF2B0410)
            val border = Color(0xFFD4A44A)
            val tabBg = Color(0xFF320513)
            val tabItem = Color(0xFFE8C88C)
            VisualThemePalette(
                activeId = "royal_burgundy_gold",
                primary = primary,
                primaryDark = primaryDark,
                primaryLight = primaryLight,
                secondary = Color(0xFFD97706),
                background = bg,
                surface = surface,
                surfaceHighlight = Color(0xFF5C1027),
                textPrimary = text,
                textSecondary = muted,
                accent = Color(0xFFF59E0B),
                border = border,
                tint = tint,
                onPrimary = onPrimary,
                tabBg = tabBg,
                tabItem = tabItem,
                dockActive = primaryLight,
                isDark = true,
                ordersBg = Color(0xFFD98218),
                ordersBorder = Color(0xFFFCD34D),
                ordersText = Color(0xFF2B0410),
                bannerStart = Color(0xFF5E0F27),
                bannerEnd = Color(0xFF360615),
                bannerText = Color(0xFFFFF8E8),
                bannerArtTint = Color(0xFFE5B769),
                bannerArtStyle = "LEAVES",
                chip1Bg = Color(0xFF43091B), chip1Fg = Color(0xFFFFF8E8), chip1Border = Color(0xFFC99B42),
                chip2Bg = Color(0xFF43091B), chip2Fg = Color(0xFFFDE68A), chip2Border = Color(0xFFC99B42),
                chip3Bg = Color(0xFF43091B), chip3Fg = Color(0xFFFCE09B), chip3Border = Color(0xFFC99B42),
                heroOrbBg = Color(0xFFB91C1C), heroOrbDark = Color(0xFF6B0A18), heroOrbContent = Color(0xFFFCE09B), heroOrbGlow = Color(0xFFF59E0B),
                topOrbBg = Color(0xFF560E23), topOrbIconColor = primaryLight,
                gradientBrush = Brush.verticalGradient(listOf(Color(0xFF3F0718), bg)),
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

