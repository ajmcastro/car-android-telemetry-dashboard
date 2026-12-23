package io.github.ajmcastro.telemetrydashboard.carapp

/** What is known about the car's template host since the app was started. */
object CarAppHost {
    /** Decides which templates can be used. Null until the driving screen was opened once. */
    @Volatile
    var apiLevel: Int? = null
}
