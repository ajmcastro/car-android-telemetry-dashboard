# Implementation plan

**Canopy Drive** (project name MazdaTelemetryDashboard): an open-source Android Automotive OS (AAOS) app that shows
weather and short driver alerts while driving, and a full telemetry dashboard while parked. First target: a 2026 Mazda CX-5 with Google
built-in, installed through Google Play internal testing.

**Status: M1 done, M2 built and waiting for the upload and the car.** Milestones start only when the owner says so, one at a time, and each ends with
something that can be run and reviewed.

Platform facts were checked on 23 December 2026 ([sources](#11-sources)). Anything not proven on the real car is
marked **to verify**, with the milestone that settles it. 🚗 marks a check that needs the car. Emulator results never
count as a 🚗 check.

## Contents

1. [Findings that change the brief](#1-findings-that-change-the-brief)
2. [Decisions needed](#2-decisions-needed)
3. [What is reused from the iOS project](#3-what-is-reused-from-the-ios-project)
4. [Architecture](#4-architecture)
5. [Telemetry](#5-telemetry)
6. [Weather and insights](#6-weather-and-insights)
7. [User experience](#7-user-experience)
8. [Build and manifest](#8-build-and-manifest)
9. [Milestones](#9-milestones)
10. [Risks](#10-risks)
11. [Sources](#11-sources)

---

## 1. Findings that change the brief

### 1.1 The parked dashboard can't go to Play production in this form

The brief combines a `WEATHER` or `IOT` template app with a rich parked Compose dashboard. Google's car quality
guidelines rule out that combination for public release:

- **PE-1**: on AAOS, an app in the weather or IoT category may use its own activities only for setup, settings and
  sign-in while parked. Everything else must go through templates.
- The dashboard can't be released as a separate parked app either. The parked categories are video, games and
  browsers.

**It can still be used in the owner's car.** Internal testing has no car review, and that is the target of this
project. Closed testing is reviewed without blocking; open testing and production are blocked on failure.

**Response:** two build flavours from one codebase.

| Flavour | Contains | Goes to |
|---|---|---|
| `personal` | Template app **and** the parked dashboard | Internal testing, emulator |
| `store` | Template app, plus parked setup and settings only | Any track, if a public release is ever wanted |

The flavours have different application IDs, so a `personal` build can't be promoted to production by mistake.

### 1.2 The Bluetooth link from the head unit is unproven

The OBDLink MX+ uses **Bluetooth Classic**, not Bluetooth LE. On Android that means a serial (RFCOMM/SPP) socket,
which is a standard API. What nobody could confirm is whether **this Mazda** lets a user pair a device that isn't a
phone, and lets an installed app open a socket to it. No report of it working or failing on AAOS was found.

This is the largest risk, so **M2 tests it in the car before the telemetry layer is built on it**.

If the car refuses:

| Fallback | Gives | Cost |
|---|---|---|
| A. `CarPropertyManager` only | Speed, outside temperature, fuel, gear, possibly RPM. No coolant or voltage | None |
| B. Bluetooth LE adapter, such as OBDLink CX | All OBD signals, if the car allows LE | New hardware; same code above the transport |
| C. Mock source | Demo only | None |

### 1.3 `minSdk` must be 29, not 28

`androidx.car.app:app-automotive` 1.8.0 declares `minSdk 29`, and Google states that every car able to run the Car App
Library on AAOS has API 29 or higher. With 28 the manifest merge fails. Forcing it would gain no cars.

`targetSdk = 35` is correct: it is the current Play minimum for AAOS apps.

### 1.4 `distractionOptimized` belongs on one activity only

Only the library's `CarAppActivity` may carry it; marking any other activity leads to rejection. The dashboard
therefore **must not** have it. Leaving it out is what makes the system block the dashboard while driving.
`CarUxRestrictionsManager` is a second layer, used to stop work and to disable the way in. It never infers the state from
gear or speed, because the manufacturer decides when restrictions apply.

The flag is honoured only for apps from a trusted source such as Play, or on emulator images without Play. A sideloaded
build in the car would be blocked while driving.

### 1.5 `WEATHER`, not `IOT`

`IOT` is defined around controlling home devices. Vehicle readings don't fit it. `WEATHER` matches what the driver sees,
and its content must relate to the current or a chosen location. Telemetry alerts inside a weather app are a **review
risk** for `store`, because apps may not include features outside their category (PC-1). So `store` can switch
telemetry alerts off with one build flag.

### 1.6 "Route weather" needs a destination from us

Nothing found lets a weather app read the route from Google Maps. The app offers, honestly labelled:

- **Here**: conditions and the next hours at the current position.
- **Ahead**: conditions at points projected along the current heading. An estimate, not a route.
- **Saved place**: a destination chosen while parked.

A drawn weather map is left out of version 1: the documented way uses the Maps SDK, which needs an API key.

### 1.7 More telemetry is available natively than expected

The current API lists RPM, odometer and tyre pressure under permissions that ordinary apps can request. Coolant and oil
temperature stay reserved for system apps. **Whether the car's Android version and Mazda's implementation offer them is to
verify in M2**, so every property is probed at run time.

---

## 2. Decisions needed

Each has a recommendation. Approving the plan accepts the recommendations unless you say otherwise.

| # | Decision | Recommendation | Why |
|---|---|---|---|
| 1 | Parked dashboard against PE-1 | Two flavours, `personal` and `store` | Keeps the full dashboard in your car and a public release possible |
| 2 | `minSdk` | 29 | See 1.3 |
| 3 | Category | `WEATHER` | See 1.5 |
| 4 | Application ID, **permanent once uploaded** | `io.github.ajmcastro.telemetrydashboard`, with `.personal` added for that flavour | No trademark in an ID that can't change |
| 5 | Name shown to users | **Decided: Canopy Drive** in the store, "Canopy" under the launcher icon. The repository and Gradle project keep their names. Check Google Play and trademark registers before the first upload in M2 | Same family as the iOS project, Canopy. "Mazda" is a trademark, and Play has rules on impersonation. The README carries a "not affiliated" notice |
| 6 | Licence | MIT | Same as the iOS project, so ported logic needs no extra terms |
| 7 | Languages | English and Portuguese (Portugal) | Same as the iOS project |

**Needed from you before M2:** a Google Play developer account, and the Google account signed in to the car, added as
an internal tester. Creating the account, accepting terms and signing in are steps only you can do.

---

## 3. What is reused from the iOS project

The [iOS project](https://github.com/ajmcastro/car-telemetry-dashboard) (working name Canopy) has a tested data engine
and a cockpit design. Its map, weather and alert features are designed but not built, so here those come from the design
documents, not from code.

| iOS part | Here | How |
|---|---|---|
| `AdapterCommand`: allow-list that makes writing to the car impossible | `AdapterCommand` | Ported with its tests |
| `PIDTable`: formulas with known answers | `PidTable` | Ported with its tests |
| `OBDSession`: identify, discover, poll, recover | `ObdSession` | Ported to coroutines |
| `PollScheduler`: most overdue first, several values per request | `PollScheduler` | Ported; pure function of time and state |
| `Signal`, `TelemetryHub`: units, age, quality, computed values | `Signal`, `TelemetryHub` | Ported |
| Car profiles in JSON | Same format | CX-5 profile first |
| `SimulatedCar`, `SimulatedAdapter` | Mock source and test transport | Ported |
| Alert design: hold, raise, cool down, clear | `DriverInsightsEngine` | Built from the design |
| Cockpit principles | Parked dashboard | Adapted to Compose and car touch targets |
| `check-private-data.sh` | Same | Extended for Android keystores and Play credentials |
| ExternalAccessory link, iPhone position link | **Not needed** | The car has its own Bluetooth, position and, normally, internet |

Facts already measured by that project on a CX-5 of this type, which this plan relies on:

- CAN with 29-bit identifiers at 500 kbit/s; about 20 single-value requests per second.
- **No oil temperature (`5C`) and no outside temperature (`46`)** over OBD. "Cold engine" must use coolant.
  Outside temperature has to come from the car's own API or the forecast.
- The adapter keeps answering with the ignition off, and once stalled completely. Recovery must tell the two apart.
- The adapter serves **one device at a time**. A paired phone or tablet may take it before the car does.
- No profile has a redline yet, so no alert may depend on one.

---

## 4. Architecture

### 4.1 Data flow

```mermaid
flowchart LR
    subgraph Sources
        OBD["ObdBluetoothTelemetrySource"]
        MOCK["MockTelemetrySource"]
        CAR["CarPropertyTelemetrySource"]
        LOC["LocationSource"]
        METEO["Open-Meteo"]
    end
    OBD --> TR["TelemetryRepository"]
    MOCK --> TR
    CAR -->|fills gaps| TR
    LOC --> WR["WeatherRepository"]
    METEO --> WR
    TR --> ENG["DriverInsightsEngine"]
    WR --> ENG
    TR --> REC["TripRecorder<br/>Room"]
    ENG --> CA["carapp<br/>templates, driving"]
    WR --> CA
    ENG --> UI["ui/parked<br/>Compose, parked"]
    TR --> UI
    WR --> UI
    REC --> UI
```

### 4.2 Rules

1. **Screens read signals, never PIDs or Bluetooth.** A signal has a unit, a time and a quality: live, estimated or
   stale.
2. **Both UIs share the same repositories and engine.** An alert can't differ between them.
3. **Decisions live in pure Kotlin**, with time passed in, so they are tested in milliseconds without an emulator.
4. **Read-only towards the car.** Only OBD modes 01, 02, 03, 07, 09 and 0A, enforced by type and by test.
5. **Dependencies are few.** Constructor injection from one `AppContainer`; no dependency-injection framework.

### 4.3 Modules and packages

Two Gradle modules. The split makes the compiler enforce that the logic has no Android dependency.

```
core/                              pure Kotlin/JVM
  domain/model/                    Signal, Reading, TelemetrySnapshot, Weather, Insight
  domain/repository/               TelemetryRepository, WeatherRepository, LocationSource
  domain/insights/                 DriverInsightsEngine, rules, thresholds
  obd/                             AdapterCommand, PidTable, ObdSession, PollScheduler, ObdTransport
  simulator/                       SimulatedCar, SimulatedAdapter
app/                               Android Automotive application
  src/main/     data/telemetry/    ObdBluetoothTelemetrySource, CarPropertyTelemetrySource, MockTelemetrySource
                data/weather/      OpenMeteoWeatherRepository
                data/location/     vehicle position
                data/history/      Room database, TripRecorder
                carapp/            CarAppService, Session, screens
                ui/theme/          colours, type, shared components
                ui/setup/          permissions, adapter, settings (both flavours)
  src/personal/ ui/parked/         dashboard (this flavour only)
  src/store/                       no dashboard
docs/  scripts/  .github/
```

### 4.4 The telemetry interface

The brief asks for one interface with two implementations. This plan keeps that shape and adds one small layer, because
the native car API must *fill gaps* in OBD data instead of replacing it:

- `TelemetrySource`: connects and emits readings. Implemented by `ObdBluetoothTelemetrySource`, `MockTelemetrySource` and
  `CarPropertyTelemetrySource`.
- `TelemetryRepository`: what the rest of the app sees: a stream of snapshots and a connection state. It takes the
  best fresh reading for each signal and records where it came from.

Mock data is never mixed with real data, and is always labelled **DEMO** on screen.

### 4.5 Life cycle

| Situation | Behaviour |
|---|---|
| App open, parked or driving | Telemetry, weather and insights run |
| Another app in front | Continues in a foreground service (`connectedDevice`, `location`) with a visible notification |
| Restrictions begin while the dashboard is open | The system covers it; the app stops drawing. Recording and alerts continue |
| Ignition off | Polling slows, the trip closes, the service stops, so the 12 V battery isn't drained |
| Car starts | **Nothing starts by itself** in version 1: the driver opens the app |

---

## 5. Telemetry

### 5.1 Where each signal comes from

| Signal | OBD PID | Native fallback | App permission for the fallback |
|---|---|---|---|
| Speed | `0D` | `PERF_VEHICLE_SPEED` | `CAR_SPEED`, asked at run time |
| Engine speed | `0C` | `ENGINE_RPM` | `CAR_ENGINE_DETAILED_3P`, run time, **not on this car** |
| Coolant temperature | `05`, `67` | None for ordinary apps | – |
| Engine load | `04` | None | – |
| System voltage | `42`, or `ATRV` at the socket | None | – |
| Gear | `A4` | `CURRENT_GEAR`, `GEAR_SELECTION` | `CAR_POWERTRAIN`, normal |
| Fuel level | `2F` | `FUEL_LEVEL` | `CAR_ENERGY`, run time |
| Fuel rate | `5E`, `9D` | None | – |
| Hybrid battery charge, current | `5B`, `9A` | None planned | – |
| Outside temperature | Not on this car | `ENV_OUTSIDE_TEMPERATURE` | `CAR_EXTERIOR_ENVIRONMENT`, normal |
| Odometer | `A6` | `PERF_ODOMETER` | `CAR_MILEAGE_3P`, run time, not on this car |
| Tyre pressure | Not standard OBD | `TIRE_PRESSURE` | `CAR_TIRES_3P`, run time, not on this car |

The app asks both the car and the adapter what they support. A signal that isn't available has no card, instead of a
card with a dash.

### 5.2 Transport

`ObdTransport` opens, sends, receives and closes. Implementations:

- `RfcommTransport` for the MX+.
- `BleTransport`: an interface-level scaffold only, until an LE adapter is available to test with.
- `SimulatedTransport`, which answers the same text commands as the adapter, so tests cover the real session code.

### 5.3 Targets

- RPM and speed at **5 Hz or more** 🚗.
- Data back within 15 s of an engine restart, without a touch 🚗.
- Old values turn grey and show their age. They never look live.

---

## 6. Weather and insights

### 6.1 Weather

- **Open-Meteo**, without a key. Free use is limited to non-commercial purposes and under 10,000 calls a day, and its data
  needs attribution, shown in the app and README. An app with ads or payments would need another arrangement.
- Refreshed every 15 minutes or 10 km, whichever comes first, with backoff on failure.
- The last forecast is kept and shown with its age when offline.
- **Privacy:** coordinates are rounded to about 1 km before they are sent. Nothing else is sent.

### 6.2 `DriverInsightsEngine`

Every rule follows `condition → holds for N seconds → raise → cool down → clear`, with a separate clearing threshold so
that alerts don't flicker. An insight has a level, at most eight words, what to do, and the values behind it.

Starting thresholds, **to be tuned with real drives in M8**:

| Insight | Condition | Holds | Level |
|---|---|---|---|
| Possible ice | Outside ≤ 3 °C with rain, snow, or high humidity near dew point | 30 s | Caution |
| Cold engine, high RPM | Coolant < 60 °C and RPM > 3,000 | 2 s | Advisory |
| Engine hot | Coolant ≥ 110 °C | 5 s | Warning |
| Low system voltage | Engine running and < 12.0 V | 60 s | Advisory, then Caution once confirmed |
| Low battery at rest | Engine off, ignition on and < 11.8 V | 60 s | Advisory, then Caution once confirmed |
| Heavy rain or snow ahead | Forecast at projected points in the next 30 min | – | Caution |
| Strong gusts | Gusts ≥ 60 km/h, stronger wording across the heading | – | Caution |
| Fog | Visibility < 1 km | – | Caution |
| Low fuel | Level ≤ 10 % | 60 s | Advisory |
| Engine warning lamp | Reported on | 5 s | Caution |
| Data lost | Telemetry silent | 15 s | Advisory |

Points that need care:

- The CX-5 is a **mild hybrid**. Its voltage may move with charging strategy and engine stop-start, so a simple
  "below 13 V" rule would give false alarms. The voltage rules are advisory until real data confirms them.
- A stale or missing input **never raises an alert**, and never counts as "all fine" either.
- Wording is cautious: "possible ice", not "ice". The app advises; it doesn't replace the car's warnings.

---

## 7. User experience

The two surfaces have different freedom. While driving, Google's host draws the templates, so quality comes from
hierarchy, wording and icons. While parked, the design is ours.

### 7.1 While driving

| Screen | Template | Content |
|---|---|---|
| Now | `PaneTemplate` | Top insight or "All clear", conditions, outside temperature, next change |
| Next hours | `GridTemplate` or `ListTemplate` | Time, icon, temperature, rain |
| Ahead | `ListTemplate` | Points ahead with expected conditions |
| Alerts | `ListTemplate` → `MessageTemplate` | Active insights; one tap for the reason |

Limits that shape it:

- At most five templates per task, so the flow is never more than three deep.
- Row titles stay fixed and changing values go in the secondary text. Otherwise an update counts as a new template,
  and the host closes the app at the limit.
- Updates only on meaningful change. No animation, scrolling text or decorative images.
- Content limits are read from the host at run time (`ConstraintManager`).
- Notifications only for imminent alerts at the current position or ahead.
- "Open dashboard" uses a parked-only action, and exists only in `personal`.

### 7.2 While parked

**Principles from the iOS design:** dark and quiet when all is well; colour only for meaning; position before number;
the same thing in the same place; everything has an age.

| Page | Question it answers | Content |
|---|---|---|
| **Overview** | Is everything fine? | One vehicle-state hero, weather now, top insights, key signals as range bars |
| **Engine** | What is it doing? | RPM and load, coolant warm-up curve, throttle, power where available |
| **Energy** | How are fuel and battery? | Voltage trend, fuel, consumption, hybrid battery |
| **Weather** | What is coming? | Hours ahead, rain, wind, ice risk, saved place |
| **Trips** | What happened? | History, charts per signal, alerts on the time axis, export |

**Signature element:** a "horizon" band across the top of Overview that joins sky and car. Its light follows the time of
day and the weather, and the state of the vehicle sits on the horizon line. Everything around it stays calm.

**Quality bar:**

- Touch targets at least **64 dp**, 24 dp apart; text at least 24 sp. These are Google's figures for the best tier of
  parked apps.
- Landscape and portrait, wide screens, system bars on any side and display cutouts. No orientation lock.
- A visible way back on every page: the car may have no back button.
- Day and night themes that follow the car. Contrast at least 4.5:1. Colour is never the only sign.
- Needles and charts glide between real readings but never past the latest one.
- 60 frames per second on the car's hardware 🚗.
- Designed empty, connecting, offline, permission-denied and demo states.

Before M6 is coded, Overview is delivered as a mock-up for approval.

---

## 8. Build and manifest

### 8.1 Toolchain

Stable versions available on 23 December 2026. M1 fixes the exact set in `gradle/libs.versions.toml` after checking that
they work together.

| Item | Version | Item | Version |
|---|---|---|---|
| Android Gradle Plugin | 9.5.3 | Car App Library | 1.8.0 (not the 1.9 alpha) |
| Gradle wrapper | 9.9.4 | Compose BOM | 2026.12.00 |
| Kotlin | 2.5.0 | Room | 2.8.5 |
| JDK | 25 to build, 17 bytecode | OkHttp | 5.5.1 |
| `minSdk` / `targetSdk` | 29 / 35 | Coroutines / Serialization | 1.11.0 / 1.13.0 |

`compileSdk` is the lowest level these libraries accept: 37.1, because of Compose. It doesn't change runtime behaviour.

**The build must not run on JDK 17.** Lint 32.5.3 then fails to resolve Android classes inherited through libraries: it
reports false errors and misses calls that are too new for `minSdk`. On JDK 25 the same planted mistakes are found.
`gradle/gradle-daemon-jvm.properties` fixes the JDK, and Gradle downloads it if needed.

On the development Mac: Android Studio, AAOS API 35 images with and without Play, and the virtual device `Canopy_AAOS_35`
(landscape, without Play), and `Canopy_AAOS_33` with the Mazda's Android version and 1920 x 1080 px. **Missing:** an AAOS
image older than API 33.

### 8.2 Manifest

| Entry | Value |
|---|---|
| `uses-feature android.hardware.type.automotive` | required |
| `uses-feature android.software.car.templates_host` | required |
| `uses-feature` for wifi, camera, portrait, landscape, Bluetooth | `required="false"`, so no car is filtered out |
| `meta-data com.android.automotive` | `@xml/automotive_app_desc` with `<uses name="template"/>` |
| `CarAppService` | exported, category `androidx.car.app.category.WEATHER` |
| `CarAppActivity` | launcher, `singleTask`, `distractionOptimized=true` |
| Dashboard and setup activities | **no** `distractionOptimized` |
| `uses-library android.car` | `required="false"` |

| Permission | For | Note |
|---|---|---|
| `BLUETOOTH_CONNECT` | Adapter | API 31+; asked while parked |
| `BLUETOOTH_SCAN` | Finding the adapter | API 31+, `neverForLocation` |
| `BLUETOOTH`, `BLUETOOTH_ADMIN` | The same on API 29–30 | `maxSdkVersion=30` |
| `ACCESS_COARSE_LOCATION`, `ACCESS_FINE_LOCATION` | Weather here and ahead | Works with coarse only. No background location |
| `INTERNET`, `ACCESS_NETWORK_STATE` | Forecast | |
| `FOREGROUND_SERVICE` and its `CONNECTED_DEVICE` and `LOCATION` types | Recording with another app in front | Declared in Play Console |
| `POST_NOTIFICATIONS` | Imminent alerts | API 33+; optional |
| Car permissions in [5.1](#51-where-each-signal-comes-from) | Native fallback | Each optional |

Every permission can be refused, and the app keeps working with what is left. Each one enters the manifest together with
the feature that uses it. In 0.1, `store` has none and `personal` has those of the probe screen.

### 8.3 Secrets and privacy

- Signing details come from an ignored `keystore.properties` locally. CI builds are unsigned or debug.
- Never committed: VIN, positions, real drives, adapter addresses, keystores, Play credentials.
- `scripts/check-private-data.sh` runs before commits and on every push.
- The VIN is used in memory to choose a profile, and is never stored or logged.
- No account, analytics or server. Trips stay in the car and can be deleted in the app. Cloud backup is off.

---

## 9. Milestones

| | Milestone | At the end you can | Size | Car |
|---|---|---|---|---|
| ✅ | [M1](#m1--project-setup-and-open-source-baseline) Setup and OSS baseline | Clone, build and launch an empty template app | S | |
| 🔶 | [M2](#m2--first-contact-with-the-car) First contact with the car | Know what this Mazda allows | S | 🚗 |
| ⬜ | [M3](#m3--domain-and-telemetry) Domain and telemetry | Receive live or simulated signals | L | 🚗 |
| ⬜ | [M4](#m4--weather-and-insights) Weather and insights | Get correct alerts from telemetry and weather | M | |
| ⬜ | [M5](#m5--driving-ui) Driving UI | Use the app while driving | M | 🚗 |
| ⬜ | [M6](#m6--parked-dashboard) Parked dashboard | Explore everything while parked | L | 🚗 |
| ⬜ | [M7](#m7--trips-and-history) Trips and history | Look back at drives | M | 🚗 |
| ⬜ | [M8](#m8--hardening-and-play-readiness) Hardening and Play readiness | Depend on it, and share it | M | 🚗 |

```mermaid
flowchart LR
    M1 --> M2 --> M3 --> M4 --> M5 --> M8
    M4 --> M6 --> M7 --> M8
```

If the M2 car visit has to wait, M3 can go on against the simulator, but that is a decision to take, not the default.

**Every milestone also needs:** `./gradlew build` and the private-data check pass, documents match the app, and no
secret or personal data is in the repository.

### M1 — Project setup and open-source baseline

**Deliverables**
- Gradle project with `core` and `app`, flavours `personal` and `store`, and a version catalog.
- Correct manifest and a "Hello" weather screen on the Car App Library.
- `README.md`, `LICENSE`, `CONTRIBUTING.md`, `CODE_OF_CONDUCT.md`, `SECURITY.md`, `PRIVACY.md`, `.gitignore`,
  `.editorconfig`, issue and pull request templates.
- GitHub Actions: build, unit tests, lint, private-data check. Dependabot.

**Key files:** `settings.gradle.kts`, `gradle/libs.versions.toml`, `app/build.gradle.kts`,
`app/src/main/AndroidManifest.xml`, `app/src/main/res/xml/automotive_app_desc.xml`, `carapp/TelemetryCarAppService.kt`,
`.github/workflows/ci.yml`

**Verification**
- `./gradlew assembleDebug test lint` passes from a clean clone and in CI.
- The app launches on an AAOS API 35 emulator and stays open with driving simulated.
- A check of the merged manifests proves that only `CarAppActivity` has `distractionOptimized`, and that `store` contains no
  dashboard activity.

**State on 23 December 2026**
- Built as described. Tests, lint and manifest checks pass for both flavours, also from a clean copy.
- On the API 35 emulator both flavours open, and stay usable with driving simulated.
- Compose and the other libraries enter the version catalog with the first code that uses them.
- The screen uses the older header calls: the new `Header` needs Car API 7, and the car's level is read in M2.
- All checks pass on GitHub.
- Private vulnerability reporting, which `SECURITY.md` points to, is switched on.

### M2 — First contact with the car

**Goal:** answer the open questions before building on them.

**Deliverables**
- A parked **probe screen** in `personal`: Android and Car API version, template host, screen size and density, the
  native properties offered, Bluetooth state, bonded devices, and a button that opens an RFCOMM socket and sends `ATI`.
- A report that can be read on screen, with addresses and identifiers removed.
- Check that the name Canopy Drive is free to use, before the first upload.
- First signed upload to the AAOS internal testing track, and a written guide for it.
- `docs/CAR_TEST.md` with a checklist and the results.

**Key files:** `ui/setup/ProbeActivity.kt`, `data/telemetry/RfcommTransport.kt`, `docs/PLAY_INTERNAL_TESTING.md`

**Verification**
- Probe works on the emulator, without an adapter and with permissions refused, without a crash.
- 🚗 The app installs from Play in the car, and opens while parked.
- 🚗 The template screen stays usable while driving, checked by a passenger, and the probe screen is blocked.
- 🚗 Pairing with the MX+ and the answer to `ATI`: works or doesn't, written down.

**Decision:** *go* with the MX+, or choose a fallback from [1.2](#12-the-bluetooth-link-from-the-head-unit-is-unproven).

**State on 23 December 2026**
- Built: probe screen, read-only adapter commands, Bluetooth link with a time limit, signing, both guides.
- On the emulator, driving covers the probe screen and ends its Bluetooth search, while the template screen stays usable.
- Android files the vehicle speed permission under location, so it asks about location. The probe screen explains this.
- Name: no app called exactly Canopy Drive on Google Play in Portugal or the US; many contain "Canopy". The
  owner searched TMview for Canopy Drive and found nothing. This is a search, not legal advice.
- Version 0.1.0 is on the internal testing track (24 December 2026). Play's device catalogue lists two Mazda Connect
  units as supported: Android 13 (API 33), 160 dpi, 8 GB memory. The screen is landscape, 1920 x 1080 px.
- **In the car, 24 December 2026:** install, template screen and driving block work. The car offers most native values, but
  no engine speed, odometer or tyre pressure ([results](CAR_TEST.md#report)).
- **Open:** pairing with the MX+. The app finds it, then pairing fails. The cause is unknown. The car showed no pairing
  question, neither on screen nor in the notifications. 0.1.2 reports the reason and can also try without pairing.
- Fuel comes in litres from this car, not in millilitres. M3 must compare it with the tank size before showing it.
- The car's Bluetooth settings may list only some kinds of devices, so pairing has to start in the app.
- **Fixed in 0.1.1**, found on an Android 13 emulator with the Mazda's resolution: the probe reported every vehicle value
  as unknown, because Android 13 hides who defines a permission. And a Bluetooth search went on after driving off, because
  Android 13 only pauses a covered screen. Work now ends on the car's own driving signal. **Test on API 33 and 35.**

### M3 — Domain and telemetry

**Deliverables**
- Signals, snapshots, hub with age and quality, and computed values.
- Ported OBD engine: allow-list, decoding, session, scheduler, profiles.
- `MockTelemetrySource` with selectable scenarios: normal drive, cold start, overheating, weak battery, dropped link.
- `ObdBluetoothTelemetrySource`, `CarPropertyTelemetrySource`, and the repository that merges them.
- Foreground service, and setup screens for permissions and adapter.

**Key files:** `core/domain/model/Signal.kt`, `core/domain/repository/TelemetryRepository.kt`, `core/obd/*`,
`core/simulator/*`, `app/data/telemetry/*`

**Verification**
- `./gradlew :core:test`: every PID formula against a known answer; whole sessions with slow answers, garbage,
  disconnection mid-answer and ignition off.
- A test proves that no command that writes to the car can be built.
- Native properties change in the app when changed in the emulator's vehicle controls.
- 🚗 RPM and speed match the dials at 5 Hz or more for 30 minutes; data returns within 15 s of a restart.

### M4 — Weather and insights

**Deliverables**
- `WeatherRepository` with Open-Meteo, cache, age and rounding of coordinates.
- Points ahead from position and heading; saved places.
- `DriverInsightsEngine` with the rules in [6.2](#62-driverinsightsengine), in English and Portuguese.

**Key files:** `core/domain/repository/WeatherRepository.kt`, `core/domain/insights/*`,
`app/data/weather/OpenMeteoWeatherRepository.kt`, `app/data/location/*`

**Verification**
- Every rule has a test where it fires, one where it must not, and one with stale input.
- Weather tests run against recorded answers and a local mock server, never the live service.
- Replaying the normal simulated drive raises no caution or warning.
- With the network off, the last forecast appears with its age.

### M5 — Driving UI

**Deliverables**
- Screens Now, Next hours, Ahead and Alerts; icons for day and night.
- Notifications for imminent alerts.
- States for loading, offline, no permission and no data.

**Key files:** `carapp/TelemetrySession.kt`, `carapp/screens/*`, `carapp/InsightNotifier.kt`

**Verification**
- Screen tests with `app-testing`, including template refresh and depth limits.
- On the emulator, an hour of simulated driving with changing data without reaching the template limit.
- Opens within 10 s and answers within 2 s, as the guidelines require.
- Landscape and portrait emulators, day and night.
- 🚗 A passenger confirms that text is readable at a glance and alerts arrive at the right moment.

### M6 — Parked dashboard

**Deliverables**
- Approved mock-up of Overview, **before** its code.
- Theme, components (range bar, dial, trend chart, insight card, horizon band) and the pages Overview, Engine, Energy and
  Weather.
- `UxRestrictionsMonitor` around `CarUxRestrictionsManager`.
- Demo mode from the first screen.

**Key files:** `app/src/personal/ui/parked/*`, `app/src/main/ui/theme/*`, `app/src/main/data/UxRestrictionsMonitor.kt`

**Verification**
- Screenshot tests of each page: day, night, landscape, portrait, wide, and every empty state.
- With driving simulated, on an image **without** Play, the dashboard can't be opened, and an open one is covered at once.
- An automated check of touch target and text sizes.
- 🚗 Smooth on the car's hardware, readable in daylight and at night.

### M7 — Trips and history

**Deliverables**
- Room storage written in batches; automatic trip start and end; storage limit with oldest-first removal.
- Trips page with charts, and alerts on the time axis.
- CSV export with the ends of the route removed by default, where the car offers a place to save it.
- Delete one trip or everything.

**Key files:** `app/data/history/*`, `app/src/personal/ui/parked/trips/*`

**Verification**
- Database migration tests, and a test that a killed process loses at most about one second.
- A simulated two-hour drive stays within the memory and storage budget written down in this milestone.
- 🚗 A real drive is recorded without gaps, with distance within 2 % of the trip meter.

### M8 — Hardening and Play readiness

**Deliverables**
- Rules tuned from real drives, with the changes recorded.
- Two-hour soak test, release shrinking (R8), accessibility and translation review.
- User guide with emulator screenshots, architecture guide, changelog, version 1.0.
- Play listing for AAOS: at least two landscape and two portrait screenshots without a car brand, privacy policy, data
  safety form, foreground service declaration.
- A written check of the `store` flavour against each applicable quality guideline.

**Key files:** `docs/USER_GUIDE.md`, `docs/PLAY_CHECKLIST.md`, `CHANGELOG.md`, `app/proguard-rules.pro`

**Verification**
- `./gradlew bundlePersonalRelease bundleStoreRelease` from a clean clone, and the private-data check over the whole git
  history.
- 🚗 A drive of two hours or more without a crash or a manual reconnection.
- 🚗 No false warning during a week of normal driving.
- 🚗 The 12 V battery is unaffected after a week with the adapter plugged in.

**Production is optional and not part of this milestone.** It would need the `store` flavour, Google's car review, and,
for personal developer accounts created after 13 November 2023, a closed test with at least 12 testers for 14 days.

---

## 10. Risks

| Risk | Effect | Response |
|---|---|---|
| Car refuses the MX+ | No coolant, voltage or load | Tested in M2; fallbacks in 1.2 |
| Mazda exposes few native properties | Weaker fallback | Probed in M2; signals without a source are hidden |
| Play doesn't offer the app to this car | Can't install | First upload in M2, not at the end |
| `personal` build reaches a reviewed track | Rejection | Separate application ID and manifest check in CI |
| Telemetry alerts judged outside `WEATHER` | `store` rejected | Build flag to remove them |
| False alerts | Driver ignores all of them | Hold, cooldown, stale-input rule, tuning with real drives |
| Head unit slower than the emulator | Stutter | Measured in M6 on the car; drawing kept simple |
| Phone or tablet takes the adapter first | "Not connected" | Clear message and a step in the guide |
| Flat 12 V battery | Car won't start | Polling stops with the ignition; checked in M8 |
| Weather service changes or fails | No forecast | Behind an interface; cached forecast with age |

---

## 11. Sources

Google
- [Car app quality guidelines](https://developer.android.com/docs/quality-guidelines/car-app-quality) (PE-1, PC-1, SA-1, IT-1, WE-1 to WE-5, UX-1 to UX-3)
- [Parked app categories](https://developer.android.com/training/cars/parked) and [parked apps on AAOS](https://developer.android.com/training/cars/parked/automotive-os)
- [Templated apps on AAOS](https://developer.android.com/training/cars/apps/automotive-os), [weather apps](https://developer.android.com/training/cars/apps/weather), [IoT apps](https://developer.android.com/training/cars/apps/iot)
- [Template restrictions](https://developer.android.com/training/cars/apps/library/template-restrictions)
- [AAOS overview](https://developer.android.com/training/cars/platforms/automotive-os)
- [Distribute to cars](https://developer.android.com/training/cars/distribute) and [testing in real vehicles](https://developer.android.com/training/cars/testing)
- [Target API level](https://developer.android.com/google/play/requirements/target-sdk)
- [Vehicle properties and permissions](https://developer.android.com/reference/android/car/VehiclePropertyIds)
- [Car App Library releases](https://developer.android.com/jetpack/androidx/releases/car-app); `minSdk` read from the published 1.8.0 package
- [Testing requirements for personal developer accounts](https://support.google.com/googleplay/android-developer/answer/14151465)

Vehicle, adapter and weather
- [Mazda on the 2026 CX-5](https://news.mazdausa.com/2025-12-02-Mazda-Expands-on-New-In-Vehicle-Technologies-in-2026-CX-5). The car's Android version wasn't found
- [OBDLink MX+](https://www.obdlink.com/products/obdlink-mxp/)
- [Open-Meteo terms](https://open-meteo.com/en/terms)
- [iOS project: vehicle data](https://github.com/ajmcastro/car-telemetry-dashboard/blob/main/docs/05-vehicle-data.md) and [cockpit design](https://github.com/ajmcastro/car-telemetry-dashboard/blob/main/docs/03-cockpit-design.md)
