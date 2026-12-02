@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.serviseyem.ui.screens.dashboard
import com.serviseyem.ui.*

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serviseyem.data.BookingEntity
import com.serviseyem.ui.MainViewModel
import com.serviseyem.utils.VisualThemePalette

/**
 * 👤 ClientPersonalAccountDashboard - لوحة الحساب الشخصي للعميل
 * تتيح استعراض بيانات الحساب، طلبات الحجز المباشرة، والمحادثة مع الدعم الفني
 */
@Composable
fun ClientPersonalAccountDashboard(
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    context: Context = androidx.compose.ui.platform.LocalContext.current,
    currentUserName: String = viewModel.currentUserName.collectAsState().value,
    currentUserPhone: String = viewModel.currentUserPhone.collectAsState().value,
    currentUserResidence: String = viewModel.currentUserResidence.collectAsState().value,
    currentUserId: String = viewModel.currentUserId.collectAsState().value,
    bookings: List<BookingEntity> = viewModel.bookings.collectAsState().value,
    onShowRegistrationFormsAnyway: () -> Unit = { viewModel.navigateToScreen(AppScreens.REGISTER_FORM) },
    onNavigateToSupportChat: () -> Unit = { viewModel.navigateTo("CHAT_SUPPORT") }
) {
    var showOfflineWalletDialog by remember { mutableStateOf(false) }
    var showDailyChallengeDialog by remember { mutableStateOf(false) }
    val settingsState by viewModel.settings.collectAsState()
    val activeThemeMode by viewModel.userThemeOverride.collectAsState()
    val userPoints by viewModel.currentUserPoints.collectAsState()

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
        // Welcome Header
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
            border = BorderStroke(1.dp, themeColors.accent)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(themeColors.accent.copy(alpha = 0.2f))
                        .border(2.dp, themeColors.accent, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text("👤", fontSize = 32.sp)
                }
                Text(
                    text = "مرحباً بك: $currentUserName",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "الحساب الشخصي والتحكم الموحد بالخدمات",
                    fontSize = 11.5.sp,
                    color = themeColors.textSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }

        // Account Details Card
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("📋 بيانات الحساب الموثقة:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("📱 رقم الهاتف:", fontSize = 11.sp, color = themeColors.textSecondary)
                    Text(currentUserPhone, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
                HorizontalDivider(color = Color.Gray.copy(alpha = 0.2f))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("📍 منطقة السكن:", fontSize = 11.sp, color = themeColors.textSecondary)
                    Text(currentUserResidence, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }

        // Theme Selector & Smart Super-Dashboard Controls
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
            border = BorderStroke(1.dp, themeColors.border)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("🎨 المظهر والراحة البصرية", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
                    Text("🏅 نقاطي: $userPoints", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF10B981))
                }
                if (settingsState.forceAdminTheme) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = themeColors.background,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "🔒 الثيم الافتراضي موحّد ومعتمد رسمياً من قِبل الإدارة (${settingsState.activeThemeId})",
                            fontSize = 10.5.sp,
                            color = themeColors.textSecondary,
                            modifier = Modifier.padding(8.dp),
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "AUTO" to "تلقائي 🔄",
                            "mint_breeze" to "نعناعي فاتح ❄️",
                            "sage_olive" to "زيتوني فاتح 🌿",
                            "royal_navy_gold" to "بحري وذهب 👑",
                            "petrol_cyan" to "بترولي فاخر 💠",
                            "emerald_peacock" to "زمردي طاووسي 🦚",
                            "royal_blue" to "ملكي 👑",
                            "gold_black" to "ذهب ⚫",
                            "emerald" to "زمردي 🟢",
                            "royal_purple" to "أرجواني 🟣",
                            "ocean" to "محيطي 🌊",
                            "rose_gold" to "وردي 🌸",
                            "AMOLED_BLACK" to "AMOLED",
                            "SEPIA_HERITAGE" to "تراثي"
                        ).forEach { (mode, label) ->
                            val selected = activeThemeMode.equals(mode, ignoreCase = true)
                            Surface(
                                onClick = {
                                    com.serviseyem.utils.HapticFeedbackHelper.tick(context)
                                    viewModel.setUserThemeOverride(context, mode)
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) themeColors.primary else themeColors.background,
                                border = BorderStroke(1.dp, if (selected) themeColors.primary else themeColors.border)
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected) themeColors.onPrimary else themeColors.textPrimary,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp)
                                )
                            }
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            com.serviseyem.utils.HapticFeedbackHelper.click(context)
                            showOfflineWalletDialog = true
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 44.dp)
                    ) {
                        Text("💳 سند QR أوفلاين", fontSize = 10.5.sp, color = themeColors.textPrimary, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            com.serviseyem.utils.HapticFeedbackHelper.click(context)
                            showDailyChallengeDialog = true
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 44.dp)
                    ) {
                        Text("🏆 تحدي اليوم", fontSize = 10.5.sp, color = themeColors.accent, fontWeight = FontWeight.Bold)
                    }
                }
                Button(
                    onClick = {
                        com.serviseyem.utils.HapticFeedbackHelper.click(context)
                        viewModel.navigateToScreen(AppScreens.COMMUNITY_HUB)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
                ) {
                    Text("🇾🇪 دخول مجمع اليمن التعاوني (مهام، سفر، طاقة، هدايا)", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Live Chat Support Button
        Button(
            onClick = { onNavigateToSupportChat() },
            colors = ButtonDefaults.buttonColors(containerColor = themeColors.primary),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().height(46.dp)
        ) {
            Icon(imageVector = Icons.Default.Email, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("💬 محادثة فورية مباشرة مع الإدارة والدعم الفني", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
        }

        // Bookings section
        Text("📅 طلبات وحجوزات الخدمة الخاصة بك:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
        val myBookings = remember(bookings, currentUserId, currentUserPhone) { 
            bookings.filter { 
                (it.clientUserId.isNotBlank() && it.clientUserId == currentUserId) ||
                (it.clientId.isNotBlank() && it.clientId == currentUserId) ||
                (it.customerPhone.isNotBlank() && it.customerPhone == currentUserPhone)
            } 
        }

        if (myBookings.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "لم تقم بإجراء أي حجوزات بعد. بمجرد قيامك بالحجز، ستظهر تفاصيل الحجز هنا مباشرة.",
                    fontSize = 11.sp,
                    color = themeColors.textSecondary,
                    modifier = Modifier.padding(14.dp),
                    textAlign = TextAlign.Center
                )
            }
        } else {
            myBookings.forEach { b ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, Color.Gray.copy(alpha = 0.2f))
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("الطلب #${b.bookingNumber}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
                            Text(b.status, fontSize = 10.sp, color = themeColors.accent)
                        }
                        Text("الفني: ${b.providerName}", fontSize = 11.sp, color = Color.White)
                        Text("الموعد: ${b.dateString} - ${b.timeString}", fontSize = 10.sp, color = Color.LightGray)
                    }
                }
            }
        }

        // Bottom Actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onShowRegistrationFormsAnyway,
                colors = ButtonDefaults.buttonColors(containerColor = themeColors.surface),
                border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.weight(1f).heightIn(min = 44.dp)
            ) {
                Text("💼 الانضمام كشريك", color = themeColors.accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            }
            Button(
                onClick = { viewModel.logout(context) },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7F1D1D).copy(alpha = 0.3f)),
                border = BorderStroke(1.dp, Color.Red),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.weight(1f).heightIn(min = 44.dp)
            ) {
                Text("🚪 تسجيل الخروج", color = Color.Red, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            }
        }
    }
    }

    if (showOfflineWalletDialog) {
        com.serviseyem.ui.dialogs.OfflineWalletAndReceiptDialog(
            viewModel = viewModel,
            themeColors = themeColors,
            onDismiss = { showOfflineWalletDialog = false }
        )
    }

    if (showDailyChallengeDialog) {
        com.serviseyem.ui.dialogs.DailyChallengeDialog(
            viewModel = viewModel,
            themeColors = themeColors,
            onDismiss = { showDailyChallengeDialog = false }
        )
    }
}
