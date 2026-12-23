package io.github.ajmcastro.telemetrydashboard.carapp.screens

import androidx.annotation.StringRes
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.Pane
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import io.github.ajmcastro.telemetrydashboard.R

/**
 * First screen while driving. It has no data source yet, and says so.
 *
 * Row titles never change; values go in the second line. The host counts an update with other titles as a new
 * template and closes the app after five.
 */
class NowScreen(carContext: CarContext) : Screen(carContext) {
    // The replacement, setHeader, needs Car API 7. The level of the target car is measured in M2; these work everywhere.
    @Suppress("DEPRECATION")
    override fun onGetTemplate(): Template {
        val pane = Pane.Builder()
            .addRow(row(R.string.now_weather_title, R.string.now_weather_none))
            .addRow(row(R.string.now_vehicle_title, R.string.now_vehicle_none))
            .build()
        return PaneTemplate.Builder(pane)
            .setTitle(carContext.getString(R.string.app_name))
            .setHeaderAction(Action.APP_ICON)
            .build()
    }

    private fun row(@StringRes title: Int, @StringRes value: Int): Row =
        Row.Builder()
            .setTitle(carContext.getString(title))
            .addText(carContext.getString(value))
            .build()
}
