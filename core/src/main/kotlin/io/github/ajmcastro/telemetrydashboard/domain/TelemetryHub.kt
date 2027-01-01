package io.github.ajmcastro.telemetrydashboard.domain

import io.github.ajmcastro.telemetrydashboard.domain.model.DriveSummary
import io.github.ajmcastro.telemetrydashboard.domain.model.Quality
import io.github.ajmcastro.telemetrydashboard.domain.model.Reading
import io.github.ajmcastro.telemetrydashboard.domain.model.Sample
import io.github.ajmcastro.telemetrydashboard.domain.model.Signal
import io.github.ajmcastro.telemetrydashboard.domain.trips.REFUELLED

/**
 * The one place where all values meet. Every signal has a value, an age and a quality.
 *
 * Not thread-safe: one coroutine owns it and hands out snapshots.
 */
class TelemetryHub {
    private class Stored(val value: Double, val time: Long, val estimated: Boolean)

    /** Per signal, the last value of each source. A lower number is a better source. */
    private val latest = mutableMapOf<Signal, MutableMap<Int, Stored>>()
    private val drive = DriveMeter()

    private var lastSpeed: Sample? = null
    private var distance = 0.0
    private var tank: Pair<Double, Double>? = null // Fuel and distance where consumption is counted from.

    fun add(sample: Sample, source: Int = 0) {
        if (!put(sample.signal, sample.value, sample.time, source)) return
        // With two sources for one signal, only the one that is shown may count.
        if (best(sample.signal, sample.time)?.key != source) return
        when (sample.signal) {
            Signal.SPEED -> {
                travel(sample)
                drive.speed(sample)
            }
            Signal.GEAR -> drive.gear(sample.value.toInt())
            Signal.FUEL, Signal.FUEL_CAPACITY -> fuel(sample.time)
            else -> Unit
        }
    }

    fun readings(now: Long): Map<Signal, Reading> = latest.keys.associateWith { signal ->
        val stored = best(signal, now)!!.value
        val age = (now - stored.time).coerceAtLeast(0)
        Reading(
            stored.value, age,
            when {
                age > signal.lifetime -> Quality.STALE
                stored.estimated -> Quality.ESTIMATED
                else -> Quality.LIVE
            },
        )
    }

    fun driveSummary(): DriveSummary? = drive.summary()

    private fun put(signal: Signal, value: Double, time: Long, source: Int = 0, estimated: Boolean = false): Boolean {
        if (value !in signal.range) return false // Also catches NaN.
        val sources = latest.getOrPut(signal) { sortedMapOf() }
        if (sources[source].let { it != null && it.time > time }) return false
        sources[source] = Stored(value, time, estimated)
        return true
    }

    /** The best source with a fresh value. If all are old, the youngest value. */
    private fun best(signal: Signal, now: Long): Map.Entry<Int, Stored>? {
        val sources = latest[signal]?.entries ?: return null
        return sources.firstOrNull { now - it.value.time <= signal.lifetime } ?: sources.maxByOrNull { it.value.time }
    }

    private fun current(signal: Signal, now: Long): Double? =
        best(signal, now)?.value?.takeIf { now - it.time <= signal.lifetime }?.value

    private fun travel(speed: Sample) {
        lastSpeed?.let { last ->
            val millis = speed.time - last.time
            // Nobody knows what happened in a gap, so it adds nothing.
            if (millis in 1..Signal.SPEED.lifetime) distance += (last.value + speed.value) / 2 * millis / 3_600_000
        }
        lastSpeed = speed
        put(Signal.DISTANCE, distance, speed.time, estimated = true)
    }

    private fun fuel(now: Long) {
        val fuel = current(Signal.FUEL, now) ?: return
        current(Signal.FUEL_CAPACITY, now)?.let { put(Signal.FUEL_PERCENT, (fuel / it * 100).coerceAtMost(100.0), now) }

        val start = tank
        if (start == null || fuel > start.first + REFUELLED) {
            tank = fuel to distance
            latest.remove(Signal.CONSUMPTION)
            return
        }
        val used = start.first - fuel
        val travelled = distance - start.second
        // The level moves in steps and with every slope. Over a short distance the result would be noise.
        if (travelled >= MIN_DISTANCE && used >= MIN_FUEL) {
            put(Signal.CONSUMPTION, used / travelled * 100, now, estimated = true)
        }
    }

    private companion object {
        const val MIN_FUEL = 1.0 // litres
        const val MIN_DISTANCE = 20.0 // km
    }
}

/** Measures how often the car reports its speed by itself while moving. */
internal class DriveMeter {
    private var last: Long? = null
    private var movingMillis = 0L
    private var updates = 0
    private var longestGap = 0L
    private var top = 0.0
    private val gears = sortedSetOf<Int>()

    fun speed(sample: Sample) {
        if (sample.confirmed) return
        if (sample.value < MOVING) {
            last = null
            return
        }
        last?.let {
            val gap = sample.time - it
            movingMillis += gap
            updates++
            longestGap = maxOf(longestGap, gap)
        }
        last = sample.time
        top = maxOf(top, sample.value)
    }

    fun gear(gear: Int) {
        if (last != null) gears += gear
    }

    fun summary(): DriveSummary? = if (movingMillis == 0L) null else
        DriveSummary(movingMillis / 1000, updates * 1000.0 / movingMillis, longestGap, top, gears.toSet())

    private companion object {
        const val MOVING = 5.0 // km/h
    }
}
