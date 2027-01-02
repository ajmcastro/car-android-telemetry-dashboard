# User guide

Canopy Drive shows the weather and short alerts while you drive, and a full dashboard while you're parked. This guide
describes the `personal` version, 0.13.

> [!IMPORTANT]
> Canopy is **advisory only**. The forecast can be wrong and an alert can be missing. The car's own instruments and what you see
> on the road always come first. While driving, leave the screen to a passenger.

The pictures come from the emulator or from the app's tests, with invented values.

## Start

1. Open **Canopy** from the car's app list **before you drive off**. It never starts by itself, and only records while it runs.
2. The first time, tap the cogwheel to open **Set up**, then **Allow access**. You can refuse anything; what depends on it stays empty.

| Permission | Needed for |
|---|---|
| Speed | Trips |
| Fuel and range | Fuel page, low fuel alert |
| Location | Forecast and the way ahead. "Approximate" works, with later alerts |
| Notifications | Alerts while the map is in front |

After that you can put the map in front. Canopy goes on, with a notification that has a **Stop** button, and ends a minute after the
ignition is switched off.

**No car at hand?** Under **Data source** in Set up, choose a simulated drive. Everything then says **DEMO**, and nothing is recorded.

## While driving

![The driving screen on the emulator](images/driving.png)

| Line | Shows | Tap it for |
|---|---|---|
| **Weather** | Temperature, sky and gusts here | The next hours |
| **Ahead** | The weather straight on | 10, 20 and 30 minutes ahead, and your saved places |
| **Alerts** | The most important alert and what to do | All alerts, and which couldn't be checked |
| **Vehicle** | Outside temperature, fuel, range | **Gauges** (`personal` only): fuel, range, gear, outside temperature, this drive and alerts |

![The gauges on the emulator](images/gauges.png)

In `personal`, on cars with Car API 8, these pages show drawn instruments instead of rows, up to 14 when parked. While you drive, the car allows fewer, and shows the most
important first. An amber line or mark is where an alert begins, and an amber frame means that this value is beyond it.

"Ahead" doesn't know your route. It follows the direction and pace of the last minutes, so it's most useful on a long road.

## Alerts

| Alert | Begins at |
|---|---|
| **Possible ice** | 3 °C or less outside, with wet or very damp air, or forecast freezing rain |
| **Heavy rain** | 7.6 mm per hour |
| **Snow** | 0.5 cm per hour |
| **Fog** | Less than 1000 m visibility |
| **Strong gusts**, **Strong crosswind** | 60 km/h |
| **Low fuel** | 10 % of the tank |
| **Car data interrupted** | The car stops sending values |

- An alert ends a little later than it began, so that it doesn't flicker.
- With the map in front, a new alert turns the car's bell red. It doesn't pop up, because Android allows that only for calls, messages and
  navigation.
- Two tones, played twice, tell you when a weather alert begins (`personal` only). Switch them off in Set up, under **Sound for a new alert**. Low fuel stays silent,
  because the car has its own warning.
- **"No alerts, but some data is missing"** means that Canopy couldn't check everything, for example without a connection.

## The dashboard, while parked

Tap **Dashboard**. The car covers it as soon as you drive.

![Overview by night](images/overview-night.png)

| Page | Shows |
|---|---|
| **Overview** | Whether all is well. The band on top follows the time of day and the weather |
| **Drive** | This drive or the last: speed over time, distance, outside temperature |
| **Fuel** | Level, range, and average use after 100 km of recorded trips and 6 L of fuel. After refuelling, enter the litres from the pump here: they correct the average, because the car's fuel level isn't exact |
| **Weather** | Next hours, straight on, saved places |
| **Trips** | Every recorded drive, with charts and alerts |

A value that is old says how old it is. Touch a chart to read a value.

## Trips

![A trip](images/trip.png)

- A trip begins when you drive off and ends after a stop of more than ten minutes. A short stop doesn't split it.
- Less than 300 m isn't kept.
- **Fuel used** comes from the fuel level, which is coarse. It means little on short trips.
- **Save as a table** writes a file for a spreadsheet, without the first and last kilometre of the route. A car may offer no place to
  save files.
- **Delete this trip** and **Delete all trips** ask first, then delete for good.

Trips stay in the car. [PRIVACY.md](../PRIVACY.md) says exactly what is kept.

## If something is missing

| You see | Do |
|---|---|
| "Access needed. Park and open Set up" | Allow access in Set up. After two refusals Android only offers it in its settings |
| "Waiting for the position" | Wait for open sky. In a garage there is none |
| "Location is off in the car's settings" | Switch it on in the car's settings |
| "No connection to the weather service" | The last forecast stays, with its age. Check the car's internet connection |
| "This car offers no data" | The car doesn't share these values. **Canopy Check** in the app list shows what it allows |
| A trip is missing | Canopy wasn't running. Open it before you drive off |
| **Dashboard** does nothing | It only opens while the car is parked |

For anything else, [open an issue](https://github.com/ajmcastro/car-android-telemetry-dashboard/issues), without positions, names or
your VIN.
