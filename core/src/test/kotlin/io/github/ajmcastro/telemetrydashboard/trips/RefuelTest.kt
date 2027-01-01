package io.github.ajmcastro.telemetrydashboard.trips

import io.github.ajmcastro.telemetrydashboard.domain.model.Quality
import io.github.ajmcastro.telemetrydashboard.domain.model.Reading
import io.github.ajmcastro.telemetrydashboard.domain.model.Signal
import io.github.ajmcastro.telemetrydashboard.domain.model.TelemetrySnapshot
import io.github.ajmcastro.telemetrydashboard.domain.trips.FuelUse
import io.github.ajmcastro.telemetrydashboard.domain.trips.Refuel
import io.github.ajmcastro.telemetrydashboard.domain.trips.RefuelStore
import io.github.ajmcastro.telemetrydashboard.domain.trips.RefuelWatch
import io.github.ajmcastro.telemetrydashboard.domain.trips.Trip
import io.github.ajmcastro.telemetrydashboard.domain.trips.scale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RefuelTest {
    private val kept = mutableListOf<Refuel>()
    private val store = object : RefuelStore {
        override var steady: Double? = null
        override fun newestRefuel() = kept.lastOrNull()
        override fun add(refuel: Refuel) = refuel.copy(id = kept.size + 1L).also { kept += it }
        override fun raise(id: Long, after: Double) = kept.replaceAll { if (it.id == id) it.copy(after = after) else it }
    }
    private var now = 1_800_000_000_000L
    private val last = Trip(start = now - 3_600_000, end = now - 600_000, fuelFrom = 30.0, fuelNow = 25.8)
    private var watch = RefuelWatch(store, last)

    private fun level(fuel: Double?, seconds: Int, demo: Boolean = false) = repeat(seconds) {
        now += 1_000
        watch.record(now, TelemetrySnapshot(readings = fuel?.let { mapOf(Signal.FUEL to Reading(it, 0, Quality.LIVE)) }.orEmpty(), demo = demo))
    }

    @Test
    fun `notices a full tank after the engine was off, before the car moves`() {
        level(null, 5)
        level(56.0, 12)
        assertEquals(listOf(25.8 to 56.0), kept.map { it.before to it.after })
        level(56.0, 2_000)
        level(50.0, 2_000)
        assertEquals("only once", 1, kept.size)
    }

    @Test
    fun `waits for a gauge that climbs, and keeps what the driver entered meanwhile`() {
        for (i in 1..100) level(25.8 + i * 0.3, 1)
        kept[0] = kept[0].copy(litres = 26.0)
        level(56.0, 5)
        assertEquals(25.8, kept.single().before, 0.0)
        assertEquals(56.0 to 26.0, kept.single().let { it.after to it.litres })
    }

    @Test
    fun `isn't fooled by wrong values, slopes, a sip or a demo`() {
        level(0.0, 3)
        level(25.8, 60)
        level(56.0, 5)
        level(25.8, 60)
        level(23.5, 60)
        level(27.5, 600)
        level(56.0, 60, demo = true)
        assertTrue(kept.isEmpty())
    }

    @Test
    fun `a level that climbs after a stop is no refuelling, and the next one is measured from its end`() {
        // As on 1 January 2027: 36.4 L on arrival, 39.8 L three minutes later. Here it climbs on, by more than a refuelling.
        watch = RefuelWatch(store, last.copy(fuelNow = 36.4))
        level(36.4, 60)
        for (i in 1..360) level(36.4 + i * 0.026, 1)
        assertTrue(kept.isEmpty())
        level(45.8, 40)
        watch = RefuelWatch(store, last.copy(end = now, fuelNow = 36.4))
        level(56.0, 20)
        assertEquals("also when the app was ended meanwhile", 45.8, kept.single().before, 0.3)
    }

    @Test
    fun `measures from the lowest level, also without an earlier trip`() {
        watch = RefuelWatch(store, null)
        level(0.0, 3)
        level(20.0, 60)
        for (i in 1..50) level(20.0 - i * 0.2, 10)
        level(10.0, 40)
        level(40.0, 20)
        assertEquals(10.0, kept.single().before, 0.21)
    }

    @Test
    fun `goes on after the app was ended`() {
        level(56.0, 20)
        watch = RefuelWatch(store, last)
        level(56.0, 100)
        level(52.0, 100)
        level(12.0, 60)
        assertEquals(1, kept.size)
        watch = RefuelWatch(store, last.copy(end = now, fuelNow = 12.0))
        level(50.0, 20)
        assertEquals(listOf(25.8, 12.0), kept.map { it.before })
    }

    @Test
    fun `the pump corrects the level`() {
        fun refuel(rise: Double, litres: Double?, time: Long = 0) = Refuel(0, time, 10.0, 10.0 + rise, litres)
        assertEquals(1.0, emptyList<Refuel>().scale(), 0.0)
        assertEquals("not entered yet", 1.0, listOf(refuel(40.0, null)).scale(), 0.0)
        assertEquals("too little to tell", 1.0, listOf(refuel(8.0, 5.0)).scale(), 0.0)
        // The tank of 29 December 2026, if the car's trip computer is right.
        val scale = listOf(refuel(30.2, 25.0)).scale()
        val trip = Trip(start = 0, end = 1, distance = 390.0, fuelFrom = 56.0, fuelNow = 25.8)
        assertEquals(6.4, trip.consumption(scale)!!, 0.05)
        assertEquals(6.4, FuelUse.of(listOf(trip), scale).per100!!, 0.05)
        assertEquals(25.0, trip.fuelUsed(scale)!!, 0.01)
        assertEquals("larger ones count more", 45.0 / 50.0, listOf(refuel(40.0, 35.0), refuel(10.0, 10.0)).scale(), 0.001)
        val old = List(5) { refuel(30.0, 27.0, 10L + it) } + refuel(30.0, 40.0, 1)
        assertEquals("the newest five", 0.9, old.scale(), 0.001)
        assertTrue(25.0 in refuel(30.2, null).possible)
    }
}
