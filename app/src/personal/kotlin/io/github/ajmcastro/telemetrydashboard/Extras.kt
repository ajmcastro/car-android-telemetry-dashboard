package io.github.ajmcastro.telemetrydashboard

import android.app.Activity
import android.content.Context
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.versioning.CarAppApiLevels
import io.github.ajmcastro.telemetrydashboard.carapp.AlertSound
import io.github.ajmcastro.telemetrydashboard.carapp.Chime
import io.github.ajmcastro.telemetrydashboard.carapp.cards.CardsScreen
import io.github.ajmcastro.telemetrydashboard.carapp.screens.GaugesScreen
import io.github.ajmcastro.telemetrydashboard.carapp.screens.Live
import io.github.ajmcastro.telemetrydashboard.carapp.screens.Page
import io.github.ajmcastro.telemetrydashboard.data.history.History
import io.github.ajmcastro.telemetrydashboard.ui.parked.DashboardActivity

/** What only the personal flavour has. The store flavour has an empty twin of this file. */
object Extras {
    val dashboard: Class<out Activity>? = DashboardActivity::class.java

    /** Drawn instruments instead of rows, where the car can show them. Null if this page has nothing better than its rows. */
    fun screen(page: Page, api: Int): ((CarContext, Live) -> Screen)? = when {
        api >= CarAppApiLevels.LEVEL_8 -> { context, live -> CardsScreen(context, live, page) }
        api >= CarAppApiLevels.LEVEL_4 && page == Page.VEHICLE -> ::GaugesScreen
        else -> null
    }

    fun alertSound(context: Context): AlertSound? = Chime(context)

    /** Runs as long as the app listens to the car. */
    suspend fun whileListening(context: Context) = History.of(context).record()
}
