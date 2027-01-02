# Changelog

Dates are the days of the commits. Every version so far was for internal testing.

## 0.13.2 (version code 17) – not released yet

### Changed
- New launcher icon: a road under a canopy of trees, towards the sun. Notifications have their own version in one colour.

## 0.13.1 (16) – 1 January 2027

### Fixed
- A fuel level that climbs after a stop no longer counts as a refuelling. In the car it rose by more than 3 L within three minutes of parking. A refuelling is now a rise
  of at least 8 L above the last steady level.
- The sound of a weather alert wasn't heard on the road. It is louder by about 12 dB, comes twice, and is tried again for half a minute if the car refuses it.

### Added
- Canopy Check shows when an alert last sounded and what came of it, and asks the car for more: parking brake, low fuel warning, hybrid battery, fuel type, wheel
  ticks, and the names of everything else it offers.

## 0.13.0 (15) – 1 January 2027

### Added
- **Refuelling** on the dashboard's Fuel page (`personal`). Canopy notices when the tank was filled, and asks for the litres from the pump. They correct the average
  use and the fuel used per trip, because the fuel level of the car isn't exact: over 390 km it fell by a fifth more than the car's trip computer counted.

## 0.12.1 (14) – 28 December 2026

### Changed
- The instrument pages have two rows of seven cards. The Mazda has no room for an eighth, which had stood alone in a row of its own, so that pages had to be scrolled.
  What was left out stands on another card or page.

## 0.12.0 (13) – 28 December 2026

### Added
- **Weather, Ahead, Alerts and Gauges** are walls of drawn instruments in `personal`, on cars with Car API 8: charts of rain, wind and temperature, a compass,
  the wind as the car meets it, scales that show how far each alert is away, and the drive so far. Parked, a page shows up to 16. While driving, Google's host
  allows fewer (six on the emulator), so the most important come first. Other cars keep the pages of 0.11.0.

### Changed
- **Average use** now counts all recorded trips, also those on which the level didn't move, and appears after 100 km and 6 L. In the car a single drive of 22 km
  had read 10.4 L/100 km where the car said 7.4.
- "Mist" instead of "Fog" where the forecast says fog but one can see further than a kilometre. Then there is no fog alert either.
- The outside temperature is rounded down, as the car's own display does.

## 0.11.0 (12) – 26 December 2026

### Changed
- **Gauges** has a new look: one large drawn panel in the colours of the dashboard, with fuel as the main dial above range, outside temperature and gear.
  Beside it stand alerts, distance and time of this drive, and average use. Low fuel turns the panel amber.

## 0.10.0 (11) – 25 December 2026

### Added
- **Gauges** for driving, in `personal`: tap **Vehicle** for fuel, range, outside temperature, gear, the distance of this drive and its average fuel
  use, as six large tiles. Low fuel turns its gauge yellow.

## 0.9.2 (10) – 25 December 2026
- Driving screens show the right icons after an update.

## 0.9.1 (9) – 25 December 2026

Replaces 0.9.0 (8), which was built but not committed.

### Added
- **Dashboard** for the parked car, in `personal`: Overview, Drive, Fuel, Weather and Trips, by day and by night. The car blocks it while
  driving.
- **Trips** record themselves while Canopy runs, stay in the car, and can be saved as a table or deleted.
- Average fuel use, estimated from the fuel level over recorded trips.
- Two soft tones when a weather alert begins, in `personal`, with a switch in Set up. Android lets a weather app's notifications neither
  pop up nor sound in a car.
- User guide, architecture guide and Play checklist.

### Changed
- "Vehicle" on the driving screen no longer shows the speed. It changed every second, and Google's host then held back other
  updates, alerts included. The speed is in the car's own dial and on the dashboard.
- The download is about a tenth of its former size, because unused code is removed.

## 0.4.1 (7) – 25 December 2026
- A moon for clear nights.
- Points at sea no longer count as the way ahead.
- An alert that is still ahead says "Be ready to slow down".
- The text of a notification follows its alert, without a new sound.

## 0.4.0 (6) – 24 December 2026
- Driving screens Weather, Next hours, Ahead and Alerts.
- Notifications for new alerts.

## 0.3.0 (5) – 24 December 2026
- Weather here, ahead and at saved places, from Open-Meteo.
- Alerts for ice, heavy rain, snow, fog, gusts and low fuel.

## 0.2.0 (4) – 24 December 2026
- Live values from the car, simulated drives, and the setup screen.

## 0.1.2 (3) – 24 December 2026
- Canopy Check says why pairing with an adapter fails.

## 0.1.1 (2) – 24 December 2026
- Canopy Check works on Android 13.

## 0.1.0 (1) – 23 December 2026
- First version: an empty driving screen and Canopy Check.
