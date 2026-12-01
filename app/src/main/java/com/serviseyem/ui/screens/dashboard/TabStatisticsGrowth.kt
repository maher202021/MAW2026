package com.serviseyem.ui.screens.dashboard

import androidx.compose.foundation.background
import com.serviseyem.ui.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serviseyem.domain.entities.DashboardStatsEntity
import com.serviseyem.utils.VisualThemePalette

@Composable
fun TabStatisticsGrowth(
    stats: DashboardStatsEntity,
    themeColors: VisualThemePalette
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(text = "📊 إحصائيات النشاط والنمو", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("الطلبات النشطة 📋", "${stats.activeBookingsCount} طلب", Color(0xFF3B82F6), themeColors, Modifier.weight(1f))
            StatCard("الطلبات المكتملة 🏁", "${stats.completedBookingsCount} طلب", Color(0xFF10B981), themeColors, Modifier.weight(1f))
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("متوسط التقييمات ⭐", "%.1f من 5".format(stats.averageRating), Color(0xFFFFA000), themeColors, Modifier.weight(1f))
            StatCard("مشاهدات الملف 👁️", "${stats.totalViews} مشاهدة", Color(0xFF8B5CF6), themeColors, Modifier.weight(1f))
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            shape = RoundedCornerShape(14.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, themeColors.border)
        ) {
            val totalOps = (stats.activeBookingsCount + stats.completedBookingsCount).coerceAtLeast(1)
            val completionRatio = (stats.completedBookingsCount.toFloat() / totalOps.toFloat()).coerceIn(0f, 1f)
            val usdEstimate = stats.totalRevenueYer / 530.0
            val sarEstimate = stats.totalRevenueYer / 140.0

            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(text = "💰 نبض الإيرادات متعدد العملات", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
                Text(text = "${stats.totalRevenueYer} ريال يمني", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)
                Text(
                    text = String.format(java.util.Locale.US, "≈ $%.1f USD  |  ≈ %.1f SAR (تقديري)", usdEstimate, sarEstimate),
                    fontSize = 11.5.sp,
                    color = Color(0xFF10B981),
                    fontWeight = FontWeight.SemiBold
                )
                HorizontalDivider(color = themeColors.border.copy(alpha = 0.5f))
                Text(
                    text = "⚡ مؤشر كفاءة الإنجاز: ${(completionRatio * 100).toInt()}%",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = themeColors.textPrimary
                )
                LinearProgressIndicator(
                    progress = { completionRatio },
                    color = Color(0xFF10B981),
                    trackColor = themeColors.background,
                    modifier = Modifier.fillMaxWidth().height(7.dp)
                )
                Text(text = "يتم تحديث النبض المباشر تلقائياً مع كل طلب مكتمل وتقييم موثق.", fontSize = 11.sp, color = themeColors.textSecondary)
            }
        }
    }
}

@Composable
private fun StatCard(
    title: String,
    value: String,
    badgeColor: Color,
    themeColors: VisualThemePalette,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = themeColors.surface),
        shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .background(badgeColor.copy(alpha = 0.2f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(text = title, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = badgeColor)
            }
            Text(text = value, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)
        }
    }
}
