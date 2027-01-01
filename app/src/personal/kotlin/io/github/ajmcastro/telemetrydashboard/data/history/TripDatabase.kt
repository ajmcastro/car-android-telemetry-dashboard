package io.github.ajmcastro.telemetrydashboard.data.history

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.core.content.edit
import androidx.core.database.getDoubleOrNull
import androidx.core.database.getIntOrNull
import androidx.core.database.sqlite.transaction
import io.github.ajmcastro.telemetrydashboard.domain.insights.InsightKind
import io.github.ajmcastro.telemetrydashboard.domain.trips.Refuel
import io.github.ajmcastro.telemetrydashboard.domain.trips.RefuelStore
import io.github.ajmcastro.telemetrydashboard.domain.trips.Trip
import io.github.ajmcastro.telemetrydashboard.domain.trips.TripAlert
import io.github.ajmcastro.telemetrydashboard.domain.trips.TripPoint
import io.github.ajmcastro.telemetrydashboard.domain.trips.TripRecord
import io.github.ajmcastro.telemetrydashboard.domain.trips.TripStore
import io.github.ajmcastro.telemetrydashboard.domain.weather.Position

/**
 * Trips and refuellings in Android's own database. Four small tables don't need a library.
 *
 * @param limit bytes. When a trip begins and more is in use, the oldest trips go.
 */
class TripDatabase(context: Context, name: String? = "trips.db", private val limit: Long = LIMIT) :
    SQLiteOpenHelper(context, name, null, VERSION), TripStore, RefuelStore {

    override fun onConfigure(db: SQLiteDatabase) {
        db.setForeignKeyConstraintsEnabled(true)
        // Writing each second doesn't disturb a reader, and an ended app loses nothing.
        db.enableWriteAheadLogging()
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE trip (id INTEGER PRIMARY KEY, start INTEGER NOT NULL, end INTEGER NOT NULL, distance REAL NOT NULL, " +
                "moving INTEGER NOT NULL, top REAL NOT NULL, burnt REAL NOT NULL, fuel_from REAL, fuel_now REAL)",
        )
        db.execSQL(
            "CREATE TABLE point (trip INTEGER NOT NULL REFERENCES trip(id) ON DELETE CASCADE, time INTEGER NOT NULL, speed REAL NOT NULL, " +
                "distance REAL NOT NULL, gear INTEGER, fuel REAL, outside REAL, latitude REAL, longitude REAL, " +
                "PRIMARY KEY (trip, time)) WITHOUT ROWID",
        )
        db.execSQL(
            "CREATE TABLE alert (trip INTEGER NOT NULL REFERENCES trip(id) ON DELETE CASCADE, kind TEXT NOT NULL, since INTEGER NOT NULL, " +
                "until INTEGER NOT NULL, value REAL, minutes INTEGER NOT NULL, crosswind INTEGER NOT NULL, " +
                "PRIMARY KEY (trip, kind, since)) WITHOUT ROWID",
        )
        addRefuels(db)
    }

    /** Each version adds its steps here and keeps the trips. */
    override fun onUpgrade(db: SQLiteDatabase, from: Int, to: Int) {
        if (from < 2) addRefuels(db)
    }

    private fun addRefuels(db: SQLiteDatabase) =
        db.execSQL("CREATE TABLE refuel (id INTEGER PRIMARY KEY, time INTEGER NOT NULL, level_before REAL NOT NULL, level_after REAL NOT NULL, litres REAL)")

    private val preferences = context.getSharedPreferences("fuel", Context.MODE_PRIVATE)

    override var steady: Double?
        get() = preferences.getFloat(STEADY, -1f).takeIf { it >= 0 }?.toDouble()
        set(value) = preferences.edit { if (value == null) remove(STEADY) else putFloat(STEADY, value.toFloat()) }

    override fun newestRefuel(): Refuel? = refuels().firstOrNull()

    /** Newest first. */
    fun refuels(): List<Refuel> = readableDatabase.rawQuery("SELECT * FROM refuel ORDER BY time DESC", null).map {
        Refuel(it.getLong(0), it.getLong(1), it.getDouble(2), it.getDouble(3), it.getDoubleOrNull(4))
    }

    override fun add(refuel: Refuel): Refuel = refuel.copy(
        id = writableDatabase.insertOrThrow(
            "refuel", null,
            ContentValues().apply {
                put("time", refuel.time)
                put("level_before", refuel.before)
                put("level_after", refuel.after)
                put("litres", refuel.litres)
            },
        ),
    )

    override fun raise(id: Long, after: Double) = change(id, "level_after", after)

    /** @param litres from the pump, or null to leave this refuelling out. */
    fun pumped(id: Long, litres: Double?) = change(id, "litres", litres)

    private fun change(id: Long, column: String, value: Double?) {
        writableDatabase.update("refuel", ContentValues().apply { put(column, value) }, "id = ?", arrayOf("$id"))
    }

    override fun newest(): Trip? = trips("LIMIT 1").firstOrNull()

    /** Newest first. */
    fun trips(): List<Trip> = trips("")

    fun record(trip: Trip): TripRecord = TripRecord(
        trip,
        readableDatabase.rawQuery("SELECT * FROM point WHERE trip = ? ORDER BY time", arrayOf("${trip.id}")).map {
            val latitude = it.getDoubleOrNull(7)
            val longitude = it.getDoubleOrNull(8)
            TripPoint(
                it.getLong(1), it.getDouble(2), it.getDouble(3), it.getIntOrNull(4), it.getDoubleOrNull(5), it.getDoubleOrNull(6),
                if (latitude == null || longitude == null) null else Position(latitude, longitude),
            )
        },
        readableDatabase.rawQuery("SELECT * FROM alert WHERE trip = ? ORDER BY since", arrayOf("${trip.id}")).map {
            // Null for a kind of alert that this version no longer knows.
            InsightKind.entries.find { kind -> kind.name == it.getString(1) }?.let { kind ->
                TripAlert(kind, it.getLong(2), it.getLong(3), it.getDoubleOrNull(4), it.getInt(5), it.getInt(6) == 1)
            }
        }.filterNotNull(),
    )

    override fun begin(trip: Trip): Trip {
        while (used() > limit) {
            val oldest = trips("").lastOrNull() ?: break
            delete(oldest.id)
        }
        return trip.copy(id = writableDatabase.insertOrThrow("trip", null, trip.values()))
    }

    override fun save(trip: Trip, point: TripPoint, alerts: Collection<TripAlert>): Boolean = writableDatabase.transaction {
        if (update("trip", trip.values(), "id = ?", arrayOf("${trip.id}")) == 0) return@transaction false
        insertWithOnConflict(
            "point", null,
            ContentValues().apply {
                put("trip", trip.id)
                put("time", point.time)
                put("speed", point.speed)
                put("distance", point.distance)
                put("gear", point.gear)
                put("fuel", point.fuel)
                put("outside", point.outside)
                put("latitude", point.position?.latitude)
                put("longitude", point.position?.longitude)
            },
            SQLiteDatabase.CONFLICT_REPLACE,
        )
        for (alert in alerts) {
            insertWithOnConflict(
                "alert", null,
                ContentValues().apply {
                    put("trip", trip.id)
                    put("kind", alert.kind.name)
                    put("since", alert.from)
                    put("until", alert.to)
                    put("value", alert.value)
                    put("minutes", alert.minutes)
                    put("crosswind", alert.crosswind)
                },
                SQLiteDatabase.CONFLICT_REPLACE,
            )
        }
        true
    }

    override fun delete(id: Long) {
        writableDatabase.delete("trip", "id = ?", arrayOf("$id"))
    }

    fun deleteAll() {
        writableDatabase.delete("trip", null, null)
        // Deleted rows stay in the file until it is written anew.
        writableDatabase.execSQL("VACUUM")
    }

    /** Bytes in use, without the room that deleted trips left. */
    fun used(): Long {
        fun ask(what: String) = readableDatabase.rawQuery("PRAGMA $what", null).use { if (it.moveToFirst()) it.getLong(0) else 0 }
        return (ask("page_count") - ask("freelist_count")) * ask("page_size")
    }

    private fun trips(limit: String): List<Trip> =
        readableDatabase.rawQuery("SELECT * FROM trip ORDER BY start DESC $limit", null).map {
            Trip(
                it.getLong(0), it.getLong(1), it.getLong(2), it.getDouble(3), it.getLong(4), it.getDouble(5), it.getDouble(6),
                it.getDoubleOrNull(7), it.getDoubleOrNull(8),
            )
        }

    private fun Trip.values() = ContentValues().apply {
        put("start", start)
        put("end", end)
        put("distance", distance)
        put("moving", movingMillis)
        put("top", topSpeed)
        put("burnt", burnt)
        put("fuel_from", fuelFrom)
        put("fuel_now", fuelNow)
    }

    private fun <T> Cursor.map(read: (Cursor) -> T): List<T> = use { buildList { while (it.moveToNext()) add(read(it)) } }

    companion object {
        const val VERSION = 2
        const val STEADY = "steady"

        /** An hour of driving takes about 0.3 MB, so this is years. */
        const val LIMIT = 100L * 1024 * 1024
    }
}
