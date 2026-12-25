package io.github.ajmcastro.telemetrydashboard.carapp.screens

import android.graphics.Bitmap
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
 * A screen that follows the values.
 *
 * @param T one row or tile. Titles and their number must not change while a screen is open: the host counts that as a new template and
 * closes the app after five.
 */
abstract class LiveScreen<T>(carContext: CarContext, protected val live: Live) : Screen(carContext) {
    private var shown: List<T>? = null

    /** Fewest milliseconds between two updates. */
    protected open val pace = 1_000L

    init {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                // The time passes for a forecast, even when nothing new arrives.
                val time = flow { while (true) { emit(Unit); delay(CLOCK) } }
                combine(live.snapshots, live.weather, live.insights, time) { _, _, _, _ -> lines() }.conflate().collect {
                    if (it != shown) {
                        invalidate()
                        delay(pace)
                    }
                }
            }
        }
    }

    protected abstract fun lines(): List<T>

    /** What goes to the host now. */
    protected fun show(): List<T> = lines().also { shown = it }

    /**
     * In the host's own colour, which fits day and night.
     *
     * The picture itself is sent, not its resource number: numbers change with an update, and the host of a real car then
     * showed the pictures that had these numbers before.
     */
    protected fun icon(picture: Bitmap, color: CarColor = CarColor.DEFAULT): CarIcon =
        CarIcon.Builder(IconCompat.createWithBitmap(picture)).setTint(color).build()

    protected fun icon(id: Int): CarIcon = icon(checkNotNull(carContext.getDrawable(id)).toBitmap(ICON, ICON))

    private companion object {
        const val CLOCK = 15_000L

        /** Pixels. Sharp in a row, and small enough to send several at once. */
        const val ICON = 96
    }
}

/** A list of rows. */
abstract class ListScreen(carContext: CarContext, live: Live) : LiveScreen<Line>(carContext, live) {
    protected open fun onClick(index: Int): (() -> Unit)? = null

    protected fun list(): ItemList {
        val now = show()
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
}
