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
import io.github.ajmcastro.telemetrydashboard.R
import io.github.ajmcastro.telemetrydashboard.carapp.vehicleLine
import io.github.ajmcastro.telemetrydashboard.data.telemetry.CarPropertyTelemetrySource
import io.github.ajmcastro.telemetrydashboard.telemetry
import io.github.ajmcastro.telemetrydashboard.ui.theme.CanopyTheme

/** Parked screen for permissions and the choice between car and simulator. The system covers it while driving. */
class SetupActivity : ComponentActivity() {
    private var access by mutableStateOf(emptyList<Access>())
    private var refused by mutableStateOf(false)

    private val ask = registerForActivityResult(RequestMultiplePermissions()) { answers ->
        refused = answers.any { (permission, granted) -> !granted && !shouldShowRequestPermissionRationale(permission) }
        refresh()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val now by telemetry.snapshots.collectAsStateWithLifecycle()
            val demo by telemetry.demo.collectAsStateWithLifecycle()
            CanopyTheme {
                SetupScreen(
                    state = SetupState(access, refused, demo, vehicleLine(this, now)),
                    onAllow = { ask.launch(access.filter { !it.granted }.map { it.permission }.toTypedArray()) },
                    onSettings = ::openSettings,
                    onSource = telemetry::show,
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
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) null else
                Access(R.string.setup_background, R.string.setup_background_hint, Manifest.permission.ACCESS_COARSE_LOCATION),
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) null else
                Access(R.string.setup_notification, null, Manifest.permission.POST_NOTIFICATIONS),
        ).map { it.copy(granted = checkSelfPermission(it.permission) == PackageManager.PERMISSION_GRANTED) }
        if (before.isNotEmpty() && before != access) telemetry.reconnect()
    }

    private fun openSettings() =
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
}
