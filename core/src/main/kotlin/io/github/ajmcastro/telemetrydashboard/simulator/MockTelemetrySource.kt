package io.github.ajmcastro.telemetrydashboard.simulator

import io.github.ajmcastro.telemetrydashboard.domain.model.Connection
import io.github.ajmcastro.telemetrydashboard.domain.repository.SourceUpdate
import io.github.ajmcastro.telemetrydashboard.domain.repository.TelemetrySource
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** Runs the app without a car. */
class MockTelemetrySource(private val scenario: Scenario, private val clock: () -> Long) : TelemetrySource {
    override val demo get() = true

    override fun updates(): Flow<SourceUpdate> = flow {
        val car = SimulatedCar(scenario)
        val start = clock()
        emit(SourceUpdate.State(Connection.CONNECTED))
        while (true) {
            val now = clock()
            emit(SourceUpdate.Values(car.samples(now - start, now)))
            delay(200)
        }
    }
}
