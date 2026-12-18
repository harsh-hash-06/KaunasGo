package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.KaunasGoDatabase
import com.example.data.local.KaunasSeedLoader
import com.example.data.local.UserPreferencesStore
import com.example.data.model.JourneyTimeMode
import com.example.data.model.KaunasSeedData
import com.example.data.model.LatLon
import com.example.data.model.LegMode
import com.example.data.model.LiveVehicle
import com.example.data.model.MapFilterCategory
import com.example.data.model.PatternStopOffset
import com.example.data.model.PlaceLocation
import com.example.data.model.RoadAlertItem
import com.example.data.model.RoadAlertType
import com.example.data.model.RoutePattern
import com.example.data.model.TransitRoute
import com.example.data.model.TransitStop
import com.example.data.model.VehicleMode
import com.example.data.remote.AuthTokenInterceptor
import com.example.data.remote.RequestBudgetTracker
import com.example.data.remote.TransitApiService
import com.example.data.remote.TransitRepository
import com.example.domain.KaunasJourneyPlanner
import com.example.ui.MainViewModel
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class JourneyPlannerAndFilterTest {

    @Test
    fun planOnSeed_findsDirectTransitRouteAndCalculatesMetrics() {
        val stops = listOf(
            TransitStop("62_1", "Kauno pilis", 54.8989, 23.8856),
            TransitStop("62_2", "Soboras", 54.8969, 23.9212),
            TransitStop("62_3", "Geležinkelio stotis", 54.8871, 23.9293),
        )
        val routes = listOf(
            TransitRoute("62_10212", "5", "Petrašiūnai - Kėdainių g.", VehicleMode.TROLLEYBUS, "008000"),
        )
        val patterns = listOf(
            RoutePattern(
                routeId = "62_10212",
                directionId = "0",
                headsign = "Geležinkelio stotis",
                shapeId = "s1",
                stops = listOf(
                    PatternStopOffset("62_1", 0),
                    PatternStopOffset("62_2", 6),
                    PatternStopOffset("62_3", 11),
                ),
                departureMinutes = listOf(480, 500, 520, 540),
            ),
        )
        val seed = KaunasSeedData(
            routes = routes,
            routesById = routes.associateBy { it.routeId },
            stops = stops,
            stopsById = stops.associateBy { it.stopId },
            patterns = patterns,
            shapes = mapOf("s1" to stops.map { LatLon(it.latitude, it.longitude) }),
        )

        val context = ApplicationProvider.getApplicationContext<Context>()
        if (com.google.firebase.FirebaseApp.getApps(context).isEmpty()) {
            com.google.firebase.FirebaseApp.initializeApp(context)
        }
        val db = Room.inMemoryDatabaseBuilder(context, KaunasGoDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        val prefs = UserPreferencesStore(context)
        val tracker = RequestBudgetTracker(prefs)
        val api = retrofit2.Retrofit.Builder().baseUrl("https://www.visimarsrutai.lt/").build()
            .create(TransitApiService::class.java)
        val auth = com.google.firebase.auth.FirebaseAuth.getInstance()
        val repo = TransitRepository(api, KaunasSeedLoader(context, moshi, db), db, tracker, auth)
        val planner = KaunasJourneyPlanner(repo, api)

        val options = planner.planOnSeed(
            seed = seed,
            delaysByStopId = mapOf("62_1" to 60),
            origin = PlaceLocation("Kauno pilis", "", 54.8990, 23.8858),
            destination = PlaceLocation("Geležinkelio stotis", "", 54.8872, 23.9295),
            timeMode = JourneyTimeMode.DEPARTURE,
            offsetMinutes = 0,
            nowMinutesOfDay = 490,
        )

        assertTrue(options.isNotEmpty())
        val first = options.first()
        assertEquals(0, first.transfersCount)
        assertTrue(first.isLive)
        assertTrue(first.legs.any { it.mode == LegMode.TROLLEYBUS && it.lineShortName == "5" })
        db.close()
    }

    @Test
    fun filterVehiclesAndAlerts_respectsModeAndSearchQuery() {
        val vehicles = listOf(
            LiveVehicle("e1", "v1", "62_1", "5", "Petrašiūnai", VehicleMode.TROLLEYBUS, "K1", "s1", 54.9, 23.9, 0.0, 20.0, 1L, null, "008000"),
            LiveVehicle("e2", "v2", "62_2", "29", "Oro uostas", VehicleMode.BUS, "K2", "s2", 54.91, 23.91, 0.0, 30.0, 1L, null, "DC3131"),
        )
        val alerts = listOf(
            RoadAlertItem("w1", RoadAlertType.WEATHER_STATION, "Kaunas A1", "A1", "Ice", 54.93, 23.95),
            RoadAlertItem("r1", RoadAlertType.RESTRICTION, "Savanoriu pr.", "WORK", "Lane closed", 54.91, 23.92),
        )

        val onlyTrolley = MainViewModel.filterVehiclesList(vehicles, MapFilterCategory.TROLLEYBUS, "")
        assertEquals(1, onlyTrolley.size)
        assertEquals("5", onlyTrolley.first().routeShortName)

        val queryBus = MainViewModel.filterVehiclesList(vehicles, MapFilterCategory.ALL, "oro")
        assertEquals(1, queryBus.size)
        assertEquals("29", queryBus.first().routeShortName)

        val weatherOnly = MainViewModel.filterAlertsList(alerts, MapFilterCategory.WEATHER, "")
        assertEquals(1, weatherOnly.size)
        assertEquals("w1", weatherOnly.first().id)

        val restrictionsOnly = MainViewModel.filterAlertsList(alerts, MapFilterCategory.RESTRICTIONS, "")
        assertEquals(1, restrictionsOnly.size)
        assertEquals("r1", restrictionsOnly.first().id)
    }

    @Test
    fun requestBudgetTracker_enforcesAdaptiveTtlAndCircuitBreaker() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = UserPreferencesStore(context)
        val tracker = RequestBudgetTracker(prefs, dailyCap = 10)

        assertTrue(tracker.tryReserveSlot("vehicles", 60_000L, force = false, nowMs = 1_000_000L))
        repeat(7) {
            assertTrue(tracker.tryReserveSlot("vehicles", 60_000L, force = true, nowMs = 1_000_000L + (it + 1) * 20_000L))
            tracker.recordSuccess("vehicles", "etag1", null, nowMs = 1_000_000L + (it + 1) * 20_000L)
        }
        // At 80% budget (8 reserved slots out of 10), TTL doubles from 60s to 120s
        assertEquals(120_000L, tracker.effectiveTtlMs(60_000L))

        // Exhaust budget (remaining 2 slots)
        repeat(2) {
            assertTrue(tracker.tryReserveSlot("vehicles", 60_000L, force = true, nowMs = 1_200_000L + it * 20_000L))
            tracker.recordFailure("vehicles", nowMs = 1_200_000L + it * 20_000L)
        }
        assertTrue(tracker.isBudgetExhausted())
        assertFalse(tracker.tryReserveSlot("vehicles", 60_000L, force = true, nowMs = 2_000_000L))
        assertFalse(tracker.tryReserveSlot("vehicles", 60_000L, force = false, nowMs = 2_000_000L))
    }

    @Test
    fun requestBudgetTracker_atomicReservationPreventsConcurrentOverBudget() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = UserPreferencesStore(context)
        val tracker = RequestBudgetTracker(prefs, dailyCap = 2)

        // Reserve slot 1 of 2
        assertTrue(tracker.tryReserveSlot("feed1", 60_000L, force = false, nowMs = 1000L))
        assertEquals(1, tracker.pollsToday.value)

        // Launch two concurrent attempts for the final remaining slot
        val d1 = async(Dispatchers.Default) { tracker.tryReserveSlot("feed2", 60_000L, force = true, nowMs = 1000L) }
        val d2 = async(Dispatchers.Default) { tracker.tryReserveSlot("feed3", 60_000L, force = true, nowMs = 1000L) }
        val r1 = d1.await()
        val r2 = d2.await()

        // Exactly one concurrent attempt must succeed and one must fail
        assertTrue(r1 || r2)
        assertFalse(r1 && r2)
        assertEquals(2, tracker.pollsToday.value)
        assertTrue(tracker.isBudgetExhausted())

        // Normal and forced requests at cap must both return false
        assertFalse(tracker.tryReserveSlot("feed4", 60_000L, force = false, nowMs = 2000L))
        assertFalse(tracker.tryReserveSlot("feed5", 60_000L, force = true, nowMs = 2000L))
        assertEquals(2, tracker.pollsToday.value)
    }

    @Test
    fun requestBudgetTracker_handlesHttp304AndFailuresWithoutOverCap() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = UserPreferencesStore(context)
        val tracker = RequestBudgetTracker(prefs, dailyCap = 2)

        assertEquals(0, tracker.pollsToday.value)
        assertTrue(tracker.tryReserveSlot("vehicles", 60_000L, force = false, nowMs = 1000L))
        assertEquals(1, tracker.pollsToday.value)

        // HTTP 304 recording metadata updates without double-incrementing
        tracker.recordSuccess("vehicles", "etag304", "Mon, 17 Dec 2026 00:00:00 GMT", nowMs = 1000L)
        assertEquals(1, tracker.pollsToday.value)
        val meta = tracker.getMeta("vehicles")
        assertEquals("etag304", meta.etag)

        // Reserve 2nd slot and simulate failed request
        assertTrue(tracker.tryReserveSlot("vehicles", 60_000L, force = true, nowMs = 20_000L))
        assertEquals(2, tracker.pollsToday.value)
        tracker.recordFailure("vehicles", nowMs = 20_000L)
        assertEquals(2, tracker.pollsToday.value)

        // Cap reached, no further reservations permitted
        assertFalse(tracker.tryReserveSlot("vehicles", 60_000L, force = true, nowMs = 30_000L))
        assertEquals(2, tracker.pollsToday.value)
    }

    @Test
    fun authTokenInterceptor_rejectsUnauthenticatedBackendRequestsWhenBackendUrlConfigured() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        if (com.google.firebase.FirebaseApp.getApps(context).isEmpty()) {
            com.google.firebase.FirebaseApp.initializeApp(context)
        }
        val mockAuth = com.google.firebase.auth.FirebaseAuth.getInstance()

        // Ensure no authenticated user to test the auth-required security gate.
        try {
            mockAuth.signOut()
        } catch (e: Exception) {
            // Ignore - already signed out
        }
        assertNull("Auth state must be null for this test", mockAuth.currentUser)

        val interceptor = AuthTokenInterceptor(mockAuth)
        var thrown = false
        val dummyChain = object : okhttp3.Interceptor.Chain {
            override fun request(): okhttp3.Request = okhttp3.Request.Builder().url("https://example.com/test").build()
            override fun proceed(request: okhttp3.Request): okhttp3.Response = error("Should not proceed")
            override fun connection(): okhttp3.Connection? = null
            override fun call(): okhttp3.Call = error("Not supported")
            override fun connectTimeoutMillis(): Int = 1000
            override fun withConnectTimeout(timeout: Int, unit: java.util.concurrent.TimeUnit): okhttp3.Interceptor.Chain = this
            override fun readTimeoutMillis(): Int = 1000
            override fun withReadTimeout(timeout: Int, unit: java.util.concurrent.TimeUnit): okhttp3.Interceptor.Chain = this
            override fun writeTimeoutMillis(): Int = 1000
            override fun withWriteTimeout(timeout: Int, unit: java.util.concurrent.TimeUnit): okhttp3.Interceptor.Chain = this
        }
        try {
            interceptor.intercept(dummyChain)
        } catch (e: java.io.IOException) {
            thrown = true
            assertTrue("Expected auth required error", e.message?.contains("Authentication required") == true)
        }
        assertTrue("Must throw IOException when user is not signed in", thrown)
    }

    @Test
    fun transitRepository_http304VehicleResponseRetainsCachedVehiclesAndRefreshesTripDelays() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        if (com.google.firebase.FirebaseApp.getApps(context).isEmpty()) {
            com.google.firebase.FirebaseApp.initializeApp(context)
        }
        val auth = com.google.firebase.auth.FirebaseAuth.getInstance()

        // Deterministically sign in anonymously (now enabled in Firebase Console);
        // fail explicitly if auth setup does not yield a user.
        if (auth.currentUser == null) {
            try {
                withContext(Dispatchers.IO) {
                    com.google.android.gms.tasks.Tasks.await(auth.signInAnonymously())
                }
            } catch (e: Exception) {
                throw IllegalStateException("Firebase anonymous sign-in failed: ${e.message}")
            }
        }
        if (auth.currentUser == null) {
            throw IllegalStateException("Firebase anonymous sign-in succeeded but currentUser is null")
        }

        val db = Room.inMemoryDatabaseBuilder(context, KaunasGoDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        val prefs = UserPreferencesStore(context)
        val tracker = RequestBudgetTracker(prefs)
        val fakeApi = FakeTransitApiService()

        val repo = TransitRepository(fakeApi, KaunasSeedLoader(context, moshi, db), db, tracker, auth)

        val v1 = com.example.data.model.VisiVehicleDto(
            entityId = "e1",
            vehicleId = "v101",
            label = "5",
            licensePlate = "KAU501",
            routeId = "62_10212",
            stopId = "62_2549",
            latitude = 54.8989,
            longitude = 23.8856,
        )
        val u1 = com.example.data.model.VisiStopUpdateDto(
            entityId = "e1",
            stopId = "62_2549",
            arrDelay = 60,
            dptDelay = 60,
        )
        fakeApi.vehicleResponse = retrofit2.Response.success(listOf(v1))
        fakeApi.stopTimeUpdateResponse = retrofit2.Response.success(listOf(u1))

        val res1 = repo.refreshVehiclesAndUpdates(force = true)
        assertTrue(res1.isSuccess)
        val list1 = repo.liveVehicles.value
        assertEquals(1, list1.size)
        assertEquals("KAU501", list1[0].licensePlate)
        assertEquals(60, list1[0].delaySeconds)

        // Step 2: HTTP 304 Not Modified response for vehicle positions, and new 180s delay for trip updates
        val raw304 = okhttp3.Response.Builder()
            .code(304)
            .message("Not Modified")
            .request(okhttp3.Request.Builder().url("https://example.com").build())
            .protocol(okhttp3.Protocol.HTTP_1_1)
            .body(okhttp3.ResponseBody.create(null, ""))
            .build()
        val notModifiedResponse = buildResponse(304, emptyList<com.example.data.model.VisiVehicleDto>(), raw304)
        val u2 = com.example.data.model.VisiStopUpdateDto(
            entityId = "e1",
            stopId = "62_2549",
            arrDelay = 180,
            dptDelay = 180,
        )
        fakeApi.vehicleResponse = notModifiedResponse
        fakeApi.stopTimeUpdateResponse = retrofit2.Response.success(listOf(u2))

        val res2 = repo.refreshVehiclesAndUpdates(force = true)
        assertTrue(res2.isSuccess)
        val list2 = repo.liveVehicles.value
        // Cached vehicle must NOT be erased:
        assertEquals(1, list2.size)
        assertEquals("KAU501", list2[0].licensePlate)
        // Stop delay must be updated to 180s from the new trip update response:
        assertEquals(180, list2[0].delaySeconds)

        db.close()
    }
}

private class FakeTransitApiService : TransitApiService {
    var vehicleResponse: retrofit2.Response<List<com.example.data.model.VisiVehicleDto>> = retrofit2.Response.success(emptyList())
    var stopTimeUpdateResponse: retrofit2.Response<List<com.example.data.model.VisiStopUpdateDto>> = retrofit2.Response.success(emptyList())

    override suspend fun getDirectVehiclePositions(
        ifNoneMatch: String?,
        ifModifiedSince: String?,
    ): retrofit2.Response<List<com.example.data.model.VisiVehicleDto>> = vehicleResponse

    override suspend fun getDirectStopTimeUpdates(
        ifNoneMatch: String?,
        ifModifiedSince: String?,
    ): retrofit2.Response<List<com.example.data.model.VisiStopUpdateDto>> = stopTimeUpdateResponse

    override suspend fun getDirectEismoWeather(
        ifNoneMatch: String?,
        ifModifiedSince: String?,
    ): retrofit2.Response<List<com.example.data.model.EismoWeatherStationDto>> = retrofit2.Response.success(emptyList())

    override suspend fun getDirectEismoRestrictions(
        ifNoneMatch: String?,
        ifModifiedSince: String?,
    ): retrofit2.Response<List<com.example.data.model.EismoRestrictionDto>> = retrofit2.Response.success(emptyList())

    override suspend fun getDirectMeteoKaunas(
        ifNoneMatch: String?,
        ifModifiedSince: String?,
    ): retrofit2.Response<com.example.data.model.MeteoForecastDto> = retrofit2.Response.success(com.example.data.model.MeteoForecastDto())

    override suspend fun getProxyVehicles(mode: String): com.example.data.model.BackendVehiclesResponseDto =
        com.example.data.model.BackendVehiclesResponseDto()

    override suspend fun getProxyAlerts(): com.example.data.model.BackendAlertsResponseDto =
        com.example.data.model.BackendAlertsResponseDto()

    override suspend fun planViaProxy(request: com.example.data.model.BackendPlanRequestDto): com.example.data.model.BackendPlanResponseDto =
        com.example.data.model.BackendPlanResponseDto()
}

/**
 * Constructs a Retrofit Response with an arbitrary HTTP code (including 304)
 * using reflection, since Retrofit's public builders only allow 2xx (success)
 * or >=400 (error).
 */
private fun <T : Any> buildResponse(code: Int, body: T?, rawResponse: okhttp3.Response): retrofit2.Response<T> {
    val ctor = retrofit2.Response::class.java.declaredConstructors
        .first { it.parameterCount == 3 }
    ctor.isAccessible = true
    return ctor.newInstance(rawResponse, body, rawResponse.body) as retrofit2.Response<T>
}
