package io.github.ajmcastro.telemetrydashboard.domain.weather

import io.github.ajmcastro.telemetrydashboard.domain.insights.Thresholds
import kotlinx.serialization.Serializable

/** The sky in words. Order has no meaning. */
@Serializable
enum class Sky {
    CLEAR, PARTLY_CLOUDY, CLOUDY, FOG, DRIZZLE, RAIN, HEAVY_RAIN, FREEZING_RAIN, SNOW, THUNDERSTORM;

    companion object {
        /** From the weather codes of the WMO, as Open-Meteo uses them. */
        fun of(code: Int): Sky? = when (code) {
            0, 1 -> CLEAR
            2 -> PARTLY_CLOUDY
            3 -> CLOUDY
            45, 48 -> FOG
            51, 53, 55 -> DRIZZLE
            56, 57, 66, 67 -> FREEZING_RAIN
            61, 63, 80, 81 -> RAIN
            65, 82 -> HEAVY_RAIN
            71, 73, 75, 77, 85, 86 -> SNOW
            95, 96, 97, 99 -> THUNDERSTORM
            else -> null
        }
    }
}

/** What is expected between [start] and [end], in milliseconds since 1970. Null means that the service doesn't know. */
@Serializable
data class Slot(
    val start: Long,
    val end: Long,
    val sky: Sky?,
    /** °C */
    val temperature: Double?,
    val dewPoint: Double?,
    /** Percent. */
    val humidity: Double?,
    /** Rain and melted snow, mm per hour. */
    val precipitation: Double?,
    /** Fresh snow, cm per hour. */
    val snow: Double?,
    /** km/h */
    val gusts: Double?,
    /** Where the wind comes from, in degrees. */
    val windFrom: Double?,
    /** Metres. */
    val visibility: Double?,
    /** The sun is up. Null if unknown. */
    val day: Boolean? = null,
) {
    /** The sky says fog, yet one can see further than a kilometre: that is mist. The two values come from different models and often disagree. */
    val mist: Boolean get() = sky == Sky.FOG && visibility != null && visibility >= Thresholds.FOG
}

@Serializable
data class Forecast(
    val place: Position,
    /** The next two hours in quarters. */
    val quarters: List<Slot>,
    /** The next hours, one by one. */
    val hours: List<Slot>,
    /** Probably at sea, where no road leads. */
    val water: Boolean = false,
) {
    /** The finest that covers this moment. */
    fun at(time: Long): Slot? = (quarters + hours).firstOrNull { time >= it.start && time < it.end }
}

enum class WeatherState {
    /** The first forecast is on its way. */
    LOADING,

    /** The car hasn't said where it is yet. */
    NO_POSITION,
    NOT_ALLOWED,

    /** Location is switched off for the whole car. */
    LOCATION_OFF,
    READY,

    /** The service couldn't be reached. An older forecast may still be there. */
    OFFLINE,
}

/** A point on the way, reached in about [minutes]. */
data class Ahead(val minutes: Int, val forecast: Forecast)

data class WeatherReport(
    val state: WeatherState = WeatherState.LOADING,
    val here: Forecast? = null,
    val ahead: List<Ahead> = emptyList(),
    val places: Map<Place, Forecast> = emptyMap(),
    /** When the forecast was fetched, in milliseconds since 1970. */
    val fetchedAt: Long? = null,
    /** Direction of travel in degrees, if it is known. */
    val heading: Double? = null,
    /** Invented values. Every screen has to say so. */
    val demo: Boolean = false,
)

/** Places the user can keep. Fixed names, so that nothing has to be typed in the car. */
@Serializable
enum class Place { HOME, WORK }
