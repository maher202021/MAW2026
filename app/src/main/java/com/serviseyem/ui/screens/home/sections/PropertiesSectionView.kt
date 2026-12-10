package com.serviseyem.ui.screens.home.sections

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serviseyem.data.PropertyEntity
import com.serviseyem.domain.isAdmin
import com.serviseyem.ui.MainViewModel
import com.serviseyem.ui.components.BespokePremiumSystem
import com.serviseyem.ui.setActiveBrowserTab
import com.serviseyem.ui.toggleFavorite
import com.serviseyem.utils.VisualThemePalette
import com.serviseyem.utils.formatPriceWithCurrency

import android.content.Context
import android.content.Intent
import androidx.compose.ui.platform.LocalContext

/**
 * 🏢 PropertiesSectionView - عرض العقارات والاستثمارات بتصميم عصري فخم ومتجاوب مع الثيمات
 */
@Composable
fun PropertiesSectionView(
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onPropertyClick: (PropertyEntity) -> Unit,
    onCreatePropertyClick: () -> Unit
) {
    val context = LocalContext.current
    val allProperties by viewModel.properties.collectAsState()
    val currentUserId by viewModel.currentUserId.collectAsState()
    val adminRole by viewModel.adminRole.collectAsState()
    val favoriteIds by viewModel.favoriteIds.collectAsState()
    val userLat by viewModel.userLatitude.collectAsState()
    val userLng by viewModel.userLongitude.collectAsState()
    val isAdminUser = adminRole.isAdmin()

    val propertiesList = remember(allProperties, currentUserId, adminRole) {
        allProperties.filter { 
            !it.isDeleted && (it.isApproved || it.ownerId == currentUserId || isAdminUser)
        }
    }
    var selectedSubCategory by remember { mutableStateOf("الكل") }

    val subCategories = listOf("الكل", "إيجار", "بيع", "شقق", "فلل", "أراضي", "محلات")

    val filteredProperties = remember(propertiesList, selectedSubCategory) {
        if (selectedSubCategory == "الكل") propertiesList
        else propertiesList.filter {
            it.propertyType.contains(selectedSubCategory, ignoreCase = true) ||
            it.title.contains(selectedSubCategory, ignoreCase = true) ||
            it.description.contains(selectedSubCategory, ignoreCase = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(themeColors.background)
            .padding(bottom = 20.dp)
    ) {
        // 0. Top Back Header
        BespokePremiumSystem.SectionBackHeader(
            title = "العقارات والاستثمارات",
            onBackClick = { viewModel.setActiveBrowserTab("الرئيسية") },
            themeColors = themeColors
        )

        // 1. Luxury Estate Section Header
        BespokePremiumSystem.SectionHeader(
            title = "العقارات والاستثمارات",
            subtitle = "اكتشف أفخم العقارات والأراضي في اليمن",
            icon = Icons.Default.Apartment,
            accentColor = themeColors.accent,
            actionLabel = "أضف عقارك +",
            onActionClick = onCreatePropertyClick,
            themeColors = themeColors
        )

        // 2. Elegant Smart Filters (Horizontal Pills)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            subCategories.forEach { cat ->
                val isSelected = selectedSubCategory == cat
                Surface(
                    onClick = { selectedSubCategory = cat },
                    shape = RoundedCornerShape(20.dp),
                    color = if (isSelected) themeColors.accent else themeColors.surface,
                    border = BorderStroke(1.dp, if (isSelected) Color.Transparent else themeColors.border),
                    shadowElevation = if (isSelected) 3.dp else 1.dp
                ) {
                    Text(
                        cat,
                        color = if (isSelected) themeColors.onPrimary else themeColors.textPrimary,
                        fontSize = 11.5.sp,
                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 3. Luxury Property Cards
        filteredProperties.forEach { prop ->
            val isFav = favoriteIds.contains(prop.id)
            val distText = if (
                com.serviseyem.utils.LandmarkAddress.isValid(userLat, userLng) &&
                com.serviseyem.ui.screens.map.utils.MapCoordinateResolver.hasVerifiedGps(prop.latitude, prop.longitude, prop.cityId)
            ) {
                val meters = com.serviseyem.ui.screens.map.utils.MapDistanceCalculator.calculateDistanceMeters(userLat, userLng, prop.latitude, prop.longitude)
                "📍 ${com.serviseyem.ui.screens.map.utils.MapDistanceCalculator.formatDistance(meters)}"
            } else null
            BespokePremiumSystem.EstateLuxuryCard(
                title = prop.title,
                price = formatPriceWithCurrency(prop.price, prop.currency),
                location = "${prop.cityId.ifBlank { "اليمن" }} - ${prop.localNeighborhood}",
                rooms = prop.rooms,
                area = "${prop.areaSqm.toInt()} م²",
                imageUrl = prop.images.firstOrNull() ?: "",
                isFavorite = isFav,
                themeColors = themeColors,
                distanceLabel = distText,
                onBookmark = {
                    viewModel.toggleFavorite(prop.id)
                },
                onShare = {
                    val sendIntent = Intent().apply {
                        action = Intent.ACTION_SEND
                        putExtra(
                            Intent.EXTRA_TEXT,
                            "🏢 عقار معروض في دليل خدمات اليمن 🇾🇪:\n${prop.title}\nالموقع: ${prop.cityId} - ${prop.localNeighborhood}\nالسعر: ${formatPriceWithCurrency(prop.price, prop.currency)}\nللتواصل: ${prop.phone}"
                        )
                        type = "text/plain"
                    }
                    context.startActivity(Intent.createChooser(sendIntent, "مشاركة تفاصيل العقار"))
                },
                onClick = { onPropertyClick(prop) }
            )
        }

        if (filteredProperties.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = if (selectedSubCategory == "الكل") "لا توجد عقارات معروضة حالياً" else "لا توجد عقارات في قسم $selectedSubCategory",
                    color = themeColors.textSecondary,
                    fontSize = 14.sp
                )
            }
        }
    }
}

