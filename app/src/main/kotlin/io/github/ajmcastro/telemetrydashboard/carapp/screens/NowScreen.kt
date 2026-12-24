package io.github.ajmcastro.telemetrydashboard.carapp.screens

import android.content.Intent
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.Pane
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.ParkedOnlyOnClickListener
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import io.github.ajmcastro.telemetrydashboard.R
import io.github.ajmcastro.telemetrydashboard.carapp.alertLines
import io.github.ajmcastro.telemetrydashboard.carapp.vehicleLine
import io.github.ajmcastro.telemetrydashboard.carapp.weatherLines
import io.github.ajmcastro.telemetrydashboard.domain.insights.Insights
import io.github.ajmcastro.telemetrydashboard.domain.model.TelemetrySnapshot
import io.github.ajmcastro.telemetrydashboard.domain.weather.WeatherReport
import io.github.ajmcastro.telemetrydashboard.ui.setup.SetupActivity
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch

/**
 * First screen while driving.
 *
 * Row titles never change; values go in the second line. The host counts an update with other titles as a new
 * template and closes the app after five.
 */
class NowScreen(
    carContext: CarContext,
    private val snapshots: StateFlow<TelemetrySnapshot>,
    private val weather: StateFlow<WeatherReport>,
    private val insights: StateFlow<Insights>,
    private val clock: () -> Long = System::currentTimeMillis,
) : Screen(carContext) {
    /** The lines under each title. The host allows two. */
    private data class Lines(val weather: List<String>, val alerts: List<String>, val vehicle: List<String>)

    private var lines = lines(snapshots.value, weather.value, insights.value)

    init {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                // The time passes for a forecast, even when nothing new arrives.
                val minutes = flow { while (true) { emit(Unit); delay(CLOCK) } }
                combine(snapshots, weather, insights, minutes) { car, sky, found, _ -> lines(car, sky, found) }.conflate().collect {
                    if (it != lines) {
                        lines = it
                        invalidate()
                        delay(PACE)
                    }
                }
            }
        }
    }

    // The replacement, setHeader, needs Car API 7. These work in every car.
    @Suppress("DEPRECATION")
    override fun onGetTemplate(): Template {
        val pane = Pane.Builder()
            .addRow(row(R.string.now_weather_title, lines.weather))
            .addRow(row(R.string.now_alerts_title, lines.alerts))
            .addRow(row(R.string.now_vehicle_title, lines.vehicle))
            .addAction(
                Action.Builder()
                    .setTitle(carContext.getString(R.string.setup_open))
                    .setOnClickListener(ParkedOnlyOnClickListener.create(::openSetup))
                    .build(),
            )
            .build()
        return PaneTemplate.Builder(pane)
            .setTitle(carContext.getString(R.string.app_name))
            .setHeaderAction(Action.APP_ICON)
            .build()
    }

    /** From the app's own context: carContext belongs to the host's virtual display, where Android 15 allows no activity. */
    private fun openSetup() = carContext.applicationContext.let {
        it.startActivity(Intent(it, SetupActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun lines(car: TelemetrySnapshot, sky: WeatherReport, found: Insights) = Lines(
        weatherLines(carContext, sky, clock()), alertLines(carContext, found), listOf(vehicleLine(carContext, car)),
    )

    private fun row(title: Int, lines: List<String>): Row =
        Row.Builder().setTitle(carContext.getString(title)).apply { lines.forEach { addText(it) } }.build()

    private companion object {
        /** Fewest milliseconds between two updates. */
        const val PACE = 1_000L
        const val CLOCK = 15_000L
    }
}
