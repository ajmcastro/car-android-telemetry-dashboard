package io.github.ajmcastro.telemetrydashboard.domain.repository

import io.github.ajmcastro.telemetrydashboard.domain.TelemetryHub
import io.github.ajmcastro.telemetrydashboard.domain.model.Connection
import io.github.ajmcastro.telemetrydashboard.domain.model.Sample
import io.github.ajmcastro.telemetrydashboard.domain.model.TelemetrySnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.merge

sealed interface SourceUpdate {
    data class State(val connection: Connection) : SourceUpdate
    data class Values(val samples: List<Sample>) : SourceUpdate
}

/** Something that knows values of the car. */
interface TelemetrySource {
    /** Invented values. They are never mixed with real ones. */
    val demo: Boolean get() = false

    /** Connects when collected and disconnects when cancelled. */
    fun updates(): Flow<SourceUpdate>
}

/** What the rest of the app sees: one stream, whatever the sources are. */
class TelemetryRepository(
    /** Best first. */
    private val sources: List<TelemetrySource>,
    /** Milliseconds on a clock that never jumps and that goes on while the car sleeps. */
    private val clock: () -> Long,
) {
    init {
        require(sources.isNotEmpty() && sources.all { it.demo == sources[0].demo }) { "Demo and real values must not mix" }
    }

    /** Each collection starts afresh. A slow reader misses steps in between, but never the newest one. */
    fun snapshots(): Flow<TelemetrySnapshot> = channelFlow {
        val hub = TelemetryHub()
        val states = Array(sources.size) { Connection.CONNECTING }
        val ticks = flow {
            while (true) {
                emit(null)
                delay(TICK) // Values age even when nothing arrives.
            }
        }
        val all = sources.mapIndexed { index, source -> source.robust(index) } + ticks
        merge(*all.toTypedArray()).buffer(Channel.UNLIMITED).collect { update ->
            when (val it = update?.second) {
                is SourceUpdate.State -> states[update.first] = it.connection
                is SourceUpdate.Values -> it.samples.forEach { sample -> hub.add(sample, update.first) }
                null -> Unit
            }
            send(TelemetrySnapshot(states.minBy(order::indexOf), hub.readings(clock()), sources[0].demo, hub.driveSummary()))
        }
    }.conflate()

    /** A source that fails is tried again, and never takes the others with it. */
    private fun TelemetrySource.robust(index: Int): Flow<Pair<Int, SourceUpdate>?> = channelFlow {
        while (true) {
            try {
                updates().collect { send(index to it) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // The state below tells it.
            }
            send(index to SourceUpdate.State(Connection.UNAVAILABLE))
            delay(RETRY)
        }
    }

    private companion object {
        const val TICK = 1_000L
        const val RETRY = 5_000L

        /** With several sources, the best state counts. */
        val order = listOf(Connection.CONNECTED, Connection.CONNECTING, Connection.NOT_ALLOWED, Connection.UNAVAILABLE)
    }
}
