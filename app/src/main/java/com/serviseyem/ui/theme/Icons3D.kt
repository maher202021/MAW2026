package com.serviseyem.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.serviseyem.utils.VisualThemePalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class Icon3DKind {
    MAPS,
    JOIN,
    NOTIFICATIONS,
    CHATS,
    ABOUT,
    BOOKINGS,
    LANG,
    ADMIN,
    HOME_ASH,
    ORDERS,
    REFRESH,
    SEARCH,
    PALETTE,
    MEDICAL,
    RESTAURANTS,
    COMMERCIAL_CENTERS,
    STORES,
    PROPERTIES,
    JOBS,
    TECHNICIANS,
    HOME_SERVICES,
    DELIVERY,
    SMART_ASSISTANT,
    URGENT_REQUEST,
    EXCLUSIVE_OFFERS,
    WALLET_FINANCE
}

enum class Icon3DFinish {
    STUDIO_VIVID,
    FROST_MINT,
    SAGE_MATTE,
    ROYAL_GOLD
}

fun resolveIcon3DFinish(themeColors: VisualThemePalette): Icon3DFinish {
    return when (themeColors.activeId.lowercase()) {
        "sage_olive" -> Icon3DFinish.SAGE_MATTE
        "royal_navy_gold", "gold_black" -> Icon3DFinish.ROYAL_GOLD
        "mint_breeze" -> Icon3DFinish.FROST_MINT
        else -> Icon3DFinish.STUDIO_VIVID
    }
}

private data class Icon3DPalette(
    val finish: Icon3DFinish,
    val primaryLight: Color,
    val primaryMid: Color,
    val primaryDark: Color,
    val accentLight: Color,
    val accentMid: Color,
    val accentDark: Color,
    val warmLight: Color,
    val warmMid: Color,
    val warmDark: Color,
    val metalLight: Color,
    val metalMid: Color,
    val metalDark: Color,
    val highlightWhite: Color,
    val groundShadow: Color
)

private fun buildIcon3DPalette(themeColors: VisualThemePalette): Icon3DPalette {
    return when (resolveIcon3DFinish(themeColors)) {
        Icon3DFinish.SAGE_MATTE -> Icon3DPalette(
            finish = Icon3DFinish.SAGE_MATTE,
            primaryLight = Color(0xFF8FB592),
            primaryMid = Color(0xFF567D59),
            primaryDark = Color(0xFF2D4830),
            accentLight = Color(0xFFA7C7A8),
            accentMid = Color(0xFF6B936E),
            accentDark = Color(0xFF3A573D),
            warmLight = Color(0xFFF3F7EE),
            warmMid = Color(0xFFD6E4CE),
            warmDark = Color(0xFF8AA887),
            metalLight = Color(0xFFF5F8F1),
            metalMid = Color(0xFFC8D8C2),
            metalDark = Color(0xFF678469),
            highlightWhite = Color(0xFFF9FCF6),
            groundShadow = Color(0xFF243B27).copy(alpha = 0.28f)
        )
        Icon3DFinish.ROYAL_GOLD -> Icon3DPalette(
            finish = Icon3DFinish.ROYAL_GOLD,
            primaryLight = Color(0xFFFFF0A8),
            primaryMid = Color(0xFFE0B443),
            primaryDark = Color(0xFF8A6108),
            accentLight = Color(0xFF60A5FA),
            accentMid = Color(0xFF1D4ED8),
            accentDark = Color(0xFF0A1D4D),
            warmLight = Color(0xFFF87171),
            warmMid = Color(0xFFDC2626),
            warmDark = Color(0xFF7F1D1D),
            metalLight = Color(0xFFFFF2B2),
            metalMid = Color(0xFFD9AE3B),
            metalDark = Color(0xFF7A5600),
            highlightWhite = Color(0xFFFFFBEB),
            groundShadow = Color(0xFF030B1D).copy(alpha = 0.45f)
        )
        Icon3DFinish.FROST_MINT -> Icon3DPalette(
            finish = Icon3DFinish.FROST_MINT,
            primaryLight = Color(0xFF7CF4E3),
            primaryMid = Color(0xFF20BFA9),
            primaryDark = Color(0xFF0B7A6C),
            accentLight = Color(0xFF93C5FD),
            accentMid = Color(0xFF38BDF8),
            accentDark = Color(0xFF0369A1),
            warmLight = Color(0xFFC4B5FD),
            warmMid = Color(0xFF9F8FEF),
            warmDark = Color(0xFF6D28D9),
            metalLight = Color(0xFFFFFFFF),
            metalMid = Color(0xFFE1F3F3),
            metalDark = Color(0xFF8BBBBB),
            highlightWhite = Color(0xFFFFFFFF),
            groundShadow = Color(0xFF0F3D3E).copy(alpha = 0.22f)
        )
        Icon3DFinish.STUDIO_VIVID -> Icon3DPalette(
            finish = Icon3DFinish.STUDIO_VIVID,
            primaryLight = themeColors.primaryLight,
            primaryMid = themeColors.primary,
            primaryDark = themeColors.primaryDark,
            accentLight = Color(0xFF7DD3FC),
            accentMid = Color(0xFF0EA5E9),
            accentDark = Color(0xFF0369A1),
            warmLight = Color(0xFFFDBA74),
            warmMid = Color(0xFFF97316),
            warmDark = Color(0xFFC2410C),
            metalLight = Color(0xFFF8FAFC),
            metalMid = Color(0xFFCBD5E1),
            metalDark = Color(0xFF475569),
            highlightWhite = Color(0xFFFFFFFF),
            groundShadow = Color.Black.copy(alpha = 0.42f)
        )
    }
}

@Composable
fun Sculpted3DIcon(
    kind: Icon3DKind,
    themeColors: VisualThemePalette,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    contentDescription: String? = null
) {
    val pal = remember(
        themeColors.activeId,
        themeColors.primary,
        themeColors.primaryLight,
        themeColors.primaryDark,
        themeColors.isDark
    ) {
        buildIcon3DPalette(themeColors)
    }

    val semModifier = if (contentDescription != null) {
        modifier
            .size(size)
            .semantics {
                this.contentDescription = contentDescription
                this.role = Role.Image
            }
    } else {
        modifier.size(size)
    }

    Canvas(modifier = semModifier) {
        when (kind) {
            Icon3DKind.MAPS -> draw3DMaps(pal)
            Icon3DKind.JOIN -> draw3DJoin(pal)
            Icon3DKind.NOTIFICATIONS -> draw3DBell(pal, isGoldBell = false)
            Icon3DKind.CHATS -> draw3DChats(pal)
            Icon3DKind.ABOUT -> draw3DAbout(pal)
            Icon3DKind.BOOKINGS -> draw3DBookings(pal)
            Icon3DKind.LANG -> draw3DGlobe(pal)
            Icon3DKind.ADMIN -> draw3DAdminLock(pal)
            Icon3DKind.HOME_ASH -> draw3DHomeShield(pal)
            Icon3DKind.ORDERS -> draw3DClipboard(pal)
            Icon3DKind.REFRESH -> draw3DRefresh(pal)
            Icon3DKind.SEARCH -> draw3DSearch(pal)
            Icon3DKind.PALETTE -> draw3DPalette(pal)
            Icon3DKind.MEDICAL -> draw3DMedical(pal)
            Icon3DKind.RESTAURANTS -> draw3DRestaurant(pal)
            Icon3DKind.COMMERCIAL_CENTERS -> draw3DTowers(pal)
            Icon3DKind.STORES -> draw3DStorefront(pal)
            Icon3DKind.PROPERTIES -> draw3DVilla(pal)
            Icon3DKind.JOBS -> draw3DBriefcase(pal)
            Icon3DKind.TECHNICIANS -> draw3DWrenchCog(pal)
            Icon3DKind.HOME_SERVICES -> draw3DSparkleClean(pal)
            Icon3DKind.DELIVERY -> draw3DDeliveryVan(pal)
            Icon3DKind.SMART_ASSISTANT -> draw3DRobotHead(pal)
            Icon3DKind.URGENT_REQUEST -> draw3DLightning(pal)
            Icon3DKind.EXCLUSIVE_OFFERS -> draw3DBell(pal, isGoldBell = true)
            Icon3DKind.WALLET_FINANCE -> draw3DWallet(pal)
        }
    }
}

private fun DrawScope.groundShadow(yRatio: Float = 0.88f, widthRatio: Float = 0.72f, color: Color) {
    val w = size.width
    val h = size.height
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(color, Color.Transparent),
            center = Offset(w * 0.5f, h * yRatio),
            radius = w * widthRatio * 0.55f
        ),
        topLeft = Offset(w * (0.5f - widthRatio / 2f), h * (yRatio - 0.06f)),
        size = Size(w * widthRatio, h * 0.13f)
    )
}

private fun DrawScope.draw3DMaps(pal: Icon3DPalette) {
    val w = size.width
    val h = size.height
    groundShadow(yRatio = 0.88f, widthRatio = 0.76f, color = pal.groundShadow)

    val topPaper = when (pal.finish) {
        Icon3DFinish.SAGE_MATTE -> Color(0xFFEAF2E3)
        Icon3DFinish.ROYAL_GOLD -> Color(0xFFFFF4C7)
        else -> Color(0xFFF3FAFD)
    }
    val midPaper = when (pal.finish) {
        Icon3DFinish.SAGE_MATTE -> Color(0xFFC3D8BC)
        Icon3DFinish.ROYAL_GOLD -> Color(0xFFE8C868)
        else -> Color(0xFFD1E8F2)
    }
    val shadePaper = when (pal.finish) {
        Icon3DFinish.SAGE_MATTE -> Color(0xFF9BB894)
        Icon3DFinish.ROYAL_GOLD -> Color(0xFFA67C10)
        else -> Color(0xFFA7CDE0)
    }

    // Left panel
    val p1 = Path().apply {
        moveTo(w * 0.10f, h * 0.36f)
        lineTo(w * 0.37f, h * 0.27f)
        lineTo(w * 0.37f, h * 0.75f)
        lineTo(w * 0.10f, h * 0.84f)
        close()
    }
    drawPath(p1, Brush.verticalGradient(listOf(topPaper, midPaper)))

    // Center shaded panel
    val p2 = Path().apply {
        moveTo(w * 0.37f, h * 0.27f)
        lineTo(w * 0.63f, h * 0.36f)
        lineTo(w * 0.63f, h * 0.84f)
        lineTo(w * 0.37f, h * 0.75f)
        close()
    }
    drawPath(p2, Brush.verticalGradient(listOf(midPaper, shadePaper)))

    // Right sunlit panel
    val p3 = Path().apply {
        moveTo(w * 0.63f, h * 0.36f)
        lineTo(w * 0.90f, h * 0.27f)
        lineTo(w * 0.90f, h * 0.75f)
        lineTo(w * 0.63f, h * 0.84f)
        close()
    }
    drawPath(p3, Brush.verticalGradient(listOf(topPaper, midPaper)))

    // Terrain road/river curve across map
    val roadColor = when (pal.finish) {
        Icon3DFinish.SAGE_MATTE -> pal.primaryMid
        Icon3DFinish.ROYAL_GOLD -> pal.accentMid
        else -> Color(0xFF38BDF8)
    }
    val road = Path().apply {
        moveTo(w * 0.14f, h * 0.66f)
        cubicTo(w * 0.32f, h * 0.48f, w * 0.56f, h * 0.70f, w * 0.86f, h * 0.45f)
    }
    drawPath(road, roadColor.copy(alpha = 0.85f), style = Stroke(width = w * 0.065f, cap = StrokeCap.Round))

    // Green terrain patch on left
    val grass = Path().apply {
        moveTo(w * 0.13f, h * 0.40f)
        lineTo(w * 0.34f, h * 0.33f)
        lineTo(w * 0.34f, h * 0.52f)
        lineTo(w * 0.13f, h * 0.58f)
        close()
    }
    drawPath(grass, pal.primaryMid.copy(alpha = 0.55f))

    // 3D Map Pin (Red/Ruby or Theme Teal/Sage)
    val pinLight = when (pal.finish) {
        Icon3DFinish.SAGE_MATTE -> pal.primaryLight
        Icon3DFinish.FROST_MINT -> Color(0xFF5EEAD4)
        Icon3DFinish.ROYAL_GOLD -> Color(0xFFF87171)
        Icon3DFinish.STUDIO_VIVID -> Color(0xFFFF6B6B)
    }
    val pinDark = when (pal.finish) {
        Icon3DFinish.SAGE_MATTE -> pal.primaryDark
        Icon3DFinish.FROST_MINT -> Color(0xFF0F766E)
        Icon3DFinish.ROYAL_GOLD -> Color(0xFF991B1B)
        Icon3DFinish.STUDIO_VIVID -> Color(0xFFB91C1C)
    }

    // Pin shadow on map
    drawOval(
        color = Color.Black.copy(alpha = 0.25f),
        topLeft = Offset(w * 0.43f, h * 0.55f),
        size = Size(w * 0.18f, h * 0.06f)
    )

    val pinCx = w * 0.50f
    val pinCy = h * 0.28f
    val pinR = w * 0.17f
    val pinPath = Path().apply {
        moveTo(pinCx, h * 0.57f)
        cubicTo(pinCx - pinR * 1.1f, h * 0.42f, pinCx - pinR * 1.15f, pinCy - pinR * 0.1f, pinCx, pinCy - pinR)
        cubicTo(pinCx + pinR * 1.15f, pinCy - pinR * 0.1f, pinCx + pinR * 1.1f, h * 0.42f, pinCx, h * 0.57f)
        close()
    }
    drawPath(
        pinPath,
        Brush.radialGradient(
            colors = listOf(pinLight, pinDark),
            center = Offset(pinCx - pinR * 0.35f, pinCy - pinR * 0.35f),
            radius = pinR * 2.2f
        )
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.92f),
        radius = pinR * 0.42f,
        center = Offset(pinCx, pinCy + pinR * 0.05f)
    )
}

private fun DrawScope.draw3DJoin(pal: Icon3DPalette) {
    val w = size.width
    val h = size.height
    groundShadow(yRatio = 0.87f, widthRatio = 0.82f, color = pal.groundShadow)

    val backLight = when (pal.finish) {
        Icon3DFinish.ROYAL_GOLD -> pal.accentLight
        Icon3DFinish.STUDIO_VIVID -> pal.warmLight
        else -> pal.accentLight
    }
    val backDark = when (pal.finish) {
        Icon3DFinish.ROYAL_GOLD -> pal.accentDark
        Icon3DFinish.STUDIO_VIVID -> pal.warmDark
        else -> pal.accentDark
    }

    fun drawPerson(cx: Float, headCy: Float, headR: Float, shoulderW: Float, shoulderH: Float, light: Color, dark: Color) {
        // Shoulders dome
        val body = Path().apply {
            moveTo(cx - shoulderW, headCy + headR + shoulderH)
            cubicTo(
                cx - shoulderW, headCy + headR * 1.15f,
                cx + shoulderW, headCy + headR * 1.15f,
                cx + shoulderW, headCy + headR + shoulderH
            )
            close()
        }
        drawPath(
            body,
            Brush.radialGradient(
                colors = listOf(light, dark),
                center = Offset(cx - shoulderW * 0.3f, headCy + headR * 1.4f),
                radius = shoulderW * 1.8f
            )
        )
        // Head sphere
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(pal.highlightWhite.copy(alpha = 0.85f), light, dark),
                center = Offset(cx - headR * 0.32f, headCy - headR * 0.32f),
                radius = headR * 1.55f
            ),
            radius = headR,
            center = Offset(cx, headCy)
        )
    }

    // Side persons behind
    drawPerson(w * 0.25f, h * 0.39f, w * 0.095f, w * 0.16f, h * 0.24f, backLight, backDark)
    drawPerson(w * 0.75f, h * 0.39f, w * 0.095f, w * 0.16f, h * 0.24f, backLight, backDark)

    // Center hero person
    drawPerson(w * 0.50f, h * 0.32f, w * 0.135f, w * 0.24f, h * 0.33f, pal.primaryLight, pal.primaryDark)
}

private fun DrawScope.draw3DBell(pal: Icon3DPalette, isGoldBell: Boolean) {
    val w = size.width
    val h = size.height
    groundShadow(yRatio = 0.89f, widthRatio = 0.65f, color = pal.groundShadow)

    val bellLight = when {
        isGoldBell || pal.finish == Icon3DFinish.ROYAL_GOLD -> Color(0xFFFFF2A6)
        pal.finish == Icon3DFinish.SAGE_MATTE -> pal.primaryLight
        pal.finish == Icon3DFinish.FROST_MINT -> Color(0xFFD8B4FE)
        else -> Color(0xFFE2E8F0)
    }
    val bellMid = when {
        isGoldBell || pal.finish == Icon3DFinish.ROYAL_GOLD -> Color(0xFFF59E0B)
        pal.finish == Icon3DFinish.SAGE_MATTE -> pal.primaryMid
        pal.finish == Icon3DFinish.FROST_MINT -> Color(0xFFA78BFA)
        else -> Color(0xFF94A3B8)
    }
    val bellDark = when {
        isGoldBell || pal.finish == Icon3DFinish.ROYAL_GOLD -> Color(0xFF92400E)
        pal.finish == Icon3DFinish.SAGE_MATTE -> pal.primaryDark
        pal.finish == Icon3DFinish.FROST_MINT -> Color(0xFF6D28D9)
        else -> Color(0xFF334155)
    }

    // Top ring
    drawCircle(
        brush = Brush.radialGradient(listOf(bellLight, bellDark)),
        radius = w * 0.075f,
        center = Offset(w * 0.50f, h * 0.17f)
    )

    // Clapper ball at bottom
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFDE68A), Color(0xFFB45309)),
            center = Offset(w * 0.48f, h * 0.77f),
            radius = w * 0.12f
        ),
        radius = w * 0.095f,
        center = Offset(w * 0.50f, h * 0.78f)
    )

    // Bell dome & flared skirt
    val bellPath = Path().apply {
        moveTo(w * 0.50f, h * 0.19f)
        cubicTo(w * 0.70f, h * 0.19f, w * 0.75f, h * 0.36f, w * 0.78f, h * 0.56f)
        lineTo(w * 0.85f, h * 0.69f)
        cubicTo(w * 0.87f, h * 0.74f, w * 0.13f, h * 0.74f, w * 0.15f, h * 0.69f)
        lineTo(w * 0.22f, h * 0.56f)
        cubicTo(w * 0.25f, h * 0.36f, w * 0.30f, h * 0.19f, w * 0.50f, h * 0.19f)
        close()
    }
    drawPath(
        bellPath,
        Brush.linearGradient(
            0.0f to bellLight,
            0.48f to bellMid,
            1.0f to bellDark,
            start = Offset(w * 0.20f, h * 0.18f),
            end = Offset(w * 0.85f, h * 0.75f)
        )
    )

    // Glossy left specular streak
    drawLine(
        color = pal.highlightWhite.copy(alpha = 0.62f),
        start = Offset(w * 0.36f, h * 0.30f),
        end = Offset(w * 0.28f, h * 0.58f),
        strokeWidth = w * 0.055f,
        cap = StrokeCap.Round
    )

    if (isGoldBell) {
        // Sound wave arcs
        drawArc(
            color = bellMid,
            startAngle = -35f,
            sweepAngle = 70f,
            useCenter = false,
            topLeft = Offset(w * 0.72f, h * 0.26f),
            size = Size(w * 0.20f, h * 0.32f),
            style = Stroke(width = w * 0.045f, cap = StrokeCap.Round)
        )
        drawArc(
            color = bellMid,
            startAngle = 145f,
            sweepAngle = 70f,
            useCenter = false,
            topLeft = Offset(w * 0.08f, h * 0.26f),
            size = Size(w * 0.20f, h * 0.32f),
            style = Stroke(width = w * 0.045f, cap = StrokeCap.Round)
        )
    }
}

private fun DrawScope.draw3DChats(pal: Icon3DPalette) {
    val w = size.width
    val h = size.height
    groundShadow(yRatio = 0.88f, widthRatio = 0.72f, color = pal.groundShadow)

    val bubbleLight = when (pal.finish) {
        Icon3DFinish.STUDIO_VIVID -> Color(0xFFF8FAFC)
        else -> pal.primaryLight
    }
    val bubbleMid = when (pal.finish) {
        Icon3DFinish.STUDIO_VIVID -> Color(0xFFCBD5E1)
        else -> pal.primaryMid
    }
    val bubbleDark = when (pal.finish) {
        Icon3DFinish.STUDIO_VIVID -> Color(0xFF64748B)
        else -> pal.primaryDark
    }

    val bubblePath = Path().apply {
        addRoundRect(
            androidx.compose.ui.geometry.RoundRect(
                left = w * 0.11f,
                top = h * 0.16f,
                right = w * 0.89f,
                bottom = h * 0.69f,
                cornerRadius = CornerRadius(w * 0.24f, w * 0.24f)
            )
        )
        moveTo(w * 0.26f, h * 0.66f)
        lineTo(w * 0.19f, h * 0.84f)
        lineTo(w * 0.44f, h * 0.68f)
        close()
    }
    drawPath(
        bubblePath,
        Brush.radialGradient(
            colors = listOf(bubbleLight, bubbleMid, bubbleDark),
            center = Offset(w * 0.34f, h * 0.28f),
            radius = w * 0.85f
        )
    )

    // 3 Embossed 3D Dots
    val dotColor = if (pal.finish == Icon3DFinish.STUDIO_VIVID) Color(0xFF0F172A) else pal.highlightWhite
    val dotY = h * 0.425f
    listOf(0.32f, 0.50f, 0.68f).forEach { xRatio ->
        drawCircle(
            color = Color.Black.copy(alpha = 0.18f),
            radius = w * 0.052f,
            center = Offset(w * xRatio, dotY + h * 0.015f)
        )
        drawCircle(
            color = dotColor,
            radius = w * 0.050f,
            center = Offset(w * xRatio, dotY)
        )
    }
}

private fun DrawScope.draw3DAbout(pal: Icon3DPalette) {
    val w = size.width
    val h = size.height
    groundShadow(yRatio = 0.90f, widthRatio = 0.66f, color = pal.groundShadow)

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(pal.highlightWhite.copy(alpha = 0.7f), pal.primaryLight, pal.primaryMid, pal.primaryDark),
            center = Offset(w * 0.35f, h * 0.30f),
            radius = w * 0.62f
        ),
        radius = w * 0.38f,
        center = Offset(w * 0.50f, h * 0.48f)
    )
    // Crisp "i" dot & bar
    drawCircle(color = pal.highlightWhite, radius = w * 0.058f, center = Offset(w * 0.50f, h * 0.32f))
    drawRoundRect(
        color = pal.highlightWhite,
        topLeft = Offset(w * 0.45f, h * 0.43f),
        size = Size(w * 0.10f, h * 0.25f),
        cornerRadius = CornerRadius(w * 0.05f, w * 0.05f)
    )
}

private fun DrawScope.draw3DBookings(pal: Icon3DPalette) {
    val w = size.width
    val h = size.height
    groundShadow(yRatio = 0.90f, widthRatio = 0.74f, color = pal.groundShadow)

    // Bottom 3D depth lip
    drawRoundRect(
        color = pal.metalDark,
        topLeft = Offset(w * 0.14f, h * 0.26f),
        size = Size(w * 0.72f, h * 0.58f),
        cornerRadius = CornerRadius(w * 0.14f, w * 0.14f)
    )
    // Main calendar card face
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(pal.metalLight, pal.metalMid)),
        topLeft = Offset(w * 0.14f, h * 0.22f),
        size = Size(w * 0.72f, h * 0.57f),
        cornerRadius = CornerRadius(w * 0.14f, w * 0.14f)
    )
    // Colored top header band
    val headerPath = Path().apply {
        addRoundRect(
            androidx.compose.ui.geometry.RoundRect(
                left = w * 0.14f,
                top = h * 0.22f,
                right = w * 0.86f,
                bottom = h * 0.39f,
                topLeftCornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
                topRightCornerRadius = CornerRadius(w * 0.14f, w * 0.14f)
            )
        )
    }
    drawPath(headerPath, Brush.horizontalGradient(listOf(pal.primaryLight, pal.primaryDark)))

    // Twin metallic rings
    listOf(0.33f, 0.67f).forEach { rx ->
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(pal.highlightWhite, pal.metalDark)),
            topLeft = Offset(w * rx - w * 0.045f, h * 0.12f),
            size = Size(w * 0.09f, h * 0.17f),
            cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
        )
    }

    // Embossed 3x2 date dots
    val dotCol = pal.primaryDark.copy(alpha = 0.85f)
    listOf(0.49f, 0.64f).forEach { ry ->
        listOf(0.30f, 0.50f, 0.70f).forEach { rx ->
            drawRoundRect(
                color = dotCol,
                topLeft = Offset(w * rx - w * 0.05f, h * ry),
                size = Size(w * 0.10f, h * 0.08f),
                cornerRadius = CornerRadius(w * 0.025f, w * 0.025f)
            )
        }
    }
}

private fun DrawScope.draw3DGlobe(pal: Icon3DPalette) {
    val w = size.width
    val h = size.height
    groundShadow(yRatio = 0.90f, widthRatio = 0.66f, color = pal.groundShadow)

    val cx = w * 0.50f
    val cy = h * 0.48f
    val r = w * 0.37f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(pal.highlightWhite.copy(alpha = 0.55f), pal.accentLight, pal.primaryMid, pal.primaryDark),
            center = Offset(cx - r * 0.35f, cy - r * 0.35f),
            radius = r * 1.7f
        ),
        radius = r,
        center = Offset(cx, cy)
    )
    val lineColor = pal.highlightWhite.copy(alpha = 0.85f)
    val stroke = Stroke(width = w * 0.042f)
    drawCircle(color = lineColor, radius = r, center = Offset(cx, cy), style = stroke)
    drawOval(
        color = lineColor,
        topLeft = Offset(cx - r * 0.48f, cy - r),
        size = Size(r * 0.96f, r * 2f),
        style = stroke
    )
    drawLine(color = lineColor, start = Offset(cx - r, cy), end = Offset(cx + r, cy), strokeWidth = w * 0.042f)
    drawLine(color = lineColor, start = Offset(cx - r * 0.84f, cy - r * 0.46f), end = Offset(cx + r * 0.84f, cy - r * 0.46f), strokeWidth = w * 0.036f)
    drawLine(color = lineColor, start = Offset(cx - r * 0.84f, cy + r * 0.46f), end = Offset(cx + r * 0.84f, cy + r * 0.46f), strokeWidth = w * 0.036f)
}

private fun DrawScope.draw3DAdminLock(pal: Icon3DPalette) {
    val w = size.width
    val h = size.height
    groundShadow(yRatio = 0.90f, widthRatio = 0.66f, color = pal.groundShadow)

    // Metallic shackle
    drawArc(
        brush = Brush.horizontalGradient(listOf(pal.metalLight, pal.metalDark)),
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(w * 0.30f, h * 0.14f),
        size = Size(w * 0.40f, h * 0.42f),
        style = Stroke(width = w * 0.095f, cap = StrokeCap.Round)
    )
    // Extruded shadow body
    drawRoundRect(
        color = pal.primaryDark,
        topLeft = Offset(w * 0.21f, h * 0.42f),
        size = Size(w * 0.58f, h * 0.42f),
        cornerRadius = CornerRadius(w * 0.12f, w * 0.12f)
    )
    // Front lock body
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(pal.primaryLight, pal.primaryMid, pal.primaryDark),
            start = Offset(w * 0.20f, h * 0.38f),
            end = Offset(w * 0.80f, h * 0.82f)
        ),
        topLeft = Offset(w * 0.21f, h * 0.38f),
        size = Size(w * 0.58f, h * 0.42f),
        cornerRadius = CornerRadius(w * 0.12f, w * 0.12f)
    )
    // Keyhole
    drawCircle(color = Color.Black.copy(alpha = 0.45f), radius = w * 0.06f, center = Offset(w * 0.50f, h * 0.55f))
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.45f),
        topLeft = Offset(w * 0.47f, h * 0.56f),
        size = Size(w * 0.06f, h * 0.14f),
        cornerRadius = CornerRadius(w * 0.03f, w * 0.03f)
    )
}

private fun DrawScope.draw3DHomeShield(pal: Icon3DPalette) {
    val w = size.width
    val h = size.height
    if (pal.finish == Icon3DFinish.SAGE_MATTE || pal.finish == Icon3DFinish.ROYAL_GOLD) {
        // 3D Sculpted Heraldic Shield matching Screenshots 2 & 3
        val shield = Path().apply {
            moveTo(w * 0.50f, h * 0.10f)
            lineTo(w * 0.85f, h * 0.22f)
            cubicTo(w * 0.86f, h * 0.58f, w * 0.68f, h * 0.78f, w * 0.50f, h * 0.90f)
            cubicTo(w * 0.32f, h * 0.78f, w * 0.14f, h * 0.58f, w * 0.15f, h * 0.22f)
            close()
        }
        drawPath(shield, Brush.linearGradient(listOf(pal.metalLight, pal.metalDark)))
        val inner = Path().apply {
            moveTo(w * 0.50f, h * 0.19f)
            lineTo(w * 0.76f, h * 0.28f)
            cubicTo(w * 0.76f, h * 0.55f, w * 0.62f, h * 0.70f, w * 0.50f, h * 0.80f)
            cubicTo(w * 0.38f, h * 0.70f, w * 0.24f, h * 0.55f, w * 0.24f, h * 0.28f)
            close()
        }
        drawPath(inner, Brush.radialGradient(listOf(pal.accentLight, pal.accentDark)))
        // Crisp 3D checkmark
        val check = Path().apply {
            moveTo(w * 0.35f, h * 0.50f)
            lineTo(w * 0.46f, h * 0.62f)
            lineTo(w * 0.67f, h * 0.38f)
        }
        drawPath(check, pal.highlightWhite, style = Stroke(width = w * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    } else {
        // Sculpted 3D White Home House matching Screenshots 4 & 5
        val roof = Path().apply {
            moveTo(w * 0.50f, h * 0.12f)
            lineTo(w * 0.88f, h * 0.46f)
            lineTo(w * 0.78f, h * 0.46f)
            lineTo(w * 0.78f, h * 0.84f)
            lineTo(w * 0.58f, h * 0.84f)
            lineTo(w * 0.58f, h * 0.60f)
            lineTo(w * 0.42f, h * 0.60f)
            lineTo(w * 0.42f, h * 0.84f)
            lineTo(w * 0.22f, h * 0.84f)
            lineTo(w * 0.22f, h * 0.46f)
            lineTo(w * 0.12f, h * 0.46f)
            close()
        }
        drawPath(roof, Brush.verticalGradient(listOf(Color.White, Color(0xFFE2E8F0))))
    }
}

private fun DrawScope.draw3DClipboard(pal: Icon3DPalette) {
    val w = size.width
    val h = size.height
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(pal.highlightWhite, pal.metalMid)),
        topLeft = Offset(w * 0.20f, h * 0.18f),
        size = Size(w * 0.60f, h * 0.72f),
        cornerRadius = CornerRadius(w * 0.12f, w * 0.12f)
    )
    drawRoundRect(
        brush = Brush.horizontalGradient(listOf(pal.warmLight, pal.warmDark)),
        topLeft = Offset(w * 0.34f, h * 0.10f),
        size = Size(w * 0.32f, h * 0.14f),
        cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
    )
    listOf(0.40f, 0.55f, 0.70f).forEach { ly ->
        drawLine(
            color = pal.primaryDark,
            start = Offset(w * 0.32f, h * ly),
            end = Offset(w * 0.68f, h * ly),
            strokeWidth = w * 0.065f,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.draw3DRefresh(pal: Icon3DPalette) {
    val w = size.width
    val h = size.height
    val brush = Brush.linearGradient(listOf(pal.primaryLight, pal.primaryDark))
    drawArc(
        brush = brush,
        startAngle = 25f,
        sweepAngle = 285f,
        useCenter = false,
        topLeft = Offset(w * 0.18f, h * 0.18f),
        size = Size(w * 0.64f, h * 0.64f),
        style = Stroke(width = w * 0.11f, cap = StrokeCap.Round)
    )
    val arrow = Path().apply {
        moveTo(w * 0.80f, h * 0.18f)
        lineTo(w * 0.84f, h * 0.40f)
        lineTo(w * 0.62f, h * 0.36f)
        close()
    }
    drawPath(arrow, pal.primaryLight)
}

private fun DrawScope.draw3DSearch(pal: Icon3DPalette) {
    val w = size.width
    val h = size.height
    // Handle
    drawLine(
        brush = Brush.linearGradient(listOf(pal.primaryLight, pal.primaryDark)),
        start = Offset(w * 0.58f, h * 0.58f),
        end = Offset(w * 0.84f, h * 0.84f),
        strokeWidth = w * 0.13f,
        cap = StrokeCap.Round
    )
    // Lens glass tint
    drawCircle(
        brush = Brush.radialGradient(listOf(pal.highlightWhite.copy(alpha = 0.55f), pal.primaryLight.copy(alpha = 0.25f))),
        radius = w * 0.27f,
        center = Offset(w * 0.42f, h * 0.42f)
    )
    // Rim
    drawCircle(
        brush = Brush.linearGradient(listOf(pal.primaryLight, pal.primaryDark)),
        radius = w * 0.27f,
        center = Offset(w * 0.42f, h * 0.42f),
        style = Stroke(width = w * 0.10f)
    )
}

private fun DrawScope.draw3DPalette(pal: Icon3DPalette) {
    val w = size.width
    val h = size.height
    groundShadow(yRatio = 0.88f, widthRatio = 0.72f, color = pal.groundShadow)
    drawCircle(
        brush = Brush.radialGradient(listOf(pal.metalLight, pal.metalMid, pal.metalDark)),
        radius = w * 0.36f,
        center = Offset(w * 0.50f, h * 0.48f)
    )
    drawCircle(color = Color(0xFFEF4444), radius = w * 0.085f, center = Offset(w * 0.38f, h * 0.32f))
    drawCircle(color = Color(0xFFF59E0B), radius = w * 0.085f, center = Offset(w * 0.58f, h * 0.29f))
    drawCircle(color = Color(0xFF10B981), radius = w * 0.085f, center = Offset(w * 0.69f, h * 0.46f))
    drawCircle(color = Color(0xFF3B82F6), radius = w * 0.085f, center = Offset(w * 0.56f, h * 0.65f))
    drawCircle(color = pal.primaryDark, radius = w * 0.08f, center = Offset(w * 0.35f, h * 0.58f))
}

private fun DrawScope.draw3DMedical(pal: Icon3DPalette) {
    val w = size.width
    val h = size.height
    groundShadow(yRatio = 0.90f, widthRatio = 0.80f, color = pal.groundShadow)

    if (pal.finish == Icon3DFinish.ROYAL_GOLD) {
        // Faceted Ruby & Gold 3D Medical Cross on Gold Pedestal (Screenshot 3)
        drawRoundRect(
            brush = Brush.horizontalGradient(listOf(pal.metalLight, pal.metalDark)),
            topLeft = Offset(w * 0.22f, h * 0.74f),
            size = Size(w * 0.56f, h * 0.12f),
            cornerRadius = CornerRadius(w * 0.05f, w * 0.05f)
        )
        val crossBrush = Brush.linearGradient(listOf(Color(0xFFF87171), Color(0xFFB91C1C)))
        drawRoundRect(brush = crossBrush, topLeft = Offset(w * 0.38f, h * 0.14f), size = Size(w * 0.24f, h * 0.64f), cornerRadius = CornerRadius(w * 0.06f, w * 0.06f))
        drawRoundRect(brush = crossBrush, topLeft = Offset(w * 0.18f, h * 0.34f), size = Size(w * 0.64f, h * 0.24f), cornerRadius = CornerRadius(w * 0.06f, w * 0.06f))
        return
    }

    // 3D Hospital Building (Screenshots 2, 4, 5)
    val bldgLight = if (pal.finish == Icon3DFinish.SAGE_MATTE) pal.warmLight else Color(0xFFF8FAFC)
    val bldgShade = if (pal.finish == Icon3DFinish.SAGE_MATTE) pal.warmDark else Color(0xFF94A3B8)

    // Side wings
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(bldgLight, bldgShade)),
        topLeft = Offset(w * 0.10f, h * 0.42f),
        size = Size(w * 0.80f, h * 0.44f),
        cornerRadius = CornerRadius(w * 0.07f, w * 0.07f)
    )
    // Center tall block
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(pal.highlightWhite, bldgLight, bldgShade)),
        topLeft = Offset(w * 0.28f, h * 0.22f),
        size = Size(w * 0.44f, h * 0.64f),
        cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
    )
    // Red/Teal rooftop cross badge
    val crossCol = when (pal.finish) {
        Icon3DFinish.SAGE_MATTE -> pal.primaryMid
        Icon3DFinish.FROST_MINT -> Color(0xFF0EA5E9)
        else -> Color(0xFFEF4444)
    }
    drawRoundRect(color = crossCol, topLeft = Offset(w * 0.46f, h * 0.28f), size = Size(w * 0.08f, h * 0.22f), cornerRadius = CornerRadius(w * 0.02f, w * 0.02f))
    drawRoundRect(color = crossCol, topLeft = Offset(w * 0.39f, h * 0.35f), size = Size(w * 0.22f, h * 0.08f), cornerRadius = CornerRadius(w * 0.02f, w * 0.02f))

    // Windows & glass entrance
    val winCol = if (pal.finish == Icon3DFinish.SAGE_MATTE) pal.primaryDark else Color(0xFF38BDF8)
    listOf(0.17f, 0.74f).forEach { wx ->
        drawRoundRect(color = winCol, topLeft = Offset(w * wx, h * 0.50f), size = Size(w * 0.09f, h * 0.10f), cornerRadius = CornerRadius(w * 0.02f, w * 0.02f))
        drawRoundRect(color = winCol, topLeft = Offset(w * wx, h * 0.65f), size = Size(w * 0.09f, h * 0.10f), cornerRadius = CornerRadius(w * 0.02f, w * 0.02f))
    }
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(winCol, pal.primaryDark)),
        topLeft = Offset(w * 0.41f, h * 0.63f),
        size = Size(w * 0.18f, h * 0.23f),
        cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
    )
}

private fun DrawScope.draw3DRestaurant(pal: Icon3DPalette) {
    val w = size.width
    val h = size.height
    groundShadow(yRatio = 0.89f, widthRatio = 0.82f, color = pal.groundShadow)

    val domeLight = when (pal.finish) {
        Icon3DFinish.SAGE_MATTE -> pal.primaryLight
        Icon3DFinish.ROYAL_GOLD -> Color(0xFFFFF3B0)
        else -> Color(0xFFF8FAFC)
    }
    val domeDark = when (pal.finish) {
        Icon3DFinish.SAGE_MATTE -> pal.primaryDark
        Icon3DFinish.ROYAL_GOLD -> Color(0xFF9A6B0A)
        else -> Color(0xFF64748B)
    }

    // Flanking fork (left) and spoon (right)
    val utensilCol = if (pal.finish == Icon3DFinish.SAGE_MATTE) pal.primaryDark else pal.metalMid
    drawLine(utensilCol, Offset(w * 0.16f, h * 0.36f), Offset(w * 0.16f, h * 0.78f), strokeWidth = w * 0.055f, cap = StrokeCap.Round)
    drawLine(utensilCol, Offset(w * 0.12f, h * 0.28f), Offset(w * 0.12f, h * 0.42f), strokeWidth = w * 0.03f, cap = StrokeCap.Round)
    drawLine(utensilCol, Offset(w * 0.20f, h * 0.28f), Offset(w * 0.20f, h * 0.42f), strokeWidth = w * 0.03f, cap = StrokeCap.Round)

    drawLine(utensilCol, Offset(w * 0.84f, h * 0.42f), Offset(w * 0.84f, h * 0.78f), strokeWidth = w * 0.055f, cap = StrokeCap.Round)
    drawOval(color = utensilCol, topLeft = Offset(w * 0.78f, h * 0.26f), size = Size(w * 0.12f, h * 0.18f))

    // Top knob
    drawCircle(
        brush = Brush.radialGradient(listOf(domeLight, domeDark)),
        radius = w * 0.065f,
        center = Offset(w * 0.50f, h * 0.29f)
    )
    // Cloche Dome
    val dome = Path().apply {
        moveTo(w * 0.24f, h * 0.65f)
        cubicTo(w * 0.24f, h * 0.31f, w * 0.76f, h * 0.31f, w * 0.76f, h * 0.65f)
        close()
    }
    drawPath(
        dome,
        Brush.radialGradient(
            colors = listOf(pal.highlightWhite, domeLight, domeDark),
            center = Offset(w * 0.40f, h * 0.43f),
            radius = w * 0.42f
        )
    )
    // Serving base tray
    drawRoundRect(
        brush = Brush.horizontalGradient(listOf(pal.warmLight, pal.warmDark)),
        topLeft = Offset(w * 0.20f, h * 0.65f),
        size = Size(w * 0.60f, h * 0.11f),
        cornerRadius = CornerRadius(w * 0.05f, w * 0.05f)
    )
    // Steam wisps
    val steam = pal.highlightWhite.copy(alpha = 0.65f)
    drawLine(steam, Offset(w * 0.38f, h * 0.20f), Offset(w * 0.41f, h * 0.11f), strokeWidth = w * 0.03f, cap = StrokeCap.Round)
    drawLine(steam, Offset(w * 0.61f, h * 0.22f), Offset(w * 0.64f, h * 0.13f), strokeWidth = w * 0.03f, cap = StrokeCap.Round)
}

private fun DrawScope.draw3DTowers(pal: Icon3DPalette) {
    val w = size.width
    val h = size.height
    groundShadow(yRatio = 0.90f, widthRatio = 0.80f, color = pal.groundShadow)

    val tLight = if (pal.finish == Icon3DFinish.ROYAL_GOLD) pal.accentLight else pal.accentLight
    val tDark = if (pal.finish == Icon3DFinish.ROYAL_GOLD) pal.accentDark else pal.primaryDark

    // Left tower
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(pal.primaryLight, pal.primaryDark)),
        topLeft = Offset(w * 0.14f, h * 0.36f),
        size = Size(w * 0.24f, h * 0.50f),
        cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
    )
    // Right tower
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(tLight, tDark)),
        topLeft = Offset(w * 0.62f, h * 0.32f),
        size = Size(w * 0.24f, h * 0.54f),
        cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
    )
    // Center tall skyscraper
    drawRoundRect(
        brush = Brush.linearGradient(listOf(pal.metalLight, pal.accentMid, pal.accentDark)),
        topLeft = Offset(w * 0.35f, h * 0.14f),
        size = Size(w * 0.30f, h * 0.72f),
        cornerRadius = CornerRadius(w * 0.05f, w * 0.05f)
    )
    // Glowing vertical windows
    val winCol = if (pal.finish == Icon3DFinish.ROYAL_GOLD) Color(0xFFFDE68A) else pal.highlightWhite.copy(alpha = 0.88f)
    listOf(0.24f, 0.35f, 0.46f, 0.57f, 0.68f).forEach { wy ->
        drawRoundRect(color = winCol, topLeft = Offset(w * 0.41f, h * wy), size = Size(w * 0.07f, h * 0.06f), cornerRadius = CornerRadius(2f, 2f))
        drawRoundRect(color = winCol, topLeft = Offset(w * 0.52f, h * wy), size = Size(w * 0.07f, h * 0.06f), cornerRadius = CornerRadius(2f, 2f))
    }
}

private fun DrawScope.draw3DStorefront(pal: Icon3DPalette) {
    val w = size.width
    val h = size.height
    groundShadow(yRatio = 0.90f, widthRatio = 0.80f, color = pal.groundShadow)

    // Store wall body
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(pal.metalLight, pal.metalMid)),
        topLeft = Offset(w * 0.16f, h * 0.38f),
        size = Size(w * 0.68f, h * 0.48f),
        cornerRadius = CornerRadius(w * 0.07f, w * 0.07f)
    )
    // Striped Awning roof
    val stripeA = when (pal.finish) {
        Icon3DFinish.ROYAL_GOLD -> Color(0xFFB91C1C)
        Icon3DFinish.SAGE_MATTE -> pal.primaryMid
        Icon3DFinish.FROST_MINT -> pal.primaryMid
        else -> Color(0xFF0EA5E9)
    }
    val stripeB = pal.highlightWhite
    val awning = Path().apply {
        moveTo(w * 0.18f, h * 0.18f)
        lineTo(w * 0.82f, h * 0.18f)
        lineTo(w * 0.88f, h * 0.42f)
        lineTo(w * 0.12f, h * 0.42f)
        close()
    }
    drawPath(awning, stripeA)
    // Awning stripes
    listOf(0.27f, 0.53f).forEach { sx ->
        val st = Path().apply {
            moveTo(w * sx, h * 0.18f)
            lineTo(w * (sx + 0.11f), h * 0.18f)
            lineTo(w * (sx + 0.12f), h * 0.42f)
            lineTo(w * (sx - 0.01f), h * 0.42f)
            close()
        }
        drawPath(st, stripeB.copy(alpha = 0.90f))
    }
    // Glowing shop window & door
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFFFDE68A), Color(0xFFF59E0B))),
        topLeft = Offset(w * 0.24f, h * 0.51f),
        size = Size(w * 0.24f, h * 0.21f),
        cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
    )
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(pal.primaryMid, pal.primaryDark)),
        topLeft = Offset(w * 0.54f, h * 0.51f),
        size = Size(w * 0.20f, h * 0.35f),
        cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
    )
}

private fun DrawScope.draw3DVilla(pal: Icon3DPalette) {
    val w = size.width
    val h = size.height
    groundShadow(yRatio = 0.90f, widthRatio = 0.78f, color = pal.groundShadow)

    // Main sunlit house wall
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(pal.metalLight, pal.metalMid)),
        topLeft = Offset(w * 0.20f, h * 0.44f),
        size = Size(w * 0.60f, h * 0.42f),
        cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
    )
    // Pitched 3D Roof
    val roof = Path().apply {
        moveTo(w * 0.50f, h * 0.14f)
        lineTo(w * 0.88f, h * 0.46f)
        lineTo(w * 0.12f, h * 0.46f)
        close()
    }
    drawPath(roof, Brush.linearGradient(listOf(pal.warmLight, pal.warmDark)))

    // Door & glowing window
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(pal.primaryMid, pal.primaryDark)),
        topLeft = Offset(w * 0.30f, h * 0.57f),
        size = Size(w * 0.18f, h * 0.29f),
        cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
    )
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFFFDE68A), Color(0xFFF59E0B))),
        topLeft = Offset(w * 0.55f, h * 0.55f),
        size = Size(w * 0.16f, h * 0.16f),
        cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
    )
}

private fun DrawScope.draw3DBriefcase(pal: Icon3DPalette) {
    val w = size.width
    val h = size.height
    groundShadow(yRatio = 0.90f, widthRatio = 0.78f, color = pal.groundShadow)

    val caseLight = when (pal.finish) {
        Icon3DFinish.SAGE_MATTE -> pal.primaryLight
        Icon3DFinish.ROYAL_GOLD -> Color(0xFFEF4444)
        Icon3DFinish.FROST_MINT -> Color(0xFF38BDF8)
        else -> Color(0xFF7C3AED)
    }
    val caseDark = when (pal.finish) {
        Icon3DFinish.SAGE_MATTE -> pal.primaryDark
        Icon3DFinish.ROYAL_GOLD -> Color(0xFF7F1D1D)
        Icon3DFinish.FROST_MINT -> Color(0xFF0369A1)
        else -> Color(0xFF4C1D95)
    }

    // Handle
    drawArc(
        color = pal.metalDark,
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(w * 0.35f, h * 0.17f),
        size = Size(w * 0.30f, h * 0.22f),
        style = Stroke(width = w * 0.075f, cap = StrokeCap.Round)
    )
    // Extruded bottom
    drawRoundRect(
        color = caseDark,
        topLeft = Offset(w * 0.14f, h * 0.33f),
        size = Size(w * 0.72f, h * 0.52f),
        cornerRadius = CornerRadius(w * 0.12f, w * 0.12f)
    )
    // Front briefcase body
    drawRoundRect(
        brush = Brush.linearGradient(listOf(caseLight, caseDark)),
        topLeft = Offset(w * 0.14f, h * 0.29f),
        size = Size(w * 0.72f, h * 0.50f),
        cornerRadius = CornerRadius(w * 0.12f, w * 0.12f)
    )
    // Top flap seam
    drawLine(
        color = Color.Black.copy(alpha = 0.24f),
        start = Offset(w * 0.15f, h * 0.50f),
        end = Offset(w * 0.85f, h * 0.50f),
        strokeWidth = w * 0.03f
    )
    // Brass clasp
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFFFDE68A), Color(0xFFB45309))),
        topLeft = Offset(w * 0.44f, h * 0.45f),
        size = Size(w * 0.12f, h * 0.12f),
        cornerRadius = CornerRadius(w * 0.03f, w * 0.03f)
    )
}

private fun DrawScope.draw3DWrenchCog(pal: Icon3DPalette) {
    val w = size.width
    val h = size.height
    groundShadow(yRatio = 0.89f, widthRatio = 0.76f, color = pal.groundShadow)

    // Precision 8-tooth cog behind bottom-right
    val cogCx = w * 0.62f
    val cogCy = h * 0.58f
    val cogR = w * 0.20f
    for (i in 0 until 8) {
        val ang = i * PI / 4.0
        val tx = cogCx + (cogR * 1.12f * cos(ang)).toFloat()
        val ty = cogCy + (cogR * 1.12f * sin(ang)).toFloat()
        drawCircle(color = pal.primaryDark, radius = w * 0.055f, center = Offset(tx, ty))
    }
    drawCircle(
        brush = Brush.radialGradient(listOf(pal.primaryLight, pal.primaryDark)),
        radius = cogR,
        center = Offset(cogCx, cogCy)
    )
    drawCircle(color = pal.metalLight, radius = cogR * 0.42f, center = Offset(cogCx, cogCy))

    // Diagonal 3D Chrome Wrench
    val wrenchColor = Brush.linearGradient(
        listOf(pal.highlightWhite, pal.accentLight, pal.accentDark),
        start = Offset(w * 0.15f, h * 0.15f),
        end = Offset(w * 0.80f, h * 0.80f)
    )
    drawLine(
        brush = wrenchColor,
        start = Offset(w * 0.28f, h * 0.28f),
        end = Offset(w * 0.76f, h * 0.76f),
        strokeWidth = w * 0.14f,
        cap = StrokeCap.Round
    )
    drawCircle(brush = wrenchColor, radius = w * 0.14f, center = Offset(w * 0.28f, h * 0.28f))
    // Wrench jaw notch
    drawLine(
        color = pal.groundShadow.copy(alpha = 0.85f),
        start = Offset(w * 0.15f, h * 0.15f),
        end = Offset(w * 0.29f, h * 0.29f),
        strokeWidth = w * 0.09f,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.draw3DSparkleClean(pal: Icon3DPalette) {
    val w = size.width
    val h = size.height
    groundShadow(yRatio = 0.88f, widthRatio = 0.68f, color = pal.groundShadow)

    fun drawStar4(cx: Float, cy: Float, r: Float, brush: Brush) {
        val path = Path().apply {
            moveTo(cx, cy - r)
            quadraticTo(cx, cy, cx + r, cy)
            quadraticTo(cx, cy, cx, cy + r)
            quadraticTo(cx, cy, cx - r, cy)
            quadraticTo(cx, cy, cx, cy - r)
            close()
        }
        drawPath(path, brush)
    }

    drawStar4(w * 0.45f, h * 0.50f, w * 0.34f, Brush.radialGradient(listOf(pal.highlightWhite, pal.primaryLight, pal.primaryDark)))
    drawStar4(w * 0.74f, h * 0.27f, w * 0.16f, Brush.radialGradient(listOf(pal.highlightWhite, pal.warmLight, pal.warmDark)))
    drawStar4(w * 0.24f, h * 0.28f, w * 0.11f, Brush.radialGradient(listOf(pal.highlightWhite, pal.accentLight)))
}

private fun DrawScope.draw3DDeliveryVan(pal: Icon3DPalette) {
    val w = size.width
    val h = size.height
    groundShadow(yRatio = 0.88f, widthRatio = 0.84f, color = pal.groundShadow)

    // Cargo box
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(pal.accentLight, pal.accentDark)),
        topLeft = Offset(w * 0.10f, h * 0.28f),
        size = Size(w * 0.50f, h * 0.42f),
        cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
    )
    // Cab
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(pal.primaryLight, pal.primaryDark)),
        topLeft = Offset(w * 0.56f, h * 0.38f),
        size = Size(w * 0.32f, h * 0.32f),
        cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
    )
    // Windshield
    drawRoundRect(
        color = pal.highlightWhite.copy(alpha = 0.88f),
        topLeft = Offset(w * 0.65f, h * 0.42f),
        size = Size(w * 0.18f, h * 0.13f),
        cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
    )
    // 3D Wheels
    listOf(0.28f, 0.72f).forEach { wx ->
        drawCircle(color = Color(0xFF1E293B), radius = w * 0.10f, center = Offset(w * wx, h * 0.72f))
        drawCircle(color = pal.metalLight, radius = w * 0.045f, center = Offset(w * wx, h * 0.72f))
    }
}

private fun DrawScope.draw3DRobotHead(pal: Icon3DPalette) {
    val w = size.width
    val h = size.height
    groundShadow(yRatio = 0.90f, widthRatio = 0.68f, color = pal.groundShadow)

    // Top antenna stem & glowing orb
    drawLine(
        color = pal.metalMid,
        start = Offset(w * 0.50f, h * 0.25f),
        end = Offset(w * 0.50f, h * 0.12f),
        strokeWidth = w * 0.055f,
        cap = StrokeCap.Round
    )
    drawCircle(
        brush = Brush.radialGradient(listOf(pal.highlightWhite, pal.accentLight, pal.accentDark)),
        radius = w * 0.068f,
        center = Offset(w * 0.50f, h * 0.11f)
    )

    // Side headset earpieces
    val earBrush = Brush.verticalGradient(listOf(pal.primaryLight, pal.primaryDark))
    drawRoundRect(brush = earBrush, topLeft = Offset(w * 0.10f, h * 0.37f), size = Size(w * 0.13f, h * 0.28f), cornerRadius = CornerRadius(w * 0.06f, w * 0.06f))
    drawRoundRect(brush = earBrush, topLeft = Offset(w * 0.77f, h * 0.37f), size = Size(w * 0.13f, h * 0.28f), cornerRadius = CornerRadius(w * 0.06f, w * 0.06f))

    // Rounded sculpted robot head
    val headLight = when (pal.finish) {
        Icon3DFinish.ROYAL_GOLD -> Color(0xFFFFF3B0)
        Icon3DFinish.SAGE_MATTE -> pal.warmLight
        else -> Color(0xFFF8FAFC)
    }
    val headDark = when (pal.finish) {
        Icon3DFinish.ROYAL_GOLD -> Color(0xFFA67C00)
        Icon3DFinish.SAGE_MATTE -> pal.warmDark
        else -> Color(0xFF94A3B8)
    }
    drawRoundRect(
        brush = Brush.radialGradient(
            colors = listOf(headLight, headDark),
            center = Offset(w * 0.40f, h * 0.34f),
            radius = w * 0.55f
        ),
        topLeft = Offset(w * 0.19f, h * 0.24f),
        size = Size(w * 0.62f, h * 0.52f),
        cornerRadius = CornerRadius(w * 0.24f, w * 0.24f)
    )

    // Dark visor screen
    drawRoundRect(
        color = Color(0xFF0A192F),
        topLeft = Offset(w * 0.27f, h * 0.36f),
        size = Size(w * 0.46f, h * 0.25f),
        cornerRadius = CornerRadius(w * 0.12f, w * 0.12f)
    )

    // Glowing 3D cyan/gold eyes
    val eyeGlow = if (pal.finish == Icon3DFinish.ROYAL_GOLD) Color(0xFF38BDF8) else Color(0xFF22D3EE)
    drawCircle(color = eyeGlow, radius = w * 0.065f, center = Offset(w * 0.39f, h * 0.485f))
    drawCircle(color = Color.White, radius = w * 0.025f, center = Offset(w * 0.375f, h * 0.47f))
    drawCircle(color = eyeGlow, radius = w * 0.065f, center = Offset(w * 0.61f, h * 0.485f))
    drawCircle(color = Color.White, radius = w * 0.025f, center = Offset(w * 0.595f, h * 0.47f))

    // Cute mic boom
    drawArc(
        color = pal.primaryMid,
        startAngle = 25f,
        sweepAngle = 70f,
        useCenter = false,
        topLeft = Offset(w * 0.52f, h * 0.55f),
        size = Size(w * 0.30f, h * 0.24f),
        style = Stroke(width = w * 0.04f, cap = StrokeCap.Round)
    )
}

private fun DrawScope.draw3DLightning(pal: Icon3DPalette) {
    val w = size.width
    val h = size.height
    groundShadow(yRatio = 0.90f, widthRatio = 0.62f, color = pal.groundShadow)

    // 3D Extruded shadow edge
    val shadowBolt = Path().apply {
        moveTo(w * 0.58f, h * 0.12f)
        lineTo(w * 0.28f, h * 0.53f)
        lineTo(w * 0.50f, h * 0.53f)
        lineTo(w * 0.42f, h * 0.88f)
        lineTo(w * 0.78f, h * 0.44f)
        lineTo(w * 0.55f, h * 0.44f)
        close()
    }
    drawPath(shadowBolt, Color(0xFF7F1D1D))

    // Bright glossy front lightning bolt
    val bolt = Path().apply {
        moveTo(w * 0.54f, h * 0.11f)
        lineTo(w * 0.24f, h * 0.52f)
        lineTo(w * 0.47f, h * 0.52f)
        lineTo(w * 0.39f, h * 0.87f)
        lineTo(w * 0.74f, h * 0.43f)
        lineTo(w * 0.51f, h * 0.43f)
        close()
    }
    val boltBrush = when (pal.finish) {
        Icon3DFinish.ROYAL_GOLD -> Brush.linearGradient(listOf(Color(0xFFFEF08A), Color(0xFFEF4444), Color(0xFF991B1B)))
        Icon3DFinish.SAGE_MATTE -> Brush.linearGradient(listOf(pal.warmLight, pal.primaryMid, pal.primaryDark))
        else -> Brush.linearGradient(listOf(Color(0xFFFEF08A), Color(0xFFF97316), Color(0xFFDC2626)))
    }
    drawPath(bolt, boltBrush)
}

private fun DrawScope.draw3DWallet(pal: Icon3DPalette) {
    val w = size.width
    val h = size.height
    groundShadow(yRatio = 0.88f, widthRatio = 0.76f, color = pal.groundShadow)

    drawRoundRect(
        brush = Brush.linearGradient(listOf(pal.primaryLight, pal.primaryDark)),
        topLeft = Offset(w * 0.14f, h * 0.26f),
        size = Size(w * 0.72f, h * 0.52f),
        cornerRadius = CornerRadius(w * 0.12f, w * 0.12f)
    )
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFFFDE68A), Color(0xFFB45309))),
        topLeft = Offset(w * 0.58f, h * 0.43f),
        size = Size(w * 0.30f, h * 0.18f),
        cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
    )
    drawCircle(color = Color(0xFF78350F), radius = w * 0.045f, center = Offset(w * 0.68f, h * 0.52f))
}
