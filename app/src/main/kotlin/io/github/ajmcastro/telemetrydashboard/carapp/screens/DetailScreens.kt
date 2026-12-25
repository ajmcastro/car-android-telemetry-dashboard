package io.github.ajmcastro.telemetrydashboard.carapp.screens

import android.text.format.DateFormat
import androidx.car.app.CarContext
import androidx.car.app.model.Template
import io.github.ajmcastro.telemetrydashboard.R
import io.github.ajmcastro.telemetrydashboard.carapp.action
import io.github.ajmcastro.telemetrydashboard.carapp.icon
import io.github.ajmcastro.telemetrydashboard.carapp.measured
import io.github.ajmcastro.telemetrydashboard.carapp.label
import io.github.ajmcastro.telemetrydashboard.carapp.slotLine
import io.github.ajmcastro.telemetrydashboard.carapp.whenAhead
import io.github.ajmcastro.telemetrydashboard.domain.insights.InsightKind
import io.github.ajmcastro.telemetrydashboard.domain.weather.Place
import java.util.Date

/** The next hours where the car is. The hours stay those of the moment when the screen was opened. */
class HoursScreen(carContext: CarContext, live: Live) : ListScreen(carContext, live) {
    private val first = live.clock() / HOUR * HOUR + HOUR

    override fun lines(): List<Line> {
        val weather = live.weather.value
        return List(ROWS) { i ->
            val start = first + i * HOUR
            val slot = weather.here?.hours?.firstOrNull { start >= it.start && start < it.end }
            Line(
                DateFormat.getTimeFormat(carContext).format(Date(start)),
                listOf(slotLine(carContext, slot, weather.demo) ?: carContext.getString(R.string.forecast_none)),
                slot.icon,
            )
        }
    }

    override fun onGetTemplate(): Template = page(carContext.getString(R.string.hours_title))

    private companion object {
        const val HOUR = 3_600_000L

        /** Every car shows at least six. */
        const val ROWS = 6
    }
}

/** Straight on in 10, 20 and 30 minutes, and at the saved places. */
class AheadScreen(carContext: CarContext, live: Live) : ListScreen(carContext, live) {
    override fun lines(): List<Line> {
        val weather = live.weather.value
        val now = live.clock()
        val road = listOf(10, 20, 30).map { minutes ->
            val there = weather.ahead.firstOrNull { it.minutes == minutes }?.forecast
            val slot = there?.takeIf { !it.water }?.at(now + minutes * 60_000L)
            val nothing = if (there?.water == true) R.string.ahead_water else R.string.ahead_none
            Line(
                carContext.getString(R.string.ahead_minutes, minutes),
                listOf(slotLine(carContext, slot, weather.demo) ?: carContext.getString(nothing)), slot.icon,
            )
        }
        return road + Place.entries.map { place ->
            val slot = weather.places[place]?.at(now)
            Line(
                carContext.getString(if (place == Place.HOME) R.string.place_home_now else R.string.place_work_now),
                listOf(slotLine(carContext, slot, weather.demo) ?: carContext.getString(R.string.place_none)), slot.icon,
            )
        }
    }

    override fun onGetTemplate(): Template = page(carContext.getString(R.string.ahead_title))
}

/** Every rule with what it says now, also when it can't say anything. */
class AlertsScreen(carContext: CarContext, live: Live) : ListScreen(carContext, live) {
    override fun lines(): List<Line> {
        val insights = live.insights.value
        // Lost data shows as "can't be checked" in the rows that need it.
        return (InsightKind.entries - InsightKind.DATA_LOST).map { kind ->
            val alert = insights.active.firstOrNull { it.kind == kind }
            val texts = when {
                alert != null -> listOf(
                    listOfNotNull(alert.whenAhead(carContext), alert.measured(carContext)).joinToString(" · "),
                    carContext.getString(alert.action),
                )
                kind in insights.unchecked -> listOf(carContext.getString(R.string.alert_unknown))
                else -> listOf(carContext.getString(R.string.alert_no))
            }
            Line(carContext.getString(kind.label), texts, if (alert != null) R.drawable.ic_alert else R.drawable.ic_quiet)
        }
    }

    override fun onGetTemplate(): Template = page(carContext.getString(R.string.now_alerts_title))
}
