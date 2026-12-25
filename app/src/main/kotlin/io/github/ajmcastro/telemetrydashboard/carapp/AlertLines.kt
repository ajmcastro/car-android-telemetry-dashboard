package io.github.ajmcastro.telemetrydashboard.carapp

import android.content.Context
import io.github.ajmcastro.telemetrydashboard.R
import io.github.ajmcastro.telemetrydashboard.domain.insights.Insight
import io.github.ajmcastro.telemetrydashboard.domain.insights.InsightKind
import io.github.ajmcastro.telemetrydashboard.domain.insights.Insights
import kotlin.math.roundToInt

/** The most important alert with its value, and what to do. Never claims that all is fine while something is unknown. */
fun alertLines(context: Context, insights: Insights): List<String> {
    val first = insights.active.firstOrNull()
        ?: return listOf(context.getString(if (insights.unchecked.isEmpty()) R.string.alert_none else R.string.alert_unchecked))
    val what = listOfNotNull(first.title(context), first.measured(context)).joinToString(" · ")
    val others = insights.active.size - 1
    return listOf(
        if (others > 0) context.getString(R.string.alert_more, what, others) else what,
        context.getString(first.action),
    )
}

/** At most eight words. */
fun Insight.title(context: Context): String {
    val name = context.getString(if (crosswind) R.string.alert_crosswind else kind.label)
    return if (minutes > 0) context.getString(R.string.alert_ahead, name, minutes) else name
}

fun Insight.whenAhead(context: Context): String =
    if (minutes > 0) context.getString(R.string.alert_in, minutes) else context.getString(R.string.alert_now)

val InsightKind.label
    get() = when (this) {
        InsightKind.ICE -> R.string.alert_ice
        InsightKind.HEAVY_RAIN -> R.string.alert_rain
        InsightKind.SNOW -> R.string.alert_snow
        InsightKind.FOG -> R.string.alert_fog
        InsightKind.GUSTS -> R.string.alert_gusts
        InsightKind.LOW_FUEL -> R.string.alert_fuel
        InsightKind.DATA_LOST -> R.string.alert_data
    }

fun Insight.measured(context: Context): String? = value?.let {
    when (kind) {
        InsightKind.ICE -> context.getString(R.string.unit_temperature, it.roundToInt())
        InsightKind.HEAVY_RAIN -> context.getString(R.string.unit_rain, it.roundToInt())
        InsightKind.SNOW -> context.getString(R.string.unit_snow, it)
        InsightKind.FOG -> context.getString(R.string.unit_visibility, (it / 100).roundToInt() * 100)
        InsightKind.GUSTS -> context.getString(R.string.unit_gusts, it.roundToInt())
        InsightKind.LOW_FUEL -> context.getString(R.string.unit_percent, it.roundToInt())
        InsightKind.DATA_LOST -> null
    }
}

/** For something still ahead, it is too early for the advice itself. */
val Insight.action get() = if (minutes > 0) R.string.alert_ahead_action else kind.action

private val InsightKind.action
    get() = when (this) {
        InsightKind.ICE -> R.string.alert_ice_action
        InsightKind.HEAVY_RAIN -> R.string.alert_rain_action
        InsightKind.SNOW -> R.string.alert_snow_action
        InsightKind.FOG -> R.string.alert_fog_action
        InsightKind.GUSTS -> R.string.alert_gusts_action
        InsightKind.LOW_FUEL -> R.string.alert_fuel_action
        InsightKind.DATA_LOST -> R.string.alert_data_action
    }
