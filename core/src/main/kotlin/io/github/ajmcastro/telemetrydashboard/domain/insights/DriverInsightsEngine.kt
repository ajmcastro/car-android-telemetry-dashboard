package io.github.ajmcastro.telemetrydashboard.domain.insights

import io.github.ajmcastro.telemetrydashboard.domain.model.TelemetrySnapshot
import io.github.ajmcastro.telemetrydashboard.domain.weather.WeatherReport

/**
 * Turns values into the few things a driver should know.
 *
 * Every rule goes the same way: its condition has to hold for a while, then the alert is raised; it ends at another
 * threshold than it began, and then the rule stays quiet for a while. A missing value never raises an alert.
 *
 * Not thread-safe: one coroutine owns it.
 */
class DriverInsightsEngine {
    private class Memory(var since: Long? = null, var active: Insight? = null, var lastSeen: Long = 0, var quietUntil: Long = 0)

    private val memory = Rule.entries.associateWith { Memory() }

    /**
     * @param elapsed milliseconds on a clock that never jumps, for how long something holds.
     * @param now milliseconds since 1970, to find the right moment in the forecast.
     */
    fun update(elapsed: Long, now: Long, car: TelemetrySnapshot, weather: WeatherReport): Insights {
        // Invented and real values are never judged together.
        val situation = Situation(car, if (weather.demo == car.demo) weather else WeatherReport(), now)
        val unchecked = mutableSetOf<InsightKind>()
        for ((rule, past) in memory) {
            val verdict = rule.judge(situation)
            if (verdict == Verdict.Unknown) unchecked += rule.kind
            past.follow(verdict, rule.holds, elapsed)
        }
        return Insights(memory.values.mapNotNull { it.active }.sortedWith(compareBy({ -it.level.ordinal }, { it.kind })), unchecked)
    }

    private fun Memory.follow(verdict: Verdict, holds: Long, now: Long) {
        when (verdict) {
            is Verdict.Yes -> {
                val start = since ?: now.also { since = it }
                if (active != null || (now - start >= holds && now >= quietUntil)) {
                    active = verdict.insight
                    lastSeen = now
                }
            }
            is Verdict.Still -> {
                since = null
                if (active != null) {
                    active = verdict.insight
                    lastSeen = now
                }
            }
            Verdict.No -> {
                since = null
                if (active != null) end(now)
            }
            Verdict.Unknown -> {
                since = null
                // A short gap doesn't make an alert flicker, but it can't live on without its value.
                if (active != null && now - lastSeen > GAP) end(now)
            }
        }
    }

    private fun Memory.end(now: Long) {
        active = null
        quietUntil = now + QUIET
    }

    private companion object {
        const val GAP = 60_000L
        const val QUIET = 5 * 60_000L
    }
}
