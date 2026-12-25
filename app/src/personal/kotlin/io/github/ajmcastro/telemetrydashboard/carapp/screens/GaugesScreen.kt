package io.github.ajmcastro.telemetrydashboard.carapp.screens

import androidx.car.app.CarContext
import androidx.car.app.model.Action
import androidx.car.app.model.CarColor
import androidx.car.app.model.GridItem
import androidx.car.app.model.GridTemplate
import androidx.car.app.model.ItemList
import androidx.car.app.model.Template
import io.github.ajmcastro.telemetrydashboard.R
import io.github.ajmcastro.telemetrydashboard.carapp.CarAppHost
import io.github.ajmcastro.telemetrydashboard.data.history.History
import io.github.ajmcastro.telemetrydashboard.domain.insights.InsightKind
import io.github.ajmcastro.telemetrydashboard.domain.model.Selector
import io.github.ajmcastro.telemetrydashboard.domain.model.Signal
import io.github.ajmcastro.telemetrydashboard.domain.trips.Trip
import io.github.ajmcastro.telemetrydashboard.domain.trips.TripRecorder
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale
import kotlin.math.roundToInt

/** One tile: a drawn number, with what it means around it. */
data class Tile(val title: String, val text: String, val gauge: Gauge, val warning: Boolean = false)

/**
 * What the car says, large enough for a glance.
 *
 * Without the speed, and with whole numbers: the host holds back frequent updates.
 */
class GaugesScreen(
    carContext: CarContext, live: Live, private val trip: StateFlow<Trip?> = History.of(carContext).newest,
) : LiveScreen<Tile>(carContext, live) {
    /** Older hosts follow this. The one of the API 35 emulator shows a new grid every ten seconds at most, however often it is sent. */
    override val pace = 3_000L

    public override fun lines(): List<Tile> {
        val car = live.snapshots.value
        val missing = carContext.getString(R.string.value_missing)
        fun number(value: Double?) = value?.roundToInt()?.toString()
        fun tile(title: Int, value: String?, unit: String, scale: Gauge.Scale? = null, warning: Boolean = false) =
            Tile(carContext.getString(title), if (value == null) missing else unit, Gauge(value ?: NOTHING, scale.takeIf { value != null }), warning)

        val fuel = car.current(Signal.FUEL)
        val tank = car.current(Signal.FUEL_CAPACITY)
        val outside = car.current(Signal.OUTSIDE_TEMPERATURE)
        // Whole numbers here too: a changed gauge is a changed picture.
        val level = if (fuel == null || tank == null) null else Gauge.Scale(fuel.roundToInt() / tank.toFloat(), filled = true)
        val warmth = outside?.let { Gauge.Scale((it.roundToInt() - COLDEST) / (HOTTEST - COLDEST), filled = false) }

        // Trips don't record invented values, so a demo shows what its car adds up itself.
        val drive = trip.value?.takeIf { live.clock() - it.end <= TripRecorder.PAUSE }
        val distance = if (car.demo) car.current(Signal.DISTANCE) else drive?.distance
        val use = if (car.demo) car.current(Signal.CONSUMPTION) else drive?.consumption

        return listOf(
            tile(
                R.string.fuel_level, number(fuel),
                if (tank == null) carContext.getString(R.string.gauge_litres) else carContext.getString(R.string.gauge_of_litres, tank.roundToInt()),
                level, live.insights.value.active.any { it.kind == InsightKind.LOW_FUEL },
            ),
            tile(R.string.fuel_range, number(car.current(Signal.RANGE)), carContext.getString(R.string.gauge_km)),
            tile(R.string.outside, number(outside), carContext.getString(R.string.gauge_celsius), warmth),
            gear(car.current(Signal.SELECTOR)?.toInt()?.let(Selector.entries::getOrNull), car.current(Signal.GEAR)?.toInt(), missing),
            tile(R.string.trip_now, number(distance ?: 0.0), carContext.getString(R.string.gauge_km)),
            Tile(
                carContext.getString(R.string.trip_average),
                carContext.getString(if (use == null) R.string.gauge_use_later else R.string.gauge_use),
                Gauge(use?.let { "≈" + String.format(Locale.getDefault(), "%.1f", it) } ?: NOTHING),
            ),
        )
    }

    private fun gear(selector: Selector?, gear: Int?, missing: String): Tile {
        val (sign, words) = when {
            selector == Selector.PARK -> "P" to R.string.gear_park
            selector == Selector.REVERSE || gear == -1 -> "R" to R.string.gear_reverse
            selector == Selector.NEUTRAL -> "N" to R.string.gear_neutral
            gear != null && gear > 0 -> "$gear" to R.string.gear_drive
            selector == Selector.DRIVE -> "D" to R.string.gear_drive
            else -> NOTHING to null
        }
        return Tile(carContext.getString(R.string.gauge_gear), words?.let(carContext::getString) ?: missing, Gauge(sign))
    }

    // The replacement, setHeader, needs Car API 7. These work in every car.
    @Suppress("DEPRECATION")
    override fun onGetTemplate(): Template {
        val tiles = ItemList.Builder()
        for (tile in show()) {
            val color = if (tile.warning) CarColor.YELLOW else CarColor.DEFAULT
            tiles.addItem(
                GridItem.Builder().setTitle(tile.title).setText(tile.text)
                    .setImage(icon(tile.gauge.draw(), color), GridItem.IMAGE_TYPE_ICON).build(),
            )
        }
        val title = carContext.getString(R.string.gauges_title)
        return GridTemplate.Builder().setSingleList(tiles.build()).setHeaderAction(Action.BACK)
            .setTitle(if (live.snapshots.value.demo) carContext.getString(R.string.vehicle_demo, title) else title)
            .apply { if ((CarAppHost.apiLevel ?: 1) >= 7) setItemSize(GridTemplate.ITEM_SIZE_LARGE) }
            .build()
    }

    private companion object {
        const val NOTHING = "–"

        // The ends of the scale for the outside temperature.
        const val COLDEST = -20f
        const val HOTTEST = 45f
    }
}
