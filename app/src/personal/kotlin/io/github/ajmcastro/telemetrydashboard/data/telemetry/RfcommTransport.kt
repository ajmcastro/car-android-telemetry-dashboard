package io.github.ajmcastro.telemetrydashboard.data.telemetry

import android.Manifest
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import androidx.annotation.RequiresPermission
import io.github.ajmcastro.telemetrydashboard.obd.AdapterCommand
import io.github.ajmcastro.telemetrydashboard.obd.ObdTransport
import java.io.IOException
import java.util.UUID

/**
 * Bluetooth Classic serial link, as the OBDLink MX+ uses it.
 *
 * @param secure false also accepts a link without authentication, which some adapters need.
 */
class RfcommTransport(private val device: BluetoothDevice, private val secure: Boolean = true) : ObdTransport {
    @Volatile
    private var socket: BluetoothSocket? = null

    @Volatile
    private var closed = false

    @RequiresPermission(Manifest.permission.BLUETOOTH_CONNECT)
    override fun open() {
        val created = if (secure) {
            device.createRfcommSocketToServiceRecord(SERIAL_PORT)
        } else {
            device.createInsecureRfcommSocketToServiceRecord(SERIAL_PORT)
        }
        socket = created
        // close() may have come just before the socket existed.
        if (closed) {
            created.close()
            throw IOException("closed")
        }
        created.connect()
    }

    override fun send(command: AdapterCommand) = connected().outputStream.write(command.bytes)

    override fun read(buffer: ByteArray): Int = connected().inputStream.read(buffer)

    override fun close() {
        closed = true
        socket?.close()
    }

    private fun connected(): BluetoothSocket = socket ?: throw IOException("not open")

    private companion object {
        /** The standard number of the Serial Port Profile. */
        val SERIAL_PORT: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    }
}
