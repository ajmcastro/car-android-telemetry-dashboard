package io.github.ajmcastro.telemetrydashboard.ui.setup

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.ajmcastro.telemetrydashboard.Extras
import io.github.ajmcastro.telemetrydashboard.R
import io.github.ajmcastro.telemetrydashboard.carapp.alertLines
import io.github.ajmcastro.telemetrydashboard.carapp.vehicleLine
import io.github.ajmcastro.telemetrydashboard.carapp.weatherLines
import io.github.ajmcastro.telemetrydashboard.conditions
import io.github.ajmcastro.telemetrydashboard.data.telemetry.CarPropertyTelemetrySource
import io.github.ajmcastro.telemetrydashboard.telemetry
import io.github.ajmcastro.telemetrydashboard.ui.theme.CanopyTheme

/** Parked screen for permissions and the choice between car and simulator. The system covers it while driving. */
class SetupActivity : ComponentActivity() {
    private var access by mutableStateOf(emptyList<Access>())
    private var refused by mutableStateOf(false)

    private val ask = registerForActivityResult(RequestMultiplePermissions()) { answers ->
        refused = answers.any { (permission, granted) -> !granted && permission != Manifest.permission.ACCESS_FINE_LOCATION && !shouldShowRequestPermissionRationale(permission) }
        refresh()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val sound = Extras.alertSound(applicationContext)
        var soundOn by mutableStateOf(sound?.on)
        setContent {
            val now by telemetry.snapshots.collectAsStateWithLifecycle()
            val demo by telemetry.demo.collectAsStateWithLifecycle()
            val weather by conditions.weather.collectAsStateWithLifecycle()
            val insights by conditions.insights.collectAsStateWithLifecycle()
            val position by conditions.position.collectAsStateWithLifecycle()
            val places by conditions.places.collectAsStateWithLifecycle()
            CanopyTheme {
                SetupScreen(
                    state = SetupState(
                        access, refused, demo,
                        now = weatherLines(this, weather, System.currentTimeMillis()) + alertLines(this, insights) + vehicleLine(this, now, speed = true),
                        places = places.keys, positionKnown = position != null, sound = soundOn,
                    ),
                    onAllow = { ask.launch(access.filter { !it.granted }.flatMap { listOfNotNull(it.permission, it.better) }.toTypedArray()) },
                    onSettings = ::openSettings,
                    onSource = telemetry::show,
                    onSound = {
                        sound?.on = it
                        sound?.play() // An example of what was just switched on.
                        soundOn = it
                    },
                    onSave = conditions::save,
                    onRemove = conditions::remove,
                    onClose = ::finish,
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        refresh()
    }

    private fun refresh() {
        val before = access
        access = listOfNotNull(
            Access(R.string.setup_speed, R.string.setup_speed_hint, CarPropertyTelemetrySource.SPEED),
            Access(R.string.setup_fuel, null, CarPropertyTelemetrySource.ENERGY),
            Access(
                R.string.setup_location,
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) R.string.setup_location_hint else
                    R.string.setup_location_hint_background,
                Manifest.permission.ACCESS_COARSE_LOCATION,
                better = Manifest.permission.ACCESS_FINE_LOCATION,
            ),
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) null else
                Access(R.string.setup_notification, null, Manifest.permission.POST_NOTIFICATIONS),
        ).map { it.copy(granted = allowed(it.permission), limited = it.better?.let(::allowed) == false) }
        if (before.isNotEmpty() && before != access) telemetry.reconnect()
    }

    private fun allowed(permission: String) = checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    private fun openSettings() =
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
}
