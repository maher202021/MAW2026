package com.serviseyem.ui.components

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serviseyem.utils.VisualThemePalette
import kotlinx.coroutines.delay
import java.util.Calendar
import kotlin.math.cos
import kotlin.math.sin

/**
 * ✨ LivingSkyAtmosphere
 * خلفية سماء تفاعلية حيّة تعكس وقت اليوم وحالة الطقس للمدينة
 * (نجوم متلألئة ليلاً، غروب دافئ، أو خيوط مطر هادئة في المدن الماطرة كـ إب وتعز).
 */
@Composable
fun LivingSkyAtmosphere(
    cityName: String,
    themeColors: VisualThemePalette,
    weatherCondition: String = "AUTO",
    modifier: Modifier = Modifier
) {
    val isLightTheme = !themeColors.isDark
    val isAmoled = themeColors.activeId == "AMOLED_BLACK"

    // Keep pure AMOLED pitch-black distraction-free
    if (isAmoled) {
        Box(modifier = modifier.background(themeColors.background))
        return
    }

    // Soft organic layered waves for bright tactile daylight themes
    if (isLightTheme) {
        Canvas(modifier = modifier.background(themeColors.background)) {
            val w = size.width
            val h = size.height
            val upperWave = Path().apply {
                moveTo(0f, h * 0.14f)
                cubicTo(w * 0.35f, h * 0.24f, w * 0.65f, h * 0.04f, w, h * 0.18f)
                lineTo(w, 0f)
                lineTo(0f, 0f)
                close()
            }
            drawPath(upperWave, themeColors.tint.copy(alpha = 0.55f))

            val lowerWave = Path().apply {
                moveTo(0f, h * 0.78f)
                cubicTo(w * 0.30f, h * 0.68f, w * 0.70f, h * 0.88f, w, h * 0.74f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(lowerWave, themeColors.tint.copy(alpha = 0.45f))
        }
        return
    }

    val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val normalizedCity = cityName.lowercase()
    val isRainyAtmosphere = when (weatherCondition.uppercase()) {
        "RAIN" -> true
        "CLEAR" -> false
        else -> (normalizedCity.contains("إب") || normalizedCity.contains("ibb")) && (hour in 14..21)
    }
    val isNight = hour >= 19 || hour < 5
    val isSunset = hour in 16..18
    val isCoastal = normalizedCity.contains("عدن") || normalizedCity.contains("الحديدة") || normalizedCity.contains("المكلا")

    val infiniteTransition = rememberInfiniteTransition(label = "sky_pulse")
    val animPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 8000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sky_phase"
    )

    val topAuraColor = when {
        isSunset -> Color(0xFFEA580C).copy(alpha = 0.14f)
        isCoastal -> Color(0xFF0284C7).copy(alpha = 0.14f)
        isNight -> Color(0xFF38BDF8).copy(alpha = 0.08f)
        else -> themeColors.accent.copy(alpha = 0.10f)
    }

    Canvas(
        modifier = modifier.background(themeColors.background)
    ) {
        // Soft atmospheric sky horizon glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(topAuraColor, Color.Transparent),
                center = Offset(size.width * 0.8f, size.height * 0.08f),
                radius = size.maxDimension * 0.55f
            ),
            center = Offset(size.width * 0.8f, size.height * 0.08f),
            radius = size.maxDimension * 0.55f
        )

        if (isNight) {
            // Subtle twinkling night stars
            val starCount = 24
            for (i in 0 until starCount) {
                val fx = ((i * 73 + 19) % 97) / 97f
                val fy = ((i * 41 + 11) % 55) / 100f
                val twinkle = 0.25f + 0.55f * ((sin((animPhase * Math.PI * 2) + i) + 1.0).toFloat() * 0.5f)
                drawCircle(
                    color = Color.White.copy(alpha = twinkle * 0.35f),
                    radius = if (i % 4 == 0) 2.2f else 1.3f,
                    center = Offset(size.width * fx, size.height * fy)
                )
            }
        }

        if (isRainyAtmosphere) {
            // Soft diagonal raindrops
            val dropCount = 18
            for (i in 0 until dropCount) {
                val fx = ((i * 59 + 13) % 93) / 93f
                val offsetProgress = (animPhase + (i * 0.13f)) % 1f
                val startX = size.width * fx
                val startY = size.height * offsetProgress
                drawLine(
                    color = Color(0xFF7DD3FC).copy(alpha = 0.16f),
                    start = Offset(startX, startY),
                    end = Offset(startX - 8f, startY + 26f),
                    strokeWidth = 1.6f
                )
            }
        }
    }
}

/**
 * 🌤️ مؤشر الحالة الجوية والتراثية للمدينة
 */
fun getCityAtmosphericBadge(cityName: String): String {
    val norm = cityName.trim()
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val timeLabel = when {
        hour in 5..11 -> "صباح مشرق"
        hour in 12..15 -> "ظهيرة دافئة"
        hour in 16..18 -> "غروب ذهبي"
        else -> "سماء ليلية هادئة"
    }
    return when {
        norm.contains("إب") -> "🌧️ إب الخضراء • $timeLabel"
        norm.contains("عدن") -> "🌊 عدن • نسيم بحري ($timeLabel)"
        norm.contains("حضرموت") || norm.contains("المكلا") -> "✨ حضرموت • $timeLabel"
        norm.contains("تعز") -> "⛰️ تعز العز • $timeLabel"
        norm.contains("الحديدة") -> "🌅 الحديدة • نسيم الساحل"
        else -> "🏔️ $norm • $timeLabel"
    }
}

/**
 * 🕊️ PoeticLoadingView
 * شاشة/بطاقة تحميل ملهمة تستبدل الدوائر الصامتة بحِكم وأمثال يمنية أصيلة عن الصنعة والأمانة.
 */
@Composable
fun PoeticLoadingView(
    modifier: Modifier = Modifier,
    customMessage: String? = null,
    accentColor: Color = Color(0xFFD4A017)
) {
    val quotes = remember {
        listOf(
            "أهلاً بك يا ضيفنا... الصنعة مالٌ واليدُ أمانة",
            "جارٍ البحث عن أنشط الأيدي العاملة والأمينة في مدينتك...",
            "مَن أتقنَ صنعته، فتح الله له أبواب الرزق والمحبة",
            "دليل خدمات اليمن... جسر الثقة بين أهل الصنعة وطالبي الخدمة",
            "خطوةٌ صادقة في العمل خيرٌ من ألفِ وعدٍ مؤجَّل"
        )
    }
    var quoteIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(3500)
            quoteIndex = (quoteIndex + 1) % quotes.size
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF1E293B).copy(alpha = 0.85f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
        tonalElevation = 4.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircularProgressIndicator(
                color = accentColor,
                strokeWidth = 3.dp,
                modifier = Modifier.size(34.dp)
            )
            AnimatedContent(
                targetState = customMessage ?: quotes[quoteIndex],
                transitionSpec = { fadeIn(tween(450)) togetherWith fadeOut(tween(450)) },
                label = "poetic_quote"
            ) { text ->
                Text(
                    text = "✨ $text",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    lineHeight = 20.sp
                )
            }
        }
    }
}

/**
 * 🏆 معيار التاج الماسي للثقة
 */
fun isDiamondCrownTier(rating: Float, reviewOrCompletedCount: Int = 0, isVip: Boolean = false): Boolean {
    return (isVip && rating >= 4.7f) || (rating >= 4.85f && reviewOrCompletedCount >= 5)
}

/**
 * 💎 HolographicTrustSeal
 * الختم الذهبي/الماسي التفاعلي للثقة: يتفاعل مع مستشعر إمالة الهاتف (Accelerometer)
 * مع بريق متموج تلقائي يعطي هيبة ومصداقية تجارية فائقة.
 */
@Composable
fun HolographicTrustSeal(
    isDiamondCrown: Boolean,
    isVip: Boolean,
    isVerified: Boolean,
    modifier: Modifier = Modifier
) {
    if (!isDiamondCrown && !isVip && !isVerified) return

    val context = LocalContext.current
    var sensorTiltX by remember { mutableFloatStateOf(0f) }

    DisposableEffect(context) {
        val sensorManager = runCatching {
            context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        }.getOrNull()
        val accel = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                val x = event?.values?.getOrNull(0) ?: return
                sensorTiltX = (x / 9.81f).coerceIn(-1f, 1f)
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        if (sensorManager != null && accel != null) {
            runCatching {
                sensorManager.registerListener(listener, accel, SensorManager.SENSOR_DELAY_UI)
            }
        }
        onDispose {
            if (sensorManager != null) {
                runCatching { sensorManager.unregisterListener(listener) }
            }
        }
    }

    val shimmerTransition = rememberInfiniteTransition(label = "holo_seal")
    val shimmerOffset by shimmerTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "holo_offset"
    )

    val label = when {
        isDiamondCrown -> "💎 التاج الماسي الموثق"
        isVip -> "👑 ختم الثقة VIP"
        else -> "🛡️ موثق ومعتمد ✓"
    }

    val paletteColors = when {
        isDiamondCrown -> listOf(Color(0xFF38BDF8), Color(0xFFFDE047), Color(0xFFA855F7), Color(0xFF38BDF8))
        isVip -> listOf(Color(0xFFF59E0B), Color(0xFFFEF08A), Color(0xFFD97706), Color(0xFFF59E0B))
        else -> listOf(Color(0xFF059669), Color(0xFF6EE7B7), Color(0xFF10B981))
    }

    val shift = (shimmerOffset + (sensorTiltX * 0.25f)) * 220f
    val holoBrush = Brush.linearGradient(
        colors = paletteColors,
        start = Offset(shift - 120f, 0f),
        end = Offset(shift + 180f, 80f)
    )

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(holoBrush)
            .border(1.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (isDiamondCrown || isVip) Color(0xFF0F172A) else Color.White,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

/**
 * 🪟 بطاقة بتأثير الزجاج المعشق التفاعلي (Dynamic Frosted Glass Surface)
 */
@Composable
fun FrostedGlassCard(
    themeColors: VisualThemePalette,
    modifier: Modifier = Modifier,
    borderColor: Color = themeColors.accent.copy(alpha = 0.4f),
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = themeColors.surface.copy(alpha = 0.88f),
        tonalElevation = 6.dp,
        shadowElevation = 4.dp,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}
