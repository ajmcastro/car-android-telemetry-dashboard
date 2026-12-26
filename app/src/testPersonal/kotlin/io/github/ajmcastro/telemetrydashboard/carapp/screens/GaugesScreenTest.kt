package io.github.ajmcastro.telemetrydashboard.carapp.screens

import android.graphics.Color
import androidx.car.app.model.CarColor
import androidx.car.app.model.PaneTemplate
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GaugesScreenTest {
    private val now = 1_800_000_000_000
    private val car = MutableStateFlow(TelemetrySnapshot())
    private val insights = MutableStateFlow(Insights(emptyList(), emptySet()))
    private val trip = MutableStateFlow<Trip?>(null)

    private val screen by lazy {
        GaugesScreen(
            TestCarContext.createCarContext(RuntimeEnvironment.getApplication()),
            Live(car, MutableStateFlow(WeatherReport()), insights) { now }, trip,
        )
    }
    private val template get() = screen.onGetTemplate() as PaneTemplate
    private val panel get() = screen.lines().single().panel
    private val numbers get() = listOf(panel.fuel.number) + panel.others.map { it.number }
    private val rows get() = template.pane.rows.associate { row -> row.title.toString() to row.texts.map { it.toString() } }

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
        trip.value = Trip(1, now - 65 * 60_000, now, distance = 41.7, fuelFrom = 20.0, fuelNow = 17.36)
        assertEquals(listOf("17", "180", "-3", "4"), numbers)
        assertEquals("of 56 L", panel.fuel.note)
        assertEquals(17 / 56f, panel.fuel.part!!, 0.001f)
        assertEquals(listOf("Range" to "km", "Outside" to "°C", "Gear" to "Drive"), panel.others.map { it.name to it.unit })
        assertEquals(
            mapOf("Alerts" to listOf("No alerts"), "This drive" to listOf("42 km · 1 h 05 min"), "Average use" to listOf("≈ 6.3 L/100 km")), rows,
        )
    }

    @Test
    fun `titles stay, whatever is missing or old`() {
        val empty = rows
        assertEquals(listOf(listOf("No alerts"), listOf("0 km"), listOf("After 20 km")), empty.values.toList())
        say(*driving, quality = Quality.STALE)
        assertEquals(listOf("–", "–", "–", "–"), numbers)
        assertEquals("No value", panel.fuel.note)
        assertNull(panel.fuel.part)
        say(*driving)
        insights.value = Insights(listOf(Insight(InsightKind.FOG, 80.0, 10)))
        assertEquals("the host counts new titles as a new template", empty.keys, rows.keys)
    }

    @Test
    fun `a drive that ended isn't this drive`() {
        trip.value = Trip(1, now - 9_000_000, now - 11 * 60_000, distance = 41.7, fuelFrom = 20.0, fuelNow = 17.0)
        assertEquals(listOf("0 km"), rows["This drive"])
        assertEquals(listOf("After 20 km"), rows["Average use"])
    }

    @Test
    fun `the speed changes nothing, because the host holds back frequent updates`() {
        say(*driving)
        val before = screen.lines()
        say(*driving, Signal.SPEED to 90.0, Signal.FUEL to 17.4)
        assertEquals(before, screen.lines())
    }

    @Test
    fun `the gear lever`() {
        fun gear(selector: Selector?, gear: Int?): String {
            say(*listOfNotNull(selector?.let { Signal.SELECTOR to it.ordinal.toDouble() }, gear?.let { Signal.GEAR to it.toDouble() }).toTypedArray())
            return numbers.last()
        }
        assertEquals("P", gear(Selector.PARK, 1))
        assertEquals("R", gear(Selector.REVERSE, -1))
        assertEquals("N", gear(Selector.NEUTRAL, 0))
        assertEquals("D", gear(Selector.DRIVE, null))
        assertEquals("6", gear(null, 6))
        assertEquals("–", gear(null, null))
    }

    @Test
    fun `alerts stand out where they belong`() {
        fun color() = template.pane.rows.first().image!!.tint
        say(*driving)
        assertNotEquals(CarColor.YELLOW, color())
        insights.value = Insights(listOf(Insight(InsightKind.LOW_FUEL, 9.0)))
        assertTrue(panel.fuel.warning)
        assertFalse(panel.others.any { it.warning })
        assertEquals(CarColor.YELLOW, color())
        insights.value = Insights(listOf(Insight(InsightKind.ICE, 2.0)))
        assertFalse(panel.fuel.warning)
        assertEquals(listOf(false, true, false), panel.others.map { it.warning })
        insights.value = Insights(listOf(Insight(InsightKind.ICE, 2.0, 20)))
        assertFalse("it isn't icy here yet", panel.others.any { it.warning })
    }

    @Test
    fun `sends pictures, and the dial follows the fuel`() {
        say(*driving)
        assertEquals(IconCompat.TYPE_BITMAP, template.pane.image!!.icon!!.type)
        assertTrue(template.pane.rows.all { it.image!!.icon!!.type == IconCompat.TYPE_BITMAP })
        // The top of the canopy is reached when the tank is half full.
        fun top(litres: Double): Int {
            say(Signal.FUEL to litres, Signal.FUEL_CAPACITY to 56.0)
            return panel.draw().getPixel(240, 48)
        }
        assertTrue(Color.blue(top(40.0)) > 150)
        assertTrue(Color.blue(top(15.0)) < 120)
    }

    @Suppress("DEPRECATION") // As in the screen: the replacement needs Car API 7.
    @Test
    fun `invented values are marked, and add up by themselves`() {
        assertEquals("Gauges", template.title.toString())
        say(*driving, Signal.DISTANCE to 12.0, Signal.CONSUMPTION to 7.0, demo = true)
        assertEquals("DEMO · Gauges", template.title.toString())
        assertEquals(listOf("12 km"), rows["This drive"])
        assertEquals(listOf("≈ 7.0 L/100 km"), rows["Average use"])
    }

    @Test
    fun `without the size of the tank there is no scale`() {
        say(Signal.FUEL to 17.0)
        assertNull(panel.fuel.part)
        assertEquals("litres", panel.fuel.note)
    }
}
