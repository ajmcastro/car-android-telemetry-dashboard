package io.github.ajmcastro.telemetrydashboard.carapp.screens

import androidx.car.app.model.PaneTemplate
import androidx.car.app.testing.TestCarContext
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class NowScreenTest {
    private fun rows(): List<Pair<String, String>> {
        val context = TestCarContext.createCarContext(RuntimeEnvironment.getApplication())
        val template = NowScreen(context).onGetTemplate() as PaneTemplate
        return template.pane.rows.map { it.title.toString() to it.texts.single().toString() }
    }

    @Test
    fun `says that there is no data yet`() {
        assertEquals(listOf("Weather" to "No forecast yet", "Vehicle" to "Not connected"), rows())
    }

    @Test
    @Config(qualifiers = "pt-rPT")
    fun `speaks Portuguese`() {
        assertEquals(listOf("Meteorologia" to "Ainda sem previsão", "Veículo" to "Sem ligação"), rows())
    }
}
