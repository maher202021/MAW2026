@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.serviseyem.ui.screens.map
import com.serviseyem.ui.*

import androidx.compose.runtime.*
import com.serviseyem.data.PropertyEntity
import com.serviseyem.data.ProviderEntity
import com.serviseyem.data.StoreEntity
import com.serviseyem.ui.MainViewModel
import com.serviseyem.utils.VisualThemePalette
import com.serviseyem.utils.resolveThemePalette

/**
 * 🗺️ MapScreen
 * Modern, modular, high-performance Map Screen delegating to dedicated sub-modules:
 * - MapScreenContent (Primary presentation layout)
 * - MapScreenState (State container)
 * - MapScreenFilters (City & category filter logic)
 * - MapScreenUiState & MapScreenEvents (MVI architecture)
 * - RadarRenderer (Canvas radar with dual pulses & sweep animation)
 * - RealLeafletMapView (OSM Tiles + Clustering + Offline Cache)
 */
@Composable
fun MapScreen(
    viewModel: MainViewModel,
    onBackClick: () -> Unit = {},
    onOpenProviderDetails: (ProviderEntity) -> Unit = {},
    onOpenStoreDetails: (StoreEntity) -> Unit = {},
    onOpenPropertyDetails: (PropertyEntity) -> Unit = {},
    onRequestBooking: (Any) -> Unit = {},
    themeColors: VisualThemePalette = resolveThemePalette(viewModel.settings.collectAsState().value)
) {
    val state = rememberMapScreenState()

    MapScreenContent(
        viewModel = viewModel,
        state = state,
        onBackClick = onBackClick,
        onOpenProviderDetails = onOpenProviderDetails,
        onOpenStoreDetails = onOpenStoreDetails,
        onOpenPropertyDetails = onOpenPropertyDetails,
        onRequestBooking = onRequestBooking,
        themeColors = themeColors
    )
}

fun parseCoordinates(input: String): Pair<Double, Double>? {
    val normalized = input.trim()
        .replace('٠', '0').replace('١', '1').replace('٢', '2')
        .replace('٣', '3').replace('٤', '4').replace('٥', '5')
        .replace('٦', '6').replace('٧', '7').replace('٨', '8')
        .replace('٩', '9')
        .replace('،', ',')
        .replace('٫', '.')
    if (normalized.isBlank()) return null
    val parts = normalized.split(Regex("[,\\s]+")).filter { it.isNotBlank() }
    if (parts.size != 2) return null
    val lat = parts[0].toDoubleOrNull() ?: return null
    val lng = parts[1].toDoubleOrNull() ?: return null
    if (lat == 0.0 && lng == 0.0) return null
    if (lat !in -90.0..90.0 || lng !in -180.0..180.0) return null
    return lat to lng
}
