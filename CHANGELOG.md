# Changelog

Dates are the days of the commits. Every version so far was for internal testing.

## 0.11.0 (version code 12) – not released yet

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
