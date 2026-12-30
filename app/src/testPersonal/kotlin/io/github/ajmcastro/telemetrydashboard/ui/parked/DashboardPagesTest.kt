package io.github.ajmcastro.telemetrydashboard.ui.parked

import android.app.Application
import android.content.ComponentName
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.core.app.ApplicationProvider
import io.github.ajmcastro.telemetrydashboard.domain.TelemetryHub
import io.github.ajmcastro.telemetrydashboard.domain.insights.Insight
import io.github.ajmcastro.telemetrydashboard.domain.insights.InsightKind
import io.github.ajmcastro.telemetrydashboard.domain.insights.Insights
import io.github.ajmcastro.telemetrydashboard.domain.model.Connection
import io.github.ajmcastro.telemetrydashboard.domain.model.TelemetrySnapshot
import io.github.ajmcastro.telemetrydashboard.domain.trips.Refuel
import io.github.ajmcastro.telemetrydashboard.domain.trips.Trip
import io.github.ajmcastro.telemetrydashboard.domain.weather.Ahead
import io.github.ajmcastro.telemetrydashboard.domain.weather.Forecast
import io.github.ajmcastro.telemetrydashboard.domain.weather.Place
import io.github.ajmcastro.telemetrydashboard.domain.weather.Position
import io.github.ajmcastro.telemetrydashboard.domain.weather.Sky
import io.github.ajmcastro.telemetrydashboard.domain.weather.Slot
import io.github.ajmcastro.telemetrydashboard.domain.weather.WeatherReport
import io.github.ajmcastro.telemetrydashboard.domain.weather.WeatherState
import io.github.ajmcastro.telemetrydashboard.simulator.Scenario
import io.github.ajmcastro.telemetrydashboard.simulator.SimulatedCar
import io.github.ajmcastro.telemetrydashboard.simulator.simulatedTrips
import io.github.ajmcastro.telemetrydashboard.ui.theme.CanopyTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Instant
import java.util.TimeZone

/**
 * Draws every page on every kind of screen and in every state. Checks Google's sizes for parked screens and that no text
 * is cut. The pictures are in build/pages, for a look by a person: comparing pixels would fail on every other computer.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = Application::class)
abstract class DashboardPagesTest(private val screen: String, private val qualifiers: String) {
    /** Has to be known before the rule below starts its activity. */
    @get:Rule(order = 0)
    val prepare = object : ExternalResource() {
        override fun before() {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
            RuntimeEnvironment.setQualifiers(qualifiers)
            val app = ApplicationProvider.getApplicationContext<Application>()
            shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
        }
    }

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val noon = Instant.parse("2026-06-21T12:20:00Z").toEpochMilli()
    private val trips = simulatedTrips(noon)
    private val hourly = listOf(17, 18, 18, 19, 17, 15, 14, 13, 12, 12, 11, 11, 12)

    private fun forecast(sky: Sky, rain: Double, from: Long = noon) = Forecast(
        Position(40.0, -20.0), emptyList(),
        hourly.mapIndexed { i, warmth ->
            val start = from / 3_600_000 * 3_600_000 + i * 3_600_000L
            Slot(start, start + 3_600_000, if (i % 5 == 4) Sky.PARTLY_CLOUDY else sky, warmth.toDouble(), 9.0, 60.0, if (i in 2..6) rain * (i - 1) / 3 else 0.0, 0.0, 30.0, 200.0, 9_000.0, day = i < 8)
        },
    )

    private fun full(sky: Sky = Sky.PARTLY_CLOUDY, active: List<Insight> = emptyList(), time: Long = noon, scenario: Scenario = Scenario.NORMAL): DashboardState {
        val hub = TelemetryHub()
        SimulatedCar(scenario).samples(0, 0).forEach { hub.add(it) }
        val here = forecast(sky, 4.2, time)
        return DashboardState(
            TelemetrySnapshot(Connection.CONNECTED, hub.readings(0)),
            WeatherReport(WeatherState.READY, here, listOf(Ahead(10, here), Ahead(20, here), Ahead(30, here.copy(water = true))), mapOf(Place.HOME to here), time),
            Insights(active, emptySet()), Position(40.0, 0.0), time, trips = trips.map { it.trip },
        )
    }

    private val actions = DashboardActions(load = { trip -> trips.first { it.trip.id == trip.id } })

    private fun page(name: String, state: DashboardState, page: Page = Page.OVERVIEW, dark: Boolean = true, then: () -> Unit = {}) {
        compose.setContent { CanopyTheme(dark) { Dashboard(state, actions, page) } }
        settle()
        then()
        check(name)
    }

    /** Charts are worked out on another thread. */
    private fun settle() = repeat(6) {
        Thread.sleep(40)
        compose.waitForIdle()
    }

    private fun check(name: String) {
        val root = compose.onRoot()
        val picture = root.captureToImage().asAndroidBitmap()
        File("build/pages").apply { mkdirs() }.resolve("$screen-$name.png").outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val density = compose.density
        val nodes = root.fetchSemanticsNode().all()
        assertTrue("$name is empty", nodes.size > 5)
        for (node in nodes) {
            val text = node.config.getOrNull(SemanticsProperties.Text)?.joinToString()
            if (SemanticsActions.OnClick in node.config) {
                val size = with(density) { node.size.width.toDp().value to node.size.height.toDp().value }
                assertTrue("$name: $text can be touched on $size only", size.first >= 63.5f && size.second >= 63.5f)
            }
            val layouts = mutableListOf<TextLayoutResult>()
            node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.let { read -> assertTrue(read(layouts)) }
            for (layout in layouts) {
                assertTrue("$name: $text is too small", layout.layoutInput.style.fontSize.value >= 24f)
                val width = layout.getLineRight(0) - layout.getLineLeft(0)
                assertTrue("$name: $text is cut", !layout.didOverflowHeight && width <= node.size.width + 1)
            }
        }
        val targets = nodes.filter { SemanticsActions.OnClick in it.config }.map { it.boundsInRoot }.filter { it.width > 0 && it.height > 0 }
        assertEquals("$name: targets overlap", emptyList<Any>(), targets.flatMapIndexed { i, a -> targets.drop(i + 1).filter { a.meets(it) }.map { a to it } })
    }

    private fun Rect.meets(other: Rect) = intersect(other).let { it.width > 1 && it.height > 1 }

    private fun SemanticsNode.all(): List<SemanticsNode> = listOf(this) + children.flatMap { it.all() }

    @Test
    fun `overview by day`() = page("overview-day", full(), dark = false)

    @Test
    fun `overview by night with alerts`() = page(
        "overview-night",
        full(Sky.RAIN, listOf(Insight(InsightKind.HEAVY_RAIN, 12.0, 20), Insight(InsightKind.GUSTS, 78.0, 20, true)), noon + 10 * 3_600_000),
    )

    @Test
    fun `overview without access`() = page("overview-access", DashboardState(TelemetrySnapshot(Connection.NOT_ALLOWED), WeatherReport(WeatherState.NOT_ALLOWED), time = noon))

    @Test
    fun `overview while connecting`() = page("overview-connecting", DashboardState(time = noon), dark = false)

    @Test
    fun `overview of a demo`() = page("overview-demo", full(Sky.CLEAR).copy(demo = true, insights = Insights()))

    @Test
    fun `drive`() = page("drive", full(), Page.DRIVE)

    @Test
    fun `drive by day`() = page("drive-day", full(), Page.DRIVE, dark = false)

    @Test
    fun `fuel`() = page("fuel", full(scenario = Scenario.LOW_FUEL), Page.FUEL)

    private val long = Trip(9, noon - 9_000_000, noon - 600_000, 390.0, 9_000_000, fuelFrom = 56.0, fuelNow = 25.8)
    private val refuel = Refuel(1, noon - 300_000, 25.8, 56.0)

    @Test
    fun `fuel after refuelling`() {
        val entered = mutableListOf<Double?>()
        compose.setContent {
            CanopyTheme(true) {
                Dashboard(full().copy(trips = listOf(long), refuels = listOf(refuel)), DashboardActions(onPumped = { _, litres -> entered += litres }), Page.FUEL)
            }
        }
        settle()
        fun tap(text: String, times: Int = 1) = repeat(times) { compose.onNodeWithText(text).performScrollTo().performClick() }
        tap("−1", 5)
        tap(if (screen.endsWith("pt")) "−0,1" else "−0.1", 3)
        settle()
        check("fuel-refuelled")
        tap(if (screen.endsWith("pt")) "Guardar" else "Save")
        assertEquals(listOf(24.9), entered)
    }

    @Test
    fun `fuel corrected by the pump`() = page("fuel-corrected", full().copy(trips = listOf(long), refuels = listOf(refuel.copy(litres = 25.0))), Page.FUEL, dark = false)

    @Test
    fun `fuel without data`() = page("fuel-empty", DashboardState(time = noon), Page.FUEL)

    @Test
    fun `weather`() = page("weather", full(Sky.RAIN), Page.WEATHER)

    @Test
    fun `weather offline`() = page("weather-offline", DashboardState(weather = WeatherReport(WeatherState.OFFLINE), time = noon), Page.WEATHER, dark = false)

    @Test
    fun `trips`() = page("trips", full(), Page.TRIPS)

    @Test
    fun `one trip`() = page("trip", full(), Page.TRIPS, dark = false) {
        compose.onAllNodes(hasClickAction()).also { nodes ->
            val rows = nodes.fetchSemanticsNodes().indices.filter { i -> nodes.fetchSemanticsNodes()[i].config.toString().contains(" km") }
            nodes[rows.last()].performClick()
        }
        settle()
    }

    @Test
    fun `no trips`() = page("trips-empty", full().copy(trips = emptyList()), Page.TRIPS)
}

// One class per screen, so that they run at the same time.

/** About what the CX-5 leaves between its bars. */
class WidePagesTest : DashboardPagesTest("wide", "w1920dp-h860dp-land-mdpi")

class WidePortuguesePagesTest : DashboardPagesTest("wide-pt", "pt-rPT-w1920dp-h860dp-land-mdpi")

class SmallPagesTest : DashboardPagesTest("small", "w1024dp-h640dp-land-mdpi")

class PortraitPagesTest : DashboardPagesTest("portrait", "w768dp-h960dp-port-mdpi")

class PortraitPortuguesePagesTest : DashboardPagesTest("portrait-pt", "pt-rPT-w768dp-h960dp-port-mdpi")
