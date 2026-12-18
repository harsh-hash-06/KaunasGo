package com.example.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class EismoWeatherStationDto(
    @Json(name = "id") val id: String? = null,
    @Json(name = "irenginys") val irenginys: String? = null,
    @Json(name = "numeris") val numeris: String? = null,
    @Json(name = "pavadinimas") val pavadinimas: String? = null,
    @Json(name = "oro_temperatura") val oroTemperatura: String? = null,
    @Json(name = "dangos_temperatura") val dangosTemperatura: String? = null,
    @Json(name = "krituliu_tipas") val krituliuTipas: String? = null,
    @Json(name = "matomumas") val matomumas: String? = null,
    @Json(name = "kelio_danga") val kelioDanga: String? = null,
    @Json(name = "vejo_greitis_vidut") val vejoGreitisVidut: String? = null,
    @Json(name = "lat") val lat: String? = null,
    @Json(name = "lng") val lng: String? = null,
    @Json(name = "surinkimo_data") val surinkimoData: String? = null,
    @Json(name = "surinkimo_data_unix") val surinkimoDataUnix: Long? = null,
    @Json(name = "perspejimai") val perspejimai: List<String>? = null,
)

@JsonClass(generateAdapter = true)
data class EismoLocationDto(
    @Json(name = "polyline") val polyline: String? = null,
    @Json(name = "direction") val direction: String? = null,
)

@JsonClass(generateAdapter = true)
data class EismoRestrictionDto(
    @Json(name = "_id") val id: String? = null,
    @Json(name = "type") val type: String? = null,
    @Json(name = "subtype") val subtype: String? = null,
    @Json(name = "shortDescription") val shortDescription: String? = null,
    @Json(name = "description") val description: String? = null,
    @Json(name = "startTime") val startTime: String? = null,
    @Json(name = "endTime") val endTime: String? = null,
    @Json(name = "location") val location: EismoLocationDto? = null,
    @Json(name = "source") val source: String? = null,
)

@JsonClass(generateAdapter = true)
data class VisiVehicleDto(
    @Json(name = "entityid") val entityId: String? = null,
    @Json(name = "vehicleid") val vehicleId: String? = null,
    @Json(name = "label") val label: String? = null,
    @Json(name = "licenseplate") val licensePlate: String? = null,
    @Json(name = "routeid") val routeId: String? = null,
    @Json(name = "tripid") val tripId: String? = null,
    @Json(name = "stopid") val stopId: String? = null,
    @Json(name = "latitude") val latitude: Double? = null,
    @Json(name = "longitude") val longitude: Double? = null,
    @Json(name = "bearing") val bearing: Double? = null,
    @Json(name = "speed") val speed: Double? = null,
    @Json(name = "headertimestamp") val headerTimestamp: Long? = null,
    @Json(name = "timestamp") val timestamp: Long? = null,
    @Json(name = "schedulerel") val scheduleRel: String? = null,
    @Json(name = "occupancystatus") val occupancyStatus: String? = null,
    @Json(name = "currentstopseq") val currentStopSeq: Int? = null,
)

@JsonClass(generateAdapter = true)
data class VisiStopUpdateDto(
    @Json(name = "entityid") val entityId: String? = null,
    @Json(name = "stopid") val stopId: String? = null,
    @Json(name = "arrdelay") val arrDelay: Int? = null,
    @Json(name = "arrtime") val arrTime: Long? = null,
    @Json(name = "dptdelay") val dptDelay: Int? = null,
    @Json(name = "dpttime") val dptTime: Long? = null,
    @Json(name = "timestamp") val timestamp: Long? = null,
    @Json(name = "schedulerel") val scheduleRel: String? = null,
    @Json(name = "currentstopseq") val currentStopSeq: Int? = null,
    @Json(name = "arruncertainty") val arrUncertainty: Int? = null,
    @Json(name = "dptuncertainty") val dptUncertainty: Int? = null,
)

@JsonClass(generateAdapter = true)
data class MeteoCoordinatesDto(
    @Json(name = "latitude") val latitude: Double? = null,
    @Json(name = "longitude") val longitude: Double? = null,
)

@JsonClass(generateAdapter = true)
data class MeteoPlaceDto(
    @Json(name = "code") val code: String? = null,
    @Json(name = "name") val name: String? = null,
    @Json(name = "coordinates") val coordinates: MeteoCoordinatesDto? = null,
)

@JsonClass(generateAdapter = true)
data class MeteoTimestampDto(
    @Json(name = "forecastTimeUtc") val forecastTimeUtc: String? = null,
    @Json(name = "airTemperature") val airTemperature: Double? = null,
    @Json(name = "feelsLikeTemperature") val feelsLikeTemperature: Double? = null,
    @Json(name = "windSpeed") val windSpeed: Double? = null,
    @Json(name = "totalPrecipitation") val totalPrecipitation: Double? = null,
    @Json(name = "conditionCode") val conditionCode: String? = null,
    @Json(name = "condition") val condition: String? = null,
)

@JsonClass(generateAdapter = true)
data class MeteoForecastDto(
    @Json(name = "place") val place: MeteoPlaceDto? = null,
    @Json(name = "forecastTimestamps") val forecastTimestamps: List<MeteoTimestampDto>? = null,
)

@JsonClass(generateAdapter = true)
data class BackendVehiclesResponseDto(
    @Json(name = "vehicles") val vehicles: List<VisiVehicleDto> = emptyList(),
    @Json(name = "stopTimeUpdatesCount") val stopTimeUpdatesCount: Int = 0,
    @Json(name = "ageSec") val ageSec: Int = 0,
    @Json(name = "stale") val stale: Boolean = false,
    @Json(name = "pollsToday") val pollsToday: Int = 0,
    @Json(name = "dailyCap") val dailyCap: Int = 3000,
)

@JsonClass(generateAdapter = true)
data class BackendAlertsResponseDto(
    @Json(name = "weatherStations") val weatherStations: List<EismoWeatherStationDto> = emptyList(),
    @Json(name = "restrictions") val restrictions: List<EismoRestrictionDto> = emptyList(),
    @Json(name = "meteoFallback") val meteoFallback: MeteoForecastDto? = null,
    @Json(name = "pollsToday") val pollsToday: Int = 0,
    @Json(name = "dailyCap") val dailyCap: Int = 3000,
)

@JsonClass(generateAdapter = true)
data class BackendPlanRequestDto(
    @Json(name = "fromLat") val fromLat: Double,
    @Json(name = "fromLon") val fromLon: Double,
    @Json(name = "toLat") val toLat: Double,
    @Json(name = "toLon") val toLon: Double,
    @Json(name = "arriveBy") val arriveBy: Boolean = false,
    @Json(name = "dateTimeIso") val dateTimeIso: String? = null,
)

@JsonClass(generateAdapter = true)
data class OtpPlaceDto(
    @Json(name = "name") val name: String? = null,
    @Json(name = "lat") val lat: Double? = null,
    @Json(name = "lon") val lon: Double? = null,
)

@JsonClass(generateAdapter = true)
data class OtpRouteDto(
    @Json(name = "shortName") val shortName: String? = null,
    @Json(name = "longName") val longName: String? = null,
    @Json(name = "color") val color: String? = null,
)

@JsonClass(generateAdapter = true)
data class OtpGeometryDto(
    @Json(name = "points") val points: String? = null,
)

@JsonClass(generateAdapter = true)
data class OtpStopNameDto(
    @Json(name = "name") val name: String? = null,
)

@JsonClass(generateAdapter = true)
data class OtpLegDto(
    @Json(name = "mode") val mode: String? = null,
    @Json(name = "duration") val duration: Double? = null,
    @Json(name = "distance") val distance: Double? = null,
    @Json(name = "realTime") val realTime: Boolean? = null,
    @Json(name = "startTime") val startTime: Long? = null,
    @Json(name = "endTime") val endTime: Long? = null,
    @Json(name = "from") val from: OtpPlaceDto? = null,
    @Json(name = "to") val to: OtpPlaceDto? = null,
    @Json(name = "route") val route: OtpRouteDto? = null,
    @Json(name = "headsign") val headsign: String? = null,
    @Json(name = "intermediateStops") val intermediateStops: List<OtpStopNameDto>? = null,
    @Json(name = "legGeometry") val legGeometry: OtpGeometryDto? = null,
)

@JsonClass(generateAdapter = true)
data class OtpItineraryDto(
    @Json(name = "duration") val duration: Long? = null,
    @Json(name = "walkDistance") val walkDistance: Double? = null,
    @Json(name = "startTime") val startTime: Long? = null,
    @Json(name = "endTime") val endTime: Long? = null,
    @Json(name = "legs") val legs: List<OtpLegDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class OtpPlanDto(
    @Json(name = "itineraries") val itineraries: List<OtpItineraryDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class OtpPlanDataDto(
    @Json(name = "plan") val plan: OtpPlanDto? = null,
)

@JsonClass(generateAdapter = true)
data class BackendPlanResponseDto(
    @Json(name = "data") val data: OtpPlanDataDto? = null,
)

@JsonClass(generateAdapter = true)
data class SeedRouteDto(
    @Json(name = "routeId") val routeId: String,
    @Json(name = "shortName") val shortName: String,
    @Json(name = "longName") val longName: String,
    @Json(name = "routeType") val routeType: Int,
    @Json(name = "colorHex") val colorHex: String,
)

@JsonClass(generateAdapter = true)
data class SeedStopDto(
    @Json(name = "stopId") val stopId: String,
    @Json(name = "name") val name: String,
    @Json(name = "lat") val lat: Double,
    @Json(name = "lon") val lon: Double,
)

@JsonClass(generateAdapter = true)
data class SeedPatternStopDto(
    @Json(name = "stopId") val stopId: String,
    @Json(name = "offsetMin") val offsetMin: Int,
)

@JsonClass(generateAdapter = true)
data class SeedPatternDto(
    @Json(name = "routeId") val routeId: String,
    @Json(name = "directionId") val directionId: String,
    @Json(name = "headsign") val headsign: String,
    @Json(name = "shapeId") val shapeId: String,
    @Json(name = "stops") val stops: List<SeedPatternStopDto>,
    @Json(name = "departureMinutes") val departureMinutes: List<Int>,
)

@JsonClass(generateAdapter = true)
data class KaunasSeedDto(
    @Json(name = "routes") val routes: List<SeedRouteDto> = emptyList(),
    @Json(name = "stops") val stops: List<SeedStopDto> = emptyList(),
    @Json(name = "patterns") val patterns: List<SeedPatternDto> = emptyList(),
    @Json(name = "shapes") val shapes: Map<String, List<List<Double>>> = emptyMap(),
)
