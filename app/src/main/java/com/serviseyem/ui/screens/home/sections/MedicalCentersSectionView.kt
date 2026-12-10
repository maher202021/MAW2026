package com.serviseyem.ui.screens.home.sections

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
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
import com.serviseyem.data.StoreEntity
import com.serviseyem.domain.isAdmin
import com.serviseyem.ui.MainViewModel
import com.serviseyem.ui.components.BespokePremiumSystem
import com.serviseyem.ui.setActiveBrowserTab
import com.serviseyem.ui.screens.home.extensions.isMedicalCenter
import com.serviseyem.utils.VisualThemePalette

/**
 * 🏥 MedicalCentersSectionView - عرض المراكز والعيادات والمستشفيات الطبية بتصميم عصري فخم وخفيف
 */
@Composable
fun MedicalCentersSectionView(
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onStoreClick: (StoreEntity) -> Unit,
    onCreateMedicalClick: () -> Unit
) {
    val context = LocalContext.current
    val allStores by viewModel.stores.collectAsState()
    val currentUserId by viewModel.currentUserId.collectAsState()
    val adminRole by viewModel.adminRole.collectAsState()
    val userLat by viewModel.userLatitude.collectAsState()
    val userLng by viewModel.userLongitude.collectAsState()
    val isAdminUser = adminRole.isAdmin()

    val subCategories = listOf("الكل", "مستشفيات", "عيادات تخصصية", "أسنان", "صيدليات", "بصريات", "مختبرات")
    var selectedSubCategory by remember { mutableStateOf(subCategories[0]) }

    val medicalList = remember(allStores, currentUserId, adminRole, selectedSubCategory) {
        allStores.filter { 
            it.isMedicalCenter() && !it.isDeleted && (it.isApproved || it.ownerId == currentUserId || isAdminUser)
        }.filter { 
            if (selectedSubCategory == "الكل") true else it.categoryId.contains(selectedSubCategory) || it.name.contains(selectedSubCategory)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(themeColors.background)
            .padding(bottom = 100.dp)
    ) {
        // 0. Top Back Header
        BespokePremiumSystem.SectionBackHeader(
            title = "المراكز الطبية",
            onBackClick = { viewModel.setActiveBrowserTab("الرئيسية") },
            themeColors = themeColors
        )

        // 1. Medical Section Header
        BespokePremiumSystem.SectionHeader(
            title = "الرعاية والمراكز الطبية",
            subtitle = "أفضل الخدمات الطبية المعتمدة في متناول يدك",
            icon = Icons.Default.HealthAndSafety,
            accentColor = Color(0xFF0D9488),
            actionLabel = "إضافة منشأة",
            onActionClick = onCreateMedicalClick,
            themeColors = themeColors
        )

        // 2. Emergency 24/7 Pill
        val emergencyActive = selectedSubCategory == "صيدليات"
        Surface(
            onClick = { selectedSubCategory = if (emergencyActive) "الكل" else "صيدليات" },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            shape = RoundedCornerShape(16.dp),
            color = if (themeColors.isDark) Color(0xFF1E293B) else Color(0xFFFEF2F2),
            border = BorderStroke(1.dp, if (emergencyActive) Color(0xFFDC2626) else Color(0xFF7F1D1D).copy(alpha = 0.5f)),
            shadowElevation = 2.dp
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(shape = CircleShape, color = Color(0xFFDC2626), modifier = Modifier.size(10.dp)) {}
                Text(
                    text = "صيدليات ومراكز الطوارئ المناوبة (24/7)",
                    color = if (themeColors.isDark) Color.White else Color(0xFF991B1B),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = if (themeColors.isDark) Color.White else Color(0xFF991B1B)
                )
            }
        }

        // 3. Category Selector (Minimalist Pills)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            subCategories.forEach { cat ->
                val isSelected = selectedSubCategory == cat
                Surface(
                    onClick = { selectedSubCategory = cat },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) Color(0xFF0D9488) else if (themeColors.isDark) Color(0xFF1E293B) else themeColors.surface,
                    border = BorderStroke(1.dp, if (isSelected) Color.Transparent else if (themeColors.isDark) Color(0xFF334155) else Color(0xFFE2E8F0)),
                    shadowElevation = if (isSelected) 3.dp else 1.dp
                ) {
                    Text(
                        cat,
                        color = if (isSelected) Color.White else themeColors.textPrimary,
                        fontSize = 11.5.sp,
                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 4. Medical Cards
        medicalList.forEach { med ->
            val resolved = com.serviseyem.ui.screens.map.utils.MapCoordinateResolver.resolveStore(med)
            val distText = if (resolved.isExact && com.serviseyem.utils.LandmarkAddress.isValid(userLat, userLng)) {
                val meters = com.serviseyem.ui.screens.map.utils.MapDistanceCalculator.calculateDistanceMeters(userLat, userLng, resolved.latitude, resolved.longitude)
                "📍 ${com.serviseyem.ui.screens.map.utils.MapDistanceCalculator.formatDistance(meters)}"
            } else null
            BespokePremiumSystem.MedicalClinicalCard(
                name = med.name,
                specialty = if (med.categoryId.isNotBlank()) med.categoryId else "مركز طبي متكامل",
                isOpen = med.isActive,
                onBook = { onStoreClick(med) },
                onCall = {
                    try {
                        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${med.phone}"))
                        context.startActivity(intent)
                    } catch (_: Exception) {}
                },
                onNav = {
                    viewModel.openInAppMap(resolved.latitude, resolved.longitude, med.name)
                },
                themeColors = themeColors,
                distanceLabel = distText
            )
        }

        if (medicalList.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                Text("لا توجد منشآت طبية حالياً", color = Color.Gray, fontSize = 14.sp)
            }
        }
    }
}

