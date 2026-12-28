package io.github.ajmcastro.telemetrydashboard.carapp.screens

import android.app.Activity
import android.content.Intent
import androidx.car.app.CarContext
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.ParkedOnlyOnClickListener
import androidx.car.app.model.Template
import io.github.ajmcastro.telemetrydashboard.Extras
import io.github.ajmcastro.telemetrydashboard.R
import io.github.ajmcastro.telemetrydashboard.carapp.CarAppHost
import io.github.ajmcastro.telemetrydashboard.carapp.alertLines
import io.github.ajmcastro.telemetrydashboard.carapp.icon
import io.github.ajmcastro.telemetrydashboard.carapp.slotLine
import io.github.ajmcastro.telemetrydashboard.carapp.vehicleLine
import io.github.ajmcastro.telemetrydashboard.carapp.weatherLines
import io.github.ajmcastro.telemetrydashboard.ui.setup.SetupActivity

/** Where the lines of the first screen lead, in their order. */
enum class Page { WEATHER, AHEAD, ALERTS, VEHICLE }

/** First screen while driving: everything in four lines. They lead to more. */
class NowScreen(carContext: CarContext, live: Live) : ListScreen(carContext, live) {
    override fun lines(): List<Line> {
        val now = live.clock()
        val weather = live.weather.value
        val insights = live.insights.value
        val last = weather.ahead.lastOrNull { !it.forecast.water }
        val ahead = last?.let { slotLine(carContext, it.forecast.at(now + it.minutes * 60_000L), weather.demo) }
        return listOf(
            Line(carContext.getString(R.string.now_weather_title), weatherLines(carContext, weather, now), weather.here?.at(now).icon),
            Line(
                carContext.getString(R.string.now_ahead_title),
                listOf(
                    when {
                        last != null && ahead != null -> carContext.getString(R.string.ahead_summary, last.minutes, ahead)
                        last == null && weather.ahead.isNotEmpty() -> carContext.getString(R.string.ahead_water)
                        else -> carContext.getString(R.string.ahead_none)
                    },
                ),
                R.drawable.ic_road,
            ),
            Line(carContext.getString(R.string.now_alerts_title), alertLines(carContext, insights), R.drawable.ic_alert),
            Line(carContext.getString(R.string.now_vehicle_title), listOf(vehicleLine(carContext, live.snapshots.value)), R.drawable.ic_car),
        )
    }

    override fun onClick(index: Int): (() -> Unit)? {
        val page = Page.entries[index]
        val screen = Extras.screen(page, CarAppHost.apiLevel ?: 0) ?: when (page) {
            Page.WEATHER -> ::HoursScreen
            Page.AHEAD -> ::AheadScreen
            Page.ALERTS -> ::AlertsScreen
            Page.VEHICLE -> return null
        }
        return { screenManager.push(screen(carContext, live)) }
    }

    // The replacement, setHeader, needs Car API 7. These work in every car.
    @Suppress("DEPRECATION")
    override fun onGetTemplate(): Template {
        val setup = Action.Builder()
            // The host allows words on one button only.
            .apply {
                if (Extras.dashboard == null) setTitle(carContext.getString(R.string.setup_open)) else setIcon(icon(R.drawable.ic_settings))
            }
            .setOnClickListener(ParkedOnlyOnClickListener.create { open(SetupActivity::class.java) })
            .build()
        return ListTemplate.Builder()
            .setSingleList(list())
            .setTitle(carContext.getString(R.string.app_name))
            .setHeaderAction(Action.APP_ICON)
            .setActionStrip(
                ActionStrip.Builder().apply {
                    if (Extras.dashboard != null) addAction(dashboard())
                    addAction(setup)
                }.build(),
            )
            .build()
    }

    private fun dashboard() = Action.Builder()
        .setTitle(carContext.getString(R.string.dashboard_open))
        .setOnClickListener(ParkedOnlyOnClickListener.create { open(Extras.dashboard!!) })
        .build()

    /** From the app's own context: carContext belongs to the host's virtual display, where Android 15 allows no activity. */
    private fun open(activity: Class<out Activity>) = carContext.applicationContext.let {
        it.startActivity(Intent(it, activity).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
