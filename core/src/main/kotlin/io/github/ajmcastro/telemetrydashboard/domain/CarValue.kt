package io.github.ajmcastro.telemetrydashboard.domain

import io.github.ajmcastro.telemetrydashboard.domain.model.Selector
import io.github.ajmcastro.telemetrydashboard.domain.model.Signal
import kotlin.math.abs

/** What Android cars report, and how their units become ours. */
enum class CarValue(val signal: Signal) {
    /** First, because fuel can't be understood without it. */
    FUEL_CAPACITY(Signal.FUEL_CAPACITY),
    FUEL(Signal.FUEL),
    RANGE(Signal.RANGE),
    SPEED(Signal.SPEED),
    SELECTOR(Signal.SELECTOR),
    GEAR(Signal.GEAR),
    IGNITION(Signal.IGNITION),
    OUTSIDE_TEMPERATURE(Signal.OUTSIDE_TEMPERATURE),
    NIGHT(Signal.NIGHT);

    /**
     * @param raw as the car gives it: a number or a Boolean.
     * @param rawCapacity tank size in the car's own unit, if known.
     * @return null if it means nothing.
     */
    fun convert(raw: Any, rawCapacity: Double?): Double? {
        val number = (raw as? Number)?.toDouble()
        return when (this) {
            FUEL_CAPACITY -> number?.let { it / fuelDivisor(it) }
            // Without a tank size the unit would be a guess.
            FUEL -> if (number == null || rawCapacity == null || rawCapacity <= 0) null else number / fuelDivisor(rawCapacity)
            RANGE -> number?.div(1000)
            SPEED -> number?.let { abs(it) * 3.6 } // Negative in reverse.
            SELECTOR -> when (raw) {
                NEUTRAL -> Selector.NEUTRAL
                REVERSE -> Selector.REVERSE
                PARK -> Selector.PARK
                // Some cars name the gear chosen by hand here.
                is Int -> if (raw == DRIVE || forwardGear(raw) != null) Selector.DRIVE else null
                else -> null
            }?.ordinal?.toDouble()
            GEAR -> when (raw) {
                NEUTRAL, PARK -> 0.0
                REVERSE -> -1.0
                is Int -> forwardGear(raw)?.toDouble()
                else -> null
            }
            IGNITION -> when (raw) {
                IGNITION_ON, IGNITION_START -> 1.0
                is Int -> if (raw in IGNITION_LOCK..IGNITION_ACCESSORY) 0.0 else null
                else -> null
            }
            OUTSIDE_TEMPERATURE -> number
            NIGHT -> (raw as? Boolean)?.let { if (it) 1.0 else 0.0 }
        }
    }

    companion object {
        // Android's VehicleGear and VehicleIgnitionState.
        private const val NEUTRAL = 0x1
        private const val REVERSE = 0x2
        private const val PARK = 0x4
        private const val DRIVE = 0x8
        private const val FIRST = 0x10
        private const val IGNITION_LOCK = 1
        private const val IGNITION_ACCESSORY = 3
        private const val IGNITION_ON = 4
        private const val IGNITION_START = 5

        /** Android asks for millilitres, but the Mazda CX-5 answers in litres. No tank is smaller than 1 l or larger than 1,000 l. */
        private fun fuelDivisor(rawCapacity: Double) = if (rawCapacity < 1000) 1.0 else 1000.0

        /** First gear is 0x10, and each further one doubles it. */
        private fun forwardGear(raw: Int): Int? =
            (1..12).firstOrNull { raw == FIRST shl (it - 1) }
    }
}
