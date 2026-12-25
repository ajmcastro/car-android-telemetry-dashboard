package io.github.ajmcastro.telemetrydashboard.carapp.screens

import androidx.car.app.testing.TestCarContext
import io.github.ajmcastro.telemetrydashboard.domain.insights.Insight
import io.github.ajmcastro.telemetrydashboard.domain.insights.InsightKind
import io.github.ajmcastro.telemetrydashboard.domain.insights.Insights
import io.github.ajmcastro.telemetrydashboard.domain.model.Connection
import io.github.ajmcastro.telemetrydashboard.domain.model.Quality
import io.github.ajmcastro.telemetrydashboard.domain.model.Reading
import io.github.ajmcastro.telemetrydashboard.domain.model.Signal
import io.github.ajmcastro.telemetrydashboard.domain.model.TelemetrySnapshot
import io.github.ajmcastro.telemetrydashboard.domain.weather.Forecast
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
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class NowScreenTest {
    private val now = 1_800_000_000_000
    private val slot = Slot(
        now - 60_000, now + 3_600_000, Sky.RAIN, temperature = 11.6, dewPoint = 9.0, humidity = 85.0, precipitation = 1.0, snow = 0.0,
        gusts = 45.0, windFrom = 0.0, visibility = 9_000.0,
    )
    private val sky = WeatherReport(WeatherState.READY, Forecast(Position(0.0, 0.0), emptyList(), listOf(slot)), fetchedAt = now - 5 * 60_000)

    private fun rows(
        car: TelemetrySnapshot = TelemetrySnapshot(), weather: WeatherReport = WeatherReport(), found: Insights = Insights(),
    ): Map<String, List<String>> {
        val context = TestCarContext.createCarContext(RuntimeEnvironment.getApplication())
        val screen = NowScreen(context, Live(MutableStateFlow(car), MutableStateFlow(weather), MutableStateFlow(found)) { now })
        return screen.onGetTemplate().rows()
    }

    private fun vehicle(car: TelemetrySnapshot) = rows(car).getValue("Vehicle").single()
    private fun weather(report: WeatherReport) = rows(weather = report).getValue("Weather")
    private fun alerts(vararg active: Insight, unchecked: Set<InsightKind> = emptySet()) =
        rows(found = Insights(active.toList(), unchecked)).getValue("Alerts")

    private fun readings(quality: Quality = Quality.LIVE) = mapOf(
        Signal.SPEED to 87.6, Signal.OUTSIDE_TEMPERATURE to 17.75, Signal.FUEL to 17.36, Signal.RANGE to 179.5,
    ).mapValues { Reading(it.value, 0, quality) }

    @Test
    fun `shows the car's values`() = assertEquals(
        "Outside 18 °C · Fuel 17 L · Range 180 km", vehicle(TelemetrySnapshot(Connection.CONNECTED, readings())),
    )

    @Test
    fun `leaves out what is missing or old`() {
        val some = readings() - Signal.SPEED + (Signal.RANGE to Reading(179.5, 60_000, Quality.STALE))
        assertEquals("Outside 18 °C · Fuel 17 L", vehicle(TelemetrySnapshot(Connection.CONNECTED, some)))
        assertEquals("Data interrupted", vehicle(TelemetrySnapshot(Connection.CONNECTED, readings(Quality.STALE))))
    }

    @Test
    fun `the speed changes nothing, because the host holds back frequent updates`() {
        val slow = readings() + (Signal.SPEED to Reading(12.0, 0, Quality.LIVE))
        assertEquals(vehicle(TelemetrySnapshot(Connection.CONNECTED, readings())), vehicle(TelemetrySnapshot(Connection.CONNECTED, slow)))
        assertEquals("Connected", vehicle(TelemetrySnapshot(Connection.CONNECTED, slow.filterKeys { it == Signal.SPEED })))
    }

    @Test
    fun `says why there is nothing`() {
        assertEquals("Connecting…", vehicle(TelemetrySnapshot()))
        assertEquals("Access needed. Park and open Set up", vehicle(TelemetrySnapshot(Connection.NOT_ALLOWED)))
        assertEquals("This car offers no data", vehicle(TelemetrySnapshot(Connection.UNAVAILABLE)))
    }

    @Test
    fun `invented values are marked`() =
        assertEquals("DEMO · Outside 18 °C", vehicle(TelemetrySnapshot(Connection.CONNECTED, readings().filterKeys { it == Signal.OUTSIDE_TEMPERATURE }, demo = true)))

    @Test
    fun `shows the weather and names its source`() =
        assertEquals(listOf("12 °C · Rain · Gusts 45 km/h", "Weather data by Open-Meteo.com"), weather(sky))

    @Test
    fun `an old forecast shows its age`() {
        fun age(state: WeatherState, minutes: Int) = weather(sky.copy(state = state, fetchedAt = now - minutes * 60_000)).last()
        assertEquals("3 min old · Weather data by Open-Meteo.com", age(WeatherState.OFFLINE, 3))
        assertEquals("45 min old · Weather data by Open-Meteo.com", age(WeatherState.NO_POSITION, 45))
        assertEquals("5 h old · Weather data by Open-Meteo.com", age(WeatherState.OFFLINE, 300))
    }

    @Test
    fun `says why there is no weather`() {
        assertEquals(listOf("Getting the forecast…"), weather(WeatherReport()))
        assertEquals(listOf("Waiting for the position"), weather(WeatherReport(WeatherState.NO_POSITION)))
        assertEquals(listOf("Location is off in the car's settings"), weather(WeatherReport(WeatherState.LOCATION_OFF)))
        assertEquals(listOf("No connection to the weather service"), weather(WeatherReport(WeatherState.OFFLINE)))
        assertEquals(listOf("Location access needed. Park and open Set up"), weather(WeatherReport(WeatherState.NOT_ALLOWED)))
    }

    @Test
    fun `invented weather is marked and not credited to anybody`() =
        assertEquals(listOf("DEMO · 12 °C · Rain · Gusts 45 km/h"), weather(sky.copy(demo = true)))

    @Test
    fun `shows the first alert and what to do`() {
        assertEquals(listOf("Possible ice · 2 °C", "Slow down and brake gently"), alerts(Insight(InsightKind.ICE, 2.0)))
        assertEquals(
            listOf("Heavy rain in about 20 min · 12 mm/h (+1)", "Be ready to slow down"),
            alerts(Insight(InsightKind.HEAVY_RAIN, 12.0, 20), Insight(InsightKind.LOW_FUEL, 9.0)),
        )
    }

    @Test
    fun `every alert has short words in both languages`() {
        for (kind in InsightKind.entries) for (language in listOf("en", "pt-rPT")) {
            RuntimeEnvironment.setQualifiers(language)
            val lines = rows(found = Insights(listOf(Insight(kind, 5.0, 20, crosswind = true)))).values.elementAt(2)
            assertEquals(2, lines.size)
            val title = lines.first().substringBefore(" · ")
            assertTrue(title, title.split(" ").size <= 8)
        }
    }

    @Test
    fun `no alerts is only said when everything was checked`() {
        assertEquals(listOf("No alerts"), alerts())
        assertEquals(listOf("No alerts, but some data is missing"), alerts(unchecked = setOf(InsightKind.FOG)))
    }

    @Test
    @Config(qualifiers = "pt-rPT")
    fun `speaks Portuguese`() = assertEquals(
        mapOf(
            "Meteorologia" to listOf("12 °C · Chuva · Rajadas 45 km/h", "Há 30 min · Weather data by Open-Meteo.com"),
            "Mais à frente" to listOf("Conhecido após alguns minutos de viagem"),
            "Avisos" to listOf("Vento lateral forte dentro de 10 min · 70 km/h", "Prepare-se para abrandar"),
            "Veículo" to listOf("Exterior 18 °C · Combustível 17 L · Autonomia 180 km"),
        ),
        rows(
            TelemetrySnapshot(Connection.CONNECTED, readings()), sky.copy(fetchedAt = now - 30 * 60_000),
            Insights(listOf(Insight(InsightKind.GUSTS, 70.0, 10, crosswind = true))),
        ),
    )
}
