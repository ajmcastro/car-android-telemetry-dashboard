package io.github.ajmcastro.telemetrydashboard.data.history

import android.annotation.SuppressLint
import android.content.Context
import android.database.SQLException
import android.os.SystemClock
import io.github.ajmcastro.telemetrydashboard.conditions
import io.github.ajmcastro.telemetrydashboard.domain.trips.Trip
import io.github.ajmcastro.telemetrydashboard.domain.trips.TripRecord
import io.github.ajmcastro.telemetrydashboard.domain.trips.TripRecorder
import io.github.ajmcastro.telemetrydashboard.telemetry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

/** The trips of this car. They stay in it. */
class History internal constructor(private val context: Context, private val database: TripDatabase = TripDatabase(context)) {
    private val changes = MutableStateFlow(0)

    private val _newest = MutableStateFlow<Trip?>(null)

    /** The trip that is being recorded, or the last one. Known once recording has begun. */
    val newest: StateFlow<Trip?> = _newest

    /** One after another, so that deleting and recording never meet. */
    private val disk = Dispatchers.IO.limitedParallelism(1)

    /** Newest first. */
    val trips: Flow<List<Trip>> = changes.map { safely(emptyList()) { database.trips() } }.conflate().flowOn(disk)

    suspend fun load(trip: Trip): TripRecord = withContext(disk) { safely(TripRecord(trip, emptyList(), emptyList())) { database.record(trip) } }

    suspend fun delete(trip: Trip) = change {
        database.delete(trip.id)
        _newest.update { if (it?.id == trip.id) null else it }
    }

    suspend fun deleteAll() = change {
        database.deleteAll()
        _newest.value = null
    }

    /** Records until it is cancelled. Without room to write there are no trips, but the rest of the app goes on. */
    suspend fun record() = withContext(disk) {
        while (true) {
            try {
                follow()
            } catch (_: SQLException) {
                delay(RETRY)
            }
        }
    }

    private suspend fun follow(): Nothing {
        val recorder = TripRecorder(database)
        // A clock that starts at the right time and then doesn't jump, even if the car corrects its own.
        val offset = System.currentTimeMillis() - SystemClock.elapsedRealtime()
        var stored: Trip? = null
        while (true) {
            val now = offset + SystemClock.elapsedRealtime()
            val fix = context.conditions.fix.value?.takeIf { System.currentTimeMillis() - it.time < FRESH }
            recorder.record(now, context.telemetry.snapshots.value, context.conditions.insights.value, fix?.position)
            val newest = recorder.current
            if (newest != stored) {
                stored = newest
                _newest.value = newest
                changes.update { it + 1 }
            }
            delay(1_000)
        }
    }

    private suspend fun change(block: () -> Unit) {
        withContext(disk) { safely(Unit) { block() } }
        changes.update { it + 1 }
    }

    private fun <T> safely(otherwise: T, block: () -> T): T = try {
        block()
    } catch (_: SQLException) {
        otherwise
    }

    companion object {
        private const val RETRY = 60_000L
        private const val FRESH = 15_000L

        @SuppressLint("StaticFieldLeak") // It holds the application, which lives as long.
        @Volatile
        private var instance: History? = null

        fun of(context: Context): History = instance ?: synchronized(this) {
            instance ?: History(context.applicationContext).also { instance = it }
        }
    }
}
