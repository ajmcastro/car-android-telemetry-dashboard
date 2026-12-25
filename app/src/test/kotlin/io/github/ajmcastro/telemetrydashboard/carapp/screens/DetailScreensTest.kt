package io.github.ajmcastro.telemetrydashboard.carapp.screens

import androidx.car.app.Screen
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.car.app.testing.TestCarContext
import androidx.core.graphics.drawable.IconCompat
import io.github.ajmcastro.telemetrydashboard.domain.insights.Insight
import io.github.ajmcastro.telemetrydashboard.domain.insights.InsightKind
import io.github.ajmcastro.telemetrydashboard.domain.insights.Insights
import io.github.ajmcastro.telemetrydashboard.domain.model.TelemetrySnapshot
import io.github.ajmcastro.telemetrydashboard.domain.weather.Ahead
import io.github.ajmcastro.telemetrydashboard.domain.weather.Forecast
import io.github.ajmcastro.telemetrydashboard.domain.weather.Place
import io.github.ajmcastro.telemetrydashboard.domain.weather.Position
import io.github.ajmcastro.telemetrydashboard.domain.weather.Sky
import io.github.ajmcastro.telemetrydashboard.domain.weather.Slot
import io.github.ajmcastro.telemetrydashboard.domain.weather.WeatherReport
import io.github.ajmcastro.telemetrydashboard.domain.weather.WeatherState
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

internal fun Template.rows(): Map<String, List<String>> =
    (this as ListTemplate).singleList!!.items.map { it as Row }.associate { row -> row.title.toString() to row.texts.map { it.toString() } }

@RunWith(RobolectricTestRunner::class)
class DetailScreensTest {
    private var now = 1_800_000_000_000 / 3_600_000 * 3_600_000 + 600_000
    private val weather = MutableStateFlow(WeatherReport())
    private val insights = MutableStateFlow(Insights())
    private val live = Live(MutableStateFlow(TelemetrySnapshot()), weather, insights) { now }
    private val context = TestCarContext.createCarContext(RuntimeEnvironment.getApplication())

    private fun forecast(celsius: Int) = Forecast(
        Position(0.0, 0.0), emptyList(),
        List(12) { i ->
            val start = now / 3_600_000 * 3_600_000 + i * 3_600_000L
            Slot(start, start + 3_600_000, Sky.RAIN, celsius + i.toDouble(), 0.0, 80.0, 1.0, 0.0, 10.0, 0.0, 9_000.0)
        },
    )

    private fun Screen.rows() = onGetTemplate().rows()

    @Test
    fun `the next six hours, with titles that stay`() {
        val screen = HoursScreen(context, live)
        val before = screen.rows()
        assertEquals(List(6) { listOf("No forecast") }, before.values.toList())
        weather.value = WeatherReport(WeatherState.READY, forecast(5), fetchedAt = now)
        assertEquals(List(6) { listOf("${6 + it} °C · Rain") }, screen.rows().values.toList())
        now += 2 * 3_600_000
        assertEquals("the host counts new titles as a new template", before.keys, screen.rows().keys)
    }

    @Test
    fun `the way ahead and saved places`() {
        val screen = AheadScreen(context, live)
        val before = screen.rows()
        weather.value = WeatherReport(
            WeatherState.READY, forecast(5), listOf(Ahead(10, forecast(6)), Ahead(20, forecast(7))), mapOf(Place.HOME to forecast(9)), now,
        )
        val rows = screen.rows()
        assertEquals(before.keys, rows.keys)
        assertEquals(
            listOf("6 °C · Rain", "7 °C · Rain", "Known after a few minutes of driving", "9 °C · Rain", "No forecast. Places are saved in Set up"),
            rows.values.map { it.single() },
        )
    }

    @Test
    fun `says so when straight on is the sea`() {
        weather.value = WeatherReport(
            WeatherState.READY, forecast(5), listOf(Ahead(10, forecast(6)), Ahead(20, forecast(14).copy(water = true))), fetchedAt = now,
        )
        assertEquals("Straight on is the sea", AheadScreen(context, live).rows()["In about 20 min"]!!.single())
        assertEquals("In about 10 min: 6 °C · Rain", NowScreen(context, live).rows()["Ahead"]!!.single())
        weather.value = weather.value.copy(ahead = weather.value.ahead.drop(1))
        assertEquals("Straight on is the sea", NowScreen(context, live).rows()["Ahead"]!!.single())
    }

    @Test
    fun `sends pictures, because resource numbers change with an update`() {
        val rows = (AlertsScreen(context, live).onGetTemplate() as ListTemplate).singleList!!.items.map { it as Row }
        assertEquals(setOf(IconCompat.TYPE_BITMAP), rows.map { it.image!!.icon!!.type }.toSet())
    }

    @Test
    fun `every alert says what it knows`() {
        insights.value = Insights(listOf(Insight(InsightKind.HEAVY_RAIN, 12.0, 20)), setOf(InsightKind.LOW_FUEL))
        val rows = AlertsScreen(context, live).rows()
        assertTrue(rows.size <= 6)
        assertEquals(listOf("In about 20 min · 12 mm/h", "Be ready to slow down"), rows["Heavy rain"])
        assertEquals(listOf("Can't be checked now"), rows["Low fuel"])
        assertEquals(listOf("No alert"), rows["Fog"])
    }
}
