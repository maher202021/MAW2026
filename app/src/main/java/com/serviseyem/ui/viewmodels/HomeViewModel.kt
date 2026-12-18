package com.serviseyem.ui.viewmodels
import com.serviseyem.ui.helpers.AppState

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import com.serviseyem.ui.*
import com.serviseyem.data.BannerEntity
import com.serviseyem.data.CategoryEntity
import com.serviseyem.data.ProviderEntity
import com.serviseyem.data.StoreEntity
import com.serviseyem.data.PropertyEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID


import javax.inject.Inject


open class HomeViewModel @Inject constructor(
    val appState: AppState
) : BaseViewModel() {

    internal val _categories get() = appState._categories
    val categories: StateFlow<List<CategoryEntity>> = _categories.asStateFlow()

    internal val _providers get() = appState._providers
    val providers: StateFlow<List<ProviderEntity>> = _providers.asStateFlow()

    internal val _allProvidersRaw get() = appState._allProvidersRaw
    val allProvidersRaw: StateFlow<List<ProviderEntity>> = _allProvidersRaw.asStateFlow()

    internal val _allStoresRaw get() = appState._allStoresRaw
    val allStoresRaw: StateFlow<List<StoreEntity>> = _allStoresRaw.asStateFlow()

    internal val _allPropertiesRaw get() = appState._allPropertiesRaw
    val allPropertiesRaw: StateFlow<List<PropertyEntity>> = _allPropertiesRaw.asStateFlow()

    internal val _filteredProviders = MutableStateFlow<List<ProviderEntity>>(emptyList())
    val filteredProviders: StateFlow<List<ProviderEntity>> = _filteredProviders.asStateFlow()

    internal val _filteredStores = MutableStateFlow<List<StoreEntity>>(emptyList())
    val filteredStores: StateFlow<List<StoreEntity>> = _filteredStores.asStateFlow()

    internal val _filteredProperties = MutableStateFlow<List<PropertyEntity>>(emptyList())
    val filteredProperties: StateFlow<List<PropertyEntity>> = _filteredProperties.asStateFlow()

    internal val _banners get() = appState._banners
    val banners: StateFlow<List<BannerEntity>> = _banners.asStateFlow()

    internal val _selectedCategoryId = MutableStateFlow<String?>(null)
    val selectedCategoryId: StateFlow<String?> = _selectedCategoryId.asStateFlow()

    internal val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    internal val _filterVipOnly = MutableStateFlow(false)
    val filterVipOnly: StateFlow<Boolean> = _filterVipOnly.asStateFlow()

    internal val _filterAvailableOnly = MutableStateFlow(false)
    val filterAvailableOnly: StateFlow<Boolean> = _filterAvailableOnly.asStateFlow()

    internal val _filterByCurrentCityOnly = MutableStateFlow(false)
    val filterByCurrentCityOnly: StateFlow<Boolean> = _filterByCurrentCityOnly.asStateFlow()

    internal val _filterCityId = MutableStateFlow<String?>(null)
    val filterCityId: StateFlow<String?> = _filterCityId.asStateFlow()

    internal val _filterNeighborhoodName = MutableStateFlow("")
    val filterNeighborhoodName: StateFlow<String> = _filterNeighborhoodName.asStateFlow()

    internal val _phoneOrNameFilter = MutableStateFlow("")
    val phoneOrNameFilter: StateFlow<String> = _phoneOrNameFilter.asStateFlow()

    internal val _activeBrowserTab = MutableStateFlow("الرئيسية")
    val activeBrowserTab: StateFlow<String> = _activeBrowserTab.asStateFlow()

    internal val _maxKmRadius get() = appState._maxKmRadius
    val maxKmRadius: StateFlow<Int> = _maxKmRadius.asStateFlow()

    // ==========================================
    // 🗺️ Map & Location Utilities (Transferred from MapViewModel)
    // ==========================================
    internal val _userLatitude = MutableStateFlow(15.3694) // Default Sana'a
    val userLatitude: StateFlow<Double> = _userLatitude.asStateFlow()

    internal val _userLongitude = MutableStateFlow(44.1910)
    val userLongitude: StateFlow<Double> = _userLongitude.asStateFlow()

    internal val _selectedCityName = MutableStateFlow("صنعاء")
    val selectedCityName: StateFlow<String> = _selectedCityName.asStateFlow()

    internal val _isManualLocationMode = MutableStateFlow(false)
    val isManualLocationMode: StateFlow<Boolean> = _isManualLocationMode.asStateFlow()

    private val cachedFilteredResults = object : java.util.LinkedHashMap<String, List<ProviderEntity>>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<ProviderEntity>>?): Boolean = size > 30
    }
    private val cacheLock = Any()
    private var lastStorePropCacheKey: String = ""

    init {
        viewModelScope.launch {
            _providers.collect {
                clearCache()
                applyFilters()
            }
        }
    }

    fun clearCache() {
        synchronized(cacheLock) {
            cachedFilteredResults.clear()
            lastStorePropCacheKey = ""
        }
    }

    private fun generateCacheKey(vararg params: Any?): String {
        return params.joinToString("_")
    }

    fun applyFilters(userResidence: String = "") {
        val allProviders = _providers.value
        val selectedCat = _selectedCategoryId.value
        val rawQuery = _searchQuery.value.trim().lowercase()
        val normQuery = com.serviseyem.utils.ArabicNormalizer.normalize(rawQuery)
        val vipOnly = _filterVipOnly.value
        val availOnly = _filterAvailableOnly.value
        val cityId = _filterCityId.value
        val neighborhood = com.serviseyem.utils.ArabicNormalizer.normalize(_filterNeighborhoodName.value)
        val phoneName = com.serviseyem.utils.ArabicNormalizer.normalize(_phoneOrNameFilter.value)
        val currentCityOnly = _filterByCurrentCityOnly.value

        val radiusKm = _maxKmRadius.value
        val userLat = _userLatitude.value
        val userLng = _userLongitude.value

        val cacheKey = generateCacheKey(
            allProviders.hashCode(),
            selectedCat,
            normQuery,
            vipOnly,
            availOnly,
            cityId,
            neighborhood,
            phoneName,
            currentCityOnly,
            userResidence,
            radiusKm,
            userLat,
            userLng
        )

        // Store and Property filtering (memoized when query & source collections are unchanged)
        val allStores = appState._stores.value
        val allProperties = appState._properties.value
        val allProducts = appState._products.value
        val storePropKey = "${normQuery}_${allStores.size}_${allProperties.size}_${allProducts.size}"
        if (storePropKey != lastStorePropCacheKey) {
            val matchedStoreIds = if (normQuery.isEmpty()) emptySet() else allProducts.filter {
                com.serviseyem.utils.ArabicNormalizer.normalize(it.name).contains(normQuery) ||
                    com.serviseyem.utils.ArabicNormalizer.normalize(it.description).contains(normQuery)
            }.map { it.storeId }.toSet()

            _filteredStores.value = allStores.filter { s ->
                normQuery.isEmpty() ||
                    com.serviseyem.utils.ArabicNormalizer.normalize(s.name).contains(normQuery) ||
                    s.phone.contains(rawQuery) ||
                    s.categoryId.lowercase().contains(rawQuery) ||
                    matchedStoreIds.contains(s.id)
            }.take(50)

            _filteredProperties.value = allProperties.filter { p ->
                normQuery.isEmpty() ||
                    com.serviseyem.utils.ArabicNormalizer.normalize(p.title).contains(normQuery) ||
                    p.phone.contains(rawQuery) ||
                    p.cityId.lowercase().contains(rawQuery) ||
                    com.serviseyem.utils.ArabicNormalizer.normalize(p.localNeighborhood).contains(normQuery) ||
                    com.serviseyem.utils.ArabicNormalizer.normalize(p.propertyType).contains(normQuery)
            }.take(50)
            lastStorePropCacheKey = storePropKey
        }

        val cachedHit = synchronized(cacheLock) { cachedFilteredResults[cacheKey] }
        if (cachedHit != null) {
            _filteredProviders.value = cachedHit
            return
        }

        var filtered = allProviders

        if (!selectedCat.isNullOrBlank() && selectedCat != "ALL" && selectedCat != "الكل") {
            filtered = filtered.filter { it.categoryId == selectedCat }
        }
        if (normQuery.isNotEmpty()) {
            filtered = filtered.filter {
                com.serviseyem.utils.ArabicNormalizer.normalize(it.name).contains(normQuery) ||
                    com.serviseyem.utils.ArabicNormalizer.normalize(it.profession).contains(normQuery) ||
                    com.serviseyem.utils.ArabicNormalizer.normalize(it.specialization).contains(normQuery) ||
                    com.serviseyem.utils.ArabicNormalizer.normalize(it.customCategoryName).contains(normQuery) ||
                    com.serviseyem.utils.ArabicNormalizer.normalize(it.area).contains(normQuery) ||
                    com.serviseyem.utils.ArabicNormalizer.normalize(it.localNeighborhood).contains(normQuery) ||
                    it.phone.contains(rawQuery)
            }
        }

        if (vipOnly) {
            filtered = filtered.filter { it.isVip || it.subscriptionStatus == "APPROVED" || it.subscriptionStatus == "ACCEPTED" }
        }
        if (availOnly) {
            filtered = filtered.filter { it.isAvailable }
        }
        if (cityId != null) {
            filtered = filtered.filter { it.cityId == cityId }
        }
        val cleanResidence = userResidence.trim().lowercase()
        if (_filterByCurrentCityOnly.value && cleanResidence.isNotEmpty() && cleanResidence != "الكل" && cleanResidence != "اليمن") {
            filtered = filtered.filter { p ->
                val pArea = p.area.trim().lowercase()
                val pCity = p.cityId.trim().lowercase()
                val pNeigh = p.localNeighborhood.trim().lowercase()
                (pArea.isNotEmpty() && (pArea.contains(cleanResidence) || cleanResidence.contains(pArea))) ||
                (pCity.isNotEmpty() && pCity.contains(cleanResidence)) ||
                (pNeigh.isNotEmpty() && pNeigh.contains(cleanResidence))
            }
        }
        if (neighborhood.isNotEmpty()) {
            filtered = filtered.filter { com.serviseyem.utils.ArabicNormalizer.normalize(it.localNeighborhood).contains(neighborhood) }
        }
        if (phoneName.isNotEmpty()) {
            filtered = filtered.filter {
                com.serviseyem.utils.ArabicNormalizer.normalize(it.name).contains(phoneName) ||
                    it.phone.contains(phoneName)
            }
        }
        if (radiusKm in 1..499 && userLat != 0.0 && userLng != 0.0) {
            filtered = filtered.filter { p ->
                if (p.latitude == 0.0 && p.longitude == 0.0) {
                    true
                } else {
                    val distMeters = com.serviseyem.utils.calculateDistanceInMeters(userLat, userLng, p.latitude, p.longitude)
                    (distMeters / 1000.0) <= radiusKm.toDouble()
                }
            }
        }

        val finalResult = filtered.take(100)
        synchronized(cacheLock) {
            cachedFilteredResults[cacheKey] = finalResult
        }
        _filteredProviders.value = finalResult
    }

    fun setActiveBrowserTab(tabName: String) {
        _activeBrowserTab.value = tabName
    }

    fun openBrowserTab(tabName: String, categoryId: String? = null, query: String = "") {
        _activeBrowserTab.value = tabName
        _selectedCategoryId.value = categoryId
        _searchQuery.value = query
        clearCache()
        applyFilters()
    }

    fun selectCategory(categoryId: String?, userResidence: String = "") {
        _selectedCategoryId.value = categoryId
        applyFilters(userResidence)
        
        try {
            val bundle = android.os.Bundle().apply {
                putString("category_id", categoryId ?: "all")
            }
            com.serviseyem.MyApplication.logFirebaseEvent("select_category", bundle)
        } catch (e: Exception) {
            android.util.Log.w("HomeViewModel", "Home operation error: ${e.message}", e)
        }
    }

    fun updateSearchQuery(query: String, userResidence: String = "") {
        _searchQuery.value = query
        applyFilters(userResidence)

        try {
            val bundle = android.os.Bundle().apply {
                putString("search_query", query)
            }
            com.serviseyem.MyApplication.logFirebaseEvent("search_query", bundle)
        } catch (e: Exception) {
            android.util.Log.w("HomeViewModel", "Home operation error: ${e.message}", e)
        }
    }

    fun toggleVipFilter(userResidence: String = "") {
        _filterVipOnly.value = !_filterVipOnly.value
        applyFilters(userResidence)
    }

    fun toggleAvailableFilter(userResidence: String = "") {
        _filterAvailableOnly.value = !_filterAvailableOnly.value
        applyFilters(userResidence)
    }

    fun toggleFilterByCurrentCityOnly(enabled: Boolean? = null, userResidence: String = "") {
        _filterByCurrentCityOnly.value = enabled ?: !_filterByCurrentCityOnly.value
        applyFilters(userResidence)
    }

    fun setCityFilter(cityId: String?, userResidence: String = "") {
        _filterCityId.value = cityId
        applyFilters(userResidence)
    }

    fun setNeighborhoodFilter(neighborhood: String, userResidence: String = "") {
        _filterNeighborhoodName.value = neighborhood
        applyFilters(userResidence)
    }

    fun setPhoneOrNameFilter(text: String, userResidence: String = "") {
        _phoneOrNameFilter.value = text
        applyFilters(userResidence)
    }

    fun setRadiusKm(km: Int, userResidence: String = "") {
        _maxKmRadius.value = km
        applyFilters(userResidence)
    }

    fun addBanner(title: String, url: String, redirect: String, type: String, size: String, duration: Int, displayTime: String = "طوال اليوم") {
        val banner = BannerEntity(
            id = "banner_" + UUID.randomUUID().toString().take(6),
            title = title,
            url = url,
            redirectCategory = redirect,
            type = type,
            size = size,
            duration = duration,
            displayTime = displayTime
        )
        db.collection("banners").document(banner.id).set(banner)
            .addOnSuccessListener {
                com.serviseyem.sync.FirestoreDeltaSyncManager.bumpVersionAsync(db, "banners")
                _banners.value = (_banners.value.filter { it.id != banner.id } + banner).sortedBy { it.order }
                triggerToast("🖼️ تم إضافة إعلان جديد: $title")
            }
            .addOnFailureListener { e ->
                triggerToast("❌ فشل إضافة الإعلان: ${e.localizedMessage}")
            }
    }

    fun deleteBanner(bannerId: String) {
        db.collection("banners").document(bannerId).delete()
            .addOnSuccessListener {
                com.serviseyem.sync.FirestoreDeltaSyncManager.bumpVersionAsync(db, "banners")
                _banners.value = _banners.value.filterNot { it.id == bannerId }
                triggerToast("🗑️ تم حذف الإعلان")
            }
            .addOnFailureListener { e ->
                triggerToast("❌ فشل حذف الإعلان: ${e.localizedMessage}")
            }
    }

    fun addNewCategory(nameAr: String, nameEn: String, icon: String, description: String, parentId: String = "", isMainCategory: Boolean = true) {
        val nextId = UUID.randomUUID().toString().take(6)
        val extraCat = CategoryEntity(
            id = nextId,
            name = nameAr,
            nameEn = nameEn,
            icon = icon,
            description = description,
            order = _categories.value.size + 1,
            parentId = parentId,
            isMainCategory = isMainCategory
        )
        db.collection("categories").document(nextId).set(extraCat)
            .addOnSuccessListener {
                com.serviseyem.sync.FirestoreDeltaSyncManager.bumpVersionAsync(db, "categories")
                _categories.value = (_categories.value.filter { it.id != nextId } + extraCat).sortedBy { it.order }
                triggerToast("📂 تم إضافة القسم الجديد $nameAr بنجاح!")
            }
            .addOnFailureListener { e ->
                triggerToast("❌ فشل إضافة القسم: ${e.localizedMessage}")
            }
    }

    fun deleteCategory(categoryId: String) {
        db.collection("categories").document(categoryId).delete()
            .addOnSuccessListener {
                com.serviseyem.sync.FirestoreDeltaSyncManager.bumpVersionAsync(db, "categories")
                _categories.value = _categories.value.filterNot { it.id == categoryId }
                triggerToast("🗑️ تم حذف القسم بنجاح")
            }
            .addOnFailureListener { e ->
                triggerToast("❌ فشل حذف القسم: ${e.localizedMessage}")
            }
    }

    // ==========================================
    // 🗺️ Map & Location Utilities (Transferred from MapViewModel)
    // ==========================================
    fun updateUserLocation(lat: Double, lng: Double) {
        if (lat != 0.0 && lng != 0.0) {
            _userLatitude.value = lat
            _userLongitude.value = lng
        }
    }

    fun setManualLocation(lat: Double, lng: Double, cityName: String = "موقع مخصص") {
        _isManualLocationMode.value = true
        _userLatitude.value = lat
        _userLongitude.value = lng
        _selectedCityName.value = cityName
    }

    fun selectYemeniCity(cityName: String) {
        val coords = when (cityName) {
            "عدن" -> Pair(12.7855, 45.0187)
            "تعز" -> Pair(13.5795, 44.0209)
            "إب" -> Pair(13.9667, 44.1833)
            "الحديدة" -> Pair(14.7978, 42.9545)
            "المكلا" -> Pair(14.5425, 49.1242)
            "مأرب" -> Pair(15.4633, 45.3267)
            "ذمار" -> Pair(14.5427, 44.4051)
            else -> Pair(15.3694, 44.1910) // صنعاء
        }
        setManualLocation(coords.first, coords.second, cityName)
    }

    fun calculateFormattedDistance(destLat: Double, destLng: Double): String {
        val meters = com.serviseyem.utils.calculateDistanceInMeters(_userLatitude.value, _userLongitude.value, destLat, destLng)
        return com.serviseyem.utils.formatDistance(meters)
    }

    fun calculateEtaText(destLat: Double, destLng: Double): String {
        val meters = com.serviseyem.utils.calculateDistanceInMeters(_userLatitude.value, _userLongitude.value, destLat, destLng)
        val km = meters / 1000.0
        return if (km < 1.0) {
            val mins = (km / 5.0 * 60.0).toInt().coerceAtLeast(1)
            "⏱️ ~ $mins دقيقة سيراً"
        } else {
            val mins = (km / 40.0 * 60.0).toInt().coerceAtLeast(2)
            "🚘 ~ $mins دقيقة بالسيارة"
        }
    }

    var navigateToMapCallback: (() -> Unit)? = null

    fun openExternalDirections(context: android.content.Context, destLat: Double, destLng: Double, label: String = "الوجهة") {
        try {
            navigateToMapCallback?.invoke()
        } catch (e: Exception) {
            android.util.Log.w("HomeViewModel", "Home operation error: ${e.message}", e)
            triggerToast("📍 جاري الانتقال لخريطة التطبيق...")
        }
    }
}
