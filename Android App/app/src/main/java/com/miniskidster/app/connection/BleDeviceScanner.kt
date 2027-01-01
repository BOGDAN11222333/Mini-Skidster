package com.miniskidster.app.connection

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class BleDiscoveredDevice(
    val name: String,
    val rssi: Int,
    internal val address: String
)

class BleDeviceScanner(context: Context) {
    data class State(
        val isScanning: Boolean = false,
        val devices: List<BleDiscoveredDevice> = emptyList(),
        val selectedDevice: BleDiscoveredDevice? = null,
        val error: String? = null
    ) {
        val statusText: String
            get() = when {
                isScanning -> "Scanning…"
                error != null -> "Scan error"
                devices.isNotEmpty() -> "${devices.size} found"
                else -> "Disconnected"
            }
    }

    private val appContext = context.applicationContext
    private val adapter = appContext.getSystemService(BluetoothManager::class.java)?.adapter
    private val handler = Handler(Looper.getMainLooper())
    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()
    private val timeout = Runnable { stopScan() }

    private val callback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            addResult(result)
        }

        override fun onBatchScanResults(results: MutableList<ScanResult>) {
            results.forEach(::addResult)
        }

        override fun onScanFailed(errorCode: Int) {
            handler.removeCallbacks(timeout)
            _state.value = _state.value.copy(
                isScanning = false,
                error = "BLE scan failed ($errorCode)"
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun startScan() {
        stopScan()
        if (adapter == null) {
            _state.value = State(error = "BLE is not available")
            return
        }
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S &&
            appContext.checkSelfPermission(android.Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED) {
            reportPermissionDenied()
            return
        }
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S &&
            appContext.checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            reportPermissionDenied()
            return
        }
        try {
            if (!adapter.isEnabled) {
                _state.value = State(error = "Turn Bluetooth on")
                return
            }
            val bleScanner = adapter.bluetoothLeScanner
            if (bleScanner == null) {
                _state.value = State(error = "BLE scanner unavailable")
                return
            }
            _state.value = State(isScanning = true)
            bleScanner.startScan(callback)
            handler.postDelayed(timeout, 12_000L)
        } catch (_: SecurityException) {
            reportPermissionDenied()
        } catch (error: Exception) {
            _state.value = State(error = error.message ?: "Unable to start BLE scan")
        }
    }

    @SuppressLint("MissingPermission")
    private fun addResult(result: ScanResult) {
        val device = result.device
        val name = (result.scanRecord?.deviceName ?: try {
            device.name
        } catch (_: SecurityException) {
            null
        })?.takeIf { it.isNotBlank() } ?: "Unknown device"

        val found = BleDiscoveredDevice(name, result.rssi, device.address)
        val current = _state.value
        val updated = (current.devices.filterNot { it.address == found.address } + found)
            .sortedByDescending { it.rssi }
        val selected = current.selectedDevice?.let { previous ->
            updated.firstOrNull { it.address == previous.address }
        }
        _state.value = current.copy(devices = updated, selectedDevice = selected)
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        handler.removeCallbacks(timeout)
        try {
            adapter?.bluetoothLeScanner?.stopScan(callback)
        } catch (_: SecurityException) {
            // Permission may have been revoked while scanning.
        } catch (_: IllegalStateException) {
            // Bluetooth service may have stopped.
        }
        if (_state.value.isScanning) _state.value = _state.value.copy(isScanning = false)
    }

    fun selectDevice(device: BleDiscoveredDevice) {
        _state.value = _state.value.copy(selectedDevice = device, error = null)
    }

    fun reportPermissionDenied() {
        stopScan()
        _state.value = _state.value.copy(error = "Bluetooth permission required")
    }

    companion object {
        const val DEVICE_NAME = "MiniSkidster"
    }
}
