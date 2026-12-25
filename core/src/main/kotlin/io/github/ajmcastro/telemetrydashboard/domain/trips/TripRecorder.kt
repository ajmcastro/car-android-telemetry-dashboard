package io.github.ajmcastro.telemetrydashboard.domain.trips

import io.github.ajmcastro.telemetrydashboard.domain.insights.InsightKind
import io.github.ajmcastro.telemetrydashboard.domain.insights.Insights
import io.github.ajmcastro.telemetrydashboard.domain.model.Signal
import io.github.ajmcastro.telemetrydashboard.domain.model.TelemetrySnapshot
import io.github.ajmcastro.telemetrydashboard.domain.weather.Position

/**
 * Turns what the car says into trips. Called about once a second.
 *
 * One rule decides where a trip ends: a stop of more than ten minutes. So a trip goes on after a short stop with the
 * ignition off, and also after Android ended the app. Nothing has to be closed, and whatever was stored is complete.
 *
 * Not thread-safe.
 */
class TripRecorder(private val store: TripStore) {
    private var trip: Trip? = store.newest()

    /** As it was last stored. */
    val current: Trip? get() = trip

    private var last: TripPoint? = null
    private var asked: Long? = null
    private var meter: Double? = null
    private var pending = 0.0 // Kilometres that no point has yet: creeping, slower than what counts as moving.
    private val alerts = mutableMapOf<InsightKind, TripAlert>()

    /** @param now milliseconds since 1970, on a clock that doesn't jump while the recorder lives. */
    fun record(now: Long, car: TelemetrySnapshot, insights: Insights, position: Position?) {
        if (car.demo) return
        val step = asked?.let { now - it }?.takeIf { it in 1..MAX_STEP } ?: 0
        asked = now
        // The meter starts again at zero with every new connection to the car.
        val total = car.readings[Signal.DISTANCE]?.value
        val driven = if (total == null) 0.0 else meter?.let { total - it }?.coerceAtLeast(0.0) ?: 0.0
        meter = total ?: meter

        val speed = car.current(Signal.SPEED) ?: return
        val moving = speed >= MOVING
        var current = trip?.takeIf { now - it.end in 0..PAUSE }
        if (current == null) {
            if (speed < STARTED) return
            trip?.let { if (it.distance < WORTH_KEEPING) store.delete(it.id) }
            alerts.clear()
            pending = 0.0
            current = store.begin(Trip(start = now, end = now))
            last = null
        }
        pending += driven
        // A stop needs one point only. What comes after it is the same until the car moves again.
        if (!moving && last.let { it == null || it.speed == 0.0 }) {
            trip = current
            return
        }

        val fuel = car.current(Signal.FUEL)
        val refuelled = fuel != null && current.fuelNow != null && fuel > current.fuelNow + REFUELLED
        current = current.copy(
            end = now,
            distance = current.distance + pending,
            movingMillis = current.movingMillis + step,
            topSpeed = maxOf(current.topSpeed, speed),
            burnt = if (refuelled) current.burnt + (current.fuelFrom!! - current.fuelNow).coerceAtLeast(0.0) else current.burnt,
            fuelFrom = if (refuelled) fuel else current.fuelFrom ?: fuel,
            fuelNow = fuel ?: current.fuelNow,
        )
        pending = 0.0
        val point = TripPoint(
            now, if (moving) speed else 0.0, current.distance, car.current(Signal.GEAR)?.toInt(), fuel,
            car.current(Signal.OUTSIDE_TEMPERATURE), position,
        )
        follow(insights, now)
        val kept = store.save(current, point, alerts.values)
        // Deleted by the driver: what comes now is another trip.
        trip = if (kept) current else null
        last = if (kept) point else null
    }

    private fun follow(insights: Insights, now: Long) {
        alerts.keys.retainAll(insights.active.mapTo(mutableSetOf()) { it.kind })
        for (it in insights.active) {
            alerts[it.kind] = alerts[it.kind]?.copy(to = now) ?: TripAlert(it.kind, now, now, it.value, it.minutes, it.crosswind)
        }
    }

    companion object {
        /** A longer stop ends the trip. */
        const val PAUSE = 10 * 60_000L
        private const val MAX_STEP = 3_000L
        private const val STARTED = 5.0 // km/h
        private const val MOVING = 1.0 // km/h
        private const val REFUELLED = 2.0 // litres
        private const val WORTH_KEEPING = 0.3 // km. Less is moving the car, not a trip.
    }
}
