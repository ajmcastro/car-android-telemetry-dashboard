package io.github.ajmcastro.telemetrydashboard.domain.insights

import io.github.ajmcastro.telemetrydashboard.domain.model.Signal
import io.github.ajmcastro.telemetrydashboard.domain.model.TelemetrySnapshot
import io.github.ajmcastro.telemetrydashboard.domain.weather.Sky
import io.github.ajmcastro.telemetrydashboard.domain.weather.Slot
import io.github.ajmcastro.telemetrydashboard.domain.weather.WeatherReport
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** What a rule finds at one moment. */
internal sealed interface Verdict {
    /** The condition holds. */
    data class Yes(val insight: Insight) : Verdict

    /** Between the two thresholds: enough to keep an alert, not enough to raise one. */
    data class Still(val insight: Insight) : Verdict
    data object No : Verdict

    /** An input is missing or old. */
    data object Unknown : Verdict
}

/** One moment on the way: 0 minutes is here and now. */
internal class Outlook(val minutes: Int, val slot: Slot)

/** Everything the rules may look at. */
internal class Situation(val car: TelemetrySnapshot, report: WeatherReport, now: Long) {
    val heading = report.heading

    /** Here first, then along the way. Empty if there is no forecast that can be trusted. */
    val road: List<Outlook> = if (report.fetchedAt == null || now - report.fetchedAt !in 0..Thresholds.FORECAST_AGE) emptyList() else {
        val here = report.here?.at(now)
        if (here == null) emptyList() else listOf(Outlook(0, here)) +
            // Straight on may lead out to sea. Its weather is not that of any road.
            report.ahead.filter { !it.forecast.water }.mapNotNull { point -> point.forecast.at(now + point.minutes * 60_000L)?.let { Outlook(point.minutes, it) } }
    }
}

/** When a rule begins and, with the second of a pair, when it ends again. Starting values, to be tuned with real drives. */
object Thresholds {
    const val FORECAST_AGE = 60 * 60_000L

    const val ICE = 3.0 // °C
    const val ICE_END = 4.0
    const val DAMP_HUMIDITY = 90.0 // %
    const val DAMP_DEW_POINT = 1.0 // °C between temperature and dew point
    const val WET = 0.1 // mm/h

    const val RAIN = 7.6 // mm/h, usually called heavy
    const val RAIN_END = 5.0
    const val SNOW = 0.5 // cm/h
    const val SNOW_END = 0.2
    const val GUSTS = 60.0 // km/h
    const val GUSTS_END = 50.0
    const val FOG = 1000.0 // m
    const val FOG_END = 1500.0

    const val FUEL = 10.0 // %
    const val FUEL_END = 13.0
}

internal enum class Rule(val kind: InsightKind, val holds: Long, val judge: (Situation) -> Verdict) {
    ICE(InsightKind.ICE, 30_000, ::ice),
    HEAVY_RAIN(InsightKind.HEAVY_RAIN, 0, { it.along(InsightKind.HEAVY_RAIN, Slot::rain, Thresholds.RAIN, Thresholds.RAIN_END) }),
    SNOW(InsightKind.SNOW, 0, { it.along(InsightKind.SNOW, Slot::snow, Thresholds.SNOW, Thresholds.SNOW_END) }),
    FOG(InsightKind.FOG, 0, ::fog),
    GUSTS(InsightKind.GUSTS, 0, ::gusts),
    LOW_FUEL(InsightKind.LOW_FUEL, 60_000, ::lowFuel),
    DATA_LOST(InsightKind.DATA_LOST, 0, ::dataLost),
}

private val Slot.rain get() = precipitation?.let { if (sky == Sky.SNOW) 0.0 else it }

/** The first point on the way where the value is high enough. */
private fun Situation.along(kind: InsightKind, value: (Slot) -> Double?, start: Double, end: Double): Verdict {
    val known = road.mapNotNull { at -> value(at.slot)?.let { at.minutes to it } }
    fun first(limit: Double) = known.firstOrNull { it.second >= limit }?.let { Insight(kind, it.second, it.first) }
    first(start)?.let { return Verdict.Yes(it) }
    first(end)?.let { return Verdict.Still(it) }
    return if (known.isEmpty()) Verdict.Unknown else Verdict.No
}

private fun ice(now: Situation): Verdict {
    now.road.firstOrNull { it.slot.sky == Sky.FREEZING_RAIN }
        ?.let { return Verdict.Yes(Insight(InsightKind.ICE, it.slot.temperature, it.minutes)) }
    val here = now.road.firstOrNull()?.slot
    // The car measures where the road is. The forecast is the second choice.
    val outside = now.car.current(Signal.OUTSIDE_TEMPERATURE) ?: here?.temperature ?: return Verdict.Unknown
    if (outside > Thresholds.ICE_END) return Verdict.No
    if (here == null) return Verdict.Unknown
    val insight = Insight(InsightKind.ICE, outside)
    val damp = (here.humidity ?: 0.0) >= Thresholds.DAMP_HUMIDITY &&
        here.temperature != null && here.dewPoint != null && here.temperature - here.dewPoint <= Thresholds.DAMP_DEW_POINT
    val wet = damp || (here.precipitation ?: 0.0) >= Thresholds.WET || (here.snow ?: 0.0) > 0
    return when {
        wet && outside <= Thresholds.ICE -> Verdict.Yes(insight)
        wet -> Verdict.Still(insight)
        here.precipitation == null && here.humidity == null -> Verdict.Unknown
        else -> Verdict.No
    }
}

private fun fog(now: Situation): Verdict {
    // Not every region has a forecast of visibility. The weather code then has to do.
    val known = now.road.filter { it.slot.visibility != null || it.slot.sky != null }
    fun first(limit: Double) = known.firstOrNull { (it.slot.visibility ?: if (it.slot.sky == Sky.FOG) 0.0 else limit) < limit }
        ?.let { Insight(InsightKind.FOG, it.slot.visibility, it.minutes) }
    first(Thresholds.FOG)?.let { return Verdict.Yes(it) }
    first(Thresholds.FOG_END)?.let { return Verdict.Still(it) }
    return if (known.isEmpty()) Verdict.Unknown else Verdict.No
}

private fun gusts(now: Situation): Verdict {
    fun Insight.sideways(): Insight {
        val from = now.road.first { it.minutes == minutes }.slot.windFrom
        // Within about 45 degrees of straight across.
        val across = from != null && now.heading != null && abs(sin((from - now.heading) * PI / 180)) >= 0.7
        return copy(crosswind = across)
    }
    return when (val found = now.along(InsightKind.GUSTS, Slot::gusts, Thresholds.GUSTS, Thresholds.GUSTS_END)) {
        is Verdict.Yes -> Verdict.Yes(found.insight.sideways())
        is Verdict.Still -> Verdict.Still(found.insight.sideways())
        else -> found
    }
}

private fun lowFuel(now: Situation): Verdict {
    val percent = now.car.current(Signal.FUEL_PERCENT) ?: return Verdict.Unknown
    val insight = Insight(InsightKind.LOW_FUEL, percent)
    return when {
        percent <= Thresholds.FUEL -> Verdict.Yes(insight)
        percent <= Thresholds.FUEL_END -> Verdict.Still(insight)
        else -> Verdict.No
    }
}

/** Slow values count as old after 15 seconds, so by then the car has been silent for that long. */
private fun dataLost(now: Situation): Verdict = when {
    now.car.readings.isEmpty() -> Verdict.Unknown // Never connected: another message says so.
    now.car.readings[Signal.IGNITION]?.value == 0.0 -> Verdict.No // A sleeping car is silent.
    now.car.readings.keys.all { now.car.current(it) == null } -> Verdict.Yes(Insight(InsightKind.DATA_LOST))
    else -> Verdict.No
}
