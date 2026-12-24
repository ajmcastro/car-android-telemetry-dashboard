package io.github.ajmcastro.telemetrydashboard.carapp

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.car.app.activity.CarAppActivity
import io.github.ajmcastro.telemetrydashboard.R
import io.github.ajmcastro.telemetrydashboard.domain.insights.InsightKind
import io.github.ajmcastro.telemetrydashboard.domain.insights.Insights

/** Tells once about each new alert, for when the map is in front, and takes it back when it is over. */
class InsightNotifier(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)
    private var told = emptySet<InsightKind>()

    init {
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.alert_channel), NotificationManager.IMPORTANCE_HIGH),
        )
    }

    fun update(insights: Insights, demo: Boolean) {
        val active = insights.active.associateBy { it.kind }
        for (kind in told - active.keys) manager.cancel(id(kind))
        for ((kind, alert) in active) {
            if (kind in told || !allowed()) continue
            val title = listOfNotNull(alert.title(context), alert.measured(context)).joinToString(" · ")
            val open = PendingIntent.getActivity(context, 0, Intent(context, CarAppActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            manager.notify(
                id(kind),
                Notification.Builder(context, CHANNEL)
                    .setSmallIcon(R.drawable.ic_alert)
                    .setContentTitle(if (demo) context.getString(R.string.vehicle_demo, title) else title)
                    .setContentText(context.getString(kind.action))
                    .setContentIntent(open)
                    .setAutoCancel(true)
                    .build(),
            )
        }
        told = active.keys
    }

    fun clear() = told.forEach { manager.cancel(id(it)) }

    private fun allowed() = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** 1 belongs to the service. */
    private fun id(kind: InsightKind) = 100 + kind.ordinal

    private companion object {
        const val CHANNEL = "alerts"
    }
}
