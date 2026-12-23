package io.github.ajmcastro.telemetrydashboard.carapp

import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.ApplicationInfo
import androidx.car.app.CarAppService
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.SessionInfo
import androidx.car.app.validation.HostValidator
import io.github.ajmcastro.telemetrydashboard.carapp.screens.NowScreen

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
        return NowScreen(carContext)
    }
}
