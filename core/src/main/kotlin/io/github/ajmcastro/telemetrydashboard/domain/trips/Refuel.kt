package io.github.ajmcastro.telemetrydashboard.domain.trips

import io.github.ajmcastro.telemetrydashboard.domain.model.Signal
import io.github.ajmcastro.telemetrydashboard.domain.model.TelemetrySnapshot

/** Filling the tank, as the level showed it, and as the pump did. */
data class Refuel(
    /** 0 until it is stored. */
    val id: Long = 0,
    /** Milliseconds since 1970, when the higher level was seen. */
    val time: Long,
    /** Litres by the level. */
    val before: Double,
    val after: Double,
    /** Litres by the pump. Null until the driver has entered them. */
    val litres: Double? = null,
) {
    val rise: Double get() = after - before

    /** What the pump can have shown. A level is wrong by a fifth, not by half. */
    val possible: ClosedFloatingPointRange<Double> get() = rise * 0.6..rise * 1.6
}

/**
 * How many litres are used when the level falls by one.
 *
 * The level that a car gives to apps is its gauge written as litres, not a measured volume: in the Mazda it fell by about a fifth more than the trip
 * computer counted. The pump measures. Its litres against the rise of the level give the correction.
 */
fun List<Refuel>.scale(): Double {
    val known = filter { it.litres != null }.sortedByDescending { it.time }.take(5)
    val rise = known.sumOf { it.rise }
    // The level is coarse: a few litres would correct with an error of their own.
    return if (rise < ENOUGH) 1.0 else known.sumOf { it.litres!! } / rise
}

private const val ENOUGH = 20.0

/** Where refuellings are kept. */
interface RefuelStore {
    fun newestRefuel(): Refuel?

    /** @return the refuelling with its id. */
    fun add(refuel: Refuel): Refuel

    /** Changes nothing else, so that it never overwrites what the driver entered. */
    fun raise(id: Long, after: Double)
}

/**
 * Notices from the level that the tank was filled. Called about once a second, also while the car stands.
 *
 * Not thread-safe.
 *
 * @param last the newest trip: what the level was before this app started.
 */
class RefuelWatch(private val store: RefuelStore, last: Trip?) {
    private var newest = store.newestRefuel()

    /** The lowest level since the last refuelling. */
    private var level: Double? = newest?.takeIf { last?.fuelNow == null || it.time > last.end }?.after ?: last?.fuelNow
    private var lowerSince: Long? = null
    private var higherSince: Long? = null

    /** @return whether something was stored. */
    fun record(now: Long, car: TelemetrySnapshot): Boolean {
        if (car.demo) return false
        val fuel = car.current(Signal.FUEL) ?: return false
        // The gauge may climb for a while.
        newest?.takeIf { now - it.time in 0..SETTLING && fuel > it.after }?.let {
            store.raise(it.id, fuel)
            newest = it.copy(after = fuel)
            level = fuel
            return true
        }
        val known = level
        lowerSince = if (known == null || fuel < known) lowerSince ?: now else null
        higherSince = if (known != null && fuel >= known + LEAST) higherSince ?: now else null
        // One wrong value, for example while the car starts, is neither an empty tank nor a full one.
        if (lowerSince.let { it != null && now - it >= SURE_LOWER }) {
            level = fuel
            lowerSince = null
        }
        if (higherSince.let { it == null || now - it < SURE_HIGHER }) return false
        newest = store.add(Refuel(time = now, before = known!!, after = fuel))
        level = fuel
        higherSince = null
        return true
    }

    private companion object {
        const val LEAST = 5.0 // litres. On a slope the level moves too.
        const val SURE_LOWER = 30_000L
        const val SURE_HIGHER = 10_000L
        const val SETTLING = 10 * 60_000L
    }
}
