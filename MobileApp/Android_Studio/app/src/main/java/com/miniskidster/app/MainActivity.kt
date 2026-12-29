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
    var selectedBle by remember { mutableStateOf("Select Device") }
    var selectedWifi by remember { mutableStateOf("Select Wi-Fi") }
    var password by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().padding(9.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(Modifier.fillMaxWidth().height(76.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TrialPanel("ᛒ  BLUETOOTH", Modifier.weight(1.2f)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    TrialStatus("DISCONNECTED", false)
                    Spacer(Modifier.weight(1f))
                    TrialButton("SCAN", Modifier.width(48.dp))
                    TrialButton("CONNECT", Modifier.width(62.dp), selected = true)
                }
                SelectField(selectedBle, Modifier.fillMaxWidth()) { selectedBle = "MiniSkidster" }
            }
            TrialPanel("ⓘ  GENERAL INFORMATION", Modifier.weight(1f)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("VEHICLE: MINI-SKIDSTER", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    TrialStatus("COMM: OK", true)
                }
                Text("ESP32  •  IP: NOT CONNECTED  •  FW: WAITING", color = Muted, fontSize = 8.sp)
            }
            TrialPanel("◉  WI-FI", Modifier.weight(1.4f)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    TrialStatus("DISCONNECTED", false)
                    Spacer(Modifier.weight(1f))
                    TrialButton("SCAN", Modifier.width(48.dp))
                    TrialButton("CONNECT", Modifier.width(62.dp), selected = true)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    SelectField(selectedWifi, Modifier.weight(1f)) { selectedWifi = "Available network" }
                    Box(Modifier.weight(1f).height(28.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFF101216)).padding(horizontal = 7.dp), contentAlignment = Alignment.CenterStart) {
                        if (password.isEmpty()) Text("Password", color = Muted, fontSize = 9.sp)
                        BasicTextField(value = password, onValueChange = { password = it }, singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 9.sp))
                    }
                }
            }
            Box(Modifier.size(48.dp).clip(RoundedCornerShape(11.dp)).background(Color(0xFF272B32)).clickable { }, contentAlignment = Alignment.Center) {
                Text("⚙", color = Color.White, fontSize = 25.sp)
            }
        }

        Row(
            Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(18.dp))
                .background(Brush.radialGradient(listOf(Color(0xFF20242B), Color(0xFF0A0B0E))))
                .padding(9.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TrialLeftZone(Modifier.weight(1.12f), speedLimit) { speedLimit = it }
            TrialCentreZone(Modifier.weight(0.82f))
            TrialRightZone(Modifier.weight(1.16f))
        }
        Row(Modifier.fillMaxWidth().height(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("MINI-SKIDSTER  •  CONTROL SYSTEM", color = Muted, fontSize = 7.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Text("COMPOSE VISUAL TRIAL  |  NO VEHICLE COMMUNICATION", color = Muted, fontSize = 7.sp)
        }
    }
}

@Composable
private fun TrialPanel(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxHeight().clip(RoundedCornerShape(11.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF292E37), Color(0xFF15181E))))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(title, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 0.6.sp)
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF414751)))
        content()
    }
}

@Composable
private fun TrialStatus(label: String, ready: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        StatusDot(if (ready) Green else Color(0xFF777D87))
        Text(label, color = if (ready) Green else Muted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun TrialButton(label: String, modifier: Modifier = Modifier, danger: Boolean = false, selected: Boolean = false) {
    Box(
        modifier.height(27.dp).clip(RoundedCornerShape(7.dp))
            .background(if (danger) Color(0xFF4A171A) else if (selected) Color(0xFF153C58) else Color(0xFF11151B))
            .clickable { },
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (danger) Color(0xFFFF3434) else if (selected) Color(0xFF66C4FF) else Color.White,
            fontSize = 8.sp, fontWeight = FontWeight.Black, letterSpacing = 0.3.sp)
    }
}

@Composable
private fun TrialLeftZone(modifier: Modifier, speedLimit: Float, onSpeedChange: (Float) -> Unit) {
    Column(
        modifier.fillMaxHeight().clip(RoundedCornerShape(16.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF282D35), Color(0xFF15181E))))
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            TrialButton("♫  HORN", Modifier.weight(1f))
            TrialButton("BUCKET FLOAT", Modifier.weight(1.3f))
        }
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            TrialJoystick(Modifier.fillMaxHeight().aspectRatio(1f))
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            TrialButton("AUX RELEASE", Modifier.width(76.dp))
            Column(Modifier.weight(1f)) {
                Text("AUX PRESSURE", color = Muted, fontSize = 7.sp, fontWeight = FontWeight.Bold)
                Slider(value = 0f, onValueChange = {}, valueRange = -100f..100f, modifier = Modifier.height(22.dp))
            }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 5.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("SPEED LIMIT", color = Muted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                Text(speedLimit.toInt().toString() + "%", color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Bold)
            }
            Slider(value = speedLimit, onValueChange = onSpeedChange, valueRange = 10f..100f, modifier = Modifier.height(22.dp))
        }
    }
}

@Composable
private fun TrialJoystick(modifier: Modifier = Modifier) {
    var x by remember { mutableFloatStateOf(0f) }
    var y by remember { mutableFloatStateOf(0f) }
    val ax by animateFloatAsState(x, label = "trialJoystickX")
    val ay by animateFloatAsState(y, label = "trialJoystickY")
    Canvas(modifier.clip(CircleShape).pointerInput(Unit) {
        fun update(p: Offset) {
            val radius = min(size.width, size.height) * 0.34f
            val dx = (p.x - size.width / 2f) / radius
            val dy = (p.y - size.height / 2f) / radius
            val distance = hypot(dx, dy)
            val scale = if (distance > 1f) 1f / distance else 1f
            x = dx * scale
            y = dy * scale
        }
        detectDragGestures(onDragStart = { update(it) }, onDragEnd = { x = 0f; y = 0f }, onDragCancel = { x = 0f; y = 0f }) { change, _ ->
            change.consume()
            update(change.position)
        }
    }) {
        val c = Offset(size.width / 2f, size.height / 2f)
        val r = min(size.width, size.height) * 0.46f
        drawCircle(Color(0xFF0D1015), r, c)
        drawCircle(Color(0xFFFF3038), r, c, style = Stroke(width = 3.dp.toPx()))
        drawCircle(Color(0xFF454B55), r * 0.70f, c, style = Stroke(width = 1.dp.toPx()))
        drawLine(Color(0xFF4B515B), Offset(c.x - r * 0.75f, c.y), Offset(c.x + r * 0.75f, c.y), 1.dp.toPx())
        drawLine(Color(0xFF4B515B), Offset(c.x, c.y - r * 0.75f), Offset(c.x, c.y + r * 0.75f), 1.dp.toPx())
        val knob = Offset(c.x + ax * r * 0.65f, c.y + ay * r * 0.65f)
        drawCircle(Brush.radialGradient(listOf(Color(0xFF69717D), Color(0xFF20252D)), knob, r * 0.28f), r * 0.28f, knob)
        drawCircle(Color(0xFFFF3038), r * 0.28f, knob, style = Stroke(width = 2.dp.toPx()))
    }
}

@Composable
private fun TrialCentreZone(modifier: Modifier) {
    Column(
        modifier.fillMaxHeight().clip(RoundedCornerShape(16.dp))
            .background(Brush.radialGradient(listOf(Color(0xFF30343D), Color(0xFF111419))))
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            TrialButton("☰", Modifier.size(38.dp))
            Box(Modifier.size(52.dp).clip(CircleShape).background(Color(0xFF641B20)).clickable { }, contentAlignment = Alignment.Center) {
                Text("⏻", color = Color.White, fontSize = 29.sp)
            }
            TrialButton("◉", Modifier.size(38.dp))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("MINI-SKIDSTER", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
            Text("0", color = Color.White, fontSize = 55.sp, fontWeight = FontWeight.Light)
            Text("SPEED", color = Muted, fontSize = 9.sp, letterSpacing = 3.sp)
            Text("●  VEHICLE READY", color = Green, fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 5.dp))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
            TrialButton("OPERATE", Modifier.fillMaxWidth().height(42.dp), selected = true)
            Text("BOBCAT  •  MINI SKID-STEER", color = Muted, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp)
        }
    }
}

@Composable
private fun TrialRightZone(modifier: Modifier) {
    Column(
        modifier.fillMaxHeight().clip(RoundedCornerShape(16.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF282D35), Color(0xFF15181E))))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            TrialRocker("⇧", "⇩", Modifier.weight(1f))
            TrialRocker("«", "»", Modifier.weight(1f))
            TrialRocker("⇧", "⇩", Modifier.weight(1f))
            TrialButton("⚠ STOP", Modifier.weight(1.15f).height(42.dp), danger = true)
        }
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("ATTACHMENT", color = Muted, fontSize = 7.sp, fontWeight = FontWeight.Bold)
                Box(Modifier.size(112.dp).clip(CircleShape).background(Color(0xFF11151B)), contentAlignment = Alignment.Center) {
                    TrialButton("▲", Modifier.align(Alignment.TopCenter).padding(top = 5.dp).size(34.dp))
                    TrialButton("▼", Modifier.align(Alignment.BottomCenter).padding(bottom = 5.dp).size(34.dp))
                    TrialButton("◀", Modifier.align(Alignment.CenterStart).padding(start = 5.dp).size(34.dp))
                    TrialButton("▶", Modifier.align(Alignment.CenterEnd).padding(end = 5.dp).size(34.dp))
                    Box(Modifier.size(24.dp).clip(CircleShape).background(Color(0xFF3B424D)))
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("SPEED MODE", color = Muted, fontSize = 7.sp, fontWeight = FontWeight.Bold)
                TrialButton("HIGH  ◉", Modifier.width(78.dp), selected = true)
                TrialButton("LOW  ○", Modifier.width(78.dp))
                TrialButton("CREEP", Modifier.width(78.dp))
            }
        }
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("LOW", color = Muted, fontSize = 7.sp)
                Text("ENGINE RPM", color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                Text("HIGH", color = Muted, fontSize = 7.sp)
            }
            Slider(value = 0f, onValueChange = {}, valueRange = 0f..100f, modifier = Modifier.height(22.dp))
        }
    }
}

@Composable
private fun TrialRocker(upper: String, lower: String, modifier: Modifier = Modifier) {
    Column(
        modifier.padding(horizontal = 2.dp).clip(RoundedCornerShape(9.dp))
            .background(Color(0xFF10141A)).padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(upper, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF48505C)))
        Text(lower, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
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
