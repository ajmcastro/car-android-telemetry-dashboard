package io.github.ajmcastro.telemetrydashboard.carapp

import android.content.Context
import io.github.ajmcastro.telemetrydashboard.R
import io.github.ajmcastro.telemetrydashboard.domain.model.Connection
import io.github.ajmcastro.telemetrydashboard.domain.model.Signal
import io.github.ajmcastro.telemetrydashboard.domain.model.TelemetrySnapshot
import kotlin.math.roundToInt

/** The car in one line. Only values that still hold; whole numbers, so that it changes only when it matters. */
fun vehicleLine(context: Context, now: TelemetrySnapshot): String {
    val values = listOfNotNull(
        now.current(Signal.SPEED)?.let { context.getString(R.string.vehicle_speed, it.roundToInt()) },
        now.current(Signal.OUTSIDE_TEMPERATURE)?.let { context.getString(R.string.vehicle_outside, it.roundToInt()) },
        now.current(Signal.FUEL)?.let { context.getString(R.string.vehicle_fuel, it.roundToInt()) },
        now.current(Signal.RANGE)?.let { context.getString(R.string.vehicle_range, it.roundToInt()) },
    )
    val text = when {
        values.isNotEmpty() -> values.joinToString(" · ")
        now.readings.isNotEmpty() -> context.getString(R.string.vehicle_lost)
        now.connection == Connection.NOT_ALLOWED -> context.getString(R.string.vehicle_not_allowed)
        now.connection == Connection.UNAVAILABLE -> context.getString(R.string.vehicle_unavailable)
        else -> context.getString(R.string.vehicle_connecting)
    }
    return if (now.demo) context.getString(R.string.vehicle_demo, text) else text
}
