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
    /** Litres. The level is coarse, so a short trip has none worth showing. */
    val fuelUsed: Double?
        get() = if (fuelFrom == null || fuelNow == null) null else (burnt + fuelFrom - fuelNow).takeIf { it >= MIN_FUEL }

    /** L/100 km. */
    val consumption: Double? get() = fuelUsed?.takeIf { distance >= MIN_DISTANCE }?.let { it / distance * 100 }

    /** km/h, without the stops. */
    val averageSpeed: Double? get() = if (movingMillis < 60_000) null else distance / movingMillis * 3_600_000

    private companion object {
        const val MIN_FUEL = 1.0
        const val MIN_DISTANCE = 20.0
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
