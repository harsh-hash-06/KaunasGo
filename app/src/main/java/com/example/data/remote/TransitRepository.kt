package com.example.data.remote

import com.example.BuildConfig
import com.example.data.local.KaunasSeedLoader
import com.example.data.local.RecentSearchEntity
import com.example.data.local.KaunasGoDatabase
import com.example.data.model.BudgetStats
import com.example.data.model.EismoRestrictionDto
import com.example.data.model.EismoWeatherStationDto
import com.example.data.model.KaunasSeedData
import com.example.data.model.LatLon
import com.example.data.model.LiveVehicle
import com.example.data.model.MeteoForecastDto
import com.example.data.model.PlaceLocation
import com.example.data.model.RoadAlertItem
import com.example.data.model.RoadAlertType
import com.example.data.model.StopDeparture
import com.example.data.model.TransitRoute
import com.example.data.model.TransitStop
import com.example.data.model.VehicleMode
import com.example.data.model.VisiStopUpdateDto
import com.example.data.model.VisiVehicleDto
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Calendar
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

class TransitRepository(
    private val api: TransitApiService,
    private val seedLoader: KaunasSeedLoader,
    private val database: KaunasGoDatabase,
    private val budgetTracker: RequestBudgetTracker,
    private val firebaseAuth: FirebaseAuth,
) {
    private val vehicleMutex = Mutex()
    private val alertsMutex = Mutex()

    private val _liveVehicles = MutableStateFlow<List<LiveVehicle>>(emptyList())
    val liveVehicles: StateFlow<List<LiveVehicle>> = _liveVehicles.asStateFlow()

    private val _stopUpdates = MutableStateFlow<Map<String, VisiStopUpdateDto>>(emptyMap())
    private var lastRawVehicles: List<VisiVehicleDto> = emptyList()

    private val _roadAlerts = MutableStateFlow<List<RoadAlertItem>>(emptyList())
    val roadAlerts: StateFlow<List<RoadAlertItem>> = _roadAlerts.asStateFlow()

    private val _budgetStats = MutableStateFlow(
        BudgetStats(usingProxyBackend = BuildConfig.BACKEND_BASE_URL.trim().isNotEmpty()),
    )
    val budgetStats: StateFlow<BudgetStats> = _budgetStats.asStateFlow()

    private val useProxy: Boolean
        get() = BuildConfig.BACKEND_BASE_URL.trim().isNotEmpty()

    suspend fun getSeedData(): KaunasSeedData = seedLoader.loadSeedAndPopulateRoom()

    fun searchStops(query: String): Flow<List<TransitStop>> {
        val trimmed = query.trim()
        return database.stopDao().observeAllStops().map { list ->
            val rawStops = if (list.isNotEmpty()) {
                list.map { TransitStop(it.stopId, it.name, it.latitude, it.longitude) }
            } else {
                getSeedData().stops
            }
            com.example.domain.BilingualPlaceCatalog.searchStops(
                stops = rawStops,
                query = trimmed,
                limit = 60,
                deduplicatePhysicalLocations = true,
            )
        }
    }

    fun observeRecentSearches(): Flow<List<PlaceLocation>> {
        return database.recentSearchDao().observeRecentSearches().map { entities ->
            entities.map {
                com.example.domain.BilingualPlaceCatalog.enrichPlaceLocation(
                    PlaceLocation(
                        name = it.name,
                        subtitle = it.subtitle,
                        latitude = it.latitude,
                        longitude = it.longitude,
                        stopId = it.stopId,
                    ),
                )
            }
        }
    }

    suspend fun recordRecentLocation(place: PlaceLocation) {
        val id = place.stopId ?: "${place.latitude}_${place.longitude}"
        database.recentSearchDao().upsertRecent(
            RecentSearchEntity(
                stopId = id,
                name = place.name,
                subtitle = place.subtitle,
                latitude = place.latitude,
                longitude = place.longitude,
                lastUsedEpochMs = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun refreshVehiclesAndUpdates(force: Boolean = false): Result<List<LiveVehicle>> {
        if (firebaseAuth.currentUser == null) {
            return Result.failure(IllegalStateException("Sign in required before refreshing live transit feeds."))
        }
        return vehicleMutex.withLock {
            try {
                budgetTracker.hydrateFromPrefs()
                val seed = getSeedData()
                if (useProxy) {
                    if (budgetTracker.tryReserveSlot("proxy_vehicles", 60_000L, force)) {
                        val resp = api.getProxyVehicles("ALL")
                        val mapped = mapVehicles(resp.vehicles, seed.routesById, emptyMap())
                        _liveVehicles.value = mapped
                        budgetTracker.syncFromProxy(resp.pollsToday)
                    }
                    emitBudgetStats()
                    return@withLock Result.success(_liveVehicles.value)
                }

                var vehiclesFetchedOrCached = false
                if (budgetTracker.tryReserveSlot("vehicles", 60_000L, force)) {
                    val vMeta = budgetTracker.getMeta("vehicles")
                    val vResp = api.getDirectVehiclePositions(vMeta.etag, vMeta.lastModified)
                    if (vResp.code() == 304) {
                        budgetTracker.recordSuccess("vehicles", vResp.headers()["ETag"], vResp.headers()["Last-Modified"])
                        vehiclesFetchedOrCached = true
                    } else if (vResp.isSuccessful) {
                        budgetTracker.recordSuccess("vehicles", vResp.headers()["ETag"], vResp.headers()["Last-Modified"])
                        lastRawVehicles = vResp.body().orEmpty()
                        vehiclesFetchedOrCached = true
                    } else {
                        budgetTracker.recordFailure("vehicles")
                    }
                } else {
                    vehiclesFetchedOrCached = true
                }

                if (vehiclesFetchedOrCached && budgetTracker.tryReserveSlot("trip_updates", 120_000L, force)) {
                    fetchTripUpdatesInternal()
                }

                if (vehiclesFetchedOrCached && lastRawVehicles.isNotEmpty()) {
                    _liveVehicles.value = mapVehicles(lastRawVehicles, seed.routesById, _stopUpdates.value)
                }
                emitBudgetStats()
                Result.success(_liveVehicles.value)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                budgetTracker.recordFailure("vehicles")
                emitBudgetStats()
                if (_liveVehicles.value.isNotEmpty()) {
                    Result.success(_liveVehicles.value)
                } else {
                    Result.failure(e)
                }
            }
        }
    }

    private suspend fun fetchTripUpdatesInternal() {
        runCatching {
            val uMeta = budgetTracker.getMeta("trip_updates")
            val uResp = api.getDirectStopTimeUpdates(uMeta.etag, uMeta.lastModified)
            if (uResp.code() == 304) {
                budgetTracker.recordSuccess("trip_updates", uResp.headers()["ETag"], uResp.headers()["Last-Modified"])
            } else if (uResp.isSuccessful) {
                budgetTracker.recordSuccess("trip_updates", uResp.headers()["ETag"], uResp.headers()["Last-Modified"])
                val updates = uResp.body().orEmpty()
                _stopUpdates.value = updates
                    .filter { !it.stopId.isNullOrBlank() && it.stopId.startsWith("62_") }
                    .associateBy { "${it.entityId.orEmpty()}_${it.stopId.orEmpty()}" }
            } else {
                budgetTracker.recordFailure("trip_updates")
            }
        }
    }

    suspend fun refreshRoadAndWeatherAlerts(force: Boolean = false): Result<List<RoadAlertItem>> {
        if (firebaseAuth.currentUser == null) {
            return Result.failure(IllegalStateException("Sign in required before fetching road and weather alerts."))
        }
        return alertsMutex.withLock {
            try {
                budgetTracker.hydrateFromPrefs()
                if (useProxy) {
                    if (budgetTracker.tryReserveSlot("proxy_alerts", 300_000L, force)) {
                        val resp = api.getProxyAlerts()
                        val items = buildAlertItems(resp.weatherStations, resp.restrictions, resp.meteoFallback)
                        _roadAlerts.value = items
                        budgetTracker.syncFromProxy(resp.pollsToday)
                    }
                    emitBudgetStats()
                    return@withLock Result.success(_roadAlerts.value)
                }

                if (!budgetTracker.tryReserveSlot("weather", 300_000L, force)) {
                    emitBudgetStats()
                    return@withLock Result.success(_roadAlerts.value)
                }

                var stations: List<EismoWeatherStationDto> = emptyList()
                var restrictions: List<EismoRestrictionDto> = emptyList()
                var meteo: MeteoForecastDto? = null

                runCatching {
                    val meta = budgetTracker.getMeta("weather")
                    val r = api.getDirectEismoWeather(meta.etag, meta.lastModified)
                    if (r.isSuccessful) {
                        budgetTracker.recordSuccess("weather", r.headers()["ETag"], r.headers()["Last-Modified"])
                        stations = r.body().orEmpty()
                    } else if (r.code() == 304) {
                        budgetTracker.recordSuccess("weather", r.headers()["ETag"], r.headers()["Last-Modified"])
                    } else {
                        budgetTracker.recordFailure("weather")
                    }
                }.onFailure {
                    if (it is CancellationException) throw it
                    budgetTracker.recordFailure("weather")
                }

                runCatching {
                    val meta = budgetTracker.getMeta("restrictions")
                    val r = api.getDirectEismoRestrictions(meta.etag, meta.lastModified)
                    if (r.isSuccessful) {
                        budgetTracker.recordSuccess("restrictions", r.headers()["ETag"], r.headers()["Last-Modified"])
                        restrictions = r.body().orEmpty()
                    } else if (r.code() == 304) {
                        budgetTracker.recordSuccess("restrictions", r.headers()["ETag"], r.headers()["Last-Modified"])
                    } else {
                        budgetTracker.recordFailure("restrictions")
                    }
                }.onFailure {
                    if (it is CancellationException) throw it
                    budgetTracker.recordFailure("restrictions")
                }

                // Fallback or supplemental Meteo.lt JSON forecast if Eismo Info stations returned empty
                if (stations.isEmpty() && budgetTracker.tryReserveSlot("meteo", 900_000L, force)) {
                    runCatching {
                        val meta = budgetTracker.getMeta("meteo")
                        val r = api.getDirectMeteoKaunas(meta.etag, meta.lastModified)
                        if (r.isSuccessful) {
                            budgetTracker.recordSuccess("meteo", r.headers()["ETag"], r.headers()["Last-Modified"])
                            meteo = r.body()
                        }
                    }
                }

                val combined = buildAlertItems(stations, restrictions, meteo)
                if (combined.isNotEmpty()) {
                    _roadAlerts.value = combined
                }
                emitBudgetStats()
                Result.success(_roadAlerts.value)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emitBudgetStats()
                if (_roadAlerts.value.isNotEmpty()) {
                    Result.success(_roadAlerts.value)
                } else {
                    Result.failure(e)
                }
            }
        }
    }

    suspend fun getUpcomingDeparturesForStop(stopId: String): List<StopDeparture> = withContext(Dispatchers.Default) {
        val seed = getSeedData()
        val cal = Calendar.getInstance()
        val nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val departures = mutableListOf<StopDeparture>()
        val updatesByStop = _stopUpdates.value.values.filter { it.stopId == stopId }

        for (pattern in seed.patterns) {
            val idx = pattern.stops.indexOfFirst { it.stopId == stopId }
            if (idx < 0) continue
            val offset = pattern.stops[idx].offsetMin
            val route = seed.routesById[pattern.routeId] ?: continue

            val nextTrip = pattern.departureMinutes.firstOrNull { dep ->
                val atStop = dep + offset
                atStop >= nowMinutes && (atStop - nowMinutes) <= 90
            } ?: continue

            val delayMin = updatesByStop.firstOrNull()?.dptDelay?.let { it / 60 } ?: 0
            val minutesUntil = (nextTrip + offset - nowMinutes + delayMin).coerceAtLeast(0)
            departures += StopDeparture(
                routeShortName = route.shortName,
                headsign = pattern.headsign.ifBlank { route.longName },
                minutesUntil = minutesUntil,
                isLive = updatesByStop.isNotEmpty(),
                mode = route.mode,
                colorHex = route.colorHex,
            )
        }
        departures.sortedBy { it.minutesUntil }.distinctBy { "${it.routeShortName}_${it.headsign}" }.take(8)
    }

    fun getCurrentDelaySecondsMap(): Map<String, Int> {
        return _stopUpdates.value.values
            .mapNotNull { dto ->
                val stop = dto.stopId ?: return@mapNotNull null
                val delay = dto.arrDelay ?: dto.dptDelay ?: return@mapNotNull null
                stop to delay
            }
            .toMap()
    }

    private fun emitBudgetStats() {
        _budgetStats.value = BudgetStats(
            pollsToday = budgetTracker.pollsToday.value,
            dailyCap = budgetTracker.dailyCap,
            lastSyncEpochSec = budgetTracker.lastSyncSec.value,
            staleAgeSec = budgetTracker.staleAgeSec(),
            isStale = budgetTracker.isStale(),
            isBudgetGuarded = budgetTracker.pollsToday.value >= (budgetTracker.dailyCap * 0.80),
            usingProxyBackend = useProxy,
        )
    }

    companion object {
        fun isInKaunasArea(lat: Double, lon: Double): Boolean {
            return lat in 54.70..55.05 && lon in 23.60..24.25
        }

        fun mapVehicles(
            dtos: List<VisiVehicleDto>,
            routesById: Map<String, TransitRoute>,
            updates: Map<String, VisiStopUpdateDto>,
        ): List<LiveVehicle> {
            return dtos.mapNotNull { dto ->
                val lat = dto.latitude ?: return@mapNotNull null
                val lon = dto.longitude ?: return@mapNotNull null
                val routeId = dto.routeId.orEmpty()
                val isKaunas = routeId.startsWith("62_") || isInKaunasArea(lat, lon)
                if (!isKaunas) return@mapNotNull null

                val matchedRoute = routesById[routeId]
                val label = dto.label.orEmpty()
                val mode = when {
                    matchedRoute != null -> matchedRoute.mode
                    label.contains("troleibus", ignoreCase = true) -> VehicleMode.TROLLEYBUS
                    else -> VehicleMode.BUS
                }
                val shortName = matchedRoute?.shortName
                    ?: label.substringAfterLast(' ').ifBlank { routeId.removePrefix("62_") }
                val delay = updates["${dto.entityId.orEmpty()}_${dto.stopId.orEmpty()}"]?.arrDelay

                LiveVehicle(
                    entityId = dto.entityId ?: dto.vehicleId ?: "${routeId}_${lat}_${lon}",
                    vehicleId = dto.vehicleId.orEmpty(),
                    routeId = routeId,
                    routeShortName = shortName,
                    routeLongName = matchedRoute?.longName ?: label,
                    mode = mode,
                    licensePlate = dto.licensePlate.orEmpty(),
                    stopId = dto.stopId.orEmpty(),
                    latitude = lat,
                    longitude = lon,
                    bearing = dto.bearing ?: 0.0,
                    speedKmh = (dto.speed ?: 0.0) * 3.6,
                    timestampEpochSec = dto.timestamp ?: dto.headerTimestamp ?: (System.currentTimeMillis() / 1000L),
                    delaySeconds = delay,
                    routeColorHex = matchedRoute?.colorHex ?: if (mode == VehicleMode.TROLLEYBUS) "34B883" else "48A8E8",
                )
            }
        }

        fun buildAlertItems(
            stations: List<EismoWeatherStationDto>,
            restrictions: List<EismoRestrictionDto>,
            meteo: MeteoForecastDto?,
        ): List<RoadAlertItem> {
            val out = mutableListOf<RoadAlertItem>()

            stations.forEach { st ->
                val lat = st.lat?.toDoubleOrNull() ?: return@forEach
                val lon = st.lng?.toDoubleOrNull() ?: return@forEach
                if (lat !in 53.8..56.5 || lon !in 20.8..26.9) return@forEach
                val title = st.irenginys?.takeIf { it.isNotBlank() } ?: st.pavadinimas ?: return@forEach
                val subtitle = listOfNotNull(st.numeris, st.pavadinimas).filter { it.isNotBlank() }.joinToString(" • ")
                val air = st.oroTemperatura ?: "--"
                val surf = st.dangosTemperatura ?: "--"
                val cond = st.kelioDanga ?: st.krituliuTipas ?: ""
                val warnings = st.perspejimai.orEmpty().joinToString(", ")
                val desc = buildString {
                    append("Air ").append(air).append("°C, surface ").append(surf).append("°C")
                    if (cond.isNotBlank()) append(" • ").append(cond)
                    if (!st.vejoGreitisVidut.isNullOrBlank()) append(" • Wind ").append(st.vejoGreitisVidut).append(" m/s")
                    if (warnings.isNotBlank()) append(" • ").append(warnings)
                }
                out += RoadAlertItem(
                    id = "weather_${st.id ?: title}",
                    type = RoadAlertType.WEATHER_STATION,
                    title = title,
                    subtitle = subtitle,
                    description = desc,
                    latitude = lat,
                    longitude = lon,
                    airTempC = air,
                    surfaceTempC = surf,
                    roadCondition = cond,
                    timestampLabel = st.surinkimoData.orEmpty(),
                )
            }

            restrictions.forEach { res ->
                val points = parsePolyline(res.location?.polyline)
                val first = points.firstOrNull() ?: return@forEach
                val title = res.shortDescription?.takeIf { it.isNotBlank() }
                    ?: res.subtype?.replace('_', ' ')
                    ?: res.type
                    ?: "Road work"
                val desc = res.description?.takeIf { it.isNotBlank() } ?: title
                out += RoadAlertItem(
                    id = "res_${res.id ?: title.hashCode()}",
                    type = RoadAlertType.RESTRICTION,
                    title = title,
                    subtitle = res.subtype?.replace('_', ' ') ?: res.type.orEmpty(),
                    description = desc,
                    latitude = first.lat,
                    longitude = first.lon,
                    timestampLabel = res.startTime.orEmpty(),
                    polylinePoints = points,
                )
            }

            val firstForecast = meteo?.forecastTimestamps?.firstOrNull()
            if (firstForecast != null) {
                val lat = meteo.place?.coordinates?.latitude ?: 54.8985
                val lon = meteo.place?.coordinates?.longitude ?: 23.9036
                out += RoadAlertItem(
                    id = "meteo_kaunas",
                    type = RoadAlertType.METEO_FORECAST,
                    title = meteo.place?.name ?: "Kaunas Forecast",
                    subtitle = firstForecast.condition ?: firstForecast.conditionCode ?: "Meteo.lt",
                    description = "Air ${firstForecast.airTemperature ?: "--"}°C (feels ${firstForecast.feelsLikeTemperature ?: "--"}°C) • Wind ${firstForecast.windSpeed ?: "--"} m/s",
                    latitude = lat,
                    longitude = lon,
                    airTempC = firstForecast.airTemperature?.toString(),
                    roadCondition = firstForecast.condition,
                    timestampLabel = firstForecast.forecastTimeUtc.orEmpty(),
                )
            }

            // Sort Kaunas-area items first by distance to Kaunas City Hall / Laisvės al.
            return out.sortedBy { haversineMeters(54.8985, 23.9036, it.latitude, it.longitude) }
        }

        fun parsePolyline(raw: String?): List<LatLon> {
            if (raw.isNullOrBlank()) return emptyList()
            val tokens = raw.trim().split(Regex("\\s+")).mapNotNull { it.toDoubleOrNull() }
            val result = mutableListOf<LatLon>()
            var i = 0
            while (i + 1 < tokens.size) {
                result += LatLon(tokens[i], tokens[i + 1])
                i += 2
            }
            return result
        }

        fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val r = 6_371_000.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = sin(dLat / 2).pow(2.0) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2.0)
            return 2 * r * atan2(sqrt(a), sqrt(1 - a))
        }
    }
}
