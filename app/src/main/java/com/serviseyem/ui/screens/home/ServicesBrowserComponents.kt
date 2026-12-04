package com.serviseyem.ui.screens.home

import android.content.Intent
import com.serviseyem.ui.*
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serviseyem.data.CategoryEntity
import com.serviseyem.data.CityEntity
import com.serviseyem.data.ProviderEntity
import com.serviseyem.ui.components.ProviderListSkeleton
import com.serviseyem.ui.theme.GemSurface3D
import com.serviseyem.utils.VisualThemePalette

import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController

@Composable
fun ServicesSearchBar(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    isFilterActive: Boolean,
    onFilterClick: () -> Unit,
    isSpeechSearchEnabled: Boolean,
    onVoiceClick: () -> Unit,
    themeColors: VisualThemePalette,
    focusRequestTick: Int = 0
) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(focusRequestTick) {
        if (focusRequestTick > 0) {
            try {
                focusRequester.requestFocus()
                keyboardController?.show()
            } catch (_: Exception) {
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = themeColors.surface,
        border = if (isFilterActive) BorderStroke(1.5.dp, themeColors.primary) else themeColors.borderCard,
        shadowElevation = if (themeColors.isDark) 2.dp else 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .wrapContentHeight()
            .padding(horizontal = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = "بحث",
                tint = themeColors.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))

            Box(
                modifier = Modifier
                    .weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                androidx.compose.foundation.text.BasicTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    singleLine = true,
                    maxLines = 1,
                    textStyle = androidx.compose.ui.text.TextStyle(
                        color = themeColors.textPrimary,
                        fontSize = 16.sp,
                        lineHeight = 24.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Start
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .testTag("search_text_input"),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(themeColors.primary),
                    decorationBox = { innerTextField ->
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "ابحث عن خدمة، متجر، فني...",
                                fontSize = 13.sp,
                                lineHeight = 20.sp,
                                color = themeColors.textSecondary,
                                maxLines = 2,
                                softWrap = true
                            )
                        }
                        innerTextField()
                    }
                )
            }

            if (searchQuery.isNotEmpty()) {
                IconButton(
                    onClick = { 
                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                        onSearchQueryChange("") 
                    },
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(Icons.Default.Clear, contentDescription = "مسح", tint = themeColors.textSecondary, modifier = Modifier.size(18.dp))
                }
            }

            if (isSpeechSearchEnabled) {
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                        onVoiceClick()
                    },
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("home_voice_search_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = "بحث صوتي",
                        tint = themeColors.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            VerticalDivider(
                modifier = Modifier.height(24.dp).padding(horizontal = 2.dp),
                color = themeColors.border
            )

            IconButton(
                onClick = {
                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                    onFilterClick()
                },
                modifier = Modifier
                    .size(44.dp)
                    .testTag("home_filter_button")
            ) {
                Icon(
                    imageVector = Icons.Default.FilterList,
                    contentDescription = "تصفية وبحث متقدم",
                    tint = if (isFilterActive) themeColors.primary else themeColors.textPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServicesFilterBottomSheet(
    onDismissRequest: () -> Unit,
    phoneOrNameFilter: String,
    onPhoneOrNameFilterChange: (String) -> Unit,
    activeCityId: String?,
    onCityIdFilterChange: (String?) -> Unit,
    citiesList: List<CityEntity>,
    neighborFilter: String,
    onNeighborFilterChange: (String) -> Unit,
    radiusKm: Int,
    onRadiusKmChange: (Int) -> Unit,
    isVipOnly: Boolean,
    onVipOnlyChange: () -> Unit,
    isAvailableOnly: Boolean,
    onAvailableOnlyChange: () -> Unit,
    filterByCurrentCityOnly: Boolean,
    onFilterByCurrentCityOnlyChange: (Boolean) -> Unit,
    currentUserResidence: String,
    maxSearchRadiusKm: Int,
    onResetFilters: () -> Unit,
    themeColors: VisualThemePalette
) {
    var isCityDropdownOpen by remember { mutableStateOf(false) }
    var citySearchQuery by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = if (themeColors.isDark) Color(0xFF0F172A) else themeColors.surface,
        contentColor = themeColors.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.Settings, contentDescription = null, tint = themeColors.accent, modifier = Modifier.size(18.dp))
                    Text("معايير التصفية والبحث المتقدم", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)
                }
                IconButton(onClick = onDismissRequest, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Clear, contentDescription = "إغلاق", tint = themeColors.textPrimary, modifier = Modifier.size(18.dp))
                }
            }

            HorizontalDivider(color = themeColors.textSecondary.copy(alpha = 0.2f))

            OutlinedTextField(
                value = phoneOrNameFilter,
                onValueChange = onPhoneOrNameFilterChange,
                placeholder = { Text("البحث بالاسم أو رقم الهاتف...", fontSize = 11.sp, color = themeColors.textSecondary) },
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = themeColors.textPrimary,
                    unfocusedTextColor = themeColors.textPrimary,
                    focusedBorderColor = themeColors.accent,
                    unfocusedBorderColor = themeColors.textSecondary.copy(alpha = 0.3f),
                    focusedContainerColor = if (themeColors.isDark) Color(0xFF1E293B) else themeColors.background,
                    unfocusedContainerColor = if (themeColors.isDark) Color(0xFF1E293B) else themeColors.background
                ),
                singleLine = true,
                shape = RoundedCornerShape(10.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("المدينة اليمنية:", fontSize = 10.sp, color = themeColors.textSecondary)
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(modifier = Modifier.fillMaxWidth()) {
                        val selectedCityName = citiesList.firstOrNull { it.id == activeCityId }?.nameAr ?: (if (activeCityId.isNullOrEmpty()) "كل المدن" else activeCityId ?: "كل المدن")
                        Box(
                            modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (themeColors.isDark) Color(0xFF1E293B) else themeColors.background)
                                    .border(1.dp, themeColors.accent.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                    .clickable { isCityDropdownOpen = true }
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = selectedCityName,
                                    fontSize = 11.sp,
                                    color = themeColors.textPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Icon(Icons.Default.ArrowDropDown, null, tint = themeColors.accent, modifier = Modifier.size(18.dp))
                            }
                        }

                        DropdownMenu(
                            expanded = isCityDropdownOpen,
                            onDismissRequest = { isCityDropdownOpen = false },
                            modifier = Modifier
                                    .background(if (themeColors.isDark) Color(0xFF0F172A) else themeColors.surface)
                                    .border(1.dp, themeColors.accent, RoundedCornerShape(8.dp))
                                    .width(220.dp)
                                    .heightIn(max = 280.dp)
                        ) {
                            OutlinedTextField(
                                value = citySearchQuery,
                                onValueChange = { 
                                    citySearchQuery = it
                                    if (it.isNotBlank()) {
                                        onCityIdFilterChange(it)
                                    }
                                },
                                placeholder = { Text("اكتب اسم المدينة...", fontSize = 10.sp, color = Color.Gray) },
                                singleLine = true,
                                modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = themeColors.textPrimary,
                                    unfocusedTextColor = themeColors.textPrimary,
                                    focusedContainerColor = if (themeColors.isDark) Color(0xFF1E293B) else themeColors.background,
                                    unfocusedContainerColor = if (themeColors.isDark) Color(0xFF1E293B) else themeColors.background
                                )
                            )

                            DropdownMenuItem(
                                text = { Text("🌍 كل المدن", color = themeColors.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                onClick = {
                                    onCityIdFilterChange(null)
                                    citySearchQuery = ""
                                    isCityDropdownOpen = false
                                }
                            )

                            val baseCities = listOf(
                                "صنعاء", "عدن", "تعز", "الحديدة", "إب", "حضرموت", "المكلا", "سيئون",
                                "مأرب", "ذمار", "حجة", "صعدة", "أبين", "لحج", "شبوة", "المهرة",
                                "عمران", "البيضاء", "الضالع", "ريمة", "المحويت", "سقطرى"
                            )
                            val dynamicCityNames = (citiesList.map { it.nameAr } + baseCities).distinct()
                            val filteredCityNames = if (citySearchQuery.isBlank()) dynamicCityNames else dynamicCityNames.filter { it.contains(citySearchQuery, ignoreCase = true) }

                            filteredCityNames.forEach { cityName ->
                                DropdownMenuItem(
                                    text = { Text("📍 $cityName", color = themeColors.textPrimary, fontSize = 11.sp) },
                                    onClick = {
                                        val matchingId = citiesList.firstOrNull { it.nameAr == cityName }?.id ?: cityName
                                        onCityIdFilterChange(matchingId)
                                        citySearchQuery = ""
                                        isCityDropdownOpen = false
                                    }
                                )
                            }
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text("المنطقة / الحي:", fontSize = 10.sp, color = themeColors.textSecondary)
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = neighborFilter,
                        onValueChange = { if (it.length <= 50) onNeighborFilterChange(it) },
                        placeholder = { Text("مثال: حدة، الحصبة...", fontSize = 11.sp, color = themeColors.textSecondary) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = themeColors.textPrimary,
                            unfocusedTextColor = themeColors.textPrimary,
                            focusedBorderColor = themeColors.accent,
                            unfocusedBorderColor = themeColors.textSecondary.copy(alpha = 0.3f),
                            focusedContainerColor = if (themeColors.isDark) Color(0xFF1E293B) else themeColors.background,
                            unfocusedContainerColor = if (themeColors.isDark) Color(0xFF1E293B) else themeColors.background
                        ),
                        singleLine = true,
                        shape = RoundedCornerShape(8.dp)
                    )
                }
            }

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("نطاق البحث الجغرافي:", fontSize = 11.sp, color = themeColors.textPrimary)
                    Text("$radiusKm كم", fontSize = 11.sp, color = themeColors.accent, fontWeight = FontWeight.Bold)
                }
                Slider(
                    value = radiusKm.toFloat(),
                    onValueChange = { onRadiusKmChange(it.toInt().coerceAtMost(maxSearchRadiusKm)) },
                    valueRange = 5f..50f,
                    steps = 5,
                    colors = SliderDefaults.colors(thumbColor = themeColors.accent, activeTrackColor = themeColors.accent)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = isVipOnly,
                        onCheckedChange = { onVipOnlyChange() },
                        colors = CheckboxDefaults.colors(checkedColor = themeColors.accent)
                    )
                    Text("الذهبيون VIP", fontSize = 11.sp, color = themeColors.textPrimary)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = isAvailableOnly,
                        onCheckedChange = { onAvailableOnlyChange() },
                        colors = CheckboxDefaults.colors(checkedColor = Color(0xFF10B981))
                    )
                    Text("المتاحون الآن ⚡", fontSize = 11.sp, color = themeColors.textPrimary)
                }
            }

            Row(
                modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = filterByCurrentCityOnly,
                    onCheckedChange = onFilterByCurrentCityOnlyChange,
                    colors = CheckboxDefaults.colors(checkedColor = Color(0xFF10B981))
                )
                Text(
                    text = if (currentUserResidence.isNotBlank()) "تصفية حسب مدينتي ($currentUserResidence)" else "تصفية عروض مدينتي القريبة",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF10B981)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onResetFilters,
                    colors = ButtonDefaults.buttonColors(containerColor = Color.DarkGray),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 44.dp)
                ) {
                    Text("إعادة ضبط 🔄", color = Color.White, fontSize = 11.5.sp)
                }

                Button(
                    onClick = onDismissRequest,
                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 44.dp)
                ) {
                    Text("تطبيق الفلاتر ✅", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                }
            }
        }
    }
}

@Composable
fun ServicesCityTabs(
    activeCityId: String?,
    onCityClick: (String?) -> Unit,
    citiesList: List<CityEntity>,
    themeColors: VisualThemePalette
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Text(
            text = "🌍 اختر المدينة لعرض الخدمات المحلية:",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = themeColors.textSecondary,
            modifier = Modifier.padding(bottom = 6.dp)
        )
        Row(
            modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val isAllSelected = activeCityId == null
            Surface(
                modifier = Modifier
                        .clickable { onCityClick(null) }
                        .testTag("city_tab_all"),
                shape = RoundedCornerShape(20.dp),
                color = if (isAllSelected) themeColors.primary else themeColors.surface,
                border = BorderStroke(1.dp, if (isAllSelected) Color.Transparent else themeColors.border)
            ) {
                Text(
                    text = "🌍 كل المدن",
                    color = if (isAllSelected) themeColors.onPrimary else themeColors.textPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }

            citiesList.forEach { city ->
                val isSelected = activeCityId == city.id
                Surface(
                    modifier = Modifier
                            .clickable { onCityClick(city.id) }
                            .testTag("city_tab_${city.id}"),
                    shape = RoundedCornerShape(20.dp),
                    color = if (isSelected) themeColors.primary else themeColors.surface,
                    border = BorderStroke(1.dp, if (isSelected) Color.Transparent else themeColors.border)
                ) {
                    Text(
                        text = city.nameAr,
                        color = if (isSelected) themeColors.onPrimary else themeColors.textPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ServicesCategoryChips(
    categories: List<CategoryEntity>,
    selectedCategory: String?,
    onCategorySelect: (String?) -> Unit,
    themeColors: VisualThemePalette,
    onTabChange: (String) -> Unit,
    storesTabName: String,
    propertiesTabName: String
) {
    val mainCats = remember(categories) {
        categories.filter { it.isMainCategory || it.parentId.isNullOrEmpty() }
    }
    val displayCats = if (mainCats.isNotEmpty()) mainCats else categories

    val activeSubCategories = remember(selectedCategory, categories) {
        if (selectedCategory != null) {
            categories.filter { it.parentId == selectedCategory }
        } else {
            emptyList()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "📂 الأقسام والتخصصات الرئيسية:",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = themeColors.textPrimary
            )
            if (selectedCategory != null) {
                Text(
                    text = "عرض الكل 🔄",
                    fontSize = 10.sp,
                    color = themeColors.primary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onCategorySelect(null) }
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
        }

        if (selectedCategory == null) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val columns = when {
                    maxWidth < 340.dp -> 1
                    maxWidth < 600.dp -> 2
                    else -> 3
                }
                val chunkedCats = remember(displayCats, columns) { displayCats.chunked(columns) }
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    chunkedCats.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowItems.forEach { cat ->
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 64.dp)
                                        .wrapContentHeight()
                                        .clickable {
                                            if (cat.id == "stores" || cat.parentId == "stores" || cat.id == "restaurants") {
                                                onTabChange(storesTabName)
                                                onCategorySelect(cat.id)
                                            } else if (cat.id == "realestate" || cat.parentId == "realestate" || cat.id == "jobs") {
                                                onTabChange(propertiesTabName)
                                                onCategorySelect(cat.id)
                                            } else {
                                                onTabChange("الرئيسية")
                                                onCategorySelect(cat.id)
                                            }
                                        }
                                        .testTag("category_grid_${cat.id}"),
                                    shape = RoundedCornerShape(16.dp),
                                    color = themeColors.surface,
                                    border = themeColors.borderCard,
                                    shadowElevation = if (themeColors.isDark) 2.dp else 4.dp
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        // 3D Sculpted Icon Container
                                        val catIconKind = when {
                                            cat.id.contains("medical", true) || cat.name.contains("طب") -> com.serviseyem.ui.theme.Icon3DKind.MEDICAL
                                            cat.id.contains("restaurant", true) || cat.name.contains("مطعم") || cat.name.contains("مطاعم") -> com.serviseyem.ui.theme.Icon3DKind.RESTAURANTS
                                            cat.id.contains("store", true) || cat.name.contains("متاجر") || cat.name.contains("محلات") -> com.serviseyem.ui.theme.Icon3DKind.STORES
                                            cat.id.contains("realestate", true) || cat.id.contains("prop", true) || cat.name.contains("عقار") -> com.serviseyem.ui.theme.Icon3DKind.PROPERTIES
                                            cat.id.contains("job", true) || cat.name.contains("وظائف") -> com.serviseyem.ui.theme.Icon3DKind.JOBS
                                            cat.id.contains("delivery", true) || cat.name.contains("توصيل") -> com.serviseyem.ui.theme.Icon3DKind.DELIVERY
                                            cat.id.contains("clean", true) || cat.name.contains("منزل") -> com.serviseyem.ui.theme.Icon3DKind.HOME_SERVICES
                                            else -> com.serviseyem.ui.theme.Icon3DKind.TECHNICIANS
                                        }
                                        com.serviseyem.ui.theme.OrbSurface3D(
                                            size = 44.dp,
                                            shapeRadius = 13.dp,
                                            themeColors = themeColors
                                        ) {
                                            com.serviseyem.ui.theme.Sculpted3DIcon(
                                                kind = catIconKind,
                                                themeColors = themeColors,
                                                size = 30.dp,
                                                contentDescription = cat.name
                                            )
                                        }

                                        Column(
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Text(
                                                text = cat.name,
                                                color = themeColors.textPrimary,
                                                fontSize = 13.sp,
                                                lineHeight = 19.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 2,
                                                softWrap = true
                                            )
                                            val subCount = categories.count { it.parentId == cat.id }
                                            Text(
                                                text = if (subCount > 0) "📌 $subCount أقسام" else "💼 دليل الخدمة",
                                                color = themeColors.primary,
                                                fontSize = 10.sp,
                                                lineHeight = 15.sp,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }
                                }
                            }
                            if (rowItems.size < columns) {
                                repeat(columns - rowItems.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val isAllSelected = selectedCategory == null
                Surface(
                    modifier = Modifier
                            .clickable { onCategorySelect(null) }
                            .testTag("category_chip_all"),
                    shape = RoundedCornerShape(20.dp),
                    color = if (isAllSelected) themeColors.primary else themeColors.surface,
                    border = BorderStroke(1.dp, if (isAllSelected) Color.Transparent else themeColors.border)
                ) {
                    Text(
                        text = "✨ الكل",
                        color = if (isAllSelected) themeColors.onPrimary else themeColors.textPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }

                displayCats.forEach { cat ->
                    val isSelected = selectedCategory == cat.id
                    val hasSub = categories.any { it.parentId == cat.id }
                    Surface(
                        modifier = Modifier
                                .clickable {
                                    if (cat.id == "stores" || cat.parentId == "stores" || cat.id == "restaurants") {
                                        onTabChange(storesTabName)
                                        onCategorySelect(cat.id)
                                    } else if (cat.id == "realestate" || cat.parentId == "realestate" || cat.id == "jobs") {
                                        onTabChange(propertiesTabName)
                                        onCategorySelect(cat.id)
                                    } else {
                                        onTabChange("الرئيسية")
                                        if (isSelected) onCategorySelect(null)
                                        else onCategorySelect(cat.id)
                                    }
                                }
                                .testTag("category_chip_${cat.id}"),
                        shape = RoundedCornerShape(20.dp),
                        color = if (isSelected) themeColors.primary else themeColors.surface,
                        border = BorderStroke(1.dp, if (isSelected) Color.Transparent else themeColors.border)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(cat.icon, fontSize = 12.sp)
                            Text(
                                text = cat.name,
                                color = if (isSelected) themeColors.onPrimary else themeColors.textPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            if (hasSub) {
                                Icon(
                                    imageVector = if (isSelected) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = if (isSelected) themeColors.onPrimary else themeColors.textSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (activeSubCategories.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = themeColors.surface,
                border = themeColors.borderCard,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(8.dp)) {
                    Text(
                        text = "الخدمات الفرعية والتخصصات الدقيقة:",
                        fontSize = 10.sp,
                        color = themeColors.primary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                    Row(
                        modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        activeSubCategories.forEach { subCat ->
                            Surface(
                                modifier = Modifier.clickable {
                                    onCategorySelect(subCat.id)
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selectedCategory == subCat.id) themeColors.primary else themeColors.tint,
                                border = BorderStroke(0.6.dp, if (selectedCategory == subCat.id) Color.Transparent else themeColors.border)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(subCat.icon, fontSize = 10.sp)
                                    Text(
                                        text = subCat.name,
                                        color = if (selectedCategory == subCat.id) themeColors.onPrimary else themeColors.textPrimary,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
