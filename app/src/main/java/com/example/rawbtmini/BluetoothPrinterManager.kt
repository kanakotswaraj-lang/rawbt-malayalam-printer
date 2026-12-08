package com.smilekart.pos.malayalam

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.os.Build
import java.io.IOException
import java.io.OutputStream
import java.util.UUID
import java.util.concurrent.Executors

class BluetoothPrinterManager(private val context: Context) {

    companion object {
        private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    }

    private val printExecutor = Executors.newSingleThreadExecutor()
    private var socket: BluetoothSocket? = null
    private var outputStream: OutputStream? = null
    private var connectedMac: String? = null

    private val bluetoothAdapter: BluetoothAdapter? by lazy {
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        manager?.adapter
    }

    fun isConnected(macAddress: String? = null): Boolean {
        val s = socket
        val ok = s != null && s.isConnected && outputStream != null
        return if (macAddress != null) ok && connectedMac.equals(macAddress, ignoreCase = true) else ok
    }

    @SuppressLint("MissingPermission")
    @Synchronized
    fun connect(macAddress: String): Result<Unit> {
        val adapter = bluetoothAdapter ?: return Result.failure(IOException("Bluetooth ഇല്ല"))
        if (!adapter.isEnabled) return Result.failure(IOException("Bluetooth ഓഫ് ആണ്"))
        if (isConnected(macAddress)) return Result.success(Unit)

        disconnect()

        return try {
            val device: BluetoothDevice = adapter.getRemoteDevice(macAddress)
            try {
                adapter.cancelDiscovery()
            } catch (_: SecurityException) {
            }

            val newSocket = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                device.createRfcommSocketToServiceRecord(SPP_UUID)
            } else {
                device.createInsecureRfcommSocketToServiceRecord(SPP_UUID)
            }
            newSocket.connect()
            socket = newSocket
            outputStream = newSocket.outputStream
            connectedMac = macAddress
            Result.success(Unit)
        } catch (e: Exception) {
            disconnect()
            Result.failure(IOException("കണക്ഷൻ പരാജയപ്പെട്ടു: ${e.message}", e))
        }
    }

    fun enqueuePrint(
        macAddress: String,
        escPosBytes: ByteArray,
        chunkSize: Int = 512,
        delayMs: Long = 20L,
        onResult: ((Result<Unit>) -> Unit)? = null
    ) {
        printExecutor.execute {
            try {
                if (!isConnected(macAddress)) {
                    val conn = connect(macAddress)
                    if (conn.isFailure) {
                        onResult?.invoke(conn)
                        return@execute
                    }
                }

                val out = outputStream ?: throw IOException("OutputStream ലഭ്യമല്ല")
                var offset = 0
                while (offset < escPosBytes.size) {
                    val len = minOf(chunkSize, escPosBytes.size - offset)
                    out.write(escPosBytes, offset, len)
                    out.flush()
                    offset += len
                    if (delayMs > 0 && offset < escPosBytes.size) {
                        Thread.sleep(delayMs)
                    }
                }
                onResult?.invoke(Result.success(Unit))
            } catch (e: Exception) {
                disconnect()
                onResult?.invoke(Result.failure(IOException("പ്രിന്റ് പിഴവ്: ${e.message}", e)))
            }
        }
    }

    @Synchronized
    fun disconnect() {
        try { outputStream?.close() } catch (_: Exception) {}
        try { socket?.close() } catch (_: Exception) {}
        outputStream = null
        socket = null
        connectedMac = null
    }

    fun release() {
        disconnect()
        printExecutor.shutdown()
    }
}
