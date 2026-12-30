package io.github.ajmcastro.telemetrydashboard.ui.parked

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.ajmcastro.telemetrydashboard.R
import io.github.ajmcastro.telemetrydashboard.domain.insights.Insights
import io.github.ajmcastro.telemetrydashboard.domain.model.TelemetrySnapshot
import io.github.ajmcastro.telemetrydashboard.domain.trips.Refuel
import io.github.ajmcastro.telemetrydashboard.domain.trips.Trip
import io.github.ajmcastro.telemetrydashboard.domain.trips.TripRecord
import io.github.ajmcastro.telemetrydashboard.domain.weather.Position
import io.github.ajmcastro.telemetrydashboard.domain.weather.WeatherReport
import io.github.ajmcastro.telemetrydashboard.ui.components.Secondary
import io.github.ajmcastro.telemetrydashboard.ui.components.body
import io.github.ajmcastro.telemetrydashboard.ui.components.gap

@Immutable
data class DashboardState(
    val car: TelemetrySnapshot = TelemetrySnapshot(),
    val weather: WeatherReport = WeatherReport(),
    val insights: Insights = Insights(),
    val position: Position? = null,
    /** Milliseconds since 1970. */
    val time: Long,
    val demo: Boolean = false,
    /** Newest first. */
    val trips: List<Trip> = emptyList(),
    /** Newest first. */
    val refuels: List<Refuel> = emptyList(),
    /** What became of the last file. */
    @param:StringRes val note: Int? = null,
)

@Immutable
class DashboardActions(
    val load: suspend (Trip) -> TripRecord? = { null },
    val onDemo: (Boolean) -> Unit = {},
    val onSetup: () -> Unit = {},
    val onClose: () -> Unit = {},
    val onSave: (Trip) -> Unit = {},
    /** Null for all of them. */
    val onDelete: (Trip?) -> Unit = {},
    /** The litres from the pump, or null to leave the refuelling out. */
    val onPumped: (Refuel, Double?) -> Unit = { _, _ -> },
)

enum class Page(@param:StringRes val label: Int, @param:DrawableRes val icon: Int) {
    OVERVIEW(R.string.page_overview, R.drawable.ic_overview),
    DRIVE(R.string.page_drive, R.drawable.ic_drive),
    FUEL(R.string.page_fuel, R.drawable.ic_fuel),
    WEATHER(R.string.page_weather, R.drawable.ic_cloud),
    TRIPS(R.string.page_trips, R.drawable.ic_trips),
}

@Composable
fun Dashboard(state: DashboardState, actions: DashboardActions, start: Page = Page.OVERVIEW) {
    var page by rememberSaveable { mutableStateOf(start) }
    BackHandler(page != Page.OVERVIEW) { page = Page.OVERVIEW }
    BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).windowInsetsPadding(WindowInsets.safeDrawing)) {
        val wide = maxWidth > maxHeight
        val content = @Composable { modifier: Modifier ->
            Column(modifier.padding(horizontal = gap)) {
                TopRow(page, state, actions)
                when (page) {
                    Page.OVERVIEW -> OverviewPage(state, actions)
                    Page.DRIVE -> DrivePage(state, actions)
                    Page.FUEL -> FuelPage(state, actions)
                    Page.WEATHER -> WeatherPage(state)
                    Page.TRIPS -> TripsPage(state, actions)
                }
            }
        }
        if (wide) {
            Row(Modifier.fillMaxSize()) {
                Column(
                    Modifier.fillMaxHeight().width(236.dp).verticalScroll(rememberScrollState()).padding(start = 16.dp, top = 16.dp, bottom = 16.dp),
                    Arrangement.spacedBy(8.dp),
                ) {
                    for (it in Page.entries) RailItem(it, it == page) { page = it }
                }
                content(Modifier.weight(1f).fillMaxHeight())
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                content(Modifier.weight(1f).fillMaxWidth())
                Row(Modifier.fillMaxWidth().padding(8.dp), Arrangement.spacedBy(8.dp)) {
                    for (it in Page.entries) BarItem(it, it == page) { page = it }
                }
            }
        }
    }
}

@Composable
private fun RailItem(page: Page, chosen: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 76.dp).item(chosen, onClick).padding(horizontal = 12.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) { ItemContent(page, chosen) }
}

@Composable
private fun RowScope.BarItem(page: Page, chosen: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.weight(1f).heightIn(min = 88.dp).item(chosen, onClick).padding(vertical = 8.dp),
        Arrangement.Center, Alignment.CenterHorizontally,
    ) { ItemContent(page, chosen) }
}

/** The chosen page is marked by a shape and by weight, not by colour alone. */
@Composable
private fun Modifier.item(chosen: Boolean, onClick: () -> Unit) =
    clip(RoundedCornerShape(16.dp)).background(if (chosen) MaterialTheme.colorScheme.surfaceContainerHighest else Color.Transparent)
        .clickable(role = Role.Tab, onClick = onClick).semantics { selected = chosen }

@Composable
private fun ItemContent(page: Page, chosen: Boolean) {
    val color = if (chosen) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
    Icon(painterResource(page.icon), null, Modifier.size(32.dp), color)
    Text(
        stringResource(page.label), color = color, fontSize = body, maxLines = 1, softWrap = false,
        fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Normal,
    )
}

@Composable
private fun TopRow(page: Page, state: DashboardState, actions: DashboardActions) {
    Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), Arrangement.spacedBy(gap), Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(page.label), color = MaterialTheme.colorScheme.onBackground, fontSize = 36.sp, fontWeight = FontWeight.SemiBold)
            if (state.demo) Text(stringResource(R.string.demo_note), color = MaterialTheme.colorScheme.tertiary, fontSize = body)
        }
        if (state.demo) Secondary(stringResource(R.string.demo_end)) { actions.onDemo(false) } else
            Secondary(stringResource(R.string.setup_open), onClick = actions.onSetup)
        Secondary(stringResource(R.string.dashboard_close), onClick = actions.onClose)
    }
}

/** Instead of everything else while the car moves. */
@Composable
fun Cover() = Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(48.dp), Alignment.Center) {
    Text(
        stringResource(R.string.dashboard_cover), color = MaterialTheme.colorScheme.onBackground, fontSize = 36.sp, textAlign = TextAlign.Center,
        lineHeight = 44.sp,
    )
}

// Pieces that the pages share.

@Composable
fun Panel(modifier: Modifier = Modifier, title: String? = null, content: @Composable ColumnScope.() -> Unit) =
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surfaceContainer).padding(gap),
        Arrangement.spacedBy(16.dp),
    ) {
        if (title != null) Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
        content()
    }

/** One number with its name. The number leads, but stays below the sentence that sums up the page. */
@Composable
fun Figure(name: String, value: String?, modifier: Modifier = Modifier, hint: String? = null) = Column(modifier) {
    Text(name, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = body)
    Text(
        value ?: stringResource(R.string.value_missing),
        color = if (value == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        fontSize = if (value == null) body else 40.sp, fontWeight = FontWeight.Medium, lineHeight = 48.sp,
    )
    if (hint != null) Note(hint)
}

@Composable
fun Note(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = body, lineHeight = 32.sp)

@Composable
fun Line(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, color = MaterialTheme.colorScheme.onSurface, fontSize = body, lineHeight = 32.sp)

/** Side by side where there is room, otherwise one below the other. */
@Composable
fun Pair(wide: Boolean, first: @Composable (Modifier) -> Unit, second: @Composable (Modifier) -> Unit) {
    if (wide) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(gap)) {
            first(Modifier.weight(1f))
            second(Modifier.weight(1f))
        }
    } else {
        Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(gap)) {
            first(Modifier)
            second(Modifier)
        }
    }
}

@Composable
fun Scrolling(content: @Composable ColumnScope.(wide: Boolean) -> Unit) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val wide = maxWidth >= 900.dp
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), Arrangement.spacedBy(gap)) {
        content(wide)
        Spacer(Modifier.size(1.dp))
    }
}
