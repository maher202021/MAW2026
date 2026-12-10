package com.serviseyem.ui.screens.dashboard

import android.widget.Toast
import com.serviseyem.ui.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serviseyem.data.UnifiedBusinessAccount
import com.serviseyem.data.repositories.DashboardRepositoryImpl
import com.serviseyem.data.repositories.ProductsRepositoryImpl
import com.serviseyem.ui.MainViewModel
import com.serviseyem.ui.screens.dashboard.components.UnifiedEmptyState
import com.serviseyem.ui.screens.dashboard.components.UnifiedLoadingIndicator
import com.serviseyem.ui.screens.dashboard.viewmodels.JobPosterDashboardViewModel
import com.serviseyem.utils.VisualThemePalette
import androidx.hilt.navigation.compose.hiltViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JobPosterDashboard(
    account: UnifiedBusinessAccount,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onBackClick: () -> Unit,
    jobViewModel: JobPosterDashboardViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    androidx.activity.compose.BackHandler { onBackClick() }
    var activeTab by remember { mutableIntStateOf(0) }

    val allStores by viewModel.stores.collectAsState()
    val allProviders by viewModel.providers.collectAsState()
    val allJobs by viewModel.jobs.collectAsState()

    LaunchedEffect(account.id) {
        jobViewModel.initialize(account.id)
    }

    val uiState by jobViewModel.uiState.collectAsState()
    val jobs by jobViewModel.jobs.collectAsState()

    var showPostJobDialog by remember { mutableStateOf(false) }
    var titleInput by remember { mutableStateOf("") }
    var companyInput by remember { mutableStateOf(account.name) }
    var salaryInput by remember { mutableStateOf("") }
    var reqsInput by remember { mutableStateOf("") }

    val tabs = listOf(
        "الوظائف المنشورة 💼",
        "المتقدمين 📄",
        "إعدادات المعلن ⚙️",
        "الإحصائيات 📊"
    )

    LaunchedEffect(jobViewModel) {
        jobViewModel.eventFlow.collect { event ->
            when (event) {
                is DashboardEvent.ShowToast -> Toast.makeText(context, event.message, Toast.LENGTH_SHORT).show()
                else -> {}
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(text = "لوحة تحكم معلن الوظائف 💼", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)
                        Text(text = account.name, fontSize = 11.sp, color = themeColors.textSecondary)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = themeColors.textPrimary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = themeColors.surface)
            )
        },
        containerColor = themeColors.background
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            ScrollableTabRow(
                selectedTabIndex = activeTab,
                containerColor = themeColors.surface,
                contentColor = themeColors.accent,
                edgePadding = 12.dp
            ) {
                tabs.forEachIndexed { index, label ->
                    Tab(
                        selected = activeTab == index,
                        onClick = { activeTab = index },
                        text = {
                            Text(
                                text = label,
                                fontSize = 12.sp,
                                fontWeight = if (activeTab == index) FontWeight.Bold else FontWeight.Normal,
                                color = if (activeTab == index) themeColors.accent else themeColors.textSecondary
                            )
                        }
                    )
                }
            }

            if (uiState.isLoading) {
                UnifiedLoadingIndicator(themeColors = themeColors)
            } else {
                when (activeTab) {
                    0 -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(text = "💼 الشواغر المنشورة (${jobs.size})", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)
                                Button(
                                    onClick = { showPostJobDialog = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("نشر وظيفة 💼", fontSize = 12.sp, color = themeColors.onPrimary, fontWeight = FontWeight.Bold)
                                }
                            }

                            if (jobs.isEmpty()) {
                                UnifiedEmptyState(
                                    title = "لا توجد وظائف معلنة حالياً",
                                    description = "انشر شواغر وظائف لمؤسستك أو شركتك لاستقبال طلبات التوظيف.",
                                    iconText = "💼",
                                    actionLabel = "نشر وظيفة 💼",
                                    onActionClick = { showPostJobDialog = true },
                                    themeColors = themeColors
                                )
                            } else {
                                LazyColumn(
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    items(jobs, key = { it.id }) { job ->
                                        Card(
                                            modifier = Modifier.fillMaxWidth(),
                                            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(12.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Text(text = job.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)
                                                    Text(text = "الشركة: ${job.companyName}", fontSize = 11.sp, color = themeColors.textSecondary)
                                                    Text(text = "الراتب: ${job.salary}", fontSize = 11.sp, color = themeColors.accent)
                                                    Text(text = "المتقدمين: ${job.applicantsCount} متقدم 📄", fontSize = 11.sp, color = Color(0xFF10B981))
                                                }
                                                IconButton(
                                                    onClick = { jobViewModel.deleteJob(job.id) },
                                                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                                ) {
                                                    Text("🗑️", fontSize = 16.sp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    1 -> {
                        val allJobApplications by viewModel.jobApplications.collectAsState()
                        val relevantApplications = remember(allJobApplications, jobs, account.id, account.name) {
                            val myJobIds = jobs.map { it.id }.toSet()
                            allJobApplications.filter {
                                it.jobId in myJobIds ||
                                    it.companyName.equals(account.name, ignoreCase = true)
                            }
                        }
                        if (relevantApplications.isEmpty()) {
                            UnifiedEmptyState(
                                title = "لا يوجد متقدمين جدد",
                                description = "تظهر طلبات التقديم وسير المتقدمين هنا فور إرسالها من الباحثين عن عمل.",
                                iconText = "📄",
                                themeColors = themeColors
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(relevantApplications, key = { it.id }) { app ->
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(app.applicantName, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = when (app.status.uppercase()) {
                                                        "ACCEPTED" -> Color(0xFF10B981).copy(alpha = 0.2f)
                                                        "REJECTED" -> Color(0xFFEF4444).copy(alpha = 0.2f)
                                                        else -> Color(0xFFF59E0B).copy(alpha = 0.2f)
                                                    }
                                                ) {
                                                    Text(
                                                        text = when (app.status.uppercase()) {
                                                            "ACCEPTED" -> "مقبول ✓"
                                                            "REJECTED" -> "مرفوض ✕"
                                                            else -> "قيد المراجعة ⏳"
                                                        },
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = when (app.status.uppercase()) {
                                                            "ACCEPTED" -> Color(0xFF10B981)
                                                            "REJECTED" -> Color(0xFFEF4444)
                                                            else -> Color(0xFFF59E0B)
                                                        },
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            Text("الوظيفة: ${app.jobTitle}", fontSize = 11.5.sp, color = themeColors.accent)
                                            if (app.applicantPhone.isNotBlank()) {
                                                Text("الهاتف: ${app.applicantPhone}", fontSize = 11.sp, color = themeColors.textSecondary)
                                            }
                                            if (app.applicantQuals.isNotBlank()) {
                                                Text("المؤهلات: ${app.applicantQuals}", fontSize = 11.sp, color = themeColors.textPrimary)
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                if (app.applicantPhone.isNotBlank()) {
                                                    OutlinedButton(
                                                        onClick = {
                                                            val intent = android.content.Intent(android.content.Intent.ACTION_DIAL, android.net.Uri.parse("tel:${app.applicantPhone}"))
                                                            context.startActivity(intent)
                                                        },
                                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                                    ) {
                                                        Text("اتصال 📞", fontSize = 11.sp)
                                                    }
                                                }
                                                Button(
                                                    onClick = {
                                                        viewModel.updateJobApplicationStatus(app.id, "ACCEPTED")
                                                        Toast.makeText(context, "تم قبول المتقدم بنجاح ✅", Toast.LENGTH_SHORT).show()
                                                    },
                                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                                ) {
                                                    Text("قبول ✓", fontSize = 11.sp, color = Color.White)
                                                }
                                                Button(
                                                    onClick = {
                                                        viewModel.updateJobApplicationStatus(app.id, "REJECTED")
                                                        Toast.makeText(context, "تم رفض الطلب", Toast.LENGTH_SHORT).show()
                                                    },
                                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                                ) {
                                                    Text("رفض ✕", fontSize = 11.sp, color = Color.White)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    2 -> {
                        val baseStore = remember(allStores, account.id) { allStores.find { it.id == account.id } }
                        val baseJob = remember(allJobs, account.id) { allJobs.find { it.id == account.id } }
                        val baseProv = remember(allProviders, account.id) { allProviders.find { it.id == account.id } }
                        val entityCollection = when {
                            baseJob != null -> "jobs"
                            baseStore != null -> "stores"
                            else -> "providers"
                        }
                        TabProfileEdit(
                            name = baseJob?.companyName?.ifBlank { baseJob.title } ?: baseStore?.name ?: baseProv?.name ?: account.name,
                            phone = baseJob?.phone?.ifBlank { account.phone } ?: baseStore?.phone?.ifBlank { account.phone } ?: baseProv?.phone?.ifBlank { account.phone } ?: account.phone,
                            cityArea = baseJob?.address?.ifBlank { baseJob.cityId } ?: baseStore?.localNeighborhood?.ifBlank { baseStore.cityId } ?: baseProv?.localNeighborhood?.ifBlank { baseProv.area } ?: account.neighborhood.ifBlank { account.cityId },
                            description = baseJob?.description?.ifBlank { account.description } ?: baseStore?.description?.ifBlank { account.description } ?: baseProv?.profession?.ifBlank { account.description } ?: account.description,
                            workingHours = baseStore?.workingHours ?: account.workingHours,
                            photoUrl = baseStore?.logoImage ?: baseProv?.profileImage ?: account.logoImage,
                            coverUrl = baseStore?.coverImage ?: baseProv?.coverImage ?: account.coverImage,
                            isAvailable = baseStore?.isActive ?: baseProv?.isAvailable ?: true,
                            rating = account.rating.toDouble(),
                            reviewCount = account.numReviews,
                            latitude = baseStore?.latitude ?: baseProv?.latitude ?: account.latitude,
                            longitude = baseStore?.longitude ?: baseProv?.longitude ?: account.longitude,
                            themeColors = themeColors,
                            onChangePhoto = if (baseStore != null || baseProv != null) {
                                { newUrl ->
                                    val col = if (baseStore != null) "stores" else "providers"
                                    viewModel.updateEntityImages(col, account.id, profileImg = newUrl, coverImg = "")
                                }
                            } else null,
                            onChangeCover = if (baseStore != null || baseProv != null) {
                                { newUrl ->
                                    val col = if (baseStore != null) "stores" else "providers"
                                    viewModel.updateEntityImages(col, account.id, profileImg = "", coverImg = newUrl)
                                }
                            } else null,
                            onUpdateLocation = if (baseStore != null || baseProv != null) {
                                { newLat, newLng ->
                                    when {
                                        baseStore != null -> viewModel.updateStoreEntity(baseStore.copy(latitude = newLat, longitude = newLng))
                                        baseProv != null -> viewModel.updateProviderEntity(baseProv.copy(latitude = newLat, longitude = newLng))
                                    }
                                }
                            } else null,
                            onSaveProfile = { name, phone, city, desc, hours, available ->
                                when {
                                    baseJob != null -> {
                                        viewModel.saveJob(
                                            baseJob.copy(
                                                companyName = name,
                                                phone = phone.ifBlank { baseJob.phone },
                                                address = city,
                                                description = desc
                                            )
                                        )
                                        Toast.makeText(context, "تم حفظ بيانات المعلن بنجاح ✅", Toast.LENGTH_SHORT).show()
                                    }
                                    baseStore != null -> {
                                        viewModel.updateStoreEntity(
                                            baseStore.copy(
                                                name = name,
                                                localNeighborhood = city,
                                                description = desc,
                                                workingHours = hours,
                                                isActive = available
                                            )
                                        )
                                    }
                                    baseProv != null -> {
                                        viewModel.updateProviderEntity(
                                            baseProv.copy(
                                                name = name,
                                                localNeighborhood = city,
                                                area = city,
                                                profession = desc,
                                                specialization = desc,
                                                isAvailable = available
                                            )
                                        )
                                    }
                                    else -> {
                                        Toast.makeText(context, "تعذر العثور على سجل الشركة لحفظ التعديلات", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            onChangePassword = { oldP, newP ->
                                viewModel.changeEntityPassword(entityCollection, account.id, oldP, newP) { _, msg ->
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                }
                            }
                        )
                    }
                    3 -> {
                        TabStatisticsGrowth(
                            stats = uiState.stats,
                            themeColors = themeColors
                        )
                    }
                }
            }
        }
    }

    if (showPostJobDialog) {
        AlertDialog(
            onDismissRequest = { showPostJobDialog = false },
            containerColor = themeColors.surface,
            titleContentColor = themeColors.textPrimary,
            textContentColor = themeColors.textPrimary,
            title = { Text("نشر شاغر وظيفي جديد", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = titleInput,
                        onValueChange = { titleInput = it },
                        label = { Text("المسمى الوظيفي") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = companyInput,
                        onValueChange = { companyInput = it },
                        label = { Text("اسم الشركة / المنشأة") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = salaryInput,
                        onValueChange = { salaryInput = it },
                        label = { Text("الراتب المتوقع") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = reqsInput,
                        onValueChange = { reqsInput = it },
                        label = { Text("الشروط والمؤهلات المطلوبة") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (titleInput.isNotBlank()) {
                            jobViewModel.postJob(titleInput, companyInput, salaryInput, reqsInput)
                            titleInput = ""
                            salaryInput = ""
                            reqsInput = ""
                            showPostJobDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("نشر الوظيفة", color = themeColors.onPrimary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showPostJobDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("إلغاء", color = themeColors.textSecondary)
                }
            }
        )
    }
}
