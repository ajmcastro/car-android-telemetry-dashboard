# Architecture guide

For people who want to change the code. The reasons behind larger decisions are in the
[implementation plan](IMPLEMENTATION_PLAN.md).

## The idea

One set of data, two surfaces. Google's host draws the driving screens from templates; the app draws the parked dashboard itself.
Both read the same values, so they can't contradict each other.

```mermaid
flowchart LR
    CAR["Car properties"] --> HUB["TelemetryHub"]
    SIM["Simulated car"] --> HUB
    GPS["CarLocation"] --> COND["Conditions"]
    NET["OpenMeteoService"] --> COND
    HUB --> COND
    COND --> ENG["DriverInsightsEngine"]
    ENG --> DRIVE["carapp: driving"]
    ENG --> NOTE["InsightNotifier"]
    ENG --> PARK["ui/parked: dashboard"]
    HUB --> REC["TripRecorder"]
    ENG --> REC
    GPS --> REC
    REC --> DB[("Trips, SQLite")]
    DB --> PARK
```

## Where things are

| Place | Holds | Rule |
|---|---|---|
| `core/domain` | Signals, weather, alert rules, trips | No Android. Time is passed in, so tests don't wait |
| `core/simulator` | Invented car, weather and trips | Always labelled DEMO, never stored |
| `app/src/main` | Car access, position, service, driving screens, setup | In both flavours |
| `app/src/personal` | Dashboard, trip storage, Canopy Check | Never in `store` |
| `app/src/store` | An empty `Extras` | |
| `buildSrc` | The check of every built manifest | Only `CarAppActivity` may be `distractionOptimized` |

`Extras` is the only door between the shared code and a flavour: each flavour has its own object of that name with the same functions.

## One second of driving

1. The car reports a speed. `CarPropertyTelemetrySource` turns it into a `Reading` with a time and a quality.
2. `TelemetryHub` puts it into a `TelemetrySnapshot`. A value that stops coming becomes stale by itself.
3. `Conditions` gives snapshot and forecast to `DriverInsightsEngine`, which returns the active alerts.
4. A driving screen compares its new text with the old one and tells the host only if it differs.
5. `TelemetryService` keeps all this alive behind other apps. In `personal` it also runs `History.record()`, which writes one point.

## Rules worth knowing

- **Speed isn't on the driving screens.** The host limits how often an app may refresh. A value that changes every second uses that up and
  delays alerts.
- **Titles and the number of rows never change while a screen is open.** Otherwise the host counts a new template, and closes the app
  at its limit of five.
- **An alert has two thresholds,** one to begin and one to end. A missing input gives "unknown", never "all clear".
- **A trip isn't closed.** It simply gets no more points, and after ten minutes the next movement starts a new one. So there is nothing to
  repair after the car cuts the power.
- **Each point is written at once,** in one transaction. A killed app loses about a second.
- **The database has version 1.** Whoever changes its tables raises the version, writes the migration and tests it with a file of the
  old version. Trips can't be recorded again.
- **Storage faults end the history, not the app.** `History` answers with an empty list and tries again a minute later.

## Add something

| To add | Change |
|---|---|
| A signal | `Signal`, `CarPropertyTelemetrySource`, the permission in the manifest, `SimulatedCar` |
| An alert | `InsightKind`, `Rule` and `Thresholds`, the texts in both languages, a case in the engine's tests |
| A dashboard page | A page in `ui/parked`, and its pictures in `DashboardPagesTest` |
| A language | A `values-xx` folder in `main` and in `personal` |

## Tests

```bash
./gradlew :buildSrc:test build
```

- `core` tests cover the decisions. `app` tests cover screens, storage and texts, on the Mac or PC, without a car or an emulator.
- `DashboardPagesTest` draws every page by day and night, wide, small and upright, in both languages, and fails on cut or small texts and on
  touch targets that are too small or overlap. The pictures land in `app/build/pages`. Look at them after a change: they aren't compared by the
  build.
- What only a car can answer is in the [car test](CAR_TEST.md).
