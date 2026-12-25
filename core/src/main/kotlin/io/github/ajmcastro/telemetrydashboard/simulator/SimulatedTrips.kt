package io.github.ajmcastro.telemetrydashboard.simulator

import io.github.ajmcastro.telemetrydashboard.domain.TelemetryHub
import io.github.ajmcastro.telemetrydashboard.domain.insights.Insight
import io.github.ajmcastro.telemetrydashboard.domain.insights.InsightKind
import io.github.ajmcastro.telemetrydashboard.domain.insights.Insights
import io.github.ajmcastro.telemetrydashboard.domain.model.TelemetrySnapshot
import io.github.ajmcastro.telemetrydashboard.domain.trips.Trip
import io.github.ajmcastro.telemetrydashboard.domain.trips.TripAlert
import io.github.ajmcastro.telemetrydashboard.domain.trips.TripPoint
import io.github.ajmcastro.telemetrydashboard.domain.trips.TripRecord
import io.github.ajmcastro.telemetrydashboard.domain.trips.TripRecorder
import io.github.ajmcastro.telemetrydashboard.domain.trips.TripStore

/** Trips of the [SimulatedCar], newest first, for a look at the history without a car. They are never stored. */
fun simulatedTrips(now: Long): List<TripRecord> {
    val store = MemoryTripStore()
    val hour = 3_600_000L
    for ((ago, minutes) in listOf(50 * hour to 42, 27 * hour to 18, hour to 28)) {
        val recorder = TripRecorder(store)
        val hub = TelemetryHub()
        val car = SimulatedCar(Scenario.NORMAL)
        val start = now - ago
        for (second in 0..minutes * 60) {
            val time = second * 1_000L
            car.samples(time, time).forEach { hub.add(it) }
            val gusts = Insight(InsightKind.GUSTS, 64.0, crosswind = true)
            val active = if (second in 640..900) listOf(gusts) else emptyList()
            recorder.record(start + time, TelemetrySnapshot(readings = hub.readings(time)), Insights(active, emptySet()), null)
        }
    }
    return store.records()
}

/** Forgets everything with the app. */
class MemoryTripStore : TripStore {
    private class Kept(var trip: Trip, val points: MutableList<TripPoint> = mutableListOf(), val alerts: MutableMap<Pair<InsightKind, Long>, TripAlert> = mutableMapOf())

    private val kept = mutableListOf<Kept>()

    fun records() = kept.asReversed().map { TripRecord(it.trip, it.points.toList(), it.alerts.values.toList()) }

    override fun newest() = kept.lastOrNull()?.trip

    override fun begin(trip: Trip) = trip.copy(id = (kept.lastOrNull()?.trip?.id ?: 0) + 1).also { kept += Kept(it) }

    override fun save(trip: Trip, point: TripPoint, alerts: Collection<TripAlert>): Boolean {
        val it = kept.find { it.trip.id == trip.id } ?: return false
        it.trip = trip
        it.points += point
        for (alert in alerts) it.alerts[alert.kind to alert.from] = alert
        return true
    }

    override fun delete(id: Long) {
        kept.removeAll { it.trip.id == id }
    }
}
