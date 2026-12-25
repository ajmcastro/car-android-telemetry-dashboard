package io.github.ajmcastro.telemetrydashboard.carapp

import androidx.car.app.model.ListTemplate
import androidx.car.app.testing.TestCarContext
import io.github.ajmcastro.telemetrydashboard.carapp.screens.Live
import io.github.ajmcastro.telemetrydashboard.carapp.screens.NowScreen
import io.github.ajmcastro.telemetrydashboard.domain.insights.Insights
import io.github.ajmcastro.telemetrydashboard.domain.model.TelemetrySnapshot
import io.github.ajmcastro.telemetrydashboard.domain.weather.WeatherReport
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ParkedButtonsTest {
    @Suppress("DEPRECATION") // As in the screen: the replacement needs Car API 7.
    @Test
    fun `offers setup only, because the dashboard is not allowed here, only while parked`() {
        val live = Live(MutableStateFlow(TelemetrySnapshot()), MutableStateFlow(WeatherReport()), MutableStateFlow(Insights()))
        val screen = NowScreen(TestCarContext.createCarContext(RuntimeEnvironment.getApplication()), live)
        val actions = (screen.onGetTemplate() as ListTemplate).actionStrip!!.actions
        assertEquals(listOf("Set up"), actions.map { it.title?.toString() })
        assertTrue(actions.all { it.onClickDelegate!!.isParkedOnly })
    }
}
