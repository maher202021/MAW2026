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

    val cleanId = providerId.trim().replace(" ", "").replace("+", "")
    val targetProvId = viewModel.selectedProvider?.id?.takeIf { it.isNotBlank() } ?: providerId
    val targetStoreId = viewModel.selectedStore?.id?.takeIf { it.isNotBlank() } ?: providerId
    val targetPropId = viewModel.selectedProperty?.id?.takeIf { it.isNotBlank() } ?: providerId
    val targetJobId = viewModel.selectedJob?.id?.takeIf { it.isNotBlank() } ?: providerId

    val activeProvider = remember(providers, targetProvId, cleanId, viewModel.selectedProvider) {
        providers.find {
            it.id == targetProvId ||
                (cleanId.isNotBlank() && it.phone.trim().replace(" ", "").replace("+", "") == cleanId)
        } ?: viewModel.selectedProvider
    }
    val activeStore = remember(stores, targetStoreId, cleanId, viewModel.selectedStore) {
        stores.find { s ->
            s.id == targetStoreId || s.ownerId == targetStoreId ||
                (cleanId.isNotBlank() && (
                    s.phone.trim().replace(" ", "").replace("+", "") == cleanId ||
                        s.ownerId.trim().replace(" ", "").replace("+", "") == cleanId
                    ))
        } ?: viewModel.selectedStore
    }
    val activeProperty = remember(properties, targetPropId, cleanId, viewModel.selectedProperty) {
        properties.find { p ->
            p.id == targetPropId ||
                (cleanId.isNotBlank() && (
                    p.phone.trim().replace(" ", "").replace("+", "") == cleanId ||
                        p.ownerId.trim().replace(" ", "").replace("+", "") == cleanId
                    ))
        } ?: viewModel.selectedProperty
    }
    val activeJob = remember(jobs, targetJobId, cleanId, viewModel.selectedJob) {
        jobs.find { j ->
            j.id == targetJobId ||
                (cleanId.isNotBlank() && j.phone.trim().replace(" ", "").replace("+", "") == cleanId)
        } ?: viewModel.selectedJob
    }

    when (accountType) {
        "RESTAURANT" -> {
            val store = activeStore ?: StoreEntity(
                id = providerId.ifBlank { "store_rest" },
                name = "مطعم ومقهى",
                phone = currentPhone,
                sectionId = "restaurants",
                cityId = "صنعاء"
            )
            val acc = UnifiedBusinessAccount.fromStore(store, "restaurants")
            RestaurantDashboard(account = acc, viewModel = viewModel, themeColors = themeColors, onBackClick = { viewModel.goBack() })
        }
        "MEDICAL" -> {
            val acc = when {
                activeStore != null -> UnifiedBusinessAccount.fromStore(activeStore, "medical")
                activeProvider != null -> UnifiedBusinessAccount.fromProvider(activeProvider).copy(businessType = com.serviseyem.data.BusinessType.MEDICAL)
                else -> UnifiedBusinessAccount.fromStore(
                    StoreEntity(
                        id = providerId.ifBlank { "med_center" },
                        name = "مركز طبي / عيادة",
                        phone = currentPhone,
                        sectionId = "medical",
                        cityId = "صنعاء"
                    ),
                    "medical"
                )
            }
            MedicalDashboard(account = acc, viewModel = viewModel, themeColors = themeColors, onBackClick = { viewModel.goBack() })
        }
        "STORE" -> {
            val store = activeStore ?: StoreEntity(
                id = providerId.ifBlank { "store_general" },
                name = "متجر تجاري",
                phone = currentPhone,
                sectionId = "stores",
                cityId = "صنعاء"
            )
            val acc = UnifiedBusinessAccount.fromStore(store, "stores")
            StoreDashboard(account = acc, viewModel = viewModel, themeColors = themeColors, onBackClick = { viewModel.goBack() })
        }
        "REAL_ESTATE" -> {
            val prop = activeProperty ?: PropertyEntity(
                id = providerId.ifBlank { "prop_general" },
                title = "مكتب عقاري واستثماري",
                phone = currentPhone,
                cityId = "صنعاء"
            )
            val acc = UnifiedBusinessAccount.fromProperty(prop)
            PropertyDashboard(account = acc, viewModel = viewModel, themeColors = themeColors, onBackClick = { viewModel.goBack() })
        }
        "JOB_POSTER" -> {
            val acc = UnifiedBusinessAccount(
                id = activeJob?.id ?: activeStore?.id ?: activeProvider?.id ?: providerId.ifBlank { "job_poster_1" },
                name = activeJob?.companyName?.ifBlank { activeJob.title } ?: activeStore?.name ?: activeProvider?.name ?: "مسؤول التوظيف والفرص",
                phone = activeJob?.phone?.ifBlank { currentPhone } ?: activeStore?.phone ?: activeProvider?.phone ?: currentPhone,
                cityId = activeJob?.cityId?.ifBlank { "صنعاء" } ?: activeStore?.cityId ?: activeProvider?.cityId ?: "صنعاء",
                description = activeJob?.description ?: activeStore?.description ?: activeProvider?.profession ?: "",
                businessType = com.serviseyem.data.BusinessType.JOB_POSTER
            )
            JobPosterDashboard(account = acc, viewModel = viewModel, themeColors = themeColors, onBackClick = { viewModel.goBack() })
        }
        else -> { // TECHNICIAN or default
            val prov = activeProvider ?: ProviderEntity(
                id = providerId.ifBlank { "tech_provider" },
                name = "لوحة تحكم الفني",
                phone = currentPhone,
                categoryId = "technician",
                area = "صنعاء"
            )
            val acc = UnifiedBusinessAccount.fromProvider(prov)
            TechnicianDashboard(account = acc, viewModel = viewModel, themeColors = themeColors, onBackClick = { viewModel.goBack() })
        }
    }
}
