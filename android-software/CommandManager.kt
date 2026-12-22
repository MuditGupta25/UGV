package com.muditgupta.ugvcontrol

class CommandManager(
    private val bluetooth: BluetoothController,
    private val listener: Listener
) {
    interface Listener {
        fun onCommandChanged(command: String)
        fun onSpeedChanged(speedName: String)
    }

    private var currentCommand = "STOP"
    private var currentSpeed = 180

    fun move(command: String) {
        val validCommands = setOf("F", "B", "L", "R", "S")

        if (command !in validCommands) return

        if (!bluetooth.isConnected) {
            listener.onCommandChanged("NOT CONNECTED")
            return
        }

        if (bluetooth.sendCommand(command)) {
            currentCommand = command

            listener.onCommandChanged(
                when (command) {
                    "F" -> "FORWARD"
                    "B" -> "BACKWARD"
                    "L" -> "LEFT"
                    "R" -> "RIGHT"
                    else -> "STOP"
                }
            )
        }
    }

    fun stop() {
        if (bluetooth.isConnected) {
            bluetooth.sendCommand("S")
        }

        currentCommand = "S"
        listener.onCommandChanged("STOP")
    }

    fun setSpeed(speed: Int) {
        if (speed !in 0..255) return

        currentSpeed = speed

        if (bluetooth.isConnected) {
            bluetooth.sendCommand("V:$speed")
        }

        val name = when (speed) {
            130 -> "SLOW"
            180 -> "NORMAL"
            220 -> "FAST"
            255 -> "MAXIMUM"
            else -> "CUSTOM"
        }

        listener.onSpeedChanged(name)
    }

    fun handleVoicePhrase(phrase: String): Boolean {
        val text = phrase.lowercase().trim()

        // Stop commands take priority.
        if (containsAny(text, listOf("stop", "halt", "freeze"))) {
            move("S")
            return true
        }

        if (containsAny(text, listOf("backward", "backwards", "reverse", "go back"))) {
            move("B")
            return true
        }

        if (containsAny(text, listOf("forward", "ahead", "go forward"))) {
            move("F")
            return true
        }

        if (containsAny(text, listOf("left", "turn left"))) {
            move("L")
            return true
        }

        if (containsAny(text, listOf("right", "turn right"))) {
            move("R")
            return true
        }

        return false
    }

    private fun containsAny(text: String, phrases: List<String>): Boolean {
        return phrases.any { phrase ->
            Regex("""(?<![a-z])${Regex.escape(phrase)}(?![a-z])""")
                .containsMatchIn(text)
        }
    }

    fun onDisconnected() {
        currentCommand = "S"
        listener.onCommandChanged("DISCONNECTED")
    }
}
