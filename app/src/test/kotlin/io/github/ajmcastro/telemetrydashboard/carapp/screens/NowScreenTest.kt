package io.github.ajmcastro.telemetrydashboard.carapp.screens

import androidx.car.app.model.PaneTemplate
import androidx.car.app.testing.TestCarContext
import io.github.ajmcastro.telemetrydashboard.domain.model.Connection
import io.github.ajmcastro.telemetrydashboard.domain.model.Quality
import io.github.ajmcastro.telemetrydashboard.domain.model.Reading
import io.github.ajmcastro.telemetrydashboard.domain.model.Signal
import io.github.ajmcastro.telemetrydashboard.domain.model.TelemetrySnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class NowScreenTest {
    private fun rows(now: TelemetrySnapshot): List<Pair<String, String>> {
        val context = TestCarContext.createCarContext(RuntimeEnvironment.getApplication())
        val template = NowScreen(context, MutableStateFlow(now)).onGetTemplate() as PaneTemplate
        return template.pane.rows.map { it.title.toString() to it.texts.single().toString() }
    }

    private fun vehicle(now: TelemetrySnapshot) = rows(now).last().second

    private fun readings(quality: Quality = Quality.LIVE) = mapOf(
        Signal.SPEED to 87.6, Signal.OUTSIDE_TEMPERATURE to 17.75, Signal.FUEL to 17.36, Signal.RANGE to 179.5,
    ).mapValues { Reading(it.value, 0, quality) }

    @Test
    fun `shows the car's values`() = assertEquals(
        "88 km/h · Outside 18 °C · Fuel 17 L · Range 180 km", vehicle(TelemetrySnapshot(Connection.CONNECTED, readings())),
    )

    @Test
    fun `leaves out what is missing or old`() {
        val some = readings() - Signal.SPEED + (Signal.RANGE to Reading(179.5, 60_000, Quality.STALE))
        assertEquals("Outside 18 °C · Fuel 17 L", vehicle(TelemetrySnapshot(Connection.CONNECTED, some)))
        assertEquals("Data interrupted", vehicle(TelemetrySnapshot(Connection.CONNECTED, readings(Quality.STALE))))
    }

    @Test
    fun `says why there is nothing`() {
        assertEquals("Connecting…", vehicle(TelemetrySnapshot()))
        assertEquals("Access needed. Park and open Set up", vehicle(TelemetrySnapshot(Connection.NOT_ALLOWED)))
        assertEquals("This car offers no data", vehicle(TelemetrySnapshot(Connection.UNAVAILABLE)))
    }

    @Test
    fun `invented values are marked`() =
        assertEquals("DEMO · 88 km/h", vehicle(TelemetrySnapshot(Connection.CONNECTED, readings().filterKeys { it == Signal.SPEED }, demo = true)))

    @Test
    @Config(qualifiers = "pt-rPT")
    fun `speaks Portuguese`() = assertEquals(
        listOf("Meteorologia" to "Ainda sem previsão", "Veículo" to "88 km/h · Exterior 18 °C · Combustível 17 L · Autonomia 180 km"),
        rows(TelemetrySnapshot(Connection.CONNECTED, readings())),
    )
}
