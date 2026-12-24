# Car test

What only a real car can answer. Emulator results don't count here.

**Status: not run yet.**

> [!WARNING]
> Do the parked part with the car standing still in a safe place. In the driving part, **a passenger** operates and looks
> at the screen. The driver only drives.

## Before you start

- Canopy Drive is installed from Google Play ([guide](PLAY_INTERNAL_TESTING.md)). The report says version **0.1.1** or newer:
  0.1.0 shows wrong results on Android 13.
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
| 6 | Tap **Pair**, and confirm in the car if asked | "Paired" | |
| 7 | Tap **Test** | "Secure link open", followed by the adapter's name and a voltage | |

If step 5 or 6 fails, try pairing in the car's own Bluetooth settings, then come back and tap **Read again**. Write down
the exact words either way: a refusal is a result too.

## Driving, with a passenger

| # | Do | Expected | Result |
|---|---|---|---|
| 8 | Leave **Canopy Check** open and drive off | The car covers it with its own message | |
| 9 | Open **Canopy** while moving | It opens and stays usable | |
| 10 | Stop and park | **Canopy Check** can be used again | |

## Report

The report leaves out Bluetooth addresses, the odometer value and names of devices that aren't adapters. Still, look at a
photo before you publish it: it may show other parts of the car's screen.

| | Result |
|---|---|
| Date, car and model year | |
| Android and Car API level | |
| App area and density | |
| Native values offered | |
| Adapter link | |

## Decision

*Open.* Go with the OBDLink MX+, or take a
[fallback](IMPLEMENTATION_PLAN.md#12-the-bluetooth-link-from-the-head-unit-is-unproven).
