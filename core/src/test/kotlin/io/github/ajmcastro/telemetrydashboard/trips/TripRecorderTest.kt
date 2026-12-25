package io.github.ajmcastro.telemetrydashboard.trips

import io.github.ajmcastro.telemetrydashboard.domain.insights.Insight
import io.github.ajmcastro.telemetrydashboard.domain.insights.InsightKind
import io.github.ajmcastro.telemetrydashboard.domain.insights.Insights
import io.github.ajmcastro.telemetrydashboard.domain.model.Quality
import io.github.ajmcastro.telemetrydashboard.domain.model.Reading
import io.github.ajmcastro.telemetrydashboard.domain.model.Signal
import io.github.ajmcastro.telemetrydashboard.domain.model.TelemetrySnapshot
import io.github.ajmcastro.telemetrydashboard.domain.trips.TripRecorder
import io.github.ajmcastro.telemetrydashboard.simulator.MemoryTripStore
import io.github.ajmcastro.telemetrydashboard.simulator.simulatedTrips
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TripRecorderTest {
    private val store = MemoryTripStore()
    private var recorder = TripRecorder(store)
    private var now = 1_800_000_000_000L
    private var metres = 0.0

    /** Drives at an even speed. */
    private fun drive(seconds: Int, speed: Double, fuel: Double? = null, demo: Boolean = false, insights: Insights = Insights()) = repeat(seconds) {
        now += 1_000
        metres += speed / 3.6
        val values = listOfNotNull(Signal.SPEED to speed, Signal.DISTANCE to metres / 1_000, fuel?.let { Signal.FUEL to it })
        recorder.record(now, TelemetrySnapshot(readings = values.associate { it.first to Reading(it.second, 0, Quality.LIVE) }, demo = demo), insights, null)
    }

    private val trips get() = store.records()

    @Test
    fun `measures distance, time and top speed`() {
        drive(60, 0.0)
        assertTrue("standing is no trip", trips.isEmpty())
        drive(600, 90.0)
        drive(100, 0.0)
        drive(600, 60.0)
        val trip = trips.single().trip
        assertEquals(25.0, trip.distance, 0.05)
        assertEquals(1_200_000.0, trip.movingMillis.toDouble(), 2_000.0)
        assertEquals(90.0, trip.topSpeed, 0.0)
        assertEquals(75.0, trip.averageSpeed!!, 0.3)
        assertEquals("one point for the stop", 1_201, trips.single().points.size)
    }

    @Test
    fun `a stop over ten minutes begins another trip, a shorter one doesn't`() {
        drive(100, 50.0)
        drive(590, 0.0)
        drive(100, 50.0)
        assertEquals(1, trips.size)
        drive(610, 0.0)
        drive(100, 50.0)
        assertEquals(2, trips.size)
        assertEquals("newest first", now, trips[0].trip.end)
    }

    @Test
    fun `goes on after the app was ended, and loses nothing that was stored`() {
        drive(100, 72.0)
        val before = trips.single()
        recorder = TripRecorder(store)
        metres = 0.0
        now += 60_000
        drive(100, 72.0)
        val after = trips.single()
        assertEquals(before.points, after.points.take(100))
        assertEquals(before.trip.start, after.trip.start)
        assertEquals("the missing minute is not invented", 4.0, after.trip.distance, 0.06)
    }

    @Test
    fun `forgets what was only moving the car`() {
        drive(20, 10.0)
        drive(700, 0.0)
        drive(100, 50.0)
        assertEquals(1, trips.size)
    }

    @Test
    fun `driving on after the trip was deleted is a new trip`() {
        drive(100, 50.0)
        store.delete(trips.single().trip.id)
        drive(100, 50.0)
        assertEquals(1.4, trips.single().trip.distance, 0.03)
    }

    @Test
    fun `creeping counts for the distance`() {
        drive(100, 50.0)
        val before = trips.single().trip.distance
        drive(1, 0.0)
        drive(300, 0.9)
        drive(1, 5.0)
        assertEquals(before + 0.076, trips.single().trip.distance, 0.002)
    }

    @Test
    fun `counts fuel across a refuelling`() {
        drive(1_000, 100.0, fuel = 20.0)
        drive(1, 100.0, fuel = 18.0)
        drive(300, 0.0, fuel = 18.0)
        drive(1, 50.0, fuel = 50.0)
        drive(1_000, 100.0, fuel = 48.5)
        val trip = trips.single().trip
        assertEquals(3.5, trip.fuelUsed!!, 0.001)
        assertEquals(6.3, trip.consumption!!, 0.05)
    }

    @Test
    fun `names no fuel for a short trip`() {
        drive(100, 50.0, fuel = 20.0)
        drive(100, 50.0, fuel = 19.8)
        assertNull(trips.single().trip.fuelUsed)
        assertNull(trips.single().trip.consumption)
    }

    @Test
    fun `keeps each alert with its time`() {
        val gusts = Insights(listOf(Insight(InsightKind.GUSTS, 70.0)))
        drive(10, 50.0)
        drive(20, 50.0, insights = gusts)
        drive(10, 50.0)
        drive(5, 50.0, insights = gusts)
        val alerts = trips.single().alerts
        assertEquals(listOf(19_000L, 4_000L), alerts.map { it.to - it.from })
    }

    @Test
    fun `never stores a demo or a car without data`() {
        drive(100, 50.0, demo = true)
        recorder.record(now, TelemetrySnapshot(), Insights(), null)
        assertTrue(trips.isEmpty())
    }

    @Test
    fun `the simulated history looks like a real one`() {
        val trips = simulatedTrips(now)
        assertEquals(3, trips.size)
        assertTrue(trips.zipWithNext().all { (a, b) -> a.trip.start > b.trip.end })
        assertTrue(trips.all { it.trip.distance > 5 && it.alerts.size == 1 })
    }
}
