package io.github.ajmcastro.telemetrydashboard.insights

import io.github.ajmcastro.telemetrydashboard.domain.insights.DriverInsightsEngine
import io.github.ajmcastro.telemetrydashboard.domain.insights.Insight
import io.github.ajmcastro.telemetrydashboard.domain.insights.InsightKind
import io.github.ajmcastro.telemetrydashboard.domain.insights.Insights
import io.github.ajmcastro.telemetrydashboard.domain.model.Quality
import io.github.ajmcastro.telemetrydashboard.domain.model.Reading
import io.github.ajmcastro.telemetrydashboard.domain.model.Signal
import io.github.ajmcastro.telemetrydashboard.domain.model.TelemetrySnapshot
import io.github.ajmcastro.telemetrydashboard.domain.weather.Ahead
import io.github.ajmcastro.telemetrydashboard.domain.weather.Forecast
import io.github.ajmcastro.telemetrydashboard.domain.weather.Position
import io.github.ajmcastro.telemetrydashboard.domain.weather.Sky
import io.github.ajmcastro.telemetrydashboard.domain.weather.Slot
import io.github.ajmcastro.telemetrydashboard.domain.weather.WeatherReport
import io.github.ajmcastro.telemetrydashboard.domain.weather.WeatherState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DriverInsightsEngineTest {
    private val engine = DriverInsightsEngine()
    private var now = 0L

    private val fine = Slot(
        0, 1_000 * 3_600_000L, Sky.CLOUDY, temperature = 15.0, dewPoint = 5.0, humidity = 50.0, precipitation = 0.0, snow = 0.0,
        gusts = 20.0, windFrom = 0.0, visibility = 20_000.0,
    )

    private fun car(outside: Double? = 15.0, fuel: Double? = 50.0, quality: Quality = Quality.LIVE) = TelemetrySnapshot(
        readings = listOfNotNull(
            outside?.let { Signal.OUTSIDE_TEMPERATURE to it }, fuel?.let { Signal.FUEL_PERCENT to it }, Signal.IGNITION to 1.0,
        ).associate { (signal, value) -> signal to Reading(value, 0, quality) },
    )

    private fun weather(here: Slot = fine, ahead: Slot? = null, heading: Double? = 0.0, age: Long = 0) = WeatherReport(
        WeatherState.READY, here.forecast(), listOfNotNull(ahead?.let { Ahead(20, it.forecast()) }), fetchedAt = now - age, heading = heading,
    )

    private fun Slot.forecast() = Forecast(Position(0.0, 0.0), emptyList(), listOf(this))

    /** The same situation for some seconds. */
    private fun last(seconds: Int, car: TelemetrySnapshot = car(), sky: () -> WeatherReport = { weather() }): Insights {
        var result = Insights()
        repeat(seconds) {
            now += 1_000
            result = engine.update(now, now, car, sky())
        }
        return result
    }

    private fun Insights.kinds() = active.map { it.kind }

    @Test
    fun `all is well`() = assertEquals(Insights(emptyList(), emptySet()), last(600))

    @Test
    fun `nothing known is not the same as all is well`() {
        val result = last(600, TelemetrySnapshot()) { WeatherReport() }
        assertEquals(Insights(emptyList(), InsightKind.entries.toSet()), result)
    }

    // Ice

    private val drizzle = fine.copy(precipitation = 0.4)

    @Test
    fun `ice needs cold and wet for half a minute`() {
        assertEquals(emptyList<InsightKind>(), last(30, car(outside = 2.0)) { weather(drizzle) }.kinds())
        assertEquals(listOf(Insight(InsightKind.ICE, 2.0)), last(1, car(outside = 2.0)) { weather(drizzle) }.active)
    }

    @Test
    fun `ice also from damp air and from snow`() {
        val damp = fine.copy(temperature = 1.0, dewPoint = 0.5, humidity = 95.0)
        assertEquals(listOf(InsightKind.ICE), last(40, car(outside = 1.0)) { weather(damp) }.kinds())
        assertTrue(InsightKind.ICE in DriverInsightsEngineTest().run { last(40, car(outside = 1.0)) { weather(fine.copy(snow = 0.1)) }.kinds() })
    }

    @Test
    fun `no ice when dry or mild`() {
        assertEquals(emptyList<InsightKind>(), last(120, car(outside = -5.0)).kinds())
        assertEquals(emptyList<InsightKind>(), last(120, car(outside = 3.5)) { weather(drizzle) }.kinds())
    }

    @Test
    fun `no ice from an old temperature or an old forecast`() {
        val old = car(outside = 1.0, quality = Quality.STALE)
        assertFalse(InsightKind.ICE in last(120, old) { weather(drizzle) }.kinds())
        val result = last(120, car(outside = 1.0)) { weather(drizzle, age = 2 * 3_600_000) }
        assertFalse(InsightKind.ICE in result.kinds())
        assertTrue(InsightKind.ICE in result.unchecked)
    }

    @Test
    fun `the forecast stands in for a car without a thermometer`() =
        assertEquals(listOf(InsightKind.ICE), last(40, car(outside = null)) { weather(drizzle.copy(temperature = 0.0)) }.kinds())

    @Test
    fun `freezing rain counts at any temperature, also ahead`() {
        val result = last(40) { weather(ahead = fine.copy(sky = Sky.FREEZING_RAIN, temperature = 4.5)) }
        assertEquals(listOf(Insight(InsightKind.ICE, 4.5, minutes = 20)), result.active)
    }

    @Test
    fun `ice stays between the thresholds and ends above`() {
        last(40, car(outside = 3.0)) { weather(drizzle) }
        assertEquals(listOf(Insight(InsightKind.ICE, 3.75)), last(10, car(outside = 3.75)) { weather(drizzle) }.active)
        assertEquals(emptyList<InsightKind>(), last(1, car(outside = 4.25)) { weather(drizzle) }.kinds())
    }

    // Rain and snow

    @Test
    fun `heavy rain ahead`() {
        assertEquals(listOf(Insight(InsightKind.HEAVY_RAIN, 8.0, 20)), last(1) { weather(ahead = fine.copy(precipitation = 8.0)) }.active)
        assertEquals(listOf(Insight(InsightKind.HEAVY_RAIN, 9.0, 0)), last(1) { weather(fine.copy(precipitation = 9.0)) }.active)
    }

    @Test
    fun `the weather at sea concerns no road`() {
        val bad = fine.copy(precipitation = 20.0, gusts = 90.0, visibility = 100.0, sky = Sky.FREEZING_RAIN)
        val result = last(60) { weather().copy(ahead = listOf(Ahead(20, bad.forecast().copy(water = true)))) }
        assertEquals(Insights(emptyList(), emptySet()), result)
    }

    @Test
    fun `ordinary rain is no alert`() = assertEquals(emptyList<InsightKind>(), last(60) { weather(fine.copy(precipitation = 7.0)) }.kinds())

    @Test
    fun `no weather alert from an old forecast`() {
        val bad = fine.copy(precipitation = 20.0, snow = 5.0, gusts = 100.0, visibility = 50.0)
        val result = last(60) { weather(bad, age = 61 * 60_000) }
        assertEquals(emptyList<InsightKind>(), result.kinds())
        assertTrue(result.unchecked.containsAll(listOf(InsightKind.HEAVY_RAIN, InsightKind.SNOW, InsightKind.GUSTS, InsightKind.FOG)))
    }

    @Test
    fun `snow, but not rain at the same time`() {
        val snow = fine.copy(sky = Sky.SNOW, snow = 6.0, precipitation = 8.0)
        assertEquals(listOf(InsightKind.SNOW), last(1) { weather(ahead = snow) }.kinds())
        assertEquals(emptyList<InsightKind>(), DriverInsightsEngineTest().run { last(1) { weather(fine.copy(snow = 0.3)) }.kinds() })
    }

    // Gusts

    @Test
    fun `gusts, and whether they come from the side`() {
        val storm = fine.copy(gusts = 70.0, windFrom = 270.0)
        assertEquals(listOf(Insight(InsightKind.GUSTS, 70.0, crosswind = true)), last(1) { weather(storm, heading = 10.0) }.active)
        assertEquals(listOf(Insight(InsightKind.GUSTS, 70.0)), last(1) { weather(storm, heading = 100.0) }.active)
        assertEquals("direction unknown", listOf(Insight(InsightKind.GUSTS, 70.0)), last(1) { weather(storm, heading = null) }.active)
    }

    @Test
    fun `a breeze is no alert`() = assertEquals(emptyList<InsightKind>(), last(60) { weather(fine.copy(gusts = 59.0)) }.kinds())

    // Fog

    @Test
    fun `fog by visibility, or by the weather code where that is missing`() {
        assertEquals(listOf(Insight(InsightKind.FOG, 400.0)), last(1) { weather(fine.copy(visibility = 400.0)) }.active)
        val coded = fine.copy(visibility = null, sky = Sky.FOG)
        assertEquals(listOf(Insight(InsightKind.FOG, null, 20)), DriverInsightsEngineTest().run { last(1) { weather(ahead = coded) }.active })
    }

    @Test
    fun `no fog when one can see, whatever the code says`() {
        assertEquals(emptyList<InsightKind>(), last(1) { weather(fine.copy(visibility = 3_000.0, sky = Sky.FOG)) }.kinds())
        assertEquals(emptyList<InsightKind>(), last(1) { weather(fine.copy(visibility = null)) }.kinds())
    }

    // Fuel

    @Test
    fun `low fuel after a minute, until refuelled`() {
        assertEquals(emptyList<InsightKind>(), last(60, car(fuel = 9.0)).kinds())
        assertEquals(listOf(Insight(InsightKind.LOW_FUEL, 9.0)), last(1, car(fuel = 9.0)).active)
        assertEquals("a slope", listOf(InsightKind.LOW_FUEL), last(1, car(fuel = 12.0)).kinds())
        assertEquals(emptyList<InsightKind>(), last(1, car(fuel = 80.0)).kinds())
    }

    @Test
    fun `a short dip is not low fuel, and neither is an old or missing value`() {
        last(50, car(fuel = 9.0))
        last(1, car(fuel = 12.0))
        assertEquals(emptyList<InsightKind>(), last(50, car(fuel = 9.0)).kinds())
        assertFalse(InsightKind.LOW_FUEL in last(120, car(fuel = 5.0, quality = Quality.STALE)).kinds())
        assertTrue(InsightKind.LOW_FUEL in last(1, car(fuel = null)).unchecked)
    }

    // Lost data

    @Test
    fun `data lost only when everything is old`() {
        assertEquals(listOf(InsightKind.DATA_LOST), last(1, car(quality = Quality.STALE)).kinds())
        val some = car(quality = Quality.STALE).let { it.copy(readings = it.readings + (Signal.IGNITION to Reading(1.0, 0, Quality.LIVE))) }
        assertEquals(emptyList<InsightKind>(), last(1, some).kinds())
        val asleep = car(quality = Quality.STALE).let { it.copy(readings = it.readings + (Signal.IGNITION to Reading(0.0, 99_999, Quality.STALE))) }
        assertEquals(emptyList<InsightKind>(), last(1, asleep).kinds())
    }

    // The way of every rule

    @Test
    fun `an alert that ended stays quiet for five minutes`() {
        val rain = fine.copy(precipitation = 10.0)
        last(1) { weather(rain) }
        last(1)
        assertEquals(emptyList<InsightKind>(), last(299) { weather(rain) }.kinds())
        assertEquals(listOf(InsightKind.HEAVY_RAIN), last(2) { weather(rain) }.kinds())
    }

    @Test
    fun `a short gap keeps an alert, a long one ends it`() {
        last(61, car(fuel = 9.0))
        assertEquals(listOf(InsightKind.LOW_FUEL), last(60, car(fuel = null)).kinds())
        assertEquals(emptyList<InsightKind>(), last(1, car(fuel = null)).kinds())
    }

    @Test
    fun `the most important comes first`() {
        val storm = drizzle.copy(gusts = 80.0)
        assertEquals(
            listOf(InsightKind.ICE, InsightKind.GUSTS, InsightKind.LOW_FUEL), last(90, car(outside = 0.0, fuel = 5.0)) { weather(storm) }.kinds(),
        )
    }

    @Test
    fun `demo weather never meets a real car`() {
        val result = last(60) { weather(fine.copy(precipitation = 50.0)).copy(demo = true) }
        assertEquals(emptyList<InsightKind>(), result.kinds())
        assertTrue(InsightKind.HEAVY_RAIN in result.unchecked)
    }
}
