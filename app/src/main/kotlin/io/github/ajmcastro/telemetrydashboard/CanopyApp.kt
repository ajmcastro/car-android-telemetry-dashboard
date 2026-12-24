package io.github.ajmcastro.telemetrydashboard

import android.app.Application
import android.content.Context
import io.github.ajmcastro.telemetrydashboard.data.telemetry.Telemetry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Holds what lives as long as the app does. */
class CanopyApp : Application() {
    val telemetry by lazy { Telemetry(this, CoroutineScope(SupervisorJob() + Dispatchers.Default)) }
}

val Context.telemetry: Telemetry get() = (applicationContext as CanopyApp).telemetry
