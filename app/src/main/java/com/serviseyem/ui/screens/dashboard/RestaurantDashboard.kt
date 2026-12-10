package com.serviseyem.ui.screens.dashboard

import android.widget.Toast
import com.serviseyem.ui.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serviseyem.data.UnifiedBusinessAccount
import com.serviseyem.data.repositories.*
import com.serviseyem.ui.MainViewModel
import com.serviseyem.ui.screens.dashboard.components.UnifiedLoadingIndicator
import com.serviseyem.ui.screens.dashboard.viewmodels.RestaurantDashboardViewModel
import com.serviseyem.utils.VisualThemePalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RestaurantDashboard(
    account: UnifiedBusinessAccount,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    var activeTab by remember { mutableIntStateOf(0) }

    val restaurantViewModel = remember(account.id, appContext) {
        RestaurantDashboardViewModel(
            ownerId = account.id,
            dashboardRepository = DashboardRepositoryImpl(appContext),
            productsRepository = ProductsRepositoryImpl(appContext),
            ratingsRepository = RatingsRepositoryImpl(appContext)
        )
    }

    DisposableEffect(restaurantViewModel) {
        onDispose { restaurantViewModel.dispose() }
    }

    val uiState by restaurantViewModel.uiState.collectAsState()
    val allBookings by viewModel.bookings.collectAsState()

    val restaurantOrders = remember(allBookings, account.id, account.phone) {
        allBookings.filter { b ->
            b.providerId == account.id || (account.phone.isNotBlank() && b.providerPhone == account.phone)
        }
    }

    val liveStats = remember(uiState.stats, restaurantOrders, uiState.products, uiState.reviews, account.rating, account.numReviews) {
        val activeCount = restaurantOrders.count {
            it.status in listOf("PENDING", "ACCEPTED", "APPROVED", "IN_PROGRESS", "IN_PREPARATION", "READY")
        }
        val completedCount = restaurantOrders.count {
            it.status in listOf("COMPLETED", "DELIVERED", "PAID", "CLOSED")
        }
        val revenue = restaurantOrders.filter {
            it.status in listOf("COMPLETED", "DELIVERED", "PAID", "CLOSED")
        }.sumOf { it.totalAmount }
        val avgRating = if (uiState.reviews.isNotEmpty()) uiState.reviews.map { it.rating }.average() else account.rating.toDouble()
        uiState.stats.copy(
            activeBookingsCount = maxOf(uiState.stats.activeBookingsCount, activeCount),
            completedBookingsCount = maxOf(uiState.stats.completedBookingsCount, completedCount),
            totalRevenueYer = maxOf(uiState.stats.totalRevenueYer, revenue),
            averageRating = avgRating,
            totalReviewsCount = maxOf(uiState.reviews.size, account.numReviews),
            totalProductsCount = uiState.products.size
        )
    }

    val tabs = listOf(
        "قائمة الطعام 🍽️",
        "طلبات العملاء 🛵",
        "العروض الخاصة 🎁",
        "تقييمات العملاء ⭐",
        "الملف التعريفي 📝",
        "الإحصائيات 📊"
    )

    LaunchedEffect(Unit) {
        val requestedTab = viewModel.selectedDashboardInitialTab
        if (requestedTab in tabs.indices) {
            activeTab = requestedTab
            viewModel.selectedDashboardInitialTab = 0
        }
    }

    LaunchedEffect(restaurantViewModel) {
        restaurantViewModel.eventFlow.collect { event ->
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
                        Text(text = "لوحة تحكم المطعم 🍽️", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)
                        Text(text = account.name, fontSize = 11.sp, color = themeColors.textSecondary)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = themeColors.textPrimary)
                    }
                },
                actions = {
                    TextButton(
                        onClick = {
                            viewModel.selectedStore = account.rawStore ?: viewModel.stores.value.find { it.id == account.id }
                            viewModel.selectedProvider = null
                            viewModel.selectedProperty = null
                            viewModel.selectedJob = null
                            viewModel.navigateToScreen(AppScreens.DYNAMIC_PROFILE)
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("معاينة 👁️", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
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
                        TabProductsServices(
                            products = uiState.products,
                            titleLabel = "منيو وقائمة الوجبات",
                            addButtonLabel = "إضافة وجبة جديدة 🍽️",
                            themeColors = themeColors,
                            onAddProduct = { title, price, desc, img ->
                                restaurantViewModel.addMeal(title, price, desc, img)
                            },
                            onDeleteProduct = { id ->
                                restaurantViewModel.deleteMeal(id)
                            },
                            onEditProduct = { updated ->
                                restaurantViewModel.updateMeal(updated)
                            },
                            onToggleAvailability = { meal ->
                                restaurantViewModel.toggleMealAvailability(meal)
                            }
                        )
                    }
                    1 -> {
                        TabBookingsOrders(
                            bookings = restaurantOrders,
                            themeColors = themeColors,
                            onAcceptBooking = { bId -> viewModel.updateBookingStatus(bId, "IN_PREPARATION") },
                            onRejectBooking = { bId, reason -> viewModel.updateBookingStatus(bId, "REJECTED", reason) },
                            onStartProgress = { bId -> viewModel.updateBookingStatus(bId, "READY") },
                            onCompleteBooking = { bId -> viewModel.updateBookingStatus(bId, "DELIVERED") },
                            onChatWithClient = { phone ->
                                viewModel.openOrCreateChatChannel(
                                    targetId = account.id,
                                    targetType = "RESTAURANT",
                                    targetName = account.name,
                                    targetPhone = phone,
                                    onCreated = { channel ->
                                        channel?.id?.let { chId ->
                                            viewModel.targetChatChannelId = chId
                                        }
                                        viewModel.navigateToScreen(AppScreens.CHAT_DIRECT)
                                    }
                                )
                            },
                            onUpdateOrderStatus = { bId, status ->
                                viewModel.updateBookingStatus(bId, status)
                                Toast.makeText(context, "تم تحديث حالة طلب المطعم ✅", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                    2 -> {
                        TabOffersCoupons(storeId = account.id, themeColors = themeColors)
                    }
                    3 -> {
                        TabReviewsFeedback(
                            reviews = uiState.reviews,
                            themeColors = themeColors,
                            onReplySubmit = { revId, reply ->
                                restaurantViewModel.replyToReview(revId, reply)
                            }
                        )
                    }
                    4 -> {
                        val baseStore = account.rawStore ?: viewModel.stores.value.find { it.id == account.id }
                        TabProfileEdit(
                            name = account.name,
                            phone = account.phone,
                            cityArea = account.neighborhood.ifBlank { account.cityId },
                            description = account.description,
                            workingHours = account.workingHours,
                            photoUrl = account.logoImage,
                            coverUrl = account.coverImage,
                            isAvailable = baseStore?.isActive ?: account.isActive,
                            rating = liveStats.averageRating,
                            reviewCount = liveStats.totalReviewsCount,
                            latitude = baseStore?.latitude ?: account.latitude,
                            longitude = baseStore?.longitude ?: account.longitude,
                            themeColors = themeColors,
                            onChangePhoto = { newUrl ->
                                viewModel.updateEntityImages("stores", account.id, profileImg = newUrl, coverImg = "")
                            },
                            onChangeCover = { newUrl ->
                                viewModel.updateEntityImages("stores", account.id, profileImg = "", coverImg = newUrl)
                            },
                            onUpdateLocation = { newLat, newLng ->
                                val currentStore = baseStore ?: com.serviseyem.data.StoreEntity(
                                    id = account.id,
                                    sectionId = "restaurants",
                                    name = account.name,
                                    phone = account.phone,
                                    cityId = account.cityId
                                )
                                viewModel.updateStoreEntity(
                                    currentStore.copy(latitude = newLat, longitude = newLng)
                                )
                            },
                            onSaveProfile = { name, _, city, desc, hours, available ->
                                val currentStore = baseStore ?: com.serviseyem.data.StoreEntity(
                                    id = account.id,
                                    sectionId = "restaurants",
                                    name = account.name,
                                    phone = account.phone,
                                    cityId = account.cityId
                                )
                                viewModel.updateStoreEntity(
                                    currentStore.copy(
                                        name = name,
                                        localNeighborhood = city,
                                        description = desc,
                                        workingHours = hours,
                                        isActive = available
                                    )
                                )
                            },
                            onChangePassword = { oldP, newP ->
                                viewModel.changeEntityPassword("stores", account.id, oldP, newP) { _, _ -> }
                            }
                        )
                    }
                    5 -> {
                        TabStatisticsGrowth(
                            stats = liveStats,
                            themeColors = themeColors
                        )
                    }
                }
            }
        }
    }
}
