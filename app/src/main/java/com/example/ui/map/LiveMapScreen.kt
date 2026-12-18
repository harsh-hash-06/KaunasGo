package com.example.ui.map

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.maps.MapLibreMap
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import com.example.KaunasGoApplication
import com.example.R
import com.example.data.firestore.SavedPlace
import com.example.data.model.BudgetStats
import com.example.data.model.KaunasSeedData
import com.example.data.model.LatLon
import com.example.data.model.LiveVehicle
import com.example.data.model.MapFilterCategory
import com.example.data.model.MapLayerType
import com.example.data.model.PlaceLocation
import com.example.data.model.RoadAlertItem
import com.example.data.model.StopDeparture
import com.example.data.model.TransitStop
import com.example.data.model.VehicleMode
import com.example.ui.components.KaunasGoLogo
import com.example.ui.components.KaunasLiveMapView
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.BusBlue
import com.example.ui.theme.CharcoalText
import com.example.ui.theme.HairlineDivider
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.PrimaryPurple
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TrolleyGreen
import com.example.ui.theme.kaunasOutlinedTextFieldColors
import com.google.android.gms.location.LocationServices
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveMapScreen(
    layerType: MapLayerType,
    filterCategory: MapFilterCategory,
    searchQuery: String,
    seedData: KaunasSeedData?,
    vehicles: List<LiveVehicle>,
    alerts: List<RoadAlertItem>,
    savedPlaces: List<SavedPlace> = emptyList(),
    budgetStats: BudgetStats,
    isRefreshing: Boolean,
    showVehiclesLayer: Boolean,
    showStopsLayer: Boolean,
    showRoutesLayer: Boolean,
    showEismoLayer: Boolean,
    selectedStop: TransitStop?,
    selectedStopDepartures: List<StopDeparture>,
    selectedVehicle: LiveVehicle?,
    selectedAlert: RoadAlertItem?,
    selectedCustomPlace: PlaceLocation? = null,
    focusLatLon: LatLon?,
    initialMapError: Boolean = false,
    onFocusConsumed: () -> Unit,
    onLayerChange: (MapLayerType) -> Unit,
    onFilterCategoryChange: (MapFilterCategory) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleVehiclesLayer: (Boolean) -> Unit,
    onToggleStopsLayer: (Boolean) -> Unit,
    onToggleRoutesLayer: (Boolean) -> Unit,
    onToggleEismoLayer: (Boolean) -> Unit,
    onRefreshClick: () -> Unit,
    onStopClicked: (TransitStop) -> Unit,
    onVehicleClicked: (LiveVehicle) -> Unit,
    onAlertClicked: (RoadAlertItem) -> Unit,
    onCustomPlaceSelected: (PlaceLocation) -> Unit = {},
    onClearSelection: () -> Unit,
    onPlanFromLocation: (String, Double, Double, String?) -> Unit,
    onPlanToLocation: (String, Double, Double, String?) -> Unit,
    onSaveStopPlace: (TransitStop) -> Unit,
    onSaveCustomPlace: (PlaceLocation) -> Unit = {},
    onCenterLatLon: (Double, Double) -> Unit,
    languageCode: String = "en",
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showLayersSheet by remember { mutableStateOf(false) }
    var userLatLon by remember { mutableStateOf<LatLon?>(null) }
    var locationDeniedBanner by remember { mutableStateOf(false) }
    var isMapLoading by remember { mutableStateOf(false) }
    var hasMapError by remember(initialMapError) { mutableStateOf(initialMapError) }
    var retryCounter by remember { mutableIntStateOf(0) }
    var showSearchSuggestions by remember { mutableStateOf(false) }

    val matchingStops = remember(searchQuery, seedData) {
        if (searchQuery.isBlank() || seedData == null) {
            emptyList()
        } else {
            com.example.domain.BilingualPlaceCatalog.searchStops(
                stops = seedData.stops,
                query = searchQuery,
                limit = 8,
                deduplicatePhysicalLocations = true,
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun centerOnGps() {
        val fused = LocationServices.getFusedLocationProviderClient(context)
        fused.lastLocation.addOnSuccessListener { loc ->
            val lat = loc?.latitude ?: 54.8985
            val lon = loc?.longitude ?: 23.9036
            userLatLon = LatLon(lat, lon)
            onCenterLatLon(lat, lon)
        }.addOnFailureListener {
            onCenterLatLon(54.8985, 23.9036)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            locationDeniedBanner = false
            centerOnGps()
        } else {
            locationDeniedBanner = true
            onCenterLatLon(54.8985, 23.9036)
        }
    }

    val hasAnySelection = selectedStop != null ||
        selectedVehicle != null ||
        selectedAlert != null ||
        selectedCustomPlace != null

    val customLocDefaultTitle = stringResource(R.string.map_custom_location_title)
    var mapRef by remember { mutableStateOf<MapLibreMap?>(null) }

    Box(modifier = modifier.fillMaxSize()) {
        // Full-bleed MapLibre Native map
        KaunasLiveMapView(
            layerType = layerType,
            seedData = seedData,
            vehicles = vehicles,
            alerts = alerts,
            showVehicles = showVehiclesLayer,
            showStops = showStopsLayer,
            showRoutes = showRoutesLayer,
            showEismo = showEismoLayer,
            focusLatLon = focusLatLon,
            userLatLon = userLatLon,
            retryTrigger = retryCounter,
            onLoadingStateChanged = { loading -> isMapLoading = loading },
            onMapErrorChanged = { err -> if (!initialMapError || retryCounter > 0) hasMapError = err },
            onFocusConsumed = onFocusConsumed,
            onStopClicked = { stop ->
                showSearchSuggestions = false
                onStopClicked(stop)
            },
            onVehicleClicked = { v ->
                showSearchSuggestions = false
                onVehicleClicked(v)
            },
            onAlertClicked = { a ->
                showSearchSuggestions = false
                onAlertClicked(a)
            },
            onMapLocationTapped = { lat, lon ->
                showSearchSuggestions = false
                onCustomPlaceSelected(
                    PlaceLocation(
                        name = customLocDefaultTitle,
                        subtitle = "%.4f, %.4f".format(lat, lon),
                        latitude = lat,
                        longitude = lon,
                    ),
                )
            },
            onMapReady = { mapRef = it },
            modifier = Modifier.fillMaxSize(),
        )

        // Centered Loading Pill while style/tiles initialize
        if (isMapLoading && !hasMapError) {
            Surface(
                color = SurfaceWhite.copy(alpha = 0.94f),
                shape = RoundedCornerShape(999.dp),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .zIndex(2f)
                    .testTag("map_loading_indicator"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                ) {
                    CircularProgressIndicator(
                        color = PrimaryPurple,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.map_loading),
                        style = MaterialTheme.typography.labelLarge,
                        color = CharcoalText,
                    )
                }
            }
        }

        // Map Load Error & Retry Card
        if (hasMapError) {
            Surface(
                color = SurfaceWhite,
                shape = RoundedCornerShape(22.dp),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .zIndex(2f)
                    .padding(horizontal = 24.dp)
                    .testTag("map_error_card"),
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    KaunasGoLogo(size = 46.dp, withPurpleBadge = true)
                    Text(
                        text = stringResource(R.string.map_error_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = CharcoalText,
                    )
                    Text(
                        text = stringResource(R.string.map_error_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedSlate,
                    )
                    Button(
                        onClick = {
                            KaunasGoApplication.ensureMapLibreInitialized(context)
                            hasMapError = false
                            retryCounter++
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryPurple),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("map_retry_button"),
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.map_retry), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        // Top floating Search + Stop/Place Suggestions + Filter Chips + Banners
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                shadowElevation = 6.dp,
                color = SurfaceWhite,
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { q ->
                        onSearchQueryChange(q)
                        showSearchSuggestions = q.isNotBlank()
                    },
                    placeholder = { Text(stringResource(R.string.map_search_hint)) },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = CharcoalText),
                    colors = kaunasOutlinedTextFieldColors(),
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = PrimaryPurple) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    onSearchQueryChange("")
                                    showSearchSuggestions = false
                                },
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.search_clear_cd))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("map_search_input"),
                )
            }

            // Place/Stop Search Results Dropdown
            if (showSearchSuggestions && matchingStops.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    shadowElevation = 8.dp,
                    color = SurfaceWhite,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                        .testTag("map_search_results"),
                ) {
                    LazyColumn {
                        items(matchingStops, key = { it.stopId }) { stop ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showSearchSuggestions = false
                                        onStopClicked(stop)
                                        onCenterLatLon(stop.latitude, stop.longitude)
                                    }
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                                    .testTag("map_search_stop_${stop.stopId}"),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Place,
                                    contentDescription = null,
                                    tint = PrimaryPurple,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    val secondary = stop.secondaryName(languageCode)
                                    val coords = stringResource(R.string.map_place_coordinates, stop.latitude, stop.longitude)
                                    Text(
                                        text = stop.displayName(languageCode),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = CharcoalText,
                                    )
                                    Text(
                                        text = if (!secondary.isNullOrBlank()) "$secondary • $coords" else coords,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedSlate,
                                    )
                                }
                            }
                            HorizontalDivider(color = HairlineDivider)
                        }
                    }
                }
            }

            // Filter Chips Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val chips = listOf(
                    MapFilterCategory.ALL to R.string.map_filter_all,
                    MapFilterCategory.BUS to R.string.map_filter_bus,
                    MapFilterCategory.TROLLEYBUS to R.string.map_filter_trolley,
                    MapFilterCategory.WEATHER to R.string.map_filter_weather,
                    MapFilterCategory.RESTRICTIONS to R.string.map_filter_restrictions,
                )
                chips.forEach { (cat, labelRes) ->
                    val selected = filterCategory == cat
                    FilterChip(
                        selected = selected,
                        onClick = { onFilterCategoryChange(cat) },
                        label = { Text(stringResource(labelRes)) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = SurfaceWhite,
                            selectedContainerColor = PrimaryPurple,
                            selectedLabelColor = SurfaceWhite,
                            labelColor = CharcoalText,
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("map_filter_${cat.name.lowercase()}"),
                    )
                }
            }

            // Status / Budget / Stale Data banners
            if (budgetStats.isBudgetGuarded) {
                StatusBanner(
                    text = stringResource(R.string.map_quota_banner),
                    bgColor = AmberWarn.copy(alpha = 0.94f),
                )
            } else if (budgetStats.isStale) {
                StatusBanner(
                    text = stringResource(R.string.map_stale_banner, budgetStats.staleAgeSec.toInt()),
                    bgColor = AmberWarn.copy(alpha = 0.94f),
                )
            }
            if (locationDeniedBanner) {
                StatusBanner(
                    text = stringResource(R.string.map_location_denied),
                    bgColor = CharcoalText.copy(alpha = 0.90f),
                    tag = "map_location_denied_banner",
                )
            }
        }

        // Right Floating Controls (Zoom Group, My Location, Layers, Refresh)
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.End,
        ) {
            // Compact Zoom Control Group (+ and -)
            Surface(
                color = SurfaceWhite,
                shape = RoundedCornerShape(12.dp),
                shadowElevation = 4.dp,
                modifier = Modifier.width(46.dp),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    IconButton(
                        onClick = {
                            mapRef?.let { map ->
                                val targetZoom = (map.cameraPosition.zoom + 1.0).coerceIn(0.0, 22.0)
                                map.animateCamera(CameraUpdateFactory.zoomTo(targetZoom), 300)
                            }
                        },
                        modifier = Modifier
                            .size(46.dp)
                            .testTag("map_zoom_in_button"),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Zoom In", tint = PrimaryPurple)
                    }
                    HorizontalDivider(
                        modifier = Modifier.width(32.dp),
                        thickness = 0.5.dp,
                        color = MutedSlate.copy(alpha = 0.3f),
                    )
                    IconButton(
                        onClick = {
                            mapRef?.let { map ->
                                val targetZoom = (map.cameraPosition.zoom - 1.0).coerceIn(0.0, 22.0)
                                map.animateCamera(CameraUpdateFactory.zoomTo(targetZoom), 300)
                            }
                        },
                        modifier = Modifier
                            .size(46.dp)
                            .testTag("map_zoom_out_button"),
                    ) {
                        Icon(Icons.Filled.Remove, contentDescription = "Zoom Out", tint = PrimaryPurple)
                    }
                }
            }

            SmallFloatingActionButton(
                onClick = {
                    val hasFine = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.ACCESS_FINE_LOCATION,
                    ) == PackageManager.PERMISSION_GRANTED
                    val hasCoarse = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasFine || hasCoarse) {
                        locationDeniedBanner = false
                        centerOnGps()
                    } else {
                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION,
                            ),
                        )
                    }
                },
                containerColor = SurfaceWhite,
                contentColor = PrimaryPurple,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("map_my_location_fab"),
            ) {
                Icon(Icons.Filled.MyLocation, contentDescription = stringResource(R.string.map_my_location_cd))
            }

            SmallFloatingActionButton(
                onClick = { showLayersSheet = true },
                containerColor = SurfaceWhite,
                contentColor = PrimaryPurple,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("map_layers_fab"),
            ) {
                Icon(Icons.Filled.Layers, contentDescription = stringResource(R.string.map_layers_cd))
            }

            FloatingActionButton(
                onClick = onRefreshClick,
                containerColor = PrimaryPurple,
                contentColor = SurfaceWhite,
                shape = CircleShape,
                modifier = Modifier
                    .size(50.dp)
                    .testTag("map_refresh_fab"),
            ) {
                if (isRefreshing) {
                    CircularProgressIndicator(
                        color = SurfaceWhite,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp),
                    )
                } else {
                    Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.map_refresh_cd))
                }
            }
        }

        // Bottom Attribution & Live Count Pill (hidden while details sheet is open so nothing overlaps)
        if (!hasAnySelection) {
            val attributionRes = when (layerType) {
                MapLayerType.NORMAL -> R.string.map_attribution
                MapLayerType.SATELLITE -> R.string.map_attribution_satellite
                MapLayerType.TERRAIN -> R.string.map_attribution_terrain
            }
            Surface(
                color = SurfaceWhite.copy(alpha = 0.90f),
                shape = RoundedCornerShape(14.dp),
                shadowElevation = 3.dp,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp),
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                    Text(
                        text = stringResource(R.string.map_live_vehicles_count, vehicles.size),
                        style = MaterialTheme.typography.labelMedium,
                        color = PrimaryPurple,
                    )
                    Text(
                        text = stringResource(attributionRes),
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSlate,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // Selected Stop / Custom Place / Vehicle / Alert Detail Card
        if (hasAnySelection) {
            Surface(
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                shadowElevation = 12.dp,
                color = SurfaceWhite,
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .testTag("map_selection_sheet"),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        when {
                            selectedStop != null -> {
                                val secondary = selectedStop.secondaryName(languageCode)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = selectedStop.displayName(languageCode),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = CharcoalText,
                                    )
                                    if (!secondary.isNullOrBlank()) {
                                        Text(
                                            text = secondary,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MutedSlate,
                                        )
                                    }
                                }
                            }
                            selectedCustomPlace != null -> {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = selectedCustomPlace.name,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = CharcoalText,
                                    )
                                    Text(
                                        text = selectedCustomPlace.subtitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MutedSlate,
                                    )
                                }
                            }
                            selectedVehicle != null -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    val badgeColor = if (selectedVehicle.mode == VehicleMode.TROLLEYBUS) TrolleyGreen else BusBlue
                                    Surface(color = badgeColor, shape = RoundedCornerShape(10.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        ) {
                                            Icon(
                                                imageVector = if (selectedVehicle.mode == VehicleMode.TROLLEYBUS) Icons.Filled.ElectricBolt else Icons.Filled.DirectionsBus,
                                                contentDescription = null,
                                                tint = SurfaceWhite,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(selectedVehicle.routeShortName, style = MaterialTheme.typography.labelLarge, color = SurfaceWhite)
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = selectedVehicle.routeLongName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = CharcoalText,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            selectedAlert != null -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Filled.Warning, contentDescription = null, tint = AmberWarn)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = selectedAlert.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = CharcoalText,
                                        maxLines = 2,
                                    )
                                }
                            }
                        }

                        IconButton(onClick = onClearSelection) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.search_clear_cd))
                        }
                    }

                    if (selectedStop != null) {
                        val isStopSaved = remember(selectedStop, savedPlaces) {
                            savedPlaces.any {
                                com.example.domain.BilingualPlaceCatalog.matchesSamePlace(
                                    aLat = it.latitude,
                                    aLon = it.longitude,
                                    aNameLt = it.nameLt.ifBlank { it.name },
                                    aNameEn = it.nameEn,
                                    bLat = selectedStop.latitude,
                                    bLon = selectedStop.longitude,
                                    bNameLt = selectedStop.name,
                                    bNameEn = selectedStop.nameEn,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.map_upcoming_departures),
                            style = MaterialTheme.typography.labelMedium,
                            color = MutedSlate,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        if (selectedStopDepartures.isEmpty()) {
                            Text(
                                text = stringResource(R.string.map_no_departures),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedSlate,
                            )
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                selectedStopDepartures.forEach { dep ->
                                    val c = if (dep.mode == VehicleMode.TROLLEYBUS) TrolleyGreen else BusBlue
                                    Surface(
                                        color = c.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(12.dp),
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                            Text(dep.routeShortName, style = MaterialTheme.typography.labelLarge, color = c)
                                            Text("${dep.minutesUntil} min", style = MaterialTheme.typography.bodyMedium, color = CharcoalText)
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = { onSaveStopPlace(selectedStop) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("map_save_stop_button"),
                        ) {
                            Icon(
                                imageVector = if (isStopSaved) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = null,
                                tint = if (isStopSaved) AlertCoral else PrimaryPurple,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(
                                    if (isStopSaved) R.string.map_saved_in_favourites else R.string.map_add_to_favourites,
                                ),
                                color = PrimaryPurple,
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    onPlanFromLocation(selectedStop.name, selectedStop.latitude, selectedStop.longitude, selectedStop.stopId)
                                },
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) {
                                Text(stringResource(R.string.map_plan_from_here), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Button(
                                onClick = {
                                    onPlanToLocation(selectedStop.name, selectedStop.latitude, selectedStop.longitude, selectedStop.stopId)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryPurple),
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) {
                                Text(stringResource(R.string.map_plan_to_here), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    } else if (selectedCustomPlace != null) {
                        val isCustomSaved = remember(selectedCustomPlace, savedPlaces) {
                            savedPlaces.any {
                                abs(it.latitude - selectedCustomPlace.latitude) < 0.0004 &&
                                    abs(it.longitude - selectedCustomPlace.longitude) < 0.0004
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = { onSaveCustomPlace(selectedCustomPlace) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("map_save_custom_place_button"),
                        ) {
                            Icon(
                                imageVector = if (isCustomSaved) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = null,
                                tint = if (isCustomSaved) AlertCoral else PrimaryPurple,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(
                                    if (isCustomSaved) R.string.map_saved_in_favourites else R.string.map_add_to_favourites,
                                ),
                                color = PrimaryPurple,
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    onPlanFromLocation(
                                        selectedCustomPlace.name,
                                        selectedCustomPlace.latitude,
                                        selectedCustomPlace.longitude,
                                        selectedCustomPlace.stopId,
                                    )
                                },
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) {
                                Text(stringResource(R.string.map_plan_from_here), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Button(
                                onClick = {
                                    onPlanToLocation(
                                        selectedCustomPlace.name,
                                        selectedCustomPlace.latitude,
                                        selectedCustomPlace.longitude,
                                        selectedCustomPlace.stopId,
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryPurple),
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) {
                                Text(stringResource(R.string.map_plan_to_here), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    } else if (selectedVehicle != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${selectedVehicle.licensePlate} • ${"%.0f".format(selectedVehicle.speedKmh)} km/h",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedSlate,
                        )
                    } else if (selectedAlert != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = selectedAlert.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedSlate,
                        )
                    }
                }
            }
        }
    }

    // Layers & Overlays ModalBottomSheet
    if (showLayersSheet) {
        ModalBottomSheet(
            onDismissRequest = { showLayersSheet = false },
            containerColor = SurfaceWhite,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.map_layers_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = CharcoalText,
                )

                val layerOptions = listOf(
                    MapLayerType.NORMAL to R.string.map_base_normal,
                    MapLayerType.SATELLITE to R.string.map_base_satellite,
                    MapLayerType.TERRAIN to R.string.map_base_terrain,
                )
                layerOptions.forEach { (type, labelRes) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clickable { onLayerChange(type) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = layerType == type, onClick = { onLayerChange(type) })
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(labelRes), style = MaterialTheme.typography.bodyLarge, color = CharcoalText)
                    }
                }

                HorizontalDivider(color = HairlineDivider)

                OverlaySwitchRow(
                    label = stringResource(R.string.map_overlay_vehicles, vehicles.size),
                    checked = showVehiclesLayer,
                    onCheckedChange = onToggleVehiclesLayer,
                )
                OverlaySwitchRow(
                    label = stringResource(R.string.map_overlay_stops, seedData?.stops?.size ?: 0),
                    checked = showStopsLayer,
                    onCheckedChange = onToggleStopsLayer,
                )
                OverlaySwitchRow(
                    label = stringResource(R.string.map_overlay_routes),
                    checked = showRoutesLayer,
                    onCheckedChange = onToggleRoutesLayer,
                )
                OverlaySwitchRow(
                    label = stringResource(R.string.map_overlay_eismo, alerts.size),
                    checked = showEismoLayer,
                    onCheckedChange = onToggleEismoLayer,
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun StatusBanner(
    text: String,
    bgColor: androidx.compose.ui.graphics.Color,
    tag: String? = null,
) {
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .then(if (tag != null) Modifier.testTag(tag) else Modifier),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = SurfaceWhite,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun OverlaySwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clickable { onCheckedChange(!checked) },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = CharcoalText)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
