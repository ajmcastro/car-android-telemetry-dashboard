package io.github.ajmcastro.telemetrydashboard.data.telemetry

import android.car.Car
import android.car.VehiclePropertyIds
import android.car.hardware.CarPropertyValue
import android.car.hardware.property.CarPropertyManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import io.github.ajmcastro.telemetrydashboard.domain.CarValue
import io.github.ajmcastro.telemetrydashboard.domain.model.Connection
import io.github.ajmcastro.telemetrydashboard.domain.model.Sample
import io.github.ajmcastro.telemetrydashboard.domain.repository.SourceUpdate
import io.github.ajmcastro.telemetrydashboard.domain.repository.TelemetrySource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch

/**
 * The car's own values, as far as this car offers them and the user allows them. It only ever reads.
 *
 * Most values are reported when they change. So that an unchanged value isn't taken for an old one, the source also asks
 * again regularly.
 */
@Suppress("DEPRECATION") // The replacements need Android 15 or newer.
class CarPropertyTelemetrySource(private val context: Context) : TelemetrySource {
    override fun updates(): Flow<SourceUpdate> = callbackFlow {
        trySend(SourceUpdate.State(Connection.CONNECTING))
        val lock = Any()
        var work: Job? = null
        fun onCar(car: Car, ready: Boolean) = synchronized(lock) {
            work?.cancel()
            trySend(SourceUpdate.State(Connection.CONNECTING))
            work = if (ready) launch { follow(car) } else null
        }

        val car: Car? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // Also tells when the car service was restarted. The simpler call would end the app then.
            Car.createCar(context, null, Car.CAR_WAIT_TIMEOUT_DO_NOT_WAIT, ::onCar)
        } else {
            Car.createCar(context)?.also { onCar(it, true) }
        }
        awaitClose { car?.disconnect() }
    }.flowOn(Dispatchers.IO)

    private suspend fun ProducerScope<SourceUpdate>.follow(car: Car) {
        val manager = car.getCarManager(Car.PROPERTY_SERVICE) as? CarPropertyManager
        val offered = if (manager == null) emptyList() else properties.filter { it.allowed(context) && manager.offers(it) }
        if (manager == null || offered.isEmpty()) {
            val refused = properties.any { !it.allowed(context) }
            send(SourceUpdate.State(if (manager != null && refused) Connection.NOT_ALLOWED else Connection.UNAVAILABLE))
            return
        }
        val reader = Reader(manager)
        send(SourceUpdate.State(Connection.CONNECTED))
        // The tank size has to be known before the first fuel level arrives.
        send(SourceUpdate.Values(offered.mapNotNull(reader::ask)))

        val callback = object : CarPropertyManager.CarPropertyEventCallback {
            override fun onChangeEvent(value: CarPropertyValue<*>) {
                val property = offered.find { it.id == value.propertyId } ?: return
                reader.sample(property, value, confirmed = false)?.let { trySend(SourceUpdate.Values(listOf(it))) }
            }

            override fun onErrorEvent(propertyId: Int, area: Int) = Unit // The value gets old by itself.
        }
        try {
            offered.forEach { manager.listen(callback, it) }
            var round = 0
            while (true) {
                delay(1_000)
                round++
                val due = offered.filter { it.value == CarValue.SPEED || round % 5 == 0 }
                send(SourceUpdate.Values(due.mapNotNull(reader::ask)))
            }
        } finally {
            quietly { manager.unregisterCallback(callback) }
        }
    }

    private class Reader(private val manager: CarPropertyManager) {
        @Volatile
        private var rawCapacity: Double? = null

        fun ask(property: Property): Sample? =
            quietly { manager.getProperty<Any>(property.id, 0) }?.let { sample(property, it, confirmed = true) }

        fun sample(property: Property, value: CarPropertyValue<*>, confirmed: Boolean): Sample? {
            val raw = value.value
            if (raw == null || value.status != CarPropertyValue.STATUS_AVAILABLE) return null
            if (property.value == CarValue.FUEL_CAPACITY) rawCapacity = (raw as? Number)?.toDouble()
            return property.value.convert(raw, rawCapacity)
                ?.let { Sample(property.value.signal, it, SystemClock.elapsedRealtime(), confirmed) }
        }
    }

    private fun CarPropertyManager.offers(property: Property) = quietly { getCarPropertyConfig(property.id) } != null

    private fun CarPropertyManager.listen(callback: CarPropertyManager.CarPropertyEventCallback, property: Property) {
        val rate = if (property.value == CarValue.SPEED) CarPropertyManager.SENSOR_RATE_FAST else CarPropertyManager.SENSOR_RATE_ONCHANGE
        quietly { registerCallback(callback, property.id, rate) }
    }

    private class Property(val value: CarValue, val id: Int, val permission: String) {
        fun allowed(context: Context) = context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
    }

    companion object {
        // Written out, because older cars know only some of them.
        const val SPEED = "android.car.permission.CAR_SPEED"
        const val ENERGY = "android.car.permission.CAR_ENERGY"
        private const val INFO = "android.car.permission.CAR_INFO"
        private const val POWERTRAIN = "android.car.permission.CAR_POWERTRAIN"
        private const val ENVIRONMENT = "android.car.permission.CAR_EXTERIOR_ENVIRONMENT"

        private val properties = CarValue.entries.map {
            when (it) {
                CarValue.FUEL_CAPACITY -> Property(it, VehiclePropertyIds.INFO_FUEL_CAPACITY, INFO)
                CarValue.FUEL -> Property(it, VehiclePropertyIds.FUEL_LEVEL, ENERGY)
                CarValue.RANGE -> Property(it, VehiclePropertyIds.RANGE_REMAINING, ENERGY)
                CarValue.SPEED -> Property(it, VehiclePropertyIds.PERF_VEHICLE_SPEED, SPEED)
                CarValue.SELECTOR -> Property(it, VehiclePropertyIds.GEAR_SELECTION, POWERTRAIN)
                CarValue.GEAR -> Property(it, VehiclePropertyIds.CURRENT_GEAR, POWERTRAIN)
                CarValue.IGNITION -> Property(it, VehiclePropertyIds.IGNITION_STATE, POWERTRAIN)
                CarValue.OUTSIDE_TEMPERATURE -> Property(it, VehiclePropertyIds.ENV_OUTSIDE_TEMPERATURE, ENVIRONMENT)
                CarValue.NIGHT -> Property(it, VehiclePropertyIds.NIGHT_MODE, ENVIRONMENT)
            }
        }

        /** Cars fail in ways of their own. A value that can't be read is simply missing. */
        private fun <T> quietly(block: () -> T): T? = try {
            block()
        } catch (_: RuntimeException) {
            null
        }
    }
}
