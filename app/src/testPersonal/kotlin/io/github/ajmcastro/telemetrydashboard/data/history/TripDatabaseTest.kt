package io.github.ajmcastro.telemetrydashboard.data.history

import io.github.ajmcastro.telemetrydashboard.domain.insights.InsightKind
import io.github.ajmcastro.telemetrydashboard.domain.trips.Trip
import io.github.ajmcastro.telemetrydashboard.domain.trips.TripAlert
import io.github.ajmcastro.telemetrydashboard.domain.trips.TripPoint
import io.github.ajmcastro.telemetrydashboard.domain.weather.Position
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class TripDatabaseTest {
    private val context = RuntimeEnvironment.getApplication()
    private var database = TripDatabase(context)

    @After
    fun close() = database.close()

    private fun point(time: Long) = TripPoint(time, 50.5, 1.25, 4, 20.5, null, Position(40.0, -20.0))

    private fun fill(start: Long, points: Int): Trip {
        var trip = database.begin(Trip(start = start, end = start))
        repeat(points) {
            trip = trip.copy(end = start + it * 1_000L)
            database.save(trip, point(trip.end), emptyList())
        }
        return trip
    }

    @Test
    fun `gives back exactly what was stored`() {
        val trip = database.begin(Trip(start = 1_000, end = 1_000)).copy(end = 2_000, distance = 1.25, topSpeed = 50.5, fuelNow = 20.5)
        val alert = TripAlert(InsightKind.ICE, 1_000, 1_000, -1.0, 20, true)
        database.save(trip, point(1_000), listOf(alert))
        database.save(trip, point(2_000).copy(gear = null, fuel = null, position = null), listOf(alert.copy(to = 2_000)))
        val back = database.record(database.newest()!!)
        assertEquals(trip, back.trip)
        assertEquals(listOf(point(1_000), point(2_000).copy(gear = null, fuel = null, position = null)), back.points)
        assertEquals("the same alert, only longer", listOf(alert.copy(to = 2_000)), back.alerts)
    }

    @Test
    fun `has every second after the app was killed`() {
        val trip = fill(0, 100)
        // Not closed: a second connection sees what is in the files.
        TripDatabase(context).use { assertEquals(100, it.record(it.newest()!!).points.size) }
        assertEquals(trip, database.newest())
    }

    @Test
    fun `deletes with everything that belongs to it`() {
        val old = fill(0, 10)
        val new = fill(1_000_000, 10)
        database.delete(old.id)
        assertEquals(listOf(new), database.trips())
        assertTrue(database.record(old).points.isEmpty())
        database.save(old, point(50_000), emptyList())
        assertTrue("a deleted trip doesn't come back", database.record(old).points.isEmpty())
        database.deleteAll()
        assertNull(database.newest())
    }

    @Test
    fun `removes the oldest trips at the limit`() {
        database.close()
        database = TripDatabase(context, limit = 200_000)
        repeat(12) { fill(it * 10_000_000L, 600) }
        val kept = database.trips()
        assertTrue("${kept.size} trips, ${database.used()} bytes", kept.size in 2..8 && database.used() < 300_000)
        assertEquals("the newest stay", List(kept.size) { (11 - it) * 10_000_000L }, kept.map { it.start })
    }

    @Test
    fun `two hours stay small`() {
        val before = database.used()
        fill(0, 7_200)
        val used = database.used() - before
        assertTrue("$used bytes", used < 1_000_000)
    }
}
