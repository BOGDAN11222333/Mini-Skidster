package com.miniskidster.app

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid
import java.nio.charset.StandardCharsets
import java.util.ArrayDeque
import java.util.UUID

data class BleDevice(val device: BluetoothDevice, val name: String)
data class WifiNetwork(val ssid: String, val rssi: Int)

class BleProvisioner(
    context: Context,
    private val listener: Listener
) {
    interface Listener {
        fun onStatus(message: String)
        fun onDevices(devices: List<BleDevice>)
        fun onConnected(connected: Boolean)
        fun onWifiNetworks(networks: List<WifiNetwork>)
        fun onWifiConnected(ipAddress: String)
        fun onMessage(message: String)
    }

    private val appContext = context.applicationContext
    private val manager = appContext.getSystemService(Context.BLUETOOTH_SERVICE) as android.bluetooth.BluetoothManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val devices = linkedMapOf<String, BleDevice>()
    private val writeLock = Any()
    private val pendingWrites = ArrayDeque<ByteArray>()
    private val notificationBuffer = StringBuilder()
    private var scanner = manager.adapter?.bluetoothLeScanner
    private var gatt: BluetoothGatt? = null
    private var rxCharacteristic: BluetoothGattCharacteristic? = null
    private var txCharacteristic: BluetoothGattCharacteristic? = null
    private var scanCallback: ScanCallback? = null
    private var scanning = false
    private var wifiNetworks = mutableListOf<WifiNetwork>()

    private val scanTimeout = Runnable { stopScan() }

    @SuppressLint("MissingPermission")
    fun startScan() {
        val adapter = manager.adapter
        if (adapter == null || !adapter.isEnabled) {
            listener.onStatus("Bluetooth is unavailable or turned off.")
            return
        }
        scanner = adapter.bluetoothLeScanner
        val activeScanner = scanner
        if (activeScanner == null) {
            listener.onStatus("Bluetooth scanning is unavailable.")
            return
        }

        stopScan()
        devices.clear()
        listener.onDevices(emptyList())
        scanning = true
        listener.onStatus("Scanning for MiniSkidster…")
        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: android.bluetooth.le.ScanResult) {
                val device = result.device
                val name = device.name ?: result.scanRecord?.deviceName ?: "MiniSkidster"
                devices[device.address] = BleDevice(device, name)
                listener.onDevices(devices.values.toList())
            }

            override fun onScanFailed(errorCode: Int) {
                scanning = false
                listener.onStatus("Bluetooth scan failed (code $errorCode).")
            }
        }
        scanCallback = callback
        try {
            activeScanner.startScan(
                listOf(ScanFilter.Builder().setServiceUuid(ParcelUuid(SERVICE_UUID)).build()),
                ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(),
                callback
            )
            mainHandler.postDelayed(scanTimeout, SCAN_DURATION_MS)
        } catch (error: SecurityException) {
            scanning = false
            listener.onStatus("Bluetooth scan permission is missing.")
        }
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        mainHandler.removeCallbacks(scanTimeout)
        val callback = scanCallback
        val activeScanner = scanner
        if (scanning && callback != null && activeScanner != null) {
            try {
                activeScanner.stopScan(callback)
            } catch (_: SecurityException) {
                listener.onStatus("Bluetooth scan permission is missing.")
            }
        }
        scanning = false
    }

    @SuppressLint("MissingPermission")
    fun connect(device: BluetoothDevice) {
        stopScan()
        disconnect()
        listener.onStatus("Connecting to MiniSkidster…")
        try {
            gatt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                device.connectGatt(appContext, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
            } else {
                device.connectGatt(appContext, false, gattCallback)
            }
        } catch (error: SecurityException) {
            listener.onStatus("Bluetooth connect permission is missing.")
        }
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        val currentGatt = gatt
        gatt = null
        rxCharacteristic = null
        txCharacteristic = null
        synchronized(writeLock) {
            pendingWrites.clear()
        }
        if (currentGatt != null) {
            try {
                currentGatt.disconnect()
                currentGatt.close()
            } catch (_: SecurityException) {
                listener.onStatus("Bluetooth connect permission is missing.")
            }
        }
        listener.onConnected(false)
    }

    fun requestWifiScan() = sendFrame("<SCAN_WIFI>")

    fun connectWifi(ssid: String, password: String) {
        if (ssid.isBlank() || ssid.contains(',')) {
            listener.onStatus("Choose a Wi-Fi name without commas; the firmware protocol uses commas as separators.")
            return
        }
        if (ssid.toByteArray(StandardCharsets.UTF_8).size > 32 ||
            password.toByteArray(StandardCharsets.UTF_8).size > 63
        ) {
            listener.onStatus("Wi-Fi name or password is longer than the firmware allows.")
            return
        }
        sendFrame("<WIFI_CONNECT:$ssid,$password>")
    }

    @SuppressLint("MissingPermission")
    private fun sendFrame(frame: String) {
        val currentGatt = gatt
        if (currentGatt == null || rxCharacteristic == null) {
            listener.onStatus("Connect to the MiniSkidster over Bluetooth first.")
            return
        }
        val bytes = frame.toByteArray(StandardCharsets.UTF_8)
        synchronized(writeLock) {
            bytes.toList().chunked(20).forEach { chunk ->
                pendingWrites.addLast(chunk.toByteArray())
            }
            if (pendingWrites.size == bytes.size / 20 + if (bytes.size % 20 == 0) 0 else 1) {
                writeNextChunk(currentGatt)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun writeNextChunk(currentGatt: BluetoothGatt) {
        val characteristic = rxCharacteristic ?: return
        val bytes = synchronized(writeLock) { pendingWrites.peekFirst() } ?: return
        val started = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                currentGatt.writeCharacteristic(
                    characteristic,
                    bytes,
                    BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                ) == BluetoothStatusCodes.SUCCESS
            } else {
                characteristic.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                characteristic.value = bytes
                currentGatt.writeCharacteristic(characteristic)
            }
        } catch (error: SecurityException) {
            listener.onStatus("Bluetooth write permission is missing.")
            false
        }
        if (!started) listener.onStatus("Could not send the Bluetooth command.")
    }

    private val gattCallback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS || newState == BluetoothProfile.STATE_DISCONNECTED) {
                listener.onConnected(false)
                listener.onStatus(if (status == BluetoothGatt.GATT_SUCCESS) "Bluetooth disconnected." else "Bluetooth connection failed (code $status).")
                gatt.close()
                if (this@BleProvisioner.gatt == gatt) this@BleProvisioner.gatt = null
                return
            }
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                listener.onStatus("Bluetooth connected; discovering device services…")
                gatt.discoverServices()
            }
        }

        @SuppressLint("MissingPermission")
        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                listener.onStatus("Could not read MiniSkidster Bluetooth services.")
                return
            }
            val service = gatt.getService(SERVICE_UUID)
            rxCharacteristic = service?.getCharacteristic(RX_UUID)
            txCharacteristic = service?.getCharacteristic(TX_UUID)
            val tx = txCharacteristic
            val descriptor = tx?.getDescriptor(CCCD_UUID)
            if (rxCharacteristic == null || tx == null || descriptor == null) {
                listener.onStatus("MiniSkidster provisioning characteristics are missing.")
                return
            }
            try {
                if (!gatt.setCharacteristicNotification(tx, true)) {
                    listener.onStatus("Could not enable MiniSkidster notifications.")
                    return
                }
                val started = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    gatt.writeDescriptor(descriptor, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE) == BluetoothStatusCodes.SUCCESS
                } else {
                    descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                    gatt.writeDescriptor(descriptor)
                }
                if (!started) listener.onStatus("Could not subscribe to MiniSkidster notifications.")
            } catch (error: SecurityException) {
                listener.onStatus("Bluetooth connect permission is missing.")
            }
        }

        override fun onDescriptorWrite(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                listener.onConnected(true)
                listener.onStatus("Bluetooth connected.")
            } else {
                listener.onStatus("Could not enable MiniSkidster notifications.")
            }
        }

        override fun onCharacteristicWrite(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            val next = synchronized(writeLock) {
                if (pendingWrites.isNotEmpty()) pendingWrites.removeFirst()
                pendingWrites.isNotEmpty()
            }
            if (status != BluetoothGatt.GATT_SUCCESS) {
                synchronized(writeLock) { pendingWrites.clear() }
                listener.onStatus("MiniSkidster rejected a Bluetooth write.")
            } else if (next) {
                writeNextChunk(gatt)
            }
        }

        override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            characteristic.value?.let(::receiveNotification)
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            receiveNotification(value)
        }
    }

    private fun receiveNotification(value: ByteArray) {
        val frames = mutableListOf<String>()
        synchronized(notificationBuffer) {
            notificationBuffer.append(String(value, StandardCharsets.UTF_8))
            while (true) {
                val start = notificationBuffer.indexOf("@B")
                if (start < 0) {
                    if (notificationBuffer.length > 2) notificationBuffer.delete(0, notificationBuffer.length - 2)
                    break
                }
                if (start > 0) notificationBuffer.delete(0, start)
                val end = notificationBuffer.indexOf("@E", 2)
                if (end < 0) break
                frames += notificationBuffer.substring(2, end)
                notificationBuffer.delete(0, end + 2)
            }
        }
        frames.forEach(::handleFrame)
    }

    private fun handleFrame(frame: String) {
        when {
            frame == "<WIFI_LIST_START>" -> wifiNetworks = mutableListOf()
            frame == "<WIFI_LIST_END>" -> listener.onWifiNetworks(wifiNetworks.toList())
            frame.startsWith("<WIFI:") && frame.endsWith(">") -> {
                val data = frame.substring(6, frame.length - 1)
                val separator = data.lastIndexOf(',')
                if (separator > 0) {
                    val network = WifiNetwork(data.substring(0, separator), data.substring(separator + 1).toIntOrNull() ?: 0)
                    wifiNetworks.removeAll { it.ssid == network.ssid }
                    wifiNetworks.add(network)
                }
            }
            frame.startsWith("<WIFI_CONNECTED:") && frame.endsWith(">") -> {
                listener.onWifiConnected(frame.substringAfter(':').dropLast(1))
            }
            else -> listener.onMessage(frame.removePrefix("<").removeSuffix(">"))
        }
    }

    companion object {
        private const val SCAN_DURATION_MS = 10_000L
        private val SERVICE_UUID = UUID.fromString("7b2e0001-6d3a-4f8c-9b21-5a7d3c8e1000")
        private val RX_UUID = UUID.fromString("7b2e0005-6d3a-4f8c-9b21-5a7d3c8e1000")
        private val TX_UUID = UUID.fromString("7b2e0006-6d3a-4f8c-9b21-5a7d3c8e1000")
        private val CCCD_UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    }
}
