package com.example.domain

import com.example.BuildConfig
import com.example.data.model.BackendPlanRequestDto
import com.example.data.model.JourneyLeg
import com.example.data.model.JourneyOption
import com.example.data.model.JourneyTimeMode
import com.example.data.model.KaunasSeedData
import com.example.data.model.LatLon
import com.example.data.model.LegMode
import com.example.data.model.PlaceLocation
import com.example.data.model.RoutePattern
import com.example.data.model.TransitStop
import com.example.data.model.VehicleMode
import com.example.data.remote.TransitApiService
import com.example.data.remote.TransitRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

class KaunasJourneyPlanner(
    private val transitRepository: TransitRepository,
    private val api: TransitApiService,
) {

    suspend fun planJourneys(
        origin: PlaceLocation,
        destination: PlaceLocation,
        timeMode: JourneyTimeMode,
        offsetMinutes: Int,
        nowMinutesOfDay: Int = currentMinutesOfDay(),
    ): List<JourneyOption> = withContext(Dispatchers.Default) {
        val backendUrl = BuildConfig.BACKEND_BASE_URL.trim()
        if (backendUrl.isNotEmpty()) {
            val proxyResult = runCatching {
                val resp = api.planViaProxy(
                    BackendPlanRequestDto(
                        fromLat = origin.latitude,
                        fromLon = origin.longitude,
                        toLat = destination.latitude,
                        toLon = destination.longitude,
                        arriveBy = timeMode == JourneyTimeMode.ARRIVAL,
                    ),
                )
                mapOtpItineraries(resp, origin, destination)
            }.getOrNull()
            if (!proxyResult.isNullOrEmpty()) {
                return@withContext proxyResult
            }
        }

        val seed = transitRepository.getSeedData()
        val delays = transitRepository.getCurrentDelaySecondsMap()
        planOnSeed(
            seed = seed,
            delaysByStopId = delays,
            origin = origin,
            destination = destination,
            timeMode = timeMode,
            offsetMinutes = offsetMinutes,
            nowMinutesOfDay = nowMinutesOfDay,
        )
    }

    fun planOnSeed(
        seed: KaunasSeedData,
        delaysByStopId: Map<String, Int>,
        origin: PlaceLocation,
        destination: PlaceLocation,
        timeMode: JourneyTimeMode,
        offsetMinutes: Int,
        nowMinutesOfDay: Int,
    ): List<JourneyOption> {
        val targetMin = (nowMinutesOfDay + offsetMinutes).coerceIn(0, 1439)
        val originStops = nearestStops(seed.stops, origin.latitude, origin.longitude, maxMeters = 1400.0, limit = 8)
        val destStops = nearestStops(seed.stops, destination.latitude, destination.longitude, maxMeters = 1400.0, limit = 8)
        val originStopSet = originStops.associateBy { it.first.stopId }
        val destStopSet = destStops.associateBy { it.first.stopId }

        val candidates = mutableListOf<JourneyOption>()

        // 1. Direct transit routes
        for (pattern in seed.patterns) {
            val route = seed.routesById[pattern.routeId] ?: continue
            var bestBoardIdx = -1
            var bestBoardWalk = Double.MAX_VALUE
            var bestAlightIdx = -1
            var bestAlightWalk = Double.MAX_VALUE

            pattern.stops.forEachIndexed { idx, ps ->
                originStopSet[ps.stopId]?.let { (_, dist) ->
                    if (dist < bestBoardWalk) {
                        bestBoardWalk = dist
                        bestBoardIdx = idx
                    }
                }
                destStopSet[ps.stopId]?.let { (_, dist) ->
                    if (dist < bestAlightWalk) {
                        bestAlightWalk = dist
                        bestAlightIdx = idx
                    }
                }
            }

            if (bestBoardIdx >= 0 && bestAlightIdx > bestBoardIdx) {
                buildDirectJourney(
                    seed = seed,
                    pattern = pattern,
                    boardIdx = bestBoardIdx,
                    alightIdx = bestAlightIdx,
                    walkStartMeters = bestBoardWalk.roundToInt(),
                    walkEndMeters = bestAlightWalk.roundToInt(),
                    origin = origin,
                    destination = destination,
                    targetMin = targetMin,
                    timeMode = timeMode,
                    nowMinutesOfDay = nowMinutesOfDay,
                    delaysByStopId = delaysByStopId,
                    routeColorHex = routeColorForMode(route.mode),
                    routeShortName = route.shortName,
                    routeMode = route.mode,
                )?.let { candidates += it }
            }
        }

        // 2. Single-transfer journeys if we have fewer than 4 direct options
        if (candidates.size < 4 && originStops.isNotEmpty() && destStops.isNotEmpty()) {
            val firstHopPatterns = seed.patterns.mapNotNull { pattern ->
                val boardIdx = pattern.stops.indexOfFirst { it.stopId in originStopSet }
                if (boardIdx >= 0 && boardIdx < pattern.stops.lastIndex) pattern to boardIdx else null
            }.take(16)

            val secondHopPatterns = seed.patterns.mapNotNull { pattern ->
                val alightIdx = pattern.stops.indexOfLast { it.stopId in destStopSet }
                if (alightIdx > 0) pattern to alightIdx else null
            }.take(16)

            outer@ for ((p1, b1) in firstHopPatterns) {
                val r1 = seed.routesById[p1.routeId] ?: continue
                for ((p2, a2) in secondHopPatterns) {
                    if (p1.routeId == p2.routeId) continue
                    val r2 = seed.routesById[p2.routeId] ?: continue

                    // Find closest transfer pair between p1 stops after b1 and p2 stops before a2
                    var bestT1 = -1
                    var bestT2 = -1
                    var bestTransferDist = 350.0
                    for (i1 in (b1 + 1) until p1.stops.size) {
                        val s1 = seed.stopsById[p1.stops[i1].stopId] ?: continue
                        for (i2 in 0 until a2) {
                            val s2 = seed.stopsById[p2.stops[i2].stopId] ?: continue
                            val d = TransitRepository.haversineMeters(s1.latitude, s1.longitude, s2.latitude, s2.longitude)
                            if (d < bestTransferDist) {
                                bestTransferDist = d
                                bestT1 = i1
                                bestT2 = i2
                            }
                        }
                    }

                    if (bestT1 > b1 && bestT2 >= 0 && a2 > bestT2) {
                        val walk1 = originStopSet[p1.stops[b1].stopId]?.second?.roundToInt() ?: 150
                        val walk2 = destStopSet[p2.stops[a2].stopId]?.second?.roundToInt() ?: 150
                        buildTransferJourney(
                            seed = seed,
                            p1 = p1,
                            b1 = b1,
                            t1 = bestT1,
                            p2 = p2,
                            t2 = bestT2,
                            a2 = a2,
                            walkStartM = walk1,
                            walkTransferM = bestTransferDist.roundToInt(),
                            walkEndM = walk2,
                            origin = origin,
                            destination = destination,
                            targetMin = targetMin,
                            nowMinutesOfDay = nowMinutesOfDay,
                            delaysByStopId = delaysByStopId,
                            r1Short = r1.shortName,
                            r1Mode = r1.mode,
                            r2Short = r2.shortName,
                            r2Mode = r2.mode,
                        )?.let {
                            candidates += it
                            if (candidates.size >= 8) break@outer
                        }
                    }
                }
            }
        }

        // 3. Direct walk fallback if origin & destination are close (< 1800m) or no transit matched
        val directWalkDist = TransitRepository.haversineMeters(
            origin.latitude,
            origin.longitude,
            destination.latitude,
            destination.longitude,
        ).roundToInt()
        if (directWalkDist in 1..1800 || candidates.isEmpty()) {
            val walkMin = (directWalkDist / 78.0).roundToInt().coerceAtLeast(2)
            val depMin = targetMin
            val arrMin = (depMin + walkMin) % 1440
            candidates += JourneyOption(
                id = "walk_${origin.name}_${destination.name}",
                arrivesInMin = (arrMin - nowMinutesOfDay).let { if (it < 0) it + 1440 else it }.coerceAtLeast(walkMin),
                leavesAtText = formatMinutes(depMin),
                arrivesAtText = formatMinutes(arrMin),
                totalDurationMin = walkMin,
                walkMeters = directWalkDist.coerceAtLeast(50),
                transfersCount = 0,
                isLive = false,
                legs = listOf(
                    JourneyLeg(
                        mode = LegMode.WALK,
                        lineShortName = "WALK",
                        headsign = destination.name,
                        boardStopName = origin.name,
                        alightStopName = destination.name,
                        durationMin = walkMin,
                        walkMeters = directWalkDist.coerceAtLeast(50),
                        stopsCount = 0,
                        departureTimeText = formatMinutes(depMin),
                        arrivalTimeText = formatMinutes(arrMin),
                        routeColorHex = "9B70D5",
                        isLive = false,
                        polylinePoints = listOf(
                            LatLon(origin.latitude, origin.longitude),
                            LatLon(destination.latitude, destination.longitude),
                        ),
                    ),
                ),
                routeSummary = "Walk • ${walkMin} min",
            )
        }

        return candidates
            .distinctBy { option -> option.legs.joinToString("-") { "${it.mode}:${it.lineShortName}:${it.boardStopName}" } }
            .sortedWith(compareBy<JourneyOption> { it.transfersCount }.thenBy { it.arrivesInMin })
            .take(5)
    }

    private fun buildDirectJourney(
        seed: KaunasSeedData,
        pattern: RoutePattern,
        boardIdx: Int,
        alightIdx: Int,
        walkStartMeters: Int,
        walkEndMeters: Int,
        origin: PlaceLocation,
        destination: PlaceLocation,
        targetMin: Int,
        timeMode: JourneyTimeMode,
        nowMinutesOfDay: Int,
        delaysByStopId: Map<String, Int>,
        routeColorHex: String,
        routeShortName: String,
        routeMode: VehicleMode,
    ): JourneyOption? {
        val boardStopOff = pattern.stops[boardIdx]
        val alightStopOff = pattern.stops[alightIdx]
        val boardStop = seed.stopsById[boardStopOff.stopId] ?: return null
        val alightStop = seed.stopsById[alightStopOff.stopId] ?: return null

        val walkStartMin = (walkStartMeters / 78.0).roundToInt().coerceAtLeast(if (walkStartMeters > 40) 1 else 0)
        val walkEndMin = (walkEndMeters / 78.0).roundToInt().coerceAtLeast(if (walkEndMeters > 40) 1 else 0)
        val rideMin = (alightStopOff.offsetMin - boardStopOff.offsetMin).coerceAtLeast(2)

        val delaySec = delaysByStopId[boardStop.stopId]
        val delayMin = (delaySec ?: 0) / 60

        val tripDepAtOrigin = if (timeMode == JourneyTimeMode.DEPARTURE) {
            pattern.departureMinutes.firstOrNull { (it + boardStopOff.offsetMin + delayMin) >= (targetMin + walkStartMin) }
                ?: pattern.departureMinutes.firstOrNull()
                ?: return null
        } else {
            pattern.departureMinutes.lastOrNull { (it + alightStopOff.offsetMin + delayMin + walkEndMin) <= targetMin }
                ?: pattern.departureMinutes.firstOrNull()
                ?: return null
        }

        val boardAtMin = (tripDepAtOrigin + boardStopOff.offsetMin + delayMin).coerceIn(0, 1439)
        val alightAtMin = (boardAtMin + rideMin) % 1440
        val leaveHomeMin = (boardAtMin - walkStartMin).let { if (it < 0) it + 1440 else it }
        val arriveDestMin = (alightAtMin + walkEndMin) % 1440

        val totalMin = (walkStartMin + rideMin + walkEndMin).coerceAtLeast(3)
        val arrivesInMin = (arriveDestMin - nowMinutesOfDay).let { if (it < 0) it + 1440 else it }.coerceAtLeast(totalMin)

        val legs = mutableListOf<JourneyLeg>()
        if (walkStartMeters > 40) {
            legs += JourneyLeg(
                mode = LegMode.WALK,
                lineShortName = "WALK",
                headsign = boardStop.name,
                boardStopName = origin.name,
                alightStopName = boardStop.name,
                durationMin = walkStartMin.coerceAtLeast(1),
                walkMeters = walkStartMeters,
                stopsCount = 0,
                departureTimeText = formatMinutes(leaveHomeMin),
                arrivalTimeText = formatMinutes(boardAtMin),
                routeColorHex = "9B70D5",
                isLive = false,
                polylinePoints = listOf(
                    LatLon(origin.latitude, origin.longitude),
                    LatLon(boardStop.latitude, boardStop.longitude),
                ),
            )
        }

        val transitPoints = slicePatternPolyline(seed, pattern, boardIdx, alightIdx)
        legs += JourneyLeg(
            mode = if (routeMode == VehicleMode.TROLLEYBUS) LegMode.TROLLEYBUS else LegMode.BUS,
            lineShortName = routeShortName,
            headsign = pattern.headsign,
            boardStopName = boardStop.name,
            alightStopName = alightStop.name,
            durationMin = rideMin,
            walkMeters = 0,
            stopsCount = (alightIdx - boardIdx).coerceAtLeast(1),
            departureTimeText = formatMinutes(boardAtMin),
            arrivalTimeText = formatMinutes(alightAtMin),
            routeColorHex = routeColorHex,
            isLive = delaySec != null,
            polylinePoints = transitPoints,
        )

        if (walkEndMeters > 40) {
            legs += JourneyLeg(
                mode = LegMode.WALK,
                lineShortName = "WALK",
                headsign = destination.name,
                boardStopName = alightStop.name,
                alightStopName = destination.name,
                durationMin = walkEndMin.coerceAtLeast(1),
                walkMeters = walkEndMeters,
                stopsCount = 0,
                departureTimeText = formatMinutes(alightAtMin),
                arrivalTimeText = formatMinutes(arriveDestMin),
                routeColorHex = "9B70D5",
                isLive = false,
                polylinePoints = listOf(
                    LatLon(alightStop.latitude, alightStop.longitude),
                    LatLon(destination.latitude, destination.longitude),
                ),
            )
        }

        val modeLabel = if (routeMode == VehicleMode.TROLLEYBUS) "Trolleybus" else "Bus"
        return JourneyOption(
            id = "direct_${pattern.routeId}_${boardIdx}_${alightIdx}",
            arrivesInMin = arrivesInMin,
            leavesAtText = formatMinutes(leaveHomeMin),
            arrivesAtText = formatMinutes(arriveDestMin),
            totalDurationMin = totalMin,
            walkMeters = walkStartMeters + walkEndMeters,
            transfersCount = 0,
            isLive = delaySec != null,
            legs = legs,
            routeSummary = "$modeLabel $routeShortName • ${totalMin} min",
        )
    }

    private fun buildTransferJourney(
        seed: KaunasSeedData,
        p1: RoutePattern,
        b1: Int,
        t1: Int,
        p2: RoutePattern,
        t2: Int,
        a2: Int,
        walkStartM: Int,
        walkTransferM: Int,
        walkEndM: Int,
        origin: PlaceLocation,
        destination: PlaceLocation,
        targetMin: Int,
        nowMinutesOfDay: Int,
        delaysByStopId: Map<String, Int>,
        r1Short: String,
        r1Mode: VehicleMode,
        r2Short: String,
        r2Mode: VehicleMode,
    ): JourneyOption? {
        val board1 = seed.stopsById[p1.stops[b1].stopId] ?: return null
        val alight1 = seed.stopsById[p1.stops[t1].stopId] ?: return null
        val board2 = seed.stopsById[p2.stops[t2].stopId] ?: return null
        val alight2 = seed.stopsById[p2.stops[a2].stopId] ?: return null

        val walk1Min = (walkStartM / 78.0).roundToInt().coerceAtLeast(if (walkStartM > 40) 1 else 0)
        val walkXMin = (walkTransferM / 78.0).roundToInt().coerceAtLeast(2)
        val walk2Min = (walkEndM / 78.0).roundToInt().coerceAtLeast(if (walkEndM > 40) 1 else 0)

        val ride1Min = (p1.stops[t1].offsetMin - p1.stops[b1].offsetMin).coerceAtLeast(2)
        val ride2Min = (p2.stops[a2].offsetMin - p2.stops[t2].offsetMin).coerceAtLeast(2)

        val trip1Dep = p1.departureMinutes.firstOrNull { (it + p1.stops[b1].offsetMin) >= (targetMin + walk1Min) }
            ?: p1.departureMinutes.firstOrNull()
            ?: return null
        val board1At = (trip1Dep + p1.stops[b1].offsetMin) % 1440
        val alight1At = (board1At + ride1Min) % 1440

        val trip2Dep = p2.departureMinutes.firstOrNull { (it + p2.stops[t2].offsetMin) >= (alight1At + walkXMin) }
            ?: return null
        val board2At = (trip2Dep + p2.stops[t2].offsetMin) % 1440
        val waitMin = (board2At - alight1At - walkXMin).coerceIn(0, 35)
        val alight2At = (board2At + ride2Min) % 1440

        val leaveHomeMin = (board1At - walk1Min).let { if (it < 0) it + 1440 else it }
        val arriveDestMin = (alight2At + walk2Min) % 1440
        val totalMin = walk1Min + ride1Min + walkXMin + waitMin + ride2Min + walk2Min
        val arrivesInMin = (arriveDestMin - nowMinutesOfDay).let { if (it < 0) it + 1440 else it }.coerceAtLeast(totalMin)

        val isLive = delaysByStopId.containsKey(board1.stopId) || delaysByStopId.containsKey(board2.stopId)

        val legs = mutableListOf<JourneyLeg>()
        if (walkStartM > 40) {
            legs += JourneyLeg(
                mode = LegMode.WALK,
                lineShortName = "WALK",
                headsign = board1.name,
                boardStopName = origin.name,
                alightStopName = board1.name,
                durationMin = walk1Min.coerceAtLeast(1),
                walkMeters = walkStartM,
                stopsCount = 0,
                departureTimeText = formatMinutes(leaveHomeMin),
                arrivalTimeText = formatMinutes(board1At),
                routeColorHex = "9B70D5",
                isLive = false,
                polylinePoints = listOf(LatLon(origin.latitude, origin.longitude), LatLon(board1.latitude, board1.longitude)),
            )
        }
        legs += JourneyLeg(
            mode = if (r1Mode == VehicleMode.TROLLEYBUS) LegMode.TROLLEYBUS else LegMode.BUS,
            lineShortName = r1Short,
            headsign = p1.headsign,
            boardStopName = board1.name,
            alightStopName = alight1.name,
            durationMin = ride1Min,
            walkMeters = 0,
            stopsCount = (t1 - b1).coerceAtLeast(1),
            departureTimeText = formatMinutes(board1At),
            arrivalTimeText = formatMinutes(alight1At),
            routeColorHex = routeColorForMode(r1Mode),
            isLive = delaysByStopId.containsKey(board1.stopId),
            polylinePoints = slicePatternPolyline(seed, p1, b1, t1),
        )
        legs += JourneyLeg(
            mode = LegMode.WALK,
            lineShortName = "WALK",
            headsign = board2.name,
            boardStopName = alight1.name,
            alightStopName = board2.name,
            durationMin = (walkXMin + waitMin).coerceAtLeast(2),
            walkMeters = walkTransferM,
            stopsCount = 0,
            departureTimeText = formatMinutes(alight1At),
            arrivalTimeText = formatMinutes(board2At),
            routeColorHex = "9B70D5",
            isLive = false,
            polylinePoints = listOf(LatLon(alight1.latitude, alight1.longitude), LatLon(board2.latitude, board2.longitude)),
        )
        legs += JourneyLeg(
            mode = if (r2Mode == VehicleMode.TROLLEYBUS) LegMode.TROLLEYBUS else LegMode.BUS,
            lineShortName = r2Short,
            headsign = p2.headsign,
            boardStopName = board2.name,
            alightStopName = alight2.name,
            durationMin = ride2Min,
            walkMeters = 0,
            stopsCount = (a2 - t2).coerceAtLeast(1),
            departureTimeText = formatMinutes(board2At),
            arrivalTimeText = formatMinutes(alight2At),
            routeColorHex = routeColorForMode(r2Mode),
            isLive = delaysByStopId.containsKey(board2.stopId),
            polylinePoints = slicePatternPolyline(seed, p2, t2, a2),
        )
        if (walkEndM > 40) {
            legs += JourneyLeg(
                mode = LegMode.WALK,
                lineShortName = "WALK",
                headsign = destination.name,
                boardStopName = alight2.name,
                alightStopName = destination.name,
                durationMin = walk2Min.coerceAtLeast(1),
                walkMeters = walkEndM,
                stopsCount = 0,
                departureTimeText = formatMinutes(alight2At),
                arrivalTimeText = formatMinutes(arriveDestMin),
                routeColorHex = "9B70D5",
                isLive = false,
                polylinePoints = listOf(LatLon(alight2.latitude, alight2.longitude), LatLon(destination.latitude, destination.longitude)),
            )
        }

        return JourneyOption(
            id = "xfer_${p1.routeId}_${p2.routeId}_${b1}_${a2}",
            arrivesInMin = arrivesInMin,
            leavesAtText = formatMinutes(leaveHomeMin),
            arrivesAtText = formatMinutes(arriveDestMin),
            totalDurationMin = totalMin,
            walkMeters = walkStartM + walkTransferM + walkEndM,
            transfersCount = 1,
            isLive = isLive,
            legs = legs,
            routeSummary = "$r1Short → $r2Short • ${totalMin} min",
        )
    }

    private fun slicePatternPolyline(
        seed: KaunasSeedData,
        pattern: RoutePattern,
        startIdx: Int,
        endIdx: Int,
    ): List<LatLon> {
        val stopCoords = (startIdx..endIdx).mapNotNull { idx ->
            val st = seed.stopsById[pattern.stops[idx].stopId] ?: return@mapNotNull null
            LatLon(st.latitude, st.longitude)
        }
        val fullShape = seed.shapes[pattern.shapeId]
        if (fullShape.isNullOrEmpty() || stopCoords.size < 2) return stopCoords

        val firstStop = stopCoords.first()
        val lastStop = stopCoords.last()
        val startShapeIdx = fullShape.indices.minByOrNull {
            TransitRepository.haversineMeters(firstStop.lat, firstStop.lon, fullShape[it].lat, fullShape[it].lon)
        } ?: 0
        val endShapeIdx = fullShape.indices.minByOrNull {
            TransitRepository.haversineMeters(lastStop.lat, lastStop.lon, fullShape[it].lat, fullShape[it].lon)
        } ?: fullShape.lastIndex

        return if (endShapeIdx > startShapeIdx) {
            fullShape.subList(startShapeIdx, endShapeIdx + 1)
        } else {
            stopCoords
        }
    }

    private fun nearestStops(
        stops: List<TransitStop>,
        lat: Double,
        lon: Double,
        maxMeters: Double,
        limit: Int,
    ): List<Pair<TransitStop, Double>> {
        return stops
            .map { it to TransitRepository.haversineMeters(lat, lon, it.latitude, it.longitude) }
            .filter { it.second <= maxMeters }
            .sortedBy { it.second }
            .take(limit)
    }

    private fun mapOtpItineraries(
        response: com.example.data.model.BackendPlanResponseDto,
        origin: PlaceLocation,
        destination: PlaceLocation,
    ): List<JourneyOption> {
        val itineraries = response.data?.plan?.itineraries.orEmpty()
        val nowMs = System.currentTimeMillis()
        return itineraries.mapIndexed { idx, it ->
            val totalMin = ((it.duration ?: 600L) / 60L).toInt().coerceAtLeast(1)
            val startMs = it.startTime ?: nowMs
            val endMs = it.endTime ?: (nowMs + totalMin * 60_000L)
            val arrivesInMin = ((endMs - nowMs) / 60_000L).toInt().coerceAtLeast(totalMin)
            val legs = it.legs.map { leg ->
                val mode = when (leg.mode?.uppercase()) {
                    "WALK" -> LegMode.WALK
                    "TRAM", "TROLLEYBUS" -> LegMode.TROLLEYBUS
                    else -> LegMode.BUS
                }
                val color = leg.route?.color?.takeIf { c -> c.isNotBlank() }
                    ?: if (mode == LegMode.TROLLEYBUS) "34B883" else if (mode == LegMode.WALK) "9B70D5" else "48A8E8"
                JourneyLeg(
                    mode = mode,
                    lineShortName = leg.route?.shortName ?: leg.mode ?: "BUS",
                    headsign = leg.headsign ?: destination.name,
                    boardStopName = leg.from?.name ?: origin.name,
                    alightStopName = leg.to?.name ?: destination.name,
                    durationMin = ((leg.duration ?: 60.0) / 60.0).roundToInt().coerceAtLeast(1),
                    walkMeters = if (mode == LegMode.WALK) (leg.distance ?: 0.0).roundToInt() else 0,
                    stopsCount = (leg.intermediateStops?.size ?: 0) + 1,
                    departureTimeText = formatEpochMs(leg.startTime ?: startMs),
                    arrivalTimeText = formatEpochMs(leg.endTime ?: endMs),
                    routeColorHex = color,
                    isLive = leg.realTime == true,
                    polylinePoints = decodePolyline(leg.legGeometry?.points),
                )
            }
            val transitLegs = legs.filter { it.mode != LegMode.WALK }
            JourneyOption(
                id = "otp_$idx",
                arrivesInMin = arrivesInMin,
                leavesAtText = formatEpochMs(startMs),
                arrivesAtText = formatEpochMs(endMs),
                totalDurationMin = totalMin,
                walkMeters = (it.walkDistance ?: 0.0).roundToInt(),
                transfersCount = (transitLegs.size - 1).coerceAtLeast(0),
                isLive = legs.any { l -> l.isLive },
                legs = legs,
                routeSummary = transitLegs.joinToString(" → ") { l -> l.lineShortName }.ifEmpty { "Walk" } + " • $totalMin min",
            )
        }
    }

    private fun decodePolyline(encoded: String?): List<LatLon> {
        if (encoded.isNullOrBlank()) return emptyList()
        val poly = mutableListOf<LatLon>()
        var index = 0
        var lat = 0
        var lng = 0
        while (index < encoded.length) {
            var b: Int
            var shift = 0
            var result = 0
            do {
                b = encoded[index++].code - 63
                result = result or ((b and 0x1f) shl shift)
                shift += 5
            } while (b >= 0x20 && index < encoded.length)
            lat += if (result and 1 != 0) (result shr 1).inv() else result shr 1

            shift = 0
            result = 0
            do {
                if (index >= encoded.length) break
                b = encoded[index++].code - 63
                result = result or ((b and 0x1f) shl shift)
                shift += 5
            } while (b >= 0x20 && index < encoded.length)
            lng += if (result and 1 != 0) (result shr 1).inv() else result shr 1
            poly.add(LatLon(lat / 1E5, lng / 1E5))
        }
        return poly
    }

    private fun routeColorForMode(mode: VehicleMode): String =
        if (mode == VehicleMode.TROLLEYBUS) "34B883" else "48A8E8"

    companion object {
        fun currentMinutesOfDay(): Int {
            val cal = Calendar.getInstance()
            return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        }

        fun formatMinutes(minutesOfDay: Int): String {
            val m = ((minutesOfDay % 1440) + 1440) % 1440
            return String.format(Locale.US, "%02d:%02d", m / 60, m % 60)
        }

        private fun formatEpochMs(epochMs: Long): String {
            val cal = Calendar.getInstance().apply { timeInMillis = epochMs }
            return String.format(Locale.US, "%02d:%02d", cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
        }
    }
}
