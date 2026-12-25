package io.github.ajmcastro.telemetrydashboard

import android.app.Activity
import android.content.Context
import androidx.car.app.CarContext
import androidx.car.app.Screen
import io.github.ajmcastro.telemetrydashboard.carapp.AlertSound
import io.github.ajmcastro.telemetrydashboard.carapp.Chime
import io.github.ajmcastro.telemetrydashboard.carapp.screens.GaugesScreen
import io.github.ajmcastro.telemetrydashboard.carapp.screens.Live
import io.github.ajmcastro.telemetrydashboard.data.history.History
import io.github.ajmcastro.telemetrydashboard.ui.parked.DashboardActivity

/** What only the personal flavour has. The store flavour has an empty twin of this file. */
object Extras {
    val dashboard: Class<out Activity>? = DashboardActivity::class.java

    /** Opened from "Vehicle" on the driving screen. */
    val gauges: ((CarContext, Live) -> Screen)? = ::GaugesScreen

    fun alertSound(context: Context): AlertSound? = Chime(context)

    /** Runs as long as the app listens to the car. */
    suspend fun whileListening(context: Context) = History.of(context).record()
}
