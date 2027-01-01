package com.miniskidster.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.miniskidster.app.connection.BleDeviceScanner
import com.miniskidster.app.connection.BleDiscoveredDevice
import com.miniskidster.app.connection.BleConnectionStatus
import com.miniskidster.app.connection.BleGattConnection
import com.miniskidster.app.connection.HttpVehicleController
import com.miniskidster.app.connection.WifiNetwork
import com.miniskidster.app.ui.theme.MiniSkidsterTheme

private val Background = Color(0xFF0C0D10)
private val Panel = Color(0xFF1B1D22)
private val PanelBorder = Color(0xFF3A3E47)
private val Red = Color(0xFFFF1E1E)
private val RedDim = Color(0xFF7A0C0C)
private val Green = Color(0xFF18E048)
private val TextMain = Color(0xFFF2F4F8)
private val TextMuted = Color(0xFF9AA1AE)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MiniSkidsterTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = Background) {
                    val scanner = remember { BleDeviceScanner(applicationContext) }
                    ControllerLayout(scanner)
                }
            }
        }
    }
}

@Composable
private fun ControllerLayout(scanner: BleDeviceScanner) {
    val scanState by scanner.state.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current
    val bleConnection = remember { BleGattConnection(context.applicationContext) }
    val bleConnectionState by bleConnection.state.collectAsState()
    val vehicleController = remember { HttpVehicleController() }
    val vehicleControllerState by vehicleController.state.collectAsState()
    LaunchedEffect(bleConnectionState.wifiConnected, bleConnectionState.wifiIpAddress) {
        val ip = bleConnectionState.wifiIpAddress
        if (bleConnectionState.wifiConnected && !ip.isNullOrBlank()) {
            vehicleController.start(ip)
        } else {
            vehicleController.stop()
        }
    }
    DisposableEffect(bleConnection, vehicleController) {
        onDispose {
            vehicleController.close()
            bleConnection.close()
        }
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.all { it }) scanner.startScan() else scanner.reportPermissionDenied()
    }
    fun requestScan() {
        val required = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT) else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        val missing = required.filter { context.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isEmpty()) scanner.startScan() else permissionLauncher.launch(missing.toTypedArray())
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = androidx.compose.ui.graphics.Brush.radialGradient(
                    colors = listOf(Color(0xFF1D2026), Background)
                )
            )
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        TopBar(
            scanState = scanState,
            connectionState = bleConnectionState,
            onScan = { requestScan() },
            onStop = { scanner.stopScan() },
            onSelect = { scanner.selectDevice(it) },
            onConnect = {
                scanState.selectedDevice?.let { selected ->
                    scanner.stopScan()
                    bleConnection.connect(selected)
                }
            },
            onDisconnect = { bleConnection.disconnect() },
            wifiNetworks = bleConnectionState.wifiNetworks,
            selectedWifiNetwork = bleConnectionState.selectedWifiNetwork,
            wifiScanning = bleConnectionState.wifiScanning,
            wifiConnecting = bleConnectionState.wifiConnecting,
            wifiConnected = bleConnectionState.wifiConnected,
            wifiIpAddress = bleConnectionState.wifiIpAddress,
            wifiError = bleConnectionState.wifiError,
            onWifiScan = { bleConnection.requestWifiScan() },
            onWifiSelect = { bleConnection.selectWifiNetwork(it) },
            onWifiConnect = { ssid, password -> bleConnection.connectWifi(ssid, password) }
        )
        MainChassis(
            modifier = Modifier.weight(1f),
            driveEnabled = bleConnectionState.wifiConnected && !bleConnectionState.wifiIpAddress.isNullOrBlank() && vehicleControllerState.connected,
            onDrive = { left, right -> vehicleController.drive(left, right) },
            onDriveStop = { vehicleController.stopDrive() },
            servoEnabled = bleConnectionState.wifiConnected && !bleConnectionState.wifiIpAddress.isNullOrBlank() && vehicleControllerState.connected,
            onArmMove = { up -> vehicleController.moveArm(up) },
            onArmStop = { vehicleController.stopArm() },
            onBucketMove = { up -> vehicleController.moveBucket(up) },
            onBucketStop = { vehicleController.stopBucket() }
        )
    }
}

@Composable
private fun TopBar(
    scanState: BleDeviceScanner.State,
    connectionState: BleGattConnection.State,
    onScan: () -> Unit,
    onStop: () -> Unit,
    onSelect: (BleDiscoveredDevice) -> Unit,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    wifiNetworks: List<WifiNetwork>,
    selectedWifiNetwork: WifiNetwork?,
    wifiScanning: Boolean,
    wifiConnecting: Boolean,
    wifiConnected: Boolean,
    wifiIpAddress: String?,
    wifiError: String?,
    onWifiScan: () -> Unit,
    onWifiSelect: (WifiNetwork) -> Unit,
    onWifiConnect: (String, String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(76.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ConnectionCard(
            title = "BLE",
            status = when (connectionState.status) {
                BleConnectionStatus.CONNECTED -> "Connected"
                BleConnectionStatus.CONNECTING -> "Connecting"
                BleConnectionStatus.DISCOVERING_SERVICES -> "Checking vehicle"
                else -> scanState.statusText
            },
            connected = connectionState.status == BleConnectionStatus.CONNECTED,
            bleStatus = connectionState.status,
            connectionError = connectionState.error,
            devices = scanState.devices,
            selectedDevice = scanState.selectedDevice,
            scanning = scanState.isScanning,
            error = scanState.error,
            onScan = onScan,
            onStop = onStop,
            onSelect = onSelect,
            onConnect = onConnect,
            onDisconnect = onDisconnect,
            modifier = Modifier.weight(1.25f)
        )
        GeneralInfoCard(modifier = Modifier.weight(1f))
        ConnectionCard(
            title = "Wi-Fi",
            status = when {
                wifiConnected -> "Connected"
                wifiConnecting -> "Connecting"
                wifiScanning -> "Scanning"
                wifiError != null -> "Connection error"
                wifiNetworks.isNotEmpty() -> "${wifiNetworks.size} networks found"
                else -> "Not connected"
            },
            connected = wifiConnected,
            wifiNetworks = wifiNetworks,
            selectedWifiNetwork = selectedWifiNetwork,
            wifiScanning = wifiScanning,
            wifiConnecting = wifiConnecting,
            wifiConnected = wifiConnected,
            wifiIpAddress = wifiIpAddress,
            wifiError = wifiError,
            wifiEnabled = connectionState.status == BleConnectionStatus.CONNECTED,
            onWifiScan = onWifiScan,
            onWifiSelect = onWifiSelect,
            onWifiConnect = onWifiConnect,
            modifier = Modifier.weight(1.45f)
        )
        RoundControl(
            label = "⚙",
            size = 66.dp,
            enabled = false,
            modifier = Modifier.align(Alignment.CenterVertically)
        )
    }
}

@Composable
private fun ConnectionCard(
    title: String,
    status: String,
    connected: Boolean,
    devices: List<BleDiscoveredDevice> = emptyList(),
    selectedDevice: BleDiscoveredDevice? = null,
    scanning: Boolean = false,
    error: String? = null,
    onScan: () -> Unit = {},
    onStop: () -> Unit = {},
    onSelect: (BleDiscoveredDevice) -> Unit = {},
    bleStatus: BleConnectionStatus = BleConnectionStatus.DISCONNECTED,
    connectionError: String? = null,
    onConnect: () -> Unit = {},
    onDisconnect: () -> Unit = {},
    wifiNetworks: List<WifiNetwork> = emptyList(),
    selectedWifiNetwork: WifiNetwork? = null,
    wifiScanning: Boolean = false,
    wifiConnecting: Boolean = false,
    wifiConnected: Boolean = false,
    wifiIpAddress: String? = null,
    wifiError: String? = null,
    wifiEnabled: Boolean = false,
    onWifiScan: () -> Unit = {},
    onWifiSelect: (WifiNetwork) -> Unit = {},
    onWifiConnect: (String, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    var scanTapFeedback by remember { mutableStateOf("") }
    var showWifiPasswordDialog by remember { mutableStateOf(false) }
    var wifiPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    Row(
        modifier = modifier
            .fillMaxHeight()
            .background(Panel, RoundedCornerShape(10.dp))
            .border(1.5.dp, PanelBorder, RoundedCornerShape(10.dp))
            .padding(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.width(92.dp)) {
            Text(title, color = TextMain, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(modifier = Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .background(if (connected) Green else Color(0xFFFF3B3B), CircleShape)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(status, color = if (connected) Green else Color(0xFFFF4D4D), fontSize = 11.sp)
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box {
                val selectorText = if (title == "BLE") {
                    selectedDevice?.let { it.name + " (" + it.rssi + " dBm)" } ?: "Select Device"
                } else {
                    selectedWifiNetwork?.let { it.ssid + " (" + it.rssiDbm + " dBm)" } ?: "Select Wi-Fi"
                }
                val canOpenList = if (title == "BLE") devices.isNotEmpty() else wifiNetworks.isNotEmpty()
                FakeSelect(selectorText, Modifier.clickable(enabled = canOpenList) { expanded = true })
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    if (title == "BLE") {
                        devices.forEach { device ->
                            DropdownMenuItem(
                                text = { Text(device.name + " • " + device.rssi + " dBm") },
                                onClick = { onSelect(device); expanded = false }
                            )
                        }
                    } else {
                        wifiNetworks.forEach { network ->
                            DropdownMenuItem(
                                text = { Text(network.ssid + " • " + network.rssiDbm + " dBm") },
                                onClick = { onWifiSelect(network); expanded = false }
                            )
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                if (title == "BLE") {
                    Button(
                        onClick = {
                            scanTapFeedback = "Button works — starting scan"
                            if (scanning) onStop() else onScan()
                        },
                        modifier = Modifier.height(32.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF24272E),
                            contentColor = TextMain
                        )
                    ) {
                        Text(if (scanning) "Stop" else "Scan", fontSize = 11.sp)
                    }
                }
                if (title == "BLE") {
                    if (connected) {
                        Button(
                            onClick = onDisconnect,
                            modifier = Modifier.height(32.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF542020),
                                contentColor = TextMain
                            )
                        ) { Text("Disconnect", fontSize = 11.sp) }
                    } else {
                        Button(
                            onClick = onConnect,
                            enabled = selectedDevice?.name == BleDeviceScanner.DEVICE_NAME &&
                                bleStatus == BleConnectionStatus.DISCONNECTED,
                            modifier = Modifier.height(32.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF1B2D20),
                                contentColor = Color(0xFFB7FFD0),
                                disabledContainerColor = Color(0xFF24272E),
                                disabledContentColor = TextMuted
                            )
                        ) {
                            Text(
                                if (bleStatus == BleConnectionStatus.DISCONNECTED) "Connect" else "Connecting",
                                fontSize = 11.sp
                            )
                        }
                    }
                } else {
                    Button(
                        onClick = onWifiScan,
                        enabled = wifiEnabled && !wifiScanning,
                        modifier = Modifier.height(32.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF24272E),
                            contentColor = TextMain,
                            disabledContainerColor = Color(0xFF24272E),
                            disabledContentColor = TextMuted
                        )
                    ) {
                        Text(if (wifiScanning) "Scanning" else "Scan", fontSize = 11.sp)
                    }
                    Button(
                        onClick = {
                            wifiPassword = ""
                            passwordVisible = false
                            showWifiPasswordDialog = true
                        },
                        enabled = selectedWifiNetwork != null && wifiEnabled && !wifiConnecting && !wifiConnected,
                        modifier = Modifier.height(32.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF1B2D20),
                            contentColor = Color(0xFFB7FFD0),
                            disabledContainerColor = Color(0xFF24272E),
                            disabledContentColor = TextMuted
                        )
                    ) { Text("Connect", fontSize = 11.sp) }
                    if (wifiConnected && !wifiIpAddress.isNullOrBlank()) {
                        Text(
                            "IP: $wifiIpAddress",
                            color = Green,
                            fontSize = 10.sp,
                            maxLines = 1
                        )
                    }
                }
            }
            val visibleError = if (title == "BLE") connectionError ?: error else wifiError
            if ((title == "BLE" && (scanTapFeedback.isNotEmpty() || visibleError != null)) ||
                (title == "Wi-Fi" && wifiError != null)
            ) {
                Text(
                    visibleError ?: scanTapFeedback,
                    color = if (visibleError == null) Green else Color(0xFFFF7777),
                    fontSize = 8.sp,
                    maxLines = 1
                )
            }
        }
    }

    if (title == "Wi-Fi" && showWifiPasswordDialog && selectedWifiNetwork != null) {
        AlertDialog(
            onDismissRequest = { showWifiPasswordDialog = false; wifiPassword = ""; passwordVisible = false },
            title = { Text("Connect to ${selectedWifiNetwork.ssid}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Enter the Wi-Fi password.", color = TextMuted)
                    OutlinedTextField(
                        value = wifiPassword,
                        onValueChange = { if (it.length <= 63) wifiPassword = it },
                        singleLine = true,
                        label = { Text("Password") },
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            TextButton(onClick = { passwordVisible = !passwordVisible }) {
                                Text(if (passwordVisible) "Hide" else "Show")
                            }
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onWifiConnect(selectedWifiNetwork.ssid, wifiPassword)
                        wifiPassword = ""
                        passwordVisible = false
                        showWifiPasswordDialog = false
                    }
                ) { Text("Connect") }
            },
            dismissButton = {
                TextButton(onClick = { showWifiPasswordDialog = false; wifiPassword = ""; passwordVisible = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun GeneralInfoCard(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxHeight()
            .background(Panel, RoundedCornerShape(10.dp))
            .border(1.5.dp, PanelBorder, RoundedCornerShape(10.dp))
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .background(Color.White, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text("i", color = Color.Black, fontWeight = FontWeight.Black)
        }
        Column {
            Text("General Information", color = TextMain, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text("Vehicle: Disconnected", color = TextMuted, fontSize = 11.sp)
            Text("Comm: Waiting", color = TextMuted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun FakeSelect(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp)
            .background(Color(0xFF101216), RoundedCornerShape(6.dp))
            .border(1.dp, Color(0xFF444954), RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(text, color = TextMuted, fontSize = 11.sp)
    }
}

@Composable
private fun FakeButton(text: String, enabled: Boolean, primary: Boolean = false, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .height(28.dp)
            .background(
                if (primary) Color(0xFF1B2D20) else Color(0xFF24272E),
                RoundedCornerShape(6.dp)
            )
            .border(
                1.dp,
                if (primary) Color(0xFF2F7D44) else Color(0xFF4C5260),
                RoundedCornerShape(6.dp)
            )
            .alpha(if (enabled) 1f else .55f)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = if (primary) Color(0xFFB7FFD0) else TextMain, fontSize = 11.sp)
    }
}

@Composable
private fun MainChassis(
    modifier: Modifier = Modifier,
    driveEnabled: Boolean = false,
    onDrive: (Int, Int) -> Unit = { _, _ -> },
    onDriveStop: () -> Unit = {},
    servoEnabled: Boolean = false,
    onArmMove: (Boolean) -> Unit = {},
    onArmStop: () -> Unit = {},
    onBucketMove: (Boolean) -> Unit = {},
    onBucketStop: () -> Unit = {}
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF101216), RoundedCornerShape(18.dp))
            .border(2.dp, Red, RoundedCornerShape(18.dp))
            .padding(10.dp)
    ) {
        CircuitLines(modifier = Modifier.fillMaxSize())
        Row(modifier = Modifier.fillMaxSize()) {
            LeftZone(modifier = Modifier.weight(1f), driveEnabled = driveEnabled, onDrive = onDrive, onDriveStop = onDriveStop)
            CenterZone(modifier = Modifier.weight(.9f))
            RightZone(
                modifier = Modifier.weight(1f),
                servoEnabled = servoEnabled,
                onArmMove = onArmMove,
                onArmStop = onArmStop,
                onBucketMove = onBucketMove,
                onBucketStop = onBucketStop
            )
        }
    }
}

@Composable
private fun CircuitLines(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val red = Red.copy(alpha = .8f)
        val stroke = Stroke(2.5.dp.toPx())
        val w = size.width
        val h = size.height
        val paths = listOf(
            Path().apply {
                moveTo(0f, h * .3f); lineTo(w * .065f, h * .42f)
                lineTo(w * .065f, h * .76f); lineTo(0f, h * .88f)
            },
            Path().apply {
                moveTo(w * .275f, 0f); lineTo(w * .34f, h * .27f)
                lineTo(w * .34f, h * .7f); lineTo(w * .275f, h * .88f)
                lineTo(0f, h * .88f)
            },
            Path().apply {
                moveTo(w, h * .3f); lineTo(w * .935f, h * .42f)
                lineTo(w * .935f, h * .76f); lineTo(w, h * .88f)
            },
            Path().apply {
                moveTo(w * .725f, 0f); lineTo(w * .66f, h * .27f)
                lineTo(w * .66f, h * .7f); lineTo(w * .725f, h * .88f)
                lineTo(w, h * .88f)
            }
        )
        paths.forEach { drawPath(it, red, style = stroke) }
        drawLine(red, Offset(w * .355f, h), Offset(w * .415f, h * .77f), stroke.width)
        drawLine(red, Offset(w * .415f, h * .77f), Offset(w * .585f, h * .77f), stroke.width)
        drawLine(red, Offset(w * .585f, h * .77f), Offset(w * .645f, h), stroke.width)
    }
}

@Composable
private fun LeftZone(
    modifier: Modifier = Modifier,
    driveEnabled: Boolean = false,
    onDrive: (Int, Int) -> Unit = { _, _ -> },
    onDriveStop: () -> Unit = {}
) {
    Column(
        modifier = modifier.fillMaxHeight(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            RoundControl("HORN", 58.dp, enabled = false)
            RoundControl("FLOAT", 56.dp, enabled = false)
        }
        Joystick(enabled = driveEnabled, onDrive = onDrive, onStop = onDriveStop)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RoundControl("AUX", 52.dp, enabled = false)
            FakeSlider("MAX", enabled = false)
        }
    }
}

@Composable
private fun Joystick(
    enabled: Boolean,
    onDrive: (Int, Int) -> Unit,
    onStop: () -> Unit
) {
    var stickOffset by remember { mutableStateOf(Offset.Zero) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val knobRadiusPx = with(density) { 38.dp.toPx() }
    var lastRequestedDrive by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    fun updateDrive(offset: Offset, maxTravel: Float) {
        val x = (offset.x / maxTravel).coerceIn(-1f, 1f)
        val y = (-offset.y / maxTravel).coerceIn(-1f, 1f)
        val magnitude = kotlin.math.sqrt(x * x + y * y)
        if (magnitude < 0.06f) {
            if (lastRequestedDrive != Pair(0, 0)) onStop()
            lastRequestedDrive = Pair(0, 0)
            return
        }
        val forward = y * 80f
        val steering = x * 80f
        val left = (forward + steering).coerceIn(-80f, 80f)
        val right = (forward - steering).coerceIn(-80f, 80f)
        val peak = maxOf(kotlin.math.abs(left), kotlin.math.abs(right), 80f)
        val requested = Pair(
            (left / peak * 80f).toInt(),
            (right / peak * 80f).toInt()
        )
        val previous = lastRequestedDrive
        if (previous == null || kotlin.math.abs(requested.first - previous.first) >= 3 ||
            kotlin.math.abs(requested.second - previous.second) >= 3) {
            onDrive(requested.first, requested.second)
            lastRequestedDrive = requested
        }
    }

    Box(
        modifier = Modifier
            .size(196.dp)
            .background(Color(0xFF181A20), CircleShape)
            .border(2.5.dp, Color(0xFF484D59), CircleShape)
            .pointerInput(enabled) {
                if (enabled) {
                    detectDragGestures(
                        onDragStart = { position ->
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val maxTravel = minOf(size.width, size.height) / 2f - knobRadiusPx
                            val dx = position.x - center.x
                            val dy = position.y - center.y
                            val distance = kotlin.math.sqrt(dx * dx + dy * dy)
                            val scale = if (distance > maxTravel) maxTravel / distance else 1f
                            stickOffset = Offset(dx * scale, dy * scale)
                            updateDrive(stickOffset, maxTravel)
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val maxTravel = minOf(size.width, size.height) / 2f - knobRadiusPx
                            val candidate = stickOffset + dragAmount
                            val distance = kotlin.math.sqrt(candidate.x * candidate.x + candidate.y * candidate.y)
                            val scale = if (distance > maxTravel) maxTravel / distance else 1f
                            stickOffset = Offset(candidate.x * scale, candidate.y * scale)
                            updateDrive(stickOffset, maxTravel)
                        },
                        onDragEnd = {
                            stickOffset = Offset.Zero
                            lastRequestedDrive = Pair(0, 0)
                            onStop()
                        },
                        onDragCancel = {
                            stickOffset = Offset.Zero
                            lastRequestedDrive = Pair(0, 0)
                            onStop()
                        }
                    )
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(138.dp)
                .border(1.5.dp, Red.copy(alpha = .45f), CircleShape)
        )
        Text("FW", color = Red.copy(alpha = .75f), fontSize = 10.sp, modifier = Modifier.align(Alignment.TopCenter))
        Text("BW", color = Red.copy(alpha = .75f), fontSize = 10.sp, modifier = Modifier.align(Alignment.BottomCenter))
        Text("LH", color = Red.copy(alpha = .75f), fontSize = 10.sp, modifier = Modifier.align(Alignment.CenterStart))
        Text("RH", color = Red.copy(alpha = .75f), fontSize = 10.sp, modifier = Modifier.align(Alignment.CenterEnd))
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = Color(0xFF20232A),
                radius = knobRadiusPx,
                center = center + stickOffset
            )
            drawCircle(
                color = if (enabled) Red else RedDim,
                radius = knobRadiusPx,
                center = center + stickOffset,
                style = Stroke(width = 2.5.dp.toPx())
            )
            drawCircle(
                color = Red.copy(alpha = if (enabled) .65f else .25f),
                radius = 17.dp.toPx(),
                center = center + stickOffset,
                style = Stroke(width = 1.5.dp.toPx())
            )
        }
        if (!enabled) {
            Text(
                "CONNECT WI-FI",
                color = TextMuted,
                fontSize = 9.sp,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp)
            )
        }
    }
}

@Composable
private fun CenterZone(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxHeight(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            RoundControl("MENU", 54.dp, enabled = false)
            RoundControl("POWER", 72.dp, enabled = false)
            RoundControl("GAUGE", 54.dp, enabled = false)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("0", color = Red, fontSize = 70.sp, fontWeight = FontWeight.Black)
            Text("SPEED", color = TextMuted, fontSize = 11.sp)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            FakeButton("OPERATE", enabled = false)
            Spacer(modifier = Modifier.height(8.dp))
            Text("MINI-SKIDSTER", color = TextMain, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun RightZone(
    modifier: Modifier = Modifier,
    servoEnabled: Boolean = false,
    onArmMove: (Boolean) -> Unit = {},
    onArmStop: () -> Unit = {},
    onBucketMove: (Boolean) -> Unit = {},
    onBucketStop: () -> Unit = {}
) {
    Column(
        modifier = modifier.fillMaxHeight(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            PressHoldRocker("▲", "▼", servoEnabled, onArmMove, onArmStop)
            DisabledRocker("«", "»")
            PressHoldRocker("▲", "▼", servoEnabled, onBucketMove, onBucketStop)
            Box(
                modifier = Modifier
                    .size(62.dp)
                    .background(Color(0xFF2A1717), RoundedCornerShape(10.dp))
                    .border(1.dp, RedDim, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text("STOP", color = RedDim, fontWeight = FontWeight.Bold, fontSize = 10.sp)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            DPad()
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                RoundControl("HIGH", 42.dp, enabled = false)
                Spacer(modifier = Modifier.height(4.dp))
                RoundControl("LOW", 42.dp, enabled = false)
                Spacer(modifier = Modifier.height(4.dp))
                RoundControl("CREEP", 52.dp, enabled = false)
            }
        }
        FakeSlider("RPM", enabled = false)
    }
}

@Composable
private fun PressHoldRocker(
    upLabel: String,
    downLabel: String,
    enabled: Boolean,
    onMove: (Boolean) -> Unit,
    onStop: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(42.dp)
            .height(76.dp)
            .background(Color(0xFF17191D), RoundedCornerShape(22.dp))
            .border(1.dp, if (enabled) Red else Color(0xFF444954), RoundedCornerShape(22.dp))
            .alpha(if (enabled) 1f else .45f),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .pointerInput(enabled) {
                    if (enabled) detectTapGestures(onPress = {
                        onMove(true)
                        tryAwaitRelease()
                        onStop()
                    })
                },
            contentAlignment = Alignment.Center
        ) { Text(upLabel, color = TextMain) }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .pointerInput(enabled) {
                    if (enabled) detectTapGestures(onPress = {
                        onMove(false)
                        tryAwaitRelease()
                        onStop()
                    })
                },
            contentAlignment = Alignment.Center
        ) { Text(downLabel, color = TextMain) }
    }
}

@Composable
private fun DisabledRocker(first: String, second: String) {
    Column(
        modifier = Modifier
            .width(42.dp)
            .height(76.dp)
            .background(Color(0xFF17191D), RoundedCornerShape(22.dp))
            .border(1.dp, Color(0xFF444954), RoundedCornerShape(22.dp))
            .alpha(.45f),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly
    ) {
        Text(first, color = TextMain)
        Text(second, color = TextMain)
    }
}

@Composable
private fun DPad() {
    Box(modifier = Modifier.size(150.dp), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(132.dp)
                .background(Color(0xFF15171C), CircleShape)
                .border(2.dp, RedDim, CircleShape)
        )
        DPadButton("ARM ↑", Alignment.TopCenter)
        DPadButton("ARM ↓", Alignment.BottomCenter)
        DPadButton("BUCKET ←", Alignment.CenterStart)
        DPadButton("BUCKET →", Alignment.CenterEnd)
        Box(
            modifier = Modifier
                .size(42.dp)
                .background(Color(0xFF24272E), CircleShape)
                .border(1.dp, Red, CircleShape)
        )
    }
}

@Composable
private fun DPadButton(text: String, alignment: Alignment) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(5.dp),
        contentAlignment = alignment
    ) {
        Text(text, color = TextMain, fontSize = 9.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun RoundControl(
    label: String,
    size: androidx.compose.ui.unit.Dp,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .background(Color(0xFF24272E), CircleShape)
            .border(2.dp, if (enabled) Red else RedDim, CircleShape)
            .alpha(if (enabled) 1f else .45f),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = TextMain, fontSize = 9.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}

@Composable
private fun FakeSlider(label: String, enabled: Boolean) {
    Row(
        modifier = Modifier
            .height(34.dp)
            .background(Color(0xFF0C0D10), RoundedCornerShape(20.dp))
            .border(1.dp, Color(0xFF2E323B), RoundedCornerShape(20.dp))
            .alpha(if (enabled) 1f else .55f)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = TextMuted, fontSize = 10.sp)
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .width(90.dp)
                .height(5.dp)
                .background(Color(0xFF3B1316), RoundedCornerShape(4.dp))
        )
    }
}

@Preview(
    name = "Mini-Skidster controller layout",
    showBackground = true,
    backgroundColor = 0xFF0C0D10,
    widthDp = 900,
    heightDp = 500
)
@Composable
private fun ControllerPreview() {
    MiniSkidsterTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = Background) {
            ControllerLayout(BleDeviceScanner(androidx.compose.ui.platform.LocalContext.current))
        }
    }
}
