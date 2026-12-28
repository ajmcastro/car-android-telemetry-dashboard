package io.github.ajmcastro.telemetrydashboard.data.history

import io.github.ajmcastro.telemetrydashboard.domain.trips.Trip
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class HistoryTest {
    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun `the newest trip is known while recording, until it is deleted`() = runBlocking {
        val database = TripDatabase(context)
        val history = History(context, database)
        val trip = database.begin(Trip(start = 1, end = 1))
        val recording = launch { history.record() }
        assertEquals(trip, history.newest.first { it != null })
        assertEquals("ready before a screen asks", trip, history.track.first { it.trip != null }.trip)
        recording.cancelAndJoin()
        history.delete(trip)
        assertEquals(null, history.newest.value)
        assertEquals(Track(), history.track.value)
        database.close()
    }

    @Test
    fun `damaged storage empties the history but ends nothing`() = runBlocking {
        val database = TripDatabase(context)
        val history = History(context, database)
        val trip = database.begin(Trip(start = 1, end = 1))
        assertEquals(1, history.trips.first().size)
        database.writableDatabase.execSQL("DROP TABLE point")
        assertTrue(history.load(trip).points.isEmpty())
        database.writableDatabase.execSQL("DROP TABLE alert")
        database.writableDatabase.execSQL("DROP TABLE trip")
        assertTrue(history.trips.first().isEmpty())
        history.deleteAll()
        database.close()
    }
}
