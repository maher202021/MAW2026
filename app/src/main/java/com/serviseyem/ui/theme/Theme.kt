package com.serviseyem.ui.theme

import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

// 💎 World-Class Dark Luxury Color Scheme (#0F172A background, #1E293B surface)
private val LightLuxuryColorScheme = androidx.compose.material3.darkColorScheme(
    primary = PrimaryBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF1E293B),
    onPrimaryContainer = Color.White,
    secondary = GoldShine,
    onSecondary = Color.White,
    background = Color(0xFF0F172A),
    onBackground = Color.White,
    surface = Color(0xFF1E293B),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF1E293B),
    onSurfaceVariant = Color(0xFFCBD5E1),
    outline = Color(0xFF334155),
    error = ErrorCoral
)

private val AmoledBlackColorScheme = androidx.compose.material3.darkColorScheme(
    primary = PrimaryBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF0A0A0C),
    onPrimaryContainer = Color.White,
    secondary = GoldShine,
    onSecondary = Color.Black,
    background = Color(0xFF000000),
    onBackground = Color.White,
    surface = Color(0xFF0A0A0C),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF121216),
    onSurfaceVariant = Color(0xFFCBD5E1),
    outline = Color(0xFF1E293B),
    error = ErrorCoral
)

private val SepiaHeritageColorScheme = androidx.compose.material3.lightColorScheme(
    primary = Color(0xFF8B5E34),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEADBC0),
    onPrimaryContainer = Color(0xFF2B1D14),
    secondary = Color(0xFFB45309),
    onSecondary = Color.White,
    background = Color(0xFFF5ECD7),
    onBackground = Color(0xFF2B1D14),
    surface = Color(0xFFEADBC0),
    onSurface = Color(0xFF2B1D14),
    surfaceVariant = Color(0xFFE2CFAF),
    onSurfaceVariant = Color(0xFF5D4636),
    outline = Color(0xFFCBB696),
    error = ErrorCoral
)

// 💎 Standardized 8.dp Grid Shapes
val YemenShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

private val MintBreezeColorScheme = androidx.compose.material3.lightColorScheme(
    primary = Color(0xFF14B8A6),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6F1F1),
    onPrimaryContainer = Color(0xFF0F3D3E),
    secondary = Color(0xFFF97316),
    onSecondary = Color.White,
    background = Color(0xFFE8F7F7),
    onBackground = Color(0xFF0F3D3E),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F3D3E),
    surfaceVariant = Color(0xFFD6F1F1),
    onSurfaceVariant = Color(0xFF3D6F72),
    outline = Color(0xFFBCE5E5),
    error = ErrorCoral
)

private val SageOliveColorScheme = androidx.compose.material3.lightColorScheme(
    primary = Color(0xFF557C58),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE8D6),
    onPrimaryContainer = Color(0xFF1E3A24),
    secondary = Color(0xFFD97706),
    onSecondary = Color.White,
    background = Color(0xFFE7EFE2),
    onBackground = Color(0xFF1E3A24),
    surface = Color(0xFFF7FAF4),
    onSurface = Color(0xFF1E3A24),
    surfaceVariant = Color(0xFFDCE8D6),
    onSurfaceVariant = Color(0xFF4A6B50),
    outline = Color(0xFFC4D7BF),
    error = ErrorCoral
)

private val RoyalNavyGoldColorScheme = androidx.compose.material3.darkColorScheme(
    primary = Color(0xFFE3BE57),
    onPrimary = Color(0xFF0A1D42),
    primaryContainer = Color(0xFF14387C),
    onPrimaryContainer = Color(0xFFFFFBEB),
    secondary = Color(0xFFB91C1C),
    onSecondary = Color.White,
    background = Color(0xFF071D49),
    onBackground = Color(0xFFFFFBEB),
    surface = Color(0xFF0E2C66),
    onSurface = Color(0xFFFFFBEB),
    surfaceVariant = Color(0xFF14387C),
    onSurfaceVariant = Color(0xFFE5CC82),
    outline = Color(0xFF9A7B2C),
    error = ErrorCoral
)

@Composable
fun YemenLuxuryTheme(
    darkTheme: Boolean = false,
    dynamicColor: Boolean = false,
    themeMode: String = "AUTO",
    content: @Composable () -> Unit
) {
    val scheme = when (themeMode.uppercase()) {
        "AMOLED_BLACK", "AMOLED" -> AmoledBlackColorScheme
        "SEPIA_HERITAGE", "SEPIA" -> SepiaHeritageColorScheme
        "MINT_BREEZE", "ICE_MINT", "MINT_LIGHT" -> MintBreezeColorScheme
        "SAGE_OLIVE", "SAGE_CREAM", "OLIVE_SAGE" -> SageOliveColorScheme
        "ROYAL_NAVY_GOLD", "NAVY_GOLD", "LUXURY_GOLD" -> RoyalNavyGoldColorScheme
        else -> LightLuxuryColorScheme
    }
    MaterialTheme(
        colorScheme = scheme,
        typography = YemenTypography,
        shapes = YemenShapes,
        content = content
    )
}

@Composable
fun MyApplicationTheme(content: @Composable () -> Unit) {
    YemenLuxuryTheme(content = content)
}

@Composable
fun YemenServicesTheme(content: @Composable () -> Unit) {
    YemenLuxuryTheme(content = content)
}
