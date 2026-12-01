package com.serviseyem.ui.screens.community

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serviseyem.data.community.*
import com.serviseyem.ui.MainViewModel
import com.serviseyem.ui.components.PoeticLoadingView
import com.serviseyem.utils.HapticFeedbackHelper
import com.serviseyem.utils.RoadHazard
import com.serviseyem.utils.RoadHazardManager
import com.serviseyem.utils.VisualThemePalette
import kotlinx.coroutines.launch

/**
 * 🇾🇪 CommunityHubScreen
 * المجمع الخدمي التعاوني الشامل لليمن:
 * 1. سوق الأعمال الحرة والأسر المنتجة (Micro-Gigs)
 * 2. رفيق السفر بين المحافظات + رادار بلاغات الطرق
 * 3. شبكة الطاقة والمولدات والطاقة الشمسية
 * 4. مبادرة الهدية المعلقة (Suspended Pay)
 * 5. سفراء الخدمة الميدانيون (Community Scouts)
 */
@Composable
fun CommunityHubScreen(
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onBackClick: () -> Unit
) {
    BackHandler { onBackClick() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { CommunityHubRepository() }
    val userName by viewModel.currentUserName.collectAsState()
    val userPhone by viewModel.currentUserPhone.collectAsState()
    val activeCity by viewModel.filterCityId.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var showCreateDialog by remember { mutableStateOf(false) }

    var gigs by remember { mutableStateOf<List<MicroGigEntity>>(emptyList()) }
    var routes by remember { mutableStateOf<List<TravelCompanionRoute>>(emptyList()) }
    var hazards by remember { mutableStateOf<List<RoadHazard>>(emptyList()) }
    var stations by remember { mutableStateOf<List<EnergyStationListing>>(emptyList()) }
    var gifts by remember { mutableStateOf<List<SuspendedGiftEntity>>(emptyList()) }
    var scouts by remember { mutableStateOf<List<ServiceScoutEntity>>(emptyList()) }

    fun loadAll() {
        scope.launch {
            isLoading = true
            repo.fetchMicroGigs().onSuccess { gigs = it }
            repo.fetchTravelRoutes().onSuccess { routes = it }
            hazards = RoadHazardManager.getActiveHazards(context)
            repo.fetchEnergyStations().onSuccess { stations = it }
            repo.fetchSuspendedGifts().onSuccess { gifts = it }
            repo.fetchServiceScouts().onSuccess { scouts = it }
            isLoading = false
        }
    }

    LaunchedEffect(Unit) { loadAll() }

    val tabs = listOf(
        "🛠️ مهام سريعة",
        "🚌 رفيق السفر",
        "⚡ الطاقة والشمسية",
        "🤝 الهدية المعلقة",
        "🌟 سفراء الخدمة"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(onClick = onBackClick) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = themeColors.textPrimary)
                }
                Column {
                    Text("مجمع اليمن التعاوني الشامل 🇾🇪", color = themeColors.accent, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                    Text("مبادرات محلية، سفر آمن، وطاقة بديلة", color = themeColors.textSecondary, fontSize = 11.sp)
                }
            }
            FilledTonalButton(
                onClick = {
                    HapticFeedbackHelper.click(context)
                    showCreateDialog = true
                },
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("إضافة", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            }
        }

        // Tabs Row
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(tabs.indices.toList()) { idx ->
                val active = selectedTab == idx
                Surface(
                    onClick = {
                        HapticFeedbackHelper.tick(context)
                        selectedTab = idx
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = if (active) themeColors.accent else themeColors.surface,
                    border = BorderStroke(1.dp, if (active) themeColors.accent else themeColors.border)
                ) {
                    Text(
                        text = tabs[idx],
                        color = if (active) Color.Black else themeColors.textPrimary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }

        if (isLoading) {
            PoeticLoadingView(accentColor = themeColors.accent)
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 100.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (selectedTab) {
                    0 -> {
                        if (gigs.isEmpty()) {
                            item { EmptyCommunityNotice("لا توجد مهام أو عروض أسر منتجة مضافة بعد. اضغط «إضافة» لنشر مهارة أو خدمة سريعة!", themeColors) }
                        } else {
                            items(gigs, key = { it.id }) { gig ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, themeColors.border)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(gig.title, color = themeColors.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                            Text("${gig.price.toLong()} ${gig.currency}", color = Color(0xFF10B981), fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                                        }
                                        Text("${gig.category} • ${gig.city}", color = themeColors.accent, fontSize = 11.sp)
                                        if (gig.description.isNotBlank()) {
                                            Text(gig.description, color = themeColors.textSecondary, fontSize = 12.sp)
                                        }
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text("المُعلن: ${gig.creatorName}", color = themeColors.textSecondary, fontSize = 11.sp)
                                            if (gig.creatorPhone.isNotBlank()) {
                                                OutlinedButton(onClick = {
                                                    runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${gig.creatorPhone}"))) }
                                                }) {
                                                    Text("📞 تواصل", fontSize = 11.sp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        if (hazards.isNotEmpty()) {
                            item {
                                Surface(
                                    color = Color(0xFF7F1D1D).copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.5f))
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("⚠️ تنبيهات الطرق النشطة (${hazards.size})", color = Color(0xFFFCA5A5), fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                                        hazards.take(4).forEach { h ->
                                            Text("• ${h.typeLabelArabic}: ${h.description.ifBlank { "عائق مروري مسجل" }}", color = themeColors.textPrimary, fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }
                        if (routes.isEmpty()) {
                            item { EmptyCommunityNotice("لا توجد رحلات مضافة حالياً. شارك رحلتك بين المحافظات بالضغط على «إضافة»!", themeColors) }
                        } else {
                            items(routes, key = { it.id }) { r ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, themeColors.border)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("🚐 ${r.fromCity} ⬅️ ${r.toCity}", color = themeColors.accent, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                                            Text("${r.farePerSeat.toLong()} ${r.currency}", color = Color(0xFF10B981), fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                                        }
                                        Text("السائق: ${r.driverName} • المقاعد: ${r.seatsAvailable} • الانطلاق: ${r.departureTime}", color = themeColors.textSecondary, fontSize = 11.5.sp)
                                        if (r.driverPhone.isNotBlank()) {
                                            OutlinedButton(onClick = {
                                                runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${r.driverPhone}"))) }
                                            }) {
                                                Text("📞 حجز مقعد / اتصال", fontSize = 11.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        if (stations.isEmpty()) {
                            item { EmptyCommunityNotice("لا توجد محطات طاقة أو مولدات مضافة بعد. أضف أقرب محطة طاقة شمسية أو مولد في حارتك!", themeColors) }
                        } else {
                            items(stations, key = { it.id }) { st ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, themeColors.border)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("⚡ ${st.name}", color = themeColors.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                            Text(st.status, color = Color(0xFF10B981), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                        }
                                        Text("${st.stationType} • ${st.city} - ${st.neighborhood}", color = themeColors.accent, fontSize = 11.5.sp)
                                        if (st.tariffInfo.isNotBlank()) {
                                            Text("التعرفة: ${st.tariffInfo}", color = themeColors.textSecondary, fontSize = 11.5.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    3 -> {
                        if (gifts.isEmpty()) {
                            item { EmptyCommunityNotice("لا توجد هدايا معلقة حالياً. ساهم بنشر قسيمة خدمة أو وجبة معلقة!", themeColors) }
                        } else {
                            items(gifts, key = { it.id }) { g ->
                                val isOpen = g.status == "OPEN"
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, if (isOpen) Color(0xFF10B981).copy(alpha = 0.6f) else themeColors.border)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("🎁 ${g.title}", color = themeColors.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                            Text(if (isOpen) "متاح 🟢" else "تم الاستفادة ✓", color = if (isOpen) Color(0xFF10B981) else themeColors.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                        Text("المتبرع: ${g.donorName} • الجهة: ${g.partnerName.ifBlank { g.city }} • القيمة: ${g.amountValue.toLong()} ${g.currency}", color = themeColors.textSecondary, fontSize = 11.5.sp)
                                        if (isOpen) {
                                            Button(
                                                onClick = {
                                                    scope.launch {
                                                        repo.claimSuspendedGift(g.id, userName.ifBlank { "مستفيد" })
                                                            .onSuccess {
                                                                HapticFeedbackHelper.success(context)
                                                                Toast.makeText(context, "✅ تم حجز الهدية المعلقة بنجاح!", Toast.LENGTH_SHORT).show()
                                                                loadAll()
                                                            }
                                                    }
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                                                shape = RoundedCornerShape(10.dp)
                                            ) {
                                                Text("حجز والاستفادة من الهدية", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    4 -> {
                        if (scouts.isEmpty()) {
                            item { EmptyCommunityNotice("لم ينضم سفراء خدمة في منطقتك بعد. كن أول سفير خدمي لمساعدة كبار السن والأهالي!", themeColors) }
                        } else {
                            items(scouts, key = { it.id }) { s ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, themeColors.border)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("🌟 السفير: ${s.name}", color = themeColors.accent, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                                        Text("المنطقة: ${s.city} - ${s.neighborhood}", color = themeColors.textPrimary, fontSize = 12.sp)
                                        if (s.bio.isNotBlank()) Text(s.bio, color = themeColors.textSecondary, fontSize = 11.5.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CommunityCreateItemDialog(
            tabIndex = selectedTab,
            defaultName = userName,
            defaultPhone = userPhone,
            defaultCity = activeCity.orEmpty().ifBlank { "صنعاء" },
            themeColors = themeColors,
            onDismiss = { showCreateDialog = false },
            onSubmit = { action ->
                scope.launch {
                    val res = action(repo)
                    res.onSuccess {
                        HapticFeedbackHelper.success(context)
                        Toast.makeText(context, "✅ تم النشر بنجاح!", Toast.LENGTH_SHORT).show()
                        showCreateDialog = false
                        loadAll()
                    }.onFailure {
                        Toast.makeText(context, "❌ تعذر الحفظ: ${it.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
    }
}

@Composable
private fun EmptyCommunityNotice(text: String, themeColors: VisualThemePalette) {
    Surface(
        color = themeColors.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, themeColors.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = text,
            color = themeColors.textSecondary,
            fontSize = 12.5.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(24.dp)
        )
    }
}

@Composable
private fun CommunityCreateItemDialog(
    tabIndex: Int,
    defaultName: String,
    defaultPhone: String,
    defaultCity: String,
    themeColors: VisualThemePalette,
    onDismiss: () -> Unit,
    onSubmit: (suspend (CommunityHubRepository) -> Result<Unit>) -> Unit
) {
    var field1 by remember { mutableStateOf("") }
    var field2 by remember { mutableStateOf(defaultCity) }
    var field3 by remember { mutableStateOf("") }
    var priceField by remember { mutableStateOf("") }
    var phoneField by remember { mutableStateOf(defaultPhone) }

    val dialogTitle = when (tabIndex) {
        0 -> "نشر مهمة حرة / منتج أسرة منتجة"
        1 -> "نشر رحلة رفيق سفر"
        2 -> "إضافة محطة طاقة / مولد"
        3 -> "إضافة هدية معلقة (صدقة)"
        else -> "التسجيل كسفير خدمة ميداني"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = themeColors.surface,
        title = { Text(dialogTitle, color = themeColors.accent, fontSize = 14.5.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = field1,
                    onValueChange = { field1 = it },
                    label = {
                        Text(
                            when (tabIndex) {
                                0 -> "عنوان الخدمة / المهمة"
                                1 -> "مدينة الانطلاق (مثال: صنعاء)"
                                2 -> "اسم المحطة أو المولد"
                                3 -> "وصف الهدية المعلقة"
                                else -> "الاسم الكامل للسفير"
                            },
                            fontSize = 12.sp
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = field2,
                    onValueChange = { field2 = it },
                    label = {
                        Text(
                            when (tabIndex) {
                                1 -> "مدينة الوصول (مثال: عدن)"
                                else -> "المدينة / الحي"
                            },
                            fontSize = 12.sp
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = field3,
                    onValueChange = { field3 = it },
                    label = {
                        Text(
                            when (tabIndex) {
                                0 -> "التفاصيل"
                                1 -> "وقت الانطلاق (مثال: غداً 7 صباحاً)"
                                2 -> "التعرفة والنوع (مثال: 250 ر.ي/كيلوواط)"
                                3 -> "الجهة المنفذة (مطعم / متجر / فني)"
                                else -> "نبذة عن المنطقة والخدمات"
                            },
                            fontSize = 12.sp
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (tabIndex in listOf(0, 1, 3)) {
                    OutlinedTextField(
                        value = priceField,
                        onValueChange = { priceField = it.filter { ch -> ch.isDigit() } },
                        label = { Text(if (tabIndex == 1) "التكلفة للمقعد (ر.ي)" else "القيمة (ر.ي)", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = phoneField,
                    onValueChange = { phoneField = it },
                    label = { Text("رقم التواصل", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = priceField.toDoubleOrNull() ?: 0.0
                    onSubmit { repo ->
                        when (tabIndex) {
                            0 -> repo.publishMicroGig(MicroGigEntity(title = field1.ifBlank { "مهمة سريعة" }, description = field3, creatorName = defaultName.ifBlank { "مستخدم" }, creatorPhone = phoneField, city = field2, price = amt))
                            1 -> repo.publishTravelRoute(TravelCompanionRoute(driverName = defaultName.ifBlank { "سائق" }, driverPhone = phoneField, fromCity = field1.ifBlank { "صنعاء" }, toCity = field2.ifBlank { "عدن" }, departureTime = field3.ifBlank { "قريباً" }, farePerSeat = amt))
                            2 -> repo.publishEnergyStation(EnergyStationListing(name = field1.ifBlank { "محطة طاقة" }, city = field2, tariffInfo = field3, phone = phoneField))
                            3 -> repo.publishSuspendedGift(SuspendedGiftEntity(title = field1.ifBlank { "وجبة / خدمة معلقة" }, donorName = defaultName.ifBlank { "فاعل خير" }, partnerName = field3, city = field2, amountValue = amt))
                            else -> repo.registerServiceScout(ServiceScoutEntity(name = field1.ifBlank { defaultName }, phone = phoneField, city = field2, bio = field3))
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent)
            ) {
                Text("نشر ✅", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء", color = themeColors.textSecondary) }
        }
    )
}
