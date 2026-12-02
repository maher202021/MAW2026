package com.serviseyem.ui.screens.home.sections

import androidx.compose.foundation.BorderStroke
import com.serviseyem.ui.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serviseyem.data.CategoryEntity
import com.serviseyem.data.ProviderEntity
import com.serviseyem.data.helpers.DefaultDemoData
import com.serviseyem.ui.MainViewModel
import com.serviseyem.ui.ProviderCard
import com.serviseyem.utils.VisualThemePalette

/**
 * 🔧 ProvidersSectionView - عرض بطائق مقدمي الخدمات والفنيين المعتمدين فوراً بدون أي مربعات فارغة أو سكيلتون
 */
@Composable
fun ProvidersSectionView(
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    displayProviders: List<ProviderEntity>,
    isProvidersLoading: Boolean,
    categories: List<CategoryEntity>,
    selectedCategoryId: String?,
    onCategorySelected: (String?) -> Unit,
    providersLimit: Int,
    onLoadMore: () -> Unit,
    onChatOpen: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val effectiveProviders = displayProviders

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (isProvidersLoading && effectiveProviders.isEmpty()) {
            com.serviseyem.ui.components.PoeticLoadingView(
                accentColor = themeColors.accent
            )
        } else if (effectiveProviders.isEmpty()) {
            com.serviseyem.ui.screens.dashboard.components.UnifiedEmptyState(
                title = "لا يوجد فنيون مسجلون حالياً",
                description = "كن أول فني ينضم لمنصة serviseyem",
                iconText = "🛠️",
                actionLabel = "سجّل كفني",
                onActionClick = { viewModel.navigateTo(AppScreens.REGISTER_FORM) },
                themeColors = themeColors
            )
        } else {
            val limitedProviders = effectiveProviders.take(providersLimit)
            com.serviseyem.ui.theme.AdaptiveCardGrid(
                items = limitedProviders,
                horizontalSpacing = 10.dp,
                verticalSpacing = 8.dp
            ) { provider ->
                ProviderCard(
                    provider = provider,
                    themeColors = themeColors,
                    viewModel = viewModel,
                    onChatOpen = onChatOpen
                )
            }
        }

        if (effectiveProviders.size > providersLimit) {
            Button(
                onClick = onLoadMore,
                colors = ButtonDefaults.buttonColors(containerColor = themeColors.surface),
                border = themeColors.borderCard,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
            ) {
                Text("عرض المزيد من الفنيين (${effectiveProviders.size - providersLimit} متبقي) ⬇️", color = themeColors.primary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
