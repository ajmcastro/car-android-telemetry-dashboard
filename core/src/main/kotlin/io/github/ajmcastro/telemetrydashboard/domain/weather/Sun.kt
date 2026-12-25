package io.github.ajmcastro.telemetrydashboard.domain.weather

import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin

/** Degrees of the sun above the horizon, negative at night. Exact to about a degree, which is enough for the colour of a sky. */
fun sunAltitude(place: Position, time: Long): Double {
    val days = time / 86_400_000.0 - 10_957.5 // Since noon of 1 January 2000.
    val anomaly = rad(357.529 + 0.98560028 * days)
    val longitude = rad(280.459 + 0.98564736 * days + 1.915 * sin(anomaly) + 0.020 * sin(2 * anomaly))
    val tilt = rad(23.439)
    val declination = asin(sin(tilt) * sin(longitude))
    val ascension = kotlin.math.atan2(cos(tilt) * sin(longitude), cos(longitude))
    val hour = rad(280.46062 + place.longitude + 360.98564737 * days) - ascension
    val latitude = rad(place.latitude)
    return asin(sin(latitude) * sin(declination) + cos(latitude) * cos(declination) * cos(hour)) * 180 / PI
}

private fun rad(degrees: Double) = degrees * PI / 180
