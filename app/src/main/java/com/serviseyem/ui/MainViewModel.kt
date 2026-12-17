
package com.serviseyem.ui
import androidx.compose.runtime.getValue
import com.serviseyem.ui.*
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import com.serviseyem.utils.*
import com.serviseyem.ui.viewmodels.BaseViewModel
import com.serviseyem.ui.viewmodels.BookingDistributionMode
import com.serviseyem.ui.viewmodels.BookingFormFields
import com.serviseyem.utils.BookingStatus
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.serviseyem.data.*
import com.serviseyem.data.models.*
import com.serviseyem.ui.viewmodels.SettingsViewModel.CardSettings
import com.serviseyem.ui.viewmodels.SettingsViewModel.ChatParticipantType
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.UUID

@HiltViewModel
class MainViewModel @Inject constructor(
    val authViewModel: com.serviseyem.ui.viewmodels.AuthViewModel,
    val homeViewModel: com.serviseyem.ui.viewmodels.HomeViewModel,
    val bookingViewModel: com.serviseyem.ui.viewmodels.BookingViewModel,
    val adminViewModel: com.serviseyem.ui.viewmodels.AdminViewModel,
    val settingsViewModel: com.serviseyem.ui.viewmodels.SettingsViewModel,
    val instantRequestViewModel: com.serviseyem.ui.viewmodels.InstantRequestViewModel,
    val chatRepo: com.serviseyem.data.repositories.ChatRepository,
    val appState: com.serviseyem.ui.helpers.AppState,
    val walletManager: com.serviseyem.utils.WalletManager,
    val providerRepository: com.serviseyem.data.repositories.ProviderRepository,
    val storeRepository: com.serviseyem.data.repositories.StoreRepository,
    val propertyRepository: com.serviseyem.data.repositories.PropertyRepository,
    val storeManagementViewModel: com.serviseyem.ui.viewmodels.StoreManagementViewModel = com.serviseyem.ui.viewmodels.StoreManagementViewModel(appState),
    val propertyManagementViewModel: com.serviseyem.ui.viewmodels.PropertyManagementViewModel = com.serviseyem.ui.viewmodels.PropertyManagementViewModel(appState),
    val jobManagementViewModel: com.serviseyem.ui.viewmodels.JobManagementViewModel = com.serviseyem.ui.viewmodels.JobManagementViewModel(appState),
    val paymentManagementViewModel: com.serviseyem.ui.viewmodels.PaymentManagementViewModel = com.serviseyem.ui.viewmodels.PaymentManagementViewModel(appState)
) : BaseViewModel() {
    private var isSeeded = false

    val preferenceHelper = com.serviseyem.ui.helpers.AppPreferenceHelper()
    val notificationRepository = com.serviseyem.data.repositories.NotificationRepository()
    val firestoreSeedHelper by lazy { com.serviseyem.ui.helpers.FirestoreSeedHelper(db) }
    val realtimeSyncHelper by lazy { com.serviseyem.ui.helpers.RealtimeSyncHelper(db) }
    val registrationHelper by lazy { com.serviseyem.ui.helpers.RegistrationHelper(db, auth, preferenceHelper) }
    val accountRecoveryHelper by lazy { com.serviseyem.ui.helpers.AccountRecoveryHelper(db, preferenceHelper) }

    private var continuousFusedCallback: com.google.android.gms.location.LocationCallback? = null
    private var continuousNativeListener: android.location.LocationListener? = null

    override fun onCleared() {
        super.onCleared()
        try {
            realtimeSyncHelper.clearListeners()
        } catch (e: Exception) {
            android.util.Log.w("MainViewModel", "Error clearing listeners: ${e.message}")
        }
        try {
            accountRecoveryHelper.clear()
        } catch (e: Exception) {
            android.util.Log.w("MainViewModel", "Error clearing recovery helper: ${e.message}")
        }
        try {
            val ctx = appContext
            if (ctx != null) {
                continuousFusedCallback?.let { cb ->
                    runCatching {
                        com.google.android.gms.location.LocationServices.getFusedLocationProviderClient(ctx)
                            .removeLocationUpdates(cb)
                    }
                }
                continuousNativeListener?.let { nl ->
                    runCatching {
                        (ctx.getSystemService(android.content.Context.LOCATION_SERVICE) as? android.location.LocationManager)
                            ?.removeUpdates(nl)
                    }
                }
            }
            continuousFusedCallback = null
            continuousNativeListener = null
        } catch (e: Exception) {
            android.util.Log.w("MainViewModel", "Error removing location updates: ${e.message}")
        }
    }
    val auth = com.google.firebase.auth.FirebaseAuth.getInstance()
    internal val _currentLanguage = MutableStateFlow("ar")
    val currentLanguage: StateFlow<String> = _currentLanguage.asStateFlow()
    internal val _favoriteIds = MutableStateFlow<Set<String>>(emptySet())
    val favoriteIds: StateFlow<Set<String>> = _favoriteIds.asStateFlow()
    internal val _notifications get() = appState._notifications
    val notifications: StateFlow<List<NotificationEntity>> = _notifications.asStateFlow()
    internal val _readNotificationIds = MutableStateFlow<Set<String>>(emptySet())
    val readNotificationIds: StateFlow<Set<String>> = _readNotificationIds.asStateFlow()
    internal val _supervisors get() = appState._supervisors
    val supervisors: StateFlow<List<SupervisorEntity>> = _supervisors.asStateFlow()
    internal val _colorPalettes get() = appState._colorPalettes
    val colorPalettes: StateFlow<List<ColorPaletteEntity>> = _colorPalettes.asStateFlow()
    internal val _isOnline = MutableStateFlow(true)
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()
    internal val _currentUserPoints = MutableStateFlow(0)
    val currentUserPoints: StateFlow<Int> = _currentUserPoints.asStateFlow()
    internal val _clearAssistantHistoryTrigger = MutableStateFlow(0L)
    val clearAssistantHistoryTrigger: StateFlow<Long> = _clearAssistantHistoryTrigger.asStateFlow()
    internal val _targetRegistrationType = MutableStateFlow<String?>(null)
    val targetRegistrationType: StateFlow<String?> = _targetRegistrationType.asStateFlow()

    internal val _userThemeOverride = MutableStateFlow("AUTO")
    val userThemeOverride: StateFlow<String> = _userThemeOverride.asStateFlow()

    fun setUserThemeOverride(context: android.content.Context, mode: String) {
        _userThemeOverride.value = mode
        preferenceHelper.setUserThemeMode(context, mode)
    }

    fun loadUserThemeOverride(context: android.content.Context) {
        val appCtx = context.applicationContext
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            _userThemeOverride.value = preferenceHelper.getUserThemeMode(appCtx)
        }
    }

    fun setTargetRegistrationType(type: String?) {
        _targetRegistrationType.value = type
    }
    internal val _screenBackStack = MutableStateFlow<List<String>>(listOf("USER_BROWSE"))
    val screenBackStack: StateFlow<List<String>> = _screenBackStack.asStateFlow()
    // INTENTIONAL: Delegating properties for unified access across ViewModels.
    // Do not convert to StateFlow - would break existing collectAsState() calls.
    val _currentUserId get() = authViewModel._currentUserId
    val currentUserId get() = authViewModel.currentUserId
    val _currentUserName get() = authViewModel._currentUserName
    val currentUserName get() = authViewModel.currentUserName
    val _currentUserPhone get() = authViewModel._currentUserPhone
    val currentUserPhone get() = authViewModel.currentUserPhone
    val _currentUserResidence get() = authViewModel._currentUserResidence
    val currentUserResidence get() = authViewModel.currentUserResidence
    val _adminRole get() = adminViewModel._adminRole
    val adminRole get() = adminViewModel.adminRole
    val supervisorPermissions get() = adminViewModel.supervisorPermissions
    val _passwordRecoveryWaitingPhone get() = authViewModel._passwordRecoveryWaitingPhone
    val passwordRecoveryWaitingPhone get() = authViewModel.passwordRecoveryWaitingPhone
    val _joinRequestPhone get() = authViewModel._joinRequestPhone
    val joinRequestPhone get() = authViewModel.joinRequestPhone
    val showBackdoorDialog get() = authViewModel.showBackdoorDialog
    val _categories get() = homeViewModel._categories
    val categories get() = homeViewModel.categories
    val _providers get() = homeViewModel._providers
    val providers get() = homeViewModel.providers
    val _allProvidersRaw get() = homeViewModel._allProvidersRaw
    val allProvidersRaw get() = homeViewModel.allProvidersRaw
    val _filteredProviders get() = homeViewModel._filteredProviders
    val filteredProviders get() = homeViewModel.filteredProviders
    val _filteredStores get() = homeViewModel._filteredStores
    val filteredStores: StateFlow<List<StoreEntity>> get() = homeViewModel.filteredStores
    val _filteredProperties get() = homeViewModel._filteredProperties
    val filteredProperties: StateFlow<List<PropertyEntity>> get() = homeViewModel.filteredProperties
    val _banners get() = homeViewModel._banners
    val banners get() = homeViewModel.banners
    val activeBrowserTab get() = homeViewModel.activeBrowserTab
    val _selectedCategoryId get() = homeViewModel._selectedCategoryId
    val selectedCategoryId get() = homeViewModel.selectedCategoryId
    val _searchQuery get() = homeViewModel._searchQuery
    val searchQuery get() = homeViewModel.searchQuery
    val _filterVipOnly get() = homeViewModel._filterVipOnly
    val filterVipOnly get() = homeViewModel.filterVipOnly
    val _filterAvailableOnly get() = homeViewModel._filterAvailableOnly
    val filterAvailableOnly get() = homeViewModel.filterAvailableOnly
    val _filterCityId get() = homeViewModel._filterCityId
    val filterCityId get() = homeViewModel.filterCityId
    val _filterNeighborhoodName get() = homeViewModel._filterNeighborhoodName
    val filterNeighborhoodName get() = homeViewModel.filterNeighborhoodName
    val _phoneOrNameFilter get() = homeViewModel._phoneOrNameFilter
    val phoneOrNameFilter get() = homeViewModel.phoneOrNameFilter
    val _bookings get() = bookingViewModel._bookings
    val bookings get() = bookingViewModel.bookings
    val _bookingFormFields = bookingViewModel._bookingFormFields
    val bookingFormFields = bookingViewModel.bookingFormFields
    val _distributionMode = bookingViewModel._distributionMode
    val distributionMode = bookingViewModel.distributionMode
    val chatCoordinator = com.serviseyem.ui.helpers.ChatCoordinator()

    val _chatMessages get() = chatCoordinator._chatMessages
    val chatMessages get() = chatCoordinator.chatMessages
    val _chatChannels get() = chatCoordinator._chatChannels
    val chatChannels get() = chatCoordinator.chatChannels
    val _activeChatChannel get() = chatCoordinator._activeChatChannel
    val activeChatChannel get() = chatCoordinator.activeChatChannel
    val _pendingProviders get() = adminViewModel._pendingProviders
    val pendingProviders get() = adminViewModel.pendingProviders
    val _pendingTechnicians get() = adminViewModel._pendingTechnicians
    val pendingTechnicians get() = adminViewModel.pendingTechnicians
    val _registeredUsersList get() = adminViewModel._registeredUsersList
    val registeredUsersList get() = adminViewModel.registeredUsersList
    val _registeredUsersCount get() = adminViewModel._registeredUsersCount
    val registeredUsersCount get() = adminViewModel.registeredUsersCount
    val _passwordRecoveryRequests get() = adminViewModel.passwordRecoveryRequests
    val passwordRecoveryRequests get() = adminViewModel.passwordRecoveryRequests
    val _reports get() = adminViewModel._reports
    val reports get() = adminViewModel.reports
    val _activityLogs get() = adminViewModel._activityLogs
    val activityLogs get() = adminViewModel.activityLogs
    val _callsLog get() = adminViewModel._callsLog
    val callsLog get() = adminViewModel.callsLog
    val _coupons get() = adminViewModel._coupons
    val coupons get() = adminViewModel.coupons
    val _internalWallets get() = adminViewModel._internalWallets
    val internalWallets get() = adminViewModel.internalWallets
    val _walletTransactions get() = adminViewModel._walletTransactions
    val walletTransactions get() = adminViewModel.walletTransactions
    val _paymentWallets get() = adminViewModel._paymentWallets
    val paymentWallets get() = adminViewModel.paymentWallets
    val _payments get() = adminViewModel._payments
    val payments get() = adminViewModel.payments
    val _orders get() = adminViewModel._orders
    val orders get() = adminViewModel.orders
    val _ratings get() = adminViewModel._ratings
    val ratings get() = adminViewModel.ratings
    val _customProfileTabs get() = adminViewModel._customProfileTabs
    val customProfileTabs get() = adminViewModel.customProfileTabs
    val _stores get() = adminViewModel._stores
    val stores get() = adminViewModel.stores
    val _allStoresRaw get() = adminViewModel._allStoresRaw
    val allStoresRaw get() = adminViewModel.allStoresRaw
    val _products get() = adminViewModel._products
    val products get() = adminViewModel.products
    val _properties get() = adminViewModel._properties
    val properties get() = adminViewModel.properties
    val _allPropertiesRaw get() = adminViewModel._allPropertiesRaw
    val allPropertiesRaw get() = adminViewModel.allPropertiesRaw
    val _jobs get() = adminViewModel._jobs
    val jobs get() = adminViewModel.jobs
    val _jobApplications get() = adminViewModel._jobApplications
    val jobApplications get() = adminViewModel.jobApplications
    val _jobSeekers get() = appState._jobSeekers
    val jobSeekers get() = appState.jobSeekers
    val _settings get() = settingsViewModel._settings
    val settings get() = settingsViewModel.settings
    val _cardSettings get() = settingsViewModel._cardSettings
    val cardSettings get() = settingsViewModel.cardSettings
    val quickServiceConfig get() = appState.quickServiceConfig
    val paymentSystemConfig get() = appState.paymentSystemConfig
    val autoRoutingConfig get() = appState.autoRoutingConfig
    val registrationFormsConfig get() = appState.registrationFormsConfig
    val platformHomeSections get() = appState.platformHomeSections
    val adminPermissionsMatrix get() = appState.adminPermissionsMatrix
    val rolePermissionsMap get() = appState.rolePermissionsMap
    val _colorScheme get() = settingsViewModel._colorScheme
    val colorScheme get() = settingsViewModel.colorScheme
    val _personalColors get() = settingsViewModel._personalColors
    val personalColors get() = settingsViewModel.personalColors
    val _colorSyncStatus get() = settingsViewModel._colorSyncStatus
    val colorSyncStatus get() = settingsViewModel.colorSyncStatus
    val _colorSyncLogs get() = settingsViewModel._colorSyncLogs
    val colorSyncLogs get() = settingsViewModel.colorSyncLogs
    val _pendingConflictScheme get() = settingsViewModel._pendingConflictScheme
    val pendingConflictScheme get() = settingsViewModel.pendingConflictScheme
    val _blockedChatParticipants get() = settingsViewModel._blockedChatParticipants
    val blockedChatParticipants get() = settingsViewModel.blockedChatParticipants
    val _activeVoiceCall get() = settingsViewModel._activeVoiceCall
    val activeVoiceCall get() = settingsViewModel.activeVoiceCall
    val _instantRequests get() = instantRequestViewModel._instantRequests
    val instantRequests get() = instantRequestViewModel.instantRequests
    val _requestOffers get() = instantRequestViewModel._requestOffers
    val requestOffers get() = instantRequestViewModel.requestOffers
    val _offers get() = instantRequestViewModel._offers
    val offers get() = instantRequestViewModel.offers
    internal val _currentScreen = MutableStateFlow("USER_BROWSE")
    val currentScreen: StateFlow<String> = _currentScreen.asStateFlow()
    internal val _navigationStack = mutableListOf<String>()
    
    // NOTE: These are intentionally plain variables, not StateFlow.
    // They are read synchronously in AppNavigator during navigation.
    // Do NOT convert to StateFlow without refactoring all call sites.
    var selectedProvider: com.serviseyem.data.ProviderEntity? = null
    var selectedStore: com.serviseyem.data.StoreEntity? = null
    var selectedProperty: com.serviseyem.data.PropertyEntity? = null
    var selectedJob: com.serviseyem.data.JobEntity? = null
    var selectedDashboardInitialTab by androidx.compose.runtime.mutableIntStateOf(0)
    var selectedOfferId by androidx.compose.runtime.mutableStateOf("")
    var selectedRequestId by androidx.compose.runtime.mutableStateOf("")
    var showQuickServiceDialog by androidx.compose.runtime.mutableStateOf(false)
    var selectedNavigationTargetLat by androidx.compose.runtime.mutableDoubleStateOf(15.3547)
    var selectedNavigationTargetLng by androidx.compose.runtime.mutableDoubleStateOf(44.2066)
    var selectedNavigationTargetName by androidx.compose.runtime.mutableStateOf("الوجهة المحددة")

    data class MapFocusTarget(val lat: Double, val lng: Double, val label: String = "")
    private val _pendingMapFocus = MutableStateFlow<MapFocusTarget?>(null)
    val pendingMapFocus: StateFlow<MapFocusTarget?> = _pendingMapFocus.asStateFlow()

    fun openNavigation(lat: Double, lng: Double, name: String) {
        selectedNavigationTargetLat = lat
        selectedNavigationTargetLng = lng
        selectedNavigationTargetName = name
        navigateToScreen(AppScreens.NAVIGATION)
    }

    fun openInAppMap(lat: Double, lng: Double, label: String = "") {
        _pendingMapFocus.value = MapFocusTarget(lat, lng, label)
        navigateToScreen(AppScreens.MAP_VIEW)
    }

    fun consumePendingMapFocus() {
        _pendingMapFocus.value = null
    }

    // [نظام خرائط وملاحة عالمي - ملكنا]
    internal val _userLatitude = MutableStateFlow(0.0)
    val userLatitude: StateFlow<Double> = _userLatitude.asStateFlow()
    internal val _userLongitude = MutableStateFlow(0.0)
    val userLongitude: StateFlow<Double> = _userLongitude.asStateFlow()
    internal val _userAccuracyMeters = MutableStateFlow(Float.MAX_VALUE)
    val userAccuracyMeters: StateFlow<Float> = _userAccuracyMeters.asStateFlow()
    internal val _lastLocationTimestampMs = MutableStateFlow(0L)
    val lastLocationTimestampMs: StateFlow<Long> = _lastLocationTimestampMs.asStateFlow()
    internal val _isGpsTrackingActive = MutableStateFlow(false)
    val isGpsTrackingActive: StateFlow<Boolean> = _isGpsTrackingActive.asStateFlow()
    internal val _isProvidersLoading get() = appState._isProvidersLoading
    val isProvidersLoading: StateFlow<Boolean> = _isProvidersLoading.asStateFlow()
    internal val _isChatChannelsLoading get() = appState._isChatChannelsLoading
    val isChatChannelsLoading: StateFlow<Boolean> = _isChatChannelsLoading.asStateFlow()
    internal val _cities get() = appState._cities
    val cities: StateFlow<List<CityEntity>> = _cities.asStateFlow()
    internal val _deletedProviders get() = appState._deletedProviders
    val deletedProviders: StateFlow<List<ProviderEntity>> = _deletedProviders.asStateFlow()
    private val _showNotificationsDialog = MutableStateFlow(false)
    val showNotificationsDialog: StateFlow<Boolean> = _showNotificationsDialog.asStateFlow()

    private val _showRestoreAccountDialog = MutableStateFlow(false)
    val showRestoreAccountDialog: StateFlow<Boolean> = _showRestoreAccountDialog.asStateFlow()

    fun toggleNotificationsDialog(show: Boolean) {
        _showNotificationsDialog.value = show
    }

    fun toggleRestoreAccountDialog(show: Boolean) {
        _showRestoreAccountDialog.value = show
    }

    private var isSettingsLoaded = false
    private var isCategoriesLoaded = false
    private var isCitiesLoaded = false
    private var isProvidersLoaded = false

    private fun checkInitializationComplete() {
        _isInitialized.value = true
    }

    internal val _isInitialized get() = appState._isInitialized
    val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()
    internal val _maxKmRadius get() = appState._maxKmRadius
    val maxKmRadius: StateFlow<Int> = _maxKmRadius.asStateFlow()
    var lastNotifMsg: String = ""
    var lastNotifTime: Long = 0L
    var targetChatChannelId by mutableStateOf<String?>(null)
    var targetChatUserId by mutableStateOf<String?>(null)
    var targetChatUserName by mutableStateOf<String?>(null)
    var targetChatUserPhoto by mutableStateOf<String?>(null)
    var targetChatRelatedEntityId by mutableStateOf<String?>(null)
    var targetChatRelatedEntityType by mutableStateOf<String?>(null)
    val triggerRestoreAccountDialog = MutableStateFlow<Boolean>(false)

    fun openDirectChat(
        targetUserId: String,
        targetUserName: String,
        targetUserPhoto: String = "",
        relatedEntityId: String? = null,
        relatedEntityType: String? = null
    ) {
        targetChatChannelId = null
        targetChatUserId = targetUserId
        targetChatUserName = targetUserName
        targetChatUserPhoto = targetUserPhoto
        targetChatRelatedEntityId = relatedEntityId
        targetChatRelatedEntityType = relatedEntityType
        navigateToScreen(AppScreens.CHAT_DIRECT)
    }
    val notificationViewModel = com.serviseyem.ui.screens.notifications.NotificationViewModel(this)

    init {

        viewModelScope.launch {
            authViewModel.adminRole.collect { role ->
                val wasStaff = adminViewModel._adminRole.value in listOf("OWNER", "SUPER_ADMIN", "MAIN_ADMIN", "ADMIN", "SUPERVISOR")
                if (adminViewModel._adminRole.value != role) {
                    adminViewModel._adminRole.value = role
                }
                val isNowStaff = role in listOf("OWNER", "SUPER_ADMIN", "MAIN_ADMIN", "ADMIN", "SUPERVISOR")
                if (isNowStaff) {
                    realtimeSyncHelper?.setupStaffRealtimeListeners(appState)
                    adminViewModel.startStaffListeners()
                    if (!wasStaff) {
                        setupRealtimeFirestoreListeners()
                        seedFirestoreIfEmpty()
                    }
                } else {
                    realtimeSyncHelper?.clearStaffListeners()
                    adminViewModel.stopStaffListeners()
                }
            }
        }
        viewModelScope.launch {
            authViewModel.currentUserId
                .drop(1)
                .distinctUntilChanged()
                .collect {
                    if (com.google.firebase.auth.FirebaseAuth.getInstance().currentUser != null) {
                        setupRealtimeFirestoreListeners()
                    }
                }
        }
        viewModelScope.launch {
            adminViewModel.adminRole.collect { role ->
                if (authViewModel._adminRole.value != role) {
                    authViewModel._adminRole.value = role
                }
            }
        }
        viewModelScope.launch {
            authViewModel.currentSupervisorPermissions.collect { perms ->
                if (adminViewModel.supervisorPermissions.value != perms) {
                    adminViewModel._supervisorPermissions.value = perms
                }
            }
        }
        viewModelScope.launch {
            appState._supervisors.collect { sups ->
                if (authViewModel._supervisors.value != sups) {
                    authViewModel._supervisors.value = sups
                }
            }
        }
        viewModelScope.launch {
            appState._rolePermissionsMap.collect { map ->
                val currentRole = adminViewModel.adminRole.value
                if (currentRole in listOf("OWNER", "SUPER_ADMIN", "MAIN_ADMIN")) {
                    adminViewModel._supervisorPermissions.value = listOf("ALL")
                    authViewModel._currentSupervisorPermissions.value = listOf("ALL")
                } else if (currentRole == "ADMIN") {
                    val adminPerms = map["ADMIN"] ?: com.serviseyem.security.AdminPermissionResolver.getAllAdminPermissions().toList()
                    adminViewModel._supervisorPermissions.value = adminPerms
                    authViewModel._currentSupervisorPermissions.value = adminPerms
                } else if (currentRole == "SUPERVISOR") {
                    val matchedSup = appState._supervisors.value.find { it.id == authViewModel.currentUserId.value }
                    val supPerms = com.serviseyem.security.AdminPermissionResolver.resolve("SUPERVISOR", matchedSup?.permissions, map).toList()
                    adminViewModel._supervisorPermissions.value = supPerms
                    authViewModel._currentSupervisorPermissions.value = supPerms
                }
            }
        }
    }
    private fun checkAndTriggerFavoriteOffersNotifications() {
    }
    // [نظام خرائط وملاحة عالمي - ملكنا]
    fun updateUserLocation(
        lat: Double,
        lng: Double,
        accuracyMeters: Float = 25f,
        timestampMs: Long = System.currentTimeMillis()
    ) {
        if (lat == 0.0 && lng == 0.0) return
        if (lat.isNaN() || lng.isNaN()) return
        val safeAcc = if (accuracyMeters.isFinite() && accuracyMeters > 0f) accuracyMeters else 50f
        val safeTs = if (timestampMs > 0L) timestampMs else System.currentTimeMillis()
        _userLatitude.value = lat
        _userLongitude.value = lng
        _userAccuracyMeters.value = safeAcc
        _lastLocationTimestampMs.value = safeTs
        if (lat in 11.5..19.5 && lng in 41.5..54.5) {
            appContext?.let { ctx ->
                runCatching {
                    ctx.getSharedPreferences("yemen_last_known_loc", android.content.Context.MODE_PRIVATE)
                        .edit()
                        .putFloat("lat", lat.toFloat())
                        .putFloat("lng", lng.toFloat())
                        .putFloat("acc", safeAcc)
                        .putLong("ts", safeTs)
                        .apply()
                }
            }
        }
    }
    @android.annotation.SuppressLint("MissingPermission")
    fun startLocationUpdates() {
        _isGpsTrackingActive.value = true
        val ctx = appContext ?: return
        try {
            if (_userLatitude.value == 0.0 && _userLongitude.value == 0.0) {
                runCatching {
                    val sp = ctx.getSharedPreferences("yemen_last_known_loc", android.content.Context.MODE_PRIVATE)
                    val savedLat = sp.getFloat("lat", 0f).toDouble()
                    val savedLng = sp.getFloat("lng", 0f).toDouble()
                    if (savedLat in 11.5..19.5 && savedLng in 41.5..54.5) {
                        _userLatitude.value = savedLat
                        _userLongitude.value = savedLng
                        _userAccuracyMeters.value = sp.getFloat("acc", 65f)
                        _lastLocationTimestampMs.value = sp.getLong("ts", 0L)
                    }
                }
            }
            if (!com.serviseyem.utils.LocationCapture.hasLocationPermission(ctx)) return

            val fusedClient = com.google.android.gms.location.LocationServices.getFusedLocationProviderClient(ctx)
            val lm = ctx.getSystemService(android.content.Context.LOCATION_SERVICE) as? android.location.LocationManager

            fusedClient.lastLocation.addOnSuccessListener { loc ->
                loc?.let {
                    updateUserLocation(
                        it.latitude,
                        it.longitude,
                        if (it.hasAccuracy() && it.accuracy > 0f) it.accuracy else 35f,
                        it.time.takeIf { t -> t > 0L } ?: System.currentTimeMillis()
                    )
                }
            }

            val lastNative = listOfNotNull(
                runCatching { lm?.getLastKnownLocation(android.location.LocationManager.GPS_PROVIDER) }.getOrNull(),
                runCatching { lm?.getLastKnownLocation(android.location.LocationManager.NETWORK_PROVIDER) }.getOrNull(),
                runCatching { lm?.getLastKnownLocation(android.location.LocationManager.PASSIVE_PROVIDER) }.getOrNull()
            ).maxByOrNull { it.time }
            lastNative?.let {
                updateUserLocation(
                    it.latitude,
                    it.longitude,
                    if (it.hasAccuracy() && it.accuracy > 0f) it.accuracy else 40f,
                    it.time.takeIf { t -> t > 0L } ?: System.currentTimeMillis()
                )
            }

            if (continuousFusedCallback == null) {
                val req = com.google.android.gms.location.LocationRequest.Builder(
                    com.google.android.gms.location.Priority.PRIORITY_HIGH_ACCURACY, 4_000L
                ).setMinUpdateIntervalMillis(2_000L).setMinUpdateDistanceMeters(1f).build()
                val cb = object : com.google.android.gms.location.LocationCallback() {
                    override fun onLocationResult(result: com.google.android.gms.location.LocationResult) {
                        result.lastLocation?.let { loc ->
                            updateUserLocation(
                                loc.latitude,
                                loc.longitude,
                                if (loc.hasAccuracy() && loc.accuracy > 0f) loc.accuracy else 22f,
                                loc.time.takeIf { t -> t > 0L } ?: System.currentTimeMillis()
                            )
                        }
                    }
                }
                continuousFusedCallback = cb
                runCatching { fusedClient.requestLocationUpdates(req, cb, android.os.Looper.getMainLooper()) }
            }

            if (continuousNativeListener == null && lm != null) {
                val nl = object : android.location.LocationListener {
                    override fun onLocationChanged(loc: android.location.Location) {
                        updateUserLocation(
                            loc.latitude,
                            loc.longitude,
                            if (loc.hasAccuracy() && loc.accuracy > 0f) loc.accuracy else 22f,
                            loc.time.takeIf { t -> t > 0L } ?: System.currentTimeMillis()
                        )
                    }
                    @Deprecated("Deprecated in API 29")
                    override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) {}
                    override fun onProviderEnabled(provider: String) {}
                    override fun onProviderDisabled(provider: String) {}
                }
                continuousNativeListener = nl
                runCatching {
                    if (lm.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER)) {
                        lm.requestLocationUpdates(android.location.LocationManager.GPS_PROVIDER, 3_000L, 1f, nl, android.os.Looper.getMainLooper())
                    }
                }
                runCatching {
                    if (lm.isProviderEnabled(android.location.LocationManager.NETWORK_PROVIDER)) {
                        lm.requestLocationUpdates(android.location.LocationManager.NETWORK_PROVIDER, 5_000L, 3f, nl, android.os.Looper.getMainLooper())
                    }
                }
            }

            viewModelScope.launch {
                val fresh = com.serviseyem.utils.LocationCapture.fresh(ctx, 8_000L, 2500f)
                fresh?.let {
                    updateUserLocation(
                        it.latitude,
                        it.longitude,
                        if (it.hasAccuracy() && it.accuracy > 0f) it.accuracy else 25f,
                        it.time.takeIf { t -> t > 0L } ?: System.currentTimeMillis()
                    )
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("MainViewModel", "Error in startLocationUpdates: ", e)
        }
    }
    fun refreshData(showNotification: Boolean = false) {
        viewModelScope.launch {
            _isRefreshing.value = true
            _uiErrorMessage.value = null
            try {
                appContext?.let { realtimeSyncHelper.initContext(it) }
                if (realtimeSyncHelper?.firestoreListeners?.isNotEmpty() == true) {
                    realtimeSyncHelper?.loadOnDemandInitialData(appState, forceRefresh = true)
                } else {
                    setupRealtimeFirestoreListeners()
                }
            } catch (e: Exception) {
                _uiErrorMessage.value = "تعذر تحديث البيانات: ${e.localizedMessage}"
            } finally {
                kotlinx.coroutines.delay(600)
                _isRefreshing.value = false
            }
        }
    }
    fun updateOnlineStatus(online: Boolean) {
        _isOnline.value = online
    }
    fun retryConnection(context: android.content.Context) {
        val cm = context.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
        if (cm != null) {
            val activeNetwork = cm.activeNetwork
            val capabilities = cm.getNetworkCapabilities(activeNetwork)
            val online = capabilities?.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
            _isOnline.value = online
            if (online) {
                if (realtimeSyncHelper?.firestoreListeners?.isEmpty() == true) {
                    setupRealtimeFirestoreListeners()
                } else {
                    viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                        realtimeSyncHelper?.loadOnDemandInitialData(appState)
                    }
                }
            }
        }
    }
    fun initializeUserIdentity(context: android.content.Context) {
        appContext = context.applicationContext
        appContext?.let { realtimeSyncHelper.initContext(it) }
        authViewModel.appContext = appContext
        homeViewModel.appContext = appContext
        bookingViewModel.appContext = appContext
        adminViewModel.appContext = appContext
        settingsViewModel.appContext = appContext
        instantRequestViewModel.appContext = appContext
        bookingViewModel.getCoupons = { _coupons.value }
        bookingViewModel.getProviders = { _providers.value }
        bookingViewModel.getCurrentUserPhone = { _currentUserPhone.value }
        bookingViewModel.getCurrentUserName = { _currentUserName.value }
        bookingViewModel.getCurrentUserResidence = { _currentUserResidence.value }
        bookingViewModel.setCurrentUserPhone = { _currentUserPhone.value = it }
        bookingViewModel.setCurrentUserName = { _currentUserName.value = it }
        bookingViewModel.setCurrentUserResidence = { _currentUserResidence.value = it }
        bookingViewModel.onAddNotification = { title, message, targetType, targetValue ->
            addNotification(title = title, message = message, targetType = targetType, targetValue = targetValue)
        }
        bookingViewModel.triggerNotificationCallback = { msg ->
            triggerNotification(msg)
        }
        bookingViewModel.onOpenOrCreateChatChannel = { targetId, targetType, targetName, targetPhone, targetCategory, relatedEntityId, relatedEntityType, onComplete ->
            openOrCreateChatChannel(
                targetId = targetId,
                targetType = targetType,
                targetName = targetName,
                targetPhone = targetPhone,
                targetCategory = targetCategory,
                relatedEntityId = relatedEntityId,
                relatedEntityType = relatedEntityType,
                onCreated = onComplete
            )
        }
        homeViewModel.navigateToMapCallback = {
            navigateToScreen(AppScreens.MAP_VIEW)
        }
        adminViewModel.getHomeViewModel = { homeViewModel }
        adminViewModel.getSettingsViewModel = { settingsViewModel }
        adminViewModel.getBookingViewModel = { bookingViewModel }
        adminViewModel.getInstantRequestViewModel = { instantRequestViewModel }
        adminViewModel.getNotifications = { _notifications }
        adminViewModel.onAddNotification = { title, message, targetType, targetValue ->
            addNotification(title = title, message = message, targetType = targetType, targetValue = targetValue)
        }
        adminViewModel.onTriggerNotificationFull = { title, message, targetType, targetValue ->
            triggerNotification(title = title, message = message, targetType = targetType, targetValue = targetValue)
        }
        adminViewModel.onTriggerNotification = { msg ->
            triggerNotification(msg)
        }
        adminViewModel.onApplyFilters = {
            homeViewModel.applyFilters(_currentUserResidence.value)
        }
        storeManagementViewModel.onTriggerNotification = { msg -> triggerNotification(msg) }
        propertyManagementViewModel.onTriggerNotification = { msg -> triggerNotification(msg) }
        jobManagementViewModel.onTriggerNotification = { msg -> triggerNotification(msg) }
        paymentManagementViewModel.onTriggerNotification = { msg -> triggerNotification(msg) }
        settingsViewModel.getAuthViewModel = { authViewModel }
        settingsViewModel.getHomeViewModel = { homeViewModel }
        settingsViewModel.getBookingViewModel = { bookingViewModel }
        settingsViewModel.getAdminViewModel = { adminViewModel }
        settingsViewModel.getProviders = { _providers }
        settingsViewModel.getBookings = { _bookings }
        settingsViewModel.getCategories = { _categories }
        settingsViewModel.getStores = { _stores }
        settingsViewModel.getProperties = { _properties }
        settingsViewModel.getPasswordRecoveryWaitingPhone = { _passwordRecoveryWaitingPhone }
        settingsViewModel.setPasswordRecoveryWaitingPhone = { _passwordRecoveryWaitingPhone.value = it }
        settingsViewModel.verifyAdminOrOwnerPassword = { password ->
            verifyAdminOrOwnerPassword(password)
        }
        settingsViewModel.triggerNotification = { msg ->
            triggerNotification(msg)
        }
        instantRequestViewModel.triggerNotification = { msg ->
            triggerNotification(msg)
        }
        instantRequestViewModel.addNotification = { title, message, targetType, targetValue ->
            addNotification(title = title, message = message, targetType = targetType, targetValue = targetValue)
        }
        instantRequestViewModel.getOrCreateChatChannel = { providerId, providerName, customerPhone, customerName ->
            openOrCreateChatChannel(
                targetId = providerId,
                targetType = "URGENT_REQUEST",
                targetName = providerName,
                targetPhone = customerPhone,
                targetCategory = "",
                relatedEntityId = "",
                relatedEntityType = "URGENT_REQUEST",
                onCreated = { }
            )
        }
        try {
            authViewModel.initializeUserIdentity(context) { savedFavs ->
                _favoriteIds.value = savedFavs
                checkAndTriggerFavoriteOffersNotifications()
            }
        } catch (e: Exception) {
            android.util.Log.e("MainViewModel", "❌ Error in AuthViewModel initialization", e)
        }
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                setupRealtimeFirestoreListeners()
            } catch (e: Exception) {
                android.util.Log.e("MainViewModel", "❌ Error in setting up realtime listeners", e)
            }
            try {
                settingsViewModel.loadCardSettings()
            } catch (e: Exception) {
                android.util.Log.e("MainViewModel", "❌ Error in SettingsViewModel loadCardSettings", e)
            }
            try {
                if (adminViewModel.adminRole.value in listOf("OWNER", "SUPER_ADMIN", "MAIN_ADMIN", "ADMIN", "SUPERVISOR")) {
                    adminViewModel.loadPendingTechnicians()
                }
            } catch (e: Exception) {
                android.util.Log.e("MainViewModel", "❌ Error in AdminViewModel loadPendingTechnicians", e)
            }
            try {
                if (adminViewModel.adminRole.value in listOf("OWNER", "SUPER_ADMIN", "MAIN_ADMIN", "ADMIN", "SUPERVISOR")) {
                    seedFirestoreIfEmpty()
                }
            } catch (e: Exception) {
                android.util.Log.e("MainViewModel", "❌ Error in seedFirestoreIfEmpty", e)
            }
        }
        // راقب اكتمال تحميل البيانات الأساسية
        viewModelScope.launch {
            settings.collect {
                isSettingsLoaded = true
                checkInitializationComplete()
            }
        }
        viewModelScope.launch {
            categories.collect { cats ->
                if (cats.isNotEmpty()) {
                    isCategoriesLoaded = true
                    checkInitializationComplete()
                }
            }
        }
        viewModelScope.launch {
            cities.collect { cityList ->
                if (cityList.isNotEmpty()) {
                    isCitiesLoaded = true
                    checkInitializationComplete()
                }
            }
        }
        viewModelScope.launch {
            providers.collect { provList ->
                if (provList.isNotEmpty()) {
                    isProvidersLoaded = true
                    checkInitializationComplete()
                }
            }
        }
        // مهلة أمان قصوى (fallback) للشاشة الترحيبية في حالة ضعف الاتصال
        viewModelScope.launch {
            kotlinx.coroutines.delay(2800)
            if (!_isInitialized.value) {
                _isInitialized.value = true
            }
            
            // Self-repair: If after 6.8 seconds no data is synced, reload catalog cleanly (and only seed if staff)
            kotlinx.coroutines.delay(4000)
            if (providers.value.isEmpty() && stores.value.isEmpty()) {
                android.util.Log.w("MainViewModel", "⚠️ No data detected after sync. Retrying delta sync...")
                if (adminViewModel.adminRole.value in listOf("OWNER", "SUPER_ADMIN", "MAIN_ADMIN", "ADMIN", "SUPERVISOR")) {
                    seedFirestoreIfEmpty(force = true)
                } else {
                    realtimeSyncHelper?.loadOnDemandInitialData(appState, forceRefresh = false)
                }
            }
        }
    }
    fun setupRealtimeFirestoreListeners() {
        appContext?.let { realtimeSyncHelper?.initContext(it) }
        realtimeSyncHelper?.clearListeners()
        realtimeSyncHelper?.setupRealtimeFirestoreListeners(
            appState = appState,
            userId = authViewModel.currentUserId.value,
            userPhone = authViewModel.currentUserPhone.value,
            adminRole = adminViewModel.adminRole.value
        )

        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            realtimeSyncHelper?.loadOnDemandInitialData(appState, forceRefresh = false)
        }
    }

    val hasMoreProviders: StateFlow<Boolean> get() = appState.hasMoreProviders
    val hasMoreStores: StateFlow<Boolean> get() = appState.hasMoreStores
    val hasMoreProperties: StateFlow<Boolean> get() = appState.hasMoreProperties
    val isLoadingMore: StateFlow<Boolean> get() = appState.isLoadingMore

    fun loadMoreProviders() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            realtimeSyncHelper.loadNextProvidersPage(appState)
        }
    }

    fun loadMoreStores() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            realtimeSyncHelper.loadNextStoresPage(appState)
        }
    }

    fun loadMoreProperties() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            realtimeSyncHelper.loadNextPropertiesPage(appState)
        }
    }
    fun seedFirestoreIfEmpty(force: Boolean = false) {
        if (force) isSeeded = false
        val isStaff = adminViewModel.adminRole.value in listOf("OWNER", "SUPER_ADMIN", "MAIN_ADMIN", "ADMIN", "SUPERVISOR")
        firestoreSeedHelper?.seedFirestoreIfEmpty(
            force = force,
            context = appContext,
            isStaff = isStaff
        )
    }
    override fun getDefaultStoresList(): List<com.serviseyem.data.StoreEntity> {
        return com.serviseyem.data.helpers.DefaultDemoData.getDemoStores()
    }
    override fun getDefaultPropertiesList(): List<com.serviseyem.data.PropertyEntity> {
        return com.serviseyem.data.helpers.DefaultDemoData.getDemoProperties()
    }
    override fun getDefaultProvidersList(): List<com.serviseyem.data.ProviderEntity> {
        return com.serviseyem.data.helpers.DefaultDemoData.getDemoProviders()
    }
    override suspend fun uploadImageStringOrUri(
        context: android.content.Context,
        input: String,
        storagePath: String,
        maxSizeBytes: Long
    ): String {
        return registrationHelper?.uploadImageStringOrUri(context, input, storagePath, maxSizeBytes) ?: input
    }
    override fun getAuthEmailForPhone(phone: String): String = authViewModel.getAuthEmailForPhone(phone)

    data class RestoreAccountMatch(
        val type: String,
        val name: String,
        val provider: com.serviseyem.data.ProviderEntity? = null,
        val store: com.serviseyem.data.StoreEntity? = null,
        val property: com.serviseyem.data.PropertyEntity? = null,
        val job: com.serviseyem.data.JobEntity? = null
    )

    /**
     * 🌐 مراقبة حالة طلب استعادة كلمة المرور بشكل حي
     * هذه الدالة تمنع الواجهة من الوصول المباشر إلى Firestore.
     */
    fun observePasswordRecoveryStatus(
        phone: String,
        onUpdate: (status: String, newPassword: String, accountName: String, accountType: String) -> Unit
    ): com.google.firebase.firestore.ListenerRegistration? {
        return authViewModel.observePasswordRecoveryStatus(phone, onUpdate)
    }

    /**
     * 🔑 إرسال طلب استعادة كلمة مرور
     * تفويض إلى AuthViewModel لمنع كتابة Firestore من MainViewModel كمنطق UI
     */
    fun requestPasswordRecovery(
        phone: String,
        name: String,
        accountType: String
    ) {
        authViewModel.requestPasswordRecovery(phone, name, accountType)
    }

    /**
     * 🔍 البحث الشامل في كافة الفئات (Server-Side)
     * لحل مشكلة عنق الزجاجة عند كبر حجم البيانات
     */
    suspend fun searchAll(query: String): Map<String, List<Any>> {
        val providers = realtimeSyncHelper?.searchProviders(query) ?: emptyList()
        val stores = realtimeSyncHelper?.searchStores(query) ?: emptyList()
        val properties = realtimeSyncHelper?.searchProperties(query) ?: emptyList()
        val jobs = realtimeSyncHelper?.searchJobs(query) ?: emptyList()
        
        return mapOf(
            "providers" to providers,
            "stores" to stores,
            "properties" to properties,
            "jobs" to jobs
        )
    }

    /**
     * 🗑️ حذف ناعم للكيان عبر طبقة الـ ViewModel بدلاً من الوصول المباشر لـ Firestore من الـ UI
     */
    fun softDeleteEntity(
        collection: String,
        entityId: String,
        onSuccess: () -> Unit,
        onError: (Exception) -> Unit
    ) {
        val now = System.currentTimeMillis()
        db.collection(collection).document(entityId)
            .update(mapOf("isDeleted" to true, "deletedAt" to now, "updatedAt" to now))
            .addOnSuccessListener {
                com.serviseyem.sync.FirestoreDeltaSyncManager.bumpVersionForCollectionAsync(db, collection)
                onSuccess()
            }
            .addOnFailureListener { onError(it) }
    }

    /**
     * 📦 إضافة منتج جديد مباشرة عبر طبقة الـ ViewModel
     */
    fun addProductDirect(
        product: com.serviseyem.data.ProductEntity,
        onSuccess: () -> Unit,
        onError: (Exception) -> Unit
    ) {
        val stamped = product.copy(updatedAt = System.currentTimeMillis())
        db.collection("products").document(stamped.id)
            .set(stamped)
            .addOnSuccessListener {
                com.serviseyem.sync.FirestoreDeltaSyncManager.bumpVersionAsync(db, "products")
                onSuccess()
            }
            .addOnFailureListener { onError(it) }
    }

    /**
     * 16. التنبؤ بالازدحام (Predictive Congestion) محلياً بدون استهلاك Firebase
     * يحلل الحجوزات التاريخية لحساب أوقات وساعات الذروة في كل حي أو منطقة
     */
    data class CongestionForecast(
        val area: String,
        val hourOfDay: Int,
        val level: String, // "منخفض", "متوسط", "ذروة وازدحام"
        val congestionColorHex: Long,
        val advisory: String
    )

    fun predictAreaCongestion(areaName: String, targetHour: Int = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)): CongestionForecast {
        val areaBookings = bookings.value.filter { b ->
            val provider = providers.value.find { it.id == b.providerId }
            (provider?.area?.contains(areaName, ignoreCase = true) == true) ||
            (b.customerArea.contains(areaName, ignoreCase = true))
        }

        // حساب عدد الطلبات في نفس الساعة
        val hourlyCount = areaBookings.count { b ->
            val timeMs = if (b.scheduledAt > 0) b.scheduledAt else b.createdAt
            val cal = java.util.Calendar.getInstance().apply { timeInMillis = if (timeMs > 0) timeMs else System.currentTimeMillis() }
            cal.get(java.util.Calendar.HOUR_OF_DAY) == targetHour
        }

        return when {
            hourlyCount >= 5 || targetHour in 17..20 -> CongestionForecast(
                area = areaName,
                hourOfDay = targetHour,
                level = "ذروة وازدحام 🚗🔴",
                congestionColorHex = 0xFFEF4444,
                advisory = "هذه المنطقة تشهد نشاطاً وازدحاماً مرتفعاً عادةً في الساعة $targetHour:00، يفضل التحرك مبكراً."
            )
            hourlyCount in 2..4 || targetHour in 12..14 -> CongestionForecast(
                area = areaName,
                hourOfDay = targetHour,
                level = "حركة متوسطة 🟡",
                congestionColorHex = 0xFFF59E0B,
                advisory = "حركة طبيعية مع بعض الكثافة عند التقاطعات والأسواق."
            )
            else -> CongestionForecast(
                area = areaName,
                hourOfDay = targetHour,
                level = "طريق سالك وسلس 🟢",
                congestionColorHex = 0xFF10B981,
                advisory = "حركة السير سلسة ولا توجد مؤشرات ازدحام حالياً."
            )
        }
    }

}
