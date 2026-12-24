package io.github.ajmcastro.telemetrydashboard.ui.setup

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.ajmcastro.telemetrydashboard.R
import io.github.ajmcastro.telemetrydashboard.probe.Finding
import io.github.ajmcastro.telemetrydashboard.probe.ProbeReport

enum class AdapterAction { PAIR, TEST, TEST_UNPAIRED }

data class AdapterRow(
    /** Never shown: it is the Bluetooth address. */
    val key: String,
    val name: String,
    val paired: Boolean,
    val busy: Boolean = false,
    val result: String? = null,
)

data class ProbeState(
    val report: ProbeReport?,
    val adapters: List<AdapterRow>,
    val accessMissing: Boolean,
    /** The adapter can be tested even if car values were refused. */
    val bluetoothAllowed: Boolean,
    val searching: Boolean,
    val note: String?,
)

// Google's sizes for parked screens in cars: targets of 64 dp, 24 dp apart, text of 24 sp.
private val target = 64.dp
private val gap = 24.dp
private val body = 24.sp

@Composable
fun ProbeScreen(
    state: ProbeState,
    onAllow: () -> Unit,
    onRefresh: () -> Unit,
    onSearch: () -> Unit,
    onAdapter: (AdapterRow, AdapterAction) -> Unit,
    onClose: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = gap),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = gap),
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.probe_name), Modifier.weight(1f),
                color = MaterialTheme.colorScheme.onBackground, fontSize = 36.sp, fontWeight = FontWeight.SemiBold,
            )
            Secondary(stringResource(R.string.probe_refresh), onClick = onRefresh)
            Secondary(stringResource(R.string.probe_close), onClick = onClose)
        }
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(gap),
            contentPadding = PaddingValues(bottom = gap),
        ) {
            item {
                Text(stringResource(R.string.probe_intro), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = body)
            }
            if (state.accessMissing) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.CenterVertically) {
                        Primary(stringResource(R.string.probe_allow), onClick = onAllow)
                        Text(
                            stringResource(R.string.probe_allow_hint), Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = body, lineHeight = 32.sp,
                        )
                    }
                }
            }
            if (state.bluetoothAllowed) item { AdapterCard(state, onSearch, onAdapter) }
            items(state.report?.sections.orEmpty(), key = { it.title }) { section ->
                Card(section.title) { section.findings.forEach { Line(it) } }
            }
        }
    }
}

@Composable
private fun AdapterCard(state: ProbeState, onSearch: () -> Unit, onAdapter: (AdapterRow, AdapterAction) -> Unit) {
    val busy = state.searching || state.adapters.any { it.busy }
    Card(stringResource(R.string.probe_adapter)) {
        Text(
            stringResource(R.string.probe_adapter_hint),
            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = body, lineHeight = 32.sp,
        )
        for (row in state.adapters) {
            Row(
                Modifier.fillMaxWidth(), Arrangement.spacedBy(gap), Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(row.name, color = MaterialTheme.colorScheme.onSurface, fontSize = body)
                    if (row.busy) {
                        Text(
                            stringResource(R.string.probe_busy),
                            color = MaterialTheme.colorScheme.primary, fontSize = body, lineHeight = 32.sp,
                        )
                    }
                    row.result?.let {
                        Text(it, color = MaterialTheme.colorScheme.primary, fontSize = body, lineHeight = 32.sp)
                    }
                }
                if (row.paired) {
                    Primary(stringResource(R.string.probe_test), !busy) { onAdapter(row, AdapterAction.TEST) }
                } else {
                    Secondary(stringResource(R.string.probe_test_unpaired), !busy) {
                        onAdapter(row, AdapterAction.TEST_UNPAIRED)
                    }
                    Primary(stringResource(R.string.probe_pair), !busy) { onAdapter(row, AdapterAction.PAIR) }
                }
            }
        }
        state.note?.let { Text(it, color = MaterialTheme.colorScheme.onSurface, fontSize = body) }
        val search = if (state.searching) R.string.probe_searching else R.string.probe_search
        Secondary(stringResource(search), enabled = !busy, onClick = onSearch)
    }
}

@Composable
private fun Card(title: String, content: @Composable () -> Unit) {
    Surface(
        Modifier.fillMaxWidth(), RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.padding(gap), Arrangement.spacedBy(16.dp)) {
            Text(title, color = MaterialTheme.colorScheme.primary, fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@Composable
private fun Line(finding: Finding) {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(gap)) {
        Text(finding.label, Modifier.weight(2f), MaterialTheme.colorScheme.onSurfaceVariant, fontSize = body)
        Text(finding.value, Modifier.weight(3f), MaterialTheme.colorScheme.onSurface, fontSize = body, lineHeight = 32.sp)
    }
}

@Composable
private fun Primary(label: String, enabled: Boolean = true, onClick: () -> Unit) =
    Button(onClick, Modifier.heightIn(min = target), enabled) { Text(label, fontSize = body) }

@Composable
private fun Secondary(label: String, enabled: Boolean = true, onClick: () -> Unit) =
    OutlinedButton(onClick, Modifier.heightIn(min = target), enabled) { Text(label, fontSize = body) }
