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
import io.github.ajmcastro.telemetrydashboard.domain.insights.Insight
import io.github.ajmcastro.telemetrydashboard.domain.insights.InsightKind
import io.github.ajmcastro.telemetrydashboard.domain.insights.Insights
import io.github.ajmcastro.telemetrydashboard.domain.insights.Level

/** What a flavour plays when an alert begins. */
interface AlertSound {
    /** The driver's choice, kept in the car. */
    var on: Boolean

    fun play()
}

/** Tells once about each new alert, for when the map is in front, keeps its text current, and takes it back when it is over. */
class InsightNotifier(private val context: Context, private val sound: AlertSound? = null) {
    private val manager = context.getSystemService(NotificationManager::class.java)
    private var told = emptyMap<InsightKind, Message>()

    init {
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.alert_channel), NotificationManager.IMPORTANCE_HIGH),
        )
    }

    fun update(insights: Insights, demo: Boolean) {
        val active = if (allowed()) insights.active.associate { it.kind to it.message(demo) } else emptyMap()
        for (kind in told.keys - active.keys) manager.cancel(id(kind))
        for ((kind, message) in active) {
            val before = told[kind]
            // New values change the text silently. What the driver has dismissed stays away.
            if (before == null || (before != message && shows(kind))) manager.notify(id(kind), notification(message))
        }
        // Once for all that begin together. The car itself warns about fuel, and lost data is no danger.
        if ((active.keys - told.keys).any { it.level > Level.ADVISORY }) sound?.play()
        told = active
    }

    fun clear() = told.keys.forEach { manager.cancel(id(it)) }

    private data class Message(val title: String, val text: String)

    private fun Insight.message(demo: Boolean): Message {
        val title = listOfNotNull(title(context), measured(context)).joinToString(" · ")
        return Message(if (demo) context.getString(R.string.vehicle_demo, title) else title, context.getString(action))
    }

    private fun notification(message: Message) = Notification.Builder(context, CHANNEL)
        .setSmallIcon(R.drawable.ic_alert)
        .setContentTitle(message.title)
        .setContentText(message.text)
        .setContentIntent(
            PendingIntent.getActivity(context, 0, Intent(context, CarAppActivity::class.java), PendingIntent.FLAG_IMMUTABLE),
        )
        .setOnlyAlertOnce(true)
        .setAutoCancel(true)
        .build()

    private fun shows(kind: InsightKind) = manager.activeNotifications.any { it.id == id(kind) }

    private fun allowed() = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** 1 belongs to the service. */
    private fun id(kind: InsightKind) = 100 + kind.ordinal

    private companion object {
        const val CHANNEL = "alerts"
    }
}
