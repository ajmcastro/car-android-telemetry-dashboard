package io.github.ajmcastro.telemetrydashboard.carapp.cards

import android.graphics.Color
import androidx.car.app.model.SectionedItemTemplate
import androidx.car.app.testing.TestCarContext
import io.github.ajmcastro.telemetrydashboard.carapp.screens.Live
import io.github.ajmcastro.telemetrydashboard.carapp.screens.Page
import io.github.ajmcastro.telemetrydashboard.data.history.Track
import io.github.ajmcastro.telemetrydashboard.domain.insights.Insight
import io.github.ajmcastro.telemetrydashboard.domain.insights.InsightKind
import io.github.ajmcastro.telemetrydashboard.domain.insights.Insights
import io.github.ajmcastro.telemetrydashboard.domain.model.Connection
import io.github.ajmcastro.telemetrydashboard.domain.model.Quality
import io.github.ajmcastro.telemetrydashboard.domain.model.Reading
import io.github.ajmcastro.telemetrydashboard.domain.model.Selector
import io.github.ajmcastro.telemetrydashboard.domain.model.Signal
import io.github.ajmcastro.telemetrydashboard.domain.model.TelemetrySnapshot
import io.github.ajmcastro.telemetrydashboard.domain.trips.FuelUse
import io.github.ajmcastro.telemetrydashboard.domain.trips.Trip
import io.github.ajmcastro.telemetrydashboard.domain.trips.TripPoint
import io.github.ajmcastro.telemetrydashboard.domain.weather.Ahead
import io.github.ajmcastro.telemetrydashboard.domain.weather.Forecast
import io.github.ajmcastro.telemetrydashboard.domain.weather.Place
import io.github.ajmcastro.telemetrydashboard.domain.weather.Position
import io.github.ajmcastro.telemetrydashboard.domain.weather.Sky
import io.github.ajmcastro.telemetrydashboard.domain.weather.Slot
import io.github.ajmcastro.telemetrydashboard.domain.weather.WeatherReport
import io.github.ajmcastro.telemetrydashboard.domain.weather.WeatherState
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DecksTest {
    private val hour = 3_600_000L
    private val now = 1_800_000_000_000 / hour * hour + 600_000
    private val car = MutableStateFlow(TelemetrySnapshot())
    private val weather = MutableStateFlow(WeatherReport())
    private val insights = MutableStateFlow(Insights())
    private val live = Live(car, weather, insights) { now }
    private val context = TestCarContext.createCarContext(RuntimeEnvironment.getApplication())
    private val decks = Decks(context, live)

    private fun forecast(celsius: Double, sky: Sky = Sky.RAIN, rain: Double = 1.0, view: Double = 9_000.0, gusts: Double = 30.0): Forecast {
        val start = now / hour * hour
        fun slot(from: Long, long: Long, more: Int) = Slot(from, from + long, sky, celsius + more, 0.0, 80.0, rain, 0.0, gusts, 90.0, view)
        return Forecast(Position(0.0, 0.0), List(8) { slot(start + it * 900_000L, 900_000, 0) }, List(12) { slot(start + it * hour, hour, it) })
    }

    private fun say(vararg values: Pair<Signal, Double>, demo: Boolean = false) {
        car.value = TelemetrySnapshot(Connection.CONNECTED, values.associate { it.first to Reading(it.second, 0, Quality.LIVE) }, demo)
    }

    private val driving = arrayOf(
        Signal.SPEED to 87.6, Signal.FUEL to 17.36, Signal.FUEL_CAPACITY to 56.0, Signal.FUEL_PERCENT to 31.0, Signal.RANGE to 179.5,
        Signal.OUTSIDE_TEMPERATURE to 5.75, Signal.SELECTOR to Selector.DRIVE.ordinal.toDouble(), Signal.GEAR to 4.0,
    )

    private val pages = listOf<() -> List<Section>>({ decks.gauges(Track()) }, decks::hours, decks::ahead, decks::rules)

    /** What a driver sees: the host shows six cards while the car moves. */
    private fun List<Section>.first() = get(0).cards.take(6)
    private fun List<Section>.card(name: String) = flatMap { it.cards }.first { it.name == name }

    @Test
    fun `the first six say what matters while driving`() {
        assertEquals(listOf("Fuel", "Range", "Gear", "Outside", "This drive", "Alerts"), decks.gauges(Track()).first().map { it.name })
        assertEquals(listOf("Possible ice", "Heavy rain", "Snow", "Fog", "Strong gusts", "Low fuel"), decks.rules().first().map { it.name })
        weather.value = WeatherReport(WeatherState.READY, forecast(5.0), listOf(Ahead(10, forecast(6.0))), mapOf(Place.HOME to forecast(9.0), Place.WORK to forecast(8.0)), now)
        assertEquals(listOf("+10 min", "+20 min", "+30 min", "Rain", "Home", "Work"), decks.ahead().first().map { it.name })
        assertEquals("Now", decks.hours().first()[0].name)
    }

    @Test
    fun `never more than a row of seven, with or without data`() {
        fun check() = pages.forEach { page ->
            val sections = page()
            assertEquals(2, sections.size)
            assertTrue(sections.all { it.cards.size in 5..7 })
            assertEquals("the car has room for seven in a row", 7, sections[0].cards.size)
        }
        check()
        say(*driving)
        weather.value = WeatherReport(WeatherState.READY, forecast(5.0), listOf(Ahead(10, forecast(6.0))), mapOf(Place.HOME to forecast(9.0)), now)
        check()
        weather.value = weather.value.copy(places = mapOf(Place.HOME to forecast(9.0), Place.WORK to forecast(8.0)))
        check()
    }

    @Test
    fun `shows the car as its own display does`() {
        say(*driving)
        val cards = decks.gauges(Track()).first()
        assertEquals(listOf("17", "180", "4", "5"), cards.take(4).map { it.number })
        assertEquals("of 56 L", cards[0].note)
        assertEquals("low in 120 km", cards[1].note)
        assertEquals(Selector.DRIVE.ordinal, (cards[2].art as Art.Gear).lever)
    }

    @Test
    fun `invents nothing`() {
        val cards = pages.flatMap { it() }.flatMap { it.cards }
        assertTrue(cards.filter { it.number.any(Char::isDigit) }.all { it.name in listOf("This drive", "Time", "Average use") && it.number == "0" })
        assertTrue(cards.none { it.warning })
        assertNull((decks.gauges(Track()).card("Alerts").art as Art.Notice).good)
        assertEquals("Not known now", decks.rules().first()[0].note)
    }

    @Test
    fun `the gear lever`() {
        fun gear(selector: Selector?, gear: Int?): String {
            say(*listOfNotNull(selector?.let { Signal.SELECTOR to it.ordinal.toDouble() }, gear?.let { Signal.GEAR to it.toDouble() }).toTypedArray())
            return decks.gauges(Track()).card("Gear").number
        }
        assertEquals(listOf("P", "R", "N", "D"), listOf(gear(Selector.PARK, 1), gear(Selector.REVERSE, -1), gear(Selector.NEUTRAL, 0), gear(Selector.DRIVE, null)))
        assertEquals(listOf("6", "R", "–"), listOf(gear(null, 6), gear(null, -1), gear(null, null)))
    }

    @Test
    fun `alerts show their own value where they belong`() {
        say(*driving)
        insights.value = Insights(listOf(Insight(InsightKind.HEAVY_RAIN, 8.1, 20), Insight(InsightKind.LOW_FUEL, 9.0)), emptySet())
        val rules = decks.rules()
        assertEquals("8.1" to "in 20 min", rules.card("Heavy rain").let { it.number to it.note })
        assertEquals(listOf("Heavy rain", "Low fuel"), rules[0].cards.filter { it.warning }.map { it.name })
        val gauges = decks.gauges(Track())
        assertEquals("Heavy rain in about 20 min (+1)", gauges.card("Alerts").note)
        assertTrue(gauges.card("Fuel").warning)
        insights.value = Insights(listOf(Insight(InsightKind.ICE, 2.0, 20)), emptySet())
        assertFalse("it isn't icy here yet", decks.gauges(Track()).card("Outside").warning)
    }

    @Test
    fun `mist isn't fog`() {
        weather.value = WeatherReport(WeatherState.READY, forecast(5.0, Sky.FOG, view = 4_000.0), fetchedAt = now)
        assertEquals("Mist", decks.hours().card("Now").note)
        assertFalse(decks.hours().card("Visibility").warning)
        weather.value = WeatherReport(WeatherState.READY, forecast(5.0, Sky.FOG, view = 400.0), fetchedAt = now)
        assertEquals("Fog", decks.hours().card("Now").note)
        assertTrue(decks.hours().card("Visibility").warning)
    }

    @Test
    fun `the line of temperature runs on from card to card`() {
        weather.value = WeatherReport(WeatherState.READY, forecast(5.0), fetchedAt = now)
        val line = decks.hours().first().take(4).map { (it.art as Art.Weather).curve!! }
        for (i in 1..3) assertEquals(line[i - 1][2], line[i][0], 0.0001f)
        assertTrue(line.flatten().all { it in 0f..1f })
    }

    @Test
    fun `the wind as the car meets it`() {
        weather.value = WeatherReport(WeatherState.READY, forecast(5.0), fetchedAt = now)
        assertEquals(90, (decks.rules().card("Gusts from E").art as Art.Wind).from)
        weather.value = weather.value.copy(heading = 0.0)
        decks.rules().card("Gusts from right")
        weather.value = weather.value.copy(heading = 355.0)
        assertEquals("N", decks.gauges(Track()).card("Heading").number)
        weather.value = weather.value.copy(heading = 270.0)
        decks.rules().card("Gusts from behind")
    }

    @Test
    fun `says why there is nothing ahead`() {
        weather.value = WeatherReport(WeatherState.READY, forecast(5.0), listOf(Ahead(10, forecast(6.0)), Ahead(20, forecast(14.0).copy(water = true))), fetchedAt = now)
        assertEquals(listOf("Rain", "Straight on is the sea"), decks.ahead().first().take(2).map { it.note })
        weather.value = weather.value.copy(ahead = emptyList())
        assertEquals("after some driving", decks.ahead().first()[0].note)
        weather.value = WeatherReport(WeatherState.OFFLINE)
        assertEquals("No connection to the weather service", decks.hours().first()[0].note)
    }

    @Test
    fun `the drive, and the average use only when it is known`() {
        val trip = Trip(1, now - 27 * 60_000, now, 24.4, 21 * 60_000, fuelFrom = 43.0, fuelNow = 41.2)
        val points = List(200) { TripPoint(now - (200 - it) * 1_000L, 50.0 + it % 20, it * 0.1, fuel = 43.0 - it * 0.009, outside = 10.0) }
        val short = decks.gauges(Track(trip, points, FuelUse(77.0, 5.0)))
        assertEquals("24" to "27 min", short.card("This drive").let { it.number to it.note })
        assertEquals(listOf("77", "of 100 km needed"), short.card("Average use").let { listOf(it.number, it.note) })
        assertEquals("−1.8", short[1].cards.first { it.name == "Fuel" }.number)
        assertEquals("corrected by the pump", "−1.5", decks.gauges(Track(trip, points, scale = 0.83))[1].cards.first { it.name == "Fuel" }.number)
        assertEquals("21 min moving", short.card("Time").note)
        assertEquals(listOf("7.5", "≈ over 312 km"), decks.gauges(Track(trip, points, FuelUse(312.0, 23.4))).card("Average use").let { listOf(it.number, it.note) })
        val over = decks.gauges(Track(trip.copy(end = now - 11 * 60_000), points))
        assertEquals("a drive that ended isn't this drive", "0", over.card("This drive").number)
    }

    @Test
    fun `a new speed alone is no new picture`() {
        say(*driving)
        val before = decks.gauges(Track())
        say(*driving, Signal.SPEED to 91.0, Signal.FUEL to 17.4)
        assertEquals(before, decks.gauges(Track()))
    }

    @Test
    fun `every kind of card can be drawn, and a full tank fills the scale`() {
        for (sky in Sky.entries + null) for (night in listOf(true, false)) Card("Now", Art.Weather(sky, night), Tone.RAIN, "5°").draw()
        for (good in listOf(true, false, null)) Card("Alerts", Art.Notice(good), Tone.WIND, note = "Something long enough for more than one line of words").draw()
        listOf(Art.Trace(emptyList()), Art.Trace(listOf(null, 0.2f, 0.4f, null, 1f)), Art.Columns(emptyList()), Art.Columns(listOf(null, 0f, 2f), 0.5f), Art.Compass(null), Art.Wind(null), Art.Gear(null), Art.Scale(null))
            .forEach { Card("Name", it, Tone.CAR, "1", "km").draw() }
        fun top(part: Float) = Card("Fuel", Art.Dial(part), Tone.CAR, "1").draw().getPixel(112, 56)
        assertTrue(Color.blue(top(0.9f)) > 150)
        assertNotEquals(top(0.9f), top(0.2f))
    }

    @Test
    fun `names a demo`() {
        say(*driving)
        val screen = CardsScreen(context, live, Page.VEHICLE)
        assertEquals("Gauges", (screen.onGetTemplate() as SectionedItemTemplate).header!!.title.toString())
        say(*driving, demo = true)
        assertEquals("DEMO · Gauges", (screen.onGetTemplate() as SectionedItemTemplate).header!!.title.toString())
    }
}
