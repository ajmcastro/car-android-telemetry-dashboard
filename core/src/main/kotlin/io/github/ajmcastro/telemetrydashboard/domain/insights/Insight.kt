package io.github.ajmcastro.telemetrydashboard.domain.insights

enum class Level { ADVISORY, CAUTION, WARNING }

/** What the app can tell the driver. In order of importance within one level. */
enum class InsightKind(val level: Level) {
    ICE(Level.CAUTION),
    HEAVY_RAIN(Level.CAUTION),
    SNOW(Level.CAUTION),
    FOG(Level.CAUTION),
    GUSTS(Level.CAUTION),
    LOW_FUEL(Level.ADVISORY),
    DATA_LOST(Level.ADVISORY),
}

data class Insight(
    val kind: InsightKind,
    /** The value behind it, in the unit of its rule. */
    val value: Double? = null,
    /** 0 for here and now, otherwise about how far ahead. */
    val minutes: Int = 0,
    /** For gusts: the wind comes from the side. */
    val crosswind: Boolean = false,
) {
    val level get() = kind.level
}

data class Insights(
    /** Most important first. */
    val active: List<Insight> = emptyList(),
    /** What can't be judged now, because a value is missing or old. Without this, "no alerts" would promise too much. */
    val unchecked: Set<InsightKind> = InsightKind.entries.toSet(),
)
