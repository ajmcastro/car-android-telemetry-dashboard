package io.github.ajmcastro.telemetrydashboard.ui.parked

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.ajmcastro.telemetrydashboard.R
import io.github.ajmcastro.telemetrydashboard.carapp.action
import io.github.ajmcastro.telemetrydashboard.carapp.icon
import io.github.ajmcastro.telemetrydashboard.carapp.label
import io.github.ajmcastro.telemetrydashboard.carapp.measured
import io.github.ajmcastro.telemetrydashboard.carapp.slotLine
import io.github.ajmcastro.telemetrydashboard.carapp.title
import io.github.ajmcastro.telemetrydashboard.carapp.weatherLines
import io.github.ajmcastro.telemetrydashboard.domain.insights.Insight
import io.github.ajmcastro.telemetrydashboard.domain.insights.Thresholds
import io.github.ajmcastro.telemetrydashboard.domain.model.Connection
import io.github.ajmcastro.telemetrydashboard.domain.model.Quality
import io.github.ajmcastro.telemetrydashboard.domain.model.Signal
import io.github.ajmcastro.telemetrydashboard.domain.trips.FuelUse
import io.github.ajmcastro.telemetrydashboard.domain.trips.Refuel
import io.github.ajmcastro.telemetrydashboard.domain.trips.Trip
import io.github.ajmcastro.telemetrydashboard.domain.trips.scale
import io.github.ajmcastro.telemetrydashboard.domain.weather.Place
import io.github.ajmcastro.telemetrydashboard.domain.weather.Position
import io.github.ajmcastro.telemetrydashboard.domain.weather.Slot
import io.github.ajmcastro.telemetrydashboard.domain.weather.sunAltitude
import io.github.ajmcastro.telemetrydashboard.ui.components.Primary
import io.github.ajmcastro.telemetrydashboard.ui.components.Secondary
import io.github.ajmcastro.telemetrydashboard.ui.components.body
import io.github.ajmcastro.telemetrydashboard.ui.components.gap
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.roundToInt

// Overview: is everything fine?

@Composable
fun OverviewPage(state: DashboardState, actions: DashboardActions) = BoxWithConstraints {
    val tall = (maxHeight * 0.29f).coerceIn(150.dp, 320.dp)
    Scrolling { wide ->
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surfaceContainer)) {
            Horizon(
                heaven(state), MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.colorScheme.onSurface,
                Modifier.fillMaxWidth().height(tall),
            )
            Verdict(state, actions)
        }
        Pair(
            wide,
            { modifier ->
                Panel(modifier) {
                    FuelBar(state)
                    OutsideBar(state)
                }
            },
            { modifier -> Panel(modifier, stringResource(R.string.next_hours)) { NextHours(state) } },
        )
    }
}

/** The whole page in one sentence, with what to do about it. */
@Composable
private fun Verdict(state: DashboardState, actions: DashboardActions) {
    val context = LocalContext.current
    val first = state.insights.active.firstOrNull()
    val noCar = state.car.readings.isEmpty()
    val missing = state.insights.unchecked.map { stringResource(it.label) }.joinToString(", ") { it.lowercase() }
    val (headline, hint) = when {
        first != null -> listOfNotNull(first.title(context), first.measured(context)).joinToString(" · ") to stringResource(first.action)
        noCar && state.car.connection == Connection.NOT_ALLOWED -> stringResource(R.string.hero_access) to stringResource(R.string.hero_access_hint)
        noCar && state.car.connection == Connection.UNAVAILABLE -> stringResource(R.string.hero_no_car) to null
        noCar -> stringResource(R.string.hero_connecting) to null
        state.insights.unchecked.isEmpty() -> stringResource(R.string.hero_clear) to stringResource(R.string.hero_clear_hint)
        else -> stringResource(R.string.hero_unchecked) to stringResource(R.string.hero_unchecked_hint, missing)
    }
    Row(Modifier.fillMaxWidth().padding(start = gap, end = gap, top = 12.dp, bottom = gap), Arrangement.spacedBy(gap), Alignment.CenterVertically) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                if (first != null) Icon(painterResource(R.drawable.ic_alert), null, Modifier.size(44.dp), MaterialTheme.colorScheme.tertiary)
                Text(headline, color = MaterialTheme.colorScheme.onSurface, fontSize = 44.sp, lineHeight = 52.sp, fontWeight = FontWeight.SemiBold)
            }
            if (hint != null) Note(hint)
            for (other in state.insights.active.drop(1)) Line(other.sentence())
            if (noCar && !state.demo && state.car.connection != Connection.CONNECTING) {
                Row(Modifier.padding(top = 12.dp), Arrangement.spacedBy(gap)) {
                    if (state.car.connection == Connection.NOT_ALLOWED) Primary(stringResource(R.string.setup_open), onClick = actions.onSetup)
                    Secondary(stringResource(R.string.demo_start)) { actions.onDemo(true) }
                }
            }
        }
        val slot = state.weather.here?.at(state.time)
        slot?.temperature?.let {
            Column(horizontalAlignment = Alignment.End) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(slot.icon), null, Modifier.size(44.dp), MaterialTheme.colorScheme.onSurface)
                    Text(stringResource(R.string.unit_temperature, it.roundToInt()), color = MaterialTheme.colorScheme.onSurface, fontSize = 44.sp, fontWeight = FontWeight.Medium)
                }
                Note(stringResource(R.string.weather_forecast_here))
            }
        }
    }
}

@Composable
private fun Insight.sentence(): String {
    val context = LocalContext.current
    return listOfNotNull(title(context), measured(context)).joinToString(" · ")
}

private fun heaven(state: DashboardState): Heaven {
    val zone = TimeZone.getDefault().getOffset(state.time) / 3_600_000.0
    // Without a position, a place in the middle of the time zone tells day from night well enough.
    val place = state.position ?: Position(40.0, zone * 15)
    val local = ((state.time / 3_600_000.0 + zone) % 24 + 24) % 24
    val sun = sunAltitude(place, state.time)
    // The sun goes over the picture from six to eighteen o'clock, the moon in the other half.
    val course = if (local in 6.0..18.0) (local - 6) / 12 else ((local + 6) % 24) / 12
    return Heaven(sun, course.toFloat().coerceIn(0f, 1f), state.weather.here?.at(state.time)?.sky)
}

@Composable
private fun FuelBar(state: DashboardState) {
    val car = state.car
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(gap)) {
            Figure(stringResource(R.string.fuel_level), car.current(Signal.FUEL_PERCENT)?.let { stringResource(R.string.unit_percent, it.roundToInt()) }, Modifier.weight(1f), car.age(Signal.FUEL))
            Figure(stringResource(R.string.fuel_range), car.current(Signal.RANGE)?.let { stringResource(R.string.unit_km, it.roundToInt()) }, Modifier.weight(1f), car.age(Signal.RANGE))
        }
        RangeBar(car.current(Signal.FUEL_PERCENT), 0.0..100.0, 0.0..Thresholds.FUEL, filled = true)
    }
}

@Composable
private fun OutsideBar(state: DashboardState) {
    val value = state.car.current(Signal.OUTSIDE_TEMPERATURE)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Figure(stringResource(R.string.outside), state.car.outside?.let { stringResource(R.string.unit_temperature, it) }, hint = state.car.age(Signal.OUTSIDE_TEMPERATURE))
        RangeBar(value, -15.0..45.0, -15.0..Thresholds.ICE, filled = false)
        Note(stringResource(R.string.outside_ice))
    }
}

/** How old a value is that no longer counts. Such a value is never shown as if it were current. */
@Composable
private fun io.github.ajmcastro.telemetrydashboard.domain.model.TelemetrySnapshot.age(signal: Signal): String? {
    val reading = readings[signal]?.takeIf { it.quality == Quality.STALE } ?: return null
    return stringResource(R.string.value_old, duration(reading.ageMillis))
}

@Composable
private fun NextHours(state: DashboardState) {
    val hours = state.weather.here?.hours.orEmpty().filter { it.end > state.time }.take(6)
    if (hours.isEmpty()) {
        Note(weatherLines(LocalContext.current, state.weather, state.time).first())
        return
    }
    Hours(hours, compact = true)
    if (!state.demo) Note(stringResource(R.string.weather_credit))
}

/** One column per hour. The higher it stands, the warmer it gets. Rain grows from the bottom. */
@Composable
private fun Hours(hours: List<Slot>, compact: Boolean) = BoxWithConstraints(Modifier.fillMaxWidth()) {
    val width = maxOf(maxWidth / hours.size, 92.dp)
    val low = hours.mapNotNull { it.temperature }.minOrNull() ?: 0.0
    val high = maxOf(hours.mapNotNull { it.temperature }.maxOrNull() ?: 0.0, low + 4)
    val room = if (compact) 44.dp else 110.dp
    Row(Modifier.horizontalScroll(rememberScrollState())) {
        for (hour in hours) {
            Column(Modifier.width(width), Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
                Box(Modifier.height(room + 84.dp)) {
                    val part = hour.temperature?.let { ((it - low) / (high - low)).toFloat() } ?: 0f
                    Column(Modifier.offset(y = room * (1 - part)), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            hour.temperature?.let { stringResource(R.string.unit_degrees, it.roundToInt()) }.orEmpty(),
                            color = MaterialTheme.colorScheme.onSurface, fontSize = 28.sp, fontWeight = FontWeight.Medium, maxLines = 1,
                        )
                        Icon(painterResource(hour.icon), null, Modifier.size(40.dp), MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (!compact) Rain(hour)
                Text(clock(hour.start).shortHour(), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = body, maxLines = 1, softWrap = false)
            }
        }
    }
}

/** "10:00" and "10:00 AM" need more room than an hour has. */
internal fun String.shortHour() = replace(Regex("^(\\d+):00(.*)$")) { it.groupValues[1] + (if (it.groupValues[2].isEmpty()) " h" else it.groupValues[2].replace(' ', ' ')) }

@Composable
private fun Rain(hour: Slot) {
    val rain = hour.precipitation ?: 0.0
    Box(Modifier.height(96.dp), Alignment.BottomCenter) {
        if (rain >= 0.1) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.unit_plain, rain), color = MaterialTheme.colorScheme.onSurface, fontSize = body, maxLines = 1)
                Box(
                    Modifier.width(28.dp).height((4 + 52 * (rain / Thresholds.RAIN).coerceAtMost(1.0)).dp).clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                        .background(if (rain >= Thresholds.RAIN) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary),
                )
            }
        }
    }
}

// Fuel: how far can I go?

@Composable
fun FuelPage(state: DashboardState, actions: DashboardActions) = Scrolling { wide ->
    val car = state.car
    Panel {
        val litres = car.current(Signal.FUEL)?.let { stringResource(R.string.unit_litres_exact, it) }
        val tank = car.current(Signal.FUEL_CAPACITY)?.let { stringResource(R.string.unit_litres, it.roundToInt()) }
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(gap)) {
            Figure(stringResource(R.string.fuel_range), car.current(Signal.RANGE)?.let { stringResource(R.string.unit_km, it.roundToInt()) }, Modifier.weight(1f), car.age(Signal.RANGE))
            Figure(
                stringResource(R.string.fuel_level),
                if (litres != null && tank != null) stringResource(R.string.fuel_of, litres, tank) else litres, Modifier.weight(1f), car.age(Signal.FUEL),
            )
        }
        RangeBar(car.current(Signal.FUEL_PERCENT), 0.0..100.0, 0.0..Thresholds.FUEL, filled = true)
        Note(stringResource(R.string.fuel_low_mark))
    }
    val scale = state.refuels.scale()
    val use = FuelUse.of(state.trips, scale)
    Pair(
        wide,
        { modifier ->
            Panel(modifier) {
                Figure(stringResource(R.string.fuel_consumption), use.per100?.let { stringResource(R.string.unit_consumption, it) })
                Note(stringResource(if (use.per100 == null) R.string.fuel_consumption_none else if (scale == 1.0) R.string.fuel_consumption_hint else R.string.fuel_consumption_pump, use.distance.roundToInt()))
            }
        },
        { modifier ->
            Panel(modifier, stringResource(R.string.fuel_by_trip)) {
                val recent = state.trips.mapNotNull { trip -> trip.consumption(scale)?.let { trip to it } }.take(5)
                if (recent.isEmpty()) Note(stringResource(R.string.fuel_by_trip_none))
                val most = recent.maxOfOrNull { it.second } ?: 1.0
                for ((trip, use) in recent) UseBar(trip, use, most)
            }
        },
    )
    if (!state.demo) Refuelling(state.refuels.firstOrNull(), actions)
}

/** The level can't tell litres exactly, the pump can. */
@Composable
private fun Refuelling(refuel: Refuel?, actions: DashboardActions) = Panel(title = stringResource(R.string.refuel_title)) {
    if (refuel == null) return@Panel Note(stringResource(R.string.refuel_none))
    var changing by rememberSaveable(refuel.id) { mutableStateOf(false) }
    val litres = refuel.litres
    if (litres != null && !changing) {
        Note(day(refuel.time))
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(gap), Alignment.CenterVertically) {
            Figure(stringResource(R.string.refuel_pump), stringResource(R.string.unit_litres_exact, litres), Modifier.weight(1f))
            Figure(stringResource(R.string.refuel_level), stringResource(R.string.unit_litres_exact, refuel.rise), Modifier.weight(1f))
            Secondary(stringResource(R.string.refuel_change)) { changing = true }
        }
    } else {
        // Tenths, so that adding them up stays exact.
        var tenths by rememberSaveable(refuel.id, changing) { mutableIntStateOf(((litres ?: refuel.rise) * 10).roundToInt()) }
        val possible = (refuel.possible.start * 10).roundToInt()..(refuel.possible.endInclusive * 10).roundToInt()
        Note("${day(refuel.time)}. ${stringResource(R.string.refuel_ask, refuel.rise)}")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            for (step in listOf(-10, -1)) Step(step) { tenths = (tenths + step).coerceIn(possible) }
            Text(
                stringResource(R.string.unit_litres_exact, tenths / 10.0), Modifier.width(168.dp), color = MaterialTheme.colorScheme.onSurface, fontSize = 40.sp,
                fontWeight = FontWeight.Medium, textAlign = TextAlign.Center,
            )
            for (step in listOf(1, 10)) Step(step) { tenths = (tenths + step).coerceIn(possible) }
            Primary(stringResource(R.string.refuel_save)) {
                changing = false
                actions.onPumped(refuel, tenths / 10.0)
            }
            if (litres != null) Secondary(stringResource(R.string.refuel_leave_out)) {
                changing = false
                actions.onPumped(refuel, null)
            }
        }
    }
}

/** @param tenths of a litre. */
@Composable
private fun Step(tenths: Int, onClick: () -> Unit) {
    val size = abs(tenths) / 10.0
    Secondary((if (tenths < 0) "−" else "+") + if (size < 1) stringResource(R.string.unit_plain, size) else "${size.toInt()}", onClick = onClick)
}

@Composable
private fun UseBar(trip: Trip, use: Double, most: Double) = Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(16.dp)) {
        Note(day(trip.start), Modifier.weight(1f))
        Line(stringResource(R.string.unit_consumption, use))
    }
    Box(Modifier.fillMaxWidth((use / most).toFloat()).height(12.dp).clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp)).background(MaterialTheme.colorScheme.primary))
}

// Weather: what is coming?

@Composable
fun WeatherPage(state: DashboardState) = Scrolling { wide ->
    val context = LocalContext.current
    val report = state.weather
    val hours = report.here?.hours.orEmpty().filter { it.end > state.time }.take(12)
    Panel(title = weatherLines(context, report, state.time).first()) {
        weatherLines(context, report, state.time).drop(1).forEach { Note(it) }
        if (hours.isNotEmpty()) {
            Hours(hours, compact = false)
            Note(stringResource(R.string.rain_hint))
        }
    }
    Pair(
        wide,
        { modifier ->
            Panel(modifier, stringResource(R.string.on_the_way)) {
                if (report.ahead.isEmpty()) Note(stringResource(R.string.ahead_none))
                for (point in report.ahead) {
                    val slot = point.forecast.takeIf { !it.water }?.at(state.time + point.minutes * 60_000L)
                    val text = slotLine(context, slot, false) ?: stringResource(if (point.forecast.water) R.string.ahead_water else R.string.forecast_none)
                    Outlook(stringResource(R.string.ahead_minutes, point.minutes), text, slot)
                }
            }
        },
        { modifier ->
            Panel(modifier, stringResource(R.string.places)) {
                for (place in Place.entries) {
                    val slot = report.places[place]?.at(state.time)
                    Outlook(
                        stringResource(if (place == Place.HOME) R.string.place_home else R.string.place_work),
                        slotLine(context, slot, false) ?: stringResource(R.string.place_none), slot,
                    )
                }
            }
        },
    )
}

@Composable
private fun Outlook(where: String, what: String, slot: Slot?) = Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
    Icon(painterResource(slot.icon), null, Modifier.size(40.dp), MaterialTheme.colorScheme.onSurfaceVariant)
    Column {
        Note(where)
        Line(what)
    }
}
