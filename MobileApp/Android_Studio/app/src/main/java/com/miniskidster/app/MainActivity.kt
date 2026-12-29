package com.miniskidster.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
    Column(
        Modifier.fillMaxWidth().fillMaxHeight().padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().weight(0.18f),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatusCard("BLE", "OFF", Modifier.weight(1.05f))
            StatusCard("VEHICLE", "DISCONNECTED", Modifier.weight(1.8f))
            StatusCard("WI-FI", "OFF", Modifier.weight(1.05f))
            StatusCard("⚙", "SETTINGS", Modifier.weight(0.9f))
        }
        Row(
            Modifier.fillMaxWidth().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Left side: auxiliary buttons, new joystick, and preserved speed limit.
            Column(
                Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(18.dp))
                    .background(Brush.verticalGradient(listOf(PanelLight, Panel))),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceEvenly
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    SmallControl("HORN")
                    SmallControl("WIPER")
                    SmallControl("MENU")
                }
                Joystick(Modifier.fillMaxWidth(0.78f).weight(1f))
                Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("SPEED LIMIT", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text("${speedLimit.toInt()}%", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = speedLimit,
                        onValueChange = { speedLimit = it },
                        valueRange = 10f..100f,
                        modifier = Modifier.height(30.dp)
                    )
                }
            }

            // Centre console.
            Column(
                Modifier.weight(0.85f).fillMaxHeight().clip(RoundedCornerShape(18.dp))
                    .background(Brush.radialGradient(listOf(Color(0xFF252529), Color(0xFF101012)))),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    Modifier.size(58.dp).clip(CircleShape).background(Color(0xFF351719)),
                    contentAlignment = Alignment.Center
                ) { Text("⏻", color = Red, fontSize = 32.sp) }
                Text("MINI-SKIDSTER", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 10.dp))
                Text("0", color = Color.White, fontSize = 48.sp, fontWeight = FontWeight.Light)
                Text("SPEED", color = Muted, fontSize = 10.sp, letterSpacing = 2.sp)
                Box(
                    Modifier.padding(top = 14.dp).clip(RoundedCornerShape(24.dp))
                        .background(Color(0xFF26352A)).padding(horizontal = 24.dp, vertical = 10.dp)
                ) { Text("OPERATE", color = Green, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                Text("CONTROL PANEL  •  PREVIEW", color = Muted, fontSize = 9.sp, modifier = Modifier.padding(top = 18.dp))
            }

            // Right side: retained auxiliary, arm/bucket and speed controls.
            Column(
                Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(18.dp))
                    .background(Brush.verticalGradient(listOf(PanelLight, Panel))),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceEvenly
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    SmallControl("GAUGE")
                    SmallControl("MODE")
                    SmallControl("STOP", danger = true)
                }
                Row(
                    Modifier.fillMaxWidth().weight(1f).padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SmallControl("◀")
                        SmallControl("▶")
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("ARM", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SmallControl("▲")
                            SmallControl("▼")
                        }
                        Spacer(Modifier.height(5.dp))
                        Text("BUCKET", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SmallControl("◀")
                            SmallControl("▶")
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SmallControl("HIGH")
                        SmallControl("LOW")
                    }
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("LOW", color = Muted, fontSize = 10.sp)
                    Text("RPM", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text("HIGH", color = Muted, fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
private fun StatusCard(title: String, value: String, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxHeight().clip(RoundedCornerShape(13.dp)).background(Panel)
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text(value, color = if (value == "OFF" || value == "DISCONNECTED") Muted else Green, fontSize = 9.sp)
        }
    }
}

@Composable
private fun SmallControl(label: String, danger: Boolean = false) {
    Box(
        Modifier.width(48.dp).height(34.dp).clip(RoundedCornerShape(10.dp))
            .background(if (danger) Color(0xFF42191B) else Color(0xFF17171A))
            .then(Modifier),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (danger) Red else Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}

@Composable
private fun Joystick(modifier: Modifier = Modifier) {
    var x by remember { mutableFloatStateOf(0f) }
    var y by remember { mutableFloatStateOf(0f) }
    val animatedX by animateFloatAsState(x, label = "joystickX")
    val animatedY by animateFloatAsState(y, label = "joystickY")
    Canvas(
        modifier.aspectRatio(1f).clip(CircleShape)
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
