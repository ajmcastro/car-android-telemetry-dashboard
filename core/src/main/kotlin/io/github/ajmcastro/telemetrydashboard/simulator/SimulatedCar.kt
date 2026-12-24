package io.github.ajmcastro.telemetrydashboard.simulator

import io.github.ajmcastro.telemetrydashboard.domain.model.Sample
import io.github.ajmcastro.telemetrydashboard.domain.model.Selector
import io.github.ajmcastro.telemetrydashboard.domain.model.Signal

enum class Scenario {
    NORMAL,

    /** From 4 °C to 1 °C below zero within two minutes. */
    FREEZING,
    LOW_FUEL,

    /** Heavy rain and gusts down the road. */
    STORM,

    /** The car says nothing for half a minute of every five. */
    DROPPED,
}

/** A made-up car. Its drive repeats every five minutes: standing, town, open road, motorway, and back to a stop. */
class SimulatedCar(private val scenario: Scenario) {
    private var fuel = if (scenario == Scenario.LOW_FUEL) 5.4 else 38.0
    private var last = 0L

    /**
     * Has to be asked in order of time.
     *
     * @param elapsed milliseconds since the start of the drive.
     * @param time the same moment on the app's clock.
     */
    fun samples(elapsed: Long, time: Long): List<Sample> {
        val t = elapsed / 1000.0
        val lap = t % LAP
        val speed = speed(lap)
        fuel = (fuel - speed * (elapsed - last) / 3_600_000 * PER_KM).coerceAtLeast(0.5)
        last = elapsed
        if (scenario == Scenario.DROPPED && lap >= 60 && lap < 90) return emptyList()

        val outside = if (scenario == Scenario.FREEZING) 4 - 5 * (t / 120).coerceAtMost(1.0) else 17.75
        val gear = if (speed < 3) 0 else 1 + gearLimits.count { speed > it }
        val selector = if (lap < 5 || lap > 295) Selector.PARK else Selector.DRIVE
        return mapOf(
            Signal.SPEED to speed,
            Signal.SELECTOR to selector.ordinal.toDouble(),
            Signal.GEAR to gear.toDouble(),
            Signal.IGNITION to 1.0,
            Signal.OUTSIDE_TEMPERATURE to Math.round(outside * 4) / 4.0,
            Signal.NIGHT to 0.0,
            Signal.FUEL_CAPACITY to 56.0,
            Signal.FUEL to fuel,
            Signal.RANGE to fuel / PER_KM,
        ).map { (signal, value) -> Sample(signal, value, time) }
    }

    private fun speed(lap: Double): Double {
        val at = drive.indexOfLast { it.first <= lap }
        val (from, start) = drive[at]
        val (to, end) = drive.getOrNull(at + 1) ?: return 0.0
        val k = (lap - from) / (to - from)
        return start + (end - start) * k * k * (3 - 2 * k) // An S curve instead of a straight line: no jolts.
    }

    private companion object {
        const val LAP = 300.0
        const val PER_KM = 0.075 // litres
        val gearLimits = listOf(18, 32, 48, 65, 85)

        /** Seconds and km/h. */
        val drive = listOf(
            0 to 0, 8 to 0, 20 to 48, 45 to 52, 58 to 18, 70 to 50, 90 to 0, 100 to 0, 122 to 92, 160 to 88, 180 to 121,
            240 to 118, 255 to 70, 275 to 45, 290 to 0, 300 to 0,
        ).map { it.first.toDouble() to it.second.toDouble() }
    }
}
