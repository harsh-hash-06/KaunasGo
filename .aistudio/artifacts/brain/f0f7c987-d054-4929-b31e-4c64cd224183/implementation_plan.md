# KaunasGo — Final Validated Architecture & Phased Implementation Blueprint

KaunasGo is a Kaunas-first, nationwide-capable Lithuanian public transport Android application built with Kotlin, Jetpack Compose, MapLibre, OpenTripPlanner 2 (OTP2), Firebase Authentication/Firestore, and a centralised Oracle Cloud Always Free caching proxy. This final validated blueprint integrates all MADT6 academic compliance requirements—including genuine JSON Web API parsing, strict authentication gating, and full localization—while preserving the three-screen purple transit visual design and zero-cost infrastructure constraints.

---

## Executive Summary of Final Approved Decisions & Critical Gates

> [!IMPORTANT]
> **Final Approved Project Decisions Locked in This Blueprint**
> 1. **Dual Authentication (Google Sign-In + Email/Password):** The application **must** support **both** Google Sign-In (via Jetpack Credential Manager) and Email/Password authentication (Firebase Auth) before any API access. This will **not** be reduced to Google-only authentication. *(Operational note: Automated AI Studio provisioning configures Google Sign-In automatically, so the Email/Password provider toggle must be enabled in the Firebase Console during Phase 1.)*
> 2. **XML/JSON Web API Strategy (Eismo Info Primary -> Meteo.lt Fallback):** Phase 0 will first probe and verify whether **Eismo Info** (`eismoinfo.lt/weather-conditions-service` and `restrictions.eismoinfo.lt`) provides an accessible, HTTPS-safe, WGS84-compatible JSON endpoint covering Kaunas/Lithuania. If no suitable Eismo Info JSON endpoint passes verification, **Meteo.lt** (`api.meteo.lt/v1/places/kaunas/forecasts/long-term` and `/v1/places`) will serve as the verified fallback JSON Web API, while **VisiMarsrutai / Eismo Info transit feeds** remain active for public transport data.
> 3. **Verified 3,000-Request/Day Budget:** Demand-gated adaptive polling (`~2,500 req/day` worst-case active budget, `500 req/day` reserve) with centralised single-poller caching and 80% / 95% / 100% quota degradation.

---

## A. Assignment Compliance Matrix

| Assignment Requirement (MADT6) | Application Implementation | Data Source | Testing Method | Submission Evidence |
| :--- | :--- | :--- | :--- | :--- |
| **Start code generation with `/grill-me` / `/plan`** | Conducted Grill-Me interview and produced this validated architectural blueprint prior to any code generation. | Project brief, MADT6 PDF, visual reference | Review of planning session & approved blueprint | Approved blueprint artifact & session summary MD |
| **No manual code editing; separate AI sessions for code, review (top 2 fixes), README, git push** | All source changes executed strictly by Android Studio AI Agent across phased sessions; separate post-build sessions for review, README, push, and summary. | Project git history & session logs | Commit history audit & session checklist verification | GitHub repository commit log + Moodle MD summary |
| **Genuine XML/JSON Web API data parsing** | Retrofit + Moshi JSON deserialization of Eismo Info JSON (primary, pending Phase 0 suitability verification) or Meteo.lt JSON (verified fallback), plus VisiMarsrutai JSON trip updates and Backend `/v1/*` JSON. | Primary: `eismoinfo.lt/weather-conditions-service` / `restrictions.eismoinfo.lt`; Fallback: `api.meteo.lt/v1/places/...`; Transit JSON: `trip_updates_stoptimeupdates.json` | Unit tests parsing live-captured JSON fixtures + Phase 0 suitability gate | Passing Moshi parser unit tests + Phase 0 verification log |
| **API provides geographical coordinate fields** | Every parsed transit stop, vehicle, road weather station/restriction (or Meteo.lt forecast place) carries WGS84 `latitude` / `longitude` coordinates (converting LKS94 if encountered in Eismo Info). | Eismo Info JSON (`latitude`/`longitude` or geometry), Meteo.lt (`coordinates: { latitude, longitude }`), VisiMarsrutai GTFS/GTFS-RT | Coordinate bounds assertions (`53.8–56.5°N`, `20.9–26.9°E`) in parser tests | Data model tests + map marker coordinates screenshot |
| **Only authenticated users may send requests to the API** | Unauthenticated users are gated at the Auth screen; all backend `/v1/*` endpoints require a verified Firebase ID Token (`Bearer <jwt>`); client interceptor attaches token only when signed in via Google or Email/Password. | Firebase Auth + Backend JWT verification middleware | Unauthenticated `401` backend test + Compose AuthGate UI test + Retrofit interceptor unit test | Automated test logs showing `401` rejection & sign-in unlock screenshot |
| **External authentication service (e.g. Firebase)** | Firebase Authentication supporting **both** Google Sign-In (Credential Manager) and Email/Password Sign-In (registration, verification, password reset) + Firestore user-scoped saved places. | Firebase Authentication & Firestore Named DB | Google Sign-In + Email/Password flow tests + `firestore.test.js` security rule suite | Passing `firestore.test.js` output + screenshots of both sign-in methods |
| **Display API data on a map (e.g. Google Maps) & filter large datasets** | MapLibre Native Android map rendering OSM vector tiles + toggleable overlays for stops, routes, live vehicles, and Eismo Info / Meteo.lt JSON markers, with live mode/route/severity/search filters. | OpenFreeMap / Lithuania PMTiles + VisiMarsrutai + Eismo Info (or Meteo.lt fallback) | Map filter predicate unit tests + Robolectric UI filter chip interaction tests | Screenshots showing unfiltered vs. filtered Kaunas map layers |
| **All displayed text easily localizable (no hardcoded text)** | 100% of labels, buttons, errors, accessibility descriptions, and plurals stored in English default and Lithuanian (`values-lt`) string resources with in-app language switcher. | Android string resources (`en` + `lt`) | String resource audit (zero literal UI text) + Robolectric `en`/`lt` locale rendering test | Screenshots in English and Lithuanian + resource check |

---

## B. Complete System Architecture

```
┌──────────────────────────────────────────────────────────────────────────────┐
│                     ANDROID CLIENT (KaunasGo — Compose)                      │
│                                                                              │
│  ┌─────────────────────────┐  ┌───────────────────────┐  ┌────────────────┐  │
│  │ Authentication Gate     │  │ Purple Transit UI     │  │ MapLibre Native│  │
│  │ • Google Sign-In        │  │ • Journey Search      │  │ • Vector Map   │  │
│  │   (Credential Manager)  │  │ • Notched Results     │  │ • Satellite/   │  │
│  │ • Email/Password Auth   │  │ • Timeline Details    │  │   Terrain      │  │
│  │   (Mandatory Both)      │  │ • Favourites & Alerts │  │ • Overlays     │  │
│  └────────────┬────────────┘  └───────────┬───────────┘  └───────┬────────┘  │
│               │ Firebase ID Token         │ StateFlow            │ Styles/   │
│               ▼                           ▼                      │ GeoJSON   │
│  ┌───────────────────────────────────────────────────────────────┴────────┐  │
│  │                 MVVM ViewModels & Repository Layer                     │  │
│  │  • AuthRepository (Firebase Auth session + token refresh)              │  │
│  │  • TransitApiRepository (Retrofit + OkHttp AuthInterceptor + Moshi)    │  │
│  │  • FavouritesRepository (Firestore Named DB, user-scoped)              │  │
│  │  • LocalCacheStore (Room Static GTFS + DataStore Preferences)          │  │
│  └────────────────────────────────────┬───────────────────────────────────┘  │
└───────────────────────────────────────┼──────────────────────────────────────┘
                                        │ HTTPS (Authorization: Bearer <Firebase_JWT>)
                                        ▼
┌──────────────────────────────────────────────────────────────────────────────┐
│         ORACLE CLOUD ALWAYS FREE VM (Ampere A1 Flex: 2 OCPU / 12 GB RAM)     │
│         *(Identical Docker Compose Stack Runnable Locally for Dev/Demo)*     │
│                                                                              │
│  ┌────────────────────────────────────────────────────────────────────────┐  │
│  │ Caddy Reverse Proxy                                                    │  │
│  │ • Auto-TLS (Let's Encrypt)  • Per-IP/UID Rate Limit  • Gzip Response   │  │
│  └──────────────────────────┬──────────────────────────┬──────────────────┘  │
│                             │                          │                     │
│                             ▼                          ▼                     │
│  ┌────────────────────────────────────┐   ┌───────────────────────────────┐  │
│  │ Central Cache & Ingestion Proxy    │   │ OpenTripPlanner 2 (OTP2)      │  │
│  │ • Firebase Admin JWT Verification  │   │ • JVM -Xmx4G (Kaunas) / -Xmx7G│  │
│  │ • Single-Flight Request Coalescing │◄──┤ • Pre-built graph.obj         │  │
│  │ • Daily 3,000-Req Budget Enforcer  │   │ • Local GTFS-RT Updater Poll  │  │
│  │ • GTFS-RT Protobuf + Eismo JSON    │   │   (Reads proxy cache, NOT     │  │
│  │   Normalizer & Stale Validator     │   │    visimarsrutai directly)    │  │
│  └──────┬──────────────────────┬──────┘   └───────────────────────────────┘  │
└─────────┼──────────────────────┼─────────────────────────────────────────────┘
          │ Demand-Gated Polling │ Conditional HTTP GET (ETag / Last-Modified)
          ▼                      ▼
┌─────────────────────┐  ┌──────────────────────┐  ┌───────────────────────────┐
│ VisiMarsrutai.lt    │  │ EismoInfo.lt (Prim.) │  │ Firebase Cloud            │
│ • KaunoM.zip / R    │  │ or Meteo.lt (Fallb.) │  │ • Auth (Google + Email/PW)│
│ • *.pb & *.json     │  │ • JSON + Coordinates │  │ • Firestore (Home/Work)   │
└─────────────────────┘  └──────────────────────┘  └───────────────────────────┘
```

### Component Responsibilities
- **Android Application:** Handles authentication UI, MapLibre vector/overlay rendering, local Room static GTFS cache, DataStore user settings, Firestore user favourites, and lifecycle-aware polling of the Oracle backend only while in the foreground.
- **Caddy Reverse Proxy:** Terminates TLS, compresses JSON responses (`gzip`), and protects backend containers from burst abuse.
- **Central Cache & Ingestion Proxy:** The **only** component permitted to contact `visimarsrutai.lt` and `eismoinfo.lt`. Validates incoming Firebase JWTs, parses GTFS-RT `.pb` and Eismo Info/VisiMarsrutai `.json` into normalized schemas, tracks feed freshness, and enforces the 3,000-request daily budget.
- **OpenTripPlanner 2 (OTP2):** Computes multimodal pedestrian + public transport itineraries using pre-compiled OSM + GTFS `graph.obj` and reads `trip_updates.pb` / `service_alerts.pb` exclusively from the local proxy cache (`127.0.0.1`).

---

## C. Data-Flow Diagrams

### 1. Upstream Provider -> Backend Cache -> Android Client
```
┌──────────────────┐   1. Scheduled / Demand-Gated GET    ┌──────────────────────┐
│ VisiMarsrutai.lt │◄─────────────────────────────────────┤ Ingestion Scheduler  │
│ EismoInfo.lt     │   (Conditional ETag / Backoff)       │ (Budget + Breaker)   │
└────────┬─────────┘                                      └──────────┬───────────┘
         │ 2. Raw .pb / .json / .zip                                 │
         ▼                                                           ▼
┌──────────────────┐   3. Validate Timestamp & Match IDs  ┌──────────────────────┐
│ Raw Payload      │─────────────────────────────────────►│ Shared In-Memory +   │
│ Verification     │   (Filter Kaunas/LT, Compute Age)    │ Disk Cache Snapshot  │
└──────────────────┘                                      └──────────┬───────────┘
                                                                     │ 4. Serve Snapshot
                                                                     │    (0 upstream hits!)
┌──────────────────┐   5. HTTPS GET + Bearer Firebase JWT            │
│ Android App      │◄────────────────────────────────────────────────┘
│ (Moshi JSON)     │   6. Coalesced JSON { dataAgeSec, isStale, items[] }
└────────┬─────────┘
         │ 7. Filter by Mode / Route / Severity
         ▼
┌────────────────────────────────────────┐
│ MapLibre Layers + Journey/Alerts UI    │
└────────────────────────────────────────┘
```

### 2. Journey Planning & Auth-Gated Request Flow
```
[User Opens App] ──► [Firebase Auth Check]
                          │
        ┌─────────────────┴─────────────────┐
        ▼ Unauthenticated                   ▼ Authenticated (Valid UID)
[Auth Welcome Screen]               [Attach Firebase ID Token]
(Zero API Calls Permitted)                  │
                                            ▼
                          [Select Origin/Dest + Time Mode]
                                            │
                                            ▼
                          [GET /v1/plan -> Proxy JWT Check -> OTP2]
                                            │
                          ┌─────────────────┴─────────────────┐
                          ▼ OTP2 + Fresh RT                   ▼ RT Missing/Stale
                 [Predicted Journeys]               [Scheduled Journeys +
                 ("Live" Badge)                      "Scheduled" Notice]
```

---

## D. API Request-Budget Calculation (3,000 Requests / Day Cap)

### Core Architecture Rules
- **Upstream vs. Internal Separation:** All 3,000 daily budget limits apply to **Backend -> External Providers**. Android clients send requests solely to our **Backend Cache**; 100 concurrent Android users generate **0 additional upstream requests**.
- **Demand-Gated Idle Sleep:** If zero authenticated Android clients have queried `/v1/realtime/*` or `/v1/plan` within the last **5 minutes** (15 minutes for alerts), the backend pauses upstream polling completely (`0 req/hr` overnight or during idle hours).
- **Single-Flight Request Coalescing:** Concurrent requests arriving at cache expiry share one in-flight upstream fetch lock.

### Conservative Worst-Case Daily Upstream Request Budget
*(Calculated assuming continuous active users for 19 hours/day `05:00–24:00` and idle sleep `00:00–05:00`)*

| Upstream Feed / Endpoint | Active Polling Policy | Active Hours / Day | Est. Daily Requests | Notes & Conditional Caching |
| :--- | :--- | :--- | :--- | :--- |
| `visimarsrutai.lt/gtfs-realtime/vehicle_positions.pb` | Peak `60 s` (12h) / Off-peak `120 s` (7h) | 19h (gated) | **930** | Uses `If-None-Match` / `If-Modified-Since` when supported |
| `visimarsrutai.lt/gtfs-realtime/trip_updates.pb` (or `.json`) | Peak `60 s` (12h) / Off-peak `120 s` (7h) | 19h (gated) | **930** | Shared directly with OTP2 local updater |
| `visimarsrutai.lt/gtfs-realtime/service_alerts.pb` | Every `5 min` (`300 s`) | 19h (gated) | **228** | Low churn; conditional GET |
| `eismoinfo.lt/weather-conditions-service` (or `api.meteo.lt` fallback) | Every `15 min` (`900 s`) | 19h (gated) | **76** | Road weather JSON; replaced 1:1 by Meteo.lt if fallback triggers |
| `restrictions.eismoinfo.lt` (JSON, or omitted if fallback active) | Every `15 min` (`900 s`) | 19h (gated) | **76** | Road works & hazards JSON (converted to `0` if Meteo.lt fallback) |
| `visimarsrutai.lt/gtfs/KaunoM.zip` & `KaunoR.zip` | `HEAD` check `1x / 24h` | Once daily | **2** | Download ZIP only if `ETag`/`Content-Length` changed |
| Free Geocoding Fallback (Nominatim / cached Photon) | Cache-first; max `1 req/sec` | On miss only | **100** | Hard-capped daily allowance (`100/day`) |
| Retries & Health Verification Headroom | Max `2` retries (`2s`, `8s` backoff) | On transient `5xx` | **158** | Never retries `4xx` |
| **TOTAL CONSERVATIVE BUDGET** | — | — | **2,500 / day** | **500 req/day (16.7%) Safety Margin under 3,000 limit** |

### Quota Threshold & Exhaustion Behaviour
- **Normal (`< 80%`, `< 2,400 req`):** Standard `60s/120s/300s/900s` intervals active when users are online.
- **Warning Tier (`80%–95%`, `2,400–2,850 req`):** Backend automatically doubles all polling intervals (`60s → 120s`, `120s → 240s`, `300s → 600s`) and logs a quota warning metric.
- **Critical Tier (`95%–99%`, `2,850–2,999 req`):** Suspend Eismo Info, Service Alerts, and geocoding miss calls; serve cached snapshots for those endpoints; reserve remaining calls solely for active `trip_updates` / `vehicle_positions`.
- **Exhausted (`100%`, `3,000 req`):** Hard upstream lock until `00:00 UTC`. All `/v1/*` endpoints continue operating from the last valid cached snapshots marked `isStale = true` (`quotaExhausted = true`), while OTP2 falls back seamlessly to static GTFS schedules (`Scheduled` mode).

### Client-Side Internal Request Control
- Android client polls `/v1/realtime/vehicles` at **60s** only when the Live Map screen is visible in `Lifecycle.State.STARTED`; pauses immediately on backgrounding or screen navigation away from the map.
- Per-UID rate limit on backend: **60 requests / minute / user** via Caddy/proxy middleware to prevent buggy client loops.

---

## E. Data-Source Validation & Genuine JSON/GTFS-RT Analysis

### Endpoint Inventory & Verification Status

| Data Source & URL | Format | Static vs. Continuous | Availability & Verification Status | Limitations & Notes |
| :--- | :--- | :--- | :--- | :--- |
| **VisiMarsrutai Static Kaunas City** `https://www.visimarsrutai.lt/gtfs/KaunoM.zip` | Static GTFS ZIP (UTF-8, WGS84) | **Static** (updated periodically by municipality) | **VERIFIED** | Contains `routes.txt`, `stops.txt`, `trips.txt`, `stop_times.txt`, `calendar.txt`, `shapes.txt` for Kaunas city. |
| **VisiMarsrutai Static Kaunas Region** `https://www.visimarsrutai.lt/gtfs/KaunoR.zip` | Static GTFS ZIP | **Static** | **VERIFIED** (existence) | Covers suburban/district Kaunas routes; combine with `KaunoM.zip` in OTP2. |
| **VisiMarsrutai Nationwide GTFS** `https://www.visimarsrutai.lt/gtfs/` | Static GTFS ZIPs (multi-municipality) | **Static** | **VERIFIED** (directory) | Enables nationwide expansion by adding Vilnius/Klaipėda/Šiauliai/Intercity feeds to future graph builds. |
| **VisiMarsrutai Vehicle Positions (PB)** `https://www.visimarsrutai.lt/gtfs-realtime/vehicle_positions.pb` | GTFS-RT Protocol Buffers (`FeedMessage`) | **Continuous** | **UNVERIFIED** (Kaunas urban coverage & cadence) | National VINTRA stream; historically focused on intercity/participating carriers. Must verify whether Kaunas city buses/trolleybuses appear and match `KaunoM.zip` `trip_id`s. |
| **VisiMarsrutai Trip Updates (PB)** `https://www.visimarsrutai.lt/gtfs-realtime/trip_updates.pb` | GTFS-RT Protocol Buffers | **Continuous** | **UNVERIFIED** (Kaunas coverage & timestamp reliability) | Primary input for OTP2 GTFS-RT updater if Kaunas `trip_id`s match. |
| **VisiMarsrutai Service Alerts (PB)** `https://www.visimarsrutai.lt/gtfs-realtime/service_alerts.pb` | GTFS-RT Protocol Buffers | **Continuous** | **UNVERIFIED** (Kaunas alert density & language) | Disruption/detour notices; empty feed must be handled gracefully as "0 active transit alerts". |
| **VisiMarsrutai JSON Derivatives** `vehicle_positions.json` & `trip_updates_stoptimeupdates.json` | **JSON** (`FeedMessage` / flattened `StopTimeUpdate`) | **Continuous** | **UNVERIFIED** (live parity with `.pb` & update delay) | Useful as genuine JSON API source, **not assumed interchangeable** with `.pb`. Backend validates schema & matches fields (`trip.trip_id`, `stop_time_update[].stop_id`). |
| **Eismo Info Road Weather JSON (Primary Candidate)** `https://eismoinfo.lt/weather-conditions-service` | **JSON** (array of station objects) | **Continuous** (sensor telemetry) | **PARTIALLY VERIFIED** (endpoint & documented fields: `id`, `stationName`, `latitude`, `longitude`, `airTemperature`, `surfaceTemperature`, `precipitationType`, `visibility`, `surfaceCondition`, `timestamp`; **live Kaunas reachability & payload status UNVERIFIED**) | Primary MADT6 JSON candidate. Investigated first in Phase 0 for HTTP 200 availability, update cadence, and Kaunas station coverage. |
| **Eismo Info Road Restrictions JSON (Primary Candidate)** `http://restrictions.eismoinfo.lt` | **JSON** (Waze CIFS-like) | **Continuous** | **PARTIALLY VERIFIED** (endpoint & fields: `id`, `type`, `subtype`, `description`, `road`, `location`, `startTime`, `endTime`; **HTTPS availability, Kaunas density & CRS [WGS84 vs LKS94/EPSG:3346] UNVERIFIED**) | If HTTP-only or LKS94, backend proxies over TLS and transforms coordinates to WGS84; if inaccessible/unsuitable, triggers Meteo.lt fallback. |
| **Meteo.lt Long-Term Forecast (Approved JSON Fallback)** `https://api.meteo.lt/v1/places` & `https://api.meteo.lt/v1/places/kaunas/forecasts/long-term` | **JSON** | **Periodic** (hourly/3-hour forecast updates) | **VERIFIED** (HTTPS REST JSON with `coordinates: { latitude, longitude }` and `forecastTimestamps[]`: `forecastTimeUtc`, `airTemperature`, `windSpeed`, `totalPrecipitation`, `condition`) | Explicitly named in MADT6 PDF. Activated automatically as the primary JSON Web API if Eismo Info fails Phase 0 suitability checks, while VisiMarsrutai/Eismo Info transit feeds remain active for public transport. |
| **Kaunas Legacy GPS Fallback** `stops.lt/kaunas/gps.txt` | Text/CSV | **Continuous** | **UNVERIFIED** (terms of use & schema stability) | Only investigated if `visimarsrutai.lt` GTFS-RT lacks Kaunas urban vehicles; not enabled without verifying open-data permission. |

### Matching Real-Time Feeds to Static GTFS (`KaunoM.zip`)
- **Primary Key Join:** Match `VehiclePosition.trip.trip_id` and `TripUpdate.trip.trip_id` against `trips.txt` (`trip_id`), resolving `route_id` (`routes.txt` short name e.g. `29G`, `1`, `16`), `direction_id`, `shape_id`, and ordered `stop_times.txt`.
- **Composite Fallback Join:** When `trip_id` is omitted or mismatched, match `(route_id, direction_id, start_time, start_date)` against active `calendar.txt` / `calendar_dates.txt` trips.
- **Unmatched Vehicles:** Vehicles whose `trip_id` / `route_id` cannot be matched to any known static GTFS route are tagged `unmatched = true` (excluded from stop-arrival predictions to avoid false ETAs, optionally shown on map only if valid coordinates exist and labeled `"Unscheduled / Unknown Route"`).
- **Geographical Scope Assessment:** Static `KaunoM.zip` + `KaunoR.zip` fully cover Kaunas city and district, and `visimarsrutai.lt/gtfs/` + `eismoinfo.lt` cover all of Lithuania. However, **live real-time Kaunas municipal bus/trolleybus coverage** inside `visimarsrutai.lt/gtfs-realtime/` remains **UNVERIFIED** until Phase 0 live probing.

---

## F. Security Architecture

### 1. Authentication Flow & Provider Policy (Final Approved: Google + Email/Password)
- **Public Screens (No API Calls):** Welcome/Onboarding & Sign-In/Registration screens are accessible unauthenticated and trigger **zero** backend, MapLibre tile, or Firestore calls.
- **Google Sign-In Flow:** Implemented via Jetpack `CredentialManager`:
  - Silent startup attempt (`GetGoogleIdOption`, 1 option per request).
  - Interactive **"Sign in with Google"** button (`GetSignInWithGoogleOption`, 1 option per request), unwrapping `Context?.findActivity()`, handling `GetCredentialCancellationException` cleanly (`isLoading = false`), and signing out inside `withContext(NonCancellable)`.
- **Email/Password Sign-In Flow (Mandatory Co-Primary Method):**
  - Full Firebase Auth UI supporting **Sign In** (`signInWithEmailAndPassword`), **Create Account** (`createUserWithEmailAndPassword` with email format + minimum 8-character password validation), **Email Verification** (`sendEmailVerification()`), and **Forgot Password** (`sendPasswordResetEmail()`).
  - **Operational Provisioning Requirement:** Automated AI Studio Firebase provisioning configures **Google Sign-In** automatically; therefore, during Phase 1 setup, the **Email/Password** sign-in provider must also be enabled in the Firebase Console (`Authentication -> Sign-in method -> Email/Password -> Enable`) so both providers issue valid Firebase ID tokens identically. Neither method is dropped or converted to Google-only.

### 2. Backend Token Verification & Protected Endpoints
- **Every `/v1/*` endpoint** (except `GET /v1/health` public liveness without sensitive internals) requires `Authorization: Bearer <Firebase_ID_Token>`.
- The Oracle backend validates the JWT signature against Google's Firebase public keys (`Firebase Admin SDK`), checking `aud == <project_id>`, `iss`, `exp`, and non-revoked status. Invalid or missing tokens immediately return `HTTP 401 Unauthorized`.

### 3. Firestore Zero-Trust Security Rules
- Client connects exclusively to the named Firestore database (`R.string.firestore_database_id`), never `(default)`.
- Every read/write under `/users/{uid}/saved_places/{placeId}` and `/users/{uid}/favourite_routes/{favId}` enforces `request.auth != null && request.auth.uid == uid`, strict schema type validation, `createdAt <= request.time`, and zero extra unknown fields.

### 4. API Keys, Secret Management & Abuse Prevention
- **No Client-Side Upstream Keys:** No upstream provider keys or backend admin credentials are ever bundled in the Android APK.
- **Environment Injection:** `BACKEND_BASE_URL` is configured via `.env` / `.env.example` and `BuildConfig` (never hardcoded). Oracle VM stores Firebase Admin service account credentials exclusively via server-side environment/secret files outside git.
- **Abuse Prevention:** Caddy TLS (`HTTPS` only; cleartext traffic disabled in Android `network_security_config` except localhost debug), per-UID rate limiting (`60 req/min`), and strict CORS/input coordinate bounds validation (`Lithuania bounding box`) on `/v1/plan` to prevent arbitrary global routing abuse on OTP2.

---

## G. Error-Handling Strategy

| Failure Scenario | Backend Behaviour | Android Client & UI Behaviour |
| :--- | :--- | :--- |
| **Upstream Feed Timeout / `5xx`** | Exponential backoff (`2s`, `8s`, max 2 retries). After `3` consecutive failures, trip circuit breaker open for `10 min`; serve last valid snapshot with `isStale = true`, `staleReason`. | Display non-blocking top status pill: *"Live updates delayed (X min ago)"*; keep cached stops, routes, and scheduled times usable. |
| **Daily Request Budget Exhausted** | Freeze upstream polling at `3,000/day`; serve cached snapshots (`quotaExhausted = true`) + static OTP2 plans. | Show *"Scheduled mode active — live feed limit reached"* banner; clearly label all arrival times as **Scheduled**. |
| **Stale / Expired Predictions (`> 180 s`)** | Reject expired `StopTimeUpdate`s older than `180 s` (`FeedHeader.timestamp` or `TripUpdate.timestamp` check) so OTP2 does not emit phantom ETAs. | Downgrade arrival badge from **Live** (purple/green) to **Scheduled** (neutral slate) so users are never misled. |
| **Malformed JSON / Protobuf Response** | Catch parse exceptions per entity/feed, log structured diagnostic error, discard corrupt payload, retain prior valid cache snapshot. | Client Moshi adapter uses safe null/default parsing; if a specific endpoint fails, surface localized `UiState.Error` with a `Retry` button without crashing. |
| **Android Network Disconnection** | N/A | Switch seamlessly to Room static GTFS cache (`KaunoM.zip` stops, routes, saved favourites, last viewed itinerary) with an *"Offline — showing saved schedule"* banner. |
| **OTP2 Unavailable Route / No Transit Service** | Return structured `404` / `NO_TRANSIT_CONNECTION` error code (e.g. outside graph bounds or late-night gap). | Show friendly empty-state card suggesting walking-only option, adjusting departure time, or checking origin/destination pins. |
| **Auth Token Expired / Revoked** | Return `HTTP 401 Unauthorized`. | OkHttp Authenticator refreshes `getIdToken(true)` once; if refresh fails, clear session and return cleanly to Auth screen. |

---

## H. Testing Strategy

1. **JSON & Protobuf Parsing Tests (Backend + Android Unit):**
   - Test Moshi deserialization against real captured JSON fixtures from `eismoinfo.lt/weather-conditions-service`, `restrictions.eismoinfo.lt`, `trip_updates_stoptimeupdates.json`, and `/v1/plan` (including missing optional fields, malformed timestamps, and coordinate range validation).
2. **Backend Integration & Budget Tests:**
   - Verify `401` on missing/tampered Firebase JWT; verify 50 concurrent `/v1/realtime/vehicles` requests trigger only `1` upstream fetch; verify circuit breaker opens after 3 `503`s and daily quota stops at `3,000`.
3. **Firestore Security Rules Tests (`firestore.test.js`):**
   - Run `@firebase/rules-unit-testing` against local Firestore emulator (`port 8085`) verifying unauthenticated denial, cross-user isolation, and exact Kotlin-to-Rules field parity.
4. **Repository & ViewModel Unit Tests (`kotlinx-coroutines-test`):**
   - Verify auth gating blocks API calls when signed out, stale-data banner triggers when `dataAgeSec > 180`, and map filter predicates accurately filter by mode/route/severity.
5. **UI, Localization & Accessibility Tests (Robolectric + Compose Test Rule):**
   - Verify `testTag` interactions on Journey Search (`swap_locations_button`, `plan_journey_button`, `favourites_button`), Results cards (absence of ticket prices, presence of duration/walk/transfers), and Map filter chips.
   - Run parametrized locale tests (`en` and `lt`) verifying zero missing keys or truncated layouts.
6. **End-to-End Verification Checklist (Pre-Submission):**
   - Sign in -> Inspect Kaunas map layers -> Filter buses/Eismo alerts -> Search & swap Origin/Destination -> Plan OTP2 journey -> Inspect vertical timeline -> Save/delete Favourite in Firestore -> Toggle Lithuanian language -> Sign out and confirm zero API access.

---

## I. Implementation Phases (For Android Studio AI Agent)

> [!NOTE]
> **Workflow Rule:** Each phase executes in a controlled AI session, inspects existing files before editing, and ends with a passing build + test verification before advancing. Zero manual user code editing.

### Phase 0: Live Feed Probing, Eismo Info Suitability Gate & Backend Setup
- **Objective:** Probe `visimarsrutai.lt` GTFS-RT and run the **Eismo Info JSON Suitability Gate** (falling back to `api.meteo.lt` JSON if Eismo Info is inaccessible/unsuitable while keeping transit feeds), then deploy the Dockerized OTP2 + Central Cache Proxy.
- **Prerequisites:** Oracle Cloud account (or local Docker for initial validation), Geofabrik Lithuania OSM PBF, `KaunoM.zip`, `KaunoR.zip`.
- **Expected Outputs:** Verified Feed & JSON Suitability Report (resolving `UNVERIFIED` flags for `visimarsrutai.lt/*.pb`, `*.json`, and `eismoinfo.lt`; activating `api.meteo.lt` fallback if triggered), pre-compiled `graph.obj`, running `transit-proxy` + `otp2` + `caddy` containers, `/v1/*` authenticated REST endpoints, and backend test suite.
- **Acceptance Criteria:**
  - Documented HTTP status, schema, coordinate CRS (WGS84 vs LKS94), and Kaunas coverage for `eismoinfo.lt`; fallback decision (`Eismo Info` vs `Meteo.lt` JSON) finalized before Phase 2 DTOs.
  - Real JSON fixtures captured; unauthenticated `/v1/plan` and `/v1/realtime/*` return `401`.
  - `50` concurrent client requests produce `1` upstream fetch; `3,000/day` budget cap verified by unit test.

### Phase 1: Firebase Provisioning, Dual Auth Setup, Theme & Localization Base
- **Objective:** Establish `KaunasGo` app identity, adaptive purple launcher icon, Firebase provisioning (Google Sign-In + Email/Password enabled in Firebase Console), Firestore security rules, custom typography (`Plus Jakarta Sans` + `Inter`), purple color tokens, and `en`/`lt` string bundles.
- **Prerequisites:** Phase 0 verified backend URL and JSON API selection.
- **Expected Outputs:** Provisioned Firebase config with **both** Google Sign-In and Email/Password active, verified `firestore.rules` + passing `firestore.test.js`, custom adaptive launcher icon, `Theme.kt`/`Color.kt`/`Type.kt`, and complete `en` + `lt` base `strings.xml`.
- **Acceptance Criteria:**
  - Project compiles cleanly (`compile_applet`).
  - `FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js` passes 100%.
  - Custom launcher icon replaces default template icon; zero hardcoded UI strings.

### Phase 2: Dual Authentication Gate (Google + Email/Password) & Data Layer
- **Objective:** Implement mandatory Authentication UI supporting **both Google Sign-In (Credential Manager) and Email/Password** (Sign In, Register, Forgot Password), Retrofit + Moshi JSON API layer with Firebase JWT interceptor, Room static GTFS cache, and Firestore Favourites repository.
- **Prerequisites:** Phase 1 Firebase provisioning (with Email/Password toggle enabled) & Phase 0 backend endpoints.
- **Expected Outputs:** `AuthScreen` (Google button + Email/Password form + registration/reset tabs) & `AuthViewModel`, `AuthInterceptor`, Moshi DTOs for the Phase 0-verified JSON API (`Eismo Info` or `Meteo.lt` fallback) + GTFS-RT normalized JSON + OTP2 itineraries, Room DAOs, DataStore preferences, and Firestore repository.
- **Acceptance Criteria:**
  - Zero network calls executed while `currentUser == null`; both Google Sign-In and Email/Password sign-in issue valid Firebase ID tokens accepted by backend `/v1/*`.
  - Moshi unit tests pass on real captured JSON fixtures (`Eismo Info` or `Meteo.lt` fallback + backend JSON).
  - Home/Work and Favourites persist per-UID in Firestore named DB.

### Phase 3: Journey Search, Notched Results & Vertical Timeline Details
- **Objective:** Build the three signature purple screens matching the visual reference, wired to real OTP2 itineraries, swap, time chips, and saved places.
- **Prerequisites:** Phase 2 repositories & Phase 0 `/v1/plan` endpoint.
- **Expected Outputs:** Journey Search screen (with mini MapLibre preview, swap, Home/Work, time mode/chips, `Plan Journey` & `Favourites` pills), Journey Results screen (notched gradient purple featured card + white alternative cards showing duration, walking distance, transfers, and `Live`/`Scheduled` badges—zero ticket prices), Journey Details vertical timeline, and Location Search screen.
- **Acceptance Criteria:**
  - Robolectric UI tests pass for `swap`, `plan_journey`, empty/error states, and card metrics.
  - Selected journey renders full polyline and vertical leg timeline accurately.

### Phase 4: Interactive MapLibre Map, Toggleable Layers, Filtering & Alerts
- **Objective:** Implement full-screen MapLibre map with Normal/Satellite/Terrain base layers, independently toggleable transit/Eismo Info overlays, dataset filtering, stop/vehicle bottom sheet, and Alerts screen.
- **Prerequisites:** Phase 2 repositories & Phase 3 journey polylines.
- **Expected Outputs:** Live Map screen with MapLibre Native (`13.8.0`), Layer Selector bottom sheet, mode/route/severity filter bar, runtime `ACCESS_FINE_LOCATION` flow, foreground-only 60s polling, stale-data pill (`> 180s`), and Alerts screen combining `service_alerts.pb` and `eismoinfo.lt` JSON markers.
- **Acceptance Criteria:**
  - Authenticated users view and filter stops, routes, vehicles (where live data exists), and Eismo Info markers on MapLibre with visible attributions.
  - Backgrounding the app stops all client polling; denied location permission degrades gracefully to Kaunas city center.

### Phase 5: Favourites, Profile, Settings, Localization Audit & Final Polish
- **Objective:** Complete Favourites management, Profile/Settings/Language/About screens, adaptive tablet layout (`NavigationRail` / List-Detail), accessibility audit (`48.dp` targets, TalkBack), and full `en`/`lt` verification.
- **Prerequisites:** Phases 1–4.
- **Expected Outputs:** Complete Favourites, Profile, Settings, Language switcher (`AppCompatDelegate.setApplicationLocales`), and Open-Data Attribution screens; full unit + Robolectric test suite passing.
- **Acceptance Criteria:**
  - All tests pass (`./gradlew :app:testDebugUnitTest`).
  - Zero hardcoded UI strings across all composables; English and Lithuanian screens verified.
  - Ready for separate AI Code Review (implementing top 2 fixes), `README.md`, GitHub push, and Moodle session summary MD sessions.

---

## J. Risk Register

| Category | Risk | Likelihood | Impact | Mitigation |
| :--- | :--- | :--- | :--- | :--- |
| **Data** | `visimarsrutai.lt` GTFS-RT lacks Kaunas urban bus/trolleybus feeds | Medium | High | Probe in Phase 0; degrade cleanly to static `KaunoM.zip` schedules labeled **Scheduled**; investigate `stops.lt` terms only if legitimately open. |
| **Academic** | Evaluators reject Protobuf-only parsing under XML/JSON rule | Low | High | Integrate genuine `eismoinfo.lt` JSON + `trip_updates_stoptimeupdates.json` + Backend JSON parsed via Moshi, mapped explicitly in Section A. |
| **Technical** | Automated Firebase provisioning enables Google Sign-In only; Email/Password disabled until toggled | High | Low | Enable Email/Password provider in Firebase Console during Phase 1 and verify both flows in Phase 2 tests. |
| **Free Hosting** | Oracle Always Free ARM capacity unavailable in chosen region | Medium | High | Keep full backend in portable Docker Compose for instant local/demo execution while retrying OCI provisioning. |
| **Free Hosting** | OTP2 graph build OOMs on 12 GB Oracle VM | High | Medium | Pre-build `graph.obj` on workstation (`-Xmx16G`) and upload compiled graph artifact to VM (`-Xmx4G`–`7G` runtime). |
| **Operational** | `eismoinfo.lt` unsuitable (HTTP-only, LKS94 CRS, or sparse Kaunas data) | Medium | Medium | Execute Phase 0 suitability gate first; if unsuitable, activate verified `api.meteo.lt` JSON fallback automatically while retaining transit feeds. |
| **Operational** | OpenTopoMap (`500k tiles/mo`) or EOX (non-commercial) terms breached | Low | Medium | Set custom `User-Agent`, disable bulk pre-fetching, enforce caching, and display mandatory visible attributions. |

---

## K. Final Decision Register

### 1. Final Approved Project Decisions (Locked)
- **Dual Authentication (Locked):** The app **must** support **both Google Sign-In (Credential Manager) and Email/Password authentication** via Firebase Auth before any API access. It will never be converted to Google-only.
- **XML/JSON Web API Strategy (Locked):** Phase 0 **must** first investigate and verify whether `eismoinfo.lt` provides a suitable, accessible JSON endpoint satisfying MADT6's XML/JSON Web API requirement. If no suitable Eismo Info JSON endpoint is available, **`api.meteo.lt` (`https://api.meteo.lt/v1/places/...`)** serves as the verified JSON fallback API while retaining VisiMarsrutai / Eismo Info for public transport data.
- **Geographic Strategy:** Nationwide Lithuanian architecture with Kaunas-first verified implementation.
- **Map Engine:** MapLibre Android SDK + OpenStreetMap-derived permitted tiles (no Google Maps SDK or paid Places/Directions APIs).
- **Routing Engine:** OpenTripPlanner 2 combining OSM pedestrian network, static GTFS, and compatible GTFS-RT.
- **Hosting Strategy:** Oracle Cloud Always Free VM (`Ampere A1`, $0/mo, no paid upgrades) running OTP2 and centralised GTFS-RT cache, with local Docker fallback for development/demos.
- **Visual Direction:** Three-screen purple/lavender UI reference (`#8651CC` / `#6335A8` / `#EAE6F5`), **KaunasGo** branding, English default + Lithuanian (`values-lt`) localization, and **Favourites + verified trip metrics** replacing unsupported ticket purchasing/prices.
- **Request Cap:** Centralised single-poller architecture capped at `<= 3,000` upstream requests/day (`~2,500 req/day` peak active budget).

### 2. Verified Facts vs. Items Requiring Phase 0 Investigation
- **Verified Facts:**
  - `KaunoM.zip` and `KaunoR.zip` exist as standard UTF-8/WGS84 static GTFS archives on `visimarsrutai.lt/gtfs/`.
  - `api.meteo.lt/v1/places` and `api.meteo.lt/v1/places/kaunas/forecasts/long-term` return documented JSON with WGS84 `coordinates` and `forecastTimestamps[]` (ready as fallback).
  - `eismoinfo.lt/weather-conditions-service` and `restrictions.eismoinfo.lt` are documented public endpoints returning JSON road weather and restriction objects.
  - Oracle Always Free Ampere A1 offers up to `2 OCPUs`, `12 GB RAM`, `200 GB` block storage, and `10 TB/mo` egress at `$0/month`.
- **Requiring Phase 0 Verification (`UNVERIFIED`):**
  - Whether `visimarsrutai.lt/gtfs-realtime/*.pb` and `*.json` include Kaunas urban buses/trolleybuses matching `KaunoM.zip` `trip_id`s, their actual refresh cadence, and `ETag`/`Last-Modified` header support.
  - Whether `eismoinfo.lt/weather-conditions-service` and `restrictions.eismoinfo.lt` return HTTP 200 JSON reliably over HTTPS, use WGS84 vs. LKS94 (`EPSG:3346`) coordinates, and provide adequate Kaunas-area coverage (determining whether `Meteo.lt` fallback triggers).

### 3. Operational Setup Steps (No Unresolved Product Decisions Remaining)
All product and architectural decisions are now locked. The only non-code operational action during implementation is enabling the **Email/Password** sign-in toggle in the Firebase Console during Phase 1 alongside automated Google Sign-In provisioning.

---

## Concise Blueprint Update Summary
- **What Changed:** Locked **Google Sign-In + Email/Password** as a permanent non-negotiable requirement across Auth, Architecture, Traceability, Phases, and Decision Register; codified the **Eismo Info primary -> Meteo.lt fallback** JSON Web API verification gate in Phase 0; added verified JSON schema fields for both APIs; and clearly separated verified facts from `UNVERIFIED` Phase 0 checks.
- **What Remains Uncertain (`UNVERIFIED`):** Live Kaunas coverage and update frequency in `visimarsrutai.lt/gtfs-realtime/`, conditional HTTP header support, and live HTTPS/WGS84 suitability of `eismoinfo.lt` endpoints (all resolved during Phase 0 before Phase 2 DTO implementation).
- **Decisions Requiring Your Approval:** None—all architectural and product decisions are now recorded as final.

