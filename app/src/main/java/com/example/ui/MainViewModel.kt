package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.auth.AuthRepository
import com.example.data.firestore.FavouriteRoute
import com.example.data.firestore.FavouritesRepository
import com.example.data.firestore.SavedPlace
import com.example.data.firestore.UserProfile
import com.example.data.local.UserPreferencesStore
import com.example.data.local.UserPrefsSnapshot
import com.example.data.model.BudgetStats
import com.example.data.model.JourneyOption
import com.example.data.model.JourneyTimeMode
import com.example.data.model.KaunasSeedData
import com.example.data.model.LatLon
import com.example.data.model.LiveVehicle
import com.example.data.model.MapFilterCategory
import com.example.data.model.MapLayerType
import com.example.data.model.PlaceLocation
import com.example.data.model.RoadAlertItem
import com.example.data.model.RoadAlertType
import com.example.data.model.StopDeparture
import com.example.data.model.TransitStop
import com.example.data.model.UiState
import com.example.data.model.VehicleMode
import com.example.data.remote.TransitRepository
import com.example.domain.KaunasJourneyPlanner
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.abs

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val userId: String,
    private val authRepository: AuthRepository,
    private val transitRepository: TransitRepository,
    private val journeyPlanner: KaunasJourneyPlanner,
    private val favouritesRepository: FavouritesRepository,
    private val prefsStore: UserPreferencesStore,
) : ViewModel() {

    val userEmail: String
        get() = authRepository.firebaseAuth.currentUser?.email.orEmpty()

    val userDisplayName: String
        get() = authRepository.firebaseAuth.currentUser?.displayName
            ?.takeIf { it.isNotBlank() }
            ?: userEmail.substringBefore('@').ifBlank { "Kaunas Rider" }

    val prefs: StateFlow<UserPrefsSnapshot> = prefsStore.prefsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPrefsSnapshot())

    val savedPlaces: StateFlow<List<SavedPlace>> = favouritesRepository.observeSavedPlaces(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val favouriteRoutes: StateFlow<List<FavouriteRoute>> = favouritesRepository.observeFavouriteRoutes(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val userProfile: StateFlow<UserProfile?> = favouritesRepository.observeUserProfile(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val recentSearches: StateFlow<List<PlaceLocation>> = transitRepository.observeRecentSearches()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val liveVehicles: StateFlow<List<LiveVehicle>> = transitRepository.liveVehicles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val roadAlerts: StateFlow<List<RoadAlertItem>> = transitRepository.roadAlerts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val budgetStats: StateFlow<BudgetStats> = transitRepository.budgetStats
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BudgetStats())

    private val _seedData = MutableStateFlow<KaunasSeedData?>(null)
    val seedData: StateFlow<KaunasSeedData?> = _seedData.asStateFlow()

    // Journey Search & Results State
    private val _origin = MutableStateFlow(DEFAULT_KAUNAS_ORIGIN)
    val origin: StateFlow<PlaceLocation> = _origin.asStateFlow()

    private val _destination = MutableStateFlow<PlaceLocation?>(DEFAULT_KAUNAS_DESTINATION)
    val destination: StateFlow<PlaceLocation?> = _destination.asStateFlow()

    private val _timeMode = MutableStateFlow(JourneyTimeMode.DEPARTURE)
    val timeMode: StateFlow<JourneyTimeMode> = _timeMode.asStateFlow()

    private val _offsetMinutes = MutableStateFlow(0)
    val offsetMinutes: StateFlow<Int> = _offsetMinutes.asStateFlow()

    private val _plannedJourneys = MutableStateFlow<UiState<List<JourneyOption>>>(UiState.Success(emptyList()))
    val plannedJourneys: StateFlow<UiState<List<JourneyOption>>> = _plannedJourneys.asStateFlow()

    private val _selectedJourney = MutableStateFlow<JourneyOption?>(null)
    val selectedJourney: StateFlow<JourneyOption?> = _selectedJourney.asStateFlow()

    // Location Picker
    private val _pickerQuery = MutableStateFlow("")
    val pickerQuery: StateFlow<String> = _pickerQuery.asStateFlow()

    val pickerStops: StateFlow<List<TransitStop>> = _pickerQuery
        .flatMapLatest { query -> transitRepository.searchStops(query) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // Map & Layer State
    private val _mapLayer = MutableStateFlow(MapLayerType.NORMAL)
    val mapLayer: StateFlow<MapLayerType> = _mapLayer.asStateFlow()

    private val _mapFilterCategory = MutableStateFlow(MapFilterCategory.ALL)
    val mapFilterCategory: StateFlow<MapFilterCategory> = _mapFilterCategory.asStateFlow()

    private val _mapSearchQuery = MutableStateFlow("")
    val mapSearchQuery: StateFlow<String> = _mapSearchQuery.asStateFlow()

    private val _showVehiclesLayer = MutableStateFlow(true)
    val showVehiclesLayer: StateFlow<Boolean> = _showVehiclesLayer.asStateFlow()

    private val _showStopsLayer = MutableStateFlow(true)
    val showStopsLayer: StateFlow<Boolean> = _showStopsLayer.asStateFlow()

    private val _showRoutesLayer = MutableStateFlow(true)
    val showRoutesLayer: StateFlow<Boolean> = _showRoutesLayer.asStateFlow()

    private val _showEismoLayer = MutableStateFlow(true)
    val showEismoLayer: StateFlow<Boolean> = _showEismoLayer.asStateFlow()

    private val _selectedStop = MutableStateFlow<TransitStop?>(null)
    val selectedStop: StateFlow<TransitStop?> = _selectedStop.asStateFlow()

    private val _selectedStopDepartures = MutableStateFlow<List<StopDeparture>>(emptyList())
    val selectedStopDepartures: StateFlow<List<StopDeparture>> = _selectedStopDepartures.asStateFlow()

    private val _selectedVehicle = MutableStateFlow<LiveVehicle?>(null)
    val selectedVehicle: StateFlow<LiveVehicle?> = _selectedVehicle.asStateFlow()

    private val _selectedAlert = MutableStateFlow<RoadAlertItem?>(null)
    val selectedAlert: StateFlow<RoadAlertItem?> = _selectedAlert.asStateFlow()

    private val _selectedMapPlace = MutableStateFlow<PlaceLocation?>(null)
    val selectedMapPlace: StateFlow<PlaceLocation?> = _selectedMapPlace.asStateFlow()

    private val _mapFocusLatLon = MutableStateFlow<LatLon?>(null)
    val mapFocusLatLon: StateFlow<LatLon?> = _mapFocusLatLon.asStateFlow()

    val filteredVehicles: StateFlow<List<LiveVehicle>> = combine(
        liveVehicles,
        _mapFilterCategory,
        _mapSearchQuery,
    ) { vehicles, category, query ->
        filterVehiclesList(vehicles, category, query)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val filteredAlerts: StateFlow<List<RoadAlertItem>> = combine(
        roadAlerts,
        _mapFilterCategory,
        _mapSearchQuery,
    ) { alerts, category, query ->
        filterAlertsList(alerts, category, query)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _isRefreshingLive = MutableStateFlow(false)
    val isRefreshingLive: StateFlow<Boolean> = _isRefreshingLive.asStateFlow()

    init {
        viewModelScope.launch {
            _seedData.value = transitRepository.getSeedData()
            val p = prefsStore.prefsFlow
            p.collect { snap ->
                _mapLayer.value = snap.defaultMapLayer
            }
        }
    }

    fun refreshLiveFeeds(force: Boolean = false) {
        viewModelScope.launch {
            _isRefreshingLive.value = true
            transitRepository.refreshVehiclesAndUpdates(force = force)
            transitRepository.refreshRoadAndWeatherAlerts(force = force)
            _isRefreshingLive.value = false
        }
    }

    fun updatePickerQuery(q: String) {
        _pickerQuery.value = q
    }

    fun setOrigin(location: PlaceLocation) {
        _origin.value = location
        viewModelScope.launch { transitRepository.recordRecentLocation(location) }
    }

    fun setDestination(location: PlaceLocation) {
        _destination.value = location
        viewModelScope.launch { transitRepository.recordRecentLocation(location) }
    }

    fun clearDestination() {
        _destination.value = null
    }

    fun swapOriginAndDestination() {
        val currentOrigin = _origin.value
        val currentDest = _destination.value ?: return
        _origin.value = currentDest
        _destination.value = currentOrigin
    }

    fun setTimeMode(mode: JourneyTimeMode) {
        _timeMode.value = mode
    }

    fun setOffsetMinutes(minutes: Int) {
        _offsetMinutes.value = minutes
    }

    fun applyGpsOrigin(lat: Double, lon: Double, label: String) {
        _origin.value = PlaceLocation(
            name = label,
            subtitle = "%.4f, %.4f".format(lat, lon),
            latitude = lat,
            longitude = lon,
        )
    }

    fun planCurrentJourney() {
        val dest = _destination.value ?: return
        val orig = _origin.value
        viewModelScope.launch {
            _plannedJourneys.value = UiState.Loading
            runCatching {
                journeyPlanner.planJourneys(
                    origin = orig,
                    destination = dest,
                    timeMode = _timeMode.value,
                    offsetMinutes = _offsetMinutes.value,
                )
            }.onSuccess { options ->
                _plannedJourneys.value = UiState.Success(options)
                _selectedJourney.value = options.firstOrNull()
            }.onFailure { err ->
                _plannedJourneys.value = UiState.Error(err.localizedMessage ?: "Routing failed")
            }
        }
    }

    fun selectJourney(option: JourneyOption) {
        _selectedJourney.value = option
    }

    fun saveJourneyAsFavourite(option: JourneyOption, onResult: (Boolean) -> Unit) {
        val orig = _origin.value
        val dest = _destination.value ?: return
        viewModelScope.launch {
            val res = favouritesRepository.saveFavouriteRoute(
                originName = orig.name,
                originLat = orig.latitude,
                originLon = orig.longitude,
                destinationName = dest.name,
                destinationLat = dest.latitude,
                destinationLon = dest.longitude,
                routeSummary = option.routeSummary,
            )
            onResult(res.isSuccess)
        }
    }

    fun launchFavouriteRoute(fav: FavouriteRoute) {
        _origin.value = PlaceLocation(fav.originName, fav.originName, fav.originLat, fav.originLon)
        _destination.value = PlaceLocation(fav.destinationName, fav.destinationName, fav.destinationLat, fav.destinationLon)
        planCurrentJourney()
    }

    fun savePlace(
        placeType: String,
        name: String,
        address: String,
        lat: Double,
        lon: Double,
        nameLt: String = "",
        nameEn: String = "",
        onResult: (Boolean) -> Unit = {},
    ) {
        viewModelScope.launch {
            val res = favouritesRepository.savePlace(
                placeType = placeType,
                name = name,
                address = address,
                latitude = lat,
                longitude = lon,
                nameLt = nameLt,
                nameEn = nameEn,
            )
            onResult(res.isSuccess)
        }
    }

    fun toggleSavedPlace(
        placeType: String = "FAVOURITE",
        name: String,
        address: String,
        lat: Double,
        lon: Double,
        nameLt: String = "",
        nameEn: String = "",
        onResult: (added: Boolean) -> Unit,
    ) {
        viewModelScope.launch {
            val existing = savedPlaces.value.firstOrNull {
                com.example.domain.BilingualPlaceCatalog.matchesSamePlace(
                    aLat = it.latitude,
                    aLon = it.longitude,
                    aNameLt = it.nameLt.ifBlank { it.name },
                    aNameEn = it.nameEn,
                    bLat = lat,
                    bLon = lon,
                    bNameLt = nameLt.ifBlank { name },
                    bNameEn = nameEn,
                )
            }
            if (existing != null) {
                val res = favouritesRepository.deleteSavedPlace(existing.id)
                if (res.isSuccess) onResult(false)
            } else {
                val res = favouritesRepository.savePlace(
                    placeType = placeType,
                    name = name,
                    address = address,
                    latitude = lat,
                    longitude = lon,
                    nameLt = nameLt,
                    nameEn = nameEn,
                )
                if (res.isSuccess) onResult(true)
            }
        }
    }

    fun deleteSavedPlace(placeId: String) {
        viewModelScope.launch {
            favouritesRepository.deleteSavedPlace(placeId)
        }
    }

    fun deleteFavouriteRoute(favId: String) {
        viewModelScope.launch {
            favouritesRepository.deleteFavouriteRoute(favId)
        }
    }

    fun setMapLayer(layer: MapLayerType) {
        _mapLayer.value = layer
        viewModelScope.launch {
            prefsStore.setDefaultMapLayer(layer)
            favouritesRepository.upsertUserProfile(prefs.value.languageCode, layer.name)
        }
    }

    fun setLanguage(code: String) {
        viewModelScope.launch {
            prefsStore.setLanguage(code)
            favouritesRepository.upsertUserProfile(code, _mapLayer.value.name)
        }
    }

    fun setMapFilterCategory(category: MapFilterCategory) {
        _mapFilterCategory.value = category
    }

    fun setMapSearchQuery(query: String) {
        _mapSearchQuery.value = query
    }

    fun toggleVehiclesLayer(enabled: Boolean) { _showVehiclesLayer.value = enabled }
    fun toggleStopsLayer(enabled: Boolean) { _showStopsLayer.value = enabled }
    fun toggleRoutesLayer(enabled: Boolean) { _showRoutesLayer.value = enabled }
    fun toggleEismoLayer(enabled: Boolean) { _showEismoLayer.value = enabled }

    fun selectStop(stop: TransitStop) {
        _selectedVehicle.value = null
        _selectedAlert.value = null
        _selectedMapPlace.value = null
        _selectedStop.value = stop
        viewModelScope.launch {
            _selectedStopDepartures.value = transitRepository.getUpcomingDeparturesForStop(stop.stopId)
        }
    }

    fun selectVehicle(vehicle: LiveVehicle) {
        _selectedStop.value = null
        _selectedAlert.value = null
        _selectedMapPlace.value = null
        _selectedVehicle.value = vehicle
    }

    fun selectAlert(alert: RoadAlertItem) {
        _selectedStop.value = null
        _selectedVehicle.value = null
        _selectedMapPlace.value = null
        _selectedAlert.value = alert
        _mapFocusLatLon.value = LatLon(alert.latitude, alert.longitude)
    }

    fun selectMapPlace(place: PlaceLocation) {
        _selectedStop.value = null
        _selectedVehicle.value = null
        _selectedAlert.value = null
        _selectedMapPlace.value = place
        _mapFocusLatLon.value = LatLon(place.latitude, place.longitude)
    }

    fun focusMapAt(lat: Double, lon: Double) {
        _mapFocusLatLon.value = LatLon(lat, lon)
    }

    fun clearMapFocus() {
        _mapFocusLatLon.value = null
    }

    fun clearMapSelection() {
        _selectedStop.value = null
        _selectedVehicle.value = null
        _selectedAlert.value = null
        _selectedMapPlace.value = null
    }

    fun signOut(context: Context) {
        viewModelScope.launch {
            authRepository.signOut(context)
        }
    }

    companion object {
        val DEFAULT_KAUNAS_ORIGIN = PlaceLocation(
            name = "Kauno pilis",
            subtitle = "Kaunas Old Town",
            latitude = 54.8989,
            longitude = 23.8856,
            stopId = "62_2549",
            nameEn = "Kaunas Castle",
        )

        val DEFAULT_KAUNAS_DESTINATION = PlaceLocation(
            name = "Geležinkelio stotis",
            subtitle = "Kaunas Railway Station",
            latitude = 54.8871,
            longitude = 23.9293,
            stopId = "62_2572",
            nameEn = "Kaunas Railway Station",
        )

        fun filterVehiclesList(
            vehicles: List<LiveVehicle>,
            category: MapFilterCategory,
            query: String,
        ): List<LiveVehicle> {
            val q = com.example.domain.BilingualPlaceCatalog.normalizeForSearch(query)
            return vehicles.filter { v ->
                val catOk = when (category) {
                    MapFilterCategory.ALL -> true
                    MapFilterCategory.BUS -> v.mode == VehicleMode.BUS
                    MapFilterCategory.TROLLEYBUS -> v.mode == VehicleMode.TROLLEYBUS
                    MapFilterCategory.WEATHER, MapFilterCategory.RESTRICTIONS -> false
                }
                val qOk = q.isEmpty() ||
                    com.example.domain.BilingualPlaceCatalog.normalizeForSearch(v.routeShortName).contains(q) ||
                    com.example.domain.BilingualPlaceCatalog.normalizeForSearch(v.routeLongName).contains(q) ||
                    com.example.domain.BilingualPlaceCatalog.normalizeForSearch(v.licensePlate).contains(q)
                catOk && qOk
            }
        }

        fun filterAlertsList(
            alerts: List<RoadAlertItem>,
            category: MapFilterCategory,
            query: String,
        ): List<RoadAlertItem> {
            val q = com.example.domain.BilingualPlaceCatalog.normalizeForSearch(query)
            return alerts.filter { a ->
                val catOk = when (category) {
                    MapFilterCategory.ALL -> true
                    MapFilterCategory.WEATHER -> a.type == RoadAlertType.WEATHER_STATION || a.type == RoadAlertType.METEO_FORECAST
                    MapFilterCategory.RESTRICTIONS -> a.type == RoadAlertType.RESTRICTION
                    MapFilterCategory.BUS, MapFilterCategory.TROLLEYBUS -> a.type == RoadAlertType.TRANSIT_DELAY
                }
                val qOk = q.isEmpty() ||
                    com.example.domain.BilingualPlaceCatalog.normalizeForSearch(a.title).contains(q) ||
                    com.example.domain.BilingualPlaceCatalog.normalizeForSearch(a.subtitle).contains(q) ||
                    com.example.domain.BilingualPlaceCatalog.normalizeForSearch(a.description).contains(q)
                catOk && qOk
            }
        }
    }
}
