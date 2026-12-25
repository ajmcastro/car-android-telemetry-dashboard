package io.github.ajmcastro.telemetrydashboard.domain.trips

import io.github.ajmcastro.telemetrydashboard.domain.weather.Position
import java.time.Instant
import java.util.Locale

/**
 * A trip as a table for other programs: a comma between values, a point in numbers, times in UTC.
 *
 * @param hideEnds leaves out every position within a kilometre of both ends, because they show where somebody lives.
 */
fun TripRecord.toCsv(hideEnds: Boolean = true): String = buildString {
    append("time,speed_kmh,distance_km,gear,fuel_l,outside_c,latitude,longitude,alerts\n")
    val ends = listOfNotNull(points.firstNotNullOfOrNull { it.position }, points.asReversed().firstNotNullOfOrNull { it.position })
    fun shown(position: Position?) = position?.takeIf { !hideEnds || ends.all { end -> it.distanceTo(end) > HIDDEN } }
    for (point in points) {
        val position = shown(point.position)
        val active = alerts.filter { point.time in it.from..it.to }.joinToString(" ") { it.kind.name }
        val cells = listOf(
            Instant.ofEpochMilli(point.time).toString(), point.speed.text(1), point.distance.text(3), point.gear?.toString().orEmpty(),
            point.fuel.text(2), point.outside.text(1), position?.latitude.text(5), position?.longitude.text(5), active,
        )
        append(cells.joinToString(",")).append('\n')
    }
}

private const val HIDDEN = 1.0 // km

private fun Double?.text(digits: Int) = if (this == null) "" else String.format(Locale.ROOT, "%.${digits}f", this)
