package io.github.ajmcastro.telemetrydashboard.ui.setup

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import io.github.ajmcastro.telemetrydashboard.data.telemetry.RfcommTransport
import io.github.ajmcastro.telemetrydashboard.obd.AdapterCommand
import io.github.ajmcastro.telemetrydashboard.obd.ask
import io.github.ajmcastro.telemetrydashboard.probe.ProbeReport
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException

/** Finds, pairs and tests an OBD adapter. The caller has made sure that Bluetooth access was granted. */
@SuppressLint("MissingPermission")
class AdapterProbe(private val context: Context) {
    private val bluetooth: BluetoothAdapter? = context.getSystemService(BluetoothManager::class.java)?.adapter

    fun paired(): List<BluetoothDevice> =
        bluetooth?.bondedDevices.orEmpty().filter { ProbeReport.looksLikeAdapter(it.name) }

    /** Adapters nearby, each time one is found. Ends when the car has finished its search, after about 12 s. */
    fun search(): Flow<BluetoothDevice> = callbackFlow {
        val receiver = receiver { intent ->
            when (intent.action) {
                BluetoothDevice.ACTION_FOUND, BluetoothDevice.ACTION_NAME_CHANGED ->
                    intent.device()?.takeIf { ProbeReport.looksLikeAdapter(it.name) }?.let(::trySend)
                BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> channel.close()
            }
        }
        register(
            receiver, BluetoothDevice.ACTION_FOUND, BluetoothDevice.ACTION_NAME_CHANGED,
            BluetoothAdapter.ACTION_DISCOVERY_FINISHED,
        )
        if (bluetooth?.startDiscovery() != true) channel.close(IOException("The car refused to search"))
        awaitClose {
            bluetooth?.cancelDiscovery()
            context.unregisterReceiver(receiver)
        }
    }

    /** @return what happened, in words for the report. */
    suspend fun pair(device: BluetoothDevice): String {
        bluetooth?.cancelDiscovery()
        val start = SystemClock.elapsedRealtime()
        var question = "the car asked nothing"
        var problem = -1
        val states = callbackFlow {
            val receiver = receiver { intent ->
                if (intent.device() != device) return@receiver
                if (intent.action == BluetoothDevice.ACTION_PAIRING_REQUEST) {
                    question = "the car asked, type ${intent.getIntExtra(BluetoothDevice.EXTRA_PAIRING_VARIANT, -1)}"
                } else {
                    problem = intent.getIntExtra(EXTRA_REASON, -1)
                    trySend(intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.ERROR))
                }
            }
            register(receiver, BluetoothDevice.ACTION_BOND_STATE_CHANGED, BluetoothDevice.ACTION_PAIRING_REQUEST)
            if (!device.createBond()) channel.close(IOException("refused"))
            awaitClose { context.unregisterReceiver(receiver) }
        }
        val details = { "$question, after ${(SystemClock.elapsedRealtime() - start) / 1000} s" }
        return try {
            when (withTimeoutOrNull(PAIR_MS) { states.first { it != BluetoothDevice.BOND_BONDING } }) {
                BluetoothDevice.BOND_BONDED -> "Paired"
                null -> "No result: ${details()}"
                else -> "Pairing failed: ${ProbeReport.pairingProblem(problem)}; ${details()}"
            }
        } catch (e: IOException) {
            "The car refused to start pairing (${e.message})"
        }
    }

    /** The same as [test] for an adapter that isn't paired. Android allows it if the adapter doesn't insist. */
    suspend fun testUnpaired(device: BluetoothDevice): String {
        bluetooth?.cancelDiscovery()
        return attempt(device, secure = false).let { result -> result.getOrElse { "Failed without pairing: ${result.reason()}" } }
    }

    /** Opens the serial link and asks the adapter who it is. Nothing is sent to the car. */
    suspend fun test(device: BluetoothDevice): String {
        bluetooth?.cancelDiscovery()
        val secure = attempt(device, secure = true)
        if (secure.isSuccess) return secure.getOrThrow()
        val plain = attempt(device, secure = false)
        return plain.getOrElse { "Failed. Secure: ${secure.reason()}. Insecure: ${plain.reason()}" }
    }

    private suspend fun attempt(device: BluetoothDevice, secure: Boolean): Result<String> = coroutineScope {
        val link = RfcommTransport(device, secure)
        // Blocking calls don't notice a timeout or a cancelled coroutine. Closing the link ends them in both cases.
        val guard = launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
            try {
                delay(LINK_MS)
                link.close()
                awaitCancellation()
            } finally {
                link.close()
            }
        }
        try {
            withContext(Dispatchers.IO) {
                val start = SystemClock.elapsedRealtime()
                link.open()
                val opened = SystemClock.elapsedRealtime() - start
                val answers = listOf("ATI", "STDI", "ATRV").map { link.ask(AdapterCommand.parse(it)!!) }
                Result.success("${if (secure) "Secure" else "Insecure"} link open in $opened ms: ${answers.joinToString(", ")}")
            }
        } catch (e: IOException) {
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: SecurityException) {
            Result.failure(e)
        } finally {
            guard.cancel()
        }
    }

    private fun Result<*>.reason() = exceptionOrNull()?.message ?: "unknown"

    private fun Intent.device(): BluetoothDevice? =
        IntentCompat.getParcelableExtra(this, BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)

    private fun receiver(handle: (Intent) -> Unit) = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = handle(intent)
    }

    /** Exported, because these messages come from the Bluetooth system process. Other apps can't send them. */
    private fun register(receiver: BroadcastReceiver, vararg actions: String) {
        val filter = IntentFilter().apply { actions.forEach(::addAction) }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
    }

    private companion object {
        const val PAIR_MS = 60_000L

        /** Hidden in Android's documentation, but sent since its first versions. */
        const val EXTRA_REASON = "android.bluetooth.device.extra.REASON"
        const val LINK_MS = 15_000L
    }
}
