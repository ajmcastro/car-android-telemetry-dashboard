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
import io.github.ajmcastro.telemetrydashboard.carapp.vehicleLine
import io.github.ajmcastro.telemetrydashboard.domain.model.TelemetrySnapshot
import io.github.ajmcastro.telemetrydashboard.ui.setup.SetupActivity
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * First screen while driving.
 *
 * Row titles never change; values go in the second line. The host counts an update with other titles as a new
 * template and closes the app after five.
 */
class NowScreen(carContext: CarContext, private val snapshots: StateFlow<TelemetrySnapshot>) : Screen(carContext) {
    private var vehicle = vehicleLine(carContext, snapshots.value)

    init {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                snapshots.map { vehicleLine(carContext, it) }.distinctUntilChanged().conflate().collect {
                    if (it != vehicle) {
                        vehicle = it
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
            .addRow(row(carContext.getString(R.string.now_weather_title), carContext.getString(R.string.now_weather_none)))
            .addRow(row(carContext.getString(R.string.now_vehicle_title), vehicle))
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

    private fun row(title: String, value: String): Row = Row.Builder().setTitle(title).addText(value).build()

    private companion object {
        /** Fewest milliseconds between two updates. */
        const val PACE = 1_000L
    }
}
