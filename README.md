# Canopy Drive

**Weather and smart alerts while you drive, a full telemetry dashboard while you're parked**, on cars with Google
built-in (Android Automotive OS).

> [!NOTE]
> **This app isn't in the public Google Play Store**, because Google doesn't allow a weather app its own dashboard there
> ([why](docs/PUBLIC_RELEASE.md)). You can build it and install it in **your own car**, with your own Google Play developer account:
> [step by step](#put-it-in-your-own-car).

> [!IMPORTANT]
> Canopy Drive is **advisory only**. It doesn't replace your car's instruments or warnings. It only reads from the
> car, never writes to it.

![The gauges on the driving screen, with a simulated drive](docs/images/gauges.png)

*The gauges in a simulated drive. While you drive, the car shows fewer of them.*

![The parked dashboard by night, with invented values](docs/images/overview-night.png)

## What it does

| | |
|---|---|
| **While driving** | Weather here and ahead, short alerts, and gauges for fuel, range, gear, outside temperature and this drive, on Google's driver-safe templates |
| **While parked** | Dashboard with the current drive, fuel, weather and trip history. The system blocks it when you drive |
| **Trips** | Record themselves while the app runs, and stay in the car |
| **Fuel use** | Average in L/100 km from recorded trips. Enter the litres from the pump to make it more exact |
| **Smart alerts** | Possible ice, heavy rain or snow ahead, strong gusts, fog, low fuel. With a sound for the weather |
| **Vehicle data** | Speed, gear, outside temperature, fuel and range, from the car itself. No extra hardware |
| **No car needed** | A simulated car runs the app on the emulator |
| **Private** | No account, no analytics, no server of ours. Only a rounded position goes to the weather service. See [PRIVACY.md](PRIVACY.md) |
| **Languages** | English and European Portuguese |

How to use it: [user guide](docs/USER_GUIDE.md). What changed: [changelog](CHANGELOG.md).

## Will it work in my car?

It needs a car with **Google built-in**: Android Automotive OS, Android 10 or newer, with Google Play in the car itself. **Android Auto, which shows your
phone on the car's screen, isn't enough.**

| Car | State |
|---|---|
| Mazda CX-5, 2026 | In use since December 2026. Still open: whether the alert sound is loud enough on the road |
| Other cars with Google built-in | **Not tried.** Each maker decides which values an app may read. What is missing stays empty |

The app **Canopy Check**, installed beside Canopy, shows what your car offers. If you try another car,
[tell us](https://github.com/ajmcastro/car-android-telemetry-dashboard/issues) what it says, without positions or your VIN.

Engine speed, coolant and oil temperature aren't shown. Android keeps the temperatures for the maker's own apps, and the Mazda doesn't offer engine speed. Its head unit
also refused an OBD Bluetooth adapter, so that is [left for later](docs/IMPLEMENTATION_PLAN.md#m9--obd-adapter-later).

## Build it

```bash
git clone https://github.com/ajmcastro/car-android-telemetry-dashboard.git && cd car-android-telemetry-dashboard
```

You need the Android SDK, for example through a current Android Studio, and JDK 17 or newer to start Gradle. The build
itself runs on JDK 25, which Gradle downloads once if it is missing.

```bash
./gradlew assembleDebug
```

If the SDK isn't found, set `ANDROID_HOME`, or open the project once in Android Studio.

| Flavour | Contains | For |
|---|---|---|
| `personal` | Everything, including the parked dashboard | Your own car, through Play internal testing |
| `store` | Driving templates, setup and settings, without gauges and trips | A public release, which [isn't planned](docs/PUBLIC_RELEASE.md) |

**You want `personal`.**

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

## Put it in your own car

In a real car, only an app from Google Play may be used while driving, and cars don't accept one over a cable. The way in is Google Play's
**internal testing**: a private release that only people on your list can install. It needs no public release and no Google car review.

**You need:** a computer that can build the project, a [Google Play developer account](https://play.google.com/console/signup) (Google asks for a
one-time fee and checks your identity, which can take days), and the Google account that is signed in to your car.

1. **Try it on the emulator** first, as above.
2. **Choose your own application ID.** Each ID exists once in all of Google Play, and this project's is taken. In `app/build.gradle.kts`, change this one line,
   for example to a name with your GitHub user name. Nothing else has to change, and the build adds `.personal` by itself.

   ```kotlin
   applicationId = "io.github.yourname.canopy"
   ```

   > [!WARNING]
   > The first upload fixes the ID for good.

3. **Create your upload key**, once, and keep a copy of it:
   [instructions](docs/PLAY_INTERNAL_TESTING.md#1-create-the-upload-key-once). Never put it in a repository.
4. **Build the signed bundle:**

   ```bash
   ./gradlew :app:bundlePersonalRelease
   ```

   The result is `app/build/outputs/bundle/personalRelease/app-personal-release.aab`.
5. **Create the app in Play Console** with the Android Automotive OS track, and upload the bundle to **internal testing**:
   [instructions](docs/PLAY_INTERNAL_TESTING.md#3-create-the-app-in-play-console-once). Put the car's Google account on the list of testers.
6. **Install it from a browser**, on a computer or phone with the car's account: accept the invitation, open the app's page and pick your car.
   Searching in the car doesn't find it: [instructions](docs/PLAY_INTERNAL_TESTING.md#5-install-in-the-car).
7. **While parked**, open **Canopy**, then **Set up**, and allow access. Then look at **Canopy Check**. The [car test](docs/CAR_TEST.md) lists what to try on a first drive.

**To update:** raise `versionCode` in `app/build.gradle.kts`, build again and upload. The car installs the update by itself after a while.

Stay with internal testing. Never move `personal` to open testing or production: Google would refuse it.

If you pass your version on, keep the [licence](LICENSE). The weather service is free only for
[non-commercial use](https://open-meteo.com/en/terms).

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
