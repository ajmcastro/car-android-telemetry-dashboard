package io.github.ajmcastro.telemetrydashboard

import android.app.Activity
import android.content.Context
import io.github.ajmcastro.telemetrydashboard.carapp.AlertSound

/** The personal flavour has a parked dashboard and records trips here. Google's rule PE-1 allows neither in a reviewed app. */
object Extras {
    val dashboard: Class<out Activity>? = null

    /** Whether a reviewer accepts a sound besides the notification isn't known. */
    @Suppress("UNUSED_PARAMETER")
    fun alertSound(context: Context): AlertSound? = null

    @Suppress("UNUSED_PARAMETER", "RedundantSuspendModifier")
    suspend fun whileListening(context: Context) = Unit
}
