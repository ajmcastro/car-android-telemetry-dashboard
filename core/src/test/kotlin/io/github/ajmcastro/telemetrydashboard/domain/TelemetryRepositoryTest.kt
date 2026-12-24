package io.github.ajmcastro.telemetrydashboard.domain

import io.github.ajmcastro.telemetrydashboard.domain.model.Connection
import io.github.ajmcastro.telemetrydashboard.domain.model.Quality
import io.github.ajmcastro.telemetrydashboard.domain.model.Sample
import io.github.ajmcastro.telemetrydashboard.domain.model.Signal
import io.github.ajmcastro.telemetrydashboard.domain.model.TelemetrySnapshot
import io.github.ajmcastro.telemetrydashboard.domain.repository.SourceUpdate
import io.github.ajmcastro.telemetrydashboard.domain.repository.TelemetryRepository
import io.github.ajmcastro.telemetrydashboard.domain.repository.TelemetrySource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TelemetryRepositoryTest {
    private class Fake(override val demo: Boolean = false, val body: () -> Flow<SourceUpdate>) : TelemetrySource {
        override fun updates() = body()
    }

    private var seen = TelemetrySnapshot()

    private fun TestScope.watch(vararg sources: TelemetrySource) {
        backgroundScope.launch { TelemetryRepository(sources.toList()) { currentTime }.snapshots().collect { seen = it } }
        runCurrent()
    }

    @Test
    fun `values age without news`() = runTest {
        watch(Fake {
            flow {
                emit(SourceUpdate.State(Connection.CONNECTED))
                emit(SourceUpdate.Values(listOf(Sample(Signal.SPEED, 50.0, 0))))
                awaitCancellation()
            }
        })
        assertEquals(Connection.CONNECTED, seen.connection)
        assertEquals(50.0, seen.current(Signal.SPEED)!!, 0.0)
        advanceTimeBy(4_500)
        assertEquals(Quality.STALE, seen.readings[Signal.SPEED]!!.quality)
        assertEquals(null, seen.current(Signal.SPEED))
    }

    @Test
    fun `a failing source is tried again`() = runTest {
        var attempts = 0
        watch(Fake {
            flow {
                attempts++
                if (attempts < 3) error("broken")
                emit(SourceUpdate.State(Connection.CONNECTED))
                awaitCancellation()
            }
        })
        assertEquals(Connection.UNAVAILABLE, seen.connection)
        advanceTimeBy(10_001)
        assertEquals(3, attempts)
        assertEquals(Connection.CONNECTED, seen.connection)
    }

    @Test
    fun `one broken source doesn't hide the other`() = runTest {
        watch(Fake { flow { error("broken") } }, Fake {
            flow {
                emit(SourceUpdate.State(Connection.CONNECTED))
                emit(SourceUpdate.Values(listOf(Sample(Signal.RANGE, 180.0, currentTime))))
                awaitCancellation()
            }
        })
        assertEquals(Connection.CONNECTED, seen.connection)
        assertEquals(180.0, seen.current(Signal.RANGE)!!, 0.0)
    }

    @Test
    fun `demo and real values can't be mixed`() {
        val nothing = { flow<SourceUpdate> { } }
        assertThrows(IllegalArgumentException::class.java) {
            TelemetryRepository(listOf(Fake(true, nothing), Fake(false, nothing))) { 0 }
        }
    }

    @Test
    fun `demo is marked`() = runTest {
        watch(Fake(demo = true) { flow { awaitCancellation() } })
        assertTrue(seen.demo)
    }
}
