# Contributing

Thank you for helping. The [implementation plan](docs/IMPLEMENTATION_PLAN.md) shows what is being built and in which
order. For anything larger than a fix, open an issue first.

## Before you send a change

```bash
./gradlew :buildSrc:test build
```

```bash
scripts/check-private-data.sh
```

The first runs the tests, lint and the manifest checks for both flavours. Warnings count as errors.

## Rules that don't bend

1. **Read-only towards the car.** No code that clears faults, changes settings or drives an actuator.
2. **Only `CarAppActivity` is `distractionOptimized`.** Any other activity must stay blocked while driving.
3. **The parked dashboard lives only in the `personal` flavour**, in packages under `ui.parked`.
4. **Nothing private in the repository:** no VIN, position, real drive, adapter address, key or password. Test data is
   made up. A fake VIN contains `TESTCAR`, and a fake Bluetooth address starts with `00:00:00`.
5. **Decisions belong in `core`**, with tests. Screens only show the result.
6. **Say what was tested where.** The emulator can't prove that something works in a car.

## Style

- Kotlin official style, 120 columns. `.editorconfig` has the details.
- Comments explain why, not what.
- Text shown to the user goes in `values` (English) and `values-pt` (Portuguese, Portugal).
- New dependencies need a reason in the pull request.

By contributing you agree that your work is published under the [MIT licence](LICENSE), and to follow the
[code of conduct](CODE_OF_CONDUCT.md).
