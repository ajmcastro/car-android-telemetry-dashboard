package io.github.ajmcastro.telemetrydashboard.data.telemetry

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import io.github.ajmcastro.telemetrydashboard.Extras
import io.github.ajmcastro.telemetrydashboard.R
import io.github.ajmcastro.telemetrydashboard.carapp.InsightNotifier
import io.github.ajmcastro.telemetrydashboard.conditions
import io.github.ajmcastro.telemetrydashboard.domain.model.Signal
import io.github.ajmcastro.telemetrydashboard.domain.model.TelemetrySnapshot
import io.github.ajmcastro.telemetrydashboard.telemetry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.launch

/** Keeps listening to the car while another app is in front, for example the map. Ends by itself after the drive. */
class TelemetryService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == STOP || !goForeground()) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!running) {
            running = true
            // Weather and alerts go on as well.
            scope.launch {
                val notifier = InsightNotifier(this@TelemetryService, Extras.alertSound(applicationContext))
                try {
                    conditions.insights.collect { notifier.update(it, telemetry.demo.value != null) }
                } finally {
                    notifier.clear()
                }
            }
            scope.launch { Extras.whileListening(applicationContext) }
            scope.launch { conditions.fix.collect {} } // Keeps it current for the line above.
            scope.launch {
                telemetry.snapshots.awaitEnd()
                stopSelf()
            }
        }
        // Not restarted by Android: the driver opens the app.
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        running = false
        scope.cancel()
        super.onDestroy()
    }

    private fun goForeground(): Boolean {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.service_channel), NotificationManager.IMPORTANCE_LOW),
        )
        val stop = PendingIntent.getService(
            this, 0, Intent(this, TelemetryService::class.java).setAction(STOP), PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(getString(R.string.service_title))
            .setContentText(getString(R.string.service_text))
            .addAction(Notification.Action.Builder(null, getString(R.string.service_stop), stop).build())
            .setOngoing(true)
            .build()
        return try {
            startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
            true
        } catch (_: RuntimeException) {
            false // Android refuses in some moments. The app then listens only while it is open.
        }
    }

    companion object {
        private const val CHANNEL = "telemetry"
        private const val STOP = "stop"

        @Volatile
        var running = false
            private set

        /** Android 14 and newer let only apps with access to the location run this kind of service. */
        fun locationNeeded(context: Context) = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
            context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED

        /** Call it only while a screen of the app is visible. */
        fun start(context: Context) {
            if (running || locationNeeded(context)) return
            try {
                context.startService(Intent(context, TelemetryService::class.java))
            } catch (_: IllegalStateException) {
                // The screen was just closed.
            }
        }
    }
}

/** Returns once the ignition was off, or nothing came from the car, for a while. */
@OptIn(ExperimentalCoroutinesApi::class)
internal suspend fun StateFlow<TelemetrySnapshot>.awaitEnd(patience: Long = 60_000) {
    map { it.isOver }.distinctUntilChanged().mapLatest { over ->
        if (over) delay(patience)
        over
    }.first { it }
}

private val TelemetrySnapshot.isOver
    get() = current(Signal.IGNITION) == 0.0 || Signal.entries.none { current(it) != null }
