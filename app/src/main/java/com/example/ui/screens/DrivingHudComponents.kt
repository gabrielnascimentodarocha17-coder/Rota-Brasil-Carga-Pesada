package com.example.ui.screens

import android.graphics.Paint
import android.view.MotionEvent
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.VerticalAlignTop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import com.example.R
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sim.AutoDriveMode
import com.example.sim.CameraMode
import com.example.sim.ControlMode
import com.example.sim.HeadlightState
import com.example.sim.PhysicsTelemetry
import com.example.ui.GameUiState
import com.example.world.BrazilMapCatalog
import kotlinx.coroutines.delay
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

private val CabDarkBg = Color(0xCC11161C)
private val CabBorderIdle = Color(0x559FB0BC)
private val CabAmber = Color(0xFFF59E0B)
private val CabGreen = Color(0xFF22C55E)
private val CabRed = Color(0xFFEF4444)
private val CabCyan = Color(0xFF38BDF8)
private val CabPin = Color(0xFFF43F5E)

@Composable
fun RealisticTopTelemetryBar(
    telemetry: PhysicsTelemetry,
    state: GameUiState,
    currentCamera: CameraMode,
    onOpenSettingsMenu: () -> Unit,
    onPause: () -> Unit,
    onCycleCamera: () -> Unit,
    onOpenPhotoMode: () -> Unit,
    onOpenMap: () -> Unit,
) {
    val hour = (telemetry.gameTimeMinutes / 60).toString().padStart(2, '0')
    val min = (telemetry.gameTimeMinutes % 60).toString().padStart(2, '0')
    val fuelPct = ((telemetry.fuelLiters / telemetry.fuelCapacity.coerceAtLeast(1f)) * 100f)
        .roundToInt()
        .coerceIn(0, 100)
    val xpProgress = ((state.profile.xp % 500) / 500f).coerceIn(0f, 1f)
    val moneyText = remember(state.profile.moneyBrl) {
        NumberFormat.getIntegerInstance(Locale("pt", "BR")).format(state.profile.moneyBrl)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val isWide = maxWidth >= 600.dp

        @Composable
        fun TelemetryStrip(modifier: Modifier = Modifier) {
            Surface(
                color = CabDarkBg,
                shape = RoundedCornerShape(12.dp),
                modifier = modifier
                    .border(1.dp, CabBorderIdle, RoundedCornerShape(12.dp)),
            ) {
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Dinheiro
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Icon(
                            imageVector = Icons.Default.AttachMoney,
                            contentDescription = "Saldo",
                            tint = CabAmber,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = moneyText,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    TopBarDivider()

                    // Combustível %
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(
                            imageVector = Icons.Default.LocalGasStation,
                            contentDescription = "Diesel",
                            tint = if (fuelPct < 20) CabRed else Color(0xFFE2E8F0),
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = "$fuelPct%",
                            color = if (fuelPct < 20) CabRed else Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    TopBarDivider()

                    // XP + Level
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "XP",
                                color = CabGreen,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                text = "Lv ${state.profile.level}",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { xpProgress },
                            modifier = Modifier
                                .width(56.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp)),
                            color = CabGreen,
                            trackColor = Color(0x44FFFFFF),
                        )
                    }

                    TopBarDivider()

                    // Escudo oficial DNIT / Wikimedia Commons da rodovia atual (ex: BR-116, SC-390)
                    val routeCode = remember(telemetry.currentHighwayLabel) {
                        telemetry.currentHighwayLabel
                            .substringBefore("•")
                            .trim()
                            .takeIf { it.isNotBlank() } ?: "BR-116"
                    }
                    val routeParts = remember(routeCode) {
                        val split = routeCode.split("-", limit = 2)
                        if (split.size == 2) split[0].trim() to split[1].trim() else "BR" to routeCode
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .width(38.dp)
                            .height(30.dp)
                            .testTag("highway_shield_badge"),
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_br_highway_shield),
                            contentDescription = "Rodovia $routeCode",
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(top = 1.dp, bottom = 2.dp),
                        ) {
                            Text(
                                text = routeParts.first,
                                color = Color(0xFF0F172A),
                                fontSize = 7.sp,
                                lineHeight = 8.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = routeParts.second,
                                color = Color(0xFF0F172A),
                                fontSize = 9.sp,
                                lineHeight = 10.sp,
                                fontWeight = FontWeight.Black,
                            )
                        }
                    }

                    // Placa brasileira CONTRAN R-19 de limite de velocidade da via atual
                    val isOverSpeed = abs(telemetry.speedKmh) > telemetry.currentSpeedLimitKmh + 5f
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .testTag("speed_limit_sign"),
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_sign_r19_plate),
                            contentDescription = "Limite ${telemetry.currentSpeedLimitKmh} km/h",
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Text(
                            text = "${telemetry.currentSpeedLimitKmh}",
                            color = if (isOverSpeed) CabRed else Color(0xFF0F172A),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }

                    // Relógio & Temperatura / Destino resumido
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = "Horário",
                            tint = Color(0xFFCBD5E1),
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = "$hour:$min • ${telemetry.ambientTempC}°C",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    telemetry.destinationCityName?.let { dest ->
                        TopBarDivider()
                        val integrityPct = telemetry.cargoIntegrity.roundToInt().coerceIn(0, 100)
                        Text(
                            text = "$dest (${telemetry.distanceToDestKm.roundToInt()} km • Carga $integrityPct%)",
                            color = if (integrityPct < 70) CabRed else CabAmber,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    if (telemetry.fatigue > 75f || telemetry.engineHealth < 45f || telemetry.tireHealth < 45f) {
                        TopBarDivider()
                        Text(
                            text = if (telemetry.fatigue > 75f) "FADIGA" else "OFICINA",
                            color = CabRed,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }

                    telemetry.gpsWaypoint?.let { _ ->
                        TopBarDivider()
                        val distM = telemetry.distanceToWaypointMeters
                        val distStr = if (distM < 1000f) "${distM.roundToInt()} m" else "%.1f km".format(distM / 1000f)
                        Text(
                            text = "GPS: $distStr",
                            color = CabPin,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        @Composable
        fun ActionButtonsRow(modifier: Modifier = Modifier) {
            Row(
                modifier = modifier,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TopSquareButton(
                    icon = Icons.Default.Settings,
                    description = "Menu Rápido da Cabine",
                    testTag = "quick_settings_button",
                    onClick = onOpenSettingsMenu,
                )
                TopSquareButton(
                    icon = Icons.Default.Pause,
                    description = "Pausar Viagem",
                    testTag = "pause_button",
                    onClick = onPause,
                )
                TopSquareButton(
                    icon = Icons.Default.CameraAlt,
                    description = "Trocar Câmera (${currentCamera.label})",
                    testTag = "cycle_camera_button",
                    onClick = onCycleCamera,
                )
                TopSquareButton(
                    icon = Icons.Default.PhotoCamera,
                    description = "Modo Foto",
                    testTag = "photo_mode_button",
                    onClick = onOpenPhotoMode,
                )
                TopSquareButton(
                    icon = Icons.Default.Map,
                    description = "Mapa do Brasil",
                    testTag = "map_button",
                    onClick = onOpenMap,
                )
            }
        }

        if (isWide) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TelemetryStrip(modifier = Modifier.weight(1f, fill = false))
                Spacer(Modifier.width(8.dp))
                ActionButtonsRow()
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                TelemetryStrip(modifier = Modifier.fillMaxWidth())
                ActionButtonsRow(modifier = Modifier.align(Alignment.End))
            }
        }
    }
}

@Composable
private fun TopBarDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(18.dp)
            .background(Color(0x33FFFFFF)),
    )
}

@Composable
private fun TopSquareButton(
    icon: ImageVector,
    description: String,
    testTag: String,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        color = if (active) CabAmber.copy(alpha = 0.85f) else CabDarkBg,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .size(48.dp)
            .border(1.dp, if (active) CabAmber else CabBorderIdle, RoundedCornerShape(10.dp))
            .testTag(testTag),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = description,
                tint = if (active) Color.Black else Color.White,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
fun LeftCabControlCluster(
    telemetry: PhysicsTelemetry,
    controlMode: ControlMode,
    pxChannel: Int,
    onToggleParkingBrake: () -> Unit,
    onToggleHazard: () -> Unit,
    onToggleIgnition: () -> Unit,
    onCycleHeadlights: () -> Unit,
    onToggleTurnSignal: (Int) -> Unit,
    onHorn: (Boolean) -> Unit,
    onToggleWipers: () -> Unit,
    onToggleDiffLock: () -> Unit,
    onCyclePxChannel: () -> Unit,
    onSteer: (Float) -> Unit,
) {
    // Pulso visual de setas e pisca-alerta
    var blinkPhase by remember { mutableStateOf(false) }
    val blinkingActive = telemetry.hazardActive || telemetry.turnSignal != 0
    LaunchedEffect(blinkingActive) {
        if (!blinkingActive) {
            blinkPhase = false
        } else {
            while (true) {
                blinkPhase = !blinkPhase
                delay(420L)
            }
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.Start,
    ) {
        // Grade 3x2 + 1 de botões da cabine conforme referência
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CabSwitchTile(
                    label = "(P)",
                    icon = null,
                    contentDesc = "Freio de Estacionamento",
                    active = telemetry.parkingBrakeActive,
                    activeColor = CabRed,
                    testTag = "parking_brake_button",
                    onClick = onToggleParkingBrake,
                )
                CabSwitchTile(
                    label = null,
                    icon = Icons.Default.Warning,
                    contentDesc = "Pisca-Alerta",
                    active = telemetry.hazardActive && blinkPhase,
                    activeColor = CabRed,
                    testTag = "hazard_button",
                    onClick = onToggleHazard,
                )
                CabSwitchTile(
                    label = null,
                    icon = Icons.Default.Key,
                    contentDesc = "Ignição do Motor",
                    active = telemetry.engineRunning,
                    activeColor = CabGreen,
                    testTag = "ignition_button",
                    onClick = onToggleIgnition,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CabSwitchTile(
                    label = when (telemetry.headlights) {
                        HeadlightState.HIGH -> "ALTO"
                        HeadlightState.LOW -> "BAIXO"
                        HeadlightState.OFF -> null
                    },
                    icon = Icons.Default.Highlight,
                    contentDesc = "Faróis (${telemetry.headlights.label})",
                    active = telemetry.headlights != HeadlightState.OFF,
                    activeColor = if (telemetry.headlights == HeadlightState.HIGH) CabCyan else CabAmber,
                    testTag = "headlight_button",
                    onClick = onCycleHeadlights,
                )

                // Botão dividido < > para seta esquerda / direita
                TurnSignalSplitTile(
                    turnSignal = telemetry.turnSignal,
                    hazardActive = telemetry.hazardActive,
                    blinkOn = blinkPhase,
                    onToggleLeft = { onToggleTurnSignal(-1) },
                    onToggleRight = { onToggleTurnSignal(1) },
                )

                CabHoldSwitchTile(
                    icon = Icons.Default.VolumeUp,
                    contentDesc = "Buzina a Ar",
                    testTag = "horn_button",
                    onHoldChange = onHorn,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CabSwitchTile(
                    label = null,
                    icon = Icons.Default.WaterDrop,
                    contentDesc = "Limpador de Para-brisa",
                    active = telemetry.wipersActive,
                    activeColor = CabCyan,
                    testTag = "wiper_button",
                    onClick = onToggleWipers,
                )
                CabSwitchTile(
                    label = "BLOQ",
                    icon = Icons.Default.Lock,
                    contentDesc = "Bloqueio do Diferencial",
                    active = telemetry.diffLockActive,
                    activeColor = CabAmber,
                    testTag = "diff_lock_button",
                    onClick = onToggleDiffLock,
                )
                CabSwitchTile(
                    label = "CH $pxChannel",
                    icon = Icons.Default.Radio,
                    contentDesc = "Trocar Canal do Rádio PX (Atual $pxChannel)",
                    active = true,
                    activeColor = CabGreen,
                    testTag = "px_channel_button",
                    onClick = onCyclePxChannel,
                )
            }
        }

        // Direção adaptativa conforme modo escolhido pelo jogador
        when (controlMode) {
            ControlMode.WHEEL -> {
                RealisticTruckWheel(
                    steerAngleRad = telemetry.steerAngleRad,
                    onSteer = onSteer,
                )
            }
            ControlMode.ARROWS -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ArrowSteerHoldButton(
                        icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        label = "ESQ",
                        testTag = "steer_left_button",
                        onHoldChange = { onSteer(if (it) -1f else 0f) },
                    )
                    ArrowSteerHoldButton(
                        icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        label = "DIR",
                        testTag = "steer_right_button",
                        onHoldChange = { onSteer(if (it) 1f else 0f) },
                    )
                }
            }
            ControlMode.ACCELEROMETER, ControlMode.GAMEPAD -> {
                Surface(
                    color = CabDarkBg,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.border(1.dp, CabBorderIdle, RoundedCornerShape(10.dp)),
                ) {
                    Text(
                        text = controlMode.label,
                        color = CabAmber,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun CabSwitchTile(
    label: String?,
    icon: ImageVector?,
    contentDesc: String,
    active: Boolean,
    activeColor: Color,
    testTag: String,
    onClick: () -> Unit,
) {
    val bg by animateColorAsState(
        targetValue = if (active) activeColor.copy(alpha = 0.28f) else CabDarkBg,
        label = "cab_tile_bg",
    )
    val border by animateColorAsState(
        targetValue = if (active) activeColor else CabBorderIdle,
        label = "cab_tile_border",
    )

    Surface(
        onClick = onClick,
        color = bg,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .size(48.dp)
            .border(1.dp, border, RoundedCornerShape(10.dp))
            .testTag(testTag)
            .semantics { contentDescription = contentDesc },
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (icon != null && label == null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (active) activeColor else Color.White,
                    modifier = Modifier.size(22.dp),
                )
            } else if (icon != null && label != null) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (active) activeColor else Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = label,
                        color = if (active) activeColor else Color.White,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            } else if (label != null) {
                Text(
                    text = label,
                    color = if (active) activeColor else Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }
    }
}

@Composable
private fun TurnSignalSplitTile(
    turnSignal: Int,
    hazardActive: Boolean,
    blinkOn: Boolean,
    onToggleLeft: () -> Unit,
    onToggleRight: () -> Unit,
) {
    val leftLit = (turnSignal == -1 || hazardActive) && blinkOn
    val rightLit = (turnSignal == 1 || hazardActive) && blinkOn

    Surface(
        color = CabDarkBg,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .size(width = 58.dp, height = 48.dp)
            .border(
                width = 1.dp,
                color = if (turnSignal != 0 || hazardActive) CabAmber else CabBorderIdle,
                shape = RoundedCornerShape(10.dp),
            )
            .testTag("turn_signal_button"),
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(onClick = onToggleLeft)
                    .semantics { contentDescription = "Seta Esquerda" },
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "Seta Esquerda",
                    tint = if (leftLit) CabAmber else Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(Color(0x28FFFFFF)),
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(onClick = onToggleRight)
                    .semantics { contentDescription = "Seta Direita" },
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Seta Direita",
                    tint = if (rightLit) CabAmber else Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun CabHoldSwitchTile(
    icon: ImageVector,
    contentDesc: String,
    testTag: String,
    onHoldChange: (Boolean) -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }

    Surface(
        color = if (pressed) CabAmber.copy(alpha = 0.35f) else CabDarkBg,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .size(48.dp)
            .border(1.dp, if (pressed) CabAmber else CabBorderIdle, RoundedCornerShape(10.dp))
            .testTag(testTag)
            .semantics { contentDescription = contentDesc }
            .pointerInteropFilter { ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN,
                    MotionEvent.ACTION_POINTER_DOWN,
                    MotionEvent.ACTION_MOVE -> {
                        if (!pressed) {
                            pressed = true
                            onHoldChange(true)
                        }
                    }
                    MotionEvent.ACTION_UP,
                    MotionEvent.ACTION_POINTER_UP,
                    MotionEvent.ACTION_CANCEL -> {
                        pressed = false
                        onHoldChange(false)
                    }
                }
                true
            },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDesc,
                tint = if (pressed) CabAmber else Color.White,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun ArrowSteerHoldButton(
    icon: ImageVector,
    label: String,
    testTag: String,
    onHoldChange: (Boolean) -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }

    Surface(
        color = if (pressed) CabAmber.copy(alpha = 0.38f) else CabDarkBg,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .defaultMinSize(minWidth = 64.dp, minHeight = 58.dp)
            .border(1.dp, if (pressed) CabAmber else CabBorderIdle, RoundedCornerShape(14.dp))
            .testTag(testTag)
            .pointerInteropFilter { ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN,
                    MotionEvent.ACTION_POINTER_DOWN,
                    MotionEvent.ACTION_MOVE -> {
                        if (!pressed) {
                            pressed = true
                            onHoldChange(true)
                        }
                    }
                    MotionEvent.ACTION_UP,
                    MotionEvent.ACTION_POINTER_UP,
                    MotionEvent.ACTION_CANCEL -> {
                        pressed = false
                        onHoldChange(false)
                    }
                }
                true
            },
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (pressed) CabAmber else Color.White,
                modifier = Modifier.size(26.dp),
            )
            Text(
                text = label,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun RealisticTruckWheel(
    steerAngleRad: Float,
    onSteer: (Float) -> Unit,
) {
    var wheelRotation by remember { mutableFloatStateOf(0f) }
    var wheelSize by remember { mutableStateOf(IntSize.Zero) }
    val displayRot = if (abs(wheelRotation) > 0.01f) wheelRotation else steerAngleRad * 2.4f

    Canvas(
        modifier = Modifier
            .size(124.dp)
            .clip(CircleShape)
            .onSizeChanged { wheelSize = it }
            .testTag("steering_wheel")
            .semantics { contentDescription = "Volante do Caminhão" }
            .pointerInteropFilter { ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN,
                    MotionEvent.ACTION_POINTER_DOWN,
                    MotionEvent.ACTION_MOVE -> {
                        val cx = wheelSize.width * 0.5f
                        val cy = wheelSize.height * 0.5f
                        if (cx > 0f && cy > 0f) {
                            val idx = ev.actionIndex.coerceIn(0, ev.pointerCount - 1)
                            val px = ev.getX(idx)
                            val py = ev.getY(idx)
                            val ang = atan2(px - cx, -(py - cy))
                            val norm = (ang / (PI.toFloat() * 0.65f)).coerceIn(-1f, 1f)
                            wheelRotation = norm * 1.55f
                            onSteer(norm)
                        }
                    }
                    MotionEvent.ACTION_UP,
                    MotionEvent.ACTION_POINTER_UP,
                    MotionEvent.ACTION_CANCEL -> {
                        wheelRotation = 0f
                        onSteer(0f)
                    }
                }
                true
            },
    ) {
        val c = Offset(size.width * 0.5f, size.height * 0.5f)
        val r = size.minDimension * 0.43f

        // Sombra suave atrás do volante
        drawCircle(
            color = Color(0x66000000),
            radius = r + 7f,
            center = c,
        )

        // Aro externo em couro escuro com brilho metálico
        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF2B3138), Color(0xFF14181D), Color(0xFF2A3038)),
                start = Offset(0f, 0f),
                end = Offset(size.width, size.height),
            ),
            radius = r,
            center = c,
            style = Stroke(width = 20f),
        )
        drawCircle(
            color = Color(0x44CBD5E1),
            radius = r + 8f,
            center = c,
            style = Stroke(width = 1.6f),
        )

        // Raios horizontais esquerdo/direito e raio inferior (3 raios realistas)
        val rot = displayRot
        val leftX = c.x - cos(rot) * r * 0.88f
        val leftY = c.y - sin(rot) * r * 0.88f
        val rightX = c.x + cos(rot) * r * 0.88f
        val rightY = c.y + sin(rot) * r * 0.88f
        val botX = c.x - sin(rot) * r * 0.88f
        val botY = c.y + cos(rot) * r * 0.88f

        drawLine(
            color = Color(0xFF8B95A1),
            start = c,
            end = Offset(leftX, leftY),
            strokeWidth = 14f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Color(0xFF8B95A1),
            start = c,
            end = Offset(rightX, rightY),
            strokeWidth = 14f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Color(0xFF56606B),
            start = c,
            end = Offset(botX, botY),
            strokeWidth = 13f,
            cap = StrokeCap.Round,
        )

        // Detalhe de botões nos raios
        val lBtn = Offset(c.x - cos(rot) * r * 0.56f, c.y - sin(rot) * r * 0.56f)
        val rBtn = Offset(c.x + cos(rot) * r * 0.56f, c.y + sin(rot) * r * 0.56f)
        drawCircle(color = Color(0xFF1A2026), radius = 7f, center = lBtn)
        drawCircle(color = Color(0xFF1A2026), radius = 7f, center = rBtn)

        // Miolo central / buzina com emblema metálico
        drawCircle(color = Color(0xFF171C22), radius = r * 0.30f, center = c)
        drawCircle(color = Color(0xFF94A3B8), radius = r * 0.30f, center = c, style = Stroke(width = 2.5f))
        drawCircle(color = Color(0xFFCBD5E1), radius = r * 0.13f, center = c, style = Stroke(width = 2f))

        // Marcador de topo no aro (para referência visual do esterço)
        val topMarker = Offset(c.x + sin(rot) * r, c.y - cos(rot) * r)
        drawCircle(color = CabAmber, radius = 4.2f, center = topMarker)
    }
}

@Composable
fun BottomCenterInstrumentCluster(
    telemetry: PhysicsTelemetry,
    onOpenMap: () -> Unit,
    onToggleWalk: () -> Unit,
    onToggleCouple: () -> Unit,
) {
    val speedAbs = abs(telemetry.speedKmh)
    val speedInt = speedAbs.roundToInt()
    val gearBadge = if (!telemetry.isManualTransmission) {
        when (telemetry.autoDriveMode) {
            AutoDriveMode.PARK -> "P"
            AutoDriveMode.REVERSE -> "R"
            AutoDriveMode.NEUTRAL -> "N"
            AutoDriveMode.DRIVE -> "D${telemetry.gear.coerceAtLeast(1)}"
        }
    } else {
        when (telemetry.gear) {
            -1 -> "R"
            0 -> "N"
            else -> "M${telemetry.gear}"
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        // Alertas dinâmicos de curva perigosa ou radar rodoviário próximo
        val showRolloverAlert = telemetry.rolloverRisk > 0.48f && speedAbs > 35f
        val radarDist = telemetry.nearbySpeedCameraMeters
        if (showRolloverAlert || radarDist != null) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showRolloverAlert) {
                    Surface(
                        color = if (telemetry.rolloverRisk > 0.75f) CabRed else CabAmber,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.testTag("rollover_warning_pill"),
                    ) {
                        Text(
                            text = if (telemetry.rolloverRisk > 0.75f) "TOMBAMENTO!" else "CURVA FORTE",
                            color = Color.Black,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
                if (radarDist != null) {
                    Surface(
                        color = Color(0xDDDC2626),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.testTag("radar_proximity_pill"),
                    ) {
                        Text(
                            text = "RADAR ${radarDist.roundToInt()}m (${telemetry.currentSpeedLimitKmh})",
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        }

        // Computador de Bordo & Tacógrafo Digital (km/L, autonomia, serra, piloto automático, saúde e descanso)
        val gradeSign = if (telemetry.roadGradePercent > 0) "+" else ""
        val energyPct = (100f - telemetry.fatigue).roundToInt().coerceIn(0, 100)
        val enginePct = telemetry.engineHealth.roundToInt().coerceIn(0, 100)
        val tirePct = telemetry.tireHealth.roundToInt().coerceIn(0, 100)
        Surface(
            color = Color(0xAA0C1015),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .border(1.dp, Color(0x339FB0BC), RoundedCornerShape(8.dp))
                .testTag("trip_computer_strip"),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "%.1f km/L".format(telemetry.instantKmPerLiter),
                        color = CabCyan,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text("•", color = Color(0x66FFFFFF), fontSize = 10.sp)
                    Text(
                        text = "Auton ${telemetry.estimatedRangeKm.roundToInt()} km",
                        color = if (telemetry.estimatedRangeKm < 80f) CabRed else Color(0xFFE2E8F0),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text("•", color = Color(0x66FFFFFF), fontSize = 10.sp)
                    Text(
                        text = "Serra $gradeSign${telemetry.roadGradePercent}%",
                        color = if (abs(telemetry.roadGradePercent) >= 6) CabAmber else Color(0xFF94A3B8),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    telemetry.cruiseControlSpeedKmh?.let { cc ->
                        Text("•", color = Color(0x66FFFFFF), fontSize = 10.sp)
                        Text(
                            text = "CC ${cc.roundToInt()}",
                            color = CabGreen,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.testTag("tachograph_health_strip"),
                ) {
                    Text(
                        text = "MOT $enginePct%",
                        color = if (enginePct < 45) CabRed else if (enginePct < 75) CabAmber else CabGreen,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "PNEU $tirePct%",
                        color = if (tirePct < 45) CabRed else if (tirePct < 75) CabAmber else CabGreen,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "ENERG $energyPct%",
                        color = if (energyPct < 25) CabRed else if (energyPct < 50) CabAmber else Color(0xFFCBD5E1),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Velocímetro Analógico Circular com ponteiro + zona vermelha
            AnalogSpeedometerGauge(
                speedKmh = speedAbs,
                fuelRatio = (telemetry.fuelLiters / telemetry.fuelCapacity.coerceAtLeast(1f)).coerceIn(0f, 1f),
            )

        // Bloco Digital Central: km/h + RPM + Marcha
        Surface(
            color = Color(0xAA0C1015),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .padding(bottom = 8.dp)
                .border(1.dp, Color(0x33CBD5E1), RoundedCornerShape(10.dp)),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "$speedInt",
                    color = if (speedInt >= 100) CabRed else Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = 26.sp,
                )
                Text(
                    text = "km/h",
                    color = Color(0xFFCBD5E1),
                    fontSize = 11.sp,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "RPM ${telemetry.rpm.roundToInt()}",
                    color = CabAmber,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = gearBadge,
                    color = CabGreen,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }

        // Mini-GPS Circular Ao Vivo (clicável para abrir o Mapa do Brasil completo)
        LiveCircularMiniGps(
            telemetry = telemetry,
            onClick = onOpenMap,
        )

        // 2 Botões Circulares Empilhados (Sair da Cabine / Engatar Carreta)
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(bottom = 6.dp),
        ) {
            CircularCabActionButton(
                icon = Icons.AutoMirrored.Filled.DirectionsWalk,
                description = if (telemetry.isWalkingMode) "Voltar à Cabine" else "Sair da Cabine (A Pé)",
                active = telemetry.isWalkingMode,
                testTag = "walk_mode_button",
                onClick = onToggleWalk,
            )
            CircularCabActionButton(
                icon = Icons.Default.LocalShipping,
                description = if (telemetry.trailerCoupled) "Desengatar Carreta" else "Engatar Carreta",
                active = telemetry.trailerCoupled,
                testTag = "couple_trailer_button",
                onClick = onToggleCouple,
            )
        }
        }
    }
}

@Composable
private fun AnalogSpeedometerGauge(
    speedKmh: Float,
    fuelRatio: Float,
) {
    val labelPaint = remember {
        Paint().apply {
            color = android.graphics.Color.WHITE
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
    }

    Canvas(
        modifier = Modifier
            .size(104.dp)
            .semantics { contentDescription = "Velocímetro analógico ${speedKmh.roundToInt()} km/h" },
    ) {
        val c = Offset(size.width * 0.5f, size.height * 0.5f)
        val r = size.minDimension * 0.46f

        // Mostrador escuro com aro cromado
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF1F2730), Color(0xFF0A0D11)),
                center = c,
                radius = r,
            ),
            radius = r,
            center = c,
        )
        drawCircle(
            color = Color(0xFF94A3B8),
            radius = r,
            center = c,
            style = Stroke(width = 4f),
        )

        // Arco vermelho para faixa >= 100 km/h (135°..405° total sweep = 270°)
        val startDeg = 135f
        val sweepTotal = 270f
        val redStartFraction = 100f / 140f
        drawArc(
            color = CabRed,
            startAngle = startDeg + sweepTotal * redStartFraction,
            sweepAngle = sweepTotal * (1f - redStartFraction),
            useCenter = false,
            topLeft = Offset(c.x - r * 0.84f, c.y - r * 0.84f),
            size = Size(r * 1.68f, r * 1.68f),
            style = Stroke(width = 5f, cap = StrokeCap.Round),
        )

        // Marcações de 0 a 140 km/h
        labelPaint.textSize = size.minDimension * 0.088f
        for (tick in 0..14) {
            val spd = tick * 10
            val frac = spd / 140f
            val deg = startDeg + sweepTotal * frac
            val rad = Math.toRadians(deg.toDouble()).toFloat()
            val major = tick % 2 == 0
            val innerR = r * if (major) 0.72f else 0.80f
            val outerR = r * 0.88f
            val tickColor = if (spd >= 100) CabRed else Color(0xFFE2E8F0)

            drawLine(
                color = tickColor,
                start = Offset(c.x + cos(rad) * innerR, c.y + sin(rad) * innerR),
                end = Offset(c.x + cos(rad) * outerR, c.y + sin(rad) * outerR),
                strokeWidth = if (major) 2.5f else 1.4f,
            )

            if (major) {
                val tx = c.x + cos(rad) * (r * 0.56f)
                val ty = c.y + sin(rad) * (r * 0.56f) + labelPaint.textSize * 0.35f
                drawContext.canvas.nativeCanvas.drawText(spd.toString(), tx, ty, labelPaint)
            }
        }

        // Mini barra de combustível na parte inferior do mostrador
        val barW = r * 0.60f
        drawLine(
            color = Color(0x44FFFFFF),
            start = Offset(c.x - barW * 0.5f, c.y + r * 0.56f),
            end = Offset(c.x + barW * 0.5f, c.y + r * 0.56f),
            strokeWidth = 4f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = if (fuelRatio < 0.2f) CabRed else CabAmber,
            start = Offset(c.x - barW * 0.5f, c.y + r * 0.56f),
            end = Offset(c.x - barW * 0.5f + barW * fuelRatio, c.y + r * 0.56f),
            strokeWidth = 4f,
            cap = StrokeCap.Round,
        )

        // Ponteiro vermelho ao vivo
        val speedFrac = (speedKmh / 140f).coerceIn(0f, 1f)
        val needleDeg = startDeg + sweepTotal * speedFrac
        val needleRad = Math.toRadians(needleDeg.toDouble()).toFloat()
        drawLine(
            color = CabRed,
            start = Offset(c.x - cos(needleRad) * (r * 0.14f), c.y - sin(needleRad) * (r * 0.14f)),
            end = Offset(c.x + cos(needleRad) * (r * 0.78f), c.y + sin(needleRad) * (r * 0.78f)),
            strokeWidth = 3.6f,
            cap = StrokeCap.Round,
        )
        drawCircle(color = Color(0xFFE2E8F0), radius = r * 0.10f, center = c)
        drawCircle(color = Color(0xFF0F172A), radius = r * 0.05f, center = c)
    }
}

@Composable
private fun LiveCircularMiniGps(
    telemetry: PhysicsTelemetry,
    onClick: () -> Unit,
) {
    val clipCirclePath = remember { Path() }
    val arrowPath = remember { Path() }
    val destCity = remember(telemetry.activeOffer?.destCityId) {
        telemetry.activeOffer?.destCityId?.let { id -> BrazilMapCatalog.cityById(id) }
    }
    val destYard = remember(telemetry.activeOffer?.destCityId) {
        telemetry.activeOffer?.destCityId?.let { id -> BrazilMapCatalog.yardByCityId(id) }
    }

    Box(
        modifier = Modifier
            .size(104.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag("mini_gps_button")
            .semantics { contentDescription = "Mini GPS ao vivo, toque para abrir mapa completo" },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width * 0.5f, size.height * 0.5f)
            val r = size.minDimension * 0.46f

            drawCircle(color = Color(0xFF101923), radius = r, center = c)

            clipCirclePath.reset()
            clipCirclePath.addOval(
                androidx.compose.ui.geometry.Rect(
                    left = c.x - r + 2f,
                    top = c.y - r + 2f,
                    right = c.x + r - 2f,
                    bottom = c.y + r - 2f,
                )
            )

            clipPath(clipCirclePath) {
                // Converte coordenadas do mundo para radar centrado e rotacionado pelo headingRad
                // Em OpenGL: frente = (sin h, cos h), direita = (-cos h, sin h)
                val nearLayouts = BrazilMapCatalog.layoutsAround(telemetry.worldX, telemetry.worldZ, 30f)
                val nearGarages = BrazilMapCatalog.garagesAround(telemetry.worldX, telemetry.worldZ, 30f)
                val insideGarage = nearGarages.any { it.isInsideYard(telemetry.worldX, telemetry.worldZ) }

                val sinH = sin(telemetry.headingRad)
                val cosH = cos(telemetry.headingRad)
                val nearYards = BrazilMapCatalog.yardsAround(telemetry.worldX, telemetry.worldZ, 30f)
                val worldSpan = when {
                    destYard != null && telemetry.isInsideDestYard -> 8.5f
                    telemetry.isInsidePickupYard -> 8.5f
                    insideGarage -> 10.5f
                    destYard != null && telemetry.distanceToDestKm < 0.8f -> 18f
                    nearLayouts.isNotEmpty() -> 22f
                    else -> 135f
                }
                val scale = r / worldSpan

                fun toMiniGps(wx: Float, wz: Float): Offset {
                    val dx = wx - telemetry.worldX
                    val dz = wz - telemetry.worldZ
                    val forward = dx * sinH + dz * cosH
                    val right = -dx * cosH + dz * sinH
                    return Offset(c.x + right * scale, c.y - forward * scale)
                }

                // Rodovias curvas reais (segmentadas ao longo da curva, com culling por bounding box)
                val roadStroke = if (worldSpan < 30f) 7f else 5.5f
                val stepStride = if (worldSpan < 30f) 2 else 4
                val cullSpan = worldSpan * 1.35f
                val minVisX = telemetry.worldX - cullSpan
                val maxVisX = telemetry.worldX + cullSpan
                val minVisZ = telemetry.worldZ - cullSpan
                val maxVisZ = telemetry.worldZ + cullSpan
                BrazilMapCatalog.highwayCurves.forEach { hc ->
                    if (hc.maxX < minVisX || hc.minX > maxVisX || hc.maxZ < minVisZ || hc.minZ > maxVisZ) {
                        return@forEach
                    }
                    val isDirt = hc.segment.surfaceType.name == "DIRT_ROAD"
                    val roadColor = if (isDirt) Color(0xFFD97706) else Color(0xFF64748B)
                    var k = 0
                    val last = hc.ptsX.size - 1
                    while (k < last) {
                        val next = (k + stepStride).coerceAtMost(last)
                        val p1 = toMiniGps(hc.ptsX[k], hc.ptsZ[k])
                        val p2 = toMiniGps(hc.ptsX[next], hc.ptsZ[next])
                        drawLine(
                            color = roadColor,
                            start = p1,
                            end = p2,
                            strokeWidth = roadStroke,
                            cap = StrokeCap.Round,
                        )
                        drawLine(
                            color = Color(0xFFE2E8F0),
                            start = p1,
                            end = p2,
                            strokeWidth = 1.4f,
                        )
                        k = next
                    }
                }

                // Malha de ruas urbanas e Anel Viário das cidades próximas
                val streetAxes = com.example.world.CityUrbanLayout.STREET_AXES_M
                val ringLim = 112f
                nearLayouts.forEach { layout ->
                    val streetColor = Color(0xFF7B8794)
                    val streetWidth = if (worldSpan < 30f) 6.5f else 2.6f
                    for (ax in streetAxes) {
                        val (s1x, s1z) = layout.localToWorld(ax, -ringLim)
                        val (s2x, s2z) = layout.localToWorld(ax, ringLim)
                        val p1 = toMiniGps(s1x, s1z)
                        val p2 = toMiniGps(s2x, s2z)
                        drawLine(color = streetColor, start = p1, end = p2, strokeWidth = streetWidth, cap = StrokeCap.Round)
                        if (worldSpan < 30f && ax == 0f) {
                            drawLine(color = Color(0xFFFACC15), start = p1, end = p2, strokeWidth = 1.1f)
                        }

                        val (t1x, t1z) = layout.localToWorld(-ringLim, ax)
                        val (t2x, t2z) = layout.localToWorld(ringLim, ax)
                        val q1 = toMiniGps(t1x, t1z)
                        val q2 = toMiniGps(t2x, t2z)
                        drawLine(color = streetColor, start = q1, end = q2, strokeWidth = streetWidth, cap = StrokeCap.Round)
                        if (worldSpan < 30f && ax == 0f) {
                            drawLine(color = Color(0xFFFACC15), start = q1, end = q2, strokeWidth = 1.1f)
                        }
                    }
                }

                // Marcadores das cidades (quando em zoom rodoviário)
                if (worldSpan >= 30f) {
                    BrazilMapCatalog.cities.forEach { city ->
                        val pt = toMiniGps(city.worldX, city.worldZ)
                        drawCircle(color = CabGreen, radius = 3.5f, center = pt)
                    }
                }

                // Garagem própria do jogador (contorno ciano e portão para Av. Central)
                nearGarages.forEach { g ->
                    val gFwdX = sin(g.facingHeadingRad)
                    val gFwdZ = cos(g.facingHeadingRad)
                    val gRightX = cos(g.facingHeadingRad)
                    val gRightZ = -sin(g.facingHeadingRad)
                    fun garageCorner(lxM: Float, lzM: Float): Offset = toMiniGps(
                        g.centerWorldX + (lxM * gRightX + lzM * gFwdX) / 12f,
                        g.centerWorldZ + (lxM * gRightZ + lzM * gFwdZ) / 12f,
                    )
                    val gc1 = garageCorner(-g.yardHalfWidthM, -g.yardHalfDepthM)
                    val gc2 = garageCorner(g.yardHalfWidthM, -g.yardHalfDepthM)
                    val gc3 = garageCorner(g.yardHalfWidthM, g.yardHalfDepthM)
                    val gc4 = garageCorner(-g.yardHalfWidthM, g.yardHalfDepthM)
                    drawLine(color = CabCyan.copy(alpha = 0.85f), start = gc1, end = gc2, strokeWidth = 2f)
                    drawLine(color = CabCyan.copy(alpha = 0.85f), start = gc2, end = gc3, strokeWidth = 2f)
                    drawLine(color = CabCyan.copy(alpha = 0.85f), start = gc3, end = gc4, strokeWidth = 2f)
                    drawLine(color = CabCyan.copy(alpha = 0.85f), start = gc4, end = gc1, strokeWidth = 2f)
                    drawLine(
                        color = Color(0xFF94A3B8),
                        start = toMiniGps(g.gateWorldX, g.gateWorldZ),
                        end = toMiniGps(g.roadEntryWorldX, g.roadEntryWorldZ),
                        strokeWidth = 4.5f,
                        cap = StrokeCap.Round,
                    )
                }

                // Pátio da empresa destino, alça de acesso e vaga demarcada no chão
                if (destYard != null) {
                    val entryPt = toMiniGps(destYard.roadEntryWorldX, destYard.roadEntryWorldZ)
                    val gatePt = toMiniGps(destYard.gateWorldX, destYard.gateWorldZ)
                    val spotPt = toMiniGps(destYard.dockSpotWorldX, destYard.dockSpotWorldZ)

                    drawLine(
                        color = Color(0xFF94A3B8),
                        start = entryPt,
                        end = gatePt,
                        strokeWidth = 5f,
                        cap = StrokeCap.Round,
                    )
                    val fwdX = sin(destYard.facingHeadingRad)
                    val fwdZ = cos(destYard.facingHeadingRad)
                    val rightX = cos(destYard.facingHeadingRad)
                    val rightZ = -sin(destYard.facingHeadingRad)
                    fun yardCorner(lxM: Float, lzM: Float): Offset = toMiniGps(
                        destYard.centerWorldX + (lxM * rightX + lzM * fwdX) / 12f,
                        destYard.centerWorldZ + (lxM * rightZ + lzM * fwdZ) / 12f,
                    )
                    val hw = destYard.yardHalfWidthM
                    val hd = destYard.yardHalfDepthM
                    val c1 = yardCorner(-hw, -hd)
                    val c2 = yardCorner(hw, -hd)
                    val c3 = yardCorner(hw, hd)
                    val c4 = yardCorner(-hw, hd)
                    drawLine(color = Color(0xFFF59E0B), start = c1, end = c2, strokeWidth = 2f)
                    drawLine(color = Color(0xFFF59E0B), start = c2, end = c3, strokeWidth = 2f)
                    drawLine(color = Color(0xFFF59E0B), start = c3, end = c4, strokeWidth = 2f)
                    drawLine(color = Color(0xFFF59E0B), start = c4, end = c1, strokeWidth = 2f)

                    val targetPt = if (telemetry.isInsideDestYard) spotPt else gatePt
                    drawLine(
                        color = if (telemetry.isParkedOnDestBay) CabGreen else CabAmber,
                        start = c,
                        end = targetPt,
                        strokeWidth = 2.8f,
                        cap = StrokeCap.Round,
                    )
                    drawCircle(
                        color = if (telemetry.isParkedOnDestBay) CabGreen else CabAmber,
                        radius = if (worldSpan < 30f) 6f else 4.5f,
                        center = spotPt,
                    )
                } else if (destCity != null) {
                    val destPt = toMiniGps(destCity.worldX, destCity.worldZ)
                    drawLine(
                        color = CabAmber,
                        start = c,
                        end = destPt,
                        strokeWidth = 3f,
                        cap = StrokeCap.Round,
                    )
                    drawCircle(color = CabAmber, radius = 5f, center = destPt)
                } else {
                    // Sem frete ativo: mostra pátios de empresas próximas e marcações de carga em ciano
                    nearYards.forEach { py ->
                        val entryPt = toMiniGps(py.roadEntryWorldX, py.roadEntryWorldZ)
                        val gatePt = toMiniGps(py.gateWorldX, py.gateWorldZ)
                        val spotPt = toMiniGps(py.dockSpotWorldX, py.dockSpotWorldZ)
                        val onThisBay = telemetry.nearbyPickupCityId == py.cityId && telemetry.isOnPickupBay

                        drawLine(
                            color = Color(0xFF94A3B8),
                            start = entryPt,
                            end = gatePt,
                            strokeWidth = 4.5f,
                            cap = StrokeCap.Round,
                        )
                        val fwdX = sin(py.facingHeadingRad)
                        val fwdZ = cos(py.facingHeadingRad)
                        val rightX = cos(py.facingHeadingRad)
                        val rightZ = -sin(py.facingHeadingRad)
                        fun pyCorner(lxM: Float, lzM: Float): Offset = toMiniGps(
                            py.centerWorldX + (lxM * rightX + lzM * fwdX) / 12f,
                            py.centerWorldZ + (lxM * rightZ + lzM * fwdZ) / 12f,
                        )
                        val hw = py.yardHalfWidthM
                        val hd = py.yardHalfDepthM
                        val c1 = pyCorner(-hw, -hd)
                        val c2 = pyCorner(hw, -hd)
                        val c3 = pyCorner(hw, hd)
                        val c4 = pyCorner(-hw, hd)
                        val bayOutlineColor = if (onThisBay) CabGreen else CabCyan
                        drawLine(color = bayOutlineColor, start = c1, end = c2, strokeWidth = 2f)
                        drawLine(color = bayOutlineColor, start = c2, end = c3, strokeWidth = 2f)
                        drawLine(color = bayOutlineColor, start = c3, end = c4, strokeWidth = 2f)
                        drawLine(color = bayOutlineColor, start = c4, end = c1, strokeWidth = 2f)
                        drawCircle(
                            color = bayOutlineColor,
                            radius = if (worldSpan < 30f) 5.5f else 4f,
                            center = spotPt,
                        )
                    }
                }

                // Marcador personalizado marcado pelo jogador no mapa (linha guia + pino + indicador na borda)
                val wp = telemetry.gpsWaypoint
                var wpRimEdgePt: Offset? = null
                if (wp != null) {
                    val wpPt = toMiniGps(wp.worldX, wp.worldZ)
                    drawLine(
                        color = CabPin,
                        start = c,
                        end = wpPt,
                        strokeWidth = 3.2f,
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 5f), 0f),
                    )
                    val dxWp = wpPt.x - c.x
                    val dyWp = wpPt.y - c.y
                    val dPx = hypot(dxWp, dyWp)
                    if (dPx > r - 7f && dPx > 1f) {
                        val ux = dxWp / dPx
                        val uy = dyWp / dPx
                        wpRimEdgePt = Offset(c.x + ux * (r - 5f), c.y + uy * (r - 5f))
                    }
                    drawCircle(color = CabPin.copy(alpha = 0.35f), radius = 8.5f, center = wpPt)
                    drawCircle(color = Color.White, radius = 5.4f, center = wpPt)
                    drawCircle(color = CabPin, radius = 4.0f, center = wpPt)
                }

                // Seta direcional central do caminhão
                arrowPath.reset()
                arrowPath.moveTo(c.x, c.y - 10f)
                arrowPath.lineTo(c.x + 8f, c.y + 8f)
                arrowPath.lineTo(c.x, c.y + 4f)
                arrowPath.lineTo(c.x - 8f, c.y + 8f)
                arrowPath.close()
                drawPath(arrowPath, color = CabCyan)

                // Indicador na borda do radar apontando para o local marcado fora do alcance visível
                wpRimEdgePt?.let { edge ->
                    drawCircle(color = Color(0xFF0B0F14), radius = 6.2f, center = edge)
                    drawCircle(color = CabPin, radius = 4.6f, center = edge)
                }
            }

            // Aro metálico externo
            drawCircle(
                color = if (telemetry.gpsWaypoint != null) CabPin.copy(alpha = 0.85f) else Color(0xFF94A3B8),
                radius = r,
                center = c,
                style = Stroke(width = 4f),
            )
        }

        val wpActive = telemetry.gpsWaypoint
        val gpsPillText = if (wpActive != null) {
            val dM = telemetry.distanceToWaypointMeters
            if (dM < 1000f) "Pin • ${dM.roundToInt()} m" else "Pin • %.1f km".format(dM / 1000f)
        } else {
            "GPS map"
        }
        Surface(
            color = Color(0xCC0B0F14),
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier.padding(bottom = 8.dp),
        ) {
            Text(
                text = gpsPillText,
                color = if (wpActive != null) CabPin else Color(0xFFE2E8F0),
                fontSize = 9.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
            )
        }
    }
}

@Composable
private fun CircularCabActionButton(
    icon: ImageVector,
    description: String,
    active: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        color = if (active) CabAmber.copy(alpha = 0.85f) else CabDarkBg,
        shape = CircleShape,
        modifier = Modifier
            .size(48.dp)
            .border(1.5.dp, if (active) CabAmber else Color(0xFF94A3B8), CircleShape)
            .testTag(testTag),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = description,
                tint = if (active) Color.Black else Color.White,
                modifier = Modifier.size(21.dp),
            )
        }
    }
}

@Composable
fun RightCabControlCluster(
    telemetry: PhysicsTelemetry,
    mirrorsEnabled: Boolean,
    onSelectAutoDriveMode: (AutoDriveMode) -> Unit,
    onShiftUp: () -> Unit,
    onShiftDown: () -> Unit,
    onToggleEngineBrake: () -> Unit,
    onToggleCruiseControl: () -> Unit,
    onToggleAxleLift: () -> Unit,
    onToggleMirrors: () -> Unit,
    onBrake: (Float) -> Unit,
    onThrottle: (Float) -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Câmbio: Alavanca vertical P-R-N-D no automático OU +/- no manual
        if (!telemetry.isManualTransmission) {
            VerticalPrndShifter(
                selectedMode = telemetry.autoDriveMode,
                onSelectMode = onSelectAutoDriveMode,
            )
        } else {
            ManualGearShifter(
                gear = telemetry.gear,
                onShiftUp = onShiftUp,
                onShiftDown = onShiftDown,
            )
        }

        // Botões auxiliares compactos na lateral direita (Piloto Automático, Freio Motor, Eixo Suspensor, Espelhos)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val ccSpeed = telemetry.cruiseControlSpeedKmh
            CabSwitchTile(
                label = if (ccSpeed != null) "CC ${ccSpeed.roundToInt()}" else "CC",
                icon = null,
                contentDesc = "Piloto Automático (Cruise Control)",
                active = ccSpeed != null,
                activeColor = CabGreen,
                testTag = "cruise_control_button",
                onClick = onToggleCruiseControl,
            )
            CabSwitchTile(
                label = "MOTOR",
                icon = Icons.Default.Speed,
                contentDesc = "Freio Motor",
                active = telemetry.engineBrakeActive,
                activeColor = CabAmber,
                testTag = "engine_brake_button",
                onClick = onToggleEngineBrake,
            )
            CabSwitchTile(
                label = "EIXO",
                icon = Icons.Default.VerticalAlignTop,
                contentDesc = "Suspensor de Eixo",
                active = telemetry.axleLiftActive,
                activeColor = CabCyan,
                testTag = "axle_lift_button",
                onClick = onToggleAxleLift,
            )
            CabSwitchTile(
                label = null,
                icon = Icons.Default.Flip,
                contentDesc = "Espelhos Retrovisores",
                active = mirrorsEnabled,
                activeColor = CabCyan,
                testTag = "mirrors_button",
                onClick = onToggleMirrors,
            )
        }

        // Pedais metálicos perfurados na base direita (Freio e Acelerador)
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MetallicBrakePedal(onBrake = onBrake)
            MetallicThrottlePedal(onThrottle = onThrottle)
        }
    }
}

@Composable
private fun VerticalPrndShifter(
    selectedMode: AutoDriveMode,
    onSelectMode: (AutoDriveMode) -> Unit,
) {
    val modes = AutoDriveMode.entries
    val selectedIdx = modes.indexOf(selectedMode).coerceIn(0, modes.lastIndex)
    var dragAccum by remember { mutableFloatStateOf(0f) }

    Surface(
        color = Color.Transparent,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .width(86.dp)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFD1D5DB), Color(0xFF9CA3AF), Color(0xFF6B7280)),
                ),
                shape = RoundedCornerShape(14.dp),
            )
            .border(1.5.dp, Color(0xFFE5E7EB), RoundedCornerShape(14.dp))
            .padding(6.dp)
            .testTag("prnd_shifter")
            .pointerInput(selectedMode) {
                detectDragGestures(
                    onDragStart = { dragAccum = 0f },
                    onDrag = { _, dragAmount ->
                        dragAccum += dragAmount.y
                        val threshold = 34f
                        if (dragAccum > threshold && selectedIdx < modes.lastIndex) {
                            dragAccum = 0f
                            onSelectMode(modes[selectedIdx + 1])
                        } else if (dragAccum < -threshold && selectedIdx > 0) {
                            dragAccum = 0f
                            onSelectMode(modes[selectedIdx - 1])
                        }
                    },
                )
            },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Trilho mecânico da alavanca
            Box(
                modifier = Modifier
                    .width(24.dp)
                    .height(114.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF14181E))
                    .border(1.dp, Color(0xFF334155), RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.TopCenter,
            ) {
                val offsetY = (selectedIdx * 27).dp + 4.dp
                Box(
                    modifier = Modifier
                        .offset { IntOffset(0, offsetY.roundToPx()) }
                        .size(width = 18.dp, height = 24.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color(0xFF475569), Color(0xFF0F172A)),
                            ),
                        )
                        .border(1.dp, CabAmber, RoundedCornerShape(5.dp)),
                )
            }

            // Letras clicáveis P - R - N - D
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                modes.forEach { mode ->
                    val isSelected = mode == selectedMode
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(27.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isSelected) Color(0xFF111827) else Color(0xAA1F2937))
                            .border(
                                width = if (isSelected) 1.dp else 0.dp,
                                color = if (isSelected) CabAmber else Color.Transparent,
                                shape = RoundedCornerShape(6.dp),
                            )
                            .clickable { onSelectMode(mode) }
                            .testTag("prnd_${mode.code.lowercase()}_button"),
                    ) {
                        Text(
                            text = mode.code,
                            color = when {
                                isSelected && mode == AutoDriveMode.REVERSE -> CabRed
                                isSelected -> CabAmber
                                else -> Color.White
                            },
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ManualGearShifter(
    gear: Int,
    onShiftUp: () -> Unit,
    onShiftDown: () -> Unit,
) {
    val gearText = when (gear) {
        -1 -> "R"
        0 -> "N"
        else -> gear.toString()
    }
    Surface(
        color = CabDarkBg,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .width(74.dp)
            .border(1.5.dp, Color(0xFF94A3B8), RoundedCornerShape(14.dp))
            .padding(6.dp)
            .testTag("manual_shifter"),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Surface(
                onClick = onShiftUp,
                color = Color(0xFF27313B),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .testTag("shift_up_button"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("+", color = CabGreen, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
            Text(
                text = gearText,
                color = if (gear == -1) CabRed else CabAmber,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
            )
            Surface(
                onClick = onShiftDown,
                color = Color(0xFF27313B),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .testTag("shift_down_button"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("-", color = CabRed, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun MetallicBrakePedal(
    onBrake: (Float) -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .size(width = 76.dp, height = 68.dp)
            .scale(if (pressed) 0.94f else 1f)
            .testTag("brake_pedal")
            .semantics { contentDescription = "Pedal de Freio" }
            .pointerInteropFilter { ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN,
                    MotionEvent.ACTION_POINTER_DOWN,
                    MotionEvent.ACTION_MOVE -> {
                        if (!pressed) {
                            pressed = true
                            onBrake(1f)
                        }
                    }
                    MotionEvent.ACTION_UP,
                    MotionEvent.ACTION_POINTER_UP,
                    MotionEvent.ACTION_CANCEL -> {
                        pressed = false
                        onBrake(0f)
                    }
                }
                true
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawRoundRect(
                color = Color(0x77000000),
                topLeft = Offset(2f, 4f),
                size = Size(w - 2f, h - 2f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(12.dp.toPx(), 12.dp.toPx()),
            )
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = if (pressed) listOf(Color(0xFF9CA3AF), Color(0xFF4B5563))
                    else listOf(Color(0xFFE5E7EB), Color(0xFF9CA3AF)),
                ),
                topLeft = Offset(0f, if (pressed) 3f else 0f),
                size = Size(w - 3f, h - 5f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(12.dp.toPx(), 12.dp.toPx()),
            )
            drawRoundRect(
                color = if (pressed) CabRed else Color(0xFF475569),
                topLeft = Offset(0f, if (pressed) 3f else 0f),
                size = Size(w - 3f, h - 5f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(12.dp.toPx(), 12.dp.toPx()),
                style = Stroke(width = if (pressed) 3f else 1.8f),
            )

            // Furos emborrachados 4x2 no pedal de freio
            val yOffset = if (pressed) 3f else 0f
            for (row in 0..1) {
                for (col in 0..3) {
                    val hx = w * (0.19f + col * 0.20f)
                    val hy = h * (0.31f + row * 0.34f) + yOffset
                    drawCircle(color = Color(0xFF1F2937), radius = 4.6.dp.toPx(), center = Offset(hx, hy))
                }
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun MetallicThrottlePedal(
    onThrottle: (Float) -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .size(width = 58.dp, height = 108.dp)
            .scale(if (pressed) 0.95f else 1f)
            .testTag("throttle_pedal")
            .semantics { contentDescription = "Pedal do Acelerador" }
            .pointerInteropFilter { ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN,
                    MotionEvent.ACTION_POINTER_DOWN,
                    MotionEvent.ACTION_MOVE -> {
                        if (!pressed) {
                            pressed = true
                            onThrottle(1f)
                        }
                    }
                    MotionEvent.ACTION_UP,
                    MotionEvent.ACTION_POINTER_UP,
                    MotionEvent.ACTION_CANCEL -> {
                        pressed = false
                        onThrottle(0f)
                    }
                }
                true
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val yOffset = if (pressed) 4f else 0f
            drawRoundRect(
                color = Color(0x77000000),
                topLeft = Offset(2f, 5f),
                size = Size(w - 2f, h - 3f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(12.dp.toPx(), 12.dp.toPx()),
            )
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = if (pressed) listOf(Color(0xFF9CA3AF), Color(0xFF4B5563))
                    else listOf(Color(0xFFF3F4F6), Color(0xFF9CA3AF)),
                ),
                topLeft = Offset(0f, yOffset),
                size = Size(w - 3f, h - 5f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(12.dp.toPx(), 12.dp.toPx()),
            )
            drawRoundRect(
                color = if (pressed) CabGreen else Color(0xFF475569),
                topLeft = Offset(0f, yOffset),
                size = Size(w - 3f, h - 5f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(12.dp.toPx(), 12.dp.toPx()),
                style = Stroke(width = if (pressed) 3f else 1.8f),
            )

            // 2x2 furos superiores no acelerador
            for (row in 0..1) {
                for (col in 0..1) {
                    val hx = w * (0.33f + col * 0.34f)
                    val hy = h * (0.19f + row * 0.17f) + yOffset
                    drawCircle(color = Color(0xFF1F2937), radius = 4.4.dp.toPx(), center = Offset(hx, hy))
                }
            }

            // Rasgos antiderrapantes inferiores
            drawLine(
                color = Color(0xFF1F2937),
                start = Offset(w * 0.30f, h * 0.62f + yOffset),
                end = Offset(w * 0.68f, h * 0.78f + yOffset),
                strokeWidth = 5.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}
