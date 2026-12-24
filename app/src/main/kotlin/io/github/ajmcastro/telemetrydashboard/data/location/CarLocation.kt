package io.github.ajmcastro.telemetrydashboard.data.location

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import android.os.SystemClock
import io.github.ajmcastro.telemetrydashboard.domain.weather.Fix
import io.github.ajmcastro.telemetrydashboard.domain.weather.Position
import io.github.ajmcastro.telemetrydashboard.domain.weather.Whereabouts
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate

/** Where the car is, as exactly as the user allowed. With approximate access Android blurs it and answers every ten minutes. */
fun whereabouts(context: Context): Flow<Whereabouts> = callbackFlow {
    if (!context.allowed(Manifest.permission.ACCESS_COARSE_LOCATION)) {
        send(Whereabouts.NotAllowed)
        awaitClose()
        return@callbackFlow
    }
    val manager = context.getSystemService(LocationManager::class.java)
    // An interface with one method only since Android 11, so the others are written out.
    val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            trySend(Whereabouts.At(location.toFix()))
        }

        override fun onProviderEnabled(provider: String) {
            trySend(Whereabouts.Unknown)
        }

        override fun onProviderDisabled(provider: String) {
            trySend(Whereabouts.SwitchedOff)
        }
    }
    try {
        val provider = manager?.let { provider(it, context.allowed(Manifest.permission.ACCESS_FINE_LOCATION)) }
        send(if (provider == null || manager.isProviderEnabled(provider)) Whereabouts.Unknown else Whereabouts.SwitchedOff)
        if (provider != null) {
            // A parked car is usually still where it was.
            manager.getLastKnownLocation(provider)?.let { send(Whereabouts.At(it.toFix())) }
            manager.requestLocationUpdates(provider, INTERVAL, 0f, listener, Looper.getMainLooper())
        }
    } catch (_: SecurityException) {
        send(Whereabouts.NotAllowed) // Taken back a moment ago.
    }
    awaitClose { manager?.removeUpdates(listener) }
}.conflate()

private const val INTERVAL = 5_000L

private fun Context.allowed(permission: String) = checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

/** The satellites first: a car sees the sky, and the others may save power by not using them. */
private fun provider(manager: LocationManager, precise: Boolean): String? {
    val known = manager.allProviders
    val wanted = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            listOf(LocationManager.GPS_PROVIDER, LocationManager.FUSED_PROVIDER, LocationManager.NETWORK_PROVIDER)
        precise -> listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        // Before Android 12, approximate access reaches only the network's position.
        else -> listOf(LocationManager.NETWORK_PROVIDER)
    }
    return wanted.firstOrNull { it in known }
}

/** The satellite's clock and the car's may differ, so the age counts instead of the time. */
private fun Location.toFix() = Fix(
    Position(latitude, longitude),
    System.currentTimeMillis() - (SystemClock.elapsedRealtimeNanos() - elapsedRealtimeNanos) / 1_000_000,
    accuracy.toDouble(),
)
