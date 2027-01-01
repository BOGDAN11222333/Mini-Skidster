package com.miniskidster.app.connection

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
 * Movement commands are serialized with keepalive requests. Drive updates are
 * conflated so obsolete joystick positions cannot build up in a request queue.
 */
class HttpVehicleController {
    data class State(
        val connected: Boolean = false,
        val error: String? = null
    )

    private data class DriveRequest(val left: Int, val right: Int, val generation: Long)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val requestMutex = Mutex()
    private val driveRequests = Channel<DriveRequest>(Channel.CONFLATED)
    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    @Volatile private var baseUrl: String? = null
    @Volatile private var driveActive = false
    @Volatile private var generation = 0L
    private var keepAliveJob: Job? = null
    private var driveWorkerJob: Job? = null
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
                val success = requestMutex.withLock {
                    post(host, "/command", frame).first
                }
                if (success && request.generation == generation) {
                    lastDriveRequest = DriveRequest(request.left, request.right, request.generation)
                    driveActive = request.left != 0 || request.right != 0
                    _state.value = _state.value.copy(error = null)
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
        lastDriveRequest = null
        _state.value = State()

        keepAliveJob = scope.launch {
            while (isActive) {
                val startedAt = System.nanoTime()
                val host = baseUrl ?: break
                val success = requestMutex.withLock {
                    post(
                        host,
                        "/keepalive",
                        "DRIVE=${if (driveActive) 1 else 0},ARM=0,BUCKET=0"
                    ).first
                }
                if (success) {
                    _state.value = _state.value.copy(connected = true, error = null)
                } else {
                    _state.value = _state.value.copy(
                        connected = false,
                        error = "HTTP keepalive failed; check the Wi-Fi connection"
                    )
                }
                val elapsedMs = (System.nanoTime() - startedAt) / 1_000_000L
                delay((KEEPALIVE_INTERVAL_MS - elapsedMs).coerceAtLeast(0L))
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

    fun stop() {
        keepAliveJob?.cancel()
        keepAliveJob = null
        generation++
        baseUrl = null
        driveActive = false
        lastDriveRequest = null
        _state.value = State()
    }

    fun close() {
        stop()
        driveWorkerJob?.cancel()
        driveRequests.close()
        scope.coroutineContext[Job]?.cancel()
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
        private const val KEEPALIVE_INTERVAL_MS = 200L
        private const val REQUEST_TIMEOUT_MS = 300
    }
}
