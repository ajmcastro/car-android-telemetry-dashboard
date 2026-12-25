package io.github.ajmcastro.telemetrydashboard.domain.trips

/** One stretch of a line in a chart, without holes. */
typealias Stretch = List<Pair<Long, Double>>

/**
 * A value of a trip as lines for a chart.
 *
 * Nobody knows what happened while the car said nothing, so the line has a hole there. A stop is no hole: the car stood.
 *
 * @param buckets a chart needs no more steps than it has room for. Each keeps its lowest and highest value.
 */
fun List<TripPoint>.trend(buckets: Int = 300, value: (TripPoint) -> Double?): List<Stretch> {
    val stretches = mutableListOf<MutableList<Pair<Long, Double>>>()
    var before: TripPoint? = null
    for (point in this) {
        val now = value(point)
        val previous = before
        before = point
        if (now == null) {
            if (stretches.lastOrNull()?.isNotEmpty() == true) stretches += mutableListOf<Pair<Long, Double>>()
            continue
        }
        val hole = previous != null && point.time - previous.time > HOLE
        if (stretches.isEmpty() || hole && previous.speed > 0 && stretches.last().isNotEmpty()) stretches += mutableListOf<Pair<Long, Double>>()
        // The value of the stop holds until the car moves again.
        if (hole && previous.speed == 0.0) stretches.last().lastOrNull()?.let { stretches.last() += point.time - 1_000 to it.second }
        stretches.last() += point.time to now
    }
    val width = if (isEmpty()) 1 else ((last().time - first().time) / buckets).coerceAtLeast(1)
    return stretches.filter { it.isNotEmpty() }.map { stretch ->
        if (stretch.size <= 2) stretch else
            stretch.groupBy { (it.first - first().time) / width }.values.flatMap { group ->
                listOf(group.minBy { it.second }, group.maxBy { it.second }).distinct().sortedBy { it.first }
            }
    }
}

private const val HOLE = 5_000L
