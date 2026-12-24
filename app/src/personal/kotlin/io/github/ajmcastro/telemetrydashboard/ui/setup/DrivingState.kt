package io.github.ajmcastro.telemetrydashboard.ui.setup

import android.car.Car
import android.car.drivingstate.CarUxRestrictions
import android.car.drivingstate.CarUxRestrictionsManager
import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn

/**
 * Whether the car restricts screens now, as decided by its manufacturer.
 *
 * The system covers parked screens by itself. But on Android 13 its cover only pauses them, so work has to be ended from
 * here. Emits nothing if the car doesn't tell.
 */
fun drivingRestrictions(context: Context): Flow<Boolean> = callbackFlow {
    val car = try {
        Car.createCar(context)
    } catch (_: RuntimeException) {
        null
    }
    val manager = car?.getCarManager(Car.CAR_UX_RESTRICTION_SERVICE) as? CarUxRestrictionsManager
    fun report(now: CarUxRestrictions?) {
        if (now != null) trySend(now.isRequiresDistractionOptimization)
    }
    manager?.registerListener(::report)
    report(manager?.currentCarUxRestrictions)
    awaitClose {
        manager?.unregisterListener()
        car?.disconnect()
    }
}.flowOn(Dispatchers.IO)
