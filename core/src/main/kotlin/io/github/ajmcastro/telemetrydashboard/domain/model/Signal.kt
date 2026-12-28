package io.github.ajmcastro.telemetrydashboard.domain.model

import kotlin.math.floor

/**
 * Everything the app can show or judge about the car, whatever it comes from. Screens and alerts use only these names.
 *
 * @property range Values outside it are measuring errors and are thrown away.
 * @property lifetime Milliseconds without a new or confirmed value until it counts as old.
 */
enum class Signal(val unit: String, val range: ClosedFloatingPointRange<Double>, val lifetime: Long) {
    SPEED("km/h", 0.0..400.0, 3_000),

    /** Position of the gear selector, see [Selector]. */
    SELECTOR("", 0.0..3.0, SLOW),

    /** Gear in use: 1 and up, 0 for none, -1 for reverse. */
    GEAR("", -1.0..12.0, SLOW),

    /** 1 with the ignition on, otherwise 0. */
    IGNITION("", 0.0..1.0, SLOW),
    OUTSIDE_TEMPERATURE("°C", -60.0..70.0, SLOW),

    /** 1 when the car asks for dark screens, otherwise 0. */
    NIGHT("", 0.0..1.0, SLOW),
    FUEL_CAPACITY("L", 1.0..1000.0, SLOW),
    FUEL("L", 0.0..1000.0, SLOW),
    RANGE("km", 0.0..5000.0, SLOW),

    // Computed
    FUEL_PERCENT("%", 0.0..100.0, SLOW),

    /** Since the app began to listen. */
    DISTANCE("km", 0.0..100_000.0, SLOW),
    CONSUMPTION("L/100 km", 0.0..100.0, SLOW),
}

private const val SLOW = 15_000L

/** Positions of the gear selector. The value of [Signal.SELECTOR] is the ordinal. */
enum class Selector { PARK, REVERSE, NEUTRAL, DRIVE }

enum class Quality {
    /** From the car, and recent. */
    LIVE,

    /** Worked out by the app. */
    ESTIMATED,

    /** Too old to be shown as current. */
    STALE,
}

data class Reading(val value: Double, val ageMillis: Long, val quality: Quality)

/** One value as it arrives. Times are milliseconds on a clock that never jumps. */
data class Sample(
    val signal: Signal,
    val value: Double,
    val time: Long,
    /** The app asked again and the car confirmed. Says nothing about how often the car reports by itself. */
    val confirmed: Boolean = false,
)

enum class Connection { CONNECTING, CONNECTED, NOT_ALLOWED, UNAVAILABLE }

/** Everything known at one moment. */
data class TelemetrySnapshot(
    val connection: Connection = Connection.CONNECTING,
    val readings: Map<Signal, Reading> = emptyMap(),
    /** Invented values. Every screen has to say so. */
    val demo: Boolean = false,
    val drive: DriveSummary? = null,
) {
    /** The value, only if it still holds. */
    fun current(signal: Signal): Double? = readings[signal]?.takeIf { it.quality != Quality.STALE }?.value

    /** °C as the car's own display shows it: rounded down. */
    val outside: Int? get() = current(Signal.OUTSIDE_TEMPERATURE)?.let { floor(it).toInt() }
}

/** How well the car reports while moving. Shown by the check screen after a drive. */
data class DriveSummary(
    val movingSeconds: Long,
    val speedUpdatesPerSecond: Double,
    val longestSpeedGapMillis: Long,
    val topSpeed: Double,
    val gears: Set<Int>,
)
