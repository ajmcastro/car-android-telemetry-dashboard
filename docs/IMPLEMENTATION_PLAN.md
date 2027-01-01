# Implementation plan

**Canopy Drive** (project name MazdaTelemetryDashboard): an open-source Android Automotive OS (AAOS) app that shows
weather and short driver alerts while driving, and a full telemetry dashboard while parked. First target: a 2026 Mazda CX-5 with Google
built-in, installed through Google Play internal testing.

**Status: M1 to M7 done. M5 to M8 passed their [car test](CAR_TEST.md#dashboard-and-trips-091) with 0.9.1, except for wrong icons.
1.0 (M8) waits for the [car test of 0.13.1](CAR_TEST.md#louder-alert-and-more-values-0131).** Milestones start only when the owner says so, and each ends with something that can be run and reviewed. On
25 December 2026 the owner started M5 to M8 together, without a pause for the mock-up of M6.

**Changed after the car test of 24 December 2026:** the Mazda refuses the OBD adapter, so version 1 uses the car's own data.
Everything about the adapter waits in [M9](#m9--obd-adapter-later).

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

### 1.2 The car refuses the Bluetooth adapter

**Settled in M2: this Mazda refuses the OBDLink MX+.** The adapter uses Bluetooth Classic, and pairing
ends after a second without the car asking the driver. The findings are kept in [M9](#m9--obd-adapter-later).

**Decision of the owner, 24 December 2026:** go on without the adapter, on what the car offers to apps
(`CarPropertyManager`). That gives speed, gear, outside temperature, fuel and range. It doesn't give engine speed, coolant
temperature, engine load or voltage.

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
temperature stay reserved for system apps. On this Mazda, RPM, odometer and tyre pressure are **not** available (M2). Another
car may differ, so every property is probed at run time.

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
| `AdapterCommand`: allow-list that makes writing to the car impossible | `AdapterCommand` | Ported with its tests in M2 |
| `PIDTable`: formulas with known answers | `PidTable` | M9 |
| `OBDSession`: identify, discover, poll, recover | `ObdSession` | M9 |
| `PollScheduler`: most overdue first, several values per request | `PollScheduler` | M9 |
| `Signal`, `TelemetryHub`: units, age, quality, computed values | `Signal`, `TelemetryHub` | Ported |
| Car profiles in JSON | Same format | M9 |
| `SimulatedCar` | Mock source | The same drive, with the signals this car offers |
| `SimulatedAdapter` | Test transport | M9 |
| Alert design: hold, raise, cool down, clear | `DriverInsightsEngine` | Built from the design |
| Cockpit principles | Parked dashboard | Adapted to Compose and car touch targets |
| `check-private-data.sh` | Same | Extended for Android keystores and Play credentials |
| ExternalAccessory link, iPhone position link | **Not needed** | The car has its own Bluetooth, position and, normally, internet |

Facts that project measured over OBD on a CX-5 are kept in [M9](#m9--obd-adapter-later).

---

## 4. Architecture

### 4.1 Data flow

```mermaid
flowchart LR
    subgraph Sources
        CAR["CarPropertyTelemetrySource"]
        MOCK["MockTelemetrySource"]
        OBD["ObdBluetoothTelemetrySource<br/>M9, later"]
        LOC["LocationSource"]
        METEO["Open-Meteo"]
    end
    CAR --> TR["TelemetryRepository"]
    MOCK --> TR
    OBD -.-> TR
    LOC --> WR["WeatherRepository"]
    METEO --> WR
    TR --> ENG["DriverInsightsEngine"]
    WR --> ENG
    TR --> REC["TripRecorder<br/>SQLite"]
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
4. **Read-only towards the car.** The app never sets a car property. For the adapter, only OBD modes 01, 02, 03, 07, 09
   and 0A can be expressed, enforced by type and by test.
5. **Dependencies are few.** Constructor injection from one `AppContainer`; no dependency-injection framework.

### 4.3 Modules and packages

Two Gradle modules. The split makes the compiler enforce that the logic has no Android dependency.

```
core/                              pure Kotlin/JVM
  domain/                          TelemetryHub, CarValue (units of the car)
  domain/model/                    Signal, Reading, TelemetrySnapshot
  domain/repository/               TelemetryRepository, TelemetrySource
  domain/weather/                  WeatherRepository, Forecast, Position, Track (course and speed)
  domain/insights/                 DriverInsightsEngine, rules, thresholds
  domain/trips/                    TripRecorder, saved table, chart values
  data/                            OpenMeteoService
  obd/                             AdapterCommand, ObdTransport (the rest in M9)
  probe/                           report of the probe screen
  simulator/                       SimulatedCar, SimulatedWeather, MockTelemetrySource
app/                               Android Automotive application
  src/main/     data/telemetry/    Telemetry, CarPropertyTelemetrySource, TelemetryService
                data/weather/      Conditions: weather, alerts and saved places for all screens
                data/location/     vehicle position
                carapp/            CarAppService, Session, screens
                ui/theme/          colours, type, shared components
                ui/setup/          permissions, settings (both flavours)
  src/personal/ ui/parked/         dashboard and trips (this flavour only)
                data/history/      trips, in SQLite
                ui/setup/          probe screen, adapter test
                data/telemetry/    RfcommTransport
  src/store/                       no dashboard
docs/  scripts/  .github/
```

### 4.4 The telemetry interface

The brief asks for one interface with two implementations. This plan keeps that shape and adds one small layer, so that an
adapter can join later without a change to the rest of the app:

- `TelemetrySource`: connects and emits readings. Implemented by `CarPropertyTelemetrySource` and `MockTelemetrySource`,
  and in M9 by `ObdBluetoothTelemetrySource`.
- `TelemetryRepository`: what the rest of the app sees: a stream of snapshots and a connection state. It takes the
  best fresh reading for each signal and records where it came from.

Mock data is never mixed with real data, and is always labelled **DEMO** on screen.

### 4.5 Life cycle

| Situation | Behaviour |
|---|---|
| App open, parked or driving | Telemetry, weather and insights run |
| Another app in front | Continues in a foreground service (`location`) with a visible notification |
| Restrictions begin while the dashboard is open | The system covers it; the app stops drawing. Recording and alerts continue |
| Ignition off, or no data, for a minute | The service stops |
| A stop of more than ten minutes | The next movement starts a new trip |
| Car starts | **Nothing starts by itself** in version 1: the driver opens the app |

---

## 5. Telemetry

### 5.1 Where each signal comes from

Results from the CX-5 are of 24 December 2026 ([car test](CAR_TEST.md#report)).

| Signal | Car property | App permission | On this CX-5 |
|---|---|---|---|
| Speed | `PERF_VEHICLE_SPEED`, m/s | `CAR_SPEED`, asked at run time | Yes, 9 times per second. `PERF_VEHICLE_SPEED_DISPLAY`, the speed of the dial, too |
| Gear | `CURRENT_GEAR`, `GEAR_SELECTION` | `CAR_POWERTRAIN`, normal | Yes. `CURRENT_GEAR` follows gears 1 to 6 while driving |
| Ignition | `IGNITION_STATE` | `CAR_POWERTRAIN`, normal | Yes |
| Outside temperature | `ENV_OUTSIDE_TEMPERATURE`, °C | `CAR_EXTERIOR_ENVIRONMENT`, normal | Yes, in steps of 0.25 |
| Night mode | `NIGHT_MODE` | `CAR_EXTERIOR_ENVIRONMENT`, normal | Yes |
| Fuel level, tank size | `FUEL_LEVEL`, `INFO_FUEL_CAPACITY` | `CAR_ENERGY`, run time; `CAR_INFO`, normal | Yes, **in litres** instead of millilitres |
| Range | `RANGE_REMAINING`, m | `CAR_ENERGY`, run time | Yes |
| Engine speed | `ENGINE_RPM` | `CAR_ENGINE_DETAILED_3P`, run time | No |
| Odometer | `PERF_ODOMETER` | `CAR_MILEAGE_3P`, run time | No |
| Tyre pressure | `TIRE_PRESSURE` | `CAR_TIRES_3P`, run time | No |
| Coolant and oil temperature | `ENGINE_COOLANT_TEMP`, `ENGINE_OIL_TEMP` | `CAR_ENGINE_DETAILED`, system apps only | Can't be asked. Coolant only with an adapter: [M9](#m9--obd-adapter-later) |
| Engine load, voltage | None for ordinary apps | – | Only with an adapter: [M9](#m9--obd-adapter-later) |

Computed: distance from speed over time, and average consumption from the fuel level. Both are marked **estimated**; the
fuel level moves in steps, so consumption only means something over a longer distance.
The [trip of 29 December 2026](CAR_TEST.md#two-full-rows-0121) showed that even 390 km aren't enough: the level fell by about a fifth more than the car's trip
computer counted. The car offers apps neither its average consumption nor the fuel injected.

Since 0.13.0 the pump corrects it: litres filled in, divided by the rise of the level, over the newest five refuellings that the driver entered, from 20 L on.
A refuelling is a level at least 8 L above the last steady one for ten seconds (5 L above the lowest until 0.13.0, but the level climbs after a stop). The factor applies to average use and fuel used, **not** to the litres left in the tank or the low
fuel alert: those follow the car's own gauge, which errs on the safe side.

The app asks the car what it supports. A signal that isn't available has no card, instead of a card with a dash.

### 5.2 Fuel unit

Android defines millilitres, this Mazda answers in litres. No car has a tank below 1 litre or above 1,000 litres, so a tank
size under 1,000 means litres. The rule has a test, and without a tank size no fuel volume is shown.

### 5.3 Targets

- Speed changes on screen within a second of the dial. The car reports it 9 times per second, with gaps of at most
  0.2 s (M3).
- Data is back within 15 s of a restart, without a touch 🚗.
- Old values turn grey and show their age. They never look live.

The car reports most values only when they change. The app therefore asks again: speed every second, the rest every five.
A value counts as old when the car no longer confirms it: speed after 3 s, the rest after 15 s.

---

## 6. Weather and insights

### 6.1 Weather

- **Open-Meteo**, without a key. Free use is limited to non-commercial purposes and under 10,000 calls a day, and its data
  needs attribution, shown in the app and README. An app with ads or payments would need another arrangement.
- Refreshed every 15 minutes, or as soon as a point that matters lies 10 km from the last ones: here, on the way, or a saved
  place. Never more often than every two minutes, except when there is nothing to show for where the car is. After a failure it waits 30 s, then twice as long each time, up to 15
  minutes.
- One request brings two hours in quarters and twelve hours, for up to six points. Rain, snow, gusts and the weather code
  describe the time **before** their stamp, so they are moved to the interval where they belong.
- **Points ahead** lie 10, 20 and 30 minutes down a straight line, from the course and speed of the last four minutes. Standing
  still, there are none. The road may bend: this is a guess, and the alert says "about". A point at sea (height exactly 0 m) counts for
  no alert, and the screen says so.
- The last forecast is kept for twelve hours and shown with its age when offline. Alerts trust it for one hour. More than 25 km
  away from where it was made for, it isn't shown.
- **Location:** precise is asked for, approximate is enough. With approximate, Android blurs the position by about 2 km and gives
  it every ten minutes (measured on Android 13), so alerts about the road ahead come later. In a simulated drive at 100 km/h the app
  still found the right place, and 105 km/h.
- **Privacy:** coordinates are rounded to about 1 km before they are sent or stored. Nothing else about the user is sent. Open-Meteo
  says it keeps server logs, which may contain coordinates, for up to 90 days.

### 6.2 `DriverInsightsEngine`

Every rule follows `condition → holds for N seconds → raise → cool down → clear`, with a separate clearing threshold so
that alerts don't flicker. An insight has a level, at most eight words, what to do, and the values behind it.

Starting thresholds, **to be tuned with real drives in M8**:

| Insight | Condition | Holds | Level |
|---|---|---|---|
| Possible ice | Outside ≤ 3 °C with rain, snow, or humidity ≥ 90 % within 1 °C of the dew point. Freezing rain, here or ahead, at any temperature | 30 s | Caution |
| Heavy rain, or snow | Rain ≥ 7.6 mm/h or fresh snow ≥ 0.5 cm/h, here or in the next 30 min | – | Caution |
| Strong gusts | Gusts ≥ 60 km/h, here or ahead. "Strong crosswind" within about 45° of straight across | – | Caution |
| Fog | Visibility < 1 km, here or ahead. Where it isn't forecast, the weather code for fog | – | Caution |
| Low fuel | Level ≤ 10 % | 60 s | Advisory |
| Data lost | Telemetry silent | 15 s | Advisory |

An alert ends at a second threshold (for example 4 °C, 50 km/h or 13 % fuel) and then stays quiet for five minutes. A gap of up to
a minute in the data doesn't end it.

Points that need care:

- The rules about engine and battery need an adapter and wait in [M9](#m9--obd-adapter-later).
- A stale or missing input **never raises an alert**, and never counts as "all fine" either: the screen then says
  "No alerts, but some data is missing".
- Wording is cautious: "possible ice", not "ice". The app advises; it doesn't replace the car's warnings.

---

## 7. User experience

The two surfaces have different freedom. While driving, Google's host draws the templates, so quality comes from
hierarchy, wording and icons. While parked, the design is ours.

### 7.1 While driving

| Screen | Template | Content |
|---|---|---|
| Now | `ListTemplate` | Weather, the way ahead, the top alert, vehicle values |
| Next hours | `GridTemplate` or `ListTemplate` | Time, icon, temperature, rain |
| Ahead | `ListTemplate` | Points ahead with expected conditions |
| Alerts | `ListTemplate` → `MessageTemplate` | Active insights; one tap for the reason |
| Gauges, `personal` only | `PaneTemplate` | One drawn panel with fuel, range, outside temperature and gear; alerts, this drive and average use beside it |
| All four pages in `personal`, from Car API 8 | `SectionedItemTemplate` | Two rows of drawn cards instead: scales, charts, compass, wind |

Limits that shape it:

- At most five templates per task, so the flow is never more than three deep.
- Row titles stay fixed and changing values go in the secondary text. Otherwise an update counts as a new template,
  and the host closes the app at the limit.
- Updates only on meaningful change. No animation, scrolling text or decorative images.
- While the car moves, the host shows a limited number of items per page, whatever their kind: six on the emulator and in the Mazda, all of them when parked. The first six cards of
  a page therefore say all that matters. The limit is there for safety, so the app doesn't work around it.
- Notifications only for imminent alerts at the current position or ahead.
- "Dashboard" uses a parked-only action, and exists only in `personal`.
- **No speed.** It changes every second, and the host then delays other updates, alerts included (found on 25 December 2026).

### 7.2 While parked

**Principles from the iOS design:** dark and quiet when all is well; colour only for meaning; position before number;
the same thing in the same place; everything has an age.

| Page | Question it answers | Content |
|---|---|---|
| **Overview** | Is everything fine? | One vehicle-state hero, weather now, top insights, key signals as range bars |
| **Drive** | How is this drive going? | Speed over time, distance, gear, outside temperature along the way |
| **Fuel** | How far can I go? | Level, range, estimated consumption |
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
- Charts show real readings only. Nothing moves by itself.
- 60 frames per second on the car's hardware 🚗.
- Designed empty, connecting, offline, permission-denied and demo states.

A mock-up of Overview for approval was planned before M6. The owner gave it up to have the dashboard ready for a drive.

---

## 8. Build and manifest

### 8.1 Toolchain

Stable versions available on 23 December 2026. M1 fixes the exact set in `gradle/libs.versions.toml` after checking that
they work together.

| Item | Version | Item | Version |
|---|---|---|---|
| Android Gradle Plugin | 9.5.3 | Car App Library | 1.8.0 (not the 1.9 alpha) |
| Gradle wrapper | 9.9.4 | Compose BOM | 2026.12.00 |
| Kotlin | 2.5.0 | Database | Built into Android |
| JDK | 25 to build, 17 bytecode | HTTP | Built into Android |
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
| `BLUETOOTH_CONNECT` | Adapter test in `personal` | API 31+; asked while parked |
| `BLUETOOTH_SCAN` | Finding the adapter | API 31+, `neverForLocation` |
| `BLUETOOTH`, `BLUETOOTH_ADMIN` | The same on API 29–30 | `maxSdkVersion=30` |
| `ACCESS_COARSE_LOCATION`, `ACCESS_FINE_LOCATION` | Weather here and ahead; on Android 14 and newer also the service below | Works with coarse only. No background location |
| `INTERNET` | Forecast | `personal` also has `ACCESS_NETWORK_STATE`, for the probe screen |
| `FOREGROUND_SERVICE` and its `LOCATION` type | Listening with another app in front | Declared in Play Console |
| `POST_NOTIFICATIONS` | The notice of that service, imminent alerts | API 33+; optional |
| Car permissions in [5.1](#51-where-each-signal-comes-from) | Vehicle data | Each optional |

Every permission can be refused, and the app keeps working with what is left. Each one enters the manifest together with
the feature that uses it. In 0.3, both flavours have
those for vehicle data, the service and the forecast; `personal` also has those of the probe screen.

### 8.3 Secrets and privacy

- Signing details come from an ignored `keystore.properties` locally. CI builds are unsigned or debug.
- Never committed: VIN, positions, real drives, adapter addresses, keystores, Play credentials.
- `scripts/check-private-data.sh` runs before commits and on every push.
- The VIN is not read.
- No account, analytics or server. Trips stay in the car and can be deleted in the app. Cloud backup is off.
- Trips hold exact positions. A saved table leaves out those within 1 km of both ends.

---

## 9. Milestones

| | Milestone | At the end you can | Size | Car |
|---|---|---|---|---|
| ✅ | [M1](#m1--project-setup-and-open-source-baseline) Setup and OSS baseline | Clone, build and launch an empty template app | S | |
| ✅ | [M2](#m2--first-contact-with-the-car) First contact with the car | Know what this Mazda allows | S | 🚗 |
| ✅ | [M3](#m3--domain-and-telemetry) Domain and telemetry | Receive live or simulated signals | M | 🚗 |
| ✅ | [M4](#m4--weather-and-insights) Weather and insights | Get correct alerts from vehicle and weather data | M | 🚗 |
| 🚗 | [M5](#m5--driving-ui) Driving UI | Use the app while driving | M | 🚗 |
| 🚗 | [M6](#m6--parked-dashboard) Parked dashboard | Explore everything while parked | L | 🚗 |
| 🚗 | [M7](#m7--trips-and-history) Trips and history | Look back at drives | M | 🚗 |
| 🚗 | [M8](#m8--hardening-and-play-readiness) Hardening and Play readiness | Depend on it, and share it | M | 🚗 |
| ⏸ | [M9](#m9--obd-adapter-later) OBD adapter, later | See engine data, if a way into the car is found | L | 🚗 |

🚗 in the first column: built, and waiting for its car test.

```mermaid
flowchart LR
    M1 --> M2 --> M3 --> M4 --> M5 --> M8
    M4 --> M6 --> M7 --> M8
    M8 -.-> M9
```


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

**Decision:** go on with the car's own data, without the adapter ([1.2](#12-the-car-refuses-the-bluetooth-adapter)).

**State on 24 December 2026: done**
- Built: probe screen, read-only adapter commands, Bluetooth link with a time limit, signing, both guides.
- On the emulator, driving covers the probe screen and ends its Bluetooth search, while the template screen stays usable.
- Android files the vehicle speed permission under location, so it asks about location. The probe screen explains this.
- Name: no app called exactly Canopy Drive on Google Play in Portugal or the US; many contain "Canopy". The
  owner searched TMview for Canopy Drive and found nothing. This is a search, not legal advice.
- Versions 0.1.0 to 0.1.2 went to the internal testing track. Play's device catalogue lists two Mazda Connect
  units as supported: Android 13 (API 33), 160 dpi, 8 GB memory. The screen is landscape, 1920 x 1080 px.
- **In the car, 24 December 2026:** install and driving block work, and Canopy opens and stays
  on screen while moving. The car offers most native values, but
  no engine speed, odometer or tyre pressure ([results](CAR_TEST.md#report)).
- The MX+ is refused: see [M9](#m9--obd-adapter-later).
- Internet, GPS and Bluetooth LE are available to apps.
- Fuel comes in litres from this car (tank size 56), not in millilitres. See [5.2](#52-fuel-unit).
- **Fixed in 0.1.1**, found on an Android 13 emulator with the Mazda's resolution: the probe reported every vehicle value
  as unknown, because Android 13 hides who defines a permission. And a Bluetooth search went on after driving off, because
  Android 13 only pauses a covered screen. Work now ends on the car's own driving signal. **Test on API 33 and 35.**

### M3 — Domain and telemetry

**Deliverables**
- Signals, snapshots, hub with age and quality, and computed values: distance and estimated consumption.
- `CarPropertyTelemetrySource`: asks what the car offers, listens for changes, and tells the fuel unit.
- `MockTelemetrySource` with selectable scenarios: normal drive, freezing rain, low fuel, dropped data.
- `TelemetryRepository`, open for a further source.
- Foreground service, and a setup screen for permissions in both flavours.
- The "Vehicle" line in Canopy shows live data.

**Key files:** `core/domain/model/Signal.kt`, `core/domain/repository/TelemetryRepository.kt`, `core/simulator/*`,
`app/data/telemetry/CarPropertyTelemetrySource.kt`

**Verification**
- `./gradlew :core:test`: units, ageing, computed values, both fuel units, missing and refused signals.
- Properties change in the app when changed in the emulator's vehicle controls, on API 33 and 35.
- With every permission refused the app still works and says what is missing.
- 🚗 Speed, temperature, fuel and range match the dials on a 30-minute drive; the rate of speed updates is written down.

**State on 24 December 2026: done with 0.2.0**
- 🚗 The [drive](CAR_TEST.md#live-data-020) passed: values in step with the car, also after the map and after a restart. It had
  16 minutes of movement below 55 km/h, not the 30 minutes planned; M5 brings the next drive.
- **Range, settled on 25 December 2026:** apps get a finer value than the instrument panel, which moves in steps of 10 km until the
  reserve, says the owner from the car's manual. Low fuel still uses the level.
- The core tests cover units, ageing, computed values, both fuel units, failing sources and every scenario.
- On emulators with API 33 and 35: values follow the car, the service goes on behind other apps and ends a minute after the
  ignition, driving blocks the setup screen, and refusing everything leaves a working app that says what is missing.
- Found and fixed on API 35: opening the setup screen from the driving screen crashed. The driving screen lives on a virtual
  display of Google's host, and Android 15 allows no other activity there. **Open screens from the app's own context.**
- "Vehicle" also shows speed, so that it can be compared with the dial. M5 decides whether it stays, and
  whether to use the speed of the dial.
- The demo is chosen in the setup screen and is forgotten when the app ends.
- Left out until a screen needs them: engine speed, odometer and tyre pressure, which this car doesn't offer.
- Not tested: Android older than 13, portrait, a restart of the car service.

### M4 — Weather and insights

**Deliverables**
- `WeatherRepository` with Open-Meteo, cache, age and rounding of coordinates.
- Points ahead from position and heading; saved places.
- `DriverInsightsEngine` with the rules in [6.2](#62-driverinsightsengine), in English and Portuguese.

**Key files:** `core/domain/weather/*`, `core/domain/insights/*`, `core/data/OpenMeteoService.kt`,
`app/data/weather/Conditions.kt`, `app/data/location/CarLocation.kt`

**Verification**
- Every rule has a test where it fires, one where it must not, and one with stale input.
- Weather tests run against recorded answers and a local mock server, never the live service.
- Replaying the normal simulated drive raises no caution or warning.
- With the network off, the last forecast appears with its age.
- 🚗 On the next drive, the weather line fits the place and the sky, also away from where the drive began.

**State on 25 December 2026: done**
- 🚗 The [drive](CAR_TEST.md#weather-and-alerts-030) with 0.4.0 passed, says the owner: 18 minutes of movement, up to 105 km/h, at night in
  clear weather.
- **To watch in M8:** the forecast said 8 °C where the car measured 11 to 12 °C. The ice rule uses the car's own value first.
- Every rule has the three tests. The weather client is tested against a recorded answer of Open-Meteo on a server inside the
  test. An hour of the normal simulated drive raises nothing, with every rule able to check.
- On emulators with API 33 and 35: live forecast, points ahead while moving, recovery after a lost network, the forecast with its
  age after a restart without network, a saved place, location switched off and on, and the demos for frost, low fuel and a storm ahead.
- `NowScreen` got an "Alerts" line, so that alerts can be judged on the next drive. M5 designs the real screens.
- No HTTP library: Android's own is enough for one request. The client lives in `core`, so its tests need no Android.
- Saved places are Home and Work, set in the setup screen with "Save where I am". Nothing has to be typed. Their forecast is
  fetched; M5 and M6 show it.
- Not tested: portrait, Android older than 13.

### M5 — Driving UI

**Deliverables**
- Screens Now, Next hours, Ahead and Alerts; icons for day and night.
- Notifications for imminent alerts.
- States for loading, offline, no permission and no data.

**Key files:** `carapp/screens/*`, `carapp/InsightNotifier.kt`

**State on 25 December 2026: passed in the car with 0.9.1, except for the icons, fixed in 0.9.2**
- 🚗 The [drive](CAR_TEST.md#driving-screens-040) at night passed, says the owner. A real fog alert appeared among the car's notifications
  while the map was in front.
- The photos led to four changes in 0.4.1: a moon for clear nights; points at sea no longer count (a point ahead was 14 °C at night with
  8 °C around the car, probably at sea); an alert that is still ahead says "Be ready to slow down" instead of what to do inside it;
  and the text of a notification follows the alert, without a new sound and not after it was dismissed.
- Now, Next hours, Ahead and Alerts are lists whose titles never change while they are open. Icons take the host's colour.
- The service posts a notification for each new alert and removes it when the alert ends. On the emulators (API 33 and 35) it
  appears behind the bell, not as a pop-up.
- **In the car it is the same: the bell turns red, without pop-up or sound** (owner, about 0.4.0). The app asks for the highest importance, but
  [Android's rule](https://developer.android.com/training/cars/platforms/automotive-os/notifications) lets only calls, messages and navigation pop up,
  and only what pops up makes a sound. Canopy is none of these and doesn't pretend to be.
- **0.9.1 plays its own two soft tones when a weather alert begins** (owner, 25 December 2026), only in `personal`, with a switch in Set up. It asks Android for the
  speakers first, so music gets quieter and a refusal keeps it silent. On the API 33 emulator it played once for two alerts, with the map in front.
  In the car the example is heard over music. The first two real alerts, on 1 January 2027, weren't heard at 100 km/h. 0.13.1 is 12 dB louder.
- **Fault found in the car, fixed in 0.9.2:** wrong icons after an update. See the [car test](CAR_TEST.md#dashboard-and-trips-091).
- On both emulators: ten visits to detail screens while driving, the storm demo and its notifications, no crash.
- Portrait works on the emulator with API 35.
- Every tap measured on the API 33 emulator was answered within 0.3 s, on the driving screens and on the dashboard.
- **The long simulated drive found a fault.** With the speed in the "Vehicle" line, Google's host held back updates 316 times in 11 minutes for coming
  too often. 0.9.0 no longer shows the speed there.
- **Two hours of simulated driving on both emulators, with a detail screen opened every 40 seconds:** the app kept the same process, didn't
  crash and stayed below 37 MB of memory. It never reached the template limit. Cold starts took less than 0.2 s. Updates were held back
  0 times with API 33 and 10 times with API 35.
- **Known fault in Google's older host (1.007.648, on the API 33 emulator), not in the app:** each opened screen leaves about 2 MB behind there. After about
  80 openings Google's process runs out of memory and restarts, in about a second. The list stays visible, the app goes on, and no point of a trip is
  lost. The newer host of the API 35 emulator (1.007.991) doesn't do it. The car has a newer one still (1.007.1030092687).
- 🚗 Read by day and by night (0.9.1), says the owner.
- **Gauges, added in 0.10.0** (owner, 25 December 2026): opened from "Vehicle", drawn by the app and sent as pictures, because the ready-made progress bar needs
  Car API 9 and this car has 8. Only values that this car gives; coolant temperature isn't one of them ([5.1](#51-where-each-signal-comes-from)).
  Measured with a value that changes every second: the host with API 33 shows a new one every 3 seconds, the newer host with API 35 every 10. "Back"
  answers within a second in both. 0.10.0 showed six white tiles, which the owner found ugly in the car. 0.11.0 draws one panel of 480 × 480, the
  largest picture a template shows beside rows. With Gauges open, a low fuel alert came 61 seconds after the level fell, 60 of which the rule waits on purpose.
- **Instruments, added in 0.12.0** (owner, 27 December 2026): the owner liked the panel and missed the same on the other pages, whose right and lower parts were
  empty. Largest cards of `GridSection`: eight in a row on the emulator at the car's 1920 × 940 px, but **seven in the Mazda**, whose cards are larger; a second row in the same section is dropped if it isn't full, so
  each row is a section. Since 0.12.1 each row has at most seven cards.

**Verification**
- Screen tests with `app-testing`, including template refresh and depth limits.
- On the emulator, an hour of simulated driving with changing data without reaching the template limit.
- Opens within 10 s and answers within 2 s, as the guidelines require.
- Landscape and portrait emulators, day and night.
- 🚗 A passenger confirms that text is readable at a glance and alerts arrive at the right moment.

### M6 — Parked dashboard

**Deliverables**
- ~~Approved mock-up of Overview, before its code.~~ Given up by the owner.
- Theme, components (range bar, dial, trend chart, insight card, horizon band) and the pages Overview, Drive, Fuel and
  Weather.
- `UxRestrictionsMonitor` around `CarUxRestrictionsManager`.
- Demo mode from the first screen.

**Key files:** `app/src/personal/ui/parked/*`, `app/src/main/ui/theme/*`, `app/src/main/data/UxRestrictionsMonitor.kt`

**State on 25 December 2026: done, passed in the car with 0.9.1**
- Pages Overview, Drive, Fuel, Weather and Trips, for wide, small and upright screens, by day and by night, in both languages.
- Tests draw 14 states in five layouts, and check touch targets (64 dp), text size (24 sp) and cut texts. The pictures were looked at, but
  the build doesn't compare them: a tiny change of a font would fail it.
- **Changed:** needles and charts don't move. The dashboard is for a standing car, where little changes, and the head unit has less to do.
- `UxRestrictionsMonitor` became a few lines in the activity. The dashboard hides its content by itself, besides the cover of the system.
- On the emulator with API 33, without Play: the button does nothing while driving, and an open dashboard is covered at once.

**Verification**
- Screenshot tests of each page: day, night, landscape, portrait, wide, and every empty state.
- With driving simulated, on an image **without** Play, the dashboard can't be opened, and an open one is covered at once.
- An automated check of touch target and text sizes.
- 🚗 Smooth on the car's hardware, readable in daylight and at night.

### M7 — Trips and history

**Deliverables**
- Storage on the car; automatic trip start and end; storage limit with oldest-first removal.
- Trips page with charts, and alerts on the time axis.
- CSV export with the ends of the route removed by default, where the car offers a place to save it.
- Delete one trip or everything.

**Key files:** `app/data/history/*`, `app/src/personal/ui/parked/trips/*`

**State on 25 December 2026: done, passed in the car with 0.9.1**
- **Changed: Android's own SQLite instead of Room.** Three small tables don't need a library. The database has its first version, so there is no
  migration to test yet.
- **Changed: every second is written at once, not in batches.** That keeps the loss after a sudden end at about a second. Killing the app on the
  emulator lost no point, and the trip went on after the restart.
- One rule for trips: a stop of more than ten minutes ends one, so nothing has to be closed when the car cuts the power. Trips below 300 m are
  dropped.
- **Budget:** 100 MB, oldest trips removed first. The simulated two-hour drive took 0.54 MB, so the limit holds about 370 hours. It recorded 144.69 km of
  144.68 km driven, in 6,822 points, with no gap longer than three seconds while moving.
- On the emulator, an update kept the trips, deleting one trip left the others, and deleting all left nothing.
- The emulators have nothing that manages files, so saving a table ends with a note there. The car has one, and offers its Downloads folder.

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

**State on 25 December 2026: built. The car test of 0.9.1 passed. 1.0 waits for the icons of 0.9.2 in the car**
- **Rules:** the real drives gave one reason for a change, points at sea (0.4.1). Nothing else was tuned, because nothing else is known to be wrong.
- **Shrinking:** the app went from 29.7 MB to 3.1 MB. Names stay readable, so that a crash report can be understood without a key file.
- **Two hours:** see M5 and M7.
- [User guide](USER_GUIDE.md), [architecture guide](ARCHITECTURE.md), [changelog](../CHANGELOG.md) and
  [Play checklist](PLAY_CHECKLIST.md) exist.

**Verification**
- `./gradlew bundlePersonalRelease bundleStoreRelease` from a clean clone, and the private-data check over the whole git
  history.
- 🚗 A drive of two hours or more without a crash or a manual reconnection.
- 🚗 No false warning during a week of normal driving.

**Production is optional and not part of this milestone.** It would need the `store` flavour, Google's car review, and,
for personal developer accounts created after 13 November 2023, a closed test with at least 12 testers for 14 days.

### M9 — OBD adapter, later

**Paused on 24 December 2026.** Version 1 doesn't depend on it. This section keeps what was learned, so that nobody has to
find it out again.

**What it would add:** engine speed, coolant temperature, engine load, system voltage, fuel rate, hybrid battery, warning lamp.

**What was tried** with an OBDLink MX+ (Bluetooth Classic) in the CX-5, Android 13, security patch January 2026

| Attempt | Result |
|---|---|
| Search from the app | Works. The adapter is found |
| Search in the car's Bluetooth settings | The adapter isn't listed. Android lets carmakers limit that list to kinds of devices |
| Pairing from the app (`createBond`) | Android raises a pairing question of type 2 (confirm a code). Pairing ends **after 1 second** with code 1, authentication failed |
| Looking for the question | Never shown, neither on screen nor in the notifications |
| Serial link without pairing (insecure RFCOMM) | `read failed, socket might closed or timeout, read ret: -1` |
| The same code between two emulators | Finds, asks, pairs. So the app's side works up to the data link, which needs a real adapter |

**Conclusion, likely but not proven:** the head unit declines Bluetooth devices that aren't phones. The adapter itself works
with an iPhone. The other explanation, that the adapter ends the pairing, wasn't ruled out with another Android device.

**What can't work**
- Answering the question from the app: `setPairingConfirmation` needs `BLUETOOTH_PRIVILEGED`, which only system apps get.
- Android's pairing without a dialog, for apps that use `CompanionDeviceManager`: in Android 13's phone settings it covers
  another type of question only, and the car settings in Android's source don't have it.

**When to come back:** after a Mazda system update (compare the security patch in Canopy Check), with another car, or if engine
data becomes important enough.

**Steps, each only if the one before succeeds**
1. Repeat steps 5 to 7 of the [car test](CAR_TEST.md). **Canopy Check stays in `personal`** for this. Pair the MX+ with an
   Android phone too, to rule out the adapter.
2. Add an LE test to Canopy Check and try it with an LE device that is already at hand. **Buy no adapter before this works.**
   An OBDLink CX isn't a safe choice: its [notes](https://support.obdlink.com/support/solutions/articles/43000746707-obdlink-cx-adapter-notes)
   describe bonding and encryption, so the car may refuse it in the same way.
3. Port the OBD engine from the iOS project with its tests: `PidTable`, `ObdSession`, `PollScheduler`, profiles,
   `SimulatedAdapter`. Add `ObdBluetoothTelemetrySource`, which goes before the car's own data where both have a signal.
4. Add the engine page and the rules below.

An idea that wasn't examined: the iPhone app reads the adapter and passes the values to the car.

**Already in the code:** `AdapterCommand` (read-only allow-list), `ObdTransport`, `RfcommTransport`, `AdapterProbe`.

**Signals over OBD**

| Signal | PID | Signal | PID |
|---|---|---|---|
| Speed | `0D` | Fuel level | `2F` |
| Engine speed | `0C` | Fuel rate | `5E`, `9D` |
| Coolant temperature | `05`, `67` | Hybrid battery charge, current | `5B`, `9A` |
| Engine load | `04` | Gear | `A4` |
| System voltage | `42`, or `ATRV` at the socket | Odometer | `A6` |

**Facts measured by the iOS project on a CX-5**
- CAN with 29-bit identifiers at 500 kbit/s; about 20 single-value requests per second.
- No oil temperature (`5C`) and no outside temperature (`46`). "Cold engine" must use coolant.
- Recorded on a trip of 295 km on 1 January 2027: coolant 56 °C at the start, 80 °C after 23 minutes, then 75 to 91 °C. The raw fuel level (`2F`) swings by many litres
  while driving. The engine counts the fuel it injects over its lifetime, in steps of 0.01 L: the best source for fuel use.
- The adapter keeps answering with the ignition off, and once stalled completely. Recovery must tell the two apart.
- The adapter serves one device at a time. A paired phone or tablet may take it before the car does.
- No profile has a redline yet, so no alert may depend on one.

**Rules to add to the insights engine**

| Insight | Condition | Holds | Level |
|---|---|---|---|
| Cold engine, high RPM | Coolant < 60 °C and RPM > 3,000 | 2 s | Advisory |
| Engine hot | Coolant ≥ 110 °C | 5 s | Warning |
| Low system voltage | Engine running and < 12.0 V | 60 s | Advisory, then Caution once confirmed |
| Low battery at rest | Engine off, ignition on and < 11.8 V | 60 s | Advisory, then Caution once confirmed |
| Engine warning lamp | Reported on | 5 s | Caution |

The CX-5 is a **mild hybrid**: its voltage may move with charging strategy and engine stop-start, so a simple "below 13 V" rule
would give false alarms.

**Verification**
- Every PID formula against a known answer; whole sessions with slow answers, garbage, disconnection mid-answer and
  ignition off. A test proves that no command that writes to the car can be built.
- 🚗 RPM and speed match the dials at 5 Hz or more for 30 minutes; data returns within 15 s of a restart.
- 🚗 The 12 V battery is unaffected after a week with the adapter plugged in.

---

## 10. Risks

| Risk | Effect | Response |
|---|---|---|
| Car refuses the MX+: **happened in M2** | No engine speed, coolant, voltage or load | Car's own data in version 1; adapter in M9 |
| A Mazda update removes a value | A signal disappears | Probed at run time; signals without a source are hidden |
| Play doesn't offer the app to this car | Can't install | First upload in M2, not at the end |
| `personal` build reaches a reviewed track | Rejection | Separate application ID and manifest check in CI |
| Telemetry alerts judged outside `WEATHER` | `store` rejected | Build flag to remove them |
| False alerts | Driver ignores all of them | Hold, cooldown, stale-input rule, tuning with real drives |
| Head unit slower than the emulator | Stutter | Measured in M6 on the car; drawing kept simple |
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
- [Mazda on the 2026 CX-5](https://news.mazdausa.com/2025-12-02-Mazda-Expands-on-New-In-Vehicle-Technologies-in-2026-CX-5). Its Android version was read in M2: 13
- [OBDLink MX+](https://www.obdlink.com/products/obdlink-mxp/)
- [Open-Meteo terms](https://open-meteo.com/en/terms)
- [iOS project: vehicle data](https://github.com/ajmcastro/car-telemetry-dashboard/blob/main/docs/05-vehicle-data.md) and [cockpit design](https://github.com/ajmcastro/car-telemetry-dashboard/blob/main/docs/03-cockpit-design.md)
