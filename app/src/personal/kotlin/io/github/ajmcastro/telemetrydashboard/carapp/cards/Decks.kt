package io.github.ajmcastro.telemetrydashboard.carapp.cards

import android.content.Context
import android.text.format.DateFormat
import io.github.ajmcastro.telemetrydashboard.R
import io.github.ajmcastro.telemetrydashboard.carapp.cards.Card.Companion.NOTHING
import io.github.ajmcastro.telemetrydashboard.carapp.label
import io.github.ajmcastro.telemetrydashboard.carapp.screens.Live
import io.github.ajmcastro.telemetrydashboard.carapp.title
import io.github.ajmcastro.telemetrydashboard.carapp.weatherLines
import io.github.ajmcastro.telemetrydashboard.carapp.whenAhead
import io.github.ajmcastro.telemetrydashboard.data.history.Track
import io.github.ajmcastro.telemetrydashboard.domain.insights.InsightKind
import io.github.ajmcastro.telemetrydashboard.domain.insights.Thresholds
import io.github.ajmcastro.telemetrydashboard.domain.model.Selector
import io.github.ajmcastro.telemetrydashboard.domain.model.Signal
import io.github.ajmcastro.telemetrydashboard.domain.trips.FuelUse
import io.github.ajmcastro.telemetrydashboard.domain.trips.Trip
import io.github.ajmcastro.telemetrydashboard.domain.trips.TripPoint
import io.github.ajmcastro.telemetrydashboard.domain.trips.TripRecorder
import io.github.ajmcastro.telemetrydashboard.domain.weather.Forecast
import io.github.ajmcastro.telemetrydashboard.domain.weather.Place
import io.github.ajmcastro.telemetrydashboard.domain.weather.Sky
import io.github.ajmcastro.telemetrydashboard.domain.weather.Slot
import java.util.Date
import java.util.Locale
import kotlin.math.floor
import kotlin.math.roundToInt

/** Cards that belong together. The host shows them in one row, and leaves out what has no room: the most important come first. */
data class Section(val title: String, val cards: List<Card>)

/**
 * What stands on the cards, page by page. Whole numbers wherever they do: the host holds back frequent updates.
 *
 * Every page has two rows of at most seven, which is what the Mazda has room for: an eighth card would need a row of its own. While driving, the host shows the first six cards only, so those have to say all that matters.
 */
class Decks(private val context: Context, private val live: Live) {
    private val car get() = live.snapshots.value
    private val weather get() = live.weather.value
    private val now get() = live.clock()

    private fun text(id: Int, vararg values: Any) = context.getString(id, *values)
    private fun decimal(value: Double) = String.format(Locale.getDefault(), "%.1f", value)
    private fun Slot?.rain() = this?.precipitation?.let { if (sky == Sky.SNOW) 0.0 else it }

    // The car

    fun gauges(track: Track) = listOf(
        Section(
            text(R.string.deck_car),
            listOf(fuel(), range(), gear(), outside(), trip(track), alerts(), rainSoon(weather.here)),
        ),
        Section(text(R.string.deck_drive), drive(track) + heading() + road().last().let { it.copy(art = (it.art as Art.Weather).copy(curve = null)) }),
    )

    private fun fuel(): Card {
        val fuel = car.current(Signal.FUEL)?.roundToInt()
        val tank = car.current(Signal.FUEL_CAPACITY)
        return Card(
            text(R.string.fuel_level),
            Art.Dial(if (fuel == null || tank == null) null else fuel / tank.toFloat(), (Thresholds.FUEL / 100).toFloat()), Tone.CAR, fuel?.toString() ?: NOTHING,
            text(R.string.gauge_litres), if (tank == null) "" else text(R.string.gauge_of_litres, tank.roundToInt()), active(InsightKind.LOW_FUEL) != null,
        )
    }

    private fun range(): Card {
        val range = car.current(Signal.RANGE)
        val part = car.current(Signal.FUEL_PERCENT)?.takeIf { it > Thresholds.FUEL }
        // As far as the car itself expects, less what is left when the alert comes.
        val before = if (range == null || part == null) null else (range * (1 - Thresholds.FUEL / part) / 10).toInt() * 10
        return Card(
            text(R.string.fuel_range), Art.Dial(range?.let { (it.roundToInt() / FAR).toFloat() }), Tone.CAR, range?.roundToInt()?.toString() ?: NOTHING, text(R.string.gauge_km),
            before?.let { text(R.string.card_before_low, it) }.orEmpty(), active(InsightKind.LOW_FUEL) != null,
        )
    }

    private fun gear(): Card {
        val selector = car.current(Signal.SELECTOR)?.toInt()?.let(Selector.entries::getOrNull)
        val gear = car.current(Signal.GEAR)?.toInt()
        val lever = selector ?: when {
            gear == null || gear == 0 -> null
            gear < 0 -> Selector.REVERSE
            else -> Selector.DRIVE
        }
        val sign = when {
            lever == Selector.DRIVE && gear != null && gear > 0 -> "$gear"
            lever == null -> NOTHING
            else -> lever.name.take(1)
        }
        return Card(text(R.string.gauge_gear), Art.Gear(lever?.ordinal), Tone.CAR, sign)
    }

    private fun outside() = temperature(car.outside?.toDouble(), text(R.string.outside), car.outside?.toString(), active(InsightKind.ICE)?.minutes == 0)

    private fun temperature(celsius: Double?, name: String, number: String?, warning: Boolean, note: String = "") =
        Card(name, Art.Scale(celsius?.let(::warmth), warmth(Thresholds.ICE), warm = true), Tone.HEAT, number ?: NOTHING, "°C", note, warning)

    private fun alerts(): Card {
        val insights = live.insights.value
        val first = insights.active.firstOrNull()
        val more = insights.active.size - 1
        return Card(
            text(R.string.now_alerts_title), Art.Notice(if (first != null) false else if (insights.unchecked.isEmpty()) true else null), Tone.WIND,
            note = when {
                first == null -> text(if (insights.unchecked.isEmpty()) R.string.alert_none else R.string.alert_unchecked)
                more > 0 -> text(R.string.alert_more, first.title(context), more)
                else -> first.title(context)
            },
            warning = first != null,
        )
    }

    private fun heading(): Card {
        // In steps, or every bend would be a new picture.
        val heading = weather.heading?.let { (it / 15).roundToInt() * 15 % 360 }
        return Card(text(R.string.card_heading), Art.Compass(heading), Tone.CAR, heading?.let { cardinal(it.toDouble()) } ?: NOTHING)
    }

    private fun current(track: Track) = track.trip?.takeIf { now - it.end <= TripRecorder.PAUSE }

    private fun minutes(trip: Trip?) = trip?.let { ((it.end - it.start) / 60_000).toInt() } ?: 0

    /** The drive in one card: how far, how long, and how it went. */
    private fun trip(track: Track): Card {
        val trip = current(track)
        val minutes = minutes(trip)
        return Card(
            text(R.string.trip_now), Art.Trace(trace(if (trip == null) emptyList() else track.points) { it.speed }.scaled(0.0)), Tone.AIR,
            "${(trip?.distance ?: 0.0).roundToInt()}", text(R.string.gauge_km),
            if (minutes < 60) text(R.string.unit_minutes, minutes) else text(R.string.unit_hours, minutes / 60, minutes % 60),
        )
    }

    private fun drive(track: Track): List<Card> {
        val trip = current(track)
        val points = if (trip == null) emptyList() else track.points
        val minutes = minutes(trip)
        val moving = trip?.let { (it.movingMillis / 60_000).toInt() } ?: 0
        val use = track.use
        val per100 = if (car.demo) car.current(Signal.CONSUMPTION) else use.per100
        val outside = trace(points) { it.outside }
        val fuel = trace(points) { it.fuel }
        val drop = trip?.fuelDrop?.let { it * track.scale }
        return listOf(
            Card(
                text(R.string.fuel_consumption),
                Art.Dial(((per100 ?: 0.0) / 15).toFloat().takeIf { per100 != null } ?: (use.distance / FuelUse.MIN_DISTANCE).coerceAtMost(1.0).toFloat()), Tone.CAR,
                per100?.let(::decimal) ?: "${use.distance.toInt()}", if (per100 != null) "L/100 km" else text(R.string.gauge_km),
                if (per100 == null) text(R.string.card_use_later, FuelUse.MIN_DISTANCE.toInt()) else text(R.string.card_use_about, use.distance.roundToInt()),
            ),
            Card(
                text(R.string.card_average_speed), Art.Trace(trace(points) { it.speed }.scaled(0.0)), Tone.AIR,
                trip?.averageSpeed?.roundToInt()?.toString() ?: NOTHING, "km/h", text(R.string.card_without_stops),
            ),
            Card(
                text(R.string.card_time), Art.Dial(if (minutes == 0) null else moving / minutes.toFloat()), Tone.WIND,
                if (minutes < 60) "$minutes" else "${minutes / 60}:${"%02d".format(minutes % 60)}", if (minutes < 60) "min" else "h", text(R.string.card_moving, moving),
            ),
            Card(
                text(R.string.fuel_level), Art.Trace(fuel.scaled(least = 4.0)), Tone.CAR,
                drop?.let { "−" + decimal(it) } ?: NOTHING, "L", text(R.string.card_since_start),
            ),
            Card(
                text(R.string.outside), Art.Trace(outside.scaled(least = 6.0)), Tone.HEAT,
                outside.filterNotNull().let { all -> if (all.isEmpty()) NOTHING else span(all.min(), all.max()) }, "°C", text(R.string.card_since_start),
            ),
        )
    }

    // The weather

    fun hours(): List<Section> {
        val here = weather.here
        val slot = here?.at(now)
        val times = DateFormat.getTimeFormat(context)
        val hours = List(HOURS) { i ->
            val at = (now / HOUR + i + 1) * HOUR
            times.format(Date(at)) to here?.hours?.firstOrNull { at >= it.start && at < it.end }
        }
        val line = row(listOf(text(R.string.card_now) to slot) + hours)
        return listOf(
            Section(
                text(R.string.deck_soon),
                listOf(if (slot == null) reason() else line[0]) + line.subList(1, 4) +
                    listOf(rainSoon(here), wind(slot), visibility(slot, text(R.string.card_visibility))),
            ),
            Section(text(R.string.deck_hours), line.drop(4) + listOf(warmest(here), rainLater(here), gustsLater(here))),
        )
    }

    fun ahead(): List<Section> {
        val road = moments().map { it.second }
        val known = road.drop(1).any { it != null }
        fun along(name: Int, tone: Tone, unit: String, most: Double, mark: Double, value: (Slot) -> Double?): Card {
            val all = road.map { slot -> slot?.let(value) }
            val top = all.filterNotNull().maxOrNull()
            return Card(
                text(name), Art.Columns(all.map { it?.let { value -> (value / most).toFloat() } }, (mark / most).toFloat()), tone,
                top?.let { if (most < 20) decimal(it) else "${it.roundToInt()}" } ?: NOTHING, unit, text(R.string.card_most), top != null && top >= mark,
            )
        }
        val saved = Place.entries.filter { weather.places[it]?.at(now) != null }
        val lowest = road.filterNotNull().minByOrNull { it.visibility ?: Double.MAX_VALUE }
        val straight = road()
        return listOf(
            Section(
                text(R.string.deck_ahead),
                (
                    listOf(if (road[0] == null) reason() else straight[1], straight[2], straight[3]) +
                        along(R.string.alert_rain_short, Tone.RAIN, "mm/h", 10.0, Thresholds.RAIN) { it.rain() } +
                        saved.map { sky(name(it), weather.places[it]?.at(now)) } +
                        along(R.string.card_gusts, Tone.WIND, "km/h", 80.0, Thresholds.GUSTS) { it.gusts } +
                        visibility(lowest, text(R.string.card_visibility), if (known) text(R.string.card_least) else null) + heading()
                    ).take(WIDE),
            ),
            Section(
                text(R.string.places),
                Place.entries.flatMap(::place).let { cards ->
                    val here = weather.here
                    // Without places there is room for the next hours here.
                    if (cards.size > 4) cards else cards + listOf(warmest(here), rainLater(here), gustsLater(here)).map { it.copy(name = "${text(R.string.deck_here)} · ${it.name}") }
                },
            ),
        )
    }

    /** Here, and straight on in 10, 20 and 30 minutes. */
    private fun moments() = listOf(text(R.string.card_now) to weather.here?.at(now)) + listOf(10, 20, 30).map { minutes ->
        "+$minutes min" to weather.ahead.firstOrNull { it.minutes == minutes }?.takeIf { !it.forecast.water }?.forecast?.at(now + minutes * 60_000L)
    }

    private fun road(): List<Card> {
        val moments = moments()
        val why = text(if (weather.ahead.any { it.forecast.water }) R.string.ahead_water else R.string.card_ahead_none)
        return row(moments).mapIndexed { i, card -> if (i > 0 && moments[i].second == null) card.copy(note = why) else card }
    }

    private fun name(place: Place) = text(if (place == Place.HOME) R.string.place_home else R.string.place_work)

    private fun place(place: Place): List<Card> {
        val there = weather.places[place]?.takeIf { it.at(now) != null } ?: return listOf(Card(name(place), Art.Notice(null), Tone.CAR, note = text(R.string.card_place_none)))
        return listOf(warmest(there), rainLater(there), gustsLater(there)).map { it.copy(name = "${name(place)} · ${it.name}") }
    }

    // The rules

    fun rules(): List<Section> {
        val road = listOfNotNull(weather.here?.at(now)) + weather.ahead.filter { !it.forecast.water }.mapNotNull { it.forecast.at(now + it.minutes * 60_000L) }
        fun most(value: (Slot) -> Double?) = road.mapNotNull(value).maxOrNull()
        val outside = car.current(Signal.OUTSIDE_TEMPERATURE) ?: road.firstOrNull()?.temperature
        val hours = weather.here?.hours.orEmpty()
        fun later(name: Int, tone: Tone, unit: String, most: Double, mark: Double, low: Boolean = false, value: (Slot) -> Double?): Card {
            val all = hours.map(value)
            val known = all.filterNotNull()
            val worst = if (low) known.minOrNull() else known.maxOrNull()
            val bad = worst != null && if (low) worst < mark else worst >= mark
            return Card(
                text(name), Art.Columns(all.map { it?.let { value -> (value / most).toFloat() } }, (mark / most).toFloat()), tone,
                worst?.let { if (most < 20) decimal(it) else "${it.roundToInt()}" } ?: NOTHING, unit, text(if (low) R.string.card_least else R.string.card_most), bad,
            )
        }
        return listOf(
            Section(
                text(R.string.deck_road),
                listOf(
                    rule(InsightKind.ICE, outside, "°C", 1.0, Thresholds.ICE, Tone.HEAT) { "${floor(it).toInt()}" },
                    rule(InsightKind.HEAVY_RAIN, most { it.rain() }, "mm/h", 10.0, Thresholds.RAIN, Tone.RAIN, ::decimal),
                    rule(InsightKind.SNOW, most { it.snow }, "cm/h", 1.0, Thresholds.SNOW, Tone.AIR, ::decimal),
                    rule(InsightKind.FOG, road.mapNotNull { it.visibility }.minOrNull(), "km", VIEW, Thresholds.FOG, Tone.AIR, ::view),
                    rule(InsightKind.GUSTS, most { it.gusts }, "km/h", 80.0, Thresholds.GUSTS, Tone.WIND) { "${it.roundToInt()}" },
                    rule(InsightKind.LOW_FUEL, car.current(Signal.FUEL_PERCENT), "%", 100.0, Thresholds.FUEL, Tone.CAR) { "${it.roundToInt()}" },
                    wind(weather.here?.at(now)),
                ),
            ),
            Section(
                text(R.string.deck_later),
                listOf(
                    rainSoon(weather.here), temperatureLater(hours), later(R.string.alert_rain_short, Tone.RAIN, "mm/h", 10.0, Thresholds.RAIN) { it.rain() },
                    later(R.string.alert_snow, Tone.AIR, "cm/h", 1.0, Thresholds.SNOW) { it.snow },
                    hours.mapNotNull { it.visibility }.minOrNull().let { worst ->
                        Card(
                            text(R.string.card_visibility), Art.Columns(hours.map { it.visibility?.let { metres -> (metres / VIEW).toFloat() } }, (Thresholds.FOG / VIEW).toFloat()),
                            Tone.AIR, worst?.let(::view) ?: NOTHING, "km", text(R.string.card_least), worst != null && worst < Thresholds.FOG,
                        )
                    },
                    later(R.string.card_gusts, Tone.WIND, "km/h", 80.0, Thresholds.GUSTS) { it.gusts }, later(R.string.card_humidity, Tone.RAIN, "%", 100.0, Thresholds.DAMP_HUMIDITY) { it.humidity }.copy(warning = false),
                ),
            ),
        )
    }

    /** @param full the value at the end of the scale. */
    private fun rule(kind: InsightKind, value: Double?, unit: String, full: Double, limit: Double, tone: Tone, show: (Double) -> String): Card {
        val alert = active(kind)
        // The value that raised the alert may be a little older than the newest one.
        val shown = alert?.value ?: value
        val warm = kind == InsightKind.ICE
        return Card(
            text(kind.label), Art.Scale(shown?.let { if (warm) warmth(it) else (it / full).toFloat() }, if (warm) warmth(limit) else (limit / full).toFloat(), warm), tone,
            shown?.let(show) ?: NOTHING, unit,
            when {
                alert != null -> if (alert.minutes > 0) text(R.string.card_in, alert.minutes) else alert.whenAhead(context)
                kind in live.insights.value.unchecked -> text(R.string.card_unknown)
                else -> text(R.string.alert_no)
            },
            alert != null,
        )
    }

    private fun temperatureLater(hours: List<Slot>): Card {
        val all = hours.map { it.temperature }
        val known = all.filterNotNull()
        return Card(
            text(R.string.card_temperature), Art.Trace(all.map { it?.let { value -> warmth(value) } }, warmth(Thresholds.ICE)), Tone.HEAT,
            if (known.isEmpty()) NOTHING else span(known.min(), known.max()), "°C",
        )
    }

    // Shared cards

    private fun active(kind: InsightKind) = live.insights.value.active.firstOrNull { it.kind == kind }

    /** Why there is no weather. */
    private fun reason() = Card(text(R.string.now_weather_title), Art.Notice(null), Tone.RAIN, note = weatherLines(context, weather, now).first())

    private fun sky(name: String, slot: Slot?, curve: List<Float>? = null, celsius: List<Float> = emptyList()) = Card(
        name, Art.Weather(slot?.sky, slot?.day == false, curve, celsius), Tone.RAIN,
        slot?.temperature?.let { "${it.roundToInt()}°" } ?: NOTHING, note = slot?.label?.let { text(it) }.orEmpty(),
    )

    /** Moments side by side, with one line of temperature through all of them. */
    private fun row(slots: List<Pair<String, Slot?>>): List<Card> {
        val all = slots.map { it.second?.temperature?.roundToInt()?.toFloat() }
        val low = all.filterNotNull().minOrNull() ?: 0f
        val span = maxOf((all.filterNotNull().maxOrNull() ?: 0f) - low, 4f)
        return slots.mapIndexed { i, (name, slot) ->
            val here = all[i]
            val three = here?.let { listOf(((all.getOrNull(i - 1) ?: it) + it) / 2, it, ((all.getOrNull(i + 1) ?: it) + it) / 2) }
            sky(name, slot, three?.map { (it - low) / span }, three.orEmpty())
        }
    }

    private fun rainSoon(place: Forecast?): Card = rain(place?.quarters.orEmpty(), R.string.card_rain_soon) { most -> decimal(most) to "mm/h" }

    private fun rainLater(place: Forecast?): Card = place?.hours.orEmpty().let { hours -> rain(hours, R.string.card_rain_later) { decimal(hours.sumOf { it.rain() ?: 0.0 }) to "mm" } }

    private fun rain(slots: List<Slot>, name: Int, figure: (Double) -> Pair<String, String>): Card {
        val known = slots.mapNotNull { it.rain() }
        val most = known.maxOrNull()
        val (number, unit) = if (most == null) NOTHING to "" else figure(most)
        // A drizzle should still be seen, and a downpour fit.
        val top = maxOf(most ?: 0.0, 2.0)
        return Card(
            text(name), Art.Columns(slots.map { slot -> slot.rain()?.let { (it / top).toFloat() } }.ifEmpty { List(8) { null } }), Tone.RAIN, number, unit,
            if (most != null && most < Thresholds.WET) text(R.string.card_dry) else "",
        )
    }

    private fun gustsLater(place: Forecast?): Card {
        val all = place?.hours.orEmpty().map { it.gusts }
        val top = all.filterNotNull().maxOrNull()
        return Card(
            text(R.string.card_gusts_later), Art.Trace(all.map { it?.let { gusts -> (gusts.roundToInt() / 80f) } }, (Thresholds.GUSTS / 80).toFloat().takeIf { top != null && top > 45 }),
            Tone.WIND, top?.roundToInt()?.toString() ?: NOTHING, "km/h", text(R.string.card_most), top != null && top >= Thresholds.GUSTS,
        )
    }

    private fun warmest(place: Forecast?): Card {
        val all = place?.hours.orEmpty().map { it.temperature?.roundToInt()?.toDouble() }
        val known = all.filterNotNull()
        return Card(
            text(R.string.card_temperature_later), Art.Trace(all.scaled(least = 6.0)), Tone.HEAT, if (known.isEmpty()) NOTHING else span(known.min(), known.max()), "°C",
        )
    }

    private fun wind(slot: Slot?): Card {
        val from = slot?.windFrom
        val heading = weather.heading
        // Seen from the car where its direction is known, otherwise the north is at the top.
        val angle = from?.let { (((it - (heading ?: 0.0) + 360) % 360) / 15).roundToInt() * 15 % 360 }
        return Card(
            if (from == null) text(R.string.card_gusts) else if (heading == null) text(R.string.card_gusts_from, cardinal(from)) else text(side(angle!!)),
            Art.Wind(angle), Tone.WIND, slot?.gusts?.roundToInt()?.toString() ?: NOTHING, "km/h", warning = (slot?.gusts ?: 0.0) >= Thresholds.GUSTS,
        )
    }

    private fun side(angle: Int) = when (angle) {
        in 45..135 -> R.string.card_gusts_right
        in 136..224 -> R.string.card_gusts_behind
        in 225..315 -> R.string.card_gusts_left
        else -> R.string.card_gusts_front
    }

    private fun visibility(slot: Slot?, name: String, note: String? = null): Card {
        val metres = slot?.visibility
        return Card(
            name, Art.Scale(metres?.let { (it / VIEW).toFloat() }, (Thresholds.FOG / VIEW).toFloat()), Tone.AIR, metres?.let(::view) ?: NOTHING, "km",
            note ?: slot?.label?.takeIf { slot.sky == Sky.FOG }?.let { text(it) }.orEmpty(), metres != null && metres < Thresholds.FOG,
        )
    }

    private fun view(metres: Double) = if (metres < 10_000) decimal(metres / 1000) else "${(metres / 1000).roundToInt()}"

    private fun cardinal(degrees: Double) = context.resources.getStringArray(R.array.cardinals)[(degrees / 45).roundToInt() % 8]

    private fun span(low: Double, high: Double) = low.roundToInt().let { from -> high.roundToInt().let { to -> if (from == to) "$from" else "$from–$to" } }

    // Lines

    private fun trace(points: List<TripPoint>, value: (TripPoint) -> Double?): List<Double?> {
        if (points.size < 2) return emptyList()
        val start = points.first().time
        val step = maxOf(1.0, (points.last().time - start) / TRACE.toDouble())
        val groups = points.groupBy { ((it.time - start) / step).toInt().coerceAtMost(TRACE - 1) }
        var last: Double? = null
        // A stop has one point only, and lasts until the next.
        return List(TRACE) { i -> (groups[i]?.mapNotNull(value)?.takeIf { it.isNotEmpty() }?.average() ?: last).also { last = it } }
    }

    /** From 0 to 1. With [least], small changes stay small. */
    private fun List<Double?>.scaled(from: Double? = null, least: Double = 1.0): List<Float?> {
        val known = filterNotNull()
        if (known.isEmpty()) return map { null }
        val low = from ?: known.min().let { it - maxOf(0.0, least - (known.max() - it)) / 2 }
        val span = maxOf(known.max() - low, least)
        return map { it?.let { value -> ((value - low) / span * 50).roundToInt() / 50f } }
    }

    private fun warmth(celsius: Double) = ((celsius + 10) / 50).coerceIn(0.0, 1.0).toFloat()

    private companion object {
        const val HOUR = 3_600_000L
        const val HOURS = 7
        const val WIDE = 7
        const val TRACE = 24

        /** km. A full scale for the range. */
        const val FAR = 800.0

        /** m. Nobody needs to see further on the road. */
        const val VIEW = 10_000.0
    }
}
