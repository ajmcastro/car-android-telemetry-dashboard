package io.github.ajmcastro.telemetrydashboard.domain.weather

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException

/** Gets forecasts for some points, in the same order. Throws an [IOException] if it can't. */
fun interface WeatherService {
    suspend fun forecasts(places: List<Position>): List<Forecast>
}

/** Keeps one text between two runs of the app. */
interface TextStore {
    fun load(): String?
    fun save(text: String)
}

sealed interface Whereabouts {
    data object Unknown : Whereabouts
    data object NotAllowed : Whereabouts
    data object SwitchedOff : Whereabouts
    data class At(val fix: Fix) : Whereabouts
}

/** The weather here, on the way and at the saved places. Asks the service as rarely as is useful. */
class WeatherRepository(
    private val service: WeatherService,
    private val whereabouts: Flow<Whereabouts>,
    private val places: Flow<Map<Place, Position>>,
    private val store: TextStore,
    /** Milliseconds since 1970. */
    private val clock: () -> Long,
    private val demo: Boolean = false,
) {
    @Serializable
    private data class Point(/** Null for a point on the way. */ val place: Place?, val forecast: Forecast)

    @Serializable
    private data class Fetched(val at: Long, val points: List<Point>)

    private data class Wish(val place: Place?, val position: Position)

    /** Each collection starts afresh, from the stored forecast if there is one. */
    fun reports(): Flow<WeatherReport> = channelFlow {
        val state = State(restore())
        val news = Channel<Unit>(Channel.CONFLATED)
        launch {
            combine(whereabouts, places, ::Pair).collect { (where, places) ->
                state.update(where, places)
                news.trySend(Unit)
            }
        }
        // Positions keep arriving during a request. They must not interrupt it.
        while (true) {
            send(state.report())
            val wishes = state.wishes()
            if (state.due(wishes)) {
                state.finished(ask(wishes))
                send(state.report())
            }
            withTimeoutOrNull(TICK) { news.receive() }
        }
    }.conflate().distinctUntilChanged()

    private suspend fun ask(wishes: List<Wish>): Fetched? = try {
        val answers = service.forecasts(wishes.map { it.position })
        if (answers.size != wishes.size) throw IOException("Incomplete answer")
        Fetched(clock(), wishes.zip(answers) { wish, answer -> Point(wish.place, answer.copy(place = wish.position)) })
            .also { if (!demo) store.save(json.encodeToString(it)) }
    } catch (_: IOException) {
        null
    }

    /** Positions and answers arrive on different threads. */
    private inner class State(private var fetched: Fetched?) {
        private val track = Track()
        private var where: Whereabouts = Whereabouts.Unknown
        private var saved = emptyMap<Place, Position>()
        private var failures = 0
        private var lastTry: Long? = null

        private val here get() = if (where is Whereabouts.At) track.position(clock()) else null

        @Synchronized
        fun update(where: Whereabouts, places: Map<Place, Position>) {
            if (where is Whereabouts.At && where != this.where) track.add(where.fix)
            this.where = where
            saved = places
        }

        @Synchronized
        fun wishes(): List<Wish> = (listOfNotNull(here) + road().map { it.second }).map { Wish(null, it.rounded()) } +
            saved.map { (place, at) -> Wish(place, at.rounded()) }

        /** Minutes and the point where the car would be then. */
        private fun road(): List<Pair<Int, Position>> {
            val from = here ?: return emptyList()
            val course = track.course(clock()) ?: return emptyList()
            return AHEAD.map { it to from.moved(course.heading, course.speed * it / 60) }
        }

        @Synchronized
        fun due(wishes: List<Wish>): Boolean {
            if (wishes.isEmpty()) return false
            val now = clock()
            // A clock that was set back must not stop the weather.
            val last = fetched
            // The first position may be an old one, far from here. Then there is nothing to show, and no reason to wait.
            val lost = failures == 0 && here?.let { last?.near(it, null, USABLE_KM) == null } == true
            if (lastTry?.let { now - it in 0 until if (lost) SOON else pause(failures) } == true) return false
            return (last == null || failures > 0 || now - last.at !in 0 until MAX_AGE ||
                wishes.any { wish -> last.near(wish.position, wish.place, MOVED_KM) == null }).also { if (it) lastTry = now }
        }

        /** @param result null if the service couldn't be reached. */
        @Synchronized
        fun finished(result: Fetched?) {
            if (result == null) failures++ else {
                failures = 0
                fetched = result
            }
        }

        @Synchronized
        fun report(): WeatherReport {
            // Without a position, the last known place is the best guess. Far away from it, it says nothing.
            val near = here.let { if (it == null) fetched?.points?.firstOrNull { p -> p.place == null }?.forecast else fetched?.near(it, null, USABLE_KM) }
            return WeatherReport(
                state = when {
                    where == Whereabouts.NotAllowed -> WeatherState.NOT_ALLOWED
                    where == Whereabouts.SwitchedOff -> WeatherState.LOCATION_OFF
                    failures > 0 -> WeatherState.OFFLINE
                    here == null -> WeatherState.NO_POSITION
                    near == null -> WeatherState.LOADING
                    else -> WeatherState.READY
                },
                here = near,
                ahead = road().mapNotNull { (minutes, at) -> fetched?.near(at, null, MOVED_KM)?.let { Ahead(minutes, it) } },
                places = saved.keys.mapNotNull { place ->
                    fetched?.near(saved.getValue(place), place, MOVED_KM)?.let { place to it }
                }.toMap(),
                fetchedAt = fetched?.at,
                heading = track.course(clock())?.heading,
                demo = demo,
            )
        }

        private fun Fetched.near(at: Position, place: Place?, km: Double): Forecast? =
            points.filter { it.place == place }.map { it.forecast }
                .minByOrNull { it.place.distanceTo(at) }?.takeIf { it.place.distanceTo(at) <= km }
    }

    private fun restore(): Fetched? = if (demo) null else try {
        store.load()?.let { json.decodeFromString<Fetched>(it) }?.takeIf { clock() - it.at in 0..KEPT }
    } catch (_: IllegalArgumentException) {
        null // Written by another version.
    }

    private companion object {
        val AHEAD = listOf(10, 20, 30)
        const val TICK = 15_000L
        const val SOON = 10_000L
        const val MAX_AGE = 15 * 60_000L
        const val KEPT = 12 * 3_600_000L
        const val MOVED_KM = 10.0
        const val USABLE_KM = 25.0
        val json = Json { ignoreUnknownKeys = true }

        /** Between two requests: two minutes when all is well, otherwise 30 s and doubling up to 15 minutes. */
        fun pause(failures: Int): Long = if (failures == 0) 2 * 60_000L else minOf(MAX_AGE, 30_000L shl minOf(failures - 1, 5))
    }
}
