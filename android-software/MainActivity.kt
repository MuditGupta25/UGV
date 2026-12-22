package com.muditgupta.ugvcontrol

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity(),
    BluetoothController.Listener,
    CommandManager.Listener,
    VoiceController.Listener {

    companion object {
        private const val REQUEST_BLUETOOTH = 101
        private const val REQUEST_MICROPHONE = 102
        private const val REQUEST_ENABLE_BLUETOOTH = 103
    }

    private lateinit var bluetooth: BluetoothController
    private lateinit var commands: CommandManager
    private lateinit var voice: VoiceController

    private lateinit var statusText: TextView
    private lateinit var movementText: TextView
    private lateinit var speedText: TextView
    private lateinit var voiceButton: Button
    private lateinit var bluetoothButton: Button

    private val speedButtons = mutableListOf<Button>()

    private var pendingBluetoothAction = false
    private var pendingVoiceAction = false

    private var selectedSpeed = 180

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        bluetooth = BluetoothController(this, this)
        commands = CommandManager(bluetooth, this)
        voice = VoiceController(this, this)

        buildInterface()
    }

    private fun buildInterface() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(16))
            gravity = Gravity.CENTER_HORIZONTAL
            setBackgroundColor(0xFF101820.toInt())
        }

        // ---------------- TOP BAR ----------------

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val title = TextView(this).apply {
            text = "UGV CONTROL"
            textSize = 23f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(0xFFFFFFFF.toInt())
        }

        topBar.addView(
            title,
            LinearLayout.LayoutParams(0, dp(55), 1f)
        )

        bluetoothButton = Button(this).apply {
            text = "BT"
            textSize = 13f
            setOnClickListener {
                requestBluetoothConnection()
            }
        }

        topBar.addView(
            bluetoothButton,
            LinearLayout.LayoutParams(dp(65), dp(48))
        )

        root.addView(topBar)

        // ---------------- STATUS ----------------

        statusText = TextView(this).apply {
            text = "Bluetooth: Disconnected"
            textSize = 14f
            setTextColor(0xFFB0BEC5.toInt())
            gravity = Gravity.CENTER
        }

        root.addView(
            statusText,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(38)
            )
        )

        val divider = View(this).apply {
            setBackgroundColor(0xFF34414B.toInt())
        }

        root.addView(
            divider,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(1)
            )
        )

        // ---------------- MOVEMENT + SPEED ----------------

        val controlArea = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        val movementArea = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }

        val movementHeading = makeHeading("MOVEMENT")
        movementArea.addView(movementHeading)

        val grid = GridLayout(this).apply {
            rowCount = 3
            columnCount = 3
            alignmentMode = GridLayout.ALIGN_BOUNDS
        }

        addDirectionButton(grid, "↑", 0, 1, "F")
        addDirectionButton(grid, "←", 1, 0, "L")
        addDirectionButton(grid, "STOP", 1, 1, "S")
        addDirectionButton(grid, "→", 1, 2, "R")
        addDirectionButton(grid, "↓", 2, 1, "B")

        movementArea.addView(grid)

        controlArea.addView(
            movementArea,
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.5f)
        )

        // ---------------- SPEED CONTROLS ----------------

        val speedArea = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }

        speedArea.addView(makeHeading("SPEED"))

        addSpeedButton(speedArea, "1  SLOW", 130)
        addSpeedButton(speedArea, "2  NORMAL", 180)
        addSpeedButton(speedArea, "3  FAST", 220)
        addSpeedButton(speedArea, "4  MAX", 255)

        controlArea.addView(
            speedArea,
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )

        root.addView(
            controlArea,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        // ---------------- CURRENT MOVEMENT ----------------

        movementText = TextView(this).apply {
            text = "Movement: STOP"
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(0xFFFFFFFF.toInt())
        }

        root.addView(
            movementText,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(40)
            )
        )

        speedText = TextView(this).apply {
            text = "Selected speed: NORMAL"
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(0xFFB0BEC5.toInt())
        }

        root.addView(
            speedText,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(30)
            )
        )

        // ---------------- VOICE BUTTON ----------------

        voiceButton = Button(this).apply {
            text = "MICROPHONE OFF"
            textSize = 16f
            setOnClickListener {
                toggleVoice()
            }
        }

        root.addView(
            voiceButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(62)
            )
        )

        setContentView(root)

        updateSpeedHighlight()
    }

    // ---------------- UI HELPERS ----------------

    private fun makeHeading(text: String): TextView {
        return TextView(this).apply {
            this.text = text
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(0xFF80CBC4.toInt())
            setPadding(0, dp(8), 0, dp(12))
        }
    }

    private fun addDirectionButton(
        grid: GridLayout,
        label: String,
        row: Int,
        column: Int,
        command: String
    ) {
        val button = Button(this).apply {
            text = label
            textSize = if (label == "STOP") 13f else 24f

            setOnClickListener {
                commands.move(command)
            }
        }

        val params = GridLayout.LayoutParams(
            GridLayout.spec(row),
            GridLayout.spec(column, 1f)
        ).apply {
            width = 0
            height = dp(67)
            setMargins(dp(2), dp(2), dp(2), dp(2))
        }

        grid.addView(button, params)
    }

    private fun addSpeedButton(
        parent: LinearLayout,
        label: String,
        speed: Int
    ) {
        val button = Button(this).apply {
            text = label
            textSize = 11f

            setOnClickListener {
                selectedSpeed = speed
                commands.setSpeed(speed)
                updateSpeedHighlight()
            }
        }

        speedButtons.add(button)

        parent.addView(
            button,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(55)
            ).apply {
                setMargins(dp(2), dp(3), dp(2), dp(3))
            }
        )
    }

    private fun updateSpeedHighlight() {
        val speeds = listOf(130, 180, 220, 255)

        speedButtons.forEachIndexed { index, button ->
            button.alpha =
                if (speeds[index] == selectedSpeed) 1f else 0.55f
        }
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    // ---------------- BLUETOOTH ----------------

    private fun requestBluetoothConnection() {
        if (Build.VERSION.SDK_INT >= 31 &&
            checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)
            != PackageManager.PERMISSION_GRANTED
        ) {
            pendingBluetoothAction = true

            requestPermissions(
                arrayOf(Manifest.permission.BLUETOOTH_CONNECT),
                REQUEST_BLUETOOTH
            )
            return
        }

        showPairedDevices()
    }

    private fun showPairedDevices() {
        val adapter = BluetoothAdapter.getDefaultAdapter()

        if (adapter == null) {
            toast("Bluetooth is not supported")
            return
        }

        if (!adapter.isEnabled) {
            try {
                @Suppress("DEPRECATION")
                startActivityForResult(
                    Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE),
                    REQUEST_ENABLE_BLUETOOTH
                )
            } catch (e: Exception) {
                toast("Please enable Bluetooth in Android settings")
            }
            return
        }

        val devices = try {
            bluetooth.getPairedDevices()
        } catch (e: SecurityException) {
            toast("Bluetooth permission missing")
            return
        }

        if (devices.isEmpty()) {
            toast("Pair ESP32-UGV from Android Bluetooth settings first")
            return
        }

        val labels = devices.map {
            "${it.name ?: "Unknown device"}\n${it.address}"
        }.toTypedArray()

        AlertDialog.Builder(this)
            .setTitle("Select your ESP32")
            .setItems(labels) { _, which ->
                bluetooth.connect(devices[which])
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // ---------------- VOICE CONTROL ----------------

    private fun toggleVoice() {
        if (voice.isActive) {
            voice.stopListening()
            commands.stop()
            return
        }

        if (!bluetooth.isConnected) {
            toast("Connect to ESP32 first")
            return
        }

        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            pendingVoiceAction = true

            requestPermissions(
                arrayOf(Manifest.permission.RECORD_AUDIO),
                REQUEST_MICROPHONE
            )
            return
        }

        voice.startListening()
    }

    // ---------------- PERMISSIONS ----------------

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(
            requestCode,
            permissions,
            grantResults
        )

        when (requestCode) {
            REQUEST_BLUETOOTH -> {
                pendingBluetoothAction = false

                if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
                    showPairedDevices()
                } else {
                    toast("Bluetooth permission denied")
                }
            }

            REQUEST_MICROPHONE -> {
                pendingVoiceAction = false

                if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
                    if (bluetooth.isConnected) {
                        voice.startListening()
                    } else {
                        toast("Connect to ESP32 first")
                    }
                } else {
                    toast("Microphone permission denied")
                }
            }
        }
    }

    @Deprecated("Deprecated Android API, retained for Bluetooth enable flow")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == REQUEST_ENABLE_BLUETOOTH) {
            if (resultCode == RESULT_OK) {
                showPairedDevices()
            } else {
                toast("Bluetooth was not enabled")
            }
        }
    }

    // ---------------- LISTENER CALLBACKS ----------------

    override fun onConnectionChanged(
        connected: Boolean,
        message: String
    ) {
        runOnUiThread {
            statusText.text = "Bluetooth: $message"

            bluetoothButton.text =
                if (connected) "BT ON" else "BT"

            if (connected) {
                commands.setSpeed(selectedSpeed)
            } else {
                commands.onDisconnected()
                voice.stopListening()
            }
        }
    }

    override fun onMessageReceived(message: String) {
        runOnUiThread {
            if (message.startsWith("STATUS:")) {
                statusText.text = message
            }
        }
    }

    override fun onCommandChanged(command: String) {
        runOnUiThread {
            movementText.text = "Movement: $command"
        }
    }

    override fun onSpeedChanged(speedName: String) {
        runOnUiThread {
            speedText.text = "Selected speed: $speedName"
            updateSpeedHighlight()
        }
    }

    override fun onSpeechRecognized(text: String) {
        runOnUiThread {
            val accepted = commands.handleVoicePhrase(text)

            if (!accepted) {
                toast("Not recognised: $text")
            }
        }
    }

    override fun onVoiceStatusChanged(
        active: Boolean,
        message: String
    ) {
        runOnUiThread {
            voiceButton.text =
                if (active) "VOICE ON — TAP TO STOP"
                else "MICROPHONE OFF"

            if (active) {
                statusText.text = message
            }
        }
    }

    // ---------------- LIFECYCLE ----------------

    override fun onStop() {
        // Stop movement when the app goes into the background.
        if (::commands.isInitialized) {
            commands.stop()
        }

        if (::voice.isInitialized) {
            voice.stopListening()
        }

        super.onStop()
    }

    override fun onDestroy() {
        if (::bluetooth.isInitialized) {
            bluetooth.disconnect()
        }

        super.onDestroy()
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}
