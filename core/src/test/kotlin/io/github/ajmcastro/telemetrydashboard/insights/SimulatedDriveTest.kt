package io.github.ajmcastro.telemetrydashboard.insights

import io.github.ajmcastro.telemetrydashboard.domain.insights.DriverInsightsEngine
import io.github.ajmcastro.telemetrydashboard.domain.insights.InsightKind
import io.github.ajmcastro.telemetrydashboard.domain.insights.Insights
import io.github.ajmcastro.telemetrydashboard.domain.model.TelemetrySnapshot
import io.github.ajmcastro.telemetrydashboard.domain.repository.TelemetryRepository
import io.github.ajmcastro.telemetrydashboard.domain.weather.TextStore
import io.github.ajmcastro.telemetrydashboard.domain.weather.WeatherReport
import io.github.ajmcastro.telemetrydashboard.domain.weather.WeatherRepository
import io.github.ajmcastro.telemetrydashboard.simulator.MockTelemetrySource
import io.github.ajmcastro.telemetrydashboard.simulator.Scenario
import io.github.ajmcastro.telemetrydashboard.simulator.SimulatedWeather
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Car, weather, road and rules together, as in the app. */
@OptIn(ExperimentalCoroutinesApi::class)
class SimulatedDriveTest {
    private fun play(scenario: Scenario, seconds: Int): List<Insights> {
        val seen = mutableListOf<Insights>()
        runTest {
            val clock = { currentTime }
            var car = TelemetrySnapshot()
            var weather = WeatherReport()
            val sky = SimulatedWeather(scenario, clock)
            val nothing = object : TextStore {
                override fun load(): String? = error("demo must not read")
                override fun save(text: String) = error("demo must not write")
            }
            backgroundScope.launch { TelemetryRepository(listOf(MockTelemetrySource(scenario, clock)), clock).snapshots().collect { car = it } }
            backgroundScope.launch {
                WeatherRepository(sky, sky.whereabouts(), flowOf(emptyMap()), nothing, clock, demo = true).reports().collect { weather = it }
            }
            val engine = DriverInsightsEngine()
            repeat(seconds) {
                advanceTimeBy(1_000)
                seen += engine.update(currentTime, currentTime, car, weather)
            }
        }
        return seen
    }

    private fun List<Insights>.kinds() = flatMap { it.active }.map { it.kind }.toSet()

    @Test
    fun `an hour of normal driving raises nothing`() {
        val drive = play(Scenario.NORMAL, 3_600)
        assertEquals(emptySet<InsightKind>(), drive.kinds())
        assertTrue("and everything was checked", drive.drop(5).all { it.unchecked.isEmpty() })
    }

    @Test
    fun `frost warns of ice`() = assertEquals(setOf(InsightKind.ICE), play(Scenario.FREEZING, 300).kinds())

    @Test
    fun `low fuel`() = assertEquals(setOf(InsightKind.LOW_FUEL), play(Scenario.LOW_FUEL, 300).kinds())

    @Test
    fun `dropped data`() = assertEquals(setOf(InsightKind.DATA_LOST), play(Scenario.DROPPED, 120).kinds())

    @Test
    fun `the storm is announced before it is here, and comes closer`() {
        val drive = play(Scenario.STORM, 1_800)
        assertEquals(setOf(InsightKind.HEAVY_RAIN, InsightKind.GUSTS), drive.kinds())
        val minutes = drive.mapNotNull { now -> now.active.find { it.kind == InsightKind.HEAVY_RAIN }?.minutes }
        assertTrue("$minutes", minutes.first() >= 20)
        assertEquals(0, minutes.last())
        assertTrue(drive.last().active.first { it.kind == InsightKind.GUSTS }.crosswind)
    }
}
