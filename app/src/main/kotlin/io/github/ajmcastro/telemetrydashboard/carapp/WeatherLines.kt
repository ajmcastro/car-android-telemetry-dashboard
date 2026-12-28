package io.github.ajmcastro.telemetrydashboard.carapp

import android.content.Context
import io.github.ajmcastro.telemetrydashboard.R
import io.github.ajmcastro.telemetrydashboard.domain.weather.Sky
import io.github.ajmcastro.telemetrydashboard.domain.weather.Slot
import io.github.ajmcastro.telemetrydashboard.domain.weather.WeatherReport
import io.github.ajmcastro.telemetrydashboard.domain.weather.WeatherState
import kotlin.math.roundToInt

/** The weather here and now in one line, and where it comes from in a second one. Open-Meteo asks to be named beside it. */
fun weatherLines(context: Context, report: WeatherReport, now: Long): List<String> {
    val slot = report.here?.at(now)
    val fetchedAt = report.fetchedAt
    if (slot == null || fetchedAt == null) {
        val text = context.getString(
            when (report.state) {
                WeatherState.NOT_ALLOWED -> R.string.weather_not_allowed
                WeatherState.LOCATION_OFF -> R.string.weather_location_off
                WeatherState.NO_POSITION -> R.string.weather_no_position
                WeatherState.OFFLINE -> R.string.weather_offline
                WeatherState.LOADING, WeatherState.READY -> R.string.weather_loading
            },
        )
        return listOf(if (report.demo) context.getString(R.string.vehicle_demo, text) else text)
    }
    val values = slotLine(context, slot, report.demo).orEmpty()
    if (report.demo) return listOf(values)
    val minutes = ((now - fetchedAt) / 60_000).toInt().coerceAtLeast(0)
    val age = when {
        minutes >= 120 -> context.getString(R.string.weather_age_hours, minutes / 60)
        minutes >= FRESH || report.state == WeatherState.OFFLINE -> context.getString(R.string.weather_age_minutes, minutes)
        else -> null
    }
    return listOf(values, listOfNotNull(age, context.getString(R.string.weather_credit)).joinToString(" · "))
}

/** One stretch of time in one line. Null if nothing is known about it. */
fun slotLine(context: Context, slot: Slot?, demo: Boolean): String? {
    if (slot == null) return null
    val values = listOfNotNull(
        slot.temperature?.let { context.getString(R.string.unit_temperature, it.roundToInt()) },
        slot.label?.let { context.getString(it) },
        slot.gusts?.takeIf { it >= NOTABLE_GUSTS }?.let { context.getString(R.string.weather_gusts, it.roundToInt()) },
    ).joinToString(" · ").ifEmpty { return null }
    return if (demo) context.getString(R.string.vehicle_demo, values) else values
}

private const val NOTABLE_GUSTS = 40.0 // km/h

/** Minutes. A little more than between two refreshes. */
private const val FRESH = 20

val Slot.label
    get() = when (sky) {
        null -> null
        Sky.CLEAR -> R.string.sky_clear
        Sky.PARTLY_CLOUDY -> R.string.sky_partly_cloudy
        Sky.CLOUDY -> R.string.sky_cloudy
        Sky.FOG -> if (mist) R.string.sky_mist else R.string.sky_fog
        Sky.DRIZZLE -> R.string.sky_drizzle
        Sky.RAIN -> R.string.sky_rain
        Sky.HEAVY_RAIN -> R.string.sky_heavy_rain
        Sky.FREEZING_RAIN -> R.string.sky_freezing_rain
        Sky.SNOW -> R.string.sky_snow
        Sky.THUNDERSTORM -> R.string.sky_thunderstorm
    }

val Slot?.icon
    get() = when (this?.sky) {
        null -> R.drawable.ic_quiet
        Sky.CLEAR -> if (day == false) R.drawable.ic_moon else R.drawable.ic_sun
        Sky.PARTLY_CLOUDY, Sky.CLOUDY -> R.drawable.ic_cloud
        Sky.FOG -> R.drawable.ic_fog
        Sky.DRIZZLE, Sky.RAIN, Sky.HEAVY_RAIN -> R.drawable.ic_rain
        Sky.FREEZING_RAIN, Sky.SNOW -> R.drawable.ic_snow
        Sky.THUNDERSTORM -> R.drawable.ic_thunder
    }
