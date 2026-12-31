package com.miniskidster.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

private val AppBackground = Color(0xFF0B0C0E)
private val PanelTop = Color(0xFF28292F)
private val PanelBottom = Color(0xFF15161A)
private val AccentRed = Color(0xFFFF3038)
private val AccentGreen = Color(0xFF2EE66B)
private val TextMuted = Color(0xFF9A9AA2)
private val PanelLine = Color(0xFF414147)

class MainActivity : ComponentActivity() {
    private val discoveredDevices = mutableStateListOf<BleDevice>()
    private val wifiNetworks = mutableStateListOf<WifiNetwork>()
    private var selectedDevice by mutableStateOf<BleDevice?>(null)
    private var selectedSsid by mutableStateOf("")
    private var password by mutableStateOf("")
    private var esp32Ip by mutableStateOf("")
    private var bleStatus by mutableStateOf("Bluetooth disconnected")
    private var wifiStatus by mutableStateOf("Wi-Fi not provisioned")
    private var vehicleMessage by mutableStateOf("Connect to the vehicle Wi-Fi, then enter its IP.")
    private var firmwareVersion by mutableStateOf("Waiting for device")
    private var vehicleConnected by mutableStateOf(false)
    private var speedLimit by mutableFloatStateOf(70f)
    private var bleProvisioner: BleProvisioner? = null
    private lateinit var vehicleHttp: VehicleHttpClient
    private var pendingBleAction: (() -> Unit)? = null

    private val blePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val action = pendingBleAction
        pendingBleAction = null
        if (grants.values.all { it }) action?.invoke()
        else bleStatus = "Bluetooth permission is required to scan and provision the vehicle."
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        vehicleHttp = VehicleHttpClient(
            onStatus = { status ->
                runOnUiThread {
                    vehicleConnected = status.connected
                    vehicleMessage = status.message
                    if (status.ipAddress.isNotBlank()) esp32Ip = status.ipAddress
                    if (status.firmware.isNotBlank()) firmwareVersion = status.firmware
                }
            },
            onMessage = { message -> runOnUiThread { vehicleMessage = message } }
        )
        bleProvisioner = BleProvisioner(this, object : BleProvisioner.Listener {
            override fun onStatus(message: String) {
                runOnUiThread { bleStatus = message }
            }

            override fun onDevices(devices: List<BleDevice>) {
                runOnUiThread {
                    discoveredDevices.clear()
                    discoveredDevices.addAll(devices)
                    if (selectedDevice == null) selectedDevice = devices.firstOrNull()
                }
            }

            override fun onConnected(connected: Boolean) {
                runOnUiThread {
                    bleStatus = if (connected) "Bluetooth connected" else "Bluetooth disconnected"
                }
            }

            override fun onWifiNetworks(networks: List<WifiNetwork>) {
                runOnUiThread {
                    wifiNetworks.clear()
                    wifiNetworks.addAll(networks)
                    if (selectedSsid.isBlank()) selectedSsid = networks.firstOrNull()?.ssid.orEmpty()
                    wifiStatus = if (networks.isEmpty()) "No Wi-Fi networks found" else "${networks.size} networks found"
                }
            }

            override fun onWifiConnected(ipAddress: String) {
                runOnUiThread {
                    esp32Ip = ipAddress
                    wifiStatus = "ESP32 joined Wi-Fi"
                    vehicleMessage = "Connect this phone to the same Wi-Fi network."
                }
                vehicleHttp.connect(ipAddress)
            }

            override fun onMessage(message: String) {
                runOnUiThread {
                    when {
                        message.startsWith("WIFI_CONNECT_REQUESTED") -> wifiStatus = "Connecting ESP32 to Wi-Fi…"
                        message.startsWith("WIFI_CONNECT_BUSY") -> wifiStatus = "Wi-Fi connection already running."
                        message.startsWith("WIFI_DISCONNECTED") -> wifiStatus = "ESP32 Wi-Fi disconnected."
                        message.startsWith("ERROR|") -> wifiStatus = message.removePrefix("ERROR|").replace('_', ' ')
                        else -> wifiStatus = message.replace('_', ' ')
                    }
                }
            }
        })

        setContent {
            MaterialTheme {
                ControllerScreen(
                    devices = discoveredDevices,
                    selectedDevice = selectedDevice,
                    onSelectDevice = { selectedDevice = it },
                    wifiNetworks = wifiNetworks,
                    selectedSsid = selectedSsid,
                    onSelectSsid = { selectedSsid = it },
                    password = password,
                    onPasswordChange = { password = it },
                    esp32Ip = esp32Ip,
                    onIpChange = { esp32Ip = it },
                    bleStatus = bleStatus,
                    wifiStatus = wifiStatus,
                    vehicleMessage = vehicleMessage,
                    firmwareVersion = firmwareVersion,
                    vehicleConnected = vehicleConnected,
                    speedLimit = speedLimit,
                    onSpeedChange = { speedLimit = it },
                    onScanBle = { withBlePermission { bleProvisioner?.startScan() } },
                    onConnectBle = {
                        val device = selectedDevice?.device
                        if (device == null) bleStatus = "Scan and select MiniSkidster first."
                        else withBlePermission { bleProvisioner?.connect(device) }
                    },
                    onScanWifi = { bleProvisioner?.requestWifiScan() },
                    onProvisionWifi = {
                        bleProvisioner?.connectWifi(selectedSsid, password)
                        password = ""
                    },
                    onConnectVehicle = { vehicleHttp.connect(esp32Ip) },
                    onPing = { vehicleHttp.ping() },
                    onRefreshStatus = { vehicleHttp.refreshStatus() },
                    onDrive = { x, y -> sendDrive(x, y) },
                    onDriveStop = { vehicleHttp.stopDrive() },
                    onArm = { direction -> vehicleHttp.setArm(direction) },
                    onBucket = { direction -> vehicleHttp.setBucket(direction) },
                    onEmergencyStop = { vehicleHttp.stopAll() }
                )
            }
        }
    }

    private fun withBlePermission(action: () -> Unit) {
        val required = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        if (required.all { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }) {
            action()
        } else {
            pendingBleAction = action
            blePermissionLauncher.launch(required)
        }
    }

    private fun sendDrive(x: Float, y: Float) {
        val forward = -y
        val turn = x
        var left = forward + turn
        var right = forward - turn
        val peak = max(1f, max(abs(left), abs(right)))
        left /= peak
        right /= peak
        if (max(abs(left), abs(right)) < 0.06f) {
            vehicleHttp.stopDrive()
            return
        }
        vehicleHttp.setDrive(
            (left * speedLimit).toInt().coerceIn(-100, 100),
            (right * speedLimit).toInt().coerceIn(-100, 100)
        )
    }

    override fun onPause() {
        if (::vehicleHttp.isInitialized) vehicleHttp.stopAll()
        super.onPause()
    }

    override fun onDestroy() {
        bleProvisioner?.disconnect()
        vehicleHttp.close()
        super.onDestroy()
    }
}

@Composable
private fun ControllerScreen(
    devices: List<BleDevice>,
    selectedDevice: BleDevice?,
    onSelectDevice: (BleDevice) -> Unit,
    wifiNetworks: List<WifiNetwork>,
    selectedSsid: String,
    onSelectSsid: (String) -> Unit,
    password: String,
    onPasswordChange: (String) -> Unit,
    esp32Ip: String,
    onIpChange: (String) -> Unit,
    bleStatus: String,
    wifiStatus: String,
    vehicleMessage: String,
    firmwareVersion: String,
    vehicleConnected: Boolean,
    speedLimit: Float,
    onSpeedChange: (Float) -> Unit,
    onScanBle: () -> Unit,
    onConnectBle: () -> Unit,
    onScanWifi: () -> Unit,
    onProvisionWifi: () -> Unit,
    onConnectVehicle: () -> Unit,
    onPing: () -> Unit,
    onRefreshStatus: () -> Unit,
    onDrive: (Float, Float) -> Unit,
    onDriveStop: () -> Unit,
    onArm: (String?) -> Unit,
    onBucket: (String?) -> Unit,
    onEmergencyStop: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().background(AppBackground).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Row(Modifier.fillMaxWidth().height(116.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Panel("BLUETOOTH PROVISIONING", Modifier.weight(1.05f)) {
                StatusText(bleStatus, vehicleConnected)
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    ActionButton("SCAN", Modifier.weight(0.62f), onClick = onScanBle)
                    MenuSelect(
                        selectedDevice?.name ?: "Select MiniSkidster",
                        devices.map { it.name to it },
                        Modifier.weight(1.5f),
                        onSelect = onSelectDevice
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    ActionButton("CONNECT", Modifier.weight(0.8f), onClick = onConnectBle)
                    LabelText(bleStatus, Modifier.weight(1.35f))
                }
            }
            Panel("WI-FI SETUP", Modifier.weight(1.1f)) {
                StatusText(wifiStatus, wifiStatus.contains("joined", ignoreCase = true))
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    ActionButton("SCAN", Modifier.weight(0.62f), onClick = onScanWifi)
                    MenuSelect(
                        selectedSsid.ifBlank { "Select network" },
                        wifiNetworks.map { "${it.ssid} (${it.rssi} dBm)" to it.ssid },
                        Modifier.weight(1.5f),
                        onSelect = onSelectSsid
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextInput(password, onPasswordChange, "Wi-Fi password", Modifier.weight(1f), secret = true)
                    ActionButton("JOIN", Modifier.width(58.dp), onClick = onProvisionWifi)
                }
            }
            Panel("VEHICLE LINK", Modifier.weight(1f)) {
                StatusText(if (vehicleConnected) "HTTP CONTROL READY" else vehicleMessage, vehicleConnected)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    TextInput(esp32Ip, onIpChange, "ESP32 IP address", Modifier.weight(1f))
                    ActionButton("CONNECT", Modifier.width(70.dp), onClick = onConnectVehicle)
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    LabelText("FIRMWARE  $firmwareVersion", Modifier.weight(1f))
                    ActionButton("PING", Modifier.width(48.dp), onClick = onPing)
                    Spacer(Modifier.width(4.dp))
                    ActionButton("STATUS", Modifier.width(58.dp), onClick = onRefreshStatus)
                }
            }
        }

        Row(
            Modifier.fillMaxWidth().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            DrivePanel(
                Modifier.weight(1.12f),
                speedLimit,
                onSpeedChange,
                onDrive,
                onDriveStop
            )
            Panel("MINI-SKIDSTER", Modifier.weight(0.72f), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.weight(0.25f))
                Box(
                    Modifier.size(44.dp).clip(CircleShape).background(Color(0xFF351719)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("⏻", color = AccentRed, fontSize = 26.sp)
                }
                Text("0", color = Color.White, fontSize = 45.sp, fontWeight = FontWeight.Light)
                Text("SPEED", color = TextMuted, fontSize = 9.sp, letterSpacing = 2.sp)
                Text(
                    if (vehicleConnected) "●  CONNECTED" else "●  DISCONNECTED",
                    color = if (vehicleConnected) AccentGreen else TextMuted,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.weight(0.25f))
                ActionButton("EMERGENCY STOP", Modifier.fillMaxWidth().height(42.dp), danger = true, onClick = onEmergencyStop)
                Text("Wi-Fi command link", color = TextMuted, fontSize = 8.sp)
                Spacer(Modifier.weight(0.15f))
            }
            Panel("ATTACHMENT CONTROLS", Modifier.weight(1.12f)) {
                Text("Hold a button to move; release to stop.", color = TextMuted, fontSize = 9.sp)
                Row(
                    Modifier.fillMaxSize().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HoldControlGroup("ARM", Modifier.weight(1f), onArm)
                    HoldControlGroup("BUCKET", Modifier.weight(1f), onBucket)
                }
                Text(
                    vehicleMessage,
                    color = TextMuted,
                    fontSize = 8.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Text(
            "MINI-SKIDSTER  •  BLE PROVISIONING  •  HTTP CONTROL",
            color = TextMuted,
            fontSize = 7.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )
    }
}

@Composable
private fun DrivePanel(
    modifier: Modifier,
    speedLimit: Float,
    onSpeedChange: (Float) -> Unit,
    onDrive: (Float, Float) -> Unit,
    onStop: () -> Unit
) {
    var axisX by remember { mutableFloatStateOf(0f) }
    var axisY by remember { mutableFloatStateOf(0f) }
    Panel("DRIVE", modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("SPRING-RETURN JOYSTICK", color = TextMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            DriveJoystick(
                Modifier.fillMaxHeight().aspectRatio(1f),
                onMove = { x, y ->
                    axisX = x
                    axisY = y
                    onDrive(x, y)
                },
                onRelease = {
                    axisX = 0f
                    axisY = 0f
                    onStop()
                }
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("SPEED LIMIT", color = TextMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
            Text("${speedLimit.toInt()}%", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = speedLimit,
            onValueChange = {
                onSpeedChange(it)
                if (axisX != 0f || axisY != 0f) onDrive(axisX, axisY)
            },
            valueRange = 10f..100f
        )
    }
}

@Composable
private fun DriveJoystick(
    modifier: Modifier,
    onMove: (Float, Float) -> Unit,
    onRelease: () -> Unit
) {
    var x by remember { mutableFloatStateOf(0f) }
    var y by remember { mutableFloatStateOf(0f) }
    Canvas(
        modifier.clip(CircleShape).pointerInput(Unit) {
            fun update(position: Offset) {
                val radius = min(size.width, size.height) * 0.34f
                var dx = (position.x - size.width / 2f) / radius
                var dy = (position.y - size.height / 2f) / radius
                val distance = hypot(dx, dy)
                if (distance > 1f) {
                    dx /= distance
                    dy /= distance
                }
                x = dx
                y = dy
                onMove(dx, dy)
            }
            detectDragGestures(
                onDragStart = ::update,
                onDragEnd = { x = 0f; y = 0f; onRelease() },
                onDragCancel = { x = 0f; y = 0f; onRelease() }
            ) { change, _ ->
                change.consume()
                update(change.position)
            }
        }
    ) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = min(size.width, size.height) * 0.46f
        val knobRadius = radius * 0.28f
        drawCircle(Color(0xFF101114), radius, center)
        drawCircle(AccentRed, radius, center, style = Stroke(width = 3.dp.toPx()))
        drawCircle(Color(0xFF45454B), radius * 0.70f, center, style = Stroke(width = 1.dp.toPx()))
        drawLine(Color(0xFF45454B), Offset(center.x - radius * 0.75f, center.y), Offset(center.x + radius * 0.75f, center.y), 1.dp.toPx())
        drawLine(Color(0xFF45454B), Offset(center.x, center.y - radius * 0.75f), Offset(center.x, center.y + radius * 0.75f), 1.dp.toPx())
        val knob = Offset(center.x + x * radius * 0.65f, center.y + y * radius * 0.65f)
        drawCircle(Brush.radialGradient(listOf(Color(0xFF66666D), Color(0xFF202126)), knob, knobRadius), knobRadius, knob)
        drawCircle(AccentRed, knobRadius, knob, style = Stroke(width = 2.dp.toPx()))
        drawCircle(Color.White.copy(alpha = 0.8f), knobRadius * 0.12f, knob)
    }
}

@Composable
private fun HoldControlGroup(label: String, modifier: Modifier, onDirection: (String?) -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xFF17181D)).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(label, color = TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        HoldButton("UP", Modifier.fillMaxWidth().weight(1f), onPress = { onDirection("UP") }, onRelease = { onDirection(null) })
        HoldButton("DOWN", Modifier.fillMaxWidth().weight(1f), onPress = { onDirection("DOWN") }, onRelease = { onDirection(null) })
    }
}

@Composable
private fun HoldButton(
    label: String,
    modifier: Modifier,
    onPress: () -> Unit,
    onRelease: () -> Unit
) {
    Box(
        modifier.clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF202126))
            .pointerInput(label) {
                detectTapGestures(onPress = {
                    onPress()
                    try {
                        tryAwaitRelease()
                    } finally {
                        onRelease()
                    }
                })
            },
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Panel(
    title: String,
    modifier: Modifier = Modifier,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier.clip(RoundedCornerShape(12.dp))
            .background(Brush.verticalGradient(listOf(PanelTop, PanelBottom)))
            .padding(horizontal = 9.dp, vertical = 7.dp),
        horizontalAlignment = horizontalAlignment,
        verticalArrangement = Arrangement.spacedBy(5.dp),
        content = {
            Text(title, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 0.8.sp)
            Box(Modifier.fillMaxWidth().height(1.dp).background(PanelLine))
            content()
        }
    )
}

@Composable
private fun StatusText(message: String, ready: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(if (ready) AccentGreen else Color(0xFF77777F)))
        Text(
            message,
            color = if (ready) AccentGreen else TextMuted,
            fontSize = 8.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ActionButton(
    label: String,
    modifier: Modifier = Modifier,
    danger: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        modifier.height(28.dp).clip(RoundedCornerShape(7.dp))
            .background(if (danger) Color(0xFF42191B) else Color(0xFF111216))
            .pointerInput(label) { detectTapGestures(onTap = { onClick() }) },
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (danger) AccentRed else Color.White, fontSize = 8.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun <T> MenuSelect(
    value: String,
    options: List<Pair<String, T>>,
    modifier: Modifier = Modifier,
    onSelect: (T) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        Row(
            Modifier.fillMaxWidth().height(28.dp).clip(RoundedCornerShape(7.dp))
                .background(Color(0xFF111216))
                .pointerInput(value) { detectTapGestures(onTap = { expanded = true }) }
                .padding(horizontal = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(value, color = Color.White, fontSize = 8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("⌄", color = AccentRed, fontSize = 12.sp)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (label, option) ->
                DropdownMenuItem(
                    text = { Text(label, fontSize = 12.sp) },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun TextInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    secret: Boolean = false
) {
    Row(
        modifier.height(28.dp).clip(RoundedCornerShape(7.dp))
            .background(Color(0xFF111216)).padding(horizontal = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.fillMaxWidth()) {
            if (value.isEmpty()) Text(placeholder, color = TextMuted, fontSize = 8.sp, maxLines = 1)
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                visualTransformation = if (secret) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
                keyboardOptions = KeyboardOptions(keyboardType = if (secret) KeyboardType.Password else KeyboardType.Uri),
                textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 9.sp),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun LabelText(value: String, modifier: Modifier = Modifier) {
    Text(
        value,
        modifier = modifier,
        color = TextMuted,
        fontSize = 8.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}
