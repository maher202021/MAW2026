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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.serviseyem.data.StoreEntity
import com.serviseyem.domain.isAdmin
import com.serviseyem.ui.MainViewModel
import com.serviseyem.ui.components.BespokePremiumSystem
import com.serviseyem.ui.setActiveBrowserTab
import com.serviseyem.ui.screens.home.extensions.isCommercialStore
import com.serviseyem.utils.VisualThemePalette

/**
 * 🛍️ StoresSectionView - عرض المحلات والمتاجر التجارية بتصميم عصري فخم وخفيف
 */
@Composable
fun StoresSectionView(
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onStoreClick: (StoreEntity) -> Unit,
    onCreateStoreClick: () -> Unit
) {
    val allStores by viewModel.stores.collectAsState()
    val currentUserId by viewModel.currentUserId.collectAsState()
    val adminRole by viewModel.adminRole.collectAsState()
    val userLat by viewModel.userLatitude.collectAsState()
    val userLng by viewModel.userLongitude.collectAsState()
    val isAdminUser = adminRole.isAdmin()

    val commercialStores = remember(allStores, currentUserId, adminRole) {
        allStores.filter { 
            it.isCommercialStore() && !it.isDeleted && (it.isApproved || it.ownerId == currentUserId || isAdminUser)
        }
    }
    var selectedSubCat by remember { mutableStateOf<String?>("الكل") }

    val subCategories = listOf(
        Pair("الكل", "🏷️"),
        Pair("سوبرماركت", "🛒"),
        Pair("ملابس", "👗"),
        Pair("إلكترونيات", "📱"),
        Pair("منزلية", "🏠"),
        Pair("عطور", "✨"),
        Pair("ألعاب", "🎮")
    )

    val filteredStores = remember(commercialStores, selectedSubCat) {
        val query = selectedSubCat.orEmpty()
        if (query.isBlank() || query == "الكل") {
            commercialStores
        } else {
            commercialStores.filter {
                it.categoryId.contains(query, ignoreCase = true) ||
                it.name.contains(query, ignoreCase = true) ||
                it.description.contains(query, ignoreCase = true)
            }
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
            title = "المحلات والمتاجر",
            onBackClick = { viewModel.setActiveBrowserTab("الرئيسية") },
            themeColors = themeColors
        )

        // 1. TechHub Section Header
        BespokePremiumSystem.SectionHeader(
            title = "المتاجر والمعارض",
            subtitle = "تسوق من أفضل العلامات التجارية في اليمن",
            icon = Icons.Default.Storefront,
            accentColor = Color(0xFF059669),
            actionLabel = "إضافة متجر +",
            onActionClick = onCreateStoreClick,
            themeColors = themeColors
        )

        // 2. Promotional Carousel (Simulated with a prominent Box)
        Surface(
            modifier = Modifier.fillMaxWidth().height(160.dp).padding(horizontal = 8.dp),
            shape = RoundedCornerShape(20.dp),
            color = themeColors.surface,
            border = BorderStroke(1.dp, if (themeColors.isDark) Color(0xFF334155) else Color(0xFFE2E8F0)),
            shadowElevation = 3.dp
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AsyncImage(
                    model = "https://images.unsplash.com/photo-1607082348824-0a96f2a4b9da?auto=format&fit=crop&w=800&q=80",
                    contentDescription = "بانر عروض المتاجر الأسبوعية",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().alpha(0.85f)
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color(0xCC0F172A))
                            )
                        )
                )
                Column(modifier = Modifier.align(Alignment.BottomStart).padding(16.dp)) {
                    Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFF059669)) {
                        Text("خصم 30%", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("عروض المتاجر الأسبوعية 🔥", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                    Text("على كافة الأجهزة والمنتجات المحلية", color = Color(0xFFCBD5E1), fontSize = 11.5.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 3. Category Micro-Pills (Working Filter)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            subCategories.forEach { (label, emoji) ->
                val isSelected = (selectedSubCat == label) || (selectedSubCat == null && label == "الكل")
                Surface(
                    onClick = {
                        selectedSubCat = if (label == "الكل") "الكل" else label
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) Color(0xFF059669) else themeColors.surface,
                    border = BorderStroke(1.dp, if (isSelected) Color.Transparent else if (themeColors.isDark) Color(0xFF334155) else Color(0xFFE2E8F0)),
                    shadowElevation = if (isSelected) 3.dp else 1.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(emoji, fontSize = 14.sp)
                        Text(
                            label,
                            color = if (isSelected) Color.White else themeColors.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Bold
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 4. Stores Grid (Simulated with Rows for Nested Scroll safety)
        val chunkedStores = filteredStores.chunked(2)
        chunkedStores.forEach { pair ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                pair.forEach { store ->
                    val distText = if (
                        com.serviseyem.utils.LandmarkAddress.isValid(userLat, userLng) &&
                        com.serviseyem.ui.screens.map.utils.MapCoordinateResolver.hasVerifiedGps(store.latitude, store.longitude, store.cityId)
                    ) {
                        val meters = com.serviseyem.ui.screens.map.utils.MapDistanceCalculator.calculateDistanceMeters(userLat, userLng, store.latitude, store.longitude)
                        "📍 ${com.serviseyem.ui.screens.map.utils.MapDistanceCalculator.formatDistance(meters)}"
                    } else null
                    Box(modifier = Modifier.weight(1f)) {
                        BespokePremiumSystem.TechHubStoreCard(
                            title = store.name,
                            imageUrl = store.logoImage.ifBlank { store.coverImage },
                            rating = store.rating,
                            priceRange = store.cityId.ifBlank { "اليمن" },
                            onCartClick = { onStoreClick(store) },
                            onClick = { onStoreClick(store) },
                            themeColors = themeColors,
                            distanceLabel = distText
                        )
                    }
                }
                if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }

        if (filteredStores.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                Text(
                    if (selectedSubCat == "الكل" || selectedSubCat == null) "لا توجد متاجر متاحة حالياً" else "لا توجد متاجر في قسم $selectedSubCat",
                    color = Color.Gray,
                    fontSize = 14.sp
                )
            }
        }
    }
}

