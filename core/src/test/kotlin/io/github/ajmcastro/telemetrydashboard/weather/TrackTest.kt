package io.github.ajmcastro.telemetrydashboard.weather

import io.github.ajmcastro.telemetrydashboard.domain.weather.Fix
import io.github.ajmcastro.telemetrydashboard.domain.weather.Position
import io.github.ajmcastro.telemetrydashboard.domain.weather.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos

class TrackTest {
    private val start = Position(40.0, -20.0)
    private val track = Track()

    /** Every five seconds a position. @return the time of the last. */
    private fun drive(bearing: Double, kmh: Double, seconds: Int, from: Position = start, at: Long = 0, accuracy: Double = 10.0): Pair<Position, Long> {
        var last = from
        for (s in 0..seconds step 5) {
            last = from.moved(bearing, kmh * s / 3600)
            track.add(Fix(last, at + s * 1000L, accuracy))
        }
        return last to at + seconds * 1000L
    }

    @Test
    fun `distance and bearing`() {
        val berlin = Position(52.52, 13.40)
        val bergen = Position(60.39, 5.32)
        assertEquals(1006.0, berlin.distanceTo(bergen), 10.0)
        for (bearing in listOf(0.0, 90.0, 200.0, 359.0)) {
            val there = berlin.moved(bearing, 50.0)
            assertEquals(50.0, berlin.distanceTo(there), 1e-6)
            assertEquals(1.0, cos((bearing - berlin.bearingTo(there)) * PI / 180), 1e-9)
        }
        assertEquals("over the date line", -179.5, Position(0.0, 179.5).moved(90.0, 111.19).longitude, 0.01)
    }

    @Test
    fun `finds course and speed`() {
        val (_, now) = drive(135.0, 90.0, 300)
        val course = track.course(now)!!
        assertEquals(135.0, course.heading, 1.0)
        assertEquals(90.0, course.speed, 2.0)
    }

    @Test
    fun `follows a turn within four minutes`() {
        val (corner, at) = drive(0.0, 100.0, 300)
        val (_, now) = drive(90.0, 100.0, 245, corner, at + 1)
        assertEquals(90.0, track.course(now)!!.heading, 3.0)
    }

    @Test
    fun `an approximate position every ten minutes is enough`() {
        val rough = Track()
        // 90 km/h to the east, each position up to two kilometres off.
        listOf(0.0 to 1.5, 15.0 to -1.5, 30.0 to 1.0).forEachIndexed { i, (km, off) ->
            rough.add(Fix(start.moved(90.0, km).moved(0.0, off), i * 600_000L, 2_000.0))
        }
        val now = 1_200_000L + 480_000
        assertEquals(90.0, rough.course(now)!!.heading, 12.0)
        assertEquals("eight minutes later", 0.0, start.moved(90.0, 42.0).distanceTo(rough.position(now)!!), 4.0)
        assertNull(rough.course(now + 480_000))
    }

    @Test
    fun `no course while standing, for an old position or a vague one`() {
        assertNull(track.course(0))
        val (end, at) = drive(0.0, 50.0, 300)
        assertNull(track.course(at + 200_000))
        drive(0.0, 0.0, 300, end, at + 5_000)
        assertNull(track.course(at + 305_000))
        val vague = Track()
        vague.add(Fix(start, 0, 2_000.0))
        vague.add(Fix(start.moved(0.0, 4.0), 120_000, 2_000.0))
        assertNull(vague.course(120_000))
    }
}
