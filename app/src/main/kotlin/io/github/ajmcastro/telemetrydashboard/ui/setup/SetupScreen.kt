package io.github.ajmcastro.telemetrydashboard.ui.setup

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.github.ajmcastro.telemetrydashboard.R
import io.github.ajmcastro.telemetrydashboard.simulator.Scenario
import io.github.ajmcastro.telemetrydashboard.ui.components.Card
import io.github.ajmcastro.telemetrydashboard.ui.components.Primary
import io.github.ajmcastro.telemetrydashboard.ui.components.Secondary
import io.github.ajmcastro.telemetrydashboard.ui.components.body
import io.github.ajmcastro.telemetrydashboard.ui.components.gap

data class Access(
    @param:StringRes val label: Int,
    @param:StringRes val hint: Int?,
    val permission: String,
    val granted: Boolean = false,
)

data class SetupState(
    val access: List<Access>,
    /** Android won't show its question again. */
    val refused: Boolean,
    /** Null for the real car. */
    val demo: Scenario?,
    val vehicle: String,
)

@Composable
fun SetupScreen(
    state: SetupState,
    onAllow: () -> Unit,
    onSettings: () -> Unit,
    onSource: (Scenario?) -> Unit,
    onClose: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = gap),
    ) {
        Row(Modifier.fillMaxWidth().padding(vertical = gap), Arrangement.spacedBy(gap), Alignment.CenterVertically) {
            Text(
                stringResource(R.string.setup_title), Modifier.weight(1f),
                color = MaterialTheme.colorScheme.onBackground, fontSize = 36.sp, fontWeight = FontWeight.SemiBold,
            )
            Secondary(stringResource(R.string.setup_close), onClick = onClose)
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = gap), Arrangement.spacedBy(gap)) {
            Hint(stringResource(R.string.setup_intro))
            Card(stringResource(R.string.setup_now)) {
                Text(state.vehicle, color = MaterialTheme.colorScheme.onSurface, fontSize = body, lineHeight = 32.sp)
            }
            AccessCard(state, onAllow, onSettings)
            SourceCard(state.demo, onSource)
        }
    }
}

@Composable
private fun AccessCard(state: SetupState, onAllow: () -> Unit, onSettings: () -> Unit) {
    Card(stringResource(R.string.setup_access)) {
        for (item in state.access) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(gap)) {
                Column(Modifier.weight(3f)) {
                    Text(stringResource(item.label), color = MaterialTheme.colorScheme.onSurface, fontSize = body)
                    if (item.hint != null && !item.granted) Hint(stringResource(item.hint))
                }
                Text(
                    stringResource(if (item.granted) R.string.setup_yes else R.string.setup_no), Modifier.weight(1f),
                    color = if (item.granted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                    fontSize = body,
                )
            }
        }
        if (state.access.any { !it.granted }) {
            if (state.refused) {
                Hint(stringResource(R.string.setup_refused))
                Primary(stringResource(R.string.setup_settings), onClick = onSettings)
            } else {
                Primary(stringResource(R.string.setup_allow), onClick = onAllow)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SourceCard(chosen: Scenario?, onSource: (Scenario?) -> Unit) {
    Card(stringResource(R.string.setup_source)) {
        Hint(stringResource(R.string.setup_source_hint))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(gap), verticalArrangement = Arrangement.spacedBy(gap),
        ) {
            for (option in listOf(null) + Scenario.entries) {
                val label = stringResource(
                    when (option) {
                        null -> R.string.setup_car
                        Scenario.NORMAL -> R.string.setup_demo_normal
                        Scenario.FREEZING -> R.string.setup_demo_freezing
                        Scenario.LOW_FUEL -> R.string.setup_demo_low_fuel
                        Scenario.DROPPED -> R.string.setup_demo_dropped
                    },
                )
                Row(Modifier.semantics(mergeDescendants = true) { selected = option == chosen }) {
                    if (option == chosen) Primary(label) { onSource(option) } else Secondary(label) { onSource(option) }
                }
            }
        }
    }
}

@Composable
private fun Hint(text: String) =
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = body, lineHeight = 32.sp)
