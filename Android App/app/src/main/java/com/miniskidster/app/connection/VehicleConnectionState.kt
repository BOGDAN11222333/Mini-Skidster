package com.miniskidster.app.connection

/**
 * Connection stages reported by the BLE provisioning layer.
 * This is state only; it does not initiate Bluetooth operations.
 */
enum class BleConnectionStatus {
    DISCONNECTED,
    SCANNING,
    CONNECTING,
    DISCOVERING_SERVICES,
    CONNECTED
}

/**
 * Wi-Fi state as provisioned by the ESP32 over BLE.
 */
enum class WifiConnectionStatus {
    NOT_CONFIGURED,
    SCANNING,
    CONNECTING,
    CONNECTED,
    FAILED
}

/**
 * Immutable snapshot shared between the connection layer and the UI.
 */
data class VehicleConnectionState(
    val bleStatus: BleConnectionStatus = BleConnectionStatus.DISCONNECTED,
    val wifiStatus: WifiConnectionStatus = WifiConnectionStatus.NOT_CONFIGURED,
    val vehicleIpAddress: String? = null,
    val firmwareVersion: String? = null,
    val wifiRssiDbm: Int? = null,
    val httpReachable: Boolean = false,
    val errorMessage: String? = null
) {
    val isBleConnected: Boolean
        get() = bleStatus == BleConnectionStatus.CONNECTED

    val canAttemptHttpConnection: Boolean
        get() = wifiStatus == WifiConnectionStatus.CONNECTED &&
            !vehicleIpAddress.isNullOrBlank()
}
