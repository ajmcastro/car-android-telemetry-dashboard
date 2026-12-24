package io.github.ajmcastro.telemetrydashboard.simulator

import io.github.ajmcastro.telemetrydashboard.domain.weather.Fix
import io.github.ajmcastro.telemetrydashboard.domain.weather.Forecast
import io.github.ajmcastro.telemetrydashboard.domain.weather.Position
import io.github.ajmcastro.telemetrydashboard.domain.weather.Sky
import io.github.ajmcastro.telemetrydashboard.domain.weather.Slot
import io.github.ajmcastro.telemetrydashboard.domain.weather.WeatherService
import io.github.ajmcastro.telemetrydashboard.domain.weather.Whereabouts
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** Weather and a road that fit the [SimulatedCar]. Nothing is asked of a real service. */
class SimulatedWeather(private val scenario: Scenario, private val clock: () -> Long) : WeatherService {
    override suspend fun forecasts(places: List<Position>): List<Forecast> = places.map { place ->
        val now = clock()
        // The storm waits 25 km down the road.
        val storm = scenario == Scenario.STORM && place.distanceTo(start) > 25
        Forecast(place, slots(now, 15, 8, storm), slots(now, 60, 12, storm))
    }

    /** Straight to the east, at an even pace. */
    fun whereabouts(): Flow<Whereabouts> = flow {
        val began = clock()
        while (true) {
            val now = clock()
            emit(Whereabouts.At(Fix(start.moved(90.0, (now - began) / 3_600_000.0 * PACE), now)))
            delay(5_000)
        }
    }

    private fun slots(now: Long, minutes: Int, count: Int, storm: Boolean): List<Slot> {
        val length = minutes * 60_000L
        val first = now / length * length
        val freezing = scenario == Scenario.FREEZING
        return List(count) { i ->
            Slot(
                start = first + i * length, end = first + (i + 1) * length,
                sky = when {
                    freezing -> Sky.DRIZZLE
                    storm -> Sky.HEAVY_RAIN
                    else -> Sky.PARTLY_CLOUDY
                },
                temperature = if (freezing) 0.5 else 17.0, dewPoint = if (freezing) 0.0 else 8.0,
                humidity = if (freezing) 96.0 else 55.0,
                precipitation = if (storm) 12.0 else if (freezing) 0.4 else 0.0, snow = 0.0,
                gusts = if (storm) 78.0 else 22.0, windFrom = 0.0, visibility = if (storm) 3_000.0 else 24_000.0,
            )
        }
    }

    private companion object {
        /** In the Atlantic, so that it is nobody's home. */
        val start = Position(40.0, -20.0)
        const val PACE = 72.0 // km/h
    }
}
