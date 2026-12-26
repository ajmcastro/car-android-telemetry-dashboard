package io.github.ajmcastro.telemetrydashboard.carapp.screens

import androidx.car.app.CarContext
import androidx.car.app.model.Action
import androidx.car.app.model.CarColor
import androidx.car.app.model.CarIcon
import androidx.car.app.model.Pane
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.core.graphics.drawable.IconCompat
import io.github.ajmcastro.telemetrydashboard.R
import io.github.ajmcastro.telemetrydashboard.carapp.alertLines
import io.github.ajmcastro.telemetrydashboard.data.history.History
import io.github.ajmcastro.telemetrydashboard.domain.insights.InsightKind
import io.github.ajmcastro.telemetrydashboard.domain.model.Selector
import io.github.ajmcastro.telemetrydashboard.domain.model.Signal
import io.github.ajmcastro.telemetrydashboard.domain.trips.Trip
import io.github.ajmcastro.telemetrydashboard.domain.trips.TripRecorder
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale
import kotlin.math.roundToInt

/** Everything on the screen at one moment. */
data class Glance(val panel: Panel, val rows: List<Line>, val alert: Boolean)

/**
 * What the car says, large enough for a glance: a drawn panel, and the drive beside it.
 *
 * Without the speed, and with whole numbers: the host holds back frequent updates. Needs Car API 4 for the picture.
 */
class GaugesScreen(
    carContext: CarContext, live: Live, private val trip: StateFlow<Trip?> = History.of(carContext).newest,
) : LiveScreen<Glance>(carContext, live) {
    /** Older hosts follow this. The one of the API 35 emulator shows new values every ten seconds at most, however often they are sent. */
    override val pace = 3_000L

    public override fun lines(): List<Glance> {
        val alerts = live.insights.value
        return listOf(
            Glance(
                panel(),
                listOf(
                    Line(text(R.string.now_alerts_title), alertLines(carContext, alerts), R.drawable.ic_alert),
                    Line(text(R.string.trip_now), listOf(drive()), R.drawable.ic_road),
                    Line(text(R.string.fuel_consumption), listOf(use()), R.drawable.ic_fuel),
                ),
                alerts.active.isNotEmpty(),
            ),
        )
    }

    private fun text(id: Int, vararg values: Any) = carContext.getString(id, *values)

    private fun panel(): Panel {
        val car = live.snapshots.value
        val active = live.insights.value.active
        val fuel = car.current(Signal.FUEL)?.roundToInt()
        val tank = car.current(Signal.FUEL_CAPACITY)
        val range = car.current(Signal.RANGE)?.roundToInt()
        val outside = car.current(Signal.OUTSIDE_TEMPERATURE)?.roundToInt()
        val dial = Panel.Dial(
            text(R.string.fuel_level), fuel?.toString() ?: NOTHING,
            when {
                fuel == null -> text(R.string.value_missing)
                tank == null -> text(R.string.gauge_litres)
                else -> text(R.string.gauge_of_litres, tank.roundToInt())
            },
            // From the whole number: a changed gauge is a changed picture.
            if (fuel == null || tank == null) null else fuel / tank.toFloat(),
            active.any { it.kind == InsightKind.LOW_FUEL },
        )
        return Panel(
            dial,
            listOf(
                Panel.Value(text(R.string.fuel_range), range?.toString() ?: NOTHING, text(R.string.gauge_km)),
                Panel.Value(
                    text(R.string.outside), outside?.toString() ?: NOTHING, text(R.string.gauge_celsius),
                    active.any { it.kind == InsightKind.ICE && it.minutes == 0 },
                ),
                gear(car.current(Signal.SELECTOR)?.toInt()?.let(Selector.entries::getOrNull), car.current(Signal.GEAR)?.toInt()),
            ),
        )
    }

    private fun gear(selector: Selector?, gear: Int?): Panel.Value {
        val (sign, words) = when {
            selector == Selector.PARK -> "P" to R.string.gear_park
            selector == Selector.REVERSE || gear == -1 -> "R" to R.string.gear_reverse
            selector == Selector.NEUTRAL -> "N" to R.string.gear_neutral
            gear != null && gear > 0 -> "$gear" to R.string.gear_drive
            selector == Selector.DRIVE -> "D" to R.string.gear_drive
            else -> NOTHING to null
        }
        return Panel.Value(text(R.string.gauge_gear), sign, words?.let { text(it) }.orEmpty())
    }

    // Trips don't record invented values, so a demo shows what its car adds up itself.
    private val drive get() = trip.value?.takeIf { live.clock() - it.end <= TripRecorder.PAUSE }

    private fun drive(): String {
        val car = live.snapshots.value
        val distance = if (car.demo) car.current(Signal.DISTANCE) else drive?.distance
        val minutes = drive?.takeIf { !car.demo }?.let { ((it.end - it.start) / 60_000).toInt() }
        return listOfNotNull(
            text(R.string.unit_km, (distance ?: 0.0).roundToInt()),
            minutes?.let { if (it < 60) text(R.string.unit_minutes, it) else text(R.string.unit_hours, it / 60, it % 60) },
        ).joinToString(" · ")
    }

    private fun use(): String {
        val car = live.snapshots.value
        val use = if (car.demo) car.current(Signal.CONSUMPTION) else drive?.consumption
        return if (use == null) text(R.string.gauge_use_later) else "≈ " + String.format(Locale.getDefault(), "%.1f", use) + " L/100 km"
    }

    // The replacement, setHeader, needs Car API 7. These work in every car.
    @Suppress("DEPRECATION")
    override fun onGetTemplate(): Template {
        val glance = show().single()
        val pane = Pane.Builder().setImage(CarIcon.Builder(IconCompat.createWithBitmap(glance.panel.draw())).build())
        for (line in glance.rows) {
            val color = if (glance.alert && line.icon == R.drawable.ic_alert) CarColor.YELLOW else CANOPY
            pane.addRow(Row.Builder().setTitle(line.title).apply { line.texts.forEach { addText(it) } }.setImage(icon(line.icon!!, color)).build())
        }
        val title = text(R.string.gauges_title)
        return PaneTemplate.Builder(pane.build()).setHeaderAction(Action.BACK)
            .setTitle(if (live.snapshots.value.demo) text(R.string.vehicle_demo, title) else title)
            .build()
    }

    private companion object {
        const val NOTHING = "–"

        /** The blue of the panel. By day the host may take the second, which is dark enough for a light background. */
        val CANOPY = CarColor.createCustom(0xFF5CC8E8.toInt(), 0xFF00617A.toInt())
    }
}
