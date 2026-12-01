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
