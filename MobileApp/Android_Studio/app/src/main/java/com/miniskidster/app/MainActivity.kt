package com.miniskidster.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.hypot
import kotlin.math.min

private val Bg = Color(0xFF0F0F11)
private val Panel = Color(0xFF1C1C20)
private val PanelLight = Color(0xFF29292F)
private val Red = Color(0xFFFF2A2A)
private val Green = Color(0xFF2EE66B)
private val Muted = Color(0xFF9A9AA2)
private val Border = Color(0xFF414147)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { MiniSkidsterApp() } }
    }
}

@Composable
private fun MiniSkidsterApp() {
    Surface(Modifier.fillMaxSize(), color = Color.Black) {
        BoxWithConstraints(
            Modifier.fillMaxSize().background(Bg),
            contentAlignment = Alignment.Center
        ) {
            if (maxWidth < maxHeight) {
                Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("ROTATE DEVICE", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text("Mini-Skidster control panel is designed for landscape use.", color = Muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
                }
            } else {
                ControllerScreen()
            }
        }
    }
}

@Composable
private fun ControllerScreen() {
    var speedLimit by remember { mutableFloatStateOf(70f) }
    var selectedBle by remember { mutableStateOf("Select BLE device") }
    var selectedWifi by remember { mutableStateOf("Select Wi-Fi network") }
    var password by remember { mutableStateOf("") }

    Column(
        Modifier.fillMaxSize().padding(horizontal = 9.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().weight(0.39f),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BlePanel(Modifier.weight(1.05f), selectedBle) { selectedBle = it }
            GeneralPanel(Modifier.weight(0.92f))
            WifiPanel(Modifier.weight(1.05f), selectedWifi, { selectedWifi = it }, password, { password = it })
        }

        Row(
            Modifier.fillMaxWidth().weight(0.57f),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LeftControls(Modifier.weight(1f), speedLimit) { speedLimit = it }
            CentreConsole(Modifier.weight(0.82f))
            RightControls(Modifier.weight(1f))
        }

        Row(
            Modifier.fillMaxWidth().weight(0.04f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("DIAGNOSTICS  •  LOG READY", color = Muted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
            Text("UI PREVIEW ONLY  |  NO VEHICLE COMMUNICATION", color = Muted, fontSize = 8.sp)
        }
    }
}

@Composable
private fun DashboardPanel(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxHeight().clip(RoundedCornerShape(13.dp))
            .background(Brush.verticalGradient(listOf(PanelLight, Panel)))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(title, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
        Box(Modifier.fillMaxWidth().height(1.dp).background(Border))
        content()
    }
}

@Composable
private fun BlePanel(modifier: Modifier, selected: String, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    DashboardPanel("BLUETOOTH", modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            StatusDot(Green.copy(alpha = 0.8f))
            Text("BLE STATUS: READY TO SCAN", color = Muted, fontSize = 8.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
            MiniButton("SCAN", modifier = Modifier.weight(0.72f))
            Box(Modifier.weight(1.5f)) {
                SelectField(selected, Modifier.fillMaxWidth()) { expanded = true }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    listOf("MiniSkidster", "MiniSkidster-ESP32", "ESP32 device").forEach {
                        DropdownMenuItem(text = { Text(it, fontSize = 12.sp) }, onClick = { onSelect(it); expanded = false })
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MiniButton("CONNECT", modifier = Modifier.weight(1f))
            Text("CONNECTION: DISCONNECTED", color = Muted, fontSize = 8.sp, modifier = Modifier.weight(1.25f))
        }
    }
}

@Composable
private fun GeneralPanel(modifier: Modifier) {
    DashboardPanel("GENERAL INFORMATION", modifier) {
        InfoLine("VEHICLE", "MINI-SKIDSTER")
        InfoLine("COMMUNICATION", "BLE / WI-FI")
        InfoLine("ESP32 IP", "Not connected")
        InfoLine("FIRMWARE", "Waiting for device")
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MiniButton("PING", modifier = Modifier.weight(1f))
            MiniButton("STATUS", modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun WifiPanel(
    modifier: Modifier,
    selected: String,
    onSelect: (String) -> Unit,
    password: String,
    onPassword: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    DashboardPanel("WI-FI PROVISIONING", modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            StatusDot(Muted)
            Text("WI-FI STATUS: NOT CONNECTED", color = Muted, fontSize = 8.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
            MiniButton("SCAN", modifier = Modifier.weight(0.72f))
            Box(Modifier.weight(1.5f)) {
                SelectField(selected, Modifier.fillMaxWidth()) { expanded = true }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    listOf("Home Wi-Fi", "Workshop", "Guest network").forEach {
                        DropdownMenuItem(text = { Text(it, fontSize = 12.sp) }, onClick = { onSelect(it); expanded = false })
                    }
                }
            }
        }
        BasicTextField(
            value = password,
            onValueChange = onPassword,
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 10.sp),
            decorationBox = { inner ->
                Row(
                    Modifier.fillMaxWidth().height(28.dp).clip(RoundedCornerShape(7.dp))
                        .background(Color(0xFF111114)).padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.weight(1f)) {
                        if (password.isEmpty()) Text("Wi-Fi password", color = Muted, fontSize = 10.sp)
                        inner()
                    }
                }
            }
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MiniButton("CONNECT", modifier = Modifier.weight(0.85f))
            Text("CONNECTION: OFFLINE", color = Muted, fontSize = 8.sp, modifier = Modifier.weight(1.2f))
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Muted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
        Text(value, color = Color.White, fontSize = 8.sp, textAlign = TextAlign.End)
    }
}

@Composable
private fun StatusDot(color: Color) {
    Box(Modifier.size(7.dp).clip(CircleShape).background(color))
}

@Composable
private fun SelectField(value: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier.height(29.dp).clip(RoundedCornerShape(7.dp)).background(Color(0xFF111114))
            .clickable(onClick = onClick).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(value, color = if (value.startsWith("Select")) Muted else Color.White, fontSize = 9.sp, maxLines = 1)
        Text("⌄", color = Red, fontSize = 13.sp)
    }
}

@Composable
private fun MiniButton(label: String, modifier: Modifier = Modifier, danger: Boolean = false) {
    Box(
        modifier.height(29.dp).clip(RoundedCornerShape(7.dp))
            .background(if (danger) Color(0xFF42191B) else Color(0xFF17171A))
            .clickable { },
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (danger) Red else Color.White, fontSize = 8.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun LeftControls(modifier: Modifier, speedLimit: Float, onSpeedChange: (Float) -> Unit) {
    Column(
        modifier.fillMaxHeight().clip(RoundedCornerShape(17.dp)).background(Brush.verticalGradient(listOf(PanelLight, Panel)))
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceAround
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            SmallControl("HORN")
            SmallControl("WIPER")
            SmallControl("MENU")
        }
        Joystick(Modifier.fillMaxHeight(0.68f).aspectRatio(1f))
        Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("SPEED LIMIT", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Text("${speedLimit.toInt()}%", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            Slider(value = speedLimit, onValueChange = onSpeedChange, valueRange = 10f..100f, modifier = Modifier.height(25.dp))
        }
    }
}

@Composable
private fun CentreConsole(modifier: Modifier) {
    Column(
        modifier.fillMaxHeight().clip(RoundedCornerShape(17.dp))
            .background(Brush.radialGradient(listOf(Color(0xFF252529), Color(0xFF101012)))),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(Modifier.size(47.dp).clip(CircleShape).background(Color(0xFF351719)), contentAlignment = Alignment.Center) {
            Text("⏻", color = Red, fontSize = 27.sp)
        }
        Text("MINI-SKIDSTER", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 7.dp))
        Text("0", color = Color.White, fontSize = 39.sp, fontWeight = FontWeight.Light)
        Text("SPEED", color = Muted, fontSize = 9.sp, letterSpacing = 2.sp)
        Box(Modifier.padding(top = 10.dp).clip(RoundedCornerShape(24.dp)).background(Color(0xFF26352A)).padding(horizontal = 23.dp, vertical = 8.dp)) {
            Text("OPERATE", color = Green, fontWeight = FontWeight.Bold, fontSize = 10.sp)
        }
        Text("READY FOR CONNECTION", color = Muted, fontSize = 8.sp, modifier = Modifier.padding(top = 10.dp))
    }
}

@Composable
private fun RightControls(modifier: Modifier) {
    Column(
        modifier.fillMaxHeight().clip(RoundedCornerShape(17.dp)).background(Brush.verticalGradient(listOf(PanelLight, Panel)))
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceAround
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            SmallControl("GAUGE")
            SmallControl("MODE")
            SmallControl("STOP", danger = true)
        }
        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallControl("◀")
                SmallControl("▶")
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("ARM", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) { SmallControl("▲"); SmallControl("▼") }
                Text("BUCKET", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) { SmallControl("◀"); SmallControl("▶") }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallControl("HIGH")
                SmallControl("LOW")
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("LOW", color = Muted, fontSize = 8.sp)
            Text("RPM", color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Bold)
            Text("HIGH", color = Muted, fontSize = 8.sp)
        }
    }
}

@Composable
private fun SmallControl(label: String, danger: Boolean = false) {
    Box(
        Modifier.width(46.dp).height(31.dp).clip(RoundedCornerShape(9.dp))
            .background(if (danger) Color(0xFF42191B) else Color(0xFF17171A))
            .clickable { },
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (danger) Red else Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}

@Composable
private fun Joystick(modifier: Modifier = Modifier) {
    var x by remember { mutableFloatStateOf(0f) }
    var y by remember { mutableFloatStateOf(0f) }
    val animatedX by animateFloatAsState(x, label = "joystickX")
    val animatedY by animateFloatAsState(y, label = "joystickY")
    Canvas(
        modifier.clip(CircleShape)
            .pointerInput(Unit) {
                fun update(position: Offset, size: IntSize) {
                    val radius = min(size.width, size.height) * 0.34f
                    val dx = (position.x - size.width / 2f) / radius
                    val dy = (position.y - size.height / 2f) / radius
                    val distance = hypot(dx, dy)
                    val scale = if (distance > 1f) 1f / distance else 1f
                    x = dx * scale
                    y = dy * scale
                }
                detectDragGestures(
                    onDragStart = { update(it, size) },
                    onDragEnd = { x = 0f; y = 0f },
                    onDragCancel = { x = 0f; y = 0f }
                ) { change, _ ->
                    change.consume()
                    update(change.position, size)
                }
            }
    ) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val outer = min(size.width, size.height) * 0.46f
        val knobRadius = outer * 0.27f
        drawCircle(Color(0xFF111114), outer, center)
        drawCircle(Red.copy(alpha = 0.9f), outer, center, style = Stroke(width = 3.dp.toPx()))
        drawCircle(Color(0xFF39393F), outer * 0.70f, center, style = Stroke(width = 1.dp.toPx()))
        drawLine(Color(0xFF45454B), Offset(center.x - outer * 0.72f, center.y), Offset(center.x + outer * 0.72f, center.y), 1.dp.toPx())
        drawLine(Color(0xFF45454B), Offset(center.x, center.y - outer * 0.72f), Offset(center.x, center.y + outer * 0.72f), 1.dp.toPx())
        val knobCenter = Offset(center.x + animatedX * outer * 0.66f, center.y + animatedY * outer * 0.66f)
        drawCircle(Brush.radialGradient(listOf(Color(0xFF55555C), Color(0xFF222227)), knobCenter, knobRadius), knobRadius, knobCenter)
        drawCircle(Red, knobRadius, knobCenter, style = Stroke(width = 2.dp.toPx()))
        drawCircle(Color.White.copy(alpha = 0.8f), knobRadius * 0.12f, knobCenter)
    }
}
