package com.serviseyem.ui.screens.about

import android.content.Intent
import com.serviseyem.ui.*
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serviseyem.data.AdminSettingsEntity
import com.serviseyem.utils.VisualThemePalette

/**
 * 🌟 شاشة معلومات عن التطبيق والدعم الفني المطورة
 * تعرض هوية التطبيق، الخدمات المتاحة، وسائل التواصل والدعم، وروابط التحميل
 */
@Composable
fun AboutContentRenderer(
    settingsState: AdminSettingsEntity,
    themeColors: VisualThemePalette,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val appTitle = settingsState.appName.ifBlank { "دليل الخدمات الشامل في اليمن" }
    val appVersion = settingsState.appVersion.ifBlank { "v${com.serviseyem.BuildConfig.VERSION_NAME}" }
    val supportPhone = settingsState.supportPhone.ifBlank { "777644" }
    val supportWhatsapp = settingsState.supportWhatsapp.ifBlank { "777644" }
    val supportEmail = settingsState.supportEmail.ifBlank { "" }
    val isNetworkConnected = androidx.compose.runtime.remember(context) {
        try { com.serviseyem.NetworkUtils.isNetworkAvailable(context) } catch (_: Exception) { false }
    }

    val openUrl = { url: String ->
        if (url.isNotBlank()) {
            try {
                val finalUrl = if (!url.startsWith("http://") && !url.startsWith("https://")) "https://$url" else url
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(finalUrl))
                context.startActivity(intent)
            } catch (e: Exception) {
                android.util.Log.w("AboutContentRenderer", "Failed to open URL: $url", e)
            }
        }
    }

    val openWhatsapp = { phone: String ->
        val cleanNumber = phone.replace("+", "").replace(" ", "").replace("-", "")
        val url = "https://wa.me/$cleanNumber"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            android.util.Log.w("AboutContentRenderer", "Failed to open WhatsApp: $phone", e)
        }
    }

    val openDialer = { phone: String ->
        val uri = Uri.parse("tel:$phone")
        val intent = Intent(Intent.ACTION_DIAL, uri)
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            android.util.Log.w("AboutContentRenderer", "Failed to open Dialer: $phone", e)
        }
    }

    val openEmail = { email: String ->
        val uri = Uri.parse("mailto:$email")
        val intent = Intent(Intent.ACTION_SENDTO, uri)
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            android.util.Log.w("AboutContentRenderer", "Failed to open Email: $email", e)
        }
    }

    val defaultOrder = listOf("COVER", "ABOUT_CARD", "CONTACTS", "SOCIALS", "DOWNLOAD_BTN")
    val parsedOrder = androidx.compose.runtime.remember(settingsState.aboutLayoutOrder) {
        val raw = settingsState.aboutLayoutOrder
            .split(",")
            .map { it.trim().uppercase() }
            .filter { it.isNotEmpty() }
            .distinct()
        val combined = raw.ifEmpty { defaultOrder }
        val normalized = mutableListOf<String>()
        var heroRendered = false
        combined.forEach { key ->
            when (key) {
                "COVER", "LOGO", "TITLE", "ANNOUNCEMENT" -> {
                    if (!heroRendered) {
                        normalized.add("HERO")
                        heroRendered = true
                    }
                }
                "ABOUT_CARD", "CONTACTS", "SOCIALS", "DOWNLOAD_BTN" -> {
                    if (key !in normalized) normalized.add(key)
                }
            }
        }
        if (!heroRendered) normalized.add(0, "HERO")
        defaultOrder.forEach { k ->
            val mapped = if (k == "COVER") "HERO" else k
            if (mapped !in normalized) normalized.add(mapped)
        }
        normalized.toList()
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Column(
            modifier = modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            parsedOrder.forEach { sectionKey ->
                when (sectionKey) {
                    "HERO" -> {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .shadow(6.dp, RoundedCornerShape(20.dp))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(76.dp)
                                        .shadow(8.dp, CircleShape)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(
                                                listOf(themeColors.primary, themeColors.accent)
                                            )
                                        )
                                        .border(2.dp, themeColors.border, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "🇾🇪",
                                        fontSize = 38.sp
                                    )
                                }

                                Text(
                                    text = appTitle,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = themeColors.textPrimary,
                                    textAlign = TextAlign.Center
                                )

                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = themeColors.accent.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.6f))
                                ) {
                                    Text(
                                        text = "الإصدار: $appVersion • موثق ✅",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = themeColors.accent,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                    )
                                }

                                Text(
                                    text = settingsState.aboutCustomInfo.ifBlank {
                                        settingsState.bannerContent.ifEmpty { "المنصة الذكية الأولى في اليمن لربط العملاء بالمهنيين، المحلات التجارية، المراكز الطبية، والمطاعم مباشرة." }
                                    },
                                    fontSize = 12.sp,
                                    color = themeColors.textSecondary,
                                    textAlign = TextAlign.Center,
                                    lineHeight = 18.sp
                                )
                            }
                        }
                    }

                    "ABOUT_CARD" -> {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, themeColors.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Star, contentDescription = null, tint = themeColors.accent, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("مميزات وخدمات التطبيق 🚀", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
                                }

                                val features = listOf(
                                    "🔧 فنيون ومهنيون معتمدون في جميع المحافظات والمدن اليمنية",
                                    "🛍️ دليل المتاجر، المطاعم، والكافيهات مع أرقام التواصل وساعات العمل",
                                    "🏥 المراكز الطبية والعيادات التخصصية والصيدليات المناوبة",
                                    "🏢 عروض العقارات والشقق والأراضي المباشرة بدون وسيط",
                                    "💼 إعلانات الوظائف والفرص الوظيفية المباشرة",
                                    "⚡ مساعد ذكي فوري AI لتلبية طلباتك والبحث عن أي خدمة",
                                    "🔒 نظام تشفير وحماية متقدم لكافة بياناتك واتصالاتك"
                                )

                                features.forEach { feature ->
                                    Text(
                                        text = feature,
                                        fontSize = 11.5.sp,
                                        color = themeColors.textPrimary,
                                        lineHeight = 18.sp
                                    )
                                }
                            }
                        }

                        Card(
                            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, themeColors.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Info, contentDescription = null, tint = themeColors.primary, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("معلومات النظام والأمان 🛡️", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.primary)
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("مستوى الحماية والاتصال:", fontSize = 11.5.sp, color = themeColors.textSecondary)
                                    Text("TLS 1.3 + PBKDF2 Auth", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF10B981))
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("الخوادم وقواعد البيانات:", fontSize = 11.5.sp, color = themeColors.textSecondary)
                                    Text("Cloud Firestore + Delta Cache", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("حالة المزامنة والاتصال:", fontSize = 11.5.sp, color = themeColors.textSecondary)
                                    Text(
                                        text = if (isNetworkConnected) "متصل ومحدث سحابياً 🟢" else "وضع الأوفلاين (كاش محلي) 🟡",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isNetworkConnected) Color(0xFF10B981) else Color(0xFFF59E0B)
                                    )
                                }
                            }
                        }
                    }

                    "CONTACTS" -> {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "📞 اتصل وتواصل مع إدارة التطبيق والدعم الفني:",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = themeColors.textPrimary
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Button(
                                        onClick = { openWhatsapp(supportWhatsapp) },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Send,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("💬 واتساب الدعم", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                                    }

                                    Button(
                                        onClick = { openDialer(supportPhone) },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Phone,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("📞 اتصال مباشر", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                                    }
                                }

                                if (supportEmail.isNotBlank()) {
                                    OutlinedButton(
                                        onClick = { openEmail(supportEmail) },
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, themeColors.border),
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Default.Email, contentDescription = null, tint = themeColors.textSecondary, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("📧 مراسلة عبر البريد: $supportEmail", color = themeColors.textSecondary, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }

                    "SOCIALS" -> {
                        val hasAnySocial =
                            (!settingsState.hideTelegram && settingsState.telegramUrl.isNotBlank()) ||
                                (!settingsState.hideWebsite && settingsState.websiteUrl.isNotBlank()) ||
                                (!settingsState.hideFacebook && settingsState.facebookUrl.isNotBlank()) ||
                                (!settingsState.hideTwitter && settingsState.twitterUrl.isNotBlank()) ||
                                (!settingsState.hideInstagram && settingsState.instagramUrl.isNotBlank()) ||
                                (!settingsState.hideYoutube && settingsState.youtubeUrl.isNotBlank())

                        if (hasAnySocial) {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, themeColors.primary.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Share, contentDescription = null, tint = themeColors.primary, modifier = Modifier.size(20.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("🌐 تابعنا عبر المنصات وموقعنا الرسمي:", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = themeColors.primary)
                                    }

                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (!settingsState.hideTelegram && settingsState.telegramUrl.isNotBlank()) {
                                            AboutSocialLinkItem("✈️", "قناة تيليجرام الرسمية (Telegram)", "انضمام ↗", Color(0xFF0088CC), themeColors.textPrimary) {
                                                openUrl(settingsState.telegramUrl)
                                            }
                                        }
                                        if (!settingsState.hideWebsite && settingsState.websiteUrl.isNotBlank()) {
                                            AboutSocialLinkItem("🌐", "الموقع الإلكتروني الرسمي للمنصة", "زيارة ↗", Color(0xFF059669), themeColors.textPrimary) {
                                                openUrl(settingsState.websiteUrl)
                                            }
                                        }
                                        if (!settingsState.hideFacebook && settingsState.facebookUrl.isNotBlank()) {
                                            AboutSocialLinkItem("📘", "صفحة فيسبوك الرسمية (Facebook)", "متابعة ↗", Color(0xFF1877F2), themeColors.textPrimary) {
                                                openUrl(settingsState.facebookUrl)
                                            }
                                        }
                                        if (!settingsState.hideTwitter && settingsState.twitterUrl.isNotBlank()) {
                                            AboutSocialLinkItem("𝕏", "حساب إكس / تويتر الرسمي (Twitter/X)", "متابعة ↗", Color(0xFF1DA1F2), themeColors.textPrimary) {
                                                openUrl(settingsState.twitterUrl)
                                            }
                                        }
                                        if (!settingsState.hideInstagram && settingsState.instagramUrl.isNotBlank()) {
                                            AboutSocialLinkItem("📸", "حساب انستغرام الرسمي (Instagram)", "متابعة ↗", Color(0xFFE1306C), themeColors.textPrimary) {
                                                openUrl(settingsState.instagramUrl)
                                            }
                                        }
                                        if (!settingsState.hideYoutube && settingsState.youtubeUrl.isNotBlank()) {
                                            AboutSocialLinkItem("▶️", "قناة يوتيوب الرسمية (YouTube)", "اشتراك ↗", Color(0xFFDC2626), themeColors.textPrimary) {
                                                openUrl(settingsState.youtubeUrl)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    "DOWNLOAD_BTN" -> {
                        if (settingsState.appDownloadUrl.isNotBlank()) {
                            Button(
                                onClick = { openUrl(settingsState.appDownloadUrl) },
                                colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = null,
                                    tint = themeColors.onPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "📥 تحميل وتحديث التطبيق المباشر (APK)",
                                    color = themeColors.onPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = "جميع الحقوق محفوظة © ${java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)} - $appTitle",
                color = themeColors.textSecondary,
                fontSize = 10.5.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
            )
        }
    }
}

@Composable
private fun AboutSocialLinkItem(
    emoji: String,
    title: String,
    actionLabel: String,
    brandColor: Color,
    textColor: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = brandColor.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, brandColor.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(emoji, fontSize = 16.sp)
                Text(title, color = textColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Text(actionLabel, color = brandColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}
