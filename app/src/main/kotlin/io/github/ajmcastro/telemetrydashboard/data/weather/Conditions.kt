package io.github.ajmcastro.telemetrydashboard.data.weather

import android.content.Context
import android.os.SystemClock
import androidx.core.content.edit
import io.github.ajmcastro.telemetrydashboard.data.OpenMeteoService
import io.github.ajmcastro.telemetrydashboard.data.location.whereabouts
import io.github.ajmcastro.telemetrydashboard.data.telemetry.Telemetry
import io.github.ajmcastro.telemetrydashboard.domain.insights.DriverInsightsEngine
import io.github.ajmcastro.telemetrydashboard.domain.insights.Insights
import io.github.ajmcastro.telemetrydashboard.domain.weather.Fix
import io.github.ajmcastro.telemetrydashboard.domain.weather.Place
import io.github.ajmcastro.telemetrydashboard.domain.weather.Position
import io.github.ajmcastro.telemetrydashboard.domain.weather.TextStore
import io.github.ajmcastro.telemetrydashboard.domain.weather.WeatherReport
import io.github.ajmcastro.telemetrydashboard.domain.weather.WeatherRepository
import io.github.ajmcastro.telemetrydashboard.domain.weather.WeatherService
import io.github.ajmcastro.telemetrydashboard.domain.weather.Whereabouts
import io.github.ajmcastro.telemetrydashboard.simulator.SimulatedWeather
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/** Weather and alerts, shared by all screens and the service. Works only while somebody looks. */
@OptIn(ExperimentalCoroutinesApi::class)
class Conditions(
    context: Context,
    telemetry: Telemetry,
    scope: CoroutineScope,
    service: WeatherService = OpenMeteoService(),
) {
    private val preferences = context.getSharedPreferences("weather", Context.MODE_PRIVATE)
    private val whileWatched = SharingStarted.WhileSubscribed(5_000)

    private val _places = MutableStateFlow(readPlaces())
    val places: StateFlow<Map<Place, Position>> = _places

    /** The real one. Unknown in a demo. */
    private val where: StateFlow<Whereabouts> = telemetry.choice
        .flatMapLatest { if (it.demo == null) whereabouts(context) else flowOf(Whereabouts.Unknown) }
        .stateIn(scope, whileWatched, Whereabouts.Unknown)

    /** As exact as the user allows. It stays in the car. */
    val fix: StateFlow<Fix?> = where.map { (it as? Whereabouts.At)?.fix }.stateIn(scope, whileWatched, null)

    val position: StateFlow<Position?> = where.map { (it as? Whereabouts.At)?.fix?.position?.rounded() }
        .stateIn(scope, whileWatched, null)

    val weather: StateFlow<WeatherReport> = telemetry.choice.flatMapLatest { choice ->
        val clock = System::currentTimeMillis
        if (choice.demo == null) {
            WeatherRepository(service, where, places, forecasts, clock).reports()
        } else {
            val simulated = SimulatedWeather(choice.demo, clock)
            WeatherRepository(simulated, simulated.whereabouts(), flowOf(emptyMap()), forecasts, clock, demo = true).reports()
        }
    }.stateIn(scope, whileWatched, WeatherReport())

    val insights: StateFlow<Insights> = telemetry.choice.flatMapLatest {
        val engine = DriverInsightsEngine()
        // Time passes for the rules even when no value changes.
        val seconds = flow { while (true) { emit(Unit); delay(1_000) } }
        combine(telemetry.snapshots, weather, seconds) { car, sky, _ ->
            engine.update(SystemClock.elapsedRealtime(), System.currentTimeMillis(), car, sky)
        }
    }.stateIn(scope, whileWatched, Insights())

    /** Keeps where the car is now, rounded. */
    fun save(place: Place) {
        val here = position.value ?: return
        preferences.edit { putString(place.name, "${here.latitude},${here.longitude}") }
        _places.update { it + (place to here) }
    }

    fun remove(place: Place) {
        preferences.edit { remove(place.name) }
        _places.update { it - place }
    }

    private fun readPlaces(): Map<Place, Position> = Place.entries.mapNotNull { place ->
        val parts = preferences.getString(place.name, null)?.split(",")?.mapNotNull { it.toDoubleOrNull() }
        if (parts?.size == 2) place to Position(parts[0], parts[1]) else null
    }.toMap()

    private val forecasts get() = object : TextStore {
        override fun load() = preferences.getString(FORECAST, null)
        override fun save(text: String) = preferences.edit { putString(FORECAST, text) }
    }

    private companion object {
        const val FORECAST = "forecast"
    }
}
