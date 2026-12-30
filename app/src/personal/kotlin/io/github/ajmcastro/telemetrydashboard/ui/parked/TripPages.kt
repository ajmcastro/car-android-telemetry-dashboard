package io.github.ajmcastro.telemetrydashboard.ui.parked

import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.ajmcastro.telemetrydashboard.R
import io.github.ajmcastro.telemetrydashboard.carapp.measured
import io.github.ajmcastro.telemetrydashboard.carapp.title
import io.github.ajmcastro.telemetrydashboard.domain.insights.Insight
import io.github.ajmcastro.telemetrydashboard.domain.trips.Trip
import io.github.ajmcastro.telemetrydashboard.domain.trips.TripPoint
import io.github.ajmcastro.telemetrydashboard.domain.trips.TripRecord
import io.github.ajmcastro.telemetrydashboard.domain.trips.TripRecorder
import io.github.ajmcastro.telemetrydashboard.domain.trips.scale
import io.github.ajmcastro.telemetrydashboard.domain.trips.trend
import io.github.ajmcastro.telemetrydashboard.ui.components.Primary
import io.github.ajmcastro.telemetrydashboard.ui.components.Secondary
import io.github.ajmcastro.telemetrydashboard.ui.components.body
import io.github.ajmcastro.telemetrydashboard.ui.components.gap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

// Drive: how is this drive going?

@Composable
fun DrivePage(state: DashboardState, actions: DashboardActions) {
    val trip = state.trips.firstOrNull()
    if (trip == null) NoTrips() else {
        val now = state.time - trip.end <= TripRecorder.PAUSE && !state.demo
        Scrolling { TripView(trip, stringResource(if (now) R.string.trip_now else R.string.trip_last), state, actions) }
    }
}

// Trips: what happened?

@Composable
fun TripsPage(state: DashboardState, actions: DashboardActions) {
    if (state.trips.isEmpty()) return NoTrips()
    var chosen by rememberSaveable { mutableStateOf<Long?>(null) }
    var asking by rememberSaveable { mutableStateOf(false) }
    val trip = state.trips.find { it.id == chosen }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 1000.dp
        val list = @Composable { modifier: Modifier, marked: Trip? ->
            LazyColumn(modifier, contentPadding = PaddingValues(bottom = gap), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.trips, key = { it.id }) { TripRow(it, it == marked) { chosen = it.id } }
                if (!state.demo) {
                    item {
                        if (asking) Ask(stringResource(R.string.trip_delete_all_ask), { actions.onDelete(null) }) { asking = false } else
                            Box(Modifier.padding(top = 16.dp)) { Secondary(stringResource(R.string.trip_delete_all)) { asking = true } }
                    }
                }
            }
        }
        if (wide) {
            val shown = trip ?: state.trips.first()
            Row(Modifier.fillMaxSize(), Arrangement.spacedBy(gap)) {
                list(Modifier.width(400.dp).fillMaxHeight(), shown)
                Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(bottom = gap), Arrangement.spacedBy(gap)) {
                    TripView(shown, day(shown.start), state, actions)
                }
            }
        } else if (trip == null) {
            list(Modifier.fillMaxSize(), null)
        } else {
            BackHandler { chosen = null }
            Scrolling {
                Secondary(stringResource(R.string.back)) { chosen = null }
                TripView(trip, day(trip.start), state, actions)
            }
        }
    }
}

@Composable
private fun NoTrips() = Panel(title = stringResource(R.string.trip_none)) { Note(stringResource(R.string.trip_none_hint)) }

@Composable
private fun TripRow(trip: Trip, chosen: Boolean, onClick: () -> Unit) = Column(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
        .background(if (chosen) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainer)
        .clickable(onClick = onClick).semantics { selected = chosen }.heightIn(min = 88.dp).padding(horizontal = 20.dp, vertical = 12.dp),
    Arrangement.Center,
) {
    Text(day(trip.start), color = MaterialTheme.colorScheme.onSurface, fontSize = body, fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Normal)
    Note("${stringResource(R.string.unit_km_exact, trip.distance)}   ${duration(trip.end - trip.start)}")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TripView(trip: Trip, title: String, state: DashboardState, actions: DashboardActions) {
    // Keyed by the end as well: the trip of this moment grows.
    val record by produceState<TripRecord?>(null, trip.id, trip.end / 10_000) { value = actions.load(trip) }
    Panel(title = title) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(48.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Figure(stringResource(R.string.trip_distance), stringResource(R.string.unit_km_exact, trip.distance))
            Figure(stringResource(R.string.trip_moving), duration(trip.movingMillis))
            trip.averageSpeed?.let { Figure(stringResource(R.string.trip_average), stringResource(R.string.unit_speed, it.roundToInt())) }
            Figure(stringResource(R.string.trip_top), stringResource(R.string.unit_speed, trip.topSpeed.roundToInt()))
            trip.fuelUsed(state.refuels.scale())?.let { Figure(stringResource(R.string.trip_fuel), stringResource(R.string.unit_litres_exact, it)) }
        }
    }
    val loaded = record?.takeIf { it.trip.id == trip.id } ?: return
    val context = LocalContext.current
    val resources = LocalResources.current
    Panel {
        TrendChart(stringResource(R.string.chart_speed), loaded.lines { it.speed }, { resources.getString(R.string.unit_speed, it.roundToInt()) }, loaded.alerts, fromZero = true)
        if (loaded.alerts.isNotEmpty()) {
            Line(stringResource(R.string.trip_alerts))
            for (alert in loaded.alerts) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_alert), null, Modifier.size(32.dp), MaterialTheme.colorScheme.tertiary)
                    val insight = Insight(alert.kind, alert.value, alert.minutes, alert.crosswind)
                    Line("${clock(alert.from)}   " + listOfNotNull(insight.title(context), insight.measured(context)).joinToString(" · "))
                }
            }
        }
    }
    Panel { TrendChart(stringResource(R.string.chart_outside), loaded.lines { it.outside }, { resources.getString(R.string.unit_temperature, it.roundToInt()) }) }
    Panel { TrendChart(stringResource(R.string.chart_fuel), loaded.lines { it.fuel }, { resources.getString(R.string.unit_litres, it.roundToInt()) }) }
    if (!state.demo) {
        var asking by remember(trip.id) { mutableStateOf(false) }
        Panel {
            if (asking) Ask(stringResource(R.string.trip_delete_ask), { actions.onDelete(trip) }) { asking = false } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(gap), verticalArrangement = Arrangement.spacedBy(gap)) {
                    Secondary(stringResource(R.string.trip_save)) { actions.onSave(trip) }
                    Secondary(stringResource(R.string.trip_delete)) { asking = true }
                }
                Note(stringResource(state.note ?: R.string.trip_save_hint))
            }
        }
    }
}

/** The work of a long trip stays off the main thread. */
@Composable
private fun TripRecord.lines(value: (TripPoint) -> Double?) =
    produceState(emptyList(), this) { this.value = withContext(Dispatchers.Default) { points.trend(value = value) } }.value

@Composable
private fun Ask(question: String, onYes: () -> Unit, onDone: () -> Unit) = Column(Modifier.padding(vertical = 16.dp), Arrangement.spacedBy(gap)) {
    Line(question)
    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
        Primary(stringResource(R.string.keep), onClick = onDone)
        Secondary(stringResource(R.string.delete)) {
            onDone()
            onYes()
        }
    }
}

@Composable
internal fun day(time: Long): String = DateUtils.formatDateTime(
    LocalContext.current, time,
    DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_ALL or DateUtils.FORMAT_NO_YEAR,
)

@Composable
internal fun duration(millis: Long): String {
    val seconds = millis / 1_000
    return when {
        seconds < 60 -> stringResource(R.string.unit_seconds, seconds.toInt())
        seconds < 3_600 -> stringResource(R.string.unit_minutes, (seconds / 60).toInt())
        else -> stringResource(R.string.unit_hours, (seconds / 3_600).toInt(), (seconds / 60 % 60).toInt())
    }
}
