package com.example.data.model

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class LatLon(
    val lat: Double,
    val lon: Double,
)

enum class VehicleMode {
    BUS,
    TROLLEYBUS,
}

enum class LegMode {
    WALK,
    BUS,
    TROLLEYBUS,
}

enum class MapLayerType {
    NORMAL,
    SATELLITE,
    TERRAIN,
}

enum class MapFilterCategory {
    ALL,
    BUS,
    TROLLEYBUS,
    WEATHER,
    RESTRICTIONS,
}

enum class JourneyTimeMode {
    DEPARTURE,
    ARRIVAL,
}

enum class RoadAlertType {
    WEATHER_STATION,
    RESTRICTION,
    METEO_FORECAST,
    TRANSIT_DELAY,
}

data class TransitRoute(
    val routeId: String,
    val shortName: String,
    val longName: String,
    val mode: VehicleMode,
    val colorHex: String,
)

data class TransitStop(
    val stopId: String,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val nameEn: String? = null,
    val aliases: List<String> = emptyList(),
) {
    fun displayName(languageCode: String): String {
        return if (languageCode != "lt" && !nameEn.isNullOrBlank()) nameEn else name
    }

    fun secondaryName(languageCode: String): String? {
        if (nameEn.isNullOrBlank() || nameEn.equals(name, ignoreCase = true)) return null
        return if (languageCode != "lt") name else nameEn
    }
}

data class PatternStopOffset(
    val stopId: String,
    val offsetMin: Int,
)

data class RoutePattern(
    val routeId: String,
    val directionId: String,
    val headsign: String,
    val shapeId: String,
    val stops: List<PatternStopOffset>,
    val departureMinutes: List<Int>,
)

data class LiveVehicle(
    val entityId: String,
    val vehicleId: String,
    val routeId: String,
    val routeShortName: String,
    val routeLongName: String,
    val mode: VehicleMode,
    val licensePlate: String,
    val stopId: String,
    val latitude: Double,
    val longitude: Double,
    val bearing: Double,
    val speedKmh: Double,
    val timestampEpochSec: Long,
    val delaySeconds: Int?,
    val routeColorHex: String,
)

data class RoadAlertItem(
    val id: String,
    val type: RoadAlertType,
    val title: String,
    val subtitle: String,
    val description: String,
    val latitude: Double,
    val longitude: Double,
    val airTempC: String? = null,
    val surfaceTempC: String? = null,
    val roadCondition: String? = null,
    val timestampLabel: String = "",
    val polylinePoints: List<LatLon> = emptyList(),
)

data class PlaceLocation(
    val name: String,
    val subtitle: String,
    val latitude: Double,
    val longitude: Double,
    val stopId: String? = null,
    val nameEn: String? = null,
) {
    fun displayName(languageCode: String): String {
        return if (languageCode != "lt" && !nameEn.isNullOrBlank()) nameEn else name
    }

    fun secondaryName(languageCode: String): String? {
        if (nameEn.isNullOrBlank() || nameEn.equals(name, ignoreCase = true)) return null
        return if (languageCode != "lt") name else nameEn
    }
}

data class JourneyLeg(
    val mode: LegMode,
    val lineShortName: String,
    val headsign: String,
    val boardStopName: String,
    val alightStopName: String,
    val durationMin: Int,
    val walkMeters: Int,
    val stopsCount: Int,
    val departureTimeText: String,
    val arrivalTimeText: String,
    val routeColorHex: String,
    val isLive: Boolean,
    val polylinePoints: List<LatLon> = emptyList(),
)

data class JourneyOption(
    val id: String,
    val arrivesInMin: Int,
    val leavesAtText: String,
    val arrivesAtText: String,
    val totalDurationMin: Int,
    val walkMeters: Int,
    val transfersCount: Int,
    val isLive: Boolean,
    val legs: List<JourneyLeg>,
    val routeSummary: String,
)

data class StopDeparture(
    val routeShortName: String,
    val headsign: String,
    val minutesUntil: Int,
    val isLive: Boolean,
    val mode: VehicleMode,
    val colorHex: String,
)

data class BudgetStats(
    val pollsToday: Int = 0,
    val dailyCap: Int = 3000,
    val lastSyncEpochSec: Long = 0L,
    val staleAgeSec: Long = 0L,
    val isStale: Boolean = false,
    val isBudgetGuarded: Boolean = false,
    val usingProxyBackend: Boolean = false,
)

data class KaunasSeedData(
    val routes: List<TransitRoute>,
    val routesById: Map<String, TransitRoute>,
    val stops: List<TransitStop>,
    val stopsById: Map<String, TransitStop>,
    val patterns: List<RoutePattern>,
    val shapes: Map<String, List<LatLon>>,
)
