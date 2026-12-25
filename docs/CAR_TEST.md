# Car test

What only a real car can answer. Emulator results don't count here.

**Status: run on 24 December 2026 with 0.1.1 and 0.1.2. Everything passed except the adapter, which the car refuses.**
The [drive with 0.2.0](#live-data-020) passed the same day, and the [drive with 0.4.0](#weather-and-alerts-030) in the night after it.
The result columns below are empty for the next car.

> [!WARNING]
> Do the parked part with the car standing still in a safe place. In the driving part, **a passenger** operates and looks
> at the screen. The driver only drives.

## Before you start

- Canopy Drive is installed from Google Play ([guide](PLAY_INTERNAL_TESTING.md)). The report says version **0.1.2** or newer:
  it says why pairing failed.
- The adapter is plugged into the OBD socket. Disconnect it from phones first: it serves one device at a time.
- The ignition is on. In a closed garage, don't run the engine.

## Parked

| # | Do | Expected | Result |
|---|---|---|---|
| 1 | Open **Canopy** | "Weather" and "Vehicle" lines | |
| 2 | Open **Canopy Check** | The report appears | |
| 3 | Tap **Allow access** and allow what you agree with | Questions about nearby devices and car data. Also about location, because Android counts vehicle speed as location | |
| 4 | Tap **Read again** and photograph every section | Values, or a reason why not. **Allow access** stays visible if the car doesn't know every permission | |
| 5 | Press the adapter's button, then tap **Search** | The adapter is listed within about 12 seconds | |
| 6 | Tap **Pair**. Then look for a question on screen **and behind the bell icon**, and confirm it within 20 seconds | "Paired" | |
| 6b | If it fails: note the reason, then tap **Test without pairing** | "Insecure link open", or a reason | |
| 7 | Tap **Test** | "Secure link open", followed by the adapter's name and a voltage | |

If step 5 or 6 fails, try pairing in the car's own Bluetooth settings, then come back and tap **Read again**. Write down
the exact words either way: a refusal is a result too.

## Driving, with a passenger

| # | Do | Expected | Result |
|---|---|---|---|
| 8 | Leave **Canopy Check** open and drive off | The car covers it with its own message | |
| 9 | Open **Canopy** while moving | It opens and stays usable | |
| 10 | Stop and park | **Canopy Check** can be used again | |

## Live data (0.2.0)

The check for M3. It needs a drive of about 30 minutes, with **a passenger** who does everything on the screen.

| # | Do | Expected | Result |
|---|---|---|---|
| 11 | Parked: open **Canopy**, tap **Set up**, then **Allow access**, and allow all three questions | "Allowed" everywhere. Under "Now": speed, outside temperature, fuel and range | Passed: all four values appear |
| 12 | Compare fuel, range and outside temperature with the car's own displays | The same, give or take rounding | In step, says the owner. One photo differs in range, see below |
| 13 | Drive with **Canopy** open. Compare speed with the dial a few times, at steady speed | It follows within about a second. The dial may show a few km/h more: carmakers build it that way | In step, says the owner |
| 14 | Open the map for a few minutes, then return to **Canopy** | Values are there at once | Passed |
| 15 | Park and **leave the ignition on**. Open **Canopy Check** and photograph "Last drive" | Time moving, speed updates per second, longest gap, top speed, gears seen | 15 min 59 s moving, **9.0 updates per second**, longest gap **0.2 s**, top speed 53 km/h, gears 1 to 6 |
| 16 | Switch the ignition off, wait, and start again after some minutes. Open **Canopy** | Values are back within 15 seconds | Values came back. The time wasn't measured |

**Also seen**
- The car also offers the speed of its dial (`PERF_VEHICLE_SPEED_DISPLAY`). Whether it differs from the measured speed while
  moving isn't known.
- **Range, settled on 25 December 2026.** The instrument panel showed 170 km and the car gave apps 155.5 km. The panel moves in steps of
  10 km until the reserve, says the owner from the car's manual. Apps get the finer value.
- Not covered: motorway speed. The drive stayed below 55 km/h.

## Weather and alerts (0.3.0)

The check for M4. Any drive of 20 minutes or more will do, best one that leaves the town, with **a passenger** who does
everything on the screen.

| # | Do | Expected | Result |
|---|---|---|---|
| 17 | Parked: open **Canopy**, tap **Set up**. If "Location" isn't "Allowed", tap **Allow access** | "Allowed". "Approximate" works too, with later alerts | Passed: "Allowed", precise |
| 18 | Look at "Weather" | Temperature and sky that fit, and "Weather data by Open-Meteo.com", within about a minute under open sky | Passed: temperature and "Clear" |
| 19 | Drive at least 15 km away, then look again | The weather of the new place, without an age beside it | Passed |
| 20 | Look at "Alerts" during the drive | "No alerts" in calm weather. If an alert appears: photograph it, and note whether it was true | Passed. "Fog in about 30 min" appeared, with a visibility of 100 m, then 1100 m, and ended. Whether there was fog isn't known |
| 21 | Parked: compare "Range" with the instrument panel **at the same moment** | Settles the open question above | Settled, see above |
| 22 | Optional: choose **Demo: storm ahead** and drive or wait three minutes | "Heavy rain in about 30 min" or less. Then choose **My car** again | Not done |

### Driving screens (0.4.0)

A first part of M5. Everything on the screen is for **the passenger**.

| # | Do | Expected | Result |
|---|---|---|---|
| 23 | While driving, open **Weather**, **Ahead** and **Alerts** and go back, at least six times in all | The app stays open and answers within two seconds | Passed |
| 24 | After ten minutes at a steady pace, look at **Ahead** | Weather for 10, 20 and 30 minutes. Note whether it was true when you got there | Passed. One forecast for 30 minutes ahead was probably at sea, fixed in 0.4.1 |
| 25 | Leave **Next hours** open for a few minutes | Nothing jumps, no message from the car | Passed |
| 26 | Keep the map in front. If an alert comes, look at the bell | A notification with the alert. Note whether it also pops up or makes a sound | Passed: the alert was in the notification list with Google Maps in front. Pop-up and sound not noted |
| 27 | Judge the text from the passenger's seat, by day and by night | Readable at a glance | Passed by night. By day still open |

**The drive of 24 to 25 December 2026, with 0.4.0:** 18 min 10 s moving, 9.0 speed updates per second, longest gap 0.2 s, top speed 105 km/h,
gears 1 to 6.

Before you publish a photo of the weather, remember that it hints at where you are.

## Report

The report leaves out Bluetooth addresses, the odometer value and names of devices that aren't adapters. Still, look at a
photo before you publish it: it may show other parts of the car's screen.

| | Result, 24 December 2026, versions 0.1.1 and 0.1.2 |
|---|---|
| Car | Mazda CX-5, reports model year 2025. Head unit: Panasonic Mazda Connect |
| Android and Car API level | Android 13 (API 33), security patch January 2026. Car API level 8 |
| App area and density | 1920 x 940 px, landscape, 160 dpi |
| Install | From Play internal testing, started on the Play website |
| Native values offered | Speed, gear selector, current gear, ignition, outside temperature (0.25 °C steps), night mode, fuel level, range, make, model, year |
| Not offered | Engine speed, odometer, tyre pressure |
| Fuel | Level about 17, tank size 56: **litres**, although Android defines millilitres |
| While driving | Canopy Check is blocked and returns after parking. Canopy opens and stays on screen while moving |
| Adapter | Found by the app's search. **Pairing fails after 1 second** with code 1 (authentication failed). Android raised a pairing question (type 2, confirm a code), but the car never showed it, also not behind the bell icon. Without pairing, the serial link fails too. The car's own Bluetooth settings don't list it |
| Bluetooth | Classic and LE available to apps |
| For the weather | Apps have internet. Location sources: GPS, fused, passive |

## Decision

**Go on with the car's own data, without the adapter** (owner, 24 December 2026). The OBDLink MX+ couldn't be used with this
Mazda's head unit. What was learned about it is kept in [M9](IMPLEMENTATION_PLAN.md#m9--obd-adapter-later).
