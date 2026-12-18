package com.example.data.local

import android.content.Context
import com.example.data.model.KaunasSeedData
import com.example.data.model.KaunasSeedDto
import com.example.data.model.LatLon
import com.example.data.model.PatternStopOffset
import com.example.data.model.RoutePattern
import com.example.data.model.TransitRoute
import com.example.data.model.TransitStop
import com.example.data.model.VehicleMode
import com.squareup.moshi.Moshi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class KaunasSeedLoader(
    private val context: Context,
    private val moshi: Moshi,
    private val database: KaunasGoDatabase,
) {
    private val mutex = Mutex()
    @Volatile
    private var cachedSeed: KaunasSeedData? = null

    suspend fun loadSeedAndPopulateRoom(): KaunasSeedData {
        cachedSeed?.let { return it }
        return mutex.withLock {
            cachedSeed?.let { return@withLock it }
            withContext(Dispatchers.IO) {
                val jsonText = context.assets.open("kaunas_gtfs_seed.json")
                    .bufferedReader()
                    .use { it.readText() }
                val adapter = moshi.adapter(KaunasSeedDto::class.java)
                val dto = adapter.fromJson(jsonText)
                    ?: error("Failed to parse kaunas_gtfs_seed.json")

                val routes = dto.routes.map { r ->
                    TransitRoute(
                        routeId = r.routeId,
                        shortName = r.shortName,
                        longName = r.longName,
                        mode = if (r.routeType == 11) VehicleMode.TROLLEYBUS else VehicleMode.BUS,
                        colorHex = r.colorHex,
                    )
                }
                val stops = dto.stops.map { s ->
                    com.example.domain.BilingualPlaceCatalog.enrichStop(
                        TransitStop(
                            stopId = s.stopId,
                            name = s.name,
                            latitude = s.lat,
                            longitude = s.lon,
                        ),
                    )
                }
                val patterns = dto.patterns.map { p ->
                    RoutePattern(
                        routeId = p.routeId,
                        directionId = p.directionId,
                        headsign = p.headsign,
                        shapeId = p.shapeId,
                        stops = p.stops.map { PatternStopOffset(it.stopId, it.offsetMin) },
                        departureMinutes = p.departureMinutes,
                    )
                }
                val shapes = dto.shapes.mapValues { (_, coords) ->
                    coords.mapNotNull { pair ->
                        if (pair.size >= 2) LatLon(pair[0], pair[1]) else null
                    }
                }

                if (database.stopDao().countStops() == 0) {
                    database.stopDao().insertAll(
                        stops.map { StopEntity(it.stopId, it.name, it.latitude, it.longitude) },
                    )
                }
                if (database.routeDao().countRoutes() == 0) {
                    database.routeDao().insertAll(
                        dto.routes.map { RouteEntity(it.routeId, it.shortName, it.longName, it.routeType, it.colorHex) },
                    )
                }

                KaunasSeedData(
                    routes = routes,
                    routesById = routes.associateBy { it.routeId },
                    stops = stops,
                    stopsById = stops.associateBy { it.stopId },
                    patterns = patterns,
                    shapes = shapes,
                ).also { cachedSeed = it }
            }
        }
    }
}
