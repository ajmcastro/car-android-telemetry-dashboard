# Car test

What only a real car can answer. Emulator results don't count here.

**Status: run on 24 December 2026 with 0.1.1 and 0.1.2. Everything passed except the adapter, which the car refuses.**
The [drive with 0.2.0](#live-data-020) passed the same day, and the [drive with 0.4.0](#driving-screens-040) in the night after it.
**Next:** the [louder alert and more values](#louder-alert-and-more-values-0131) with 0.13.1.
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
| 26 | Keep the map in front. If an alert comes, look at the bell | A notification with the alert. Note whether it also pops up or makes a sound | Passed: the alert was in the notification list with Google Maps in front. No pop-up and no sound: the bell turned red, and the alert was behind it. It said fog in about 30 minutes; there was none where the car was, and whether it came isn't known |
| 27 | Judge the text from the passenger's seat, by day and by night | Readable at a glance | Passed by night. By day still open |

**The drive of 24 to 25 December 2026, with 0.4.0:** 18 min 10 s moving, 9.0 speed updates per second, longest gap 0.2 s, top speed 105 km/h,
gears 1 to 6.

## Dashboard and trips (0.9.1)

The check for M5 to M8, made for **two drives on one day**, with **a passenger** for everything on the screen. The car must have
version **0.9.1**.

**Parked, before the first drive**

| # | Do | Expected | Result |
|---|---|---|---|
| 28 | Open **Canopy**, then **Dashboard**. Look at all five pages | They open at once and scroll smoothly. "Trips" says "No trips yet" | Passed |
| 29 | Judge the pages in daylight, from the driver's seat | Readable. Photograph what isn't | Passed |
| 30 | Set the car's trip meter to zero, then open **Canopy** again | "Vehicle" shows outside temperature, fuel and range, **without** the speed | Passed. The speed never comes back there: it is left out on purpose, whatever the trip meter says |
| 30a | In **Set up**, under **Sound for a new alert**, tap **On**, once with music playing | Two soft tones. The music gets quieter for a moment and goes on | Passed |

**First drive**

| # | Do | Expected | Result |
|---|---|---|---|
| 31 | Leave the dashboard open and drive off | The car covers it at once | Passed |
| 32 | Open **Canopy**, look at Weather, Ahead and Alerts, then put the map in front | Readable by day. Everything answers within two seconds | Passed, but some icons were wrong, see below |
| 33 | Listen for two soft tones, then look behind the bell. Note the words of the alert, and whether it came true | The tones are heard over music and the map's voice, and startle nobody. No pop-up. No alert is a fine result too | No weather alert came, so the tones weren't heard on the road. A true low fuel alert (10 %) came silently behind the bell |
| 34 | Park. Read the trip meter, then open **Dashboard**, **Trips** and the drive | Distance within 2 % of the trip meter. No gaps in the speed chart | Passed: 13.7 km, no gaps |
| 35 | Touch a chart. Then tap **Save as a table** | A value appears. Then a place to save, or the note that nothing was saved | Passed. **This car can save files:** it offers its Downloads folder |

**Second drive, after a stop of more than ten minutes**

| # | Do | Expected | Result |
|---|---|---|---|
| 36 | Open **Canopy** and drive, with the map in front | Canopy's notification is there | Passed |
| 37 | On the way, stop for less than ten minutes with the ignition off. Then open **Canopy** again and go on | Values are back within 15 seconds | Passed: two short stops, one of them for fuel, stayed in one trip of 27.6 km |
| 38 | Park and open **Trips** | Two trips today: the short stop didn't split the second, and the first is still there | Passed |
| 39 | Look at the dashboard in the dark | Easy to read, not dazzling | Passed |
| 40 | Open the first trip, tap **Delete this trip**, and confirm | It is gone, and the other one stays | Passed: one of the trips is gone, the other stayed |

Trips show where and when you drove. Look twice before you publish a photo or a saved table.

Before you publish a photo of the weather, remember that it hints at where you are.

**Result, 25 December 2026, with 0.9.1:** three drives of 13.7, 10.2 and 27.6 km. All steps as expected, says the owner. The photos show one fault:

- **Wrong icons on the driving screens.** "No alert" had a sun instead of a dash, and a clear night had the road instead of a moon. Both are the pictures that
  had the same resource numbers in 0.4.0, the version before in this car. So Google's host probably kept them across the update. The
  emulators, with older hosts, don't do it. 0.9.2 sends the pictures themselves.
- The host in the car is 1.007.1030092687, newer than on both emulators.

**To check with 0.9.2, parked:** in **Canopy**, open **Alerts**. Every line with "No alert" has a dash. After dark, a clear sky has a moon.

## Gauges (0.11.0)

0.10.0 worked in the car (owner, 26 December 2026) but looked dated. These steps are for its new look.

| # | Do | Expected | Result |
|---|---|---|---|
| 41 | Parked, open **Canopy** and tap **Vehicle**. Photograph it | A dark blue panel with a fuel dial, range, outside temperature and gear, and three rows beside it. Fuel and range agree with the car | Passed. Range 644 km, the car says 640. Outside 7 °C, the car the same; later 6 and 14 where the car says 5 and 13: it rounds down, Canopy rounded to the nearest. The screen beside and below stays empty |
| 42 | Drive with **Gauges** open | It stays open. Numbers can be up to about ten seconds late, the gear too. Judge whether the gear is still useful | Passed. The gear is useful and stays, says the owner |
| 43 | Drive more than 20 km | **Average use** shows a number with ≈. Compare it with the car's own | **Failed.** 22 km: 10.4 L/100 km, the car says 7.4. See below |
| 44 | Tap back while driving | The first screen is there within two seconds | Passed |
| 45 | Look at it by day and in the dark | Readable at a glance, not dazzling | Passed: readable by day and in the dark |

**Result, 27 December 2026, with 0.11.0:** four drives of 11 to 22 km. "Much better and modern", says the owner, and the information is precise, except:

- **Average use.** The car's fuel level moves in steps of about 0.3 L. After refuelling it stood at "full" for about 35 km, then fell faster than the car
  used fuel. A single drive therefore says little. 0.12.0 adds up all trips and waits for 100 km and 6 L.
- **Fog.** "Ahead" said fog, and "Alerts", three minutes later, no alert. The forecast's sky and its visibility come from different models. In a sample of large cities
  about half of the hours with fog in the sky had more than 1.5 km of visibility. 0.12.0 calls that mist.
- The icons are right after an update. The moon wasn't photographed.
- No weather alert came, so its sound hasn't been heard in the car yet.

## Instruments (0.12.0)

| # | Do | Expected | Result |
|---|---|---|---|
| 46 | Parked, open **Vehicle**, **Weather**, **Ahead** and **Alerts**. Photograph each | Two rows of drawn cards that fill the screen. Count the cards in a row | Passed, but the car has room for **seven** cards in a row. The eighth stands alone in the next row, and the page has to be scrolled. Fixed in 0.12.1 |
| 47 | Drive, and let the passenger open the same four pages. Photograph each | At least the first six cards. Note how many there are: the car decides | Passed: six cards on every page, as on the emulator |
| 48 | Leave **Gauges** open for a few minutes | It stays open, and the numbers follow within about ten seconds | Passed |
| 49 | Compare fuel, range and outside temperature with the car | The same. The temperature isn't one degree higher any more | Passed. Outside 18 °C and 17 °C, the car the same |
| 50 | After 100 km of recorded trips and 6 L, compare **Average use** with the car's own over the same way | Within about 1 L/100 km | Seems right, says the owner: ≈ 5.8 L/100 km over 112 km. Not compared over a long trip yet |

**Result, 28 December 2026, with 0.12.0:** everything works as expected.

## Two full rows (0.12.1)

| # | Do | Expected | Result |
|---|---|---|---|
| 51 | Parked, open **Vehicle**, **Weather**, **Ahead** and **Alerts** | Two rows of up to seven cards, all visible without scrolling | Passed |
| 52 | After a longer trip, compare **Average use** with the car's own over the same way | Within about 1 L/100 km. It may read low until the next refuelling, because the level stands at "full" for a while | **Failed.** 7.8 L/100 km over 420 km, the car says 6.4 over the 390 km since refuelling. See below |

**Result, 29 December 2026, with 0.12.1:** a trip of 294 km. Pages, range, outside temperature, gear and distance are right. The litres used are not:

| | Car's trip computer | Fuel level, as Canopy reads it |
|---|---|---|
| Since refuelling, 390 km | 6.4 L/100 km, so about 25 L | 56 to 25.8 L: 30.2 L |
| The trip, 294 km | 5.7 L/100 km over its last 278 km, so about 17 L in all | 50.2 to 25.8 L: 24.4 L, or 8.3 L/100 km |

Canopy subtracts correctly, but the level this car gives to apps isn't a measured volume. It fell too slowly at first and then too fast, and over the whole
390 km by about a fifth more than the trip computer counted. So a long way does **not** even it out, as 0.12.0 had assumed. Which of the two is
closer to the truth, only the pump can tell: the litres filled in at the next full refuelling.

## Refuelling (0.13.0)

| # | Do | Expected | Result |
|---|---|---|---|
| 53 | Just before refuelling, photograph **Fuel** in the dashboard and the car's own **Efficiency** page | – | Done. Canopy 7.8 L/100 km, the car 6.5 |
| 54 | Fill the tank until the pump clicks off for the first time. Start the car, open **Fuel**, and wait up to half a minute | "Refuelling" shows the time and by how much the level rose | Passed: 30.5 L |
| 55 | Set the litres that the pump showed, and tap **Save** | The average use changes at once, and "corrected with the litres from the pump" stands below it | Passed: 26.0 L entered, 7.8 became 6.7 L/100 km |
| 56 | Compare the corrected average with the car's from step 53 | Within about 0.5 L/100 km | Passed: 6.7, the car 6.5 |

**Result, 1 January 2027, with 0.13.0:** the pump was right about the level. 26.0 L over the 392 km since the last full tank are 6.6 L/100 km, so the car's trip
computer is good and the level showed 17 % too much. Afterwards a trip of 295 km, recorded at the same time by an OBD adapter with an iPhone:

| The trip | Distance | Fuel | L/100 km |
|---|---|---|---|
| Engine's own counter of injected fuel (OBD) | 295.2 km | 18.9 L | 6.4 |
| Car's trip computer | 293.9 km, reset 1.3 km after the start | about 18 L | 6.1 |
| Canopy, corrected | 295.2 km | 16.7 L | 5.7 |

- The distance is exact. Over all 716 recorded km Canopy says 6.3 L/100 km.
- One trip stays rough, here 11 % too low: a full tank reads "full" for a while, so the start of the trip seems to use nothing.
- **Fixed in 0.13.1:** after the stop the level climbed from about 36.4 to 39.8 L within three minutes, without refuelling. A trip that went on after such a stop took more than
  2 L for a refuelling and counted too much fuel. At 5 L, Canopy would have asked for litres from a pump that never was.
- Two weather alerts came on the way, crosswind and fog. Both were behind the bell, but **their sound wasn't heard**. Whether the car refused it or the road was louder
  isn't known: 0.13.1 is louder and writes down what happened.

## Louder alert and more values (0.13.1)

| # | Do | Expected | Result |
|---|---|---|---|
| 57 | Parked, in **Set up**, under **Sound for a new alert**, tap **On** | Two tones, twice, clearly louder than before, but not startling | |
| 58 | Open **Canopy Check** and photograph **Last alert sound** and all of **Vehicle data** | "Played to the end". The new lines say whether the car offers them | |
| 59 | After a drive with a weather alert, photograph **Last alert sound** again | The time of the alert. Heard: fine. "Played to the end" but not heard: still too quiet. "Refused": the car's rules | |
| 60 | After a longer trip, wait five minutes with the ignition on, then open **Fuel** | No question about a refuelling | |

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
