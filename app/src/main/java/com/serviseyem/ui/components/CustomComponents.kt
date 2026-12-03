package com.serviseyem.ui.components

import com.serviseyem.utils.*
import com.serviseyem.ui.*

import android.content.Context
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.serviseyem.data.BannerEntity
import com.serviseyem.utils.VisualThemePalette
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode


@Composable
fun Luxury3DNavIcon(
    emojiIcon: String,
    vectorIcon: ImageVector?,
    label: String,
    isSelected: Boolean,
    badgeCount: Int = 0,
    iconSizeDp: Int = 18,
    iconStyle: String = "GOLDEN_3D",
    forceWhiteText: Boolean = false,
    themeColors: VisualThemePalette = resolveThemePalette(com.serviseyem.data.AdminSettingsEntity()),
    icon3DKind: com.serviseyem.ui.theme.Icon3DKind? = null,
    labelColorOverride: Color? = null,
    activeLabelColorOverride: Color? = null,
    onClick: () -> Unit
) {
    val actualSize = iconSizeDp.coerceIn(28, 40)
    val orbSize = (actualSize + 6).dp
    val cornerRadius = if (themeColors.activeId.equals("mint_breeze", true)) 13.dp else ((actualSize + 6) / 2).dp

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 2.dp)
            .wrapContentHeight()
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (icon3DKind != null) {
                val pedestalBorder = if (isSelected) themeColors.primary else if (themeColors.isDark) themeColors.primary.copy(alpha = 0.25f) else themeColors.border
                val pedestalModifier = Modifier
                    .then(
                        if (isSelected) {
                            Modifier.border(1.8.dp, pedestalBorder, RoundedCornerShape(cornerRadius))
                        } else {
                            Modifier
                        }
                    )
                com.serviseyem.ui.theme.OrbSurface3D(
                    size = orbSize,
                    shapeRadius = cornerRadius,
                    themeColors = themeColors,
                    modifier = pedestalModifier
                ) {
                    com.serviseyem.ui.theme.Sculpted3DIcon(
                        kind = icon3DKind,
                        themeColors = themeColors,
                        size = (actualSize * 0.74f).dp,
                        contentDescription = label
                    )
                }
            } else if (isSelected) {
                com.serviseyem.ui.theme.GemSurface3D(
                    size = orbSize,
                    shapeRadius = cornerRadius,
                    themeColors = themeColors
                ) {
                    if (vectorIcon != null) {
                        Icon(
                            imageVector = vectorIcon,
                            contentDescription = label,
                            tint = themeColors.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Text(
                            text = emojiIcon,
                            fontSize = 16.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                com.serviseyem.ui.theme.OrbSurface3D(
                    size = orbSize,
                    shapeRadius = cornerRadius,
                    themeColors = themeColors
                ) {
                    if (vectorIcon != null) {
                        Icon(
                            imageVector = vectorIcon,
                            contentDescription = label,
                            tint = if (themeColors.isDark) themeColors.primary else themeColors.primaryDark,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Text(
                            text = emojiIcon,
                            fontSize = 16.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            if (badgeCount > 0) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFFEF4444),
                    border = BorderStroke(1.dp, Color(0xFFFFFFFF)),
                    shadowElevation = 3.dp,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 4.dp, y = (-2).dp)
                        .size(16.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Text(
                            text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                            color = Color.White,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Black,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            fontSize = 10.5.sp,
            lineHeight = 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = if (isSelected) (activeLabelColorOverride ?: themeColors.primary) else (labelColorOverride ?: themeColors.textSecondary),
            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun BannerSliderView(banners: List<BannerEntity>, themeColors: VisualThemePalette, onBannerClick: (String) -> Unit) {
    var currentIndex by remember { mutableStateOf(0) }
    
    val activeBanner = if (banners.isNotEmpty()) banners.getOrNull(currentIndex) else null
    
    LaunchedEffect(currentIndex, banners) {
        if (banners.isNotEmpty()) {
            val active = banners.getOrNull(currentIndex)
            val durationSec = if (active != null && active.duration > 0) active.duration else 5
            kotlinx.coroutines.delay(durationSec * 1000L)
            currentIndex = (currentIndex + 1) % banners.size
        }
    }

    if (activeBanner != null) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(130.dp)
                .clickable { onBannerClick(activeBanner.redirectCategory) },
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = themeColors.secondary)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                when (activeBanner.type.uppercase()) {
                    "IMAGE" -> {
                        if (activeBanner.url.isNotEmpty()) {
                            if (activeBanner.url.startsWith("data:image") || activeBanner.url.length > 200) {
                                val bitmap = remember(activeBanner.url) {
                                    try {
                                        val base64Data = if (activeBanner.url.contains(",")) activeBanner.url.substringAfter(",") else activeBanner.url
                                        val decodedBytes = Base64.decode(base64Data, Base64.DEFAULT)
                                        BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.size)
                                    } catch (e: Exception) {
                                        null
                                    }
                                }
                                if (bitmap != null) {
                                    Image(
                                        painter = BitmapPainter(bitmap.asImageBitmap()),
                                        contentDescription = activeBanner.title,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                    )
                                } else {
                                    AsyncImage(
                                        model = activeBanner.url,
                                        contentDescription = activeBanner.title,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                    )
                                }
                            } else {
                                AsyncImage(
                                    model = activeBanner.url,
                                    contentDescription = activeBanner.title,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f))
                                        )
                                    )
                            )
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = activeBanner.title,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                if (activeBanner.redirectCategory.isNotEmpty()) {
                                    Text(
                                        text = "اضغط للانتقال إلى قسم: ${activeBanner.redirectCategory}",
                                        fontSize = 9.sp,
                                        color = themeColors.accent
                                    )
                                }
                            }
                        } else {
                            BannerTextFallback(activeBanner = activeBanner, themeColors = themeColors)
                        }
                    }
                    "VIDEO" -> {
                        if (activeBanner.url.isNotEmpty()) {
                            val context = LocalContext.current
                            androidx.compose.ui.viewinterop.AndroidView(
                                factory = { ctx ->
                                    android.widget.VideoView(ctx).apply {
                                        setVideoURI(android.net.Uri.parse(activeBanner.url))
                                        setOnPreparedListener { mp ->
                                            mp.isLooping = true
                                            mp.setVolume(0f, 0f)
                                            start()
                                        }
                                        setOnErrorListener { _, _, _ -> true }
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.7f))
                                        )
                                    )
                            )
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("🎬 فيديو مميز", fontSize = 9.sp, color = themeColors.accent, fontWeight = FontWeight.Bold)
                                }
                                Text(
                                    text = activeBanner.title,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        } else {
                            BannerTextFallback(activeBanner = activeBanner, themeColors = themeColors)
                        }
                    }
                    else -> {
                        BannerTextFallback(activeBanner = activeBanner, themeColors = themeColors)
                    }
                }
            }
        }
    }
}

@Composable
fun ThemeHeroArtworkBackdrop(
    themeColors: VisualThemePalette,
    modifier: Modifier = Modifier
) {
    val artTint = themeColors.bannerArtTint
    val styleKey = themeColors.bannerArtStyle.uppercase()
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // Subtle atmospheric gleam on top-left
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.24f), Color.Transparent),
                center = Offset(w * 0.22f, h * 0.16f),
                radius = w * 0.45f
            ),
            radius = w * 0.45f,
            center = Offset(w * 0.22f, h * 0.16f)
        )

        when (styleKey) {
            "LEAVES" -> {
                // Sculpted overlapping botanical olive leaves on right side (Screenshot 2)
                fun drawLeaf(cx: Float, cy: Float, tipX: Float, tipY: Float, spread: Float, alpha: Float) {
                    val p = Path().apply {
                        moveTo(cx, cy)
                        quadraticTo((cx + tipX) * 0.5f - spread, (cy + tipY) * 0.5f - spread, tipX, tipY)
                        quadraticTo((cx + tipX) * 0.5f + spread, (cy + tipY) * 0.5f + spread, cx, cy)
                        close()
                    }
                    drawPath(p, artTint.copy(alpha = alpha))
                    drawLine(
                        color = Color.White.copy(alpha = alpha * 0.45f),
                        start = Offset(cx, cy),
                        end = Offset(tipX, tipY),
                        strokeWidth = 1.6f
                    )
                }
                drawLine(
                    color = artTint.copy(alpha = 0.55f),
                    start = Offset(w * 0.96f, h * 1.02f),
                    end = Offset(w * 0.68f, h * 0.22f),
                    strokeWidth = 3f,
                    cap = StrokeCap.Round
                )
                drawLeaf(w * 0.84f, h * 0.72f, w * 0.65f, h * 0.48f, h * 0.16f, 0.34f)
                drawLeaf(w * 0.78f, h * 0.52f, w * 0.63f, h * 0.20f, h * 0.14f, 0.42f)
                drawLeaf(w * 0.86f, h * 0.58f, w * 0.96f, h * 0.24f, h * 0.15f, 0.38f)
                drawLeaf(w * 0.74f, h * 0.36f, w * 0.88f, h * 0.10f, h * 0.13f, 0.30f)
            }
            "DESERT_PALACE" -> {
                // Desert dunes + mud-brick Shibam tower palace + palm silhouette (Screenshot 3 & 5)
                val backDune = Path().apply {
                    moveTo(0f, h)
                    lineTo(0f, h * 0.80f)
                    cubicTo(w * 0.24f, h * 0.62f, w * 0.55f, h * 0.92f, w, h * 0.66f)
                    lineTo(w, h)
                    close()
                }
                drawPath(backDune, artTint.copy(alpha = 0.22f))
                val frontDune = Path().apply {
                    moveTo(w * 0.38f, h)
                    cubicTo(w * 0.58f, h * 0.74f, w * 0.80f, h * 0.88f, w, h * 0.76f)
                    lineTo(w, h)
                    close()
                }
                drawPath(frontDune, artTint.copy(alpha = 0.34f))

                // Shibam stepped towers on the right
                val towerSpecs = listOf(
                    Triple(w * 0.68f, w * 0.08f, h * 0.54f),
                    Triple(w * 0.77f, w * 0.10f, h * 0.70f),
                    Triple(w * 0.88f, w * 0.08f, h * 0.50f)
                )
                towerSpecs.forEach { (tx, tw, th) ->
                    drawRoundRect(
                        color = artTint.copy(alpha = 0.38f),
                        topLeft = Offset(tx, h - th),
                        size = Size(tw, th),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                    // Arched sunlit windows
                    for (wy in listOf(0.28f, 0.50f)) {
                        drawRoundRect(
                            color = themeColors.bannerStart.copy(alpha = 0.85f),
                            topLeft = Offset(tx + tw * 0.25f, h - th + th * wy),
                            size = Size(tw * 0.18f, th * 0.14f),
                            cornerRadius = CornerRadius(3f, 3f)
                        )
                        drawRoundRect(
                            color = themeColors.bannerStart.copy(alpha = 0.85f),
                            topLeft = Offset(tx + tw * 0.57f, h - th + th * wy),
                            size = Size(tw * 0.18f, th * 0.14f),
                            cornerRadius = CornerRadius(3f, 3f)
                        )
                    }
                }
            }
            "WAVES" -> {
                // Soft translucent sweeping aqua waves (Screenshot 4)
                val wave1 = Path().apply {
                    moveTo(0f, h * 0.68f)
                    cubicTo(w * 0.28f, h * 0.42f, w * 0.62f, h * 0.92f, w, h * 0.52f)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(wave1, artTint.copy(alpha = 0.30f))
                val wave2 = Path().apply {
                    moveTo(0f, h * 0.82f)
                    cubicTo(w * 0.36f, h * 0.98f, w * 0.68f, h * 0.60f, w, h * 0.78f)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(wave2, Color.White.copy(alpha = 0.16f))
            }
            "GEOMETRIC" -> {
                // Architectural lattice + subtle circle emblems
                for (i in 0..3) {
                    val cx = w * (0.72f + i * 0.08f)
                    drawCircle(
                        color = artTint.copy(alpha = 0.18f),
                        radius = h * (0.28f - i * 0.04f),
                        center = Offset(cx, h * 0.52f),
                        style = Stroke(width = 2f)
                    )
                }
            }
            else -> {
                // "SKYLINE": Iconic Yemeni Old Sana'a tower houses silhouette (Screenshots 1, 6, 7)
                val towers = listOf(
                    Triple(w * 0.60f, w * 0.075f, h * 0.54f),
                    Triple(w * 0.685f, w * 0.085f, h * 0.76f),
                    Triple(w * 0.78f, w * 0.095f, h * 0.84f),
                    Triple(w * 0.885f, w * 0.080f, h * 0.62f)
                )
                towers.forEach { (tx, tw, th) ->
                    val topY = h - th
                    drawRoundRect(
                        color = artTint.copy(alpha = 0.34f),
                        topLeft = Offset(tx, topY),
                        size = Size(tw, th),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                    // Horizontal decorative qamariya frieze line
                    drawLine(
                        color = Color.White.copy(alpha = 0.28f),
                        start = Offset(tx + 2f, topY + th * 0.18f),
                        end = Offset(tx + tw - 2f, topY + th * 0.18f),
                        strokeWidth = 2.2f
                    )
                    // Arched windows
                    listOf(0.28f, 0.52f).forEach { rowRatio ->
                        drawRoundRect(
                            color = themeColors.bannerEnd.copy(alpha = 0.50f),
                            topLeft = Offset(tx + tw * 0.24f, topY + th * rowRatio),
                            size = Size(tw * 0.20f, th * 0.13f),
                            cornerRadius = CornerRadius(4f, 4f)
                        )
                        drawRoundRect(
                            color = themeColors.bannerEnd.copy(alpha = 0.50f),
                            topLeft = Offset(tx + tw * 0.56f, topY + th * rowRatio),
                            size = Size(tw * 0.20f, th * 0.13f),
                            cornerRadius = CornerRadius(4f, 4f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun BannerTextFallback(activeBanner: BannerEntity, themeColors: VisualThemePalette) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.horizontalGradient(
                    listOf(
                        themeColors.bannerStart,
                        themeColors.bannerEnd
                    )
                )
            )
    ) {
        ThemeHeroArtworkBackdrop(themeColors = themeColors)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Column(horizontalAlignment = Alignment.Start) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Default.Info, contentDescription = "إعلان ممتاز", tint = themeColors.bannerText.copy(alpha = 0.9f), modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "إعلان رسمي دليل خدمات اليمن",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = themeColors.bannerText.copy(alpha = 0.85f)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = activeBanner.title,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = themeColors.bannerText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (activeBanner.redirectCategory.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "🔗 الانتقال لقسم: ${activeBanner.redirectCategory}",
                        fontSize = 9.5.sp,
                        color = themeColors.bannerText.copy(alpha = 0.92f),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}


@Composable
fun OptionCheckboxCard(
    title: String,
    subtitle: String? = null,
    isChecked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    themeColors: VisualThemePalette
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isChecked) themeColors.accent.copy(alpha = 0.15f) else themeColors.surface
        ),
        border = BorderStroke(
            1.dp,
            if (isChecked) themeColors.accent else Color.Gray.copy(alpha = 0.25f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!isChecked) }
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)
                if (!subtitle.isNullOrEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(subtitle, fontSize = 10.sp, color = themeColors.textSecondary)
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .background(
                        if (isChecked) themeColors.accent else Color.Transparent,
                        RoundedCornerShape(6.dp)
                    )
                    .border(
                        1.5.dp,
                        if (isChecked) themeColors.accent else Color.Gray,
                        RoundedCornerShape(6.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isChecked) {
                    Text("✓", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
        }
    }
}

@Composable
fun SkeletonLoader(
    modifier: Modifier = Modifier,
    width: androidx.compose.ui.unit.Dp = 100.dp,
    height: androidx.compose.ui.unit.Dp = 100.dp,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(8.dp),
    themeColors: VisualThemePalette? = null
) {
    val isDark = themeColors?.isDark != false
    val shimmerColors = if (isDark) {
        listOf(
            Color(0xFF334155).copy(alpha = 0.6f),
            Color(0xFF475569).copy(alpha = 0.3f),
            Color(0xFF334155).copy(alpha = 0.6f)
        )
    } else {
        listOf(
            Color(0xFFE2E8F0).copy(alpha = 0.9f),
            Color(0xFFF8FAFC).copy(alpha = 0.5f),
            Color(0xFFE2E8F0).copy(alpha = 0.9f)
        )
    }

    val transition = rememberInfiniteTransition(label = "shimmer")
    val translateAnim = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = 1200,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_translate"
    )

    val brush = Brush.linearGradient(
        colors = shimmerColors,
        start = androidx.compose.ui.geometry.Offset.Zero,
        end = androidx.compose.ui.geometry.Offset(x = translateAnim.value, y = translateAnim.value)
    )

    Box(
        modifier = modifier
            .size(width = width, height = height)
            .background(brush = brush, shape = shape)
    )
}

@Composable
fun ProviderListSkeleton(
    modifier: Modifier = Modifier,
    themeColors: VisualThemePalette? = null
) {
    val cardColor = themeColors?.surface ?: Color(0xFF1E293B)
    Column(modifier = modifier.padding(16.dp)) {
        repeat(3) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = cardColor)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SkeletonLoader(width = 60.dp, height = 60.dp, shape = CircleShape, themeColors = themeColors)
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        SkeletonLoader(width = 120.dp, height = 16.dp, themeColors = themeColors)
                        Spacer(modifier = Modifier.height(8.dp))
                        SkeletonLoader(width = 180.dp, height = 12.dp, themeColors = themeColors)
                    }
                }
            }
        }
    }
}

