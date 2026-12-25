# Canopy Drive

**Weather and smart alerts while you drive, a full telemetry dashboard while you're parked**, on cars with Google
built-in (Android Automotive OS).

> [!NOTE]
> **Status: 0.9, almost 1.0.** Everything below works on the emulator. The driving screens have also passed drives in a real car; the
> parked dashboard and trips are still to be tried there. Progress is in the [implementation plan](docs/IMPLEMENTATION_PLAN.md), and changes are in the
> [changelog](CHANGELOG.md).

> [!IMPORTANT]
> Canopy Drive is **advisory only**. It doesn't replace your car's instruments or warnings. It only reads from the
> car, never writes to it.

![The parked dashboard by night, with invented values](docs/images/overview-night.png)

## What it does

| | |
|---|---|
| **While driving** | Weather here and ahead, and short alerts, on Google's driver-safe templates |
| **While parked** | Dashboard with the current drive, fuel, weather and trip history. The system blocks it when you drive |
| **Trips** | Record themselves while the app runs, and stay in the car |
| **Smart alerts** | Possible ice, heavy rain or snow ahead, strong gusts, fog, low fuel |
| **Vehicle data** | Speed, gear, outside temperature, fuel and range, from the car itself. No extra hardware |
| **No car needed** | A simulated car runs the app on the emulator |
| **Private** | No account, no analytics, no server of ours. Only a rounded position goes to the weather service. See [PRIVACY.md](PRIVACY.md) |

The first target is the 2026 Mazda CX-5. Its head unit refused an OBD Bluetooth adapter, so engine data
is [planned for later](docs/IMPLEMENTATION_PLAN.md#m9--obd-adapter-later).

How to use it: [user guide](docs/USER_GUIDE.md).

## Build it

You need the Android SDK, for example through a current Android Studio, and JDK 17 or newer to start Gradle. The build
itself runs on JDK 25, which Gradle downloads once if it is missing.

```bash
./gradlew assembleDebug
```

If the SDK isn't found, set `ANDROID_HOME`, or open the project once in Android Studio.

| Flavour | Contains | For |
|---|---|---|
| `personal` | Everything, including the parked dashboard | Your own car, through Play internal testing |
| `store` | Driving templates, setup and settings | Public release |

Two flavours exist because Google doesn't allow a weather app to have a rich parked screen in its public store
([details](docs/IMPLEMENTATION_PLAN.md#11-the-parked-dashboard-cant-go-to-play-production-in-this-form)).

## Try it on the emulator

1. In Android Studio's Device Manager, create an **Automotive** device with an API 35 image **without** Google Play. On
   an image with Play, a build of your own is blocked while driving.
2. Install the app:

```bash
./gradlew installPersonalDebug
```

3. Open **Canopy** from the app grid. **Set up** asks for access to vehicle data and offers simulated drives, which need
   no vehicle data at all. For the forecast, location has to be on in the emulator's settings, with a position from its
   extended controls.

The screen is drawn by Google's Automotive App Host. If the emulator asks for it, it needs to be installed or updated.

In a real car, an app must come from Google Play to be usable while driving. The guides cover the
[upload](docs/PLAY_INTERNAL_TESTING.md) and the [car test](docs/CAR_TEST.md).

## Project layout

| Path | Content |
|---|---|
| `core/` | Pure Kotlin: signals, weather, alert rules, trips. No Android, so it is tested in seconds |
| `app/` | The Android Automotive app |
| `buildSrc/` | A check of driver distraction rules in every manifest that is built |
| `docs/` | Plan and guides |

How the parts fit together: [architecture guide](docs/ARCHITECTURE.md).

## Contributing

Ideas and reports from other cars are welcome. See [CONTRIBUTING.md](CONTRIBUTING.md).

## Licence

[MIT](LICENSE). [Weather data by Open-Meteo.com](https://open-meteo.com/) under
[CC BY 4.0](https://creativecommons.org/licenses/by/4.0/), with rates per hour calculated from its amounts. Its free service is for non-commercial use.

Not affiliated with Mazda, Google, OBD Solutions or Open-Meteo. Names are trademarks of their owners.
