package io.github.ajmcastro.telemetrydashboard.domain.weather

import kotlinx.serialization.Serializable
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt

@Serializable
data class Position(val latitude: Double, val longitude: Double) {
    /** To two decimals, which is about 1 km. Nothing more exact is sent or stored. */
    fun rounded() = Position(round(latitude * 100) / 100, round(longitude * 100) / 100)

    /** Kilometres, in a straight line. */
    fun distanceTo(other: Position): Double {
        val a = sin((other.latitude - latitude).rad / 2).pow(2) +
            cos(latitude.rad) * cos(other.latitude.rad) * sin((other.longitude - longitude).rad / 2).pow(2)
        return 2 * EARTH * asin(sqrt(a.coerceIn(0.0, 1.0)))
    }

    /** Degrees, clockwise from north. */
    fun bearingTo(other: Position): Double {
        val turn = (other.longitude - longitude).rad
        val y = sin(turn) * cos(other.latitude.rad)
        val x = cos(latitude.rad) * sin(other.latitude.rad) - sin(latitude.rad) * cos(other.latitude.rad) * cos(turn)
        return (atan2(y, x) * 180 / PI + 360) % 360
    }

    fun moved(bearing: Double, km: Double): Position {
        val way = km / EARTH
        val lat = asin(sin(latitude.rad) * cos(way) + cos(latitude.rad) * sin(way) * cos(bearing.rad))
        val lon = longitude.rad + atan2(sin(bearing.rad) * sin(way) * cos(latitude.rad), cos(way) - sin(latitude.rad) * sin(lat))
        return Position(lat * 180 / PI, (lon * 180 / PI + 540) % 360 - 180)
    }
}

private const val EARTH = 6371.0 // km
private val Double.rad get() = this * PI / 180

/** Where the car was. [time] is in milliseconds since 1970. */
data class Fix(val position: Position, val time: Long, /** Metres. */ val accuracy: Double = 10.0)

/**
 * Direction and speed as the crow flies, over the last kilometres. Bends and short stops average out.
 *
 * With only the approximate location allowed, Android gives a blurred position about every ten minutes. Between two of
 * those the car is assumed to go on as before.
 */
class Track {
    data class Course(val heading: Double, /** km/h */ val speed: Double)

    private val fixes = ArrayDeque<Fix>()

    fun add(fix: Fix) {
        // A jump back in time, or a long break: what was before says nothing any more.
        fixes.lastOrNull()?.let { if (fix.time < it.time || fix.time - it.time > fix.patience) fixes.clear() }
        fixes += fix
        while (fixes.size > 2 && fix.time - fixes[1].time > WINDOW) fixes.removeFirst()
    }

    /** Null while standing, or while the position is too vague to tell. */
    fun course(now: Long): Course? {
        val last = fixes.lastOrNull() ?: return null
        val first = fixes.first()
        if (now - last.time > last.patience || last.time == first.time) return null
        val km = first.position.distanceTo(last.position)
        if (km < maxOf(MIN_KM, 3 * maxOf(first.accuracy, last.accuracy) / 1000)) return null
        val speed = km / ((last.time - first.time) / 3_600_000.0)
        return if (speed < MIN_SPEED) null else Course(first.position.bearingTo(last.position), speed.coerceAtMost(MAX_SPEED))
    }

    /** Where the car should be by now. */
    fun position(now: Long): Position? {
        val last = fixes.lastOrNull() ?: return null
        val course = course(now) ?: return last.position
        return last.position.moved(course.heading, course.speed * (now - last.time).coerceAtLeast(0) / 3_600_000)
    }

    private val Fix.patience get() = if (accuracy >= VAGUE) 15 * 60_000L else 3 * 60_000L

    private companion object {
        const val WINDOW = 4 * 60_000L
        const val VAGUE = 500.0 // m
        const val MIN_KM = 1.0
        const val MIN_SPEED = 20.0
        const val MAX_SPEED = 130.0
    }
}
