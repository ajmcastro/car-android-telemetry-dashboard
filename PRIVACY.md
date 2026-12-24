# Privacy

**Version 0.2 stores and sends nothing.** It has no internet access.

- **Canopy** shows speed, gear, ignition, outside temperature, fuel and range on screen, and keeps them only while it runs.
  While another app is in front it goes on reading, with a notification. It stops a minute after the ignition is switched off.
- Android also asks about location, because it counts vehicle speed as location. On Android 14 and newer, reading behind
  other apps needs the approximate location permission. The position itself isn't read yet.
- `personal` also contains **Canopy Check**, a parked screen that shows what the car allows. It asks for Bluetooth and vehicle
  data, reads them while it is open, and shows them on screen only. Addresses, the odometer value and names of devices
  that aren't adapters are left out.

Later versions will need some data to work. These are the limits they are built to, and this page is updated with each
feature:

| Data | Use | Leaves the car? |
|---|---|---|
| Vehicle readings | Shown, recorded as trips | No |
| Position | Weather, trips | Rounded to about 1 km, to the weather service only |
| Vehicle identification number | Not read | – |
| Bluetooth adapters | Connecting to yours | No |

- No account, no advertising, no analytics and no server of ours.
- Android's cloud backup and device transfer are switched off for the app's data.
- Every permission can be refused, and trips can be deleted in the app.

Google Play has its own data practices, which this page doesn't cover.

Questions: open an issue on [GitHub](https://github.com/ajmcastro/car-android-telemetry-dashboard/issues), without personal
details.
