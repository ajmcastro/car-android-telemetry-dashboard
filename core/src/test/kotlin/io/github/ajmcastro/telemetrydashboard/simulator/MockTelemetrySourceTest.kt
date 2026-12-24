package io.github.ajmcastro.telemetrydashboard.simulator

import io.github.ajmcastro.telemetrydashboard.domain.model.Quality
import io.github.ajmcastro.telemetrydashboard.domain.model.Signal
import io.github.ajmcastro.telemetrydashboard.domain.model.TelemetrySnapshot
import io.github.ajmcastro.telemetrydashboard.domain.repository.TelemetryRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MockTelemetrySourceTest {
    /** One snapshot per second of a simulated drive. */
    private fun play(scenario: Scenario, seconds: Int): List<TelemetrySnapshot> {
        val seen = mutableListOf<TelemetrySnapshot>()
        runTest {
            var last = TelemetrySnapshot()
            val source = MockTelemetrySource(scenario) { currentTime }
            backgroundScope.launch { TelemetryRepository(listOf(source)) { currentTime }.snapshots().collect { last = it } }
            repeat(seconds) {
                advanceTimeBy(1_000)
                seen += last
            }
        }
        return seen
    }

    @Test
    fun `a normal drive is believable`() {
        val drive = play(Scenario.NORMAL, 3_600)
        assertTrue(drive.all { it.demo })
        assertTrue(drive.all { snapshot -> snapshot.readings.values.none { it.quality == Quality.STALE } })
        val speeds = drive.map { it.current(Signal.SPEED)!! }
        assertEquals(0.0, speeds.min(), 0.5)
        assertEquals(121.0, speeds.max(), 1.0)
        assertTrue("no jolts", speeds.zipWithNext().all { (a, b) -> kotlin.math.abs(a - b) < 12 })
        assertEquals(setOf(0, 1, 2, 3, 4, 5, 6), drive.map { it.current(Signal.GEAR)!!.toInt() }.toSet())
        val end = drive.last()
        assertEquals("the computed consumption finds the simulated one", 7.5, end.current(Signal.CONSUMPTION)!!, 0.05)
        assertTrue(end.current(Signal.FUEL_PERCENT)!! > 10)
    }

    @Test
    fun `it freezes`() {
        val outside = play(Scenario.FREEZING, 130).map { it.current(Signal.OUTSIDE_TEMPERATURE)!! }
        assertTrue(outside.first() > 3)
        assertEquals(-1.0, outside.last(), 0.0)
    }

    @Test
    fun `fuel is low`() = assertTrue(play(Scenario.LOW_FUEL, 5).last().current(Signal.FUEL_PERCENT)!! < 10)

    @Test
    fun `data drops out and comes back`() {
        val drive = play(Scenario.DROPPED, 95)
        assertEquals(null, drive[70].current(Signal.SPEED))
        assertEquals(null, drive[80].current(Signal.RANGE))
        assertTrue(drive[94].current(Signal.SPEED) != null)
    }
}
