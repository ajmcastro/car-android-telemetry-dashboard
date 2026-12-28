package io.github.ajmcastro.telemetrydashboard

import android.app.Activity
import android.content.Context
import androidx.car.app.CarContext
import androidx.car.app.Screen
import io.github.ajmcastro.telemetrydashboard.carapp.AlertSound
import io.github.ajmcastro.telemetrydashboard.carapp.screens.Live
import io.github.ajmcastro.telemetrydashboard.carapp.screens.Page

/** The personal flavour has a parked dashboard and records trips here. Google's rule PE-1 allows neither in a reviewed app. */
object Extras {
    val dashboard: Class<out Activity>? = null

    /** Values of the car are outside the weather category (PC-1), and whether a reviewer accepts drawn charts (IU-1) isn't known. */
    @Suppress("UNUSED_PARAMETER")
    fun screen(page: Page, api: Int): ((CarContext, Live) -> Screen)? = null

    /** Whether a reviewer accepts a sound besides the notification isn't known. */
    @Suppress("UNUSED_PARAMETER")
    fun alertSound(context: Context): AlertSound? = null

    @Suppress("UNUSED_PARAMETER", "RedundantSuspendModifier")
    suspend fun whileListening(context: Context) = Unit
}
