package com.miniskidster.app

import java.net.HttpURLConnection
import java.net.URL
import java.util.ArrayDeque
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit

data class VehicleStatus(
    val connected: Boolean = false,
    val ipAddress: String = "",
    val firmware: String = "",
    val message: String = "Not connected"
)

class VehicleHttpClient(
    private val onStatus: (VehicleStatus) -> Unit,
    private val onMessage: (String) -> Unit
) {
    private val executor: ScheduledExecutorService = Executors.newSingleThreadScheduledExecutor()
    private val lock = Any()
    private val pendingCommands = ArrayDeque<String>()
    private var baseUrl: String? = null
    private var connected = false
    private var driveActive = false
    private var armActive = false
    private var bucketActive = false
    private var pendingDrive: String? = null
    private var pendingDriveStop = false
    private var pendingEmergencyStop = false
    private var lastKeepaliveAt = 0L
    private var lastDriveFrame: String? = null

    init {
        executor.scheduleWithFixedDelay(::pump, 0, 25, TimeUnit.MILLISECONDS)
    }

    fun connect(host: String) {
        val normalized = normalizeHost(host)
        if (normalized == null) {
            onMessage("Enter the ESP32 IP address shown after Wi-Fi provisioning.")
            return
        }
        synchronized(lock) {
            baseUrl = normalized
            connected = false
            driveActive = false
            armActive = false
            bucketActive = false
            pendingDrive = null
            pendingCommands.clear()
            pendingEmergencyStop = false
            pendingDriveStop = false
            lastKeepaliveAt = 0L
        }
        onStatus(VehicleStatus(message = "Checking $normalized…"))
        executor.execute {
            try {
                val response = request("GET", "$normalized/status")
                if (!response.startsWith("MINISKIDSTER_STATUS")) {
                    throw IllegalStateException("Unexpected response from the ESP32.")
                }
                val keepalive = request(
                    "POST",
                    "$normalized/keepalive",
                    "DRIVE=0,ARM=0,BUCKET=0"
                )
                if (!keepalive.startsWith("KEEPALIVE|CONNECTED")) {
                    throw IllegalStateException(keepalive)
                }
                val fields = response.lineSequence().mapNotNull { line ->
                    val index = line.indexOf('=')
                    if (index > 0) line.substring(0, index) to line.substring(index + 1).trim() else null
                }.toMap()
                synchronized(lock) {
                    connected = true
                    baseUrl = normalized
                    lastKeepaliveAt = 0L
                }
                onStatus(
                    VehicleStatus(
                        connected = true,
                        ipAddress = fields["IP"].orEmpty(),
                        firmware = fields["FIRMWARE"].orEmpty().ifBlank { "Unknown" },
                        message = "Wi-Fi control ready"
                    )
                )
                onMessage("Connected to MiniSkidster at ${fields["IP"] ?: normalized.removePrefix("http://")}.")
            } catch (error: Exception) {
                onStatus(VehicleStatus(message = "Connection failed"))
                onMessage(error.message ?: "Could not reach the ESP32.")
            }
        }
    }

    fun refreshStatus() {
        enqueue {
            val host = synchronized(lock) { baseUrl } ?: return@enqueue
            try {
                val body = request("GET", "$host/status")
                onMessage(body.lines().joinToString(" · "))
            } catch (error: Exception) {
                reportFailure(error)
            }
        }
    }

    fun ping() = queueCommand("<PING>")

    fun setDrive(left: Int, right: Int) {
        if (left == 0 && right == 0) {
            stopDrive()
            return
        }
        synchronized(lock) {
            if (!connected) return
            driveActive = true
            pendingDriveStop = false
            pendingDrive = "<DRIVE:$left,$right>"
        }
    }

    fun stopDrive() {
        synchronized(lock) {
            driveActive = false
            pendingDrive = null
            pendingDriveStop = true
            lastDriveFrame = null
        }
    }

    fun setArm(direction: String?) = setHeldControl("ARM", direction)
    fun setBucket(direction: String?) = setHeldControl("BUCKET", direction)

    fun stopAll() {
        synchronized(lock) {
            driveActive = false
            armActive = false
            bucketActive = false
            pendingDrive = null
            pendingCommands.clear()
            pendingEmergencyStop = true
            pendingDriveStop = false
            lastDriveFrame = null
        }
    }

    fun close() {
        val host: String?
        val shouldStop: Boolean
        synchronized(lock) {
            host = baseUrl
            shouldStop = connected
            connected = false
            driveActive = false
            armActive = false
            bucketActive = false
            pendingDrive = null
            pendingCommands.clear()
            pendingEmergencyStop = false
            pendingDriveStop = false
        }
        if (host != null && shouldStop) {
            executor.execute {
                try {
                    request("POST", "$host/command", "<STOP>")
                    request("POST", "$host/command", "<ARM_STOP>")
                    request("POST", "$host/command", "<BUCKET_STOP>")
                    request("POST", "$host/keepalive", "DRIVE=0,ARM=0,BUCKET=0")
                } catch (error: Exception) {
                    onMessage(error.message ?: "Could not send shutdown stop; firmware safety timeouts will stop controls.")
                }
            }
        }
        executor.shutdown()
    }

    private fun setHeldControl(control: String, direction: String?) {
        val stopCommand = "<${control}_STOP>"
        synchronized(lock) {
            if (!connected) return
            val isArm = control == "ARM"
            if (direction == null) {
                if (isArm) armActive = false else bucketActive = false
                pendingCommands.removeAll { it.startsWith("<${control}_MOVE:") }
                pendingCommands.addFirst(stopCommand)
            } else {
                if (isArm) armActive = true else bucketActive = true
                pendingCommands.removeAll { it.startsWith("<${control}_MOVE:") }
                pendingCommands.addLast("<${control}_MOVE:$direction>")
            }
        }
    }

    private fun queueCommand(command: String) {
        synchronized(lock) {
            if (connected) pendingCommands.addLast(command)
            else {
                onMessage("Connect to the ESP32 over Wi-Fi before sending commands.")
                return
            }
        }
    }

    private fun enqueue(action: () -> Unit) {
        executor.execute(action)
    }

    private fun pump() {
        val host: String
        val command: String?
        val flags: String
        val shouldSendKeepalive: Boolean
        synchronized(lock) {
            host = baseUrl ?: return
            if (!connected) return
            command = when {
                pendingEmergencyStop -> {
                    pendingEmergencyStop = false
                    pendingCommands.addFirst("<BUCKET_STOP>")
                    pendingCommands.addFirst("<ARM_STOP>")
                    "<STOP>"
                }
                pendingDriveStop -> {
                    pendingDriveStop = false
                    "<STOP>"
                }
                pendingCommands.isNotEmpty() -> pendingCommands.removeFirst()
                pendingDrive != null && pendingDrive != lastDriveFrame -> {
                    pendingDrive.also { pendingDrive = null; lastDriveFrame = it }
                }
                else -> null
            }
            flags = "DRIVE=${if (driveActive) 1 else 0},ARM=${if (armActive) 1 else 0},BUCKET=${if (bucketActive) 1 else 0}"
            shouldSendKeepalive = System.currentTimeMillis() - lastKeepaliveAt >= KEEPALIVE_INTERVAL_MS
        }
        try {
            if (command != null) {
                val response = request("POST", "$host/command", command)
                if (response.startsWith("ERROR|")) throw IllegalStateException(response)
                if (command == "<PING>") onMessage("ESP32: $response")
            }
            if (shouldSendKeepalive) {
                val response = request("POST", "$host/keepalive", flags)
                if (!response.startsWith("KEEPALIVE|CONNECTED")) throw IllegalStateException(response)
                synchronized(lock) { lastKeepaliveAt = System.currentTimeMillis() }
            }
        } catch (error: Exception) {
            reportFailure(error)
        }
    }

    private fun reportFailure(error: Exception) {
        synchronized(lock) {
            connected = false
            driveActive = false
            armActive = false
            bucketActive = false
            pendingDrive = null
            pendingCommands.clear()
        }
        onStatus(VehicleStatus(message = "Connection lost"))
        onMessage(error.message ?: "The ESP32 stopped responding; firmware safety timeouts will stop active controls.")
    }

    private fun request(method: String, url: String, body: String? = null): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.connectTimeout = REQUEST_TIMEOUT_MS
            connection.readTimeout = REQUEST_TIMEOUT_MS
            connection.setRequestProperty("Content-Type", "text/plain; charset=utf-8")
            if (body != null) {
                connection.doOutput = true
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val statusCode = connection.responseCode
            val stream = if (statusCode in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader()?.use { it.readText() }.orEmpty().trim()
            if (statusCode !in 200..299) throw IllegalStateException("ESP32 HTTP $statusCode: $response")
            return response
        } finally {
            connection.disconnect()
        }
    }

    private fun normalizeHost(input: String): String? {
        val host = input.trim().removePrefix("http://").removePrefix("https://").trimEnd('/')
        if (host.isBlank() || host.any { it.isWhitespace() || it == '/' }) return null
        return "http://$host"
    }

    companion object {
        private const val KEEPALIVE_INTERVAL_MS = 200L
        private const val REQUEST_TIMEOUT_MS = 300
    }
}
