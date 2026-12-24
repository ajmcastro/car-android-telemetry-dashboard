package io.github.ajmcastro.telemetrydashboard.data.telemetry

import android.content.Context
import android.os.SystemClock
import io.github.ajmcastro.telemetrydashboard.domain.model.DriveSummary
import io.github.ajmcastro.telemetrydashboard.domain.model.TelemetrySnapshot
import io.github.ajmcastro.telemetrydashboard.domain.repository.TelemetryRepository
import io.github.ajmcastro.telemetrydashboard.simulator.MockTelemetrySource
import io.github.ajmcastro.telemetrydashboard.simulator.Scenario
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/** The one stream of vehicle data that all screens and the service share. Connected only while somebody looks. */
@OptIn(ExperimentalCoroutinesApi::class)
class Telemetry(context: Context, scope: CoroutineScope) {
    /** Where the data comes from. Another attempt makes every source start afresh. */
    data class Choice(val demo: Scenario? = null, val attempt: Int = 0)

    private val _choice = MutableStateFlow(Choice())
    val choice: StateFlow<Choice> = _choice

    /** Null for the real car. Forgotten when the app ends, so that it never starts with invented values. */
    val demo: StateFlow<Scenario?> = choice.map { it.demo }.stateIn(scope, SharingStarted.Eagerly, null)

    /** The last real drive, also after the connection was closed. */
    @Volatile
    var lastDrive: DriveSummary? = null
        private set

    val snapshots: StateFlow<TelemetrySnapshot> = choice.flatMapLatest { chosen ->
        val clock = SystemClock::elapsedRealtime
        val source = chosen.demo?.let { MockTelemetrySource(it, clock) } ?: CarPropertyTelemetrySource(context)
        TelemetryRepository(listOf(source), clock).snapshots()
    }.onEach { if (!it.demo && it.drive != null) lastDrive = it.drive }
        .stateIn(scope, SharingStarted.WhileSubscribed(5_000), TelemetrySnapshot())

    fun show(demo: Scenario?) = _choice.update { it.copy(demo = demo) }

    /** After the user allowed something. */
    fun reconnect() = _choice.update { it.copy(attempt = it.attempt + 1) }
}
