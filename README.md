# KaunasGo — Public Transit & Navigation for Kaunas

[![Android SDK](https://img.shields.io/badge/Android%20SDK-24%2B%20%7C%20Target%2037-3DDC84?logo=android&logoColor=white)](https://developer.android.com/)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0%2B-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Compose](https://img.shields.io/badge/Jetpack-Compose-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![Firebase](https://img.shields.io/badge/Firebase-Auth%20%7C%20Firestore-FFCA28?logo=firebase&logoColor=black)](https://firebase.google.com/)
[![MapLibre](https://img.shields.io/badge/MapLibre-Native%20Android-11B4DA?logo=maplibre&logoColor=white)](https://maplibre.org/)
[![License](https://img.shields.io/badge/Course-MADT6-blue)](#)

**KaunasGo** is a native Android application designed for public transit routing, vehicle position and road weather awareness, and point-of-interest discovery across Kaunas, Lithuania. Built with Jetpack Compose and modern Android architecture guidelines, KaunasGo combines authentic local GTFS transit data, bilingual place searching, offline fallback routing, and external data feeds.

---

## 1. Project Title and Overview

- **Project Name:** KaunasGo
- **Application ID:** `com.aistudio.kaunasgo.ltktqx`
- **Target Platform:** Android (Min SDK: `24` / Android 7.0, Target & Compile SDK: `37`)
- **Primary Language:** Kotlin
- **UI Framework:** Jetpack Compose (Material 3)

KaunasGo provides transit users in Kaunas with an interface for planning journeys between stops or landmarks, monitoring vehicle positions (integrated API features; successful live production API responses and live data displayed on MapLibre have not been conclusively verified), viewing road weather conditions and traffic hazards, managing favourite locations, and customizing app preferences in English or Lithuanian.

---

## 2. Purpose and Main Features

### Key Capabilities
- **Bilingual Place & Stop Search:** Search for transit stops and Kaunas landmarks in English or Lithuanian with diacritic-insensitive matching and alias resolution (e.g. searching "Kauno pilis", "Kaunas Castle", "Soboras", or "Soboras church").
- **Transit Journey Planning:** Find direct and 1-transfer routes (bus and trolleybus) between any origin and destination in Kaunas with step-by-step walk and transit legs, departure/arrival time targeting, and implemented real-time delay handling; successful live production API responses and live data displayed on MapLibre have not been conclusively verified.
- **Interactive Map Visualization:** View vector and raster map layers powered by MapLibre Native SDK with OpenFreeMap, EOX, and OpenTopoMap tile services, showing user location, public transport stops, vehicle marker overlays (implemented positions; live production data populating them has not been conclusively verified), and road alert polylines.
- **External Data Integration:** Monitor vehicle positions, stop delay updates (VisiMarsrutai.lt), road weather station telemetry (Eismo Info / LAKD), and weather forecasts (Meteo.lt / LHMT). *These are implemented client-side integrations; live production responses have not been conclusively verified.*
- **Authentication & User Profiles:** Account management using Firebase Authentication (Email/Password & Google Sign-In via Android Credential Manager).
- **Cloud & Local Favourites Sync:** Store saved places and favourite routes locally in Room database with cloud synchronization to Firebase Firestore (`users/{userId}/saved_places`); synchronization is implemented in code and tested manually in emulator, **but cross-device synchronization has not been independently verified.**
- **Per-Device Request Budget & Polling Control:** Built-in client-side rate-limiting, ETag/Last-Modified HTTP caching, circuit-breaking backoff, and daily polling caps (3,000 requests/day max per device) to optimize battery life and network usage.

---

## 3. Technologies and Architecture

KaunasGo follows the **Unidirectional Data Flow (UDF)** and **Repository pattern** using modern Android recommended practices.

```
                  ┌─────────────────────────────────────────┐
                  │          Jetpack Compose UI             │
                  │ (LiveMapScreen, JourneySearchScreen,    │
                  │  AuthScreen, FavouritesScreen, etc.)    │
                  └────────────────────┬────────────────────┘
                                       │
                                       ▼
                  ┌─────────────────────────────────────────┐
                  │             MainViewModel               │
                  │   (StateFlow, ViewModelScope, UDF)      │
                  └──────────┬──────────────────┬───────────┘
                             │                  │
                             ▼                  ▼
        ┌──────────────────────────┐      ┌──────────────────────────┐
        │    KaunasJourneyPlanner  │      │  BilingualPlaceCatalog   │
        └────────────┬─────────────┘      └──────────────────────────┘
                     │
                     ▼
  ┌────────────────────────────────────────────────────────────────┐
  │                           Data Layer                           │
  │  ┌───────────────────────┐          ┌───────────────────────┐  │
  │  │   TransitRepository   │          │  FavouritesRepository │  │
  │  └───────────┬───────────┘          └───────────┬───────────┘  │
  │              │                                  │              │
  │    ┌─────────┴─────────┐              ┌─────────┴─────────┐    │
  │    ▼                   ▼              ▼                   ▼    │
  │ Retrofit          Room Database    Firebase           Room     │
  │ (Moshi)           (kaunasgo.db)    Firestore       (SavedPlace)│
  └────────────────────────────────────────────────────────────────┘
```

### Stack Components

| Layer | Component / Library | Purpose |
|---|---|---|
| **UI** | Jetpack Compose (Material 3) | Declarative UI, custom inputs |
| **Navigation** | Navigation Compose | Type-safe screen navigation and bottom bar control |
| **Architecture** | ViewModel & StateFlow | Reactive state management and lifecycle awareness |
| **Database** | Room (`kaunasgo.db` v3) | Local cache for GTFS seed data, saved places, recent searches |
| **Preferences** | Jetpack DataStore | Key-value storage for settings, theme override, budget stats |
| **Network** | Retrofit 2 + Moshi + OkHttp 3 | REST API consumption, JSON parsing, custom interceptors |
| **Maps** | MapLibre Native SDK | High-performance OpenGL map rendering with tile services |
| **Auth** | Firebase Auth + Credential Manager | User sign-in, Google Sign-In (`googleid`), session state |
| **Cloud DB** | Firebase Firestore | Cloud synchronization with Firebase Firestore (`users/{userId}/saved_places`) is implemented in code and tested manually in emulator; **automated verification of cross-device synchronization is not claimed.**
| **Testing** | JUnit 4 + Robolectric + Compose Test | Unit testing, UI component verification, API parsing tests |

---

## 4. Authentication and Access Restrictions

- **Authentication Providers:**
  - **Email / Password:** Sign up, sign in, password reset email, and email verification workflows. Firebase Auth error codes are mapped to user-friendly messages via `AuthErrorType`.
  - **Google Sign-In:** One-tap and credential picker integration using `androidx.credentials` and `com.google.android.libraries.identity.googleid`.
- **Testing Verification Distinction:**
  - **Automated Tests:** Unit and Robolectric tests (`KaunasGoRobolectricTest`) verify email/password validation rules, error type mapping, UI error messages, disabled email state, and Google Sign-In button visibility using mock auth repositories.
  - **Manual Emulator Testing:** Google Sign-In credential picker flows and live Firebase Auth user session creation have been tested manually in the Android emulator.
- **Access Control Policy:**
  - Unauthenticated users can view local maps, search GTFS stops, and run offline journey planning on local seed data.
  - Live external API polling (vehicle tracking and road alerts) requires an active authenticated session (`firebaseAuth.currentUser != null`).
- **AuthTokenInterceptor Behavior:**
  - All OkHttp API requests are blocked when no Firebase user is signed in.
  - Requests to the configured backend additionally require a non-empty Firebase ID token, attached as a Bearer token.
  - Token retrieval is not optional; the interceptor enforces authentication before dispatching API requests.

---

## 5. Map, Location, and Geographical Data

- **Map Engine:** MapLibre GL Native Android SDK (`org.maplibre.gl:android-sdk-opengl`).
- **Default Viewport:** Kaunas city center (`54.8985` N, `23.9036` E, Zoom level 13).
- **Location Permissions:** Requests `ACCESS_FINE_LOCATION` and `ACCESS_COARSE_LOCATION` to display user position and estimate walk distances to nearby stops.
- **Tile Services & Attribution:**
  - **Normal Mode:** OpenFreeMap Liberty vector style (`https://tiles.openfreemap.org/styles/liberty`).
  - **Satellite Mode:** EOX Cloudless raster tiles (`https://tiles.maps.eox.at/wmts/1.0.0/s2cloudless-2023_3857/default/g/{z}/{y}/{x}.jpg`).
  - **Terrain Mode:** OpenTopoMap raster tiles (`https://tile.opentopomap.org/{z}/{x}/{y}.png`).
- **Public Tile Service Limitations:** Public map tile servers enforce fair-use usage policies, rate limits, and standard HTTP headers. Heavy bulk tile pre-fetching is not supported.
- **Map Markers & Overlays:** Vehicle markers and road-alert overlays are implemented in the MapLibre UI layer, but live production data populating them has not been conclusively verified against production endpoints.

---

## 6. Place Search, Favourites, and Localization

- **Bilingual Place Catalog (`BilingualPlaceCatalog`):**
  - Maps authentic Kaunas GTFS stop bases from `kaunas_gtfs_seed.json` to curated English names and Lithuanian spelling variants.
  - Diacritic-insensitive string normalization ensures matching regardless of Lithuanian characters (e.g. searching `Geležinkelio` or `Gelezinkelio`).
  - Example translations:
    - *Geležinkelio stotis* ➔ Kaunas Railway Station
    - *Autobusų stotis* ➔ Kaunas Bus Station
    - *Kauno pilis* ➔ Kaunas Castle
    - *Laisvės alėja* ➔ Freedom Avenue
    - *Klinikos* ➔ Kaunas Clinics (LSMU Hospital)
- **Localization:**
  - App localization in English (`values/strings.xml`) and Lithuanian (`values-lt/strings.xml`).
  - System default locale detection with manual language override options in Profile settings.
- **Favourites Engine (`FavouritesRepository`):**
  - Room local SQLite database (`SavedPlaceEntity`) stores saved places offline.
  - Room local persistence, DAO queries, deduplication, and offline UI behavior are verified via automated Robolectric tests. Cloud synchronization with Firebase Firestore (`users/{userId}/saved_places`) is implemented in code and tested manually in emulator; automated verification of cross-device synchronization is not claimed.

---

## 7. Data Storage & Journey Planning

### Data Classification

1. **Local GTFS Seed Data:** `kaunas_gtfs_seed.json` bundled in `app/src/main/assets/` and loaded into Room database (`kaunasgo.db`).
2. **Local Cached Data:** Room SQLite database caches seed stops/routes, user recent searches (`RecentSearchDao`), and saved places (`SavedPlaceDao`). DataStore caches user preferences.
3. **Local Journey Planning (`planOnSeed`):** Offline journey planner operating directly on local GTFS timetables and nearest stop distance calculations. Calculates direct and 1-transfer transit routes (bus and trolleybus) with walk legs and departure/arrival time targeting.
4. **Live External Data Feeds:** Real-time vehicle positions, stop updates, road weather conditions, and forecast APIs fetched via Retrofit when authenticated. **These are implemented client-side integrations; successful live production responses and live data display have not been conclusively verified.**
5. **Optional Backend / OTP Proxy:** Optional remote OpenTripPlanner / proxy routing (`BACKEND_BASE_URL` empty `""` by default). If set, queries proxy endpoints (`v1/plan`, `v1/realtime/vehicles`, `v1/realtime/alerts`).

---

## 8. External APIs and Data Sources

KaunasGo integrates with three primary public data feeds via Retrofit:

```
┌───────────────────────────────┐           ┌───────────────────────────────┐
│       VisiMarsrutai.lt        │           │       Eismo Info (LAKD)       │
│  (Vehicle positions & delays) │           │  (Weather stations & hazards) │
└───────────────┬───────────────┘           └───────────────┬───────────────┘
                │                                           │
                └───────────────────┬───────────────────────┘
                                    │
                                    ▼
                     ┌───────────────────────────────┐
                     │    RequestBudgetTracker       │
                     │  - ETag & Last-Modified cache │
                     │  - 3,000 req/day local cap    │
                     │  - Circuit-breaker backoff    │
                     └──────────────┬────────────────┘
                                    │
                                    ▼
                     ┌───────────────────────────────┐
                     │          Meteo.lt             │
                     │ (Kaunas weather forecast)     │
                     └───────────────────────────────┘
```

### Verified Endpoint Service Definitions (`TransitApiService`)

1. **VisiMarsrutai.lt**
   - Vehicle Positions: `https://www.visimarsrutai.lt/gtfs-realtime/vehicle_positions.json`
   - Stop Time Updates: `https://www.visimarsrutai.lt/gtfs-realtime/trip_updates_stoptimeupdates.json`
2. **Eismo Info / LAKD**
   - Weather Conditions: `https://eismoinfo.lt/weather-conditions-service`
   - Traffic Restrictions & Hazards: `https://restrictions.eismoinfo.lt`
3. **Meteo.lt / LHMT**
   - Forecast Endpoint: `https://api.meteo.lt/v1/places/kaunas/forecasts/long-term`
4. **Optional Backend / OTP Proxy Endpoints** (Active only when `BACKEND_BASE_URL` is set)
   - `v1/realtime/vehicles`, `v1/realtime/alerts`, `v1/plan`

### Client-Side Data Feed Integration

- **Implementation Status:** Client integration implemented. The app includes Retrofit service definitions, Moshi JSON DTO models, and a `RequestBudgetTracker` for per-device rate limiting.
- **Live-Verification Limitation:** Successful live production API responses and live data displayed on MapLibre markers have not been conclusively verified against live production endpoints.

### Per-Device Request Budget System (`RequestBudgetTracker`)
- **Local Per-Device Cap:** Hard ceiling of 3,000 HTTP requests per day tracked locally on each device via `UserPreferencesStore`. This is a client-side quota controller to protect battery life and prevent individual client request flooding, **not a server-wide or provider-wide limit**.
- **Conditional HTTP Requests:** Sends `If-None-Match` (ETag) and `If-Modified-Since` (Last-Modified) headers; processes `304 Not Modified` responses by retaining cached vehicle data and refreshing trip updates.
- **Adaptive Polling TTL:** Automatically scales polling intervals from 60 seconds up to 240 seconds as local daily quota usage exceeds 80% and 95%.
- **Circuit Breaker:** Opens circuit for up to 15 minutes after 3 consecutive network failures to avoid hammering failing endpoints.

---

## 9. Installation and Configuration

### Prerequisites
- **Android Studio:** Ladybug (2024.2.1) or newer.
- **JDK:** Java 11 or higher.
- **Android SDK:** API Level 37 SDK installed.
- **Device / Emulator:** Android 7.0+ (API 24+) with Google Play Services.

### Environment & Secrets Configuration (`.env`)

The project uses the Secrets Gradle Plugin configured in `app/build.gradle.kts`:
```kotlin
secrets {
    propertiesFileName = ".env"
    defaultPropertiesFileName = ".env.example"
    ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")
}
```

1. **Clone Repository:**
   ```bash
   git clone <repository-url>
   cd kaunasgo
   ```

2. **Configure Environment File (`.env`):**
   Copy `.env.example` to `.env` in the root project directory:
   ```bash
   cp .env.example .env
   ```
   *Configuration in `.env`:*
   ```ini
   # Optional: Set remote backend proxy URL (leave empty for local GTFS seed engine)
   BACKEND_BASE_URL=

   # Optional: Set Gemini API key if AI features are enabled
   # GEMINI_API_KEY=your_gemini_api_key
   ```
   The Secrets Gradle Plugin reads `.env` at build time and injects properties into `BuildConfig`.

3. **Configure Firebase Project:**
   - Create a project in [Firebase Console](https://console.firebase.google.com/).
   - Add an Android App with package name `com.aistudio.kaunasgo.ltktqx`.
   - Register development SHA-1 fingerprint (for Google Sign-In).
   - Download `google-services.json` and place it in the `app/` directory (`app/google-services.json`).
   - Enable **Authentication** (Email/Password & Google) and **Cloud Firestore** in Firebase Console.

---

## 10. Build and Test Instructions

### Gradle Build Commands

- **Assemble Debug APK:**
  ```bash
  ./gradlew app:assembleDebug
  ```

- **Run Automated Unit & Robolectric Tests:**
  ```bash
  ./gradlew app:testDebugUnitTest
  ```

### Automated Test Verification (32 Passing Tests)

The test suite consists of **32 passing automated tests** across 5 test classes. These tests verify specific implementation units (journey algorithms, DTO parsing, UI validation, error handling) and do not claim to prove live service behavior:

| Test Class | Passing Tests | Test Type | Coverage Focus |
|---|:---:|---|---|
| `KaunasGoRobolectricTest` | 20 | Robolectric & Compose UI | UI screen rendering, locale switching, error handling, form validation, theme consistency, favourites dialogs. |
| `JourneyPlannerAndFilterTest` | 7 | Unit Tests | Offline GTFS seed journey planning algorithms, transit line filtering, delay calculations, vehicle/alert filtering. |
| `JsonApiParsingTest` | 3 | Unit Tests | Moshi JSON DTO parsing for VisiMarsrutai, Eismo Info, and Meteo.lt endpoints. |
| `ExampleRobolectricTest` | 1 | Robolectric Test | Environment configuration check. |
| `ExampleUnitTest` | 1 | Unit Test | Basic assertion sanity check. |

---

## 11. Project Structure

```
kaunasgo/
├── .env.example                 # Template for environment configuration
├── .gitignore                    # Git untracked files specification
├── build.gradle.kts              # Top-level build configuration
├── settings.gradle.kts           # Module inclusion settings
├── README.md                     # Project documentation
└── app/
    ├── build.gradle.kts          # App module build logic, dependencies, secrets config
    ├── google-services.json      # Firebase Android client configuration
    ├── proguard-rules.pro        # R8 / ProGuard rules
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml
        │   ├── assets/
        │   │   └── kaunas_gtfs_seed.json    # Authentic Kaunas GTFS seed data
        │   ├── java/com/example/
        │   │   ├── KaunasGoApplication.kt  # Application entry point
        │   │   ├── MainActivity.kt         # Single activity hosting Compose UI
        │   │   ├── data/
        │   │   │   ├── auth/              # AuthRepository, Firebase error mapping
        │   │   │   ├── firestore/         # FavouritesRepository, UserProfile models
        │   │   │   ├── local/             # Room DB, DAOs, UserPreferencesStore
        │   │   │   ├── model/             # Domain models & Retrofit Moshi DTOs
        │   │   │   └── remote/            # TransitRepository, BudgetTracker, API
        │   │   ├── di/
        │   │   │   └── AppContainer.kt    # Manual Dependency Injection container
        │   │   ├── domain/
        │   │   │   ├── BilingualPlaceCatalog.kt # Bilingual stop search & translations
        │   │   │   └── KaunasJourneyPlanner.kt   # Seed & proxy journey planner
        │   │   └── ui/
        │   │       ├── MainViewModel.kt   # Core UI state holder
        │   │       ├── alerts/            # Road alerts screen
        │   │       ├── auth/              # Sign in / registration screens
        │   │       ├── components/        # MapLibreView, TicketCards, Logo
        │   │       ├── details/           # Journey itinerary details screen
        │   │       ├── favourites/        # Saved places & favourite routes
        │   │       ├── map/               # Live MapLibre map screen
        │   │       ├── navigation/        # Bottom nav & screen router
        │   │       ├── profile/           # User settings & profile screen
        │   │       ├── results/           # Journey search results screen
        │   │       ├── search/            # Origin/destination picker screen
        │   │       └── theme/             # Color, Typography, Shapes
        │       ├── res/                       # Drawables, layouts, bilingual strings
        │       ├── values/strings.xml     # English string resources
        │       └── values-lt/strings.xml  # Lithuanian string resources
        └── test/
            └── java/com/example/
                ├── ExampleRobolectricTest.kt
                ├── ExampleUnitTest.kt
                ├── JourneyPlannerAndFilterTest.kt # Journey algorithm tests
                ├── JsonApiParsingTest.kt          # DTO & alert parsing tests
                └── KaunasGoRobolectricTest.kt     # Screen & UI flow tests
```

---

## 12. Implementation vs. Verification Status

To ensure complete technical transparency, the table below outlines the exact verification status of each subsystem:

| Subsystem / Feature | Implementation Status | Verification Level | Notes & Limitations |
|---|---|---|---|
| **Local GTFS Journey Planning** | Fully Implemented | **Automated Tests & Emulator** | Verified with `kaunas_gtfs_seed.json` via unit & Robolectric tests. |
| **Bilingual Search & Favourites** | Fully Implemented | **Automated Tests & Emulator** | Verified diacritic normalization, English/LT translations, and Room persistence. |
| **Auth Error & UI Validation** | Fully Implemented | **Automated Robolectric Tests** | Verified UI error mapping, validation rules, and mock Auth state changes. |
| **Google Sign-In Credential Flow** | Fully Implemented | **Manual Emulator Testing** | Verified manually in Android emulator via Credential Manager. |
| **JSON DTO API Parsing** | Fully Implemented | **Automated Unit Tests** | DTO parsing verified via `JsonApiParsingTest`. |
| **Live External HTTP API Feeds** | **Client integration implemented** | **Unverified Live Responses** | Successful live HTTP responses and live API data displayed on MapLibre markers have **not** been conclusively verified against live production endpoints. |
| **OTP / Proxy Backend Routing** | Code Prepared (`BACKEND_BASE_URL`) | **Local Fallback Active** | Default `BACKEND_BASE_URL` is empty (`""`). Live OpenTripPlanner 2 container deployment is optional and not active by default. |

---

## 13. Security and Untracked Files

- **Untracked Sensitive Configuration:**
  - `.gitignore` prevents sensitive credentials and local environment configs from being committed to source control:
    - `.env` (contains API keys and environment variables).
    - `local.properties` (contains local SDK paths).
    - `debug.keystore` and release keystores.
    - IDE workspace settings (`.idea/`, `*.iml`, `.gradle/`, `build/`).
- **Firebase Configuration Security:**
  - `app/google-services.json` contains public client configuration data (App ID, Project ID). Sensitive private keys and service account credentials are **never** stored in the Android app package.
  - Developers configuring their own instance should copy `.env.example` to `.env` and supply their own Firebase project configuration files without committing secrets.

**GitHub Secret Scanning alert (documented):** After publication, GitHub detected a `google_api_key` in `app/google-services.json` in the initial commit. The key was an Android key (auto created by Firebase) with application restrictions set to None. The GitHub alert remains open; see section 9 of the session summary for disposition.

---

## License & Course Context

Developed as a coursework project for **MADT6** (Mobile Application Development Technology).
All public transport GTFS data remains the property of Kaunas public transit authorities and open data sources (VisiMarsrutai.lt, LAKD Eismo Info, LHMT Meteo.lt).