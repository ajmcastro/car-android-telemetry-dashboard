package io.github.ajmcastro.telemetrydashboard.carapp.screens

import androidx.annotation.DrawableRes
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.CarColor
import androidx.car.app.model.CarIcon
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.core.graphics.drawable.IconCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import io.github.ajmcastro.telemetrydashboard.domain.insights.Insights
import io.github.ajmcastro.telemetrydashboard.domain.model.TelemetrySnapshot
import io.github.ajmcastro.telemetrydashboard.domain.weather.WeatherReport
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch

/** What the driving screens show, and the time they show it for. */
class Live(
    val snapshots: StateFlow<TelemetrySnapshot>,
    val weather: StateFlow<WeatherReport>,
    val insights: StateFlow<Insights>,
    /** Milliseconds since 1970. */
    val clock: () -> Long = System::currentTimeMillis,
)

/** One row. The host allows two lines below the title. */
data class Line(val title: String, val texts: List<String>, @param:DrawableRes val icon: Int? = null)

/**
 * A list that follows the values.
 *
 * Titles and the number of rows must not change while a screen is open: the host counts that as a new template and
 * closes the app after five.
 */
abstract class LiveScreen(carContext: CarContext, protected val live: Live) : Screen(carContext) {
    private var shown: List<Line>? = null

    init {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                // The time passes for a forecast, even when nothing new arrives.
                val time = flow { while (true) { emit(Unit); delay(CLOCK) } }
                combine(live.snapshots, live.weather, live.insights, time) { _, _, _, _ -> lines() }.conflate().collect {
                    if (it != shown) {
                        invalidate()
                        delay(PACE)
                    }
                }
            }
        }
    }

    protected abstract fun lines(): List<Line>

    protected open fun onClick(index: Int): (() -> Unit)? = null

    protected fun list(): ItemList {
        val now = lines()
        shown = now
        return ItemList.Builder().apply {
            now.forEachIndexed { index, line ->
                addItem(
                    Row.Builder().setTitle(line.title).apply {
                        line.texts.forEach { addText(it) }
                        line.icon?.let { setImage(icon(it), Row.IMAGE_TYPE_ICON) }
                        onClick(index)?.let { action ->
                            setBrowsable(true)
                            setOnClickListener { action() }
                        }
                    }.build(),
                )
            }
        }.build()
    }

    // The replacement, setHeader, needs Car API 7. These work in every car.
    @Suppress("DEPRECATION")
    protected fun page(title: String): ListTemplate =
        ListTemplate.Builder().setSingleList(list()).setTitle(title).setHeaderAction(Action.BACK).build()

    /**
     * In the host's own colour, which fits day and night.
     *
     * The picture itself is sent, not its resource number: numbers change with an update, and the host of a real car then
     * showed the pictures that had these numbers before.
     */
    protected fun icon(id: Int): CarIcon {
        val picture = checkNotNull(carContext.getDrawable(id)).toBitmap(ICON, ICON)
        return CarIcon.Builder(IconCompat.createWithBitmap(picture)).setTint(CarColor.DEFAULT).build()
    }

    private companion object {
        /** Fewest milliseconds between two updates. */
        const val PACE = 1_000L
        const val CLOCK = 15_000L

        /** Pixels. Sharp in a row, and small enough to send several at once. */
        const val ICON = 96
    }
}
