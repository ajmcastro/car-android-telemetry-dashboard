package io.github.ajmcastro.telemetrydashboard.data

import io.github.ajmcastro.telemetrydashboard.domain.weather.Forecast
import io.github.ajmcastro.telemetrydashboard.domain.weather.Position
import io.github.ajmcastro.telemetrydashboard.domain.weather.Sky
import io.github.ajmcastro.telemetrydashboard.domain.weather.Slot
import io.github.ajmcastro.telemetrydashboard.domain.weather.WeatherService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.util.Locale

/**
 * Forecasts from [Open-Meteo](https://open-meteo.com), without a key and for non-commercial use. Only rounded
 * coordinates are sent.
 */
class OpenMeteoService(private val endpoint: String = "https://api.open-meteo.com/v1/forecast") : WeatherService {
    override suspend fun forecasts(places: List<Position>): List<Forecast> {
        fun list(value: (Position) -> Double) =
            places.joinToString(",") { "%.2f".format(Locale.ROOT, value(it.rounded())) }
        val url = "$endpoint?latitude=${list { it.latitude }}&longitude=${list { it.longitude }}" +
            "&minutely_15=$VALUES&forecast_minutely_15=9&hourly=$VALUES&forecast_hours=13&timeformat=unixtime&timezone=GMT"
        return parse(runInterruptible(Dispatchers.IO) { get(url) }, places)
    }

    private fun get(url: String): String {
        val connection = URI(url).toURL().openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            connection.setRequestProperty("User-Agent", "CanopyDrive")
            if (connection.responseCode != 200) throw IOException("Weather service answered ${connection.responseCode}")
            return connection.inputStream.bufferedReader().readText()
        } finally {
            connection.disconnect()
        }
    }

    @Serializable
    private class Answer(val elevation: Double? = null, @SerialName("minutely_15") val quarters: Table, @SerialName("hourly") val hours: Table)

    @Serializable
    private class Table(
        val time: List<Long>,
        @SerialName("temperature_2m") val temperature: List<Double?>,
        @SerialName("dew_point_2m") val dewPoint: List<Double?>,
        @SerialName("relative_humidity_2m") val humidity: List<Double?>,
        val precipitation: List<Double?>,
        val snowfall: List<Double?>,
        @SerialName("weather_code") val code: List<Int?>,
        @SerialName("wind_gusts_10m") val gusts: List<Double?>,
        @SerialName("wind_direction_10m") val windFrom: List<Double?>,
        val visibility: List<Double?>,
        @SerialName("is_day") val day: List<Int?>,
    ) {
        /**
         * Rain, snow, gusts and the weather code describe the time *before* each stamp, the rest the moment itself. So a
         * slot takes the former from the stamp where it ends. The last stamp only closes the slot before it.
         */
        fun slots(): List<Slot> = (0 until time.size - 1).map { i ->
            val perHour = 3600.0 / (time[i + 1] - time[i])
            Slot(
                start = time[i] * 1000, end = time[i + 1] * 1000,
                sky = code[i + 1]?.let(Sky::of),
                temperature = temperature[i], dewPoint = dewPoint[i], humidity = humidity[i],
                precipitation = precipitation[i + 1]?.times(perHour), snow = snowfall[i + 1]?.times(perHour),
                gusts = gusts[i + 1], windFrom = windFrom[i], visibility = visibility[i], day = day[i]?.let { it == 1 },
            )
        }
    }

    companion object {
        private const val VALUES = "temperature_2m,dew_point_2m,relative_humidity_2m,precipitation,snowfall,weather_code," +
            "wind_gusts_10m,wind_direction_10m,visibility,is_day"

        /** The height of every point at sea, in metres. Low land is hardly ever exactly this. */
        private const val SEA = 0.0
        private val json = Json { ignoreUnknownKeys = true }

        /** One place comes as an object, several as a list. */
        internal fun parse(text: String, places: List<Position>): List<Forecast> = try {
            val root = json.parseToJsonElement(text)
            (root as? JsonArray ?: listOf(root)).map { json.decodeFromJsonElement(Answer.serializer(), it) }
                .zip(places) { answer, place -> Forecast(place, answer.quarters.slots(), answer.hours.slots(), water = answer.elevation == SEA) }
        } catch (e: IllegalArgumentException) {
            throw IOException("Unreadable forecast", e)
        } catch (e: IndexOutOfBoundsException) {
            throw IOException("Incomplete forecast", e)
        }
    }
}
