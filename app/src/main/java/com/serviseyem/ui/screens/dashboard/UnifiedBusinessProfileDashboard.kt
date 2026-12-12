package com.serviseyem.ui.screens.dashboard

import androidx.compose.foundation.background
import com.serviseyem.ui.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serviseyem.data.ProviderEntity
import com.serviseyem.data.StoreEntity
import com.serviseyem.data.PropertyEntity
import com.serviseyem.data.UnifiedBusinessAccount
import com.serviseyem.ui.MainViewModel
import com.serviseyem.utils.VisualThemePalette

/**
 * 🏢 Dedicated Profile/Dashboard Router delegating to the Specialized Dashboards
 */
@Composable
fun UnifiedBusinessProfileDashboard(
    accountType: String, // "TECHNICIAN", "STORE", "RESTAURANT", "MEDICAL", "REAL_ESTATE", "JOB_POSTER"
    providerId: String,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette
) {
    androidx.activity.compose.BackHandler {
        viewModel.goBack()
    }

    val providers by viewModel.providers.collectAsState()
    val stores by viewModel.stores.collectAsState()
    val properties by viewModel.properties.collectAsState()
    val jobs by viewModel.jobs.collectAsState()
    val currentPhone by viewModel.currentUserPhone.collectAsState()
    val currentUserId by viewModel.currentUserId.collectAsState()
    val joinPhoneState by viewModel.joinRequestPhone.collectAsState()
    val adminRole by viewModel.adminRole.collectAsState()

    val normalizedUserPhone = com.serviseyem.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(currentPhone)
    val normalizedJoinPhone = com.serviseyem.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(joinPhoneState)
    val cleanUserId = currentUserId.trim().takeIf { it.isNotBlank() && !it.equals("guest", ignoreCase = true) }.orEmpty()
    val isStaffAccess = adminRole.uppercase().trim() in setOf("OWNER", "SUPER_ADMIN", "MAIN_ADMIN", "ADMIN", "SUPERVISOR")

    fun matchesPhoneOrId(entityId: String, entityOwnerId: String, entityPhone: String): Boolean {
        if (isStaffAccess) return true
        val normEntityPhone = com.serviseyem.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(entityPhone)
        val phoneMatch = (normalizedUserPhone.isNotBlank() && normEntityPhone == normalizedUserPhone) ||
            (normalizedJoinPhone.isNotBlank() && normEntityPhone == normalizedJoinPhone)
        val idMatch = cleanUserId.isNotBlank() && (
            entityId.trim() == cleanUserId ||
                entityOwnerId.trim() == cleanUserId
            )
        return phoneMatch || idMatch
    }

    val cleanId = com.serviseyem.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(providerId)
    val targetProvId = viewModel.selectedProvider?.id?.takeIf { it.isNotBlank() } ?: providerId
    val targetStoreId = viewModel.selectedStore?.id?.takeIf { it.isNotBlank() } ?: providerId
    val targetPropId = viewModel.selectedProperty?.id?.takeIf { it.isNotBlank() } ?: providerId
    val targetJobId = viewModel.selectedJob?.id?.takeIf { it.isNotBlank() } ?: providerId

    val activeProvider = remember(providers, targetProvId, cleanId, viewModel.selectedProvider, cleanUserId, normalizedUserPhone, normalizedJoinPhone, isStaffAccess) {
        val candidate = providers.find {
            it.id == targetProvId ||
                (cleanId.isNotBlank() && com.serviseyem.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(it.phone) == cleanId)
        } ?: viewModel.selectedProvider
        candidate?.takeIf { matchesPhoneOrId(it.id, "", it.phone) }
    }
    val activeStore = remember(stores, targetStoreId, cleanId, viewModel.selectedStore, cleanUserId, normalizedUserPhone, normalizedJoinPhone, isStaffAccess) {
        val candidate = stores.find { s ->
            s.id == targetStoreId || s.ownerId == targetStoreId ||
                (cleanId.isNotBlank() && (
                    com.serviseyem.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(s.phone) == cleanId ||
                        com.serviseyem.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(s.ownerId) == cleanId
                    ))
        } ?: viewModel.selectedStore
        candidate?.takeIf { matchesPhoneOrId(it.id, it.ownerId, it.phone) }
    }
    val activeProperty = remember(properties, targetPropId, cleanId, viewModel.selectedProperty, cleanUserId, normalizedUserPhone, normalizedJoinPhone, isStaffAccess) {
        val candidate = properties.find { p ->
            p.id == targetPropId ||
                (cleanId.isNotBlank() && (
                    com.serviseyem.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(p.phone) == cleanId ||
                        com.serviseyem.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(p.ownerId) == cleanId
                    ))
        } ?: viewModel.selectedProperty
        candidate?.takeIf { matchesPhoneOrId(it.id, it.ownerId, it.phone) }
    }
    val activeJob = remember(jobs, targetJobId, cleanId, viewModel.selectedJob, cleanUserId, normalizedUserPhone, normalizedJoinPhone, isStaffAccess) {
        val candidate = jobs.find { j ->
            j.id == targetJobId || j.ownerId == targetJobId ||
                (cleanId.isNotBlank() && com.serviseyem.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(j.phone) == cleanId)
        } ?: viewModel.selectedJob
        candidate?.takeIf { matchesPhoneOrId(it.id, it.ownerId, it.phone) }
    }

    @Composable
    fun UnauthorizedDashboardView() {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(themeColors.background)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "🔒 غير مصرح بالوصول لهذه اللوحة",
                    color = themeColors.textPrimary,
                    fontSize = 16.sp
                )
                Text(
                    text = "يرجى تسجيل الدخول بحساب مالك المنشأة أو الفني للتحكم في لوحة الإدارة الخاصة بك.",
                    color = themeColors.textSecondary,
                    fontSize = 12.sp
                )
                androidx.compose.material3.Button(onClick = { viewModel.goBack() }) {
                    Text("رجوع")
                }
            }
        }
    }

    when (accountType) {
        "RESTAURANT" -> {
            val store = activeStore ?: run {
                UnauthorizedDashboardView()
                return
            }
            val acc = UnifiedBusinessAccount.fromStore(store, "restaurants")
            RestaurantDashboard(account = acc, viewModel = viewModel, themeColors = themeColors, onBackClick = { viewModel.goBack() })
        }
        "MEDICAL" -> {
            val acc = when {
                activeStore != null -> UnifiedBusinessAccount.fromStore(activeStore, "medical")
                activeProvider != null -> UnifiedBusinessAccount.fromProvider(activeProvider).copy(businessType = com.serviseyem.data.BusinessType.MEDICAL)
                else -> {
                    UnauthorizedDashboardView()
                    return
                }
            }
            MedicalDashboard(account = acc, viewModel = viewModel, themeColors = themeColors, onBackClick = { viewModel.goBack() })
        }
        "STORE" -> {
            val store = activeStore ?: run {
                UnauthorizedDashboardView()
                return
            }
            val acc = UnifiedBusinessAccount.fromStore(store, "stores")
            StoreDashboard(account = acc, viewModel = viewModel, themeColors = themeColors, onBackClick = { viewModel.goBack() })
        }
        "REAL_ESTATE" -> {
            val prop = activeProperty ?: run {
                UnauthorizedDashboardView()
                return
            }
            val acc = UnifiedBusinessAccount.fromProperty(prop)
            PropertyDashboard(account = acc, viewModel = viewModel, themeColors = themeColors, onBackClick = { viewModel.goBack() })
        }
        "JOB_POSTER" -> {
            val acc = when {
                activeJob != null -> UnifiedBusinessAccount(
                    id = activeJob.id,
                    name = activeJob.companyName.ifBlank { activeJob.title },
                    phone = activeJob.phone.ifBlank { currentPhone },
                    cityId = activeJob.cityId.ifBlank { "صنعاء" },
                    description = activeJob.description,
                    businessType = com.serviseyem.data.BusinessType.JOB_POSTER
                )
                activeStore != null -> UnifiedBusinessAccount.fromStore(activeStore, "jobs").copy(businessType = com.serviseyem.data.BusinessType.JOB_POSTER)
                activeProvider != null -> UnifiedBusinessAccount.fromProvider(activeProvider).copy(businessType = com.serviseyem.data.BusinessType.JOB_POSTER)
                else -> {
                    UnauthorizedDashboardView()
                    return
                }
            }
            JobPosterDashboard(account = acc, viewModel = viewModel, themeColors = themeColors, onBackClick = { viewModel.goBack() })
        }
        else -> { // TECHNICIAN or default
            val prov = activeProvider ?: run {
                UnauthorizedDashboardView()
                return
            }
            val acc = UnifiedBusinessAccount.fromProvider(prov)
            TechnicianDashboard(account = acc, viewModel = viewModel, themeColors = themeColors, onBackClick = { viewModel.goBack() })
        }
    }
}
