package io.github.ajmcastro.telemetrydashboard

import android.app.Application
import android.content.Context
import io.github.ajmcastro.telemetrydashboard.data.telemetry.Telemetry
import io.github.ajmcastro.telemetrydashboard.data.weather.Conditions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Holds what lives as long as the app does. */
class CanopyApp : Application() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val telemetry by lazy { Telemetry(this, scope) }
    val conditions by lazy { Conditions(this, telemetry, scope) }
}

val Context.telemetry: Telemetry get() = (applicationContext as CanopyApp).telemetry
val Context.conditions: Conditions get() = (applicationContext as CanopyApp).conditions
