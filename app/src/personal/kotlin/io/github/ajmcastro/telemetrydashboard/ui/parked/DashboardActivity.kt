package io.github.ajmcastro.telemetrydashboard.ui.parked

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import io.github.ajmcastro.telemetrydashboard.R
import io.github.ajmcastro.telemetrydashboard.conditions
import io.github.ajmcastro.telemetrydashboard.data.history.History
import io.github.ajmcastro.telemetrydashboard.data.telemetry.TelemetryService
import io.github.ajmcastro.telemetrydashboard.domain.model.Signal
import io.github.ajmcastro.telemetrydashboard.domain.trips.Trip
import io.github.ajmcastro.telemetrydashboard.domain.trips.TripRecord
import io.github.ajmcastro.telemetrydashboard.domain.trips.toCsv
import io.github.ajmcastro.telemetrydashboard.simulator.Scenario
import io.github.ajmcastro.telemetrydashboard.simulator.simulatedTrips
import io.github.ajmcastro.telemetrydashboard.telemetry
import io.github.ajmcastro.telemetrydashboard.ui.setup.SetupActivity
import io.github.ajmcastro.telemetrydashboard.ui.setup.drivingRestrictions
import io.github.ajmcastro.telemetrydashboard.ui.theme.CanopyTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * The parked dashboard. Only in the personal flavour, because Google's rule PE-1 allows no such screen in a reviewed app.
 *
 * The system covers it while driving. The app also hides its content by itself, because on Android 13 that cover only
 * pauses the screen below it.
 */
class DashboardActivity : ComponentActivity() {
    private val history by lazy { History.of(this) }
    private var restricted by mutableStateOf(false)
    private var time by mutableLongStateOf(System.currentTimeMillis())
    private var note by mutableStateOf<Int?>(null)
    private var saving: Trip? = null

    private val choosePlace = registerForActivityResult(CreateDocument("text/csv")) { place ->
        val trip = saving
        saving = null
        // Cars often have nothing that manages files. They then answer the same way as somebody who changed their mind.
        when {
            place == null -> note = R.string.trip_no_place
            trip != null -> save(trip, place)
            else -> note = R.string.trip_not_saved // The screen was made anew meanwhile, for example for the night.
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { drivingRestrictions(applicationContext).collect { restricted = it } }
                launch {
                    while (true) {
                        time = System.currentTimeMillis()
                        delay(15_000)
                    }
                }
                // As on the driving screen: from here on, the app also listens behind other apps.
                telemetry.snapshots.map { it.current(Signal.IGNITION) }.distinctUntilChanged().collect {
                    if (it == 1.0) TelemetryService.start(this@DashboardActivity)
                }
            }
        }
        setContent {
            val car by telemetry.snapshots.collectAsStateWithLifecycle()
            val demo by telemetry.demo.collectAsStateWithLifecycle()
            val weather by conditions.weather.collectAsStateWithLifecycle()
            val insights by conditions.insights.collectAsStateWithLifecycle()
            val position by conditions.position.collectAsStateWithLifecycle()
            val recorded by history.trips.collectAsStateWithLifecycle(emptyList())
            val refuels by history.refuels.collectAsStateWithLifecycle(emptyList())
            val invented = remember(demo) { if (demo == null) emptyList() else simulatedTrips(System.currentTimeMillis()) }
            CanopyTheme {
                if (restricted) Cover() else {
                    Dashboard(
                        state = DashboardState(
                            car, weather, insights, position, time, demo = demo != null,
                            trips = if (demo == null) recorded else invented.map(TripRecord::trip), refuels = if (demo == null) refuels else emptyList(), note = note,
                        ),
                        actions = DashboardActions(
                            load = { trip -> if (demo == null) history.load(trip) else invented.firstOrNull { it.trip.id == trip.id } },
                            onDemo = { telemetry.show(if (it) Scenario.NORMAL else null) },
                            onSetup = { startActivity(Intent(this, SetupActivity::class.java)) },
                            onClose = ::finish,
                            onSave = ::choosePlace,
                            onDelete = { trip -> lifecycleScope.launch { if (trip == null) history.deleteAll() else history.delete(trip) } },
                            onPumped = { refuel, litres -> lifecycleScope.launch { history.pumped(refuel, litres) } },
                        ),
                    )
                }
            }
        }
    }

    private fun choosePlace(trip: Trip) {
        note = null
        saving = trip
        val day = DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmm").withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(trip.start))
        try {
            choosePlace.launch("canopy-$day.csv")
        } catch (_: ActivityNotFoundException) {
            note = R.string.trip_no_place
        }
    }

    private fun save(trip: Trip, place: Uri) {
        lifecycleScope.launch {
            val table = history.load(trip).toCsv()
            note = withContext(Dispatchers.IO) {
                try {
                    contentResolver.openOutputStream(place, "wt")?.use { it.write(table.toByteArray()) } ?: throw IOException()
                    R.string.trip_saved
                } catch (_: IOException) {
                    R.string.trip_not_saved
                } catch (_: SecurityException) {
                    R.string.trip_not_saved
                }
            }
        }
    }
}
