# KaunasGo --- MADT6 Project Session Summary

## 1. Project overview

**Project:** KaunasGo\
**Platform:** Android\
**Repository:** https://github.com/harsh-hash-06/KaunasGo\
**Course:** MADT6

KaunasGo is an Android public-transit and navigation application focused
on Kaunas, Lithuania. Its intended features include bilingual place/stop
search, journey planning, favourites, map visualisation, Firebase
authentication, and integrations for transit and road-weather data.

The project was developed with AI assistance. The user provided
requirements, made product decisions, reviewed outputs, tested the
application, and coordinated separate AI sessions. Source-code changes
were delegated to the Android Studio AI Agent; the user did not manually
edit source code.

## 2. User decisions and requirements

The user established or confirmed these decisions:

-   Use the name **KaunasGo**, with Kaunas as the initial focus.
-   Support English and Lithuanian.
-   Use a purple/lavender visual theme based on the supplied reference.
-   Use MapLibre and OpenStreetMap-based mapping rather than paid
    Maps APIs.
-   Use Firebase Authentication with Google Sign-In and Email/Password.
-   Include favourites rather than ticket purchasing.
-   Investigate Eismo Info/Visimarsrutai JSON APIs for the assignment's
    API requirement.
-   Prefer free services and avoid unexpected paid API usage.
-   Distinguish source implementation, automated tests, emulator checks,
    and successful live external API responses.
-   Avoid spending time on optional OTP infrastructure unless required
    by the assignment.

## 3. Planning, generation and UI refinement

A separate planning session clarified the application scope,
architecture, data sources, authentication, map technology, costs, and
implementation phases.

Key decisions included Kaunas-first implementation, MapLibre, Firebase
authentication, local GTFS seed data and local journey-planning
fallback, and investigation of JSON endpoints. GTFS-Realtime and OTP
were treated as enhancements rather than assumptions about the
assignment's core requirements.

The initial project was generated with Google AI Studio and refined
through Android Studio AI Agent sessions. The user requested or
reviewed: - A more distinctive application logo and clearer profile
terminology. - More readable email/password fields. - Bilingual place
search. - Working map access and location selection. - A clear way to
add places to Favourites. - Visible map zoom controls and improved
spacing. - Stability when opening and leaving the map.

The user manually checked bilingual search and later reported that the
application was running smoothly and that map zoom controls worked
without overlapping.

## 4. Android Studio implementation and testing

The Android Studio AI Agent inspected and modified the project, built
the application, and ran tests.

Reported implementation areas include Firebase Authentication, MapLibre,
bilingual place search, local GTFS seed data, local journey-planning
fallback, Room favourites, Firestore integration, transit/weather API
clients and DTOs, and client-side request-budget controls.

### Build and automated tests

The latest code-review report recorded: - `app:assembleDebug` completed
successfully. - `:app:testDebugUnitTest` completed with **32 passing
tests**.

These results demonstrate a successful debug build and passing automated
tests at the time of those runs. They do not prove that every external
service works in production.

### Emulator/manual checks reported by the user

The user reported that: - Google Sign-In completed successfully after
adding a Google account to the emulator. - The application opened and
ran smoothly. - The Plan screen was visible. - Map zoom controls worked
without overlapping.

The available conversation does not establish a complete end-to-end
manual test of every screen, external feed, or backend workflow.

## 5. Separate formal code-review session

A separate AI session was used for the assignment's code-review
requirement. The review identified two high-priority issues, and the
Android Studio AI Agent implemented changes.

### Change 1 --- Backend authentication protection

The review identified that backend proxy requests could proceed when
Firebase ID-token retrieval failed.

The implementation was changed so that: - OkHttp API requests require a
signed-in Firebase user. - Requests to a configured backend additionally
require a non-empty Firebase ID token. - The token is attached as a
Bearer token to the backend request. - Failure to obtain the token
blocks the backend request.

A test was added for rejecting unauthenticated backend requests. This is
client-side protection; server-side Firebase token validation remains
the backend's responsibility.

### Change 2 --- GTFS-Realtime HTTP 304 handling

The review identified that a vehicle-position HTTP 304 response could
prevent trip-update polling.

The implementation was changed so that cached vehicle data is retained
on HTTP 304, trip updates can be polled independently, and cached
vehicles can be remapped using the latest stop-delay updates.

A regression test was added. The suite subsequently reported 32 passing
tests.

**Verification caveat:** The test implementation should be reviewed to
ensure the 304 regression assertions cannot silently be skipped when
Firebase test authentication is unavailable.

## 6. Request-budget correction session

A separate focused session addressed the client-side daily request
budget.

The Android Studio AI Agent reported: - An atomic reservation mechanism
guarded by a coroutine mutex. - Forced refreshes no longer bypassing the
budget check. - Reservations counted before upstream requests. - Tests
for concurrent reservations, forced requests, failures, and HTTP 304
accounting.

The reported result was 30 passing tests after this focused change,
followed by 31 and then 32 passing tests after later verification.

**Limitation:** The 3,000-request daily counter is stored locally per
device. It is not a shared, provider-wide or server-enforced quota
across all installations.

## 7. API and data-source verification

The source contains Retrofit client definitions and DTOs for these
endpoints:

-   `https://www.visimarsrutai.lt/gtfs-realtime/vehicle_positions.json`
-   `https://www.visimarsrutai.lt/gtfs-realtime/trip_updates_stoptimeupdates.json`
-   `https://eismoinfo.lt/weather-conditions-service`
-   `https://restrictions.eismoinfo.lt`
-   `https://api.meteo.lt/v1/places/kaunas/forecasts/long-term`

Optional backend endpoints are defined for realtime vehicles, alerts,
and journey planning. The project also includes local GTFS seed data and
local journey-planning fallback logic.

**Important limitation:** The available reports confirmed endpoint
definitions and sample JSON/DTO parsing tests, but did not demonstrate
successful live production HTTP responses or conclusively demonstrate
live production API data displayed as MapLibre markers. Optional
OTP/backend deployment was not verified; the backend base URL was
reported as empty by default.

## 8. Separate documentation session

A separate documentation session created and refined the root
`README.md`.

The README describes project purpose and features, architecture,
authentication, map styles and limitations, search, favourites, journey
planning, API endpoints, request-budget behaviour, setup, build/test
instructions, project structure, and implementation/verification
limitations.

Accuracy corrections included: - Correcting API endpoint paths to match
Retrofit definitions. - Clarifying that live production API responses
and live map data were not conclusively verified. - Clarifying that the
3,000-request counter is per device, not global. - Updating the
automated-test count to 32 based on the latest reported test run. -
Clarifying Firebase authentication and token behaviour. - Clarifying
that cross-device Firestore synchronization has not been independently
verified. - Stating that public map tile-service usage has fair-use
limitations.

The final README correction states that Firestore synchronization is
implemented and manually tested in the emulator, but cross-device
synchronization has not been independently verified.

## 9. GitHub publication and security alert

The project was shared from Android Studio to GitHub.

**Repository:** https://github.com/harsh-hash-06/KaunasGo

The repository description used was:

> KaunasGo is an Android public transit and navigation app for Kaunas,
> Lithuania. Built with Jetpack Compose, Firebase and MapLibre,
> featuring bilingual stop search, local GTFS journey planning,
> favourites, and integrations for transit and road-weather data.

### GitHub Secret Scanning alert

After publication, GitHub detected a `google_api_key` in
`app/google-services.json` in the initial commit.

The user inspected the associated Google Cloud API key: - It was named
**Android key (auto created by Firebase)**. - Application restrictions
were set to **None**. - API restrictions showed 25 selected APIs. - The
user confirmed that the Google Cloud project matched the Firebase
project used by KaunasGo.

The key was not revoked during the recorded session. No replacement key
was created. The GitHub alert remained open.

**Outstanding security action:** Verify the selected API allowlist and
Firebase security configuration. Decide whether additional restrictions
are appropriate for this Firebase-generated key. Do not claim the alert
is resolved until the key and exposure have been properly assessed.

## 10. Current status and remaining work

  -----------------------------------------------------------------------
  Area                                Status
  ----------------------------------- -----------------------------------
  Android project generated and       Implemented
  refined                             

  Debug build                         Reported successful

  Automated unit/Robolectric tests    32 passing in latest reported run

  Google Sign-In                      User reported successful emulator
                                      sign-in

  Bilingual search                    Implemented and user checked

  Map and zoom controls               User reported working smoothly

  Formal code review                  Separate session completed; two
                                      high-priority changes implemented

  README documentation                Created and corrected

  GitHub repository                   Published

  Live production API responses       Not conclusively verified

  Live API data displayed on MapLibre Not conclusively verified

  OTP/backend deployment              Not verified; optional backend
                                      configuration reported empty by
                                      default

  Cross-device Firestore sync         Not independently verified

  GitHub Google API key alert         Open; requires security review

  Moodle submission                   Still to be completed
  -----------------------------------------------------------------------

## 11. Moodle submission checklist

1.  Confirm the GitHub repository is accessible to the evaluator.
2.  Review the repository for accidentally committed secrets or private
    credentials.
3.  Resolve or accurately document the GitHub Secret Scanning alert.
4.  Save this session summary as an `.md` file.
5.  Include the GitHub repository URL in the Moodle submission.
6.  Include screenshots or other evidence required by the assignment.
7.  Do not claim live API-to-map functionality unless it has been
    demonstrated and verified.

------------------------------------------------------------------------

**Summary:** KaunasGo has been generated, refined, reviewed in a
separate AI session, documented, built, tested, and published to GitHub.
Remaining work includes the GitHub key-alert security review, final
evidence collection, and Moodle submission. Live production API-to-map
behaviour and cross-device Firestore synchronization remain explicitly
unverified.

**Final test count:** 32 automated tests passing (latest reported run).
Debug build: successful.