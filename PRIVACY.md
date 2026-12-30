# Privacy

**One thing leaves the car: positions rounded to about 1 km, sent to the weather service.** This page describes version 0.9.

| Data | Used for | Kept | Leaves the car? |
|---|---|---|---|
| Speed, gear, ignition, outside temperature, fuel, range | Screens and alerts | In trips, see below | No |
| Position | Forecast, and the route of a trip | In trips, see below | Rounded to about 1 km, to the weather service only |
| Places you save, Home and Work | Their forecast | Until you remove them, rounded to about 1 km | Rounded, to the weather service only |
| Last forecast | When there is no connection | Until the next one | No |
| Vehicle identification number | Not read | – | – |

## Trips, in the `personal` version

- While Canopy runs, it records each drive: time, speed, distance, gear, fuel, outside temperature, alerts and the **exact
  position**, once per second.
- Trips are stored in the app's own storage, where other apps can't read them. They are not encrypted beyond what the car itself does.
- Each refuelling is kept as well: when it was, the fuel level before and after, and the litres that you enter. It has no position, and deleting trips leaves it.
- The oldest trips are removed when they take more than 100 MB together.
- You can delete one trip or all of them on the page **Trips**. Uninstalling the app or clearing its data removes everything.
- **Save as a table** writes a trip to a place that you choose, if the car offers one. Positions within 1 km of the start and the
  end are left out. The times and the rest of the route are in the file, so look at it before you share it.
- The other people who use your car profile can see its trips. Delete them before you sell or lend the car.
- Simulated drives are never recorded.

The `store` version records no trips.

## The weather service

The position is read for the forecast where you are, for up to three points on the way, and for your saved places. It is
rounded to two decimals before it is sent to [Open-Meteo](https://open-meteo.com/en/terms), without a name, an account or an
identifier. As with any website, the service sees the internet address of the request. It says it keeps logs, which may
contain coordinates, for up to 90 days.

## When Canopy reads

- It reads from the moment you open it. With another app in front it goes on, with a notification that has a **Stop** button. It
  stops a minute after the ignition is switched off. It never starts by itself.
- Android asks about location for the speed too, because it counts speed as location. On Android 14 and newer, reading
  behind other apps needs the location permission.
- `personal` also contains **Canopy Check**, a parked screen that shows what the car allows. It asks for Bluetooth and vehicle
  data, reads them while it is open, and shows them on screen only. Addresses, the odometer value and names of devices
  that aren't adapters are left out.

## Always

- No account, no advertising, no analytics and no server of ours.
- Android's cloud backup and device transfer are switched off for the app's data.
- Every permission can be refused.

Google Play has its own data practices, which this page doesn't cover.

Questions: open an issue on [GitHub](https://github.com/ajmcastro/car-android-telemetry-dashboard/issues), without personal
details.
