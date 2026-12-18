package com.example

import android.content.Context
import android.content.res.Configuration
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.auth.AuthErrorType
import com.example.data.auth.AuthOutcome
import com.example.data.auth.AuthRepository
import com.example.data.auth.findActivity
import com.example.data.firestore.FavouritesRepository
import com.example.data.firestore.SavedPlace
import com.example.data.local.KaunasGoDatabase
import com.example.data.local.SavedPlaceEntity
import com.example.data.model.BudgetStats
import com.example.data.model.JourneyLeg
import com.example.data.model.JourneyOption
import com.example.data.model.JourneyTimeMode
import com.example.data.model.KaunasSeedData
import com.example.data.model.LegMode
import com.example.data.model.MapFilterCategory
import com.example.data.model.MapLayerType
import com.example.data.model.PlaceLocation
import com.example.data.model.TransitStop
import com.example.data.model.UiState
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.AuthViewModel
import com.example.ui.details.JourneyDetailsScreen
import com.example.ui.favourites.FavouritesScreen
import com.example.ui.map.LiveMapScreen
import com.example.ui.profile.ProfileScreen
import com.example.ui.results.JourneyResultsScreen
import com.example.ui.search.JourneySearchScreen
import com.example.ui.search.LocationPickerScreen
import com.example.ui.theme.CharcoalText
import com.example.ui.theme.KaunasGoTheme
import com.example.ui.theme.PrimaryPurple
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.kaunasOutlinedTextFieldColors
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class KaunasGoRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class RecordingAuthRepository(
        firebaseAuth: FirebaseAuth,
        var signInOutcome: AuthOutcome = AuthOutcome.Error(AuthErrorType.WRONG_CREDENTIALS),
        var registerOutcome: AuthOutcome = AuthOutcome.Error(AuthErrorType.GENERIC_FAILURE),
    ) : AuthRepository(firebaseAuth) {
        var lastAction: String? = null
        var lastEmail: String? = null
        var lastPassword: String? = null

        override suspend fun signInWithEmail(email: String, password: String): AuthOutcome {
            lastAction = "sign_in"
            lastEmail = email
            lastPassword = password
            return signInOutcome
        }

        override suspend fun registerWithEmail(email: String, password: String): AuthOutcome {
            lastAction = "register"
            lastEmail = email
            lastPassword = password
            return registerOutcome
        }
    }

    private fun ensureFirebase(context: Context): FirebaseAuth {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        return FirebaseAuth.getInstance()
    }

    @Test
    fun strings_localizeInEnglishAndLithuanian_andContainNoInternalProjectIds() {
        val base = ApplicationProvider.getApplicationContext<Context>()
        val enCtx = createLocalizedContext(base, "en")
        val ltCtx = createLocalizedContext(base, "lt")

        assertEquals("KaunasGo", enCtx.getString(R.string.app_name))
        assertEquals("PLAN JOURNEY", enCtx.getString(R.string.search_plan_journey))
        assertEquals("FAVOURITES", enCtx.getString(R.string.search_favourites))
        assertEquals("PLANUOTI KELIONĘ", ltCtx.getString(R.string.search_plan_journey))
        assertEquals("MĖGSTAMI", ltCtx.getString(R.string.search_favourites))

        val authErrStrings = listOf(
            R.string.auth_error_wrong_credentials,
            R.string.auth_error_user_not_found,
            R.string.auth_error_user_disabled,
            R.string.auth_error_email_in_use,
            R.string.auth_error_invalid_email,
            R.string.auth_error_short_password,
            R.string.auth_error_weak_password,
            R.string.auth_error_password_mismatch,
            R.string.auth_error_too_many_requests,
            R.string.auth_error_network,
            R.string.auth_error_email_not_enabled,
            R.string.auth_error_generic,
        )
        authErrStrings.forEach { resId ->
            val en = enCtx.getString(resId)
            val lt = ltCtx.getString(resId)
            assertFalse("Must not leak Firebase internals in $en", en.contains("Firebase", ignoreCase = true))
            assertFalse("Must not leak project id in $en", en.contains("gen-lang-client", ignoreCase = true))
            assertFalse("Must not leak Firebase internals in $lt", lt.contains("Firebase", ignoreCase = true))
            assertFalse("Must not leak project id in $lt", lt.contains("gen-lang-client", ignoreCase = true))
        }
    }

    @Test
    fun brandLogoAndAdaptiveIconAssets_existAndLoadCleanly() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertNotNull(context.getDrawable(R.drawable.ic_kaunasgo_logo))
        assertNotNull(context.getDrawable(R.drawable.ic_launcher_foreground))
        assertNotNull(context.getDrawable(R.drawable.ic_launcher_background))
    }

    @Test
    fun theme_keepsDarkInputTextAndLightCardSurfacesEvenInSystemDarkMode() {
        val baseConfig = ApplicationProvider.getApplicationContext<Context>().resources.configuration
        val nightConfig = Configuration(baseConfig).apply {
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or Configuration.UI_MODE_NIGHT_YES
        }
        var onSurfaceLuminance = 1f
        var surfaceLuminance = 0f
        var focusedTextMatchesCharcoal = false
        var unfocusedTextMatchesCharcoal = false
        var cursorMatchesPurple = false

        composeRule.setContent {
            CompositionLocalProvider(LocalConfiguration provides nightConfig) {
                KaunasGoTheme {
                    onSurfaceLuminance = MaterialTheme.colorScheme.onSurface.luminance()
                    surfaceLuminance = MaterialTheme.colorScheme.surface.luminance()
                    val colors = kaunasOutlinedTextFieldColors()
                    focusedTextMatchesCharcoal = colors.focusedTextColor == CharcoalText
                    unfocusedTextMatchesCharcoal = colors.unfocusedTextColor == CharcoalText
                    cursorMatchesPurple = colors.cursorColor == PrimaryPurple
                }
            }
        }
        composeRule.waitForIdle()

        assertTrue("onSurface must remain dark charcoal in dark mode", onSurfaceLuminance < 0.1f)
        assertTrue("surface must remain light white in dark mode", surfaceLuminance > 0.9f)
        assertTrue(focusedTextMatchesCharcoal)
        assertTrue(unfocusedTextMatchesCharcoal)
        assertTrue(cursorMatchesPurple)
        assertTrue(SurfaceWhite.luminance() > 0.99f)
    }

    @Test
    fun authRepository_mapsAllFirebaseAuthCodesToCleanErrorTypes() {
        assertEquals(AuthErrorType.WRONG_CREDENTIALS, AuthRepository.mapAuthError(FirebaseAuthException("ERROR_INVALID_CREDENTIAL", "raw")))
        assertEquals(AuthErrorType.WRONG_CREDENTIALS, AuthRepository.mapAuthError(FirebaseAuthException("ERROR_WRONG_PASSWORD", "raw")))
        assertEquals(AuthErrorType.USER_NOT_FOUND, AuthRepository.mapAuthError(FirebaseAuthException("ERROR_USER_NOT_FOUND", "raw")))
        assertEquals(AuthErrorType.USER_DISABLED, AuthRepository.mapAuthError(FirebaseAuthException("ERROR_USER_DISABLED", "raw")))
        assertEquals(AuthErrorType.EMAIL_IN_USE, AuthRepository.mapAuthError(FirebaseAuthException("ERROR_EMAIL_ALREADY_IN_USE", "raw")))
        assertEquals(AuthErrorType.INVALID_EMAIL, AuthRepository.mapAuthError(FirebaseAuthException("ERROR_INVALID_EMAIL", "raw")))
        assertEquals(AuthErrorType.WEAK_PASSWORD, AuthRepository.mapAuthError(FirebaseAuthException("ERROR_WEAK_PASSWORD", "raw")))
        assertEquals(AuthErrorType.TOO_MANY_REQUESTS, AuthRepository.mapAuthError(FirebaseAuthException("ERROR_TOO_MANY_REQUESTS", "raw")))
        assertEquals(AuthErrorType.EMAIL_NOT_ENABLED, AuthRepository.mapAuthError(FirebaseAuthException("ERROR_OPERATION_NOT_ALLOWED", "raw")))
        assertEquals(AuthErrorType.NETWORK_ERROR, AuthRepository.mapAuthError(FirebaseNetworkException("network error")))
    }

    @Test
    fun authScreen_displaysCustomLogoAndFieldLevelValidationErrors() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val authVm = AuthViewModel(AuthRepository(ensureFirebase(context)))
        composeRule.setContent {
            KaunasGoTheme {
                AuthScreen(viewModel = authVm, attemptSilentAutoSignIn = false)
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("kaunasgo_brand_logo").assertIsDisplayed()
        composeRule.onNodeWithTag("google_sign_in_button").assertIsDisplayed()
        composeRule.onNodeWithTag("auth_tab_sign_in").assertIsDisplayed()
        composeRule.onNodeWithTag("auth_tab_register").assertIsDisplayed()

        composeRule.onNodeWithTag("auth_email_input").performScrollTo().performTextInput("invalid-email")
        composeRule.onNodeWithTag("auth_password_input").performScrollTo().performTextInput("123")
        composeRule.onNodeWithTag("email_auth_submit_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("auth_email_error", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("auth_password_error", useUnmergedTree = true).performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("auth_tab_register").performScrollTo().performClick()
        composeRule.onNodeWithTag("auth_email_input").performScrollTo().performTextReplacement("rider@kaunas.lt")
        composeRule.onNodeWithTag("auth_password_input").performScrollTo().performTextReplacement("Kaunas2026!")
        composeRule.onNodeWithTag("auth_confirm_password_input").performScrollTo().performTextInput("Different1!")
        composeRule.onNodeWithTag("email_auth_submit_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("auth_confirm_password_error", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun authScreen_wrongCredentialsShowsFriendlyMessageWithoutExceptionDetails() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val recorder = RecordingAuthRepository(
            ensureFirebase(context),
            signInOutcome = AuthOutcome.Error(AuthErrorType.WRONG_CREDENTIALS),
        )
        val authVm = AuthViewModel(recorder)
        composeRule.setContent {
            KaunasGoTheme {
                AuthScreen(viewModel = authVm, attemptSilentAutoSignIn = false)
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("auth_email_input").performScrollTo().performTextInput("rider@kaunas.lt")
        composeRule.onNodeWithTag("auth_password_input").performScrollTo().performTextInput("WrongPass1!")
        composeRule.onNodeWithTag("email_auth_submit_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("auth_error_banner").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("The email or password is incorrect. Please check your details and try again.")
            .assertIsDisplayed()
    }

    @Test
    fun authScreen_emailAndPasswordInput_supportsTypingReplacingMaskingAndSubmit() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val recorder = RecordingAuthRepository(ensureFirebase(context))
        val authVm = AuthViewModel(recorder)
        composeRule.setContent {
            KaunasGoTheme {
                AuthScreen(viewModel = authVm, attemptSilentAutoSignIn = false)
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("auth_email_input").performScrollTo().performTextInput("rider@kaunas.lt")
        composeRule.waitForIdle()
        assertEquals("rider@kaunas.lt", authVm.uiState.value.email)
        composeRule.onNodeWithTag("auth_email_input").assertTextContains("rider@kaunas.lt")

        composeRule.onNodeWithTag("auth_email_input").performTextReplacement("driver@kaunas.lt")
        composeRule.waitForIdle()
        assertEquals("driver@kaunas.lt", authVm.uiState.value.email)
        composeRule.onNodeWithTag("auth_email_input").assertTextContains("driver@kaunas.lt")

        composeRule.onNodeWithTag("auth_password_input").performScrollTo().performTextInput("Kaunas2026!")
        composeRule.waitForIdle()
        assertEquals("Kaunas2026!", authVm.uiState.value.password)
        composeRule.onNodeWithTag("auth_password_input")
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Password))

        composeRule.onNodeWithTag("password_visibility_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("Kaunas2026!", authVm.uiState.value.password)
        composeRule.onNodeWithTag("auth_password_input")
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Password))
            .assertTextContains("Kaunas2026!")

        composeRule.onNodeWithTag("password_visibility_toggle").performClick()
        composeRule.waitForIdle()
        assertEquals("Kaunas2026!", authVm.uiState.value.password)
        composeRule.onNodeWithTag("auth_password_input")
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Password))

        composeRule.onNodeWithTag("email_auth_submit_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("sign_in", recorder.lastAction)
        assertEquals("driver@kaunas.lt", recorder.lastEmail)
        assertEquals("Kaunas2026!", recorder.lastPassword)

        composeRule.onNodeWithTag("auth_tab_register").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("auth_confirm_password_input").performScrollTo().performTextInput("Kaunas2026!")
        composeRule.waitForIdle()
        assertEquals("Kaunas2026!", authVm.uiState.value.confirmPassword)

        composeRule.onNodeWithTag("email_auth_submit_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("register", recorder.lastAction)
        assertEquals("driver@kaunas.lt", recorder.lastEmail)
        assertEquals("Kaunas2026!", recorder.lastPassword)
    }

    @Test
    fun authScreen_disabledEmailProvider_showsFriendlyGuidanceAndGoogleFallbackButton() {
        assertTrue(
            AuthRepository.isEmailProviderDisabled(
                IllegalStateException("This operation is not allowed. This may be because the given sign-in provider is disabled for this Firebase project."),
            ),
        )
        val context = ApplicationProvider.getApplicationContext<Context>()
        val disabledRepo = object : AuthRepository(ensureFirebase(context)) {
            override suspend fun registerWithEmail(email: String, password: String): AuthOutcome =
                AuthOutcome.EmailAuthNotEnabled
        }
        val authVm = AuthViewModel(disabledRepo)
        composeRule.setContent {
            KaunasGoTheme {
                AuthScreen(viewModel = authVm, attemptSilentAutoSignIn = false)
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("auth_tab_register").performScrollTo().performClick()
        composeRule.onNodeWithTag("auth_email_input").performScrollTo().performTextInput("rider@kaunas.lt")
        composeRule.onNodeWithTag("auth_password_input").performScrollTo().performTextInput("Kaunas2026!")
        composeRule.onNodeWithTag("auth_confirm_password_input").performScrollTo().performTextInput("Kaunas2026!")
        composeRule.onNodeWithTag("email_auth_submit_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("auth_error_banner").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Email sign-in is currently unavailable. Please use Google Sign-In or contact support.")
            .assertIsDisplayed()
        composeRule.onNodeWithTag("error_banner_google_fallback").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun profileScreen_usesUserFriendlyLanguageAndCollapsibleTechnicalInfo() {
        composeRule.setContent {
            KaunasGoTheme {
                ProfileScreen(
                    displayName = "Dovydas",
                    email = "dovydas@kaunas.lt",
                    languageCode = "en",
                    defaultMapLayer = MapLayerType.NORMAL,
                    budgetStats = BudgetStats(pollsToday = 4, dailyCap = 3000, lastSyncEpochSec = 0L),
                    onLanguageChange = {},
                    onMapLayerChange = {},
                    onSignOut = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("kaunasgo_brand_logo").assertIsDisplayed()
        composeRule.onNodeWithText("Map Appearance").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Standard Map").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Satellite View").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Terrain View").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Data Usage").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Data updates today: 4").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Last updated: Not updated yet").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Data refresh settings").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("About KaunasGo").performScrollTo().assertIsDisplayed()

        // Technical information starts collapsed and expands on tap
        composeRule.onNodeWithTag("profile_technical_details").assertDoesNotExist()
        composeRule.onNodeWithTag("profile_technical_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("profile_technical_details").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun journeySearchScreen_supportsSwapAndFavouritesAction() {
        var swapped = false
        var planned = false
        composeRule.setContent {
            KaunasGoTheme {
                JourneySearchScreen(
                    origin = PlaceLocation("Kauno pilis", "Kaunas", 54.8989, 23.8856),
                    destination = PlaceLocation("Geležinkelio stotis", "Kaunas", 54.8871, 23.9293),
                    timeMode = JourneyTimeMode.DEPARTURE,
                    offsetMinutes = 0,
                    savedPlaces = emptyList(),
                    onOpenMap = {},
                    onPickOrigin = {},
                    onPickDestination = {},
                    onClearDestination = {},
                    onSwapLocations = { swapped = true },
                    onSelectSavedPlace = {},
                    onSelectTimeMode = {},
                    onSelectOffsetMinutes = {},
                    onPlanJourney = { planned = true },
                    onOpenFavourites = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("open_map_button").assertIsDisplayed()
        composeRule.onNodeWithTag("search_favourites_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("swap_locations_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("plan_journey_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(swapped)
        assertTrue(planned)
    }

    @Test
    fun journeyResultsScreen_rendersTicketCardsWithRealMetricsAndNoTicketPrices() {
        val sampleOption = JourneyOption(
            id = "opt_1",
            arrivesInMin = 14,
            leavesAtText = "12:30",
            arrivesAtText = "12:44",
            totalDurationMin = 14,
            walkMeters = 180,
            transfersCount = 0,
            isLive = true,
            legs = listOf(
                JourneyLeg(
                    mode = LegMode.TROLLEYBUS,
                    lineShortName = "5",
                    headsign = "Geležinkelio stotis",
                    boardStopName = "Kauno pilis",
                    alightStopName = "Geležinkelio stotis",
                    durationMin = 12,
                    walkMeters = 0,
                    stopsCount = 7,
                    departureTimeText = "12:32",
                    arrivalTimeText = "12:44",
                    routeColorHex = "34B883",
                    isLive = true,
                ),
            ),
            routeSummary = "Trolleybus 5 • 14 min",
        )

        composeRule.setContent {
            KaunasGoTheme {
                JourneyResultsScreen(
                    origin = PlaceLocation("Kauno pilis", "Kaunas", 54.8989, 23.8856),
                    destination = PlaceLocation("Geležinkelio stotis", "Kaunas", 54.8871, 23.9293),
                    journeysState = UiState.Success(listOf(sampleOption)),
                    savedSummaries = emptySet(),
                    onBack = {},
                    onEditRoute = {},
                    onSelectOption = {},
                    onSaveOption = {},
                    onRetry = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("journey_ticket_card_0").assertIsDisplayed()
        composeRule.onNodeWithText("LIVE").assertIsDisplayed()
        composeRule.onNodeWithText("Direct • Walk 180m • Total 14 min").assertIsDisplayed()
    }

    @Test
    fun journeyResultsScreen_handlesErrorRetryAndEmptyState() {
        var retried = false
        composeRule.setContent {
            KaunasGoTheme {
                JourneyResultsScreen(
                    origin = PlaceLocation("Kauno pilis", "Kaunas", 54.8989, 23.8856),
                    destination = PlaceLocation("Geležinkelio stotis", "Kaunas", 54.8871, 23.9293),
                    journeysState = UiState.Error("Network unavailable"),
                    savedSummaries = emptySet(),
                    onBack = {},
                    onEditRoute = {},
                    onSelectOption = {},
                    onSaveOption = {},
                    onRetry = { retried = true },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Network unavailable").assertIsDisplayed()
        composeRule.onNodeWithText("Retry").performClick()
        composeRule.waitForIdle()
        assertTrue(retried)
    }

    @Test
    fun journeyDetailsScreen_rendersVerticalTimelineWalkAndTransitLegs() {
        val option = JourneyOption(
            id = "opt_det",
            arrivesInMin = 18,
            leavesAtText = "12:24",
            arrivesAtText = "12:42",
            totalDurationMin = 18,
            walkMeters = 200,
            transfersCount = 0,
            isLive = true,
            legs = listOf(
                JourneyLeg(
                    mode = LegMode.WALK,
                    lineShortName = "",
                    headsign = "",
                    boardStopName = "Kauno pilis",
                    alightStopName = "Pilies žiedas",
                    durationMin = 3,
                    walkMeters = 200,
                    stopsCount = 0,
                    departureTimeText = "12:24",
                    arrivalTimeText = "12:27",
                    routeColorHex = "6E48AA",
                    isLive = false,
                ),
                JourneyLeg(
                    mode = LegMode.BUS,
                    lineShortName = "29",
                    headsign = "Geležinkelio stotis",
                    boardStopName = "Pilies žiedas",
                    alightStopName = "Geležinkelio stotis",
                    durationMin = 15,
                    walkMeters = 0,
                    stopsCount = 8,
                    departureTimeText = "12:27",
                    arrivalTimeText = "12:42",
                    routeColorHex = "18A0FB",
                    isLive = true,
                ),
            ),
            routeSummary = "Bus 29 • 18 min",
        )

        composeRule.setContent {
            KaunasGoTheme {
                JourneyDetailsScreen(
                    origin = PlaceLocation("Kauno pilis", "Kaunas", 54.8989, 23.8856),
                    destination = PlaceLocation("Geležinkelio stotis", "Kaunas", 54.8871, 23.9293),
                    option = option,
                    isSaved = false,
                    onBack = {},
                    onEditRoute = {},
                    onSaveJourney = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Start").assertIsDisplayed()
        composeRule.onNodeWithText("Walk 200m").assertIsDisplayed()
        composeRule.onNodeWithText("Bus 29").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Exit stop").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Destination").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun liveMapScreen_supportsStopSearchSelectionAddToFavouritesAndRetryOnError() {
        var selectedFilter = MapFilterCategory.ALL
        var searchQuery = "pilis"
        val stop = TransitStop("62_2549", "Kauno pilis", 54.8989, 23.8856)
        val seed = KaunasSeedData(
            routes = emptyList(),
            routesById = emptyMap(),
            stops = listOf(stop),
            stopsById = mapOf(stop.stopId to stop),
            patterns = emptyList(),
            shapes = emptyMap(),
        )
        var pickedStop: TransitStop? = null
        var savedFromMap = false

        composeRule.setContent {
            KaunasGoTheme {
                LiveMapScreen(
                    layerType = MapLayerType.NORMAL,
                    filterCategory = selectedFilter,
                    searchQuery = searchQuery,
                    seedData = seed,
                    vehicles = emptyList(),
                    alerts = emptyList(),
                    budgetStats = BudgetStats(),
                    isRefreshing = false,
                    showVehiclesLayer = true,
                    showStopsLayer = true,
                    showRoutesLayer = true,
                    showEismoLayer = true,
                    selectedStop = stop,
                    selectedStopDepartures = emptyList(),
                    selectedVehicle = null,
                    selectedAlert = null,
                    focusLatLon = null,
                    initialMapError = true,
                    onFocusConsumed = {},
                    onLayerChange = {},
                    onFilterCategoryChange = { selectedFilter = it },
                    onSearchQueryChange = { searchQuery = it },
                    onToggleVehiclesLayer = {},
                    onToggleStopsLayer = {},
                    onToggleRoutesLayer = {},
                    onToggleEismoLayer = {},
                    onRefreshClick = {},
                    onStopClicked = { pickedStop = it },
                    onVehicleClicked = {},
                    onAlertClicked = {},
                    onClearSelection = {},
                    onPlanFromLocation = { _, _, _, _ -> },
                    onPlanToLocation = { _, _, _, _ -> },
                    onSaveStopPlace = { savedFromMap = true },
                    onCenterLatLon = { _, _ -> },
                )
            }
        }
        composeRule.waitForIdle()

        // Error card & Retry button render cleanly when map fails, and dismiss on retry
        composeRule.onNodeWithTag("map_error_card").assertIsDisplayed()
        composeRule.onNodeWithTag("map_retry_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("map_error_card").assertDoesNotExist()

        // Filter chip & search bar & Add to Favourites CTA in selection sheet
        composeRule.onNodeWithTag("map_search_input").assertIsDisplayed()
        composeRule.onNodeWithTag("map_filter_trolleybus").performClick()
        composeRule.waitForIdle()
        assertEquals(MapFilterCategory.TROLLEYBUS, selectedFilter)

        composeRule.onNodeWithTag("map_save_stop_button").assertIsDisplayed()
        composeRule.onNodeWithText("Add to Favourites").assertIsDisplayed()
        composeRule.onNodeWithTag("map_save_stop_button").performClick()
        composeRule.waitForIdle()
        assertTrue(savedFromMap)
    }

    @Test
    fun favouritesAndPicker_saveDeduplicatePersistAcrossRestartAndShowEmptyCta() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "kaunasgo-persist-test.db"
        context.deleteDatabase(dbName)

        // 1. Save place to Room, then close DB to simulate closing the app
        val db1 = Room.databaseBuilder(context, KaunasGoDatabase::class.java, dbName)
            .addMigrations(KaunasGoDatabase.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()
        db1.savedPlaceDao().upsert(
            SavedPlaceEntity(
                id = "fav_pilis",
                userId = "uid_1",
                placeType = "FAVOURITE",
                name = "Kauno pilis",
                address = "Kaunas",
                latitude = 54.8989,
                longitude = 23.8856,
                updatedAtEpochMs = 1000L,
            ),
        )
        db1.close()

        // 2. Reopen DB to simulate relaunching app and verify persistence
        val db2 = Room.databaseBuilder(context, KaunasGoDatabase::class.java, dbName)
            .addMigrations(KaunasGoDatabase.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()
        val persisted = db2.savedPlaceDao().getSavedPlacesOnce("uid_1")
        assertEquals(1, persisted.size)
        assertEquals("Kauno pilis", persisted.first().name)

        // Delete works cleanly
        db2.savedPlaceDao().deleteById("uid_1", "fav_pilis")
        assertEquals(0, db2.savedPlaceDao().getSavedPlacesOnce("uid_1").size)
        db2.close()
        context.deleteDatabase(dbName)

        // 3. Deduplication prevents duplicates of same stop/place
        val deduped = FavouritesRepository.deduplicatePlaces(
            listOf(
                SavedPlace(id = "1", placeType = "FAVOURITE", name = "Soboras", latitude = 54.8969, longitude = 23.9212),
                SavedPlace(id = "2", placeType = "FAVOURITE", name = "soboras", latitude = 54.8969, longitude = 23.9212),
            ),
        )
        assertEquals(1, deduped.size)

        // 4. Empty state UI shows exact prompt + Find a place CTA, plus LocationPicker heart toggle
        var findPlaceClicked = false
        composeRule.setContent {
            KaunasGoTheme {
                FavouritesScreen(
                    savedPlaces = emptyList(),
                    favouriteRoutes = emptyList(),
                    availableStops = emptyList(),
                    onSavePlace = { _, _, _, _, _, _, _ -> },
                    onDeletePlace = {},
                    onSelectPlaceForRouting = {},
                    onLaunchFavouriteRoute = {},
                    onDeleteFavouriteRoute = {},
                    onFindPlace = { findPlaceClicked = true },
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText(
            "You haven't saved any places yet. Search for a place and tap the heart icon to save it.",
        ).assertIsDisplayed()
        composeRule.onNodeWithTag("fav_find_place_button").performClick()
        composeRule.waitForIdle()
        assertTrue(findPlaceClicked)
    }

    @Test
    fun locationPickerScreen_togglesHeartFavouriteOnStopRow() {
        val stop = TransitStop("62_2572", "Geležinkelio stotis", 54.8871, 23.9293)
        var toggledStop: TransitStop? = null

        composeRule.setContent {
            KaunasGoTheme {
                LocationPickerScreen(
                    query = "",
                    stops = listOf(stop),
                    recentSearches = emptyList(),
                    savedPlaces = emptyList(),
                    onQueryChange = {},
                    onSelectStop = {},
                    onSelectRecent = {},
                    onToggleFavouriteStop = { toggledStop = it },
                    onUseGpsLocation = { _, _ -> },
                    onBack = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("picker_fav_62_2572").performClick()
        composeRule.waitForIdle()
        assertEquals("Geležinkelio stotis", toggledStop?.name)
    }

    @Test
    fun localizedContext_preservesActivityResultRegistryOwnerForMapAndPicker() {
        val stop = TransitStop("62_2572", "Geležinkelio stotis", 54.8871, 23.9293)
        val seed = KaunasSeedData(
            routes = emptyList(),
            routesById = emptyMap(),
            stops = listOf(stop),
            stopsById = mapOf(stop.stopId to stop),
            patterns = emptyList(),
            shapes = emptyMap(),
        )
        var resolvedActivity: android.app.Activity? = null
        var registryOwnerPresent = false
        var localizedMapLabel = ""

        composeRule.setContent {
            val base = LocalContext.current
            val localized = createLocalizedContext(base, "lt")
            CompositionLocalProvider(
                LocalContext provides localized,
                LocalConfiguration provides localized.resources.configuration,
            ) {
                resolvedActivity = LocalContext.current.findActivity()
                registryOwnerPresent = LocalActivityResultRegistryOwner.current != null
                localizedMapLabel = LocalContext.current.getString(R.string.nav_map)
                KaunasGoTheme {
                    LiveMapScreen(
                        layerType = MapLayerType.NORMAL,
                        filterCategory = MapFilterCategory.ALL,
                        searchQuery = "",
                        seedData = seed,
                        vehicles = emptyList(),
                        alerts = emptyList(),
                        savedPlaces = emptyList(),
                        budgetStats = BudgetStats(),
                        isRefreshing = false,
                        showVehiclesLayer = true,
                        showStopsLayer = true,
                        showRoutesLayer = true,
                        showEismoLayer = true,
                        selectedStop = null,
                        selectedStopDepartures = emptyList(),
                        selectedVehicle = null,
                        selectedAlert = null,
                        selectedCustomPlace = null,
                        focusLatLon = null,
                        onFocusConsumed = {},
                        onLayerChange = {},
                        onFilterCategoryChange = {},
                        onSearchQueryChange = {},
                        onToggleVehiclesLayer = {},
                        onToggleStopsLayer = {},
                        onToggleRoutesLayer = {},
                        onToggleEismoLayer = {},
                        onRefreshClick = {},
                        onStopClicked = {},
                        onVehicleClicked = {},
                        onAlertClicked = {},
                        onCustomPlaceSelected = {},
                        onClearSelection = {},
                        onPlanFromLocation = { _, _, _, _ -> },
                        onPlanToLocation = { _, _, _, _ -> },
                        onSaveStopPlace = {},
                        onSaveCustomPlace = {},
                        onCenterLatLon = { _, _ -> },
                    )
                    LocationPickerScreen(
                        query = "",
                        stops = listOf(stop),
                        recentSearches = emptyList(),
                        savedPlaces = emptyList(),
                        onQueryChange = {},
                        onSelectStop = {},
                        onSelectRecent = {},
                        onToggleFavouriteStop = {},
                        onUseGpsLocation = { _, _ -> },
                        onBack = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()
        assertNotNull("Localized context must preserve Activity chain for CredentialManager & launchers", resolvedActivity)
        assertTrue("LocalActivityResultRegistryOwner must be resolved inside localized context", registryOwnerPresent)
        assertEquals("Žemėlapis", localizedMapLabel)
    }

    @Test
    fun bilingualPlaceCatalog_searchesSeedStopsInBothLanguagesWithoutDiacriticsOrDuplicates() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, KaunasGoDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val moshi = com.squareup.moshi.Moshi.Builder()
            .addLast(com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory())
            .build()
        val seedLoader = com.example.data.local.KaunasSeedLoader(context, moshi, db)
        val seed = seedLoader.loadSeedAndPopulateRoom()

        // 1. English -> Lithuanian: "Kaunas Railway Station" & partial "Railway Station"
        val enStation = com.example.domain.BilingualPlaceCatalog.searchStops(seed.stops, "Kaunas Railway Station")
        assertTrue("English query should return Kaunas Railway Station", enStation.isNotEmpty())
        assertEquals("Geležinkelio stotis", enStation.first().name)
        assertEquals("Kaunas Railway Station", enStation.first().nameEn)
        assertEquals(1, enStation.count { it.name == "Geležinkelio stotis" })

        // 2. Lithuanian -> English (including alternate phrasing "Kauno geležinkelio stotis")
        val ltStation = com.example.domain.BilingualPlaceCatalog.searchStops(seed.stops, "Kauno geležinkelio stotis")
        assertTrue("Lithuanian query should return Geležinkelio stotis", ltStation.isNotEmpty())
        assertEquals(enStation.first().stopId, ltStation.first().stopId)
        assertEquals(enStation.first().latitude, ltStation.first().latitude, 0.0001)
        assertEquals(enStation.first().longitude, ltStation.first().longitude, 0.0001)

        // 3. Search without Lithuanian diacritics ("gelezinkelio stotis", "laisves aleja", "sanciu")
        val noDiacriticsStation = com.example.domain.BilingualPlaceCatalog.searchStops(seed.stops, "gelezinkelio stotis")
        assertEquals(enStation.first().stopId, noDiacriticsStation.first().stopId)

        val noDiacriticsAvenue = com.example.domain.BilingualPlaceCatalog.searchStops(seed.stops, "laisves aleja")
        assertTrue(noDiacriticsAvenue.any { it.name == "Laisvės alėja" })
        val enAvenue = com.example.domain.BilingualPlaceCatalog.searchStops(seed.stops, "Freedom Avenue")
        assertEquals(noDiacriticsAvenue.first { it.name == "Laisvės alėja" }.stopId, enAvenue.first().stopId)

        val noDiacriticsSanciai = com.example.domain.BilingualPlaceCatalog.searchStops(seed.stops, "sanciu poliklinika")
        assertTrue(noDiacriticsSanciai.any { it.name.contains("Šančių poliklinika") })

        // 4. Partial English & other landmarks: Castle, Airport, Clinics, Botanical Garden
        assertEquals("Kauno pilis", com.example.domain.BilingualPlaceCatalog.searchStops(seed.stops, "Castle").first().name)
        assertEquals("Kauno oro uostas", com.example.domain.BilingualPlaceCatalog.searchStops(seed.stops, "Airport").first().name)
        assertEquals("Klinikos", com.example.domain.BilingualPlaceCatalog.searchStops(seed.stops, "Clinics").first().name)

        // 5. Duplicate prevention: K. Petrausko (57_263 vs 62_2720 at exact same coords) collapses to 1,
        // while two separate Kaunas Hospital campuses (>6km apart) stay distinct.
        val petrausko = com.example.domain.BilingualPlaceCatalog.searchStops(seed.stops, "K. Petrausko")
        assertEquals(1, petrausko.count { it.name == "K. Petrausko" })
        val hospitals = com.example.domain.BilingualPlaceCatalog.searchStops(seed.stops, "Kaunas Hospital")
        assertTrue(
            "Distant hospital campuses (>6km apart) should remain distinct",
            hospitals.count { it.name.startsWith("Kauno ligoninė") } >= 2,
        )

        // 6. Display name adapts to user language & shows secondary name
        assertEquals("Kaunas Railway Station", enStation.first().displayName("en"))
        assertEquals("Geležinkelio stotis", enStation.first().secondaryName("en"))
        assertEquals("Geležinkelio stotis", enStation.first().displayName("lt"))
        assertEquals("Kaunas Railway Station", enStation.first().secondaryName("lt"))

        db.close()
    }

    @Test
    fun bilingualMapSearchAndFavourites_retainCoordinatesAndBothLanguageNames() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, KaunasGoDatabase::class.java)
            .addMigrations(KaunasGoDatabase.MIGRATION_1_2, KaunasGoDatabase.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()
        val moshi = com.squareup.moshi.Moshi.Builder()
            .addLast(com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory())
            .build()
        val seed = com.example.data.local.KaunasSeedLoader(context, moshi, db).loadSeedAndPopulateRoom()

        var centeredLat = 0.0
        var centeredLon = 0.0
        var selectedStopFromMap: TransitStop? = null
        val mapQueryState = androidx.compose.runtime.mutableStateOf("")

        composeRule.setContent {
            KaunasGoTheme {
                LiveMapScreen(
                    layerType = MapLayerType.NORMAL,
                    filterCategory = MapFilterCategory.ALL,
                    searchQuery = mapQueryState.value,
                    seedData = seed,
                    vehicles = emptyList(),
                    alerts = emptyList(),
                    savedPlaces = emptyList(),
                    budgetStats = BudgetStats(),
                    isRefreshing = false,
                    showVehiclesLayer = true,
                    showStopsLayer = true,
                    showRoutesLayer = true,
                    showEismoLayer = true,
                    selectedStop = null,
                    selectedStopDepartures = emptyList(),
                    selectedVehicle = null,
                    selectedAlert = null,
                    focusLatLon = null,
                    onFocusConsumed = {},
                    onLayerChange = {},
                    onFilterCategoryChange = {},
                    onSearchQueryChange = { mapQueryState.value = it },
                    onToggleVehiclesLayer = {},
                    onToggleStopsLayer = {},
                    onToggleRoutesLayer = {},
                    onToggleEismoLayer = {},
                    onRefreshClick = {},
                    onStopClicked = { selectedStopFromMap = it },
                    onVehicleClicked = {},
                    onAlertClicked = {},
                    onClearSelection = {},
                    onPlanFromLocation = { _, _, _, _ -> },
                    onPlanToLocation = { _, _, _, _ -> },
                    onSaveStopPlace = {},
                    onCenterLatLon = { lat, lon ->
                        centeredLat = lat
                        centeredLon = lon
                    },
                    languageCode = "en",
                )
            }
        }
        composeRule.waitForIdle()
        // Open suggestions by typing English place name
        composeRule.onNodeWithTag("map_search_input").performTextReplacement("Kaunas Railway Station")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("map_search_results").assertIsDisplayed()
        composeRule.onNodeWithTag("map_search_stop_62_2667")
            .assertIsDisplayed()
            .assertTextContains("Kaunas Railway Station", substring = true)
            .assertTextContains("Geležinkelio stotis", substring = true)
            .performClick()
        composeRule.waitForIdle()

        assertNotNull(selectedStopFromMap)
        assertEquals(54.8874, centeredLat, 0.001)
        assertEquals(23.93028, centeredLon, 0.001)

        // Verify Room saved_places retains both language names + coordinates and deduplicates EN/LT saves
        db.savedPlaceDao().upsert(
            SavedPlaceEntity(
                id = "fav_station",
                userId = "uid_1",
                placeType = "FAVOURITE",
                name = "Geležinkelio stotis",
                address = "Kaunas",
                latitude = centeredLat,
                longitude = centeredLon,
                updatedAtEpochMs = 1000L,
                nameLt = "Geležinkelio stotis",
                nameEn = "Kaunas Railway Station",
            ),
        )
        val saved = db.savedPlaceDao().getSavedPlacesOnce("uid_1").first()
        assertEquals("Geležinkelio stotis", saved.nameLt)
        assertEquals("Kaunas Railway Station", saved.nameEn)
        assertEquals(centeredLat, saved.latitude, 0.0001)
        assertEquals(centeredLon, saved.longitude, 0.0001)

        val deduped = FavouritesRepository.deduplicatePlaces(
            listOf(
                SavedPlace(
                    id = "1",
                    placeType = "FAVOURITE",
                    name = "Kaunas Railway Station",
                    latitude = centeredLat,
                    longitude = centeredLon,
                    nameLt = "Geležinkelio stotis",
                    nameEn = "Kaunas Railway Station",
                ),
                SavedPlace(
                    id = "2",
                    placeType = "FAVOURITE",
                    name = "Geležinkelio stotis",
                    latitude = centeredLat,
                    longitude = centeredLon,
                ),
            ),
        )
        assertEquals(1, deduped.size)
        assertEquals("Kaunas Railway Station", deduped.first().displayName("en"))
        assertEquals("Geležinkelio stotis", deduped.first().displayName("lt"))
        db.close()
    }

    @Test
    fun locationPickerAndAddFavouriteDialog_supportBilingualSearchAndSaveBothNames() {
        val castle = com.example.domain.BilingualPlaceCatalog.enrichStop(
            TransitStop("62_2841", "Kauno pilis", 54.90101, 23.89209),
        )
        val station = com.example.domain.BilingualPlaceCatalog.enrichStop(
            TransitStop("62_2667", "Geležinkelio stotis", 54.8874, 23.93028),
        )
        val allStops = listOf(castle, station)

        val savedCaptures = mutableListOf<Triple<String, String, String>>()
        val langState = androidx.compose.runtime.mutableStateOf("lt")

        composeRule.setContent {
            KaunasGoTheme {
                FavouritesScreen(
                    savedPlaces = emptyList(),
                    favouriteRoutes = emptyList(),
                    availableStops = allStops,
                    onSavePlace = { _, name, _, _, _, nameLt, nameEn ->
                        savedCaptures += Triple(name, nameLt, nameEn)
                    },
                    onDeletePlace = {},
                    onSelectPlaceForRouting = {},
                    onLaunchFavouriteRoute = {},
                    onDeleteFavouriteRoute = {},
                    languageCode = langState.value,
                )
            }
        }
        composeRule.waitForIdle()
        // Open Add Favourite Place dialog in Lithuanian mode and search in English!
        composeRule.onNodeWithTag("fav_add_place_fab").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("fav_dialog_stop_search").performTextReplacement("Kaunas Castle")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("fav_dialog_stop_62_2841")
            .assertIsDisplayed()
            .assertTextContains("Kauno pilis", substring = true)
            .assertTextContains("Kaunas Castle", substring = true)
            .performClick()
        composeRule.onNodeWithTag("fav_dialog_save_button").performClick()
        composeRule.waitForIdle()

        assertEquals(1, savedCaptures.size)
        assertEquals("Kauno pilis", savedCaptures.first().second)
        assertEquals("Kaunas Castle", savedCaptures.first().third)
    }
}
