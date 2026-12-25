package io.github.ajmcastro.telemetrydashboard

import android.app.Activity
import android.content.Context
import io.github.ajmcastro.telemetrydashboard.carapp.AlertSound
import io.github.ajmcastro.telemetrydashboard.carapp.Chime
import io.github.ajmcastro.telemetrydashboard.data.history.History
import io.github.ajmcastro.telemetrydashboard.ui.parked.DashboardActivity

/** What only the personal flavour has. The store flavour has an empty twin of this file. */
object Extras {
    val dashboard: Class<out Activity>? = DashboardActivity::class.java

    fun alertSound(context: Context): AlertSound? = Chime(context)

    /** Runs as long as the app listens to the car. */
    suspend fun whileListening(context: Context) = History.of(context).record()
}
