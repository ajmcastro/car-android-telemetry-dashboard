package io.github.ajmcastro.telemetrydashboard.domain.trips

import io.github.ajmcastro.telemetrydashboard.domain.insights.InsightKind
import io.github.ajmcastro.telemetrydashboard.domain.weather.Position

/** One drive in numbers. Times are milliseconds since 1970. */
data class Trip(
    /** 0 until it is stored. */
    val id: Long = 0,
    val start: Long,
    /** The last movement. */
    val end: Long,
    /** Kilometres. */
    val distance: Double = 0.0,
    val movingMillis: Long = 0,
    val topSpeed: Double = 0.0,
    /** Litres used before the last refuelling on the way. */
    val burnt: Double = 0.0,
    /** The level at the start, or after the last refuelling. */
    val fuelFrom: Double? = null,
    val fuelNow: Double? = null,
) {
    /** Litres by which the level fell, 0 included: after refuelling it can stay at "full" for a whole trip. */
    val fuelDrop: Double? get() = if (fuelFrom == null || fuelNow == null) null else (burnt + fuelFrom - fuelNow).coerceAtLeast(0.0)

    /**
     * Litres. The level is coarse, so a short trip has none worth showing.
     *
     * @param scale the correction by the pump, see [scale].
     */
    fun fuelUsed(scale: Double = 1.0): Double? = fuelDrop?.takeIf { it >= MIN_FUEL }?.let { it * scale }

    /** L/100 km. Only a long trip has one, see [FuelUse]. */
    fun consumption(scale: Double = 1.0): Double? = FuelUse.of(listOf(this), scale).per100

    /** km/h, without the stops. */
    val averageSpeed: Double? get() = if (movingMillis < 60_000) null else distance / movingMillis * 3_600_000

    private companion object {
        const val MIN_FUEL = 1.0
    }
}

/**
 * What the car uses, worked out from the level in the tank over several trips.
 *
 * The level of a real car moves in steps of about 0.3 L, stands still at "full" long after refuelling, and then falls faster than
 * the fuel is used. One drive of 22 km read 3 L/100 km too much. A long way helps, if the trips count on which the level didn't move,
 * but even 390 km read a fifth too much. The litres from the pump correct that, see [scale].
 */
data class FuelUse(val distance: Double, val litres: Double) {
    /** L/100 km, or null if it would be a guess. */
    val per100: Double? get() = if (distance < MIN_DISTANCE || litres < MIN_FUEL) null else litres / distance * 100

    companion object {
        const val MIN_DISTANCE = 100.0 // km
        const val MIN_FUEL = 6.0 // litres
        private const val ENOUGH = 60.0 // litres. About a tank, so that it follows the season and the driver.

        /** @param trips newest first. */
        fun of(trips: List<Trip>, scale: Double = 1.0): FuelUse {
            var sum = FuelUse(0.0, 0.0)
            for (trip in trips) {
                val drop = trip.fuelDrop ?: continue
                if (sum.litres >= ENOUGH) break
                sum = FuelUse(sum.distance + trip.distance, sum.litres + drop * scale)
            }
            return sum
        }
    }
}

/** The car at one second of a trip. Null where the car said nothing. */
data class TripPoint(
    val time: Long,
    val speed: Double,
    /** Kilometres since the start of the trip. */
    val distance: Double,
    val gear: Int? = null,
    val fuel: Double? = null,
    val outside: Double? = null,
    val position: Position? = null,
)

data class TripAlert(
    val kind: InsightKind,
    val from: Long,
    val to: Long,
    val value: Double? = null,
    /** How far ahead it was when it came up. */
    val minutes: Int = 0,
    val crosswind: Boolean = false,
)

data class TripRecord(val trip: Trip, val points: List<TripPoint>, val alerts: List<TripAlert>)

/** Where trips are kept. */
interface TripStore {
    fun newest(): Trip?

    /** @return the trip with its id. */
    fun begin(trip: Trip): Trip

    /**
     * All or nothing. Alerts with the same kind and start replace the earlier version.
     *
     * @return false if the trip was deleted meanwhile. It doesn't come back.
     */
    fun save(trip: Trip, point: TripPoint, alerts: Collection<TripAlert>): Boolean
    fun delete(id: Long)
}
