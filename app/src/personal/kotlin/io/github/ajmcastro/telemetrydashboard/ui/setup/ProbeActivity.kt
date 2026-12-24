package io.github.ajmcastro.telemetrydashboard.ui.setup

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import io.github.ajmcastro.telemetrydashboard.probe.ProbeReport
import io.github.ajmcastro.telemetrydashboard.ui.theme.CanopyTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Parked screen that answers what this car allows. Only in the personal flavour.
 *
 * The system covers it while driving. Its work ends then and in [onStop], so nothing goes on behind that cover.
 */
class ProbeActivity : ComponentActivity() {
    private val probe by lazy { AdapterProbe(applicationContext) }
    private var work: Job? = null
    private var restricted = false
    private val devices = mutableMapOf<String, BluetoothDevice>()

    private var report by mutableStateOf<ProbeReport?>(null)
    private var adapters = mutableStateListOf<AdapterRow>()
    private var accessMissing by mutableStateOf(false)
    private var bluetoothAllowed by mutableStateOf(false)
    private var searching by mutableStateOf(false)
    private var note by mutableStateOf<String?>(null)

    private val askPermissions = registerForActivityResult(RequestMultiplePermissions()) { refresh() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                drivingRestrictions(applicationContext).collect {
                    restricted = it
                    if (it) work?.cancel()
                }
            }
        }
        setContent {
            CanopyTheme {
                ProbeScreen(
                    state = ProbeState(report, adapters, accessMissing, bluetoothAllowed, searching, note),
                    onAllow = { askPermissions.launch(CarProbe.missingPermissions(this).toTypedArray()) },
                    onRefresh = ::refresh,
                    onSearch = ::search,
                    onAdapter = ::useAdapter,
                    onClose = ::finish,
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        refresh()
    }

    override fun onStop() {
        work?.cancel()
        super.onStop()
    }

    private fun refresh() {
        accessMissing = CarProbe.missingPermissions(this).isNotEmpty()
        bluetoothAllowed = CarProbe.bluetoothAllowed(this)
        lifecycleScope.launch {
            report = withContext(Dispatchers.IO) { CarProbe(applicationContext).report() }
            if (CarProbe.bluetoothAllowed(this@ProbeActivity)) probe.paired().forEach(::show)
        }
    }

    private fun search() = start {
        searching = true
        note = null
        try {
            probe.search().collect(::show)
            if (adapters.isEmpty()) note = "No adapter found"
        } catch (e: IOException) {
            note = e.message
        } finally {
            searching = false
        }
    }

    private fun useAdapter(row: AdapterRow, action: AdapterAction) = start {
        val device = devices.getValue(row.key)
        update(row.key, busy = true, result = null)
        var result: String? = null
        try {
            result = when (action) {
                AdapterAction.PAIR -> probe.pair(device)
                AdapterAction.TEST -> probe.test(device)
                AdapterAction.TEST_UNPAIRED -> probe.testUnpaired(device)
            }
        } finally {
            show(device)
            update(row.key, busy = false, result = result)
        }
    }

    /** One job at a time: a search disturbs a connection. */
    private fun start(block: suspend () -> Unit) {
        if (restricted || work?.isActive == true || !CarProbe.bluetoothAllowed(this)) return
        work = lifecycleScope.launch { block() }
    }

    @SuppressLint("MissingPermission") // Every caller has checked it.
    private fun show(device: BluetoothDevice) {
        val key = device.address
        devices[key] = device
        val paired = device.bondState == BluetoothDevice.BOND_BONDED
        val at = adapters.indexOfFirst { it.key == key }
        if (at < 0) adapters += AdapterRow(key, ProbeReport.deviceName(device.name), paired)
        else adapters[at] = adapters[at].copy(paired = paired)
    }

    private fun update(key: String, busy: Boolean, result: String?) {
        val at = adapters.indexOfFirst { it.key == key }
        if (at >= 0) adapters[at] = adapters[at].copy(busy = busy, result = result?.let(ProbeReport::redact))
    }
}
