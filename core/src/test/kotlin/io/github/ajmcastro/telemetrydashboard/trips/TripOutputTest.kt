package io.github.ajmcastro.telemetrydashboard.trips

import io.github.ajmcastro.telemetrydashboard.domain.insights.InsightKind
import io.github.ajmcastro.telemetrydashboard.domain.trips.Trip
import io.github.ajmcastro.telemetrydashboard.domain.trips.TripAlert
import io.github.ajmcastro.telemetrydashboard.domain.trips.TripPoint
import io.github.ajmcastro.telemetrydashboard.domain.trips.TripRecord
import io.github.ajmcastro.telemetrydashboard.domain.trips.toCsv
import io.github.ajmcastro.telemetrydashboard.domain.trips.trend
import io.github.ajmcastro.telemetrydashboard.domain.weather.Position
import io.github.ajmcastro.telemetrydashboard.domain.weather.sunAltitude
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.util.Locale

class TripOutputTest {
    private val start = Instant.parse("2026-12-25T10:00:00Z").toEpochMilli()

    /** Five kilometres to the east, one point every 100 m. */
    private val points = List(51) { i ->
        TripPoint(start + i * 1_000, 50.0, i / 10.0, 4, 20.5, -1.25, Position(40.0, -20.0).moved(90.0, i / 10.0))
    }
    private val record = TripRecord(Trip(1, start, points.last().time), points, listOf(TripAlert(InsightKind.ICE, start, start + 1_000)))

    @Test
    fun `leaves out the ends of the route`() {
        val rows = record.toCsv().lines().drop(1).filter { it.isNotEmpty() }.map { it.split(",") }
        assertEquals(51, rows.size)
        assertTrue(rows.take(10).all { it[6].isEmpty() && it[7].isEmpty() })
        assertTrue(rows.takeLast(10).all { it[6].isEmpty() && it[7].isEmpty() })
        assertEquals(40.0, rows[25][6].toDouble(), 0.001)
        assertEquals(-19.971, rows[25][7].toDouble(), 0.001)
        assertTrue(record.toCsv(hideEnds = false).lines()[1].contains("40.00000"))
    }

    @Test
    fun `writes numbers the same way in every language`() {
        val before = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("pt-PT"))
            assertEquals("2026-12-25T10:00:01Z,50.0,0.100,4,20.50,-1.3,,,ICE", record.toCsv().lines()[2])
        } finally {
            Locale.setDefault(before)
        }
    }

    @Test
    fun `a chart has a hole where the car was silent, but not at a stop`() {
        fun at(second: Int, speed: Double) = TripPoint(start + second * 1_000, speed, 0.0)
        val stop = listOf(at(0, 40.0), at(1, 0.0), at(60, 30.0)).trend { it.speed }
        assertEquals(listOf(listOf(0L to 40.0, 1L to 0.0, 59L to 0.0, 60L to 30.0)), stop.map { line -> line.map { (it.first - start) / 1_000 to it.second } })
        assertEquals(2, listOf(at(0, 40.0), at(60, 30.0)).trend { it.speed }.size)
    }

    @Test
    fun `a chart of hours stays small and keeps the peak`() {
        val long = List(20_000) { TripPoint(start + it * 1_000L, if (it == 7_777) 131.0 else 80.0, 0.0) }
        val line = long.trend { it.speed }.single()
        assertTrue(line.size <= 602)
        assertEquals(131.0, line.maxOf { it.second }, 0.0)
    }

    @Test
    fun `knows where the sun is`() {
        val greenwich = Position(51.48, 0.0)
        fun at(time: String) = sunAltitude(greenwich, Instant.parse(time).toEpochMilli())
        assertEquals(62.0, at("2026-06-21T12:00:00Z"), 1.0)
        assertEquals(15.1, at("2026-12-21T12:00:00Z"), 1.0)
        assertEquals("sunrise at the equinox", 0.0, at("2026-03-20T06:08:00Z"), 1.0)
        assertTrue(at("2026-12-21T00:00:00Z") < -50)
    }
}
