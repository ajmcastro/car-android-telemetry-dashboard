package io.github.ajmcastro.telemetrydashboard.domain

import io.github.ajmcastro.telemetrydashboard.domain.model.Selector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CarValueTest {
    private fun CarValue.of(raw: Any, capacity: Double? = null) = convert(raw, capacity)

    @Test
    fun `fuel in litres, as the CX-5 reports it`() {
        assertEquals(56.0, CarValue.FUEL_CAPACITY.of(56f)!!, 1e-6)
        assertEquals(17.36, CarValue.FUEL.of(17.36f, 56.0)!!, 1e-4)
    }

    @Test
    fun `fuel in millilitres, as Android defines it`() {
        assertEquals(56.0, CarValue.FUEL_CAPACITY.of(56_000f)!!, 1e-6)
        assertEquals(17.36, CarValue.FUEL.of(17_360f, 56_000.0)!!, 1e-4)
        assertEquals("nearly empty is still millilitres", 0.9, CarValue.FUEL.of(900f, 56_000.0)!!, 1e-6)
    }

    @Test
    fun `no fuel volume without a tank size`() {
        assertNull(CarValue.FUEL.of(17.36f))
        assertNull(CarValue.FUEL.of(17.36f, 0.0))
    }

    @Test
    fun `speed in kilometres per hour, also in reverse`() {
        assertEquals(36.0, CarValue.SPEED.of(10f)!!, 1e-6)
        assertEquals(7.2, CarValue.SPEED.of(-2f)!!, 1e-6)
    }

    @Test
    fun `range in kilometres`() = assertEquals(179.5, CarValue.RANGE.of(179_500f)!!, 1e-6)

    @Test
    fun `gears`() {
        assertEquals(listOf(0.0, -1.0, 0.0, null, 1.0, 2.0, 6.0), listOf(1, 2, 4, 8, 0x10, 0x20, 0x200).map { CarValue.GEAR.of(it) })
        assertNull(CarValue.GEAR.of(0))
        assertNull(CarValue.GEAR.of(3))
    }

    @Test
    fun `selector`() {
        val expected = listOf(Selector.NEUTRAL, Selector.REVERSE, Selector.PARK, Selector.DRIVE, Selector.DRIVE, null)
        assertEquals(expected.map { it?.ordinal?.toDouble() }, listOf(1, 2, 4, 8, 0x20, 0).map { CarValue.SELECTOR.of(it) })
    }

    @Test
    fun `ignition and night`() {
        assertEquals(listOf(null, 0.0, 0.0, 0.0, 1.0, 1.0, null), (0..6).map { CarValue.IGNITION.of(it) })
        assertEquals(listOf(1.0, 0.0), listOf(true, false).map { CarValue.NIGHT.of(it) })
    }

    @Test
    fun `an unexpected type means nothing`() {
        for (value in CarValue.entries) assertNull(value.name, value.of("text", 56.0))
    }
}
