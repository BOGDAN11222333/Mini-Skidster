package com.miniskidster.app.connection

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * HTTP transport for Mini-Skidster vehicle control.
 *
 * Keepalive requests take priority over queued movement requests. Drive and
 * servo updates are conflated so obsolete commands cannot build up in queues.
 */
class HttpVehicleController {
    data class State(
        val connected: Boolean = false,
        val error: String? = null
    )

    private data class DriveRequest(val left: Int, val right: Int, val generation: Long)
    private data class ServoRequest(val frame: String, val generation: Long)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val requestMutex = Mutex()
    private val driveRequests = Channel<DriveRequest>(Channel.CONFLATED)
    private val servoRequests = Channel<ServoRequest>(Channel.CONFLATED)
    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    @Volatile private var baseUrl: String? = null
    @Volatile private var driveActive = false
    @Volatile private var armActive = false
    @Volatile private var bucketActive = false
    @Volatile private var keepAlivePending = false
    @Volatile private var generation = 0L
    private var keepAliveJob: Job? = null
    private var driveWorkerJob: Job? = null
    private var servoWorkerJob: Job? = null
    private var lastDriveRequest: DriveRequest? = null

    init {
        driveWorkerJob = scope.launch {
            for (request in driveRequests) {
                val host = baseUrl ?: continue
                if (request.generation != generation) continue
                if (request.left == lastDriveRequest?.left && request.right == lastDriveRequest?.right) continue
                val frame = if (request.left == 0 && request.right == 0) {
                    "<STOP>"
                } else {
                    "<DRIVE:${request.left},${request.right}>"
                }
                val success = postMovementWhenKeepaliveIdle(host, "/command", frame)
                if (success && request.generation == generation) {
                    lastDriveRequest = DriveRequest(request.left, request.right, request.generation)
                    driveActive = request.left != 0 || request.right != 0
                    _state.value = _state.value.copy(error = null)
                }
            }
        }
        servoWorkerJob = scope.launch {
            for (request in servoRequests) {
                val host = baseUrl ?: continue
                if (request.generation != generation) continue
                val success = postMovementWhenKeepaliveIdle(host, "/command", request.frame)
                if (success && request.generation == generation) {
                    _state.value = _state.value.copy(error = null)
                } else if (request.generation == generation) {
                    _state.value = _state.value.copy(error = "Servo command failed; check the Wi-Fi connection")
                }
            }
        }
    }

    fun start(ipAddress: String) {
        val normalizedIp = ipAddress.trim()
        if (normalizedIp.isEmpty()) return
        val newBaseUrl = "http://$normalizedIp"
        if (baseUrl == newBaseUrl && keepAliveJob?.isActive == true) return

        keepAliveJob?.cancel()
        generation++
        baseUrl = newBaseUrl
        driveActive = false
        armActive = false
        bucketActive = false
        keepAlivePending = false
        lastDriveRequest = null
        _state.value = State()

        keepAliveJob = scope.launch {
            var previousCycleStartedAt = 0L
            while (isActive) {
                val cycleStartedAt = System.nanoTime()
                val cycleIntervalMs = if (previousCycleStartedAt == 0L) {
                    0L
                } else {
                    (cycleStartedAt - previousCycleStartedAt) / 1_000_000L
                }
                previousCycleStartedAt = cycleStartedAt

                val host = baseUrl ?: break
                var mutexWaitMs = 0L
                var httpDurationMs = 0L
                keepAlivePending = true
                val success = try {
                    requestMutex.withLock {
                        val lockAcquiredAt = System.nanoTime()
                        mutexWaitMs = (lockAcquiredAt - cycleStartedAt) / 1_000_000L
                        val result = post(
                            host,
                            "/keepalive",
                            "DRIVE=${if (driveActive) 1 else 0},ARM=${if (armActive) 1 else 0},BUCKET=${if (bucketActive) 1 else 0}"
                        )
                        httpDurationMs = (System.nanoTime() - lockAcquiredAt) / 1_000_000L
                        result.first
                    }
                } finally {
                    keepAlivePending = false
                }

                val cycleDurationMs = (System.nanoTime() - cycleStartedAt) / 1_000_000L
                Log.d(
                    TAG,
                    "keepalive success=$success intervalMs=$cycleIntervalMs mutexWaitMs=$mutexWaitMs httpMs=$httpDurationMs cycleMs=$cycleDurationMs"
                )

                if (success) {
                    _state.value = _state.value.copy(connected = true, error = null)
                } else {
                    _state.value = _state.value.copy(
                        connected = false,
                        error = "HTTP keepalive failed; check the Wi-Fi connection"
                    )
                }

                delay((KEEPALIVE_INTERVAL_MS - cycleDurationMs).coerceAtLeast(0L))
            }
        }
    }

    fun drive(left: Int, right: Int) {
        if (baseUrl == null) return
        driveRequests.trySend(
            DriveRequest(left.coerceIn(-100, 100), right.coerceIn(-100, 100), generation)
        )
    }

    fun stopDrive() {
        if (baseUrl != null) driveRequests.trySend(DriveRequest(0, 0, generation))
    }

    fun moveArm(up: Boolean) {
        if (baseUrl == null) return
        armActive = true
        servoRequests.trySend(ServoRequest("<ARM_MOVE:${if (up) "UP" else "DOWN"}>", generation))
    }

    fun stopArm() {
        if (baseUrl == null) return
        armActive = false
        servoRequests.trySend(ServoRequest("<ARM_STOP>", generation))
    }

    fun moveBucket(up: Boolean) {
        if (baseUrl == null) return
        bucketActive = true
        servoRequests.trySend(ServoRequest("<BUCKET_MOVE:${if (up) "UP" else "DOWN"}>", generation))
    }

    fun stopBucket() {
        if (baseUrl == null) return
        bucketActive = false
        servoRequests.trySend(ServoRequest("<BUCKET_STOP>", generation))
    }

    fun stop() {
        keepAliveJob?.cancel()
        keepAliveJob = null
        generation++
        baseUrl = null
        driveActive = false
        armActive = false
        bucketActive = false
        keepAlivePending = false
        lastDriveRequest = null
        _state.value = State()
    }

    fun close() {
        stop()
        driveWorkerJob?.cancel()
        servoWorkerJob?.cancel()
        driveRequests.close()
        servoRequests.close()
        scope.coroutineContext[Job]?.cancel()
    }

    /**
     * Waits while a keepalive is pending, then rechecks after acquiring the
     * mutex so a movement request cannot jump ahead of a waiting keepalive.
     */
    private suspend fun postMovementWhenKeepaliveIdle(
        host: String,
        path: String,
        body: String
    ): Boolean {
        while (true) {
            while (keepAlivePending) delay(MOVEMENT_RETRY_DELAY_MS)
            val result = requestMutex.withLock {
                if (keepAlivePending) {
                    null
                } else {
                    post(host, path, body).first
                }
            }
            if (result != null) return result
        }
    }

    private suspend fun post(host: String, path: String, body: String): Pair<Boolean, String?> =
        withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(host + path).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = REQUEST_TIMEOUT_MS
                    readTimeout = REQUEST_TIMEOUT_MS
                    doOutput = true
                    setRequestProperty("Content-Type", "text/plain; charset=utf-8")
                }
                connection.outputStream.use { stream ->
                    stream.write(body.toByteArray(Charsets.UTF_8))
                }
                val code = connection.responseCode
                val response = (if (code in 200..299) connection.inputStream else connection.errorStream)
                    ?.bufferedReader()
                    ?.use { it.readText() }
                Pair(code in 200..299, response)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Pair(false, error.message)
            } finally {
                connection?.disconnect()
            }
        }

    companion object {
        private const val TAG = "MiniSkidsterHTTP"
        private const val KEEPALIVE_INTERVAL_MS = 200L
        private const val MOVEMENT_RETRY_DELAY_MS = 5L
        private const val REQUEST_TIMEOUT_MS = 300
    }
}
