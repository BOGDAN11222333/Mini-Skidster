package com.miniskidster.app.connection

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Thread-safe state holder for the vehicle connection lifecycle.
 *
 * BLE and HTTP implementations will update this state in later steps.
 * Keeping state ownership outside Compose prevents UI recomposition from
 * controlling communication lifecycles or safety timing.
 */
class VehicleConnectionManager {

    private val _state = MutableStateFlow(VehicleConnectionState())
    val state: StateFlow<VehicleConnectionState> = _state.asStateFlow()

    fun updateBleStatus(status: BleConnectionStatus) {
        _state.update { current ->
            current.copy(
                bleStatus = status,
                errorMessage = if (status == BleConnectionStatus.CONNECTED) {
                    null
                } else {
                    current.errorMessage
                }
            )
        }
    }

    fun updateWifiStatus(status: WifiConnectionStatus) {
        _state.update { current ->
            current.copy(
                wifiStatus = status,
                vehicleIpAddress = if (status == WifiConnectionStatus.CONNECTED) {
                    current.vehicleIpAddress
                } else {
                    null
                },
                httpReachable = if (status == WifiConnectionStatus.CONNECTED) {
                    current.httpReachable
                } else {
                    false
                }
            )
        }
    }

    fun onWifiConnected(ipAddress: String) {
        _state.update {
            it.copy(
                wifiStatus = WifiConnectionStatus.CONNECTED,
                vehicleIpAddress = ipAddress.trim().takeIf(String::isNotEmpty),
                httpReachable = false,
                errorMessage = null
            )
        }
    }

    fun updateVehicleInformation(firmwareVersion: String?, rssiDbm: Int?) {
        _state.update {
            it.copy(
                firmwareVersion = firmwareVersion ?: it.firmwareVersion,
                wifiRssiDbm = rssiDbm ?: it.wifiRssiDbm
            )
        }
    }

    fun updateHttpReachability(reachable: Boolean) {
        _state.update { it.copy(httpReachable = reachable) }
    }

    fun reportError(message: String) {
        _state.update { it.copy(errorMessage = message) }
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    fun reset() {
        _state.value = VehicleConnectionState()
    }
}
