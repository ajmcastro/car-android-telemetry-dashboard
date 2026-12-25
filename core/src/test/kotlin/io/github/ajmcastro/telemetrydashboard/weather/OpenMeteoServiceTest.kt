package io.github.ajmcastro.telemetrydashboard.weather

import com.sun.net.httpserver.HttpServer
import io.github.ajmcastro.telemetrydashboard.data.OpenMeteoService
import io.github.ajmcastro.telemetrydashboard.domain.weather.Position
import io.github.ajmcastro.telemetrydashboard.domain.weather.Sky
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress

/** Against a server on this computer and an answer recorded on 24 December 2026. The real service is never asked. */
class OpenMeteoServiceTest {
    private val recorded = javaClass.getResource("/open-meteo-berlin-bergen.json")!!.readText()
    private var status = 200
    private var body = recorded
    private var query = ""
    private val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0).apply {
        createContext("/") {
            query = it.requestURI.query
            val bytes = body.toByteArray()
            it.sendResponseHeaders(status, bytes.size.toLong())
            it.responseBody.use { out -> out.write(bytes) }
        }
        start()
    }
    private val service = OpenMeteoService("http://${server.address.hostString}:${server.address.port}/v1/forecast")
    private val cities = listOf(Position(52.520008, 13.404954), Position(60.39, 5.32))

    @After
    fun stop() = server.stop(0)

    @Test
    fun `sends rounded coordinates and nothing else about the user`() = runBlocking {
        service.forecasts(cities)
        assertTrue(query, query.startsWith("latitude=52.52,60.39&longitude=13.40,5.32&"))
        assertFalse(query, "52.520" in query)
    }

    @Test
    fun `reads both places`() = runBlocking {
        val (berlin, bergen) = service.forecasts(cities)
        assertEquals(cities[0], berlin.place)
        assertEquals(8, berlin.quarters.size)
        assertEquals(12, bergen.hours.size)
        assertFalse(berlin.water || bergen.water)
        assertEquals(false, berlin.quarters[0].day)
        assertEquals(7.0, bergen.quarters[0].temperature!!, 0.0)
        assertEquals(12_400.0, bergen.quarters[0].visibility!!, 0.0)
    }

    @Test
    fun `rain belongs to the time before its stamp`() = runBlocking {
        val quarters = service.forecasts(cities)[0].quarters
        // Rain is stamped 1798132500, so it falls in the quarter that starts at 1798131600.
        assertEquals(listOf(Sky.CLOUDY, Sky.CLOUDY, Sky.RAIN), quarters.take(3).map { it.sky })
        assertEquals(1798131600_000, quarters[2].start)
        assertEquals(1798132500_000, quarters[2].end)
    }

    @Test
    fun `amounts become rates per hour, and gaps stay gaps`() {
        fun table(step: Int) = """{"time":[0,$step],"temperature_2m":[1,2],"dew_point_2m":[0,0],"relative_humidity_2m":[90,91],
            "precipitation":[9,2.5],"snowfall":[9,0.5],"weather_code":[0,65],"wind_gusts_10m":[1,70],
            "wind_direction_10m":[10,20],"visibility":[null,null],"is_day":[0,1]}"""
        body = """{"elevation":0.0,"minutely_15":${table(900)},"hourly":${table(3600)}}"""
        val forecast = runBlocking { service.forecasts(cities.take(1)) }.single()
        val quarter = forecast.quarters.single()
        assertEquals(10.0, quarter.precipitation!!, 0.0)
        assertEquals(2.0, quarter.snow!!, 0.0)
        assertEquals(70.0, quarter.gusts!!, 0.0)
        assertEquals(Sky.HEAVY_RAIN, quarter.sky)
        assertEquals(null, quarter.visibility)
        assertEquals(false, quarter.day)
        assertTrue("height 0 is the sea", forecast.water)
        assertEquals(2.5, forecast.hours.single().precipitation!!, 0.0)
        assertEquals("quarters first", quarter, forecast.at(0))
        assertEquals("then hours", forecast.hours.single(), forecast.at(900_000))
        assertEquals(null, forecast.at(3_600_000))
    }

    @Test
    fun `every failure is an IOException`() {
        fun fails() = assertThrows(IOException::class.java) { runBlocking { service.forecasts(cities) } }
        status = 429
        fails()
        status = 200
        for (bad in listOf("", "<html>", "{}", "[]x", """{"error":true,"reason":"no"}""")) {
            body = bad
            fails()
        }
        body = recorded
        server.stop(0)
        fails()
    }
}
