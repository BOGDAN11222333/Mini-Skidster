package com.miniskidster.app.connection

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

/**
 * Owns one BLE GATT connection to the MiniSkidster ESP32.
 * A connection is considered successful only after the firmware service is discovered.
 */
class BleGattConnection(context: Context) {

    data class State(
        val status: BleConnectionStatus = BleConnectionStatus.DISCONNECTED,
        val error: String? = null
    )

    private val appContext = context.applicationContext
    private val adapter = appContext.getSystemService(BluetoothManager::class.java)?.adapter
    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private var gatt: BluetoothGatt? = null

    @SuppressLint("MissingPermission")
    fun connect(device: BleDiscoveredDevice) {
        disconnect()

        if (device.name != BleDeviceScanner.DEVICE_NAME) {
            _state.value = State(error = "Select the MiniSkidster device")
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            appContext.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) {
            _state.value = State(error = "Bluetooth connect permission required")
            return
        }

        val bluetoothAdapter = adapter
        if (bluetoothAdapter == null || !bluetoothAdapter.isEnabled) {
            _state.value = State(error = "Bluetooth is unavailable or turned off")
            return
        }

        try {
            val remoteDevice = bluetoothAdapter.getRemoteDevice(device.address)
            _state.value = State(status = BleConnectionStatus.CONNECTING)

            val newGatt = remoteDevice.connectGatt(
                appContext,
                false,
                gattCallback,
                BluetoothDevice.TRANSPORT_LE
            )

            if (newGatt == null) {
                _state.value = State(error = "Could not start BLE connection")
            } else {
                gatt = newGatt
            }
        } catch (_: SecurityException) {
            _state.value = State(error = "Bluetooth connect permission required")
        } catch (_: IllegalArgumentException) {
            _state.value = State(error = "Invalid BLE device address")
        } catch (error: Exception) {
            _state.value = State(error = error.message ?: "Unable to connect over BLE")
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(
            bluetoothGatt: BluetoothGatt,
            status: Int,
            newState: Int
        ) {
            if (gatt !== bluetoothGatt) return

            if (status != BluetoothGatt.GATT_SUCCESS) {
                failAndClose(bluetoothGatt, "BLE connection failed ($status)")
                return
            }

            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    _state.value = State(status = BleConnectionStatus.DISCOVERING_SERVICES)
                    val started = try {
                        bluetoothGatt.discoverServices()
                    } catch (_: SecurityException) {
                        false
                    }
                    if (!started) failAndClose(bluetoothGatt, "Could not discover MiniSkidster services")
                }

                BluetoothProfile.STATE_DISCONNECTED -> {
                    closeGatt(bluetoothGatt)
                    if (gatt === bluetoothGatt) gatt = null
                    _state.value = State(error = "BLE connection was lost")
                }
            }
        }

        @SuppressLint("MissingPermission")
        override fun onServicesDiscovered(bluetoothGatt: BluetoothGatt, status: Int) {
            if (gatt !== bluetoothGatt) return

            if (status != BluetoothGatt.GATT_SUCCESS) {
                failAndClose(bluetoothGatt, "BLE service discovery failed ($status)")
                return
            }

            val service = bluetoothGatt.getService(SERVICE_UUID)
            val hasRequiredCharacteristics = service != null &&
                service.getCharacteristic(INFO_CHARACTERISTIC_UUID) != null &&
                service.getCharacteristic(RX_CHARACTERISTIC_UUID) != null &&
                service.getCharacteristic(TX_CHARACTERISTIC_UUID) != null

            if (!hasRequiredCharacteristics) {
                failAndClose(bluetoothGatt, "This device does not expose the MiniSkidster BLE service")
                return
            }

            _state.value = State(status = BleConnectionStatus.CONNECTED)
        }
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        val current = gatt
        gatt = null
        if (current != null) {
            try {
                current.disconnect()
            } catch (_: SecurityException) {
                // The connection is still closed below.
            } finally {
                closeGatt(current)
            }
        }
        _state.value = State()
    }

    fun close() {
        disconnect()
    }

    @SuppressLint("MissingPermission")
    private fun failAndClose(bluetoothGatt: BluetoothGatt, message: String) {
        if (gatt === bluetoothGatt) gatt = null
        try {
            bluetoothGatt.disconnect()
        } catch (_: SecurityException) {
            // Close the GATT client regardless.
        } finally {
            closeGatt(bluetoothGatt)
        }
        _state.value = State(error = message)
    }

    private fun closeGatt(bluetoothGatt: BluetoothGatt) {
        try {
            bluetoothGatt.close()
        } catch (_: Exception) {
            // Nothing else can be done if the platform GATT client has already closed.
        }
    }

    companion object {
        private val SERVICE_UUID = UUID.fromString("7b2e0001-6d3a-4f8c-9b21-5a7d3c8e1000")
        private val INFO_CHARACTERISTIC_UUID = UUID.fromString("7b2e0002-6d3a-4f8c-9b21-5a7d3c8e1000")
        private val RX_CHARACTERISTIC_UUID = UUID.fromString("7b2e0005-6d3a-4f8c-9b21-5a7d3c8e1000")
        private val TX_CHARACTERISTIC_UUID = UUID.fromString("7b2e0006-6d3a-4f8c-9b21-5a7d3c8e1000")
    }
}
