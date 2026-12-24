# Privacy

**Version 0.3 sends one thing: positions rounded to about 1 km, to the weather service.** Nothing else leaves the car.

- **Canopy** shows speed, gear, ignition, outside temperature, fuel and range on screen, and keeps them only while it runs.
  While another app is in front it goes on reading, with a notification. It stops a minute after the ignition is switched off.
- Android also asks about location, because it counts vehicle speed as location. On Android 14 and newer, reading behind
  other apps needs the location permission.
- **Weather:** the position is read to get the forecast for where you are, for up to three points on the way, and for places
  you save. Every position is rounded to two decimals, about 1 km, before it is sent or stored. It goes to
  [Open-Meteo](https://open-meteo.com/en/terms) without a name, an account or an identifier. As with any website, the service sees the
  internet address of the request. It says it keeps logs, which may contain coordinates, for up to 90 days.
- **Kept in the car:** the last forecast with its rounded positions, and the places you save, Home and Work. A place can be removed
  in the setup screen. Everything goes when the app is uninstalled or its data is cleared.
- `personal` also contains **Canopy Check**, a parked screen that shows what the car allows. It asks for Bluetooth and vehicle
  data, reads them while it is open, and shows them on screen only. Addresses, the odometer value and names of devices
  that aren't adapters are left out.

Later versions will need more data. These are the limits all versions are built to, and this page is updated with each
feature:

| Data | Use | Leaves the car? |
|---|---|---|
| Vehicle readings | Shown, used for alerts, later recorded as trips | No |
| Position | Weather, later trips | Rounded to about 1 km, to the weather service only |
| Vehicle identification number | Not read | – |
| Bluetooth adapters | Connecting to yours | No |

- No account, no advertising, no analytics and no server of ours.
- Android's cloud backup and device transfer are switched off for the app's data.
- Every permission can be refused, and trips will be deletable in the app.

Google Play has its own data practices, which this page doesn't cover.

Questions: open an issue on [GitHub](https://github.com/ajmcastro/car-android-telemetry-dashboard/issues), without personal
details.
