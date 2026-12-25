package io.github.ajmcastro.telemetrydashboard.carapp

import android.app.NotificationManager
import io.github.ajmcastro.telemetrydashboard.domain.insights.Insight
import io.github.ajmcastro.telemetrydashboard.domain.insights.InsightKind
import io.github.ajmcastro.telemetrydashboard.domain.insights.Insights
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32]) // Before notifications needed a permission.
class InsightNotifierTest {
    private val context = RuntimeEnvironment.getApplication()
    private val manager = context.getSystemService(NotificationManager::class.java)
    private var played = 0
    private val sound = object : AlertSound {
        override var on = true
        override fun play() { played++ }
    }
    private val notifier = InsightNotifier(context, sound)

    private fun fog(metres: Double, minutes: Int) = notifier.update(Insights(listOf(Insight(InsightKind.FOG, metres, minutes))), demo = false)

    private fun shown() = manager.activeNotifications.map {
        it.notification.extras.getString("android.title") to it.notification.extras.getString("android.text")
    }

    @Test
    fun `follows the alert and goes with it`() {
        fog(100.0, 30)
        assertEquals(listOf("Fog in about 30 min · 100 m" to "Be ready to slow down"), shown())
        fog(300.0, 0)
        assertEquals(listOf("Fog · 300 m" to "Slow down and check your lights"), shown())
        notifier.update(Insights(), demo = false)
        assertEquals(emptyList<Any>(), shown())
    }

    @Test
    fun `sounds once when weather alerts begin, and not for the car`() {
        val low = Insight(InsightKind.LOW_FUEL, 9.0)
        notifier.update(Insights(listOf(low, Insight(InsightKind.DATA_LOST))), demo = false)
        assertEquals(0, played)
        notifier.update(Insights(listOf(Insight(InsightKind.FOG, 100.0, 30), Insight(InsightKind.SNOW, 1.0, 30), low)), demo = false)
        assertEquals(1, played)
        fog(300.0, 0)
        assertEquals(1, played)
        notifier.update(Insights(), demo = false)
        fog(200.0, 10)
        assertEquals(2, played)
    }

    @Test
    fun `stays away once dismissed, until the next alert`() {
        fog(100.0, 30)
        manager.cancelAll()
        fog(300.0, 20)
        assertEquals(emptyList<Any>(), shown())
        notifier.update(Insights(), demo = false)
        fog(200.0, 10)
        assertEquals(1, shown().size)
    }
}
