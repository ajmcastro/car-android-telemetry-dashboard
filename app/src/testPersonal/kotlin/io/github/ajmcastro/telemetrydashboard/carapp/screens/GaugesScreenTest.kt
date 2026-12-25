package io.github.ajmcastro.telemetrydashboard.carapp.screens

import androidx.car.app.model.CarColor
import androidx.car.app.model.GridItem
import androidx.car.app.model.GridTemplate
import androidx.car.app.testing.TestCarContext
import androidx.core.graphics.drawable.IconCompat
import io.github.ajmcastro.telemetrydashboard.domain.insights.Insight
import io.github.ajmcastro.telemetrydashboard.domain.insights.InsightKind
import io.github.ajmcastro.telemetrydashboard.domain.insights.Insights
import io.github.ajmcastro.telemetrydashboard.domain.model.Connection
import io.github.ajmcastro.telemetrydashboard.domain.model.Quality
import io.github.ajmcastro.telemetrydashboard.domain.model.Reading
import io.github.ajmcastro.telemetrydashboard.domain.model.Selector
import io.github.ajmcastro.telemetrydashboard.domain.model.Signal
import io.github.ajmcastro.telemetrydashboard.domain.model.TelemetrySnapshot
import io.github.ajmcastro.telemetrydashboard.domain.trips.Trip
import io.github.ajmcastro.telemetrydashboard.domain.weather.WeatherReport
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class GaugesScreenTest {
    private val now = 1_800_000_000_000
    private val car = MutableStateFlow(TelemetrySnapshot())
    private val insights = MutableStateFlow(Insights())
    private val trip = MutableStateFlow<Trip?>(null)

    private inner class Shown {
        val screen = GaugesScreen(
            TestCarContext.createCarContext(RuntimeEnvironment.getApplication()),
            Live(car, MutableStateFlow(WeatherReport()), insights) { now }, trip,
        )
        val template get() = screen.onGetTemplate() as GridTemplate
        val items get() = template.singleList!!.items.map { it as GridItem }
        val texts get() = items.associate { it.title.toString() to it.text.toString() }
        fun lines() = screen.lines()
        fun numbers() = lines().map { it.gauge.number }
    }

    private fun say(vararg values: Pair<Signal, Double>, quality: Quality = Quality.LIVE, demo: Boolean = false) {
        car.value = TelemetrySnapshot(Connection.CONNECTED, values.associate { it.first to Reading(it.second, 0, quality) }, demo)
    }

    private val driving = arrayOf(
        Signal.SPEED to 87.6, Signal.FUEL to 17.36, Signal.FUEL_CAPACITY to 56.0, Signal.RANGE to 179.5, Signal.OUTSIDE_TEMPERATURE to -3.25,
        Signal.SELECTOR to Selector.DRIVE.ordinal.toDouble(), Signal.GEAR to 4.0,
    )

    @Test
    fun `shows the car and the drive`() {
        say(*driving)
        trip.value = Trip(1, now - 3_600_000, now, distance = 41.7, fuelFrom = 20.0, fuelNow = 17.36)
        assertEquals(listOf("17", "180", "-3", "4", "42", "≈6.3"), Shown().numbers())
        assertEquals(
            mapOf("Fuel" to "of 56 L", "Range" to "km", "Outside" to "°C", "Gear" to "Drive", "This drive" to "km", "Average" to "L/100 km"),
            Shown().texts,
        )
    }

    @Test
    fun `titles stay, whatever is missing or old`() {
        val empty = Shown().texts
        assertEquals(listOf("No value", "No value", "No value", "No value", "km", "After 20 km"), empty.values.toList())
        say(*driving, quality = Quality.STALE)
        assertEquals(listOf("–", "–", "–", "–", "0", "–"), Shown().numbers())
        assertTrue(Shown().lines().all { it.gauge.scale == null })
        say(*driving)
        assertEquals("the host counts new titles as a new template", empty.keys, Shown().texts.keys)
    }

    @Test
    fun `a drive that ended isn't this drive`() {
        trip.value = Trip(1, now - 9_000_000, now - 11 * 60_000, distance = 41.7, fuelFrom = 20.0, fuelNow = 17.0)
        assertEquals(listOf("0", "–"), Shown().numbers().takeLast(2))
    }

    @Test
    fun `the speed changes nothing, because the host holds back frequent updates`() {
        say(*driving)
        val before = Shown().lines()
        say(*driving, Signal.SPEED to 90.0, Signal.FUEL to 17.4)
        assertEquals(before, Shown().lines())
    }

    @Test
    fun `the gear lever`() {
        fun gear(selector: Selector?, gear: Int?): String {
            say(*listOfNotNull(selector?.let { Signal.SELECTOR to it.ordinal.toDouble() }, gear?.let { Signal.GEAR to it.toDouble() }).toTypedArray())
            return Shown().numbers()[3]
        }
        assertEquals("P", gear(Selector.PARK, 1))
        assertEquals("R", gear(Selector.REVERSE, -1))
        assertEquals("N", gear(Selector.NEUTRAL, 0))
        assertEquals("D", gear(Selector.DRIVE, null))
        assertEquals("6", gear(null, 6))
        assertEquals("–", gear(null, null))
    }

    @Test
    fun `low fuel stands out, and pictures are sent as pictures`() {
        say(*driving)
        insights.value = Insights(listOf(Insight(InsightKind.LOW_FUEL, 9.0)))
        val images = Shown().items.map { it.image!! }
        assertEquals(CarColor.YELLOW, images.first().tint)
        assertTrue(images.drop(1).all { it.tint == CarColor.DEFAULT })
        assertTrue(images.all { it.icon!!.type == IconCompat.TYPE_BITMAP })
    }

    @Suppress("DEPRECATION") // As in the screen: the replacement needs Car API 7.
    @Test
    fun `invented values are marked, and add up by themselves`() {
        assertEquals("Gauges", Shown().template.title.toString())
        say(*driving, Signal.DISTANCE to 12.0, Signal.CONSUMPTION to 7.0, demo = true)
        assertEquals("DEMO · Gauges", Shown().template.title.toString())
        assertEquals(listOf("12", "≈7.0"), Shown().numbers().takeLast(2))
    }

    @Test
    fun `without the size of the tank there is no dial`() {
        say(Signal.FUEL to 17.0)
        assertNull(Shown().lines().first().gauge.scale)
        assertEquals("litres", Shown().texts["Fuel"])
        say(Signal.FUEL to 17.0, Signal.FUEL_CAPACITY to 56.0)
        assertNotEquals(null, Shown().lines().first().gauge.scale)
    }
}
