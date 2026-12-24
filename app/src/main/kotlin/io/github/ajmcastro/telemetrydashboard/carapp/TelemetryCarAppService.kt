package io.github.ajmcastro.telemetrydashboard.carapp

import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.ApplicationInfo
import androidx.car.app.CarAppService
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.SessionInfo
import androidx.car.app.validation.HostValidator
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import io.github.ajmcastro.telemetrydashboard.carapp.screens.Live
import io.github.ajmcastro.telemetrydashboard.carapp.screens.NowScreen
import io.github.ajmcastro.telemetrydashboard.conditions
import io.github.ajmcastro.telemetrydashboard.data.telemetry.TelemetryService
import io.github.ajmcastro.telemetrydashboard.domain.model.Signal
import io.github.ajmcastro.telemetrydashboard.telemetry
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Where the car's template host connects. The host draws the screens; the app only describes them. */
class TelemetryCarAppService : CarAppService() {
    /** Release builds talk only to Google's known hosts, so no other app can pose as the car. */
    @SuppressLint("PrivateResource") // Google's guide says to use this list; the library just doesn't mark it public.
    override fun createHostValidator(): HostValidator =
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
        } else {
            HostValidator.Builder(applicationContext)
                .addAllowedHosts(androidx.car.app.R.array.hosts_allowlist_sample)
                .build()
        }

    override fun onCreateSession(sessionInfo: SessionInfo): Session = TelemetrySession()
}

class TelemetrySession : Session() {
    override fun onCreateScreen(intent: Intent): Screen {
        CarAppHost.apiLevel = carContext.carAppApiLevel
        val snapshots = carContext.telemetry.snapshots
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                // Also when the ignition comes back while the app stayed open.
                snapshots.map { it.current(Signal.IGNITION) }.distinctUntilChanged().collect {
                    if (it == 1.0) TelemetryService.start(carContext)
                }
            }
        }
        val conditions = carContext.conditions
        return NowScreen(carContext, Live(snapshots, conditions.weather, conditions.insights))
    }
}
