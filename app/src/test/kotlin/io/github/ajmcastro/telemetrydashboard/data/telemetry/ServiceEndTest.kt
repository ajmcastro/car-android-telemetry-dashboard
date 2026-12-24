package io.github.ajmcastro.telemetrydashboard.data.telemetry

import io.github.ajmcastro.telemetrydashboard.domain.model.Quality
import io.github.ajmcastro.telemetrydashboard.domain.model.Reading
import io.github.ajmcastro.telemetrydashboard.domain.model.Signal
import io.github.ajmcastro.telemetrydashboard.domain.model.TelemetrySnapshot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ServiceEndTest {
    private fun ignition(value: Double, quality: Quality = Quality.LIVE) =
        TelemetrySnapshot(readings = mapOf(Signal.IGNITION to Reading(value, 0, quality)))

    @Test
    fun `ends a minute after the ignition, but not at a short stop`() = runTest {
        val state = MutableStateFlow(ignition(1.0))
        val job = backgroundScope.launch { state.awaitEnd() }
        advanceTimeBy(3_600_000)
        assertFalse(job.isCompleted)
        state.value = ignition(0.0)
        advanceTimeBy(50_000)
        state.value = ignition(1.0)
        advanceTimeBy(100_000)
        assertFalse(job.isCompleted)
        state.value = ignition(0.0)
        advanceTimeBy(60_001)
        assertTrue(job.isCompleted)
    }

    @Test
    fun `ends when the car stays silent`() = runTest {
        val state = MutableStateFlow(ignition(1.0, Quality.STALE))
        val job = backgroundScope.launch { state.awaitEnd() }
        advanceTimeBy(60_001)
        assertTrue(job.isCompleted)
    }
}
