package io.github.ajmcastro.telemetrydashboard.weather

import io.github.ajmcastro.telemetrydashboard.domain.weather.Fix
import io.github.ajmcastro.telemetrydashboard.domain.weather.Forecast
import io.github.ajmcastro.telemetrydashboard.domain.weather.Place
import io.github.ajmcastro.telemetrydashboard.domain.weather.Position
import io.github.ajmcastro.telemetrydashboard.domain.weather.TextStore
import io.github.ajmcastro.telemetrydashboard.domain.weather.WeatherReport
import io.github.ajmcastro.telemetrydashboard.domain.weather.WeatherRepository
import io.github.ajmcastro.telemetrydashboard.domain.weather.WeatherService
import io.github.ajmcastro.telemetrydashboard.domain.weather.WeatherState
import io.github.ajmcastro.telemetrydashboard.domain.weather.Whereabouts
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class WeatherRepositoryTest {
    private class Memory(var text: String? = null) : TextStore {
        override fun load() = text
        override fun save(text: String) { this.text = text }
    }

    private val start = Position(40.004, -20.004)
    private val where = MutableStateFlow<Whereabouts>(Whereabouts.Unknown)
    private val places = MutableStateFlow(emptyMap<Place, Position>())
    private val store = Memory()
    private val asked = mutableListOf<List<Position>>()
    private var online = true
    private var takes = 0L
    private var seen = WeatherReport()
    private val service = WeatherService { points ->
        asked += points
        delay(takes)
        if (!online) throw IOException("offline")
        points.map { Forecast(it, emptyList(), emptyList()) }
    }

    private fun TestScope.watch() {
        backgroundScope.launch {
            WeatherRepository(service, where, places, store, { currentTime }).reports().collect { seen = it }
        }
        runCurrent()
    }

    private fun TestScope.at(position: Position) {
        where.value = Whereabouts.At(Fix(position, currentTime))
        runCurrent()
    }

    private fun TestScope.drive(kmh: Double, seconds: Int, bearing: Double = 90.0, from: Position = start): Position {
        var at = from
        for (s in 5..seconds step 5) {
            advanceTimeBy(5_000)
            at = from.moved(bearing, kmh * s / 3600)
            at(at)
        }
        return at
    }

    @Test
    fun `asks once for the rounded position, then rarely`() = runTest {
        watch()
        assertEquals(WeatherState.NO_POSITION, seen.state)
        at(start)
        assertEquals(listOf(listOf(Position(40.0, -20.0))), asked)
        assertEquals(WeatherState.READY, seen.state)
        advanceTimeBy(14 * 60_000)
        assertEquals(1, asked.size)
        advanceTimeBy(2 * 60_000)
        assertEquals(2, asked.size)
    }

    @Test
    fun `positions during a request don't interrupt it`() = runTest {
        takes = 20_000
        watch()
        at(start)
        assertEquals(WeatherState.LOADING, seen.state)
        drive(50.0, 25)
        assertEquals(WeatherState.READY, seen.state)
        assertEquals(1, asked.size)
    }

    @Test
    fun `looks down the road, at a modest pace`() = runTest {
        watch()
        at(start)
        val end = drive(120.0, 3_600)
        assertEquals(listOf(10, 20, 30), seen.ahead.map { it.minutes })
        assertEquals(90.0, seen.heading!!, 2.0)
        for (point in seen.ahead) {
            assertTrue(point.forecast.place.distanceTo(end.moved(seen.heading!!, 2.0 * point.minutes)) <= 10.5)
        }
        assertTrue("${asked.size} requests in an hour on the motorway", asked.size in 8..20)
        assertTrue(asked.all { it.size <= 4 })
    }

    @Test
    fun `nothing ahead while standing`() = runTest {
        watch()
        at(start)
        val end = drive(120.0, 600)
        assertEquals(3, seen.ahead.size)
        drive(0.0, 400, from = end)
        assertEquals(emptyList<Any>(), seen.ahead)
        assertNotNull(seen.here)
    }

    @Test
    fun `offline keeps the old forecast and tries less and less often`() = runTest {
        watch()
        at(start)
        val fetchedAt = seen.fetchedAt
        online = false
        advanceTimeBy(60 * 60_000)
        assertEquals(WeatherState.OFFLINE, seen.state)
        assertNotNull(seen.here)
        assertEquals(fetchedAt, seen.fetchedAt)
        assertTrue("${asked.size}", asked.size in 5..10)
        online = true
        advanceTimeBy(16 * 60_000)
        assertEquals(WeatherState.READY, seen.state)
    }

    @Test
    fun `the forecast survives a restart, but not for ever`() = runTest {
        watch()
        at(start)
        val text = store.text!!
        assertTrue("only rounded positions are stored", "40.0," in text && "40.004" !in text)
        online = false
        fun restarted(later: Long): WeatherReport {
            var report = WeatherReport()
            backgroundScope.launch {
                WeatherRepository(service, where, places, Memory(text), { currentTime + later }).reports().collect { report = it }
            }
            runCurrent()
            return report
        }
        assertEquals(0L, restarted(3_600_000).fetchedAt)
        assertNull(restarted(13 * 3_600_000).fetchedAt)
    }

    @Test
    fun `a damaged store is ignored`() = runTest {
        store.text = "{nonsense"
        watch()
        at(start)
        assertEquals(WeatherState.READY, seen.state)
    }

    @Test
    fun `a forecast for somewhere else isn't shown as here`() = runTest {
        watch()
        at(start)
        online = false
        advanceTimeBy(5_000)
        at(start.moved(0.0, 100.0))
        assertNull(seen.here)
    }

    @Test
    fun `an old first position doesn't delay the forecast for here`() = runTest {
        watch()
        at(start)
        advanceTimeBy(2_000)
        val here = start.moved(180.0, 500.0)
        at(here)
        assertEquals(WeatherState.LOADING, seen.state)
        advanceTimeBy(16_000)
        assertEquals(WeatherState.READY, seen.state)
        assertTrue(seen.here!!.place.distanceTo(here) < 2)
        assertEquals(2, asked.size)
    }

    @Test
    fun `saved places come along, also without a position`() = runTest {
        places.value = mapOf(Place.HOME to Position(41.111, -21.0))
        where.value = Whereabouts.NotAllowed
        watch()
        assertEquals(listOf(listOf(Position(41.11, -21.0))), asked)
        assertEquals(setOf(Place.HOME), seen.places.keys)
        assertEquals(WeatherState.NOT_ALLOWED, seen.state)
        places.value = emptyMap()
        runCurrent()
        assertEquals(emptySet<Place>(), seen.places.keys)
    }
}
