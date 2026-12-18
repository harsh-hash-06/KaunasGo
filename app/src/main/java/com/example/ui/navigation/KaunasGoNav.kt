package com.example.ui.navigation

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.R
import com.example.data.model.PlaceLocation
import com.example.ui.MainViewModel
import com.example.ui.alerts.AlertsScreen
import com.example.ui.details.JourneyDetailsScreen
import com.example.ui.favourites.FavouritesScreen
import com.example.ui.map.LiveMapScreen
import com.example.ui.profile.ProfileScreen
import com.example.ui.results.JourneyResultsScreen
import com.example.ui.search.JourneySearchScreen
import com.example.ui.search.LocationPickerScreen
import com.example.ui.theme.LavenderCanvas
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.PrimaryPurple
import com.example.ui.theme.SurfaceWhite
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable object RouteSearch
@Serializable data class RouteLocationPicker(val pickingOrigin: Boolean)
@Serializable object RouteResults
@Serializable object RouteDetails
@Serializable object RouteMap
@Serializable object RouteFavourites
@Serializable object RouteAlerts
@Serializable object RouteProfile

private data class TopLevelTab(
    val route: Any,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

@Composable
fun KaunasGoApp(
    viewModel: MainViewModel,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val savedToastMsg = stringResource(R.string.results_saved_toast)
    val placeAddedToastMsg = stringResource(R.string.fav_place_added_toast)
    val placeRemovedToastMsg = stringResource(R.string.fav_place_removed_toast)
    val gpsLabel = stringResource(R.string.search_my_location)

    // Foreground-only 60s lifecycle-aware live feed polling (stops immediately in background or sign-out)
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                viewModel.refreshLiveFeeds(force = false)
                delay(60_000L)
            }
        }
    }

    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val savedPlaces by viewModel.savedPlaces.collectAsStateWithLifecycle()
    val favouriteRoutes by viewModel.favouriteRoutes.collectAsStateWithLifecycle()
    val recentSearches by viewModel.recentSearches.collectAsStateWithLifecycle()
    val seedData by viewModel.seedData.collectAsStateWithLifecycle()
    val filteredVehicles by viewModel.filteredVehicles.collectAsStateWithLifecycle()
    val filteredAlerts by viewModel.filteredAlerts.collectAsStateWithLifecycle()
    val allAlerts by viewModel.roadAlerts.collectAsStateWithLifecycle()
    val budgetStats by viewModel.budgetStats.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshingLive.collectAsStateWithLifecycle()

    val origin by viewModel.origin.collectAsStateWithLifecycle()
    val destination by viewModel.destination.collectAsStateWithLifecycle()
    val timeMode by viewModel.timeMode.collectAsStateWithLifecycle()
    val offsetMinutes by viewModel.offsetMinutes.collectAsStateWithLifecycle()
    val plannedJourneys by viewModel.plannedJourneys.collectAsStateWithLifecycle()
    val selectedJourney by viewModel.selectedJourney.collectAsStateWithLifecycle()

    val pickerQuery by viewModel.pickerQuery.collectAsStateWithLifecycle()
    val pickerStops by viewModel.pickerStops.collectAsStateWithLifecycle()

    val mapLayer by viewModel.mapLayer.collectAsStateWithLifecycle()
    val mapFilter by viewModel.mapFilterCategory.collectAsStateWithLifecycle()
    val mapSearch by viewModel.mapSearchQuery.collectAsStateWithLifecycle()
    val showVehicles by viewModel.showVehiclesLayer.collectAsStateWithLifecycle()
    val showStops by viewModel.showStopsLayer.collectAsStateWithLifecycle()
    val showRoutes by viewModel.showRoutesLayer.collectAsStateWithLifecycle()
    val showEismo by viewModel.showEismoLayer.collectAsStateWithLifecycle()
    val selectedStop by viewModel.selectedStop.collectAsStateWithLifecycle()
    val selectedStopDepartures by viewModel.selectedStopDepartures.collectAsStateWithLifecycle()
    val selectedVehicle by viewModel.selectedVehicle.collectAsStateWithLifecycle()
    val selectedAlert by viewModel.selectedAlert.collectAsStateWithLifecycle()
    val selectedMapPlace by viewModel.selectedMapPlace.collectAsStateWithLifecycle()
    val focusLatLon by viewModel.mapFocusLatLon.collectAsStateWithLifecycle()

    val tabs = remember {
        listOf(
            TopLevelTab(RouteSearch, R.string.nav_plan, Icons.Filled.DirectionsBus, Icons.Outlined.DirectionsBus, "nav_plan"),
            TopLevelTab(RouteMap, R.string.nav_map, Icons.Filled.Map, Icons.Outlined.Map, "nav_map"),
            TopLevelTab(RouteFavourites, R.string.nav_favourites, Icons.Filled.Bookmark, Icons.Outlined.BookmarkBorder, "nav_favourites"),
            TopLevelTab(RouteAlerts, R.string.nav_alerts, Icons.Filled.Notifications, Icons.Outlined.Notifications, "nav_alerts"),
            TopLevelTab(RouteProfile, R.string.nav_profile, Icons.Filled.Person, Icons.Outlined.Person, "nav_profile"),
        )
    }

    val showTopLevelChrome = currentDest?.let { d ->
        d.hasRoute<RouteSearch>() ||
            d.hasRoute<RouteMap>() ||
            d.hasRoute<RouteFavourites>() ||
            d.hasRoute<RouteAlerts>() ||
            d.hasRoute<RouteProfile>()
    } ?: true

    fun navigateTopTab(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = LavenderCanvas,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (showTopLevelChrome && !useNavRail) {
                    NavigationBar(
                        containerColor = SurfaceWhite,
                        windowInsets = WindowInsets.navigationBars,
                    ) {
                        tabs.forEach { tab ->
                            val selected = currentDest?.hasRoute(tab.route::class) == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = PrimaryPurple,
                                    selectedTextColor = PrimaryPurple,
                                    indicatorColor = LavenderCanvas,
                                    unselectedIconColor = MutedSlate,
                                    unselectedTextColor = MutedSlate,
                                ),
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (showTopLevelChrome && useNavRail) {
                    NavigationRail(containerColor = SurfaceWhite) {
                        tabs.forEach { tab ->
                            val selected = currentDest?.hasRoute(tab.route::class) == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes), maxLines = 1) },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = RouteSearch,
                    modifier = Modifier.weight(1f).fillMaxSize(),
                ) {
                    composable<RouteSearch> {
                        JourneySearchScreen(
                            origin = origin,
                            destination = destination,
                            timeMode = timeMode,
                            offsetMinutes = offsetMinutes,
                            savedPlaces = savedPlaces,
                            onOpenMap = { navigateTopTab(RouteMap) },
                            onPickOrigin = {
                                viewModel.updatePickerQuery("")
                                navController.navigate(RouteLocationPicker(pickingOrigin = true))
                            },
                            onPickDestination = {
                                viewModel.updatePickerQuery("")
                                navController.navigate(RouteLocationPicker(pickingOrigin = false))
                            },
                            onClearDestination = viewModel::clearDestination,
                            onSwapLocations = viewModel::swapOriginAndDestination,
                            onSelectSavedPlace = { place ->
                                viewModel.setDestination(
                                    PlaceLocation(
                                        name = place.nameLt.ifBlank { place.name },
                                        subtitle = place.address,
                                        latitude = place.latitude,
                                        longitude = place.longitude,
                                        nameEn = place.nameEn.ifBlank { null },
                                    ),
                                )
                            },
                            onSelectTimeMode = viewModel::setTimeMode,
                            onSelectOffsetMinutes = viewModel::setOffsetMinutes,
                            onPlanJourney = {
                                viewModel.planCurrentJourney()
                                navController.navigate(RouteResults)
                            },
                            onOpenFavourites = { navigateTopTab(RouteFavourites) },
                            languageCode = prefs.languageCode,
                        )
                    }

                    composable<RouteLocationPicker> { entry ->
                        val args = entry.toRoute<RouteLocationPicker>()
                        LocationPickerScreen(
                            query = pickerQuery,
                            stops = pickerStops,
                            recentSearches = recentSearches,
                            savedPlaces = savedPlaces,
                            onQueryChange = viewModel::updatePickerQuery,
                            onSelectStop = { stop ->
                                val loc = PlaceLocation(
                                    name = stop.name,
                                    subtitle = "Kaunas",
                                    latitude = stop.latitude,
                                    longitude = stop.longitude,
                                    stopId = stop.stopId,
                                    nameEn = stop.nameEn,
                                )
                                if (args.pickingOrigin) viewModel.setOrigin(loc) else viewModel.setDestination(loc)
                                navController.popBackStack()
                            },
                            onSelectRecent = { recent ->
                                if (args.pickingOrigin) viewModel.setOrigin(recent) else viewModel.setDestination(recent)
                                navController.popBackStack()
                            },
                            onToggleFavouriteStop = { stop ->
                                viewModel.toggleSavedPlace(
                                    placeType = "FAVOURITE",
                                    name = stop.name,
                                    address = "Kaunas",
                                    lat = stop.latitude,
                                    lon = stop.longitude,
                                    nameLt = stop.name,
                                    nameEn = stop.nameEn.orEmpty(),
                                ) { added ->
                                    scope.launch {
                                        snackbarHostState.showSnackbar(
                                            if (added) placeAddedToastMsg else placeRemovedToastMsg,
                                        )
                                    }
                                }
                            },
                            onUseGpsLocation = { lat, lon ->
                                if (args.pickingOrigin) {
                                    viewModel.applyGpsOrigin(lat, lon, gpsLabel)
                                } else {
                                    viewModel.setDestination(PlaceLocation(gpsLabel, "%.4f, %.4f".format(lat, lon), lat, lon))
                                }
                                navController.popBackStack()
                            },
                            onBack = { navController.popBackStack() },
                            languageCode = prefs.languageCode,
                        )
                    }

                    composable<RouteResults> {
                        val savedSummaries = remember(favouriteRoutes) {
                            favouriteRoutes.map { it.routeSummary }.toSet()
                        }
                        JourneyResultsScreen(
                            origin = origin,
                            destination = destination,
                            journeysState = plannedJourneys,
                            savedSummaries = savedSummaries,
                            onBack = { navController.popBackStack() },
                            onEditRoute = { navController.popBackStack() },
                            onSelectOption = { option ->
                                viewModel.selectJourney(option)
                                navController.navigate(RouteDetails)
                            },
                            onSaveOption = { option ->
                                viewModel.saveJourneyAsFavourite(option) { ok ->
                                    if (ok) {
                                        scope.launch { snackbarHostState.showSnackbar(savedToastMsg) }
                                    }
                                }
                            },
                            onRetry = viewModel::planCurrentJourney,
                            languageCode = prefs.languageCode,
                        )
                    }

                    composable<RouteDetails> {
                        val savedSummaries = remember(favouriteRoutes) {
                            favouriteRoutes.map { it.routeSummary }.toSet()
                        }
                        JourneyDetailsScreen(
                            origin = origin,
                            destination = destination,
                            option = selectedJourney,
                            isSaved = selectedJourney?.routeSummary in savedSummaries,
                            onBack = { navController.popBackStack() },
                            onEditRoute = {
                                navController.popBackStack(RouteSearch, inclusive = false)
                            },
                            onSaveJourney = {
                                selectedJourney?.let { opt ->
                                    viewModel.saveJourneyAsFavourite(opt) { ok ->
                                        if (ok) {
                                            scope.launch { snackbarHostState.showSnackbar(savedToastMsg) }
                                        }
                                    }
                                }
                            },
                            languageCode = prefs.languageCode,
                        )
                    }

                    composable<RouteMap> {
                        LiveMapScreen(
                            layerType = mapLayer,
                            filterCategory = mapFilter,
                            searchQuery = mapSearch,
                            seedData = seedData,
                            vehicles = filteredVehicles,
                            alerts = filteredAlerts,
                            savedPlaces = savedPlaces,
                            budgetStats = budgetStats,
                            isRefreshing = isRefreshing,
                            showVehiclesLayer = showVehicles,
                            showStopsLayer = showStops,
                            showRoutesLayer = showRoutes,
                            showEismoLayer = showEismo,
                            selectedStop = selectedStop,
                            selectedStopDepartures = selectedStopDepartures,
                            selectedVehicle = selectedVehicle,
                            selectedAlert = selectedAlert,
                            selectedCustomPlace = selectedMapPlace,
                            focusLatLon = focusLatLon,
                            onFocusConsumed = viewModel::clearMapFocus,
                            onLayerChange = viewModel::setMapLayer,
                            onFilterCategoryChange = viewModel::setMapFilterCategory,
                            onSearchQueryChange = viewModel::setMapSearchQuery,
                            onToggleVehiclesLayer = viewModel::toggleVehiclesLayer,
                            onToggleStopsLayer = viewModel::toggleStopsLayer,
                            onToggleRoutesLayer = viewModel::toggleRoutesLayer,
                            onToggleEismoLayer = viewModel::toggleEismoLayer,
                            onRefreshClick = { viewModel.refreshLiveFeeds(force = true) },
                            onStopClicked = viewModel::selectStop,
                            onVehicleClicked = viewModel::selectVehicle,
                            onAlertClicked = viewModel::selectAlert,
                            onCustomPlaceSelected = viewModel::selectMapPlace,
                            onClearSelection = viewModel::clearMapSelection,
                            onPlanFromLocation = { name, lat, lon, stopId ->
                                val enrichedLoc = com.example.domain.BilingualPlaceCatalog.enrichPlaceLocation(
                                    PlaceLocation(name, "Kaunas", lat, lon, stopId),
                                )
                                viewModel.setOrigin(enrichedLoc)
                                viewModel.clearMapSelection()
                                navigateTopTab(RouteSearch)
                            },
                            onPlanToLocation = { name, lat, lon, stopId ->
                                val enrichedLoc = com.example.domain.BilingualPlaceCatalog.enrichPlaceLocation(
                                    PlaceLocation(name, "Kaunas", lat, lon, stopId),
                                )
                                viewModel.setDestination(enrichedLoc)
                                viewModel.clearMapSelection()
                                viewModel.planCurrentJourney()
                                navController.navigate(RouteResults)
                            },
                            onSaveStopPlace = { stop ->
                                viewModel.toggleSavedPlace(
                                    placeType = "FAVOURITE",
                                    name = stop.name,
                                    address = "Kaunas",
                                    lat = stop.latitude,
                                    lon = stop.longitude,
                                    nameLt = stop.name,
                                    nameEn = stop.nameEn.orEmpty(),
                                ) { added ->
                                    scope.launch {
                                        snackbarHostState.showSnackbar(
                                            if (added) placeAddedToastMsg else placeRemovedToastMsg,
                                        )
                                    }
                                }
                            },
                            onSaveCustomPlace = { place ->
                                viewModel.toggleSavedPlace(
                                    placeType = "FAVOURITE",
                                    name = place.name,
                                    address = place.subtitle,
                                    lat = place.latitude,
                                    lon = place.longitude,
                                    nameLt = place.name,
                                    nameEn = place.nameEn.orEmpty(),
                                ) { added ->
                                    scope.launch {
                                        snackbarHostState.showSnackbar(
                                            if (added) placeAddedToastMsg else placeRemovedToastMsg,
                                        )
                                    }
                                }
                            },
                            onCenterLatLon = viewModel::focusMapAt,
                            languageCode = prefs.languageCode,
                        )
                    }

                    composable<RouteFavourites> {
                        FavouritesScreen(
                            savedPlaces = savedPlaces,
                            favouriteRoutes = favouriteRoutes,
                            availableStops = seedData?.stops.orEmpty(),
                            onSavePlace = { type, name, addr, lat, lon, nameLt, nameEn ->
                                viewModel.savePlace(type, name, addr, lat, lon, nameLt, nameEn) { ok ->
                                    if (ok) {
                                        scope.launch { snackbarHostState.showSnackbar(placeAddedToastMsg) }
                                    }
                                }
                            },
                            onDeletePlace = { placeId ->
                                viewModel.deleteSavedPlace(placeId)
                                scope.launch { snackbarHostState.showSnackbar(placeRemovedToastMsg) }
                            },
                            onSelectPlaceForRouting = { place ->
                                viewModel.setDestination(
                                    PlaceLocation(
                                        name = place.nameLt.ifBlank { place.name },
                                        subtitle = place.address,
                                        latitude = place.latitude,
                                        longitude = place.longitude,
                                        nameEn = place.nameEn.ifBlank { null },
                                    ),
                                )
                                navigateTopTab(RouteSearch)
                            },
                            onLaunchFavouriteRoute = { fav ->
                                viewModel.launchFavouriteRoute(fav)
                                navController.navigate(RouteResults)
                            },
                            onDeleteFavouriteRoute = viewModel::deleteFavouriteRoute,
                            onFindPlace = { navigateTopTab(RouteMap) },
                            languageCode = prefs.languageCode,
                        )
                    }

                    composable<RouteAlerts> {
                        AlertsScreen(
                            alerts = allAlerts,
                            onViewOnMap = { item ->
                                viewModel.selectAlert(item)
                                navigateTopTab(RouteMap)
                            },
                        )
                    }

                    composable<RouteProfile> {
                        ProfileScreen(
                            displayName = viewModel.userDisplayName,
                            email = viewModel.userEmail,
                            languageCode = prefs.languageCode,
                            defaultMapLayer = mapLayer,
                            budgetStats = budgetStats,
                            onLanguageChange = viewModel::setLanguage,
                            onMapLayerChange = viewModel::setMapLayer,
                            onSignOut = { viewModel.signOut(context) },
                        )
                    }
                }
            }
        }
    }
}
