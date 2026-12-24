package io.github.ajmcastro.telemetrydashboard.ui.setup

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.car.Car
import android.car.VehiclePropertyIds
import android.car.drivingstate.CarUxRestrictionsManager
import android.car.hardware.property.CarPropertyManager
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import io.github.ajmcastro.telemetrydashboard.BuildConfig
import io.github.ajmcastro.telemetrydashboard.carapp.CarAppHost
import io.github.ajmcastro.telemetrydashboard.probe.Finding
import io.github.ajmcastro.telemetrydashboard.probe.ProbeReport
import io.github.ajmcastro.telemetrydashboard.probe.ProbeSection
import io.github.ajmcastro.telemetrydashboard.telemetry
import java.util.Locale

/**
 * Reads what this car offers to an ordinary app. The report is in English only, so that results from different cars can
 * be compared.
 */
class CarProbe(private val context: Context) {
    private val packages = context.packageManager

    fun report(): ProbeReport = ProbeReport(listOf(lastDrive(), system(), templates(), vehicle(), bluetooth(), surroundings()))

    /** Collected while driving, when this screen is blocked. */
    private fun lastDrive(): ProbeSection {
        val drive = context.telemetry.lastDrive
            ?: return ProbeSection("Last drive", listOf(Finding("Recorded", "Nothing yet. Open Canopy before driving")))
        return ProbeSection("Last drive", listOf(
            Finding("Time moving", "${drive.movingSeconds / 60} min ${drive.movingSeconds % 60} s"),
            Finding("Speed updates", "%.1f per second".format(Locale.ROOT, drive.speedUpdatesPerSecond)),
            Finding("Longest gap", "%.1f s".format(Locale.ROOT, drive.longestSpeedGapMillis / 1000.0)),
            Finding("Top speed", "%.0f km/h".format(Locale.ROOT, drive.topSpeed)),
            Finding("Gears seen", drive.gears.joinToString(", ").ifEmpty { "None" }),
        ))
    }

    private fun system(): ProbeSection {
        val screen = context.resources.displayMetrics
        val size = context.resources.configuration
        return ProbeSection("System", listOf(
            Finding("Android", "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"),
            Finding("Security patch", Build.VERSION.SECURITY_PATCH),
            Finding("Head unit", "${Build.MANUFACTURER} ${Build.MODEL}"),
            Finding("Build type", Build.TYPE),
            Finding("Processor", Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"),
            Finding("App area", "${screen.widthPixels} x ${screen.heightPixels} px"),
            Finding("Density", "${screen.densityDpi} dpi, ${size.screenWidthDp} x ${size.screenHeightDp} dp"),
            Finding("Canopy", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"),
        ))
    }

    private fun templates() = ProbeSection("Driving screens", listOf(
        Finding("Template host", yesNo(packages.hasSystemFeature("android.software.car.templates_host"))),
        Finding("Host version", attempt {
            packages.getPackageInfo("com.google.android.apps.automotive.templates.host", 0).versionName ?: "unknown"
        }),
        Finding("Car API level", CarAppHost.apiLevel?.toString() ?: "Open Canopy once, then read again"),
    ))

    private fun vehicle(): ProbeSection {
        val car = try {
            Car.createCar(context)
        } catch (e: RuntimeException) {
            return ProbeSection("Vehicle data", listOf(Finding("Car service", e.describe())))
        } ?: return ProbeSection("Vehicle data", listOf(Finding("Car service", "Not available")))
        try {
            val properties = car.getCarManager(Car.PROPERTY_SERVICE) as? CarPropertyManager
            val restrictions = car.getCarManager(Car.CAR_UX_RESTRICTION_SERVICE) as? CarUxRestrictionsManager
            return ProbeSection("Vehicle data", listOf(
                Finding("Driving restrictions now", attempt {
                    restrictions?.currentCarUxRestrictions?.isRequiresDistractionOptimization?.let(::yesNo) ?: "unknown"
                }),
            ) + wanted.map { Finding(it.label, read(properties, it)) })
        } finally {
            car.disconnect()
        }
    }

    private fun read(manager: CarPropertyManager?, property: Property): String {
        if (manager == null) return "No property service"
        // Android 13 hides whether a car knows a permission, so the two cases can't be told apart.
        if (!granted(property.permission)) return "Not allowed, or unknown to this car"
        return attempt {
            val config = manager.getCarPropertyConfig(property.id) ?: return@attempt "Not offered"
            val area = config.areaIds.firstOrNull() ?: 0
            val value = manager.getProperty<Any>(property.id, area)?.value ?: return@attempt "Offered, no value"
            if (property.private) "Offered" else "Offered: $value${property.unit}"
        }
    }

    @SuppressLint("MissingPermission") // Checked just before.
    private fun bluetooth(): ProbeSection {
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
        val findings = mutableListOf(
            Finding("Bluetooth", if (adapter == null) "Not available to apps" else "Available"),
            Finding("Bluetooth LE", yesNo(packages.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE))),
        )
        if (adapter != null) {
            if (bluetoothAllowed(context)) {
                findings += Finding("Switched on", attempt { yesNo(adapter.isEnabled) })
                findings += Finding("Paired devices", attempt {
                    adapter.bondedDevices.orEmpty().map { ProbeReport.deviceName(it.name) }
                        .ifEmpty { listOf("None") }.joinToString(", ")
                })
            } else {
                findings += Finding("Access", "Not allowed yet")
            }
        }
        return ProbeSection("Bluetooth", findings)
    }

    private fun surroundings(): ProbeSection {
        val connectivity = context.getSystemService(ConnectivityManager::class.java)
        val online = attempt {
            yesNo(connectivity?.getNetworkCapabilities(connectivity.activeNetwork)
                ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true)
        }
        val location = context.getSystemService(LocationManager::class.java)?.allProviders.orEmpty()
        return ProbeSection("For the weather", listOf(
            Finding("Internet for apps", online),
            Finding("Location sources", location.ifEmpty { listOf("None") }.joinToString(", ")),
        ))
    }

    private fun granted(permission: String) =
        context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    /** A car may fail in ways of its own. That is a finding too, not a reason to crash. */
    private fun attempt(read: () -> String): String = try {
        read()
    } catch (e: PackageManager.NameNotFoundException) {
        "Not installed"
    } catch (e: RuntimeException) {
        e.describe()
    }

    private fun Exception.describe() = "Error: ${javaClass.simpleName} ${message.orEmpty()}".trim()

    private fun yesNo(value: Boolean) = if (value) "Yes" else "No"

    private class Property(
        val label: String, val id: Int, val permission: String, val unit: String = "",
        /** Only whether it exists is shown. */
        val private: Boolean = false,
    )

    companion object {
        // Written out, because older cars know only some of them.
        private const val INFO = "android.car.permission.CAR_INFO"
        private const val POWERTRAIN = "android.car.permission.CAR_POWERTRAIN"
        private const val ENVIRONMENT = "android.car.permission.CAR_EXTERIOR_ENVIRONMENT"
        private const val SPEED = "android.car.permission.CAR_SPEED"
        private const val ENERGY = "android.car.permission.CAR_ENERGY"
        private const val ENGINE = "android.car.permission.CAR_ENGINE_DETAILED_3P"
        private const val MILEAGE = "android.car.permission.CAR_MILEAGE_3P"
        private const val TIRES = "android.car.permission.CAR_TIRES_3P"

        private val wanted = listOf(
            Property("Make", VehiclePropertyIds.INFO_MAKE, INFO),
            Property("Model", VehiclePropertyIds.INFO_MODEL, INFO),
            Property("Model year", VehiclePropertyIds.INFO_MODEL_YEAR, INFO),
            Property("Speed", VehiclePropertyIds.PERF_VEHICLE_SPEED, SPEED, " m/s"),
            Property("Speed on the dial", VehiclePropertyIds.PERF_VEHICLE_SPEED_DISPLAY, SPEED, " m/s"),
            Property("Engine speed", VehiclePropertyIds.ENGINE_RPM, ENGINE, " rpm"),
            Property("Gear selector", VehiclePropertyIds.GEAR_SELECTION, POWERTRAIN),
            Property("Current gear", VehiclePropertyIds.CURRENT_GEAR, POWERTRAIN),
            Property("Ignition", VehiclePropertyIds.IGNITION_STATE, POWERTRAIN),
            Property("Outside temperature", VehiclePropertyIds.ENV_OUTSIDE_TEMPERATURE, ENVIRONMENT, " °C"),
            Property("Night mode", VehiclePropertyIds.NIGHT_MODE, ENVIRONMENT),
            // Without a unit: the standard says millilitres, but the Mazda CX-5 answers in litres.
            Property("Fuel level", VehiclePropertyIds.FUEL_LEVEL, ENERGY),
            Property("Fuel tank size", VehiclePropertyIds.INFO_FUEL_CAPACITY, INFO),
            Property("Range", VehiclePropertyIds.RANGE_REMAINING, ENERGY, " m"),
            Property("Odometer", VehiclePropertyIds.PERF_ODOMETER, MILEAGE, private = true),
            Property("Tyre pressure", VehiclePropertyIds.TIRE_PRESSURE, TIRES, " kPa"),
        )

        /** What has to be asked for on screen. A car refuses by itself what it doesn't know. */
        fun missingPermissions(context: Context): List<String> {
            val bluetooth = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                listOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
            } else {
                listOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
            }
            val probe = CarProbe(context)
            return (bluetooth + listOf(SPEED, ENERGY, ENGINE, MILEAGE, TIRES))
                .filter { !probe.granted(it) }
        }

        fun bluetoothAllowed(context: Context): Boolean {
            val needed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                listOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
            } else {
                listOf(Manifest.permission.ACCESS_FINE_LOCATION)
            }
            return needed.all { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }
        }
    }
}
