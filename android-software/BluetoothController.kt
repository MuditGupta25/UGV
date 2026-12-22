package com.muditgupta.ugvcontrol

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.io.IOException
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class BluetoothController(
    context: Context,
    private val listener: Listener
) {
    interface Listener {
        fun onConnectionChanged(connected: Boolean, message: String)
        fun onMessageReceived(message: String)
    }

    companion object {
        private val SPP_UUID: UUID =
            UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

        private const val HEARTBEAT_INTERVAL_MS = 250L
    }

    private val adapter: BluetoothAdapter? =
        (context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter

    @Volatile
    var isConnected = false
        private set

    @Volatile
    private var socket: BluetoothSocket? = null

    private var outputStream: OutputStream? = null
    private val writeLock = Any()

    private var heartbeatExecutor =
        Executors.newSingleThreadScheduledExecutor()

    @SuppressLint("MissingPermission")
    fun getPairedDevices(): List<BluetoothDevice> {
        return adapter?.bondedDevices
            ?.toList()
            ?.sortedBy { it.name ?: it.address }
            ?: emptyList()
    }

    @SuppressLint("MissingPermission")
    fun connect(device: BluetoothDevice) {
        disconnect()

        listener.onConnectionChanged(false, "Connecting to ${device.name ?: device.address}...")

        Thread {
            try {
                val newSocket = device.createRfcommSocketToServiceRecord(SPP_UUID)
                socket = newSocket

                newSocket.connect()

                socket = newSocket
                outputStream = newSocket.outputStream
                isConnected = true

                listener.onConnectionChanged(true, "Connected to ${device.name ?: device.address}")

                startHeartbeat()
                startReader(newSocket)

            } catch (e: Exception) {
                closeConnection()
                listener.onConnectionChanged(
                    false,
                    "Connection failed: ${e.message ?: "Unknown error"}"
                )
            }
        }.start()
    }

    fun sendCommand(command: String): Boolean {
        if (!isConnected) return false

        return try {
            synchronized(writeLock) {
                val stream = outputStream ?: return false
                stream.write("$command\n".toByteArray(Charsets.UTF_8))
                stream.flush()
            }
            true
        } catch (e: IOException) {
            closeConnection()
            listener.onConnectionChanged(false, "Bluetooth communication lost")
            false
        }
    }

    private fun startHeartbeat() {
        heartbeatExecutor.shutdownNow()
        heartbeatExecutor = Executors.newSingleThreadScheduledExecutor()

        heartbeatExecutor.scheduleAtFixedRate(
            {
                if (isConnected) {
                    sendCommand("H")
                }
            },
            0,
            HEARTBEAT_INTERVAL_MS,
            TimeUnit.MILLISECONDS
        )
    }

    private fun startReader(activeSocket: BluetoothSocket) {
        Thread {
            try {
                val reader = BufferedReader(
                    InputStreamReader(activeSocket.inputStream, Charsets.UTF_8)
                )

                while (isConnected && activeSocket.isConnected) {
                    val line = reader.readLine() ?: break
                    listener.onMessageReceived(line.trim())
                }
            } catch (_: Exception) {
                // The connection may have been closed.
            }

            if (socket === activeSocket && isConnected) {
                closeConnection()
                listener.onConnectionChanged(false, "Bluetooth disconnected")
            }
        }.start()
    }

    fun disconnect() {
        if (isConnected) {
            sendCommand("S")
        }

        closeConnection()
    }

    private fun closeConnection() {
        isConnected = false

        heartbeatExecutor.shutdownNow()

        try {
            socket?.close()
        } catch (_: Exception) {
        }

        socket = null
        outputStream = null
    }
}
