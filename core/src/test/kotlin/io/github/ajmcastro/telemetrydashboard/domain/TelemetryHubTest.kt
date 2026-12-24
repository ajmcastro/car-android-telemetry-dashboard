package io.github.ajmcastro.telemetrydashboard.domain

import io.github.ajmcastro.telemetrydashboard.domain.model.Quality
import io.github.ajmcastro.telemetrydashboard.domain.model.Sample
import io.github.ajmcastro.telemetrydashboard.domain.model.Signal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TelemetryHubTest {
    private val hub = TelemetryHub()

    private fun value(signal: Signal, now: Long) = hub.readings(now)[signal]?.value

    /** Constant speed, reported every second, with the fuel level once at the end. */
    private fun drive(from: Long, km: Int, fuelAfter: Double): Long {
        val seconds = km * 36L // At 100 km/h.
        for (s in 0..seconds) hub.add(Sample(Signal.SPEED, 100.0, from + s * 1000))
        val end = from + seconds * 1000
        hub.add(Sample(Signal.FUEL, fuelAfter, end))
        return end
    }

    @Test
    fun `values get old, and a confirmation keeps them live`() {
        hub.add(Sample(Signal.SPEED, 50.0, 0))
        assertEquals(Quality.LIVE, hub.readings(3_000)[Signal.SPEED]!!.quality)
        assertEquals(Quality.STALE, hub.readings(3_001)[Signal.SPEED]!!.quality)
        hub.add(Sample(Signal.SPEED, 50.0, 5_000, confirmed = true))
        assertEquals(Quality.LIVE, hub.readings(6_000)[Signal.SPEED]!!.quality)
        assertEquals(1_000, hub.readings(6_000)[Signal.SPEED]!!.ageMillis)
    }

    @Test
    fun `impossible and late values are ignored`() {
        hub.add(Sample(Signal.SPEED, 50.0, 1_000))
        for (bad in listOf(Double.NaN, -1.0, 900.0)) hub.add(Sample(Signal.SPEED, bad, 1_100))
        hub.add(Sample(Signal.SPEED, 20.0, 500))
        assertEquals(50.0, value(Signal.SPEED, 1_200)!!, 0.0)
    }

    @Test
    fun `the better source wins until it falls silent`() {
        hub.add(Sample(Signal.SPEED, 50.0, 0), source = 0)
        hub.add(Sample(Signal.SPEED, 48.0, 2_000), source = 1)
        assertEquals(50.0, value(Signal.SPEED, 3_000)!!, 0.0)
        assertEquals(48.0, value(Signal.SPEED, 4_000)!!, 0.0)
        assertEquals("all old: the youngest", 48.0, value(Signal.SPEED, 60_000)!!, 0.0)
    }

    @Test
    fun `distance follows speed, and gaps add nothing`() {
        for (s in 0..36L) hub.add(Sample(Signal.SPEED, 100.0, s * 1000))
        assertEquals(1.0, value(Signal.DISTANCE, 36_000)!!, 1e-9)
        assertEquals(Quality.ESTIMATED, hub.readings(36_000)[Signal.DISTANCE]!!.quality)
        hub.add(Sample(Signal.SPEED, 100.0, 600_000))
        assertEquals(1.0, value(Signal.DISTANCE, 600_000)!!, 1e-9)
    }

    @Test
    fun `two sources don't count the way twice`() {
        for (s in 0..36L) {
            hub.add(Sample(Signal.SPEED, 100.0, s * 1000), source = 0)
            hub.add(Sample(Signal.SPEED, 100.0, s * 1000 + 500), source = 1)
        }
        assertEquals(1.0, value(Signal.DISTANCE, 36_500)!!, 1e-9)
    }

    @Test
    fun `fuel as a share of the tank`() {
        hub.add(Sample(Signal.FUEL, 14.0, 0))
        assertNull(value(Signal.FUEL_PERCENT, 0))
        hub.add(Sample(Signal.FUEL_CAPACITY, 56.0, 0))
        assertEquals(25.0, value(Signal.FUEL_PERCENT, 0)!!, 1e-9)
    }

    @Test
    fun `consumption only after enough distance and fuel`() {
        hub.add(Sample(Signal.FUEL, 40.0, 0))
        var at = drive(0, 10, 38.8)
        assertNull("too short", value(Signal.CONSUMPTION, at))
        at = drive(at, 10, 39.5)
        assertNull("too little fuel", value(Signal.CONSUMPTION, at))
        at = drive(at, 20, 37.0)
        assertEquals(7.5, value(Signal.CONSUMPTION, at)!!, 1e-6)
    }

    @Test
    fun `refuelling starts consumption again`() {
        hub.add(Sample(Signal.FUEL, 40.0, 0))
        var at = drive(0, 40, 37.0)
        hub.add(Sample(Signal.FUEL, 55.0, at))
        assertNull(value(Signal.CONSUMPTION, at))
        at = drive(at, 50, 51.0)
        assertEquals(8.0, value(Signal.CONSUMPTION, at)!!, 1e-6)
    }

    @Test
    fun `drive summary counts only what the car reports by itself while moving`() {
        assertNull(hub.driveSummary())
        hub.add(Sample(Signal.SPEED, 0.0, 0))
        hub.add(Sample(Signal.GEAR, 0.0, 0))
        for (ms in 1_000L..11_000L step 500) hub.add(Sample(Signal.SPEED, 60.0, ms))
        for (ms in 1_250L..11_000L step 500) hub.add(Sample(Signal.SPEED, 60.0, ms, confirmed = true))
        hub.add(Sample(Signal.GEAR, 4.0, 11_000))
        hub.add(Sample(Signal.SPEED, 70.0, 13_000))
        val drive = hub.driveSummary()!!
        assertEquals(12, drive.movingSeconds)
        assertEquals(21 / 12.0, drive.speedUpdatesPerSecond, 1e-9)
        assertEquals(2_000, drive.longestSpeedGapMillis)
        assertEquals(70.0, drive.topSpeed, 0.0)
        assertEquals(setOf(4), drive.gears)
    }
}
