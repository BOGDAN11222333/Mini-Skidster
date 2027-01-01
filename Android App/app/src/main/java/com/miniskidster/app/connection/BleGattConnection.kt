package com.miniskidster.app.connection

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

data class WifiNetwork(
    val ssid: String,
    val rssiDbm: Int
)


/**
 * Owns one BLE GATT connection to the MiniSkidster ESP32.
 * A connection is considered successful only after the firmware service is discovered.
 */
class BleGattConnection(context: Context) {

    data class State(
        val status: BleConnectionStatus = BleConnectionStatus.DISCONNECTED,
        val error: String? = null,
        val wifiScanning: Boolean = false,
        val wifiNetworks: List<WifiNetwork> = emptyList(),
        val selectedWifiNetwork: WifiNetwork? = null,
        val wifiConnecting: Boolean = false,
        val wifiConnected: Boolean = false,
        val wifiIpAddress: String? = null,
        val wifiError: String? = null
    )

    private val appContext = context.applicationContext
    private val adapter = appContext.getSystemService(BluetoothManager::class.java)?.adapter
    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private var gatt: BluetoothGatt? = null
    private val notificationBuffer = StringBuilder()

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
            if (service == null ||
                service.getCharacteristic(INFO_CHARACTERISTIC_UUID) == null ||
                service.getCharacteristic(RX_CHARACTERISTIC_UUID) == null ||
                service.getCharacteristic(TX_CHARACTERISTIC_UUID) == null
            ) {
                failAndClose(bluetoothGatt, "This device does not expose the MiniSkidster BLE service")
                return
            }

            // Service discovery is sufficient to establish the BLE connection.
            // Notification setup is tracked separately so a subscription problem
            // does not tear down an otherwise valid GATT connection.
            notificationBuffer.clear()
            _state.value = State(status = BleConnectionStatus.CONNECTED)

            val txCharacteristic = service.getCharacteristic(TX_CHARACTERISTIC_UUID)
            if (!bluetoothGatt.setCharacteristicNotification(txCharacteristic, true)) {
                _state.value = State(
                    status = BleConnectionStatus.CONNECTED,
                    error = "Notification setup: setCharacteristicNotification() returned false"
                )
                return
            }

            val cccd = txCharacteristic.getDescriptor(CLIENT_CONFIGURATION_UUID)
            if (cccd == null) {
                _state.value = State(
                    status = BleConnectionStatus.CONNECTED,
                    error = "Notification setup: CCCD descriptor is missing"
                )
                return
            }

            cccd.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
            if (!bluetoothGatt.writeDescriptor(cccd)) {
                _state.value = State(
                    status = BleConnectionStatus.CONNECTED,
                    error = "Notification setup: writeDescriptor() returned false"
                )
            } else {
                _state.value = State(
                    status = BleConnectionStatus.CONNECTED,
                    error = "BLE connected; notification subscription pending"
                )
            }
        }

        @SuppressLint("MissingPermission")
        override fun onDescriptorWrite(
            bluetoothGatt: BluetoothGatt,
            descriptor: BluetoothGattDescriptor,
            status: Int
        ) {
            if (gatt !== bluetoothGatt || descriptor.uuid != CLIENT_CONFIGURATION_UUID) return
            if (status != BluetoothGatt.GATT_SUCCESS) {
                _state.value = State(
                    status = BleConnectionStatus.CONNECTED,
                    error = "Notification subscription failed: GATT status=$status"
                )
                return
            }
            notificationBuffer.clear()
            _state.value = State(status = BleConnectionStatus.CONNECTED)
        }

        override fun onCharacteristicChanged(
            bluetoothGatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            if (gatt === bluetoothGatt && characteristic.uuid == TX_CHARACTERISTIC_UUID) {
                characteristic.value?.let { consumeNotification(String(it, Charsets.UTF_8)) }
            }
        }

        override fun onCharacteristicChanged(
            bluetoothGatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            if (gatt === bluetoothGatt && characteristic.uuid == TX_CHARACTERISTIC_UUID) {
                consumeNotification(String(value, Charsets.UTF_8))
            }
        }

        override fun onCharacteristicWrite(
            bluetoothGatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            if (gatt !== bluetoothGatt || characteristic.uuid != RX_CHARACTERISTIC_UUID) return
            if (status != BluetoothGatt.GATT_SUCCESS) {
                _state.value = _state.value.copy(
                    wifiScanning = false,
                    wifiConnecting = false,
                    wifiError = "ESP32 did not accept the BLE request ($status)"
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun requestWifiScan() {
        val current = _state.value
        if (current.status != BleConnectionStatus.CONNECTED || current.wifiScanning) return
        val currentGatt = gatt ?: run {
            _state.value = current.copy(wifiError = "BLE connection is not available")
            return
        }
        val rx = currentGatt.getService(SERVICE_UUID)?.getCharacteristic(RX_CHARACTERISTIC_UUID)
        if (rx == null) {
            _state.value = current.copy(wifiError = "MiniSkidster command characteristic is missing")
            return
        }

        notificationBuffer.clear()
        _state.value = current.copy(
            wifiScanning = true,
            wifiNetworks = emptyList(),
            selectedWifiNetwork = null,
            wifiError = null
        )
        rx.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        rx.value = "<SCAN_WIFI>".toByteArray(Charsets.UTF_8)
        val accepted = try {
            currentGatt.writeCharacteristic(rx)
        } catch (_: SecurityException) {
            false
        }
        if (!accepted) {
            _state.value = _state.value.copy(
                wifiScanning = false,
                wifiError = "Could not send Wi-Fi scan request"
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun connectWifi(ssid: String, password: String) {
        val current = _state.value
        if (current.status != BleConnectionStatus.CONNECTED) {
            _state.value = current.copy(wifiError = "BLE connection is not available")
            return
        }
        if (ssid.isBlank() || ssid.length > 32 || password.length > 63) {
            _state.value = current.copy(wifiError = "SSID or password length is invalid")
            return
        }
        val currentGatt = gatt ?: run {
            _state.value = current.copy(wifiError = "BLE connection is not available")
            return
        }
        val rx = currentGatt.getService(SERVICE_UUID)?.getCharacteristic(RX_CHARACTERISTIC_UUID)
        if (rx == null) {
            _state.value = current.copy(wifiError = "MiniSkidster command characteristic is missing")
            return
        }

        notificationBuffer.clear()
        _state.value = current.copy(
            wifiScanning = false,
            wifiConnecting = true,
            wifiConnected = false,
            wifiIpAddress = null,
            wifiError = null
        )
        rx.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        rx.value = "<WIFI_CONNECT:$ssid,$password>".toByteArray(Charsets.UTF_8)
        val accepted = try {
            currentGatt.writeCharacteristic(rx)
        } catch (_: SecurityException) {
            false
        }
        if (!accepted) {
            _state.value = _state.value.copy(
                wifiConnecting = false,
                wifiError = "Could not send Wi-Fi connection request"
            )
        }
    }

    fun selectWifiNetwork(network: WifiNetwork) {
        _state.value = _state.value.copy(selectedWifiNetwork = network, wifiError = null)
    }

    private fun consumeNotification(chunk: String) {
        notificationBuffer.append(chunk)
        if (notificationBuffer.length > 4096) notificationBuffer.clear()

        while (true) {
            val start = notificationBuffer.indexOf("@B")
            if (start < 0) {
                notificationBuffer.clear()
                return
            }
            if (start > 0) notificationBuffer.delete(0, start)
            val end = notificationBuffer.indexOf("@E", 2)
            if (end < 0) return

            val payload = notificationBuffer.substring(2, end)
            notificationBuffer.delete(0, end + 2)
            handleProvisioningResponse(payload)
        }
    }

    private fun handleProvisioningResponse(payload: String) {
        when {
            payload == "WIFI_SCAN_STARTED" -> {
                _state.value = _state.value.copy(wifiScanning = true, wifiError = null)
            }
            payload == "<WIFI_LIST_START>" -> {
                _state.value = _state.value.copy(
                    wifiScanning = true,
                    wifiNetworks = emptyList(),
                    selectedWifiNetwork = null,
                    wifiError = null
                )
            }
            payload.startsWith("<WIFI:") && payload.endsWith(">") -> {
                val data = payload.substring(6, payload.length - 1)
                val separator = data.lastIndexOf(',')
                if (separator > 0) {
                    val ssid = data.substring(0, separator)
                    val rssi = data.substring(separator + 1).toIntOrNull()
                    if (ssid.isNotBlank() && rssi != null) {
                        val network = WifiNetwork(ssid, rssi)
                        val updated = (_state.value.wifiNetworks.filterNot { it.ssid == ssid } + network)
                            .sortedByDescending { it.rssiDbm }
                        _state.value = _state.value.copy(wifiNetworks = updated)
                    }
                }
            }
            payload == "<WIFI_LIST_END>" -> {
                val networks = _state.value.wifiNetworks
                _state.value = _state.value.copy(
                    wifiScanning = false,
                    wifiError = if (networks.isEmpty()) "No Wi-Fi networks found" else null
                )
            }
            payload == "WIFI_CONNECT_REQUESTED" || payload == "<WIFI_CONNECTING>" -> {
                _state.value = _state.value.copy(wifiConnecting = true, wifiConnected = false, wifiError = null)
            }
            payload.startsWith("<WIFI_CONNECTED:") && payload.endsWith(">") -> {
                val ipAddress = payload.removePrefix("<WIFI_CONNECTED:").removeSuffix(">")
                _state.value = _state.value.copy(
                    wifiConnecting = false,
                    wifiConnected = true,
                    wifiIpAddress = ipAddress,
                    wifiError = null
                )
            }
            payload == "<WIFI_RETRYING>" -> {
                _state.value = _state.value.copy(wifiConnecting = true, wifiConnected = false, wifiError = "Retrying Wi-Fi connection")
            }
            payload == "<WIFI_FAILED>" -> {
                _state.value = _state.value.copy(wifiConnecting = false, wifiConnected = false, wifiError = "Wi-Fi connection failed")
            }
            payload == "<WIFI_DISCONNECTED>" -> {
                _state.value = _state.value.copy(
                    wifiConnecting = false,
                    wifiConnected = false,
                    wifiIpAddress = null
                )
            }
            payload == "WIFI_CONNECT_BUSY" || payload.startsWith("ERROR|") -> {
                _state.value = _state.value.copy(
                    wifiScanning = false,
                    wifiConnecting = false,
                    wifiError = payload.removePrefix("ERROR|").replace('_', ' ').lowercase()
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        notificationBuffer.clear()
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
        private val CLIENT_CONFIGURATION_UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    }
}
