package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Garage
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocalPolice
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material.icons.filled.Toll
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.sim.GpsWaypoint
import com.example.sim.PhysicsTelemetry
import com.example.world.BrazilMapCatalog
import com.example.world.CityUrbanLayout
import com.example.world.RoadStationType
import com.example.world.RoadSurfaceType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class MapPoiCategory(val label: String, val badgeText: String, val color: Color) {
    GARAGE("Garagem", "G", Color(0xFF06B6D4)),
    COMPANY("Empresa / Doca", "E", Color(0xFF10B981)),
    FUEL("Posto", "P", Color(0xFFF59E0B)),
    WORKSHOP("Oficina", "OF", Color(0xFF38BDF8)),
    TOLL("Pedágio", "$", Color(0xFF22C55E)),
    SCALE("Balança", "B", Color(0xFFFB923C)),
    PRF("PRF", "PRF", Color(0xFF3B82F6)),
    HAZARD("Alerta", "!", Color(0xFFEF4444)),
}

private enum class MapPoiFilter(val label: String) {
    ALL("Todos"),
    COMPANIES("Empresas"),
    GARAGES("Garagem"),
    FUEL("Postos"),
    WORKSHOPS("Oficinas"),
    HIGHWAY("Rodovia"),
}

private data class MapPoiItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: MapPoiCategory,
    val worldX: Float,
    val worldZ: Float,
    val focusZoom: Float,
    val isActiveTarget: Boolean = false,
)

private fun MapPoiCategory.icon(): ImageVector = when (this) {
    MapPoiCategory.GARAGE -> Icons.Default.Garage
    MapPoiCategory.COMPANY -> Icons.Default.Business
    MapPoiCategory.FUEL -> Icons.Default.LocalGasStation
    MapPoiCategory.WORKSHOP -> Icons.Default.Build
    MapPoiCategory.TOLL -> Icons.Default.Toll
    MapPoiCategory.SCALE -> Icons.Default.Scale
    MapPoiCategory.PRF -> Icons.Default.LocalPolice
    MapPoiCategory.HAZARD -> Icons.Default.Warning
}

private fun MapPoiCategory.matches(filter: MapPoiFilter): Boolean = when (filter) {
    MapPoiFilter.ALL -> true
    MapPoiFilter.COMPANIES -> this == MapPoiCategory.COMPANY
    MapPoiFilter.GARAGES -> this == MapPoiCategory.GARAGE
    MapPoiFilter.FUEL -> this == MapPoiCategory.FUEL
    MapPoiFilter.WORKSHOPS -> this == MapPoiCategory.WORKSHOP
    MapPoiFilter.HIGHWAY -> this == MapPoiCategory.TOLL || this == MapPoiCategory.SCALE || this == MapPoiCategory.PRF || this == MapPoiCategory.HAZARD
}

@Composable
fun DetailedBrazilMapDialog(
    telemetry: PhysicsTelemetry,
    onSetWaypoint: (label: String, worldX: Float, worldZ: Float) -> Unit,
    onClearWaypoint: () -> Unit,
    onDismiss: () -> Unit,
) {
    val currentCity = remember(telemetry.worldX, telemetry.worldZ) {
        BrazilMapCatalog.nearestCity(telemetry.worldX, telemetry.worldZ)
    }
    val currentLayout = remember(currentCity.id) {
        BrazilMapCatalog.layoutByCityId(currentCity.id)
    }
    val isInCity = remember(telemetry.worldX, telemetry.worldZ, currentLayout) {
        currentLayout.isInsideRing(telemetry.worldX, telemetry.worldZ, marginM = 45f)
    }
    val destCityId = telemetry.activeOffer?.destCityId

    // Câmera inicial focada na cidade atual se próximo, ou visão regional clara sobre o caminhão
    var camWorldX by remember { mutableFloatStateOf(if (isInCity) currentCity.worldX else telemetry.worldX) }
    var camWorldZ by remember { mutableFloatStateOf(if (isInCity) currentCity.worldZ else telemetry.worldZ) }
    var zoomFactor by remember { mutableFloatStateOf(if (isInCity) 88f else 22f) }
    var activeFilter by remember { mutableStateOf(MapPoiFilter.ALL) }
    var selectedPoiId by remember { mutableStateOf<String?>(null) }
    var droppedPin by remember { mutableStateOf<GpsWaypoint?>(null) }

    val allPois = remember(destCityId) {
        buildList {
            BrazilMapCatalog.garageYards.forEach { g ->
                add(
                    MapPoiItem(
                        id = "gar_${g.cityId}",
                        title = g.title,
                        subtitle = "Sua garagem • Pátio e saída na Av. Central",
                        category = MapPoiCategory.GARAGE,
                        worldX = g.centerWorldX,
                        worldZ = g.centerWorldZ,
                        focusZoom = 115f,
                    )
                )
            }
            BrazilMapCatalog.companyYards.forEach { y ->
                val isDest = y.cityId == destCityId
                val sub = when {
                    isDest -> "Destino do frete ativo • Entre no pátio para descarregar"
                    destCityId == null -> "Empresa aberta • Estacione na marcação do pátio para pegar carga"
                    else -> "Empresa de cargas e descarga"
                }
                add(
                    MapPoiItem(
                        id = "emp_${y.cityId}",
                        title = y.companyName,
                        subtitle = sub,
                        category = MapPoiCategory.COMPANY,
                        worldX = y.centerWorldX,
                        worldZ = y.centerWorldZ,
                        focusZoom = 115f,
                        isActiveTarget = isDest,
                    )
                )
            }
            BrazilMapCatalog.stations.forEach { s ->
                val cat = when (s.type) {
                    RoadStationType.POSTO -> MapPoiCategory.FUEL
                    RoadStationType.OFICINA -> MapPoiCategory.WORKSHOP
                    RoadStationType.PEDAGIO -> MapPoiCategory.TOLL
                    RoadStationType.BALANCA -> MapPoiCategory.SCALE
                    RoadStationType.PRF -> MapPoiCategory.PRF
                    RoadStationType.PARE_E_SIGA, RoadStationType.RADAR, RoadStationType.BURACO -> MapPoiCategory.HAZARD
                    RoadStationType.DOCA -> return@forEach // Já representado pelo Pátio da Empresa acima
                }
                val sub = when (s.type) {
                    RoadStationType.POSTO -> "Combustível, descanso e refeição"
                    RoadStationType.OFICINA -> "Reparo de motor, pneus e suspensão"
                    RoadStationType.PEDAGIO -> "Tarifa R$ ${s.tollFeeBrl}"
                    RoadStationType.BALANCA -> "Pesagem de carga • Limite ${s.speedLimitKmh} km/h"
                    RoadStationType.PRF -> "Fiscalização PRF • Limite ${s.speedLimitKmh} km/h"
                    RoadStationType.RADAR -> "Lombada eletrônica • ${s.speedLimitKmh} km/h"
                    RoadStationType.PARE_E_SIGA -> "Obra na pista • Reduza a velocidade"
                    RoadStationType.BURACO -> "Trecho irregular • Cuidado com a suspensão"
                    RoadStationType.DOCA -> ""
                }
                add(
                    MapPoiItem(
                        id = s.id,
                        title = s.title,
                        subtitle = sub,
                        category = cat,
                        worldX = s.worldX,
                        worldZ = s.worldZ,
                        focusZoom = if (s.type == RoadStationType.OFICINA) 110f else 36f,
                    )
                )
            }
        }
    }

    // Ordena POIs próximos da câmera ou do caminhão para fácil exploração
    val nearbyPois = remember(allPois, activeFilter, camWorldX, camWorldZ, telemetry.worldX, telemetry.worldZ) {
        allPois
            .filter { it.category.matches(activeFilter) }
            .sortedBy { poi ->
                val dx = poi.worldX - camWorldX
                val dz = poi.worldZ - camWorldZ
                dx * dx + dz * dz
            }
            .take(36)
    }

    val selectedPoi = remember(selectedPoiId, allPois) {
        selectedPoiId?.let { id -> allPois.firstOrNull { it.id == id } }
    }

    val textMeasurer = rememberTextMeasurer()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = true),
    ) {
        Surface(
            color = Color(0xFF0A1017),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(8.dp)
                .border(1.dp, Color(0xFF334155), RoundedCornerShape(16.dp)),
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val wideLayout = maxWidth >= 560.dp

                val mapPane: @Composable (Modifier) -> Unit = { paneModifier ->
                    Box(modifier = paneModifier.background(Color(0xFF0D151F))) {
                        InteractiveMapCanvas(
                            telemetry = telemetry,
                            camWorldX = camWorldX,
                            camWorldZ = camWorldZ,
                            zoomFactor = zoomFactor,
                            activeFilter = activeFilter,
                            allPois = allPois,
                            selectedPoiId = selectedPoiId,
                            droppedPin = droppedPin,
                            textMeasurer = textMeasurer,
                            onTransform = { panDx, panDz, newZoom ->
                                camWorldX = (camWorldX + panDx).coerceIn(-950f, 1150f)
                                camWorldZ = (camWorldZ + panDz).coerceIn(-1280f, 1450f)
                                zoomFactor = newZoom.coerceIn(1f, 220f)
                            },
                            onSelectPoi = { poi ->
                                selectedPoiId = poi?.id
                                if (poi != null) droppedPin = null
                            },
                            onTapWorldSpot = { wx, wz ->
                                val nearCity = BrazilMapCatalog.nearestCity(wx, wz)
                                val nearLayout = BrazilMapCatalog.layoutByCityId(nearCity.id)
                                val label = if (nearLayout.isInsideRing(wx, wz, 25f)) {
                                    "Ponto em ${nearCity.name}/${nearCity.stateCode}"
                                } else {
                                    val road = BrazilMapCatalog.nearestRoadPoint(wx, wz)
                                    "Ponto perto da ${road.segment.code} (${nearCity.stateCode})"
                                }
                                selectedPoiId = null
                                droppedPin = GpsWaypoint(label, wx, wz)
                            },
                            onLongPressWorldSpot = { wx, wz ->
                                val nearCity = BrazilMapCatalog.nearestCity(wx, wz)
                                val nearLayout = BrazilMapCatalog.layoutByCityId(nearCity.id)
                                val label = if (nearLayout.isInsideRing(wx, wz, 25f)) {
                                    "Ponto em ${nearCity.name}/${nearCity.stateCode}"
                                } else {
                                    val road = BrazilMapCatalog.nearestRoadPoint(wx, wz)
                                    "Ponto perto da ${road.segment.code} (${nearCity.stateCode})"
                                }
                                selectedPoiId = null
                                droppedPin = null
                                onSetWaypoint(label, wx, wz)
                            },
                        )

                        // Cabeçalho flutuante superior esquerdo: Cidade atual & escala
                        Surface(
                            color = Color(0xDD0B1118),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(10.dp)
                                .border(1.dp, Color(0xFF334155), RoundedCornerShape(12.dp)),
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                Text(
                                    text = "${currentCity.name}/${currentCity.stateCode} • ${currentCity.biome.displayName}",
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                val modeLabel = when {
                                    zoomFactor >= 60f -> "Mapa Urbano Detalhado (${zoomFactor.roundToInt()}x)"
                                    zoomFactor >= 12f -> "Visão Regional (${zoomFactor.roundToInt()}x)"
                                    else -> "Mapa do Brasil (${zoomFactor.roundToInt()}x)"
                                }
                                val distCityKm = hypot(currentCity.worldX - telemetry.worldX, currentCity.worldZ - telemetry.worldZ) * 0.012f
                                Text(
                                    text = "$modeLabel • ${if (distCityKm < 1f) "${(distCityKm * 1000f).roundToInt()} m do centro" else "%.1f km do centro".format(distCityKm)}",
                                    color = Color(0xFF94A3B8),
                                    fontSize = 11.sp,
                                )
                            }
                        }

                        // Botões de Zoom (+ / - / Cidade / Caminhão / Brasil) no canto superior direito do mapa
                        Column(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            horizontalAlignment = Alignment.End,
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                MapQuickButton(
                                    icon = Icons.Default.LocationCity,
                                    label = "Minha Cidade",
                                    highlighted = zoomFactor >= 65f,
                                    testTag = "map_focus_city_button",
                                    onClick = {
                                        camWorldX = currentCity.worldX
                                        camWorldZ = currentCity.worldZ
                                        zoomFactor = 92f
                                        selectedPoiId = null
                                    },
                                )
                                MapQuickButton(
                                    icon = Icons.Default.MyLocation,
                                    label = "Caminhão",
                                    highlighted = false,
                                    testTag = "map_focus_truck_button",
                                    onClick = {
                                        camWorldX = telemetry.worldX
                                        camWorldZ = telemetry.worldZ
                                        zoomFactor = if (isInCity) 92f else 28f
                                        selectedPoiId = null
                                    },
                                )
                                MapQuickButton(
                                    icon = Icons.Default.Public,
                                    label = "Brasil",
                                    highlighted = zoomFactor < 2.2f,
                                    testTag = "map_focus_brazil_button",
                                    onClick = {
                                        camWorldX = 90f
                                        camWorldZ = 80f
                                        zoomFactor = 1f
                                        selectedPoiId = null
                                    },
                                )
                            }
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                horizontalAlignment = Alignment.End,
                            ) {
                                MapZoomCircleButton(
                                    icon = Icons.Default.ZoomIn,
                                    description = "Aumentar zoom",
                                    testTag = "map_zoom_in_button",
                                    onClick = { zoomFactor = (zoomFactor * 1.7f).coerceIn(1f, 220f) },
                                )
                                MapZoomCircleButton(
                                    icon = Icons.Default.ZoomOut,
                                    description = "Diminuir zoom",
                                    testTag = "map_zoom_out_button",
                                    onClick = { zoomFactor = (zoomFactor / 1.7f).coerceIn(1f, 220f) },
                                )
                            }
                        }

                        // Card de detalhe do POI selecionado, ponto marcado livre no mapa, rota GPS ativa ou Legenda
                        val activeWp = telemetry.gpsWaypoint
                        if (selectedPoi != null) {
                            val distM = hypot(selectedPoi.worldX - telemetry.worldX, selectedPoi.worldZ - telemetry.worldZ) * 12f
                            val distLabel = if (distM < 1000f) "${distM.roundToInt()} m" else "%.1f km".format(distM / 1000f)
                            val isAlreadyMarked = activeWp != null &&
                                hypot(activeWp.worldX - selectedPoi.worldX, activeWp.worldZ - selectedPoi.worldZ) < 0.25f
                            Surface(
                                color = Color(0xEE0F172A),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(10.dp)
                                    .border(1.5.dp, selectedPoi.category.color, RoundedCornerShape(12.dp)),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(selectedPoi.category.color.copy(alpha = 0.22f))
                                            .border(1.5.dp, selectedPoi.category.color, CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = selectedPoi.category.icon(),
                                            contentDescription = selectedPoi.category.label,
                                            tint = selectedPoi.category.color,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f, fill = false)) {
                                        Text(
                                            text = selectedPoi.title,
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${selectedPoi.category.label} • $distLabel • ${selectedPoi.subtitle}",
                                            color = Color(0xFFCBD5E1),
                                            fontSize = 11.sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Surface(
                                        onClick = {
                                            if (isAlreadyMarked) {
                                                onClearWaypoint()
                                            } else {
                                                onSetWaypoint(selectedPoi.title, selectedPoi.worldX, selectedPoi.worldZ)
                                            }
                                        },
                                        color = if (isAlreadyMarked) Color(0xFF334155) else Color(0xFFF43F5E),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 40.dp)
                                            .testTag("map_mark_gps_button"),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Place,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Text(
                                                text = if (isAlreadyMarked) "Remover GPS" else "Marcar no GPS",
                                                color = Color.White,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                    Surface(
                                        onClick = {
                                            camWorldX = selectedPoi.worldX
                                            camWorldZ = selectedPoi.worldZ
                                            zoomFactor = max(zoomFactor, selectedPoi.focusZoom)
                                        },
                                        color = selectedPoi.category.color,
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.defaultMinSize(minHeight = 40.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text("Focar", color = Color(0xFF0A0F14), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        } else if (droppedPin != null) {
                            val pin = droppedPin!!
                            val distM = hypot(pin.worldX - telemetry.worldX, pin.worldZ - telemetry.worldZ) * 12f
                            val distLabel = if (distM < 1000f) "${distM.roundToInt()} m" else "%.1f km".format(distM / 1000f)
                            Surface(
                                color = Color(0xEE0F172A),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(10.dp)
                                    .border(1.5.dp, Color(0xFFF43F5E), RoundedCornerShape(12.dp)),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Place,
                                        contentDescription = "Ponto selecionado",
                                        tint = Color(0xFFF43F5E),
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f, fill = false)) {
                                        Text(
                                            text = pin.label,
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "Distância até o ponto: $distLabel",
                                            color = Color(0xFFCBD5E1),
                                            fontSize = 11.sp,
                                        )
                                    }
                                    Surface(
                                        onClick = {
                                            onSetWaypoint(pin.label, pin.worldX, pin.worldZ)
                                            droppedPin = null
                                        },
                                        color = Color(0xFFF43F5E),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 40.dp)
                                            .testTag("map_mark_custom_pin_button"),
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text("Marcar no GPS", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    Surface(
                                        onClick = { droppedPin = null },
                                        color = Color(0xFF1E293B),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.defaultMinSize(minHeight = 40.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text("Cancelar", color = Color(0xFFCBD5E1), fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        } else if (activeWp != null) {
                            val distM = telemetry.distanceToWaypointMeters
                            val distLabel = if (distM < 1000f) "${distM.roundToInt()} m" else "%.1f km".format(distM / 1000f)
                            Surface(
                                color = Color(0xEE180D14),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(10.dp)
                                    .border(1.5.dp, Color(0xFFF43F5E), RoundedCornerShape(12.dp)),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Place,
                                        contentDescription = "Rota GPS ativa",
                                        tint = Color(0xFFF43F5E),
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f, fill = false)) {
                                        Text(
                                            text = "GPS: ${activeWp.label}",
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "Faltam $distLabel • Siga a linha rosa no Mini-GPS",
                                            color = Color(0xFFFDA4AF),
                                            fontSize = 10.sp,
                                        )
                                    }
                                    Surface(
                                        onClick = {
                                            camWorldX = activeWp.worldX
                                            camWorldZ = activeWp.worldZ
                                            zoomFactor = max(zoomFactor, 55f)
                                        },
                                        color = Color(0xFF334155),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.defaultMinSize(minHeight = 40.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text("Ver", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    Surface(
                                        onClick = onClearWaypoint,
                                        color = Color(0xFFF43F5E),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 40.dp)
                                            .testTag("map_clear_gps_button"),
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text("Limpar", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        } else {
                            Surface(
                                color = Color(0xCC0B1118),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(10.dp)
                                    .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(10.dp)),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    LegendDot("Garagem", MapPoiCategory.GARAGE.color)
                                    LegendDot("Empresas", MapPoiCategory.COMPANY.color)
                                    LegendDot("Postos", MapPoiCategory.FUEL.color)
                                    LegendDot("Oficinas", MapPoiCategory.WORKSHOP.color)
                                    LegendDot("Pedágio", MapPoiCategory.TOLL.color)
                                    LegendDot("PRF", MapPoiCategory.PRF.color)
                                    Text(
                                        text = "• Toque em qualquer ponto para marcar no GPS",
                                        color = Color(0xFFFDA4AF),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                        }
                    }
                }

                val sidebarPane: @Composable (Modifier) -> Unit = { sideModifier ->
                    Column(
                        modifier = sideModifier
                            .background(Color(0xFF0F1722))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Locais de Interesse",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "Toque para dar zoom no local",
                                    color = Color(0xFF94A3B8),
                                    fontSize = 11.sp,
                                )
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("map_close_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Fechar mapa",
                                    tint = Color.White,
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            MapPoiFilter.entries.forEach { f ->
                                FilterChip(
                                    selected = activeFilter == f,
                                    onClick = { activeFilter = f },
                                    label = { Text(f.label, fontSize = 11.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Color(0xFFF59E0B),
                                        selectedLabelColor = Color(0xFF0A0F14),
                                        containerColor = Color(0xFF1E293B),
                                        labelColor = Color(0xFFE2E8F0),
                                    ),
                                    modifier = Modifier.testTag("map_filter_${f.name.lowercase()}"),
                                )
                            }
                        }

                        HorizontalDivider(color = Color(0xFF1E293B))

                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            contentPadding = PaddingValues(bottom = 4.dp),
                        ) {
                            items(nearbyPois, key = { it.id }) { poi ->
                                val isSel = poi.id == selectedPoiId
                                val distM = hypot(poi.worldX - telemetry.worldX, poi.worldZ - telemetry.worldZ) * 12f
                                val distText = if (distM < 1000f) "${distM.roundToInt()} m" else "%.1f km".format(distM / 1000f)
                                Surface(
                                    onClick = {
                                        selectedPoiId = poi.id
                                        camWorldX = poi.worldX
                                        camWorldZ = poi.worldZ
                                        zoomFactor = max(zoomFactor, poi.focusZoom)
                                    },
                                    color = if (isSel) Color(0xFF1E293B) else Color(0xFF131D2B),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .border(
                                            width = if (isSel || poi.isActiveTarget) 1.4.dp else 1.dp,
                                            color = when {
                                                isSel -> poi.category.color
                                                poi.isActiveTarget -> Color(0xFF10B981)
                                                else -> Color(0xFF233044)
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                        ),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(poi.category.color.copy(alpha = 0.20f))
                                                .border(1.dp, poi.category.color, CircleShape),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = poi.category.icon(),
                                                contentDescription = null,
                                                tint = poi.category.color,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = poi.title,
                                                color = Color.White,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = poi.category.label,
                                                color = poi.category.color,
                                                fontSize = 10.sp,
                                            )
                                        }
                                        Text(
                                            text = distText,
                                            color = Color(0xFFCBD5E1),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (wideLayout) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        mapPane(Modifier.weight(1f).fillMaxHeight())
                        sidebarPane(Modifier.width(268.dp).fillMaxHeight())
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        mapPane(Modifier.weight(1f).fillMaxWidth())
                        sidebarPane(Modifier.height(210.dp).fillMaxWidth())
                    }
                }
            }
        }
    }
}

@Composable
private fun InteractiveMapCanvas(
    telemetry: PhysicsTelemetry,
    camWorldX: Float,
    camWorldZ: Float,
    zoomFactor: Float,
    activeFilter: MapPoiFilter,
    allPois: List<MapPoiItem>,
    selectedPoiId: String?,
    droppedPin: GpsWaypoint?,
    textMeasurer: TextMeasurer,
    onTransform: (panWorldDx: Float, panWorldDz: Float, newZoom: Float) -> Unit,
    onSelectPoi: (MapPoiItem?) -> Unit,
    onTapWorldSpot: (worldX: Float, worldZ: Float) -> Unit,
    onLongPressWorldSpot: (worldX: Float, worldZ: Float) -> Unit,
) {
    val labelStyleCity = remember {
        TextStyle(color = Color(0xFFF8FAFC), fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
    val labelStylePoi = remember {
        TextStyle(color = Color(0xFFE2E8F0), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
    }
    val labelStyleBadge = remember {
        TextStyle(color = Color(0xFF0A0F14), fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
    }
    val labelStyleRoad = remember {
        TextStyle(color = Color(0xFFFDE68A), fontSize = 9.sp, fontWeight = FontWeight.Bold)
    }

    val destCityId = telemetry.activeOffer?.destCityId
    val destCity = remember(destCityId) {
        destCityId?.let { BrazilMapCatalog.cityById(it) }
    }
    val destYard = remember(destCityId) {
        destCityId?.let { BrazilMapCatalog.yardByCityId(it) }
    }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .testTag("map_canvas")
            .pointerInput(camWorldX, camWorldZ, zoomFactor) {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    val baseScale = min(size.width / 1950f, size.height / 2550f).coerceAtLeast(0.08f)
                    val oldPxPerUnit = baseScale * zoomFactor
                    val newZoom = (zoomFactor * zoom).coerceIn(1f, 220f)
                    val newPxPerUnit = baseScale * newZoom

                    val cx = size.width * 0.5f
                    val cy = size.height * 0.5f
                    val focusWx = camWorldX + (centroid.x - cx) / oldPxPerUnit
                    val focusWz = camWorldZ + (centroid.y - cy) / oldPxPerUnit
                    val targetCamX = focusWx - (centroid.x + pan.x - cx) / newPxPerUnit
                    val targetCamZ = focusWz - (centroid.y + pan.y - cy) / newPxPerUnit
                    onTransform(targetCamX - camWorldX, targetCamZ - camWorldZ, newZoom)
                }
            }
            .pointerInput(camWorldX, camWorldZ, zoomFactor, activeFilter, allPois) {
                detectTapGestures(
                    onTap = { tapOffset ->
                        val baseScale = min(size.width / 1950f, size.height / 2550f).coerceAtLeast(0.08f)
                        val pxPerUnit = baseScale * zoomFactor
                        val cx = size.width * 0.5f
                        val cy = size.height * 0.5f
                        val hitRadiusPx = 24.dp.toPx()

                        var hit: MapPoiItem? = null
                        var bestDist = hitRadiusPx
                        for (poi in allPois) {
                            if (!poi.category.matches(activeFilter)) continue
                            val sx = cx + (poi.worldX - camWorldX) * pxPerUnit
                            val sy = cy + (poi.worldZ - camWorldZ) * pxPerUnit
                            val d = hypot(tapOffset.x - sx, tapOffset.y - sy)
                            if (d < bestDist) {
                                bestDist = d
                                hit = poi
                            }
                        }
                        if (hit != null) {
                            onSelectPoi(hit)
                        } else {
                            val tapWx = camWorldX + (tapOffset.x - cx) / pxPerUnit
                            val tapWz = camWorldZ + (tapOffset.y - cy) / pxPerUnit
                            onTapWorldSpot(tapWx, tapWz)
                        }
                    },
                    onLongPress = { tapOffset ->
                        val baseScale = min(size.width / 1950f, size.height / 2550f).coerceAtLeast(0.08f)
                        val pxPerUnit = baseScale * zoomFactor
                        val cx = size.width * 0.5f
                        val cy = size.height * 0.5f
                        val tapWx = camWorldX + (tapOffset.x - cx) / pxPerUnit
                        val tapWz = camWorldZ + (tapOffset.y - cy) / pxPerUnit
                        onLongPressWorldSpot(tapWx, tapWz)
                    },
                )
            },
    ) {
        val baseScale = min(size.width / 1950f, size.height / 2550f).coerceAtLeast(0.08f)
        val pxPerUnit = baseScale * zoomFactor
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f

        fun toScreen(wx: Float, wz: Float): Offset =
            Offset(cx + (wx - camWorldX) * pxPerUnit, cy + (wz - camWorldZ) * pxPerUnit)

        clipRect {
            // 1. Grade cartográfica adaptativa
            val gridStepWorld = when {
                zoomFactor >= 80f -> 4f
                zoomFactor >= 25f -> 15f
                zoomFactor >= 6f -> 60f
                else -> 240f
            }
            val minVisWx = camWorldX - (cx / pxPerUnit) - gridStepWorld
            val maxVisWx = camWorldX + (cx / pxPerUnit) + gridStepWorld
            val minVisWz = camWorldZ - (cy / pxPerUnit) - gridStepWorld
            val maxVisWz = camWorldZ + (cy / pxPerUnit) + gridStepWorld

            var gx = floor(minVisWx / gridStepWorld) * gridStepWorld
            while (gx <= maxVisWx) {
                val xPx = cx + (gx - camWorldX) * pxPerUnit
                drawLine(Color(0xFF162130), Offset(xPx, 0f), Offset(xPx, size.height), strokeWidth = 1f)
                gx += gridStepWorld
            }
            var gz = floor(minVisWz / gridStepWorld) * gridStepWorld
            while (gz <= maxVisWz) {
                val yPx = cy + (gz - camWorldZ) * pxPerUnit
                drawLine(Color(0xFF162130), Offset(0f, yPx), Offset(size.width, yPx), strokeWidth = 1f)
                gz += gridStepWorld
            }

            // 2. Zonas urbanas, quarteirões, ruas, calçadas, garagens e pátios das empresas (quando zoom regional/urbano)
            val showUrbanGrid = pxPerUnit >= 2.0f
            val showBlockDetail = pxPerUnit >= 5.5f
            if (showUrbanGrid) {
                val blockCenters = CityUrbanLayout.BLOCK_CENTERS_M
                val streetAxes = CityUrbanLayout.STREET_AXES_M
                val halfWidths = floatArrayOf(5.0f, 4.5f, 5.6f, 4.5f, 5.0f)
                val ringLim = 112f

                BrazilMapCatalog.cityLayouts.forEach { layout ->
                    val city = layout.city
                    if (city.worldX < minVisWx - 18f || city.worldX > maxVisWx + 18f ||
                        city.worldZ < minVisWz - 18f || city.worldZ > maxVisWz + 18f
                    ) return@forEach

                    // Fundo do perímetro urbano
                    val urbanQuad = Path()
                    val corners = arrayOf(-118f to -118f, 118f to -118f, 118f to 118f, -118f to 118f)
                    corners.forEachIndexed { idx, (lx, lz) ->
                        val (wx, wz) = layout.localToWorld(lx, lz)
                        val pt = toScreen(wx, wz)
                        if (idx == 0) urbanQuad.moveTo(pt.x, pt.y) else urbanQuad.lineTo(pt.x, pt.y)
                    }
                    urbanQuad.close()
                    drawPath(urbanQuad, color = Color(0xFF131E2C))

                    // Quarteirões urbanos (16 blocos, destacando prédios vs garagem vs empresa)
                    if (showBlockDetail) {
                        for (ix in 0..3) {
                            for (iz in 0..3) {
                                val bx = blockCenters[ix]
                                val bz = blockCenters[iz]
                                val halfB = 22.0f
                                val blockColor = when {
                                    ix == 1 && iz == 2 -> Color(0xFF0E3A4A) // Garagem do jogador
                                    ix == 2 && iz == 1 -> if (city.id == destCityId) Color(0xFF103F2E) else Color(0xFF282419) // Empresa
                                    (ix == 1 || ix == 2) && (iz == 1 || iz == 2) -> Color(0xFF1F2B3D) // Centro
                                    else -> Color(0xFF192434)
                                }
                                drawRotatedWorldRect(
                                    toScreen = ::toScreen,
                                    localToWorld = layout::localToWorld,
                                    minLx = bx - halfB,
                                    maxLx = bx + halfB,
                                    minLz = bz - halfB,
                                    maxLz = bz + halfB,
                                    fillColor = blockColor,
                                    strokeColor = Color(0xFF334155),
                                )
                            }
                        }
                    }

                    // Ruas e Anel Viário
                    for (i in streetAxes.indices) {
                        val ax = streetAxes[i]
                        val strokeW = max(2.2f, halfWidths[i] * 2f * (pxPerUnit / 12f))
                        val (nx1, nz1) = layout.localToWorld(ax, -ringLim)
                        val (nx2, nz2) = layout.localToWorld(ax, ringLim)
                        drawLine(Color(0xFF475569), toScreen(nx1, nz1), toScreen(nx2, nz2), strokeWidth = strokeW, cap = StrokeCap.Square)

                        val (ex1, ez1) = layout.localToWorld(-ringLim, ax)
                        val (ex2, ez2) = layout.localToWorld(ringLim, ax)
                        drawLine(Color(0xFF475569), toScreen(ex1, ez1), toScreen(ex2, ez2), strokeWidth = strokeW, cap = StrokeCap.Square)

                        if (ax == 0f && showBlockDetail) {
                            val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                            drawLine(Color(0xFFFACC15), toScreen(nx1, nz1), toScreen(nx2, nz2), strokeWidth = 1.4f, pathEffect = dash)
                            drawLine(Color(0xFFFACC15), toScreen(ex1, ez1), toScreen(ex2, ez2), strokeWidth = 1.4f, pathEffect = dash)
                        }
                    }
                }
            }

            // 3. Pátios de Garagem e Empresas em escala real quando com zoom urbano
            if (showBlockDetail) {
                BrazilMapCatalog.garageYards.forEach { g ->
                    if (g.centerWorldX < minVisWx - 10f || g.centerWorldX > maxVisWx + 10f ||
                        g.centerWorldZ < minVisWz - 10f || g.centerWorldZ > maxVisWz + 10f
                    ) return@forEach
                    val fwdX = sin(g.facingHeadingRad)
                    val fwdZ = cos(g.facingHeadingRad)
                    val rightX = cos(g.facingHeadingRad)
                    val rightZ = -sin(g.facingHeadingRad)
                    val localToWorld: (Float, Float) -> Pair<Float, Float> = { lx, lz ->
                        (g.centerWorldX + (lx * rightX + lz * fwdX) / 12f) to
                            (g.centerWorldZ + (lx * rightZ + lz * fwdZ) / 12f)
                    }
                    drawRotatedWorldRect(
                        toScreen = ::toScreen,
                        localToWorld = localToWorld,
                        minLx = -g.yardHalfWidthM,
                        maxLx = g.yardHalfWidthM,
                        minLz = -g.yardHalfDepthM,
                        maxLz = g.yardHalfDepthM,
                        fillColor = Color(0x4406B6D4),
                        strokeColor = Color(0xFF06B6D4),
                        strokeWidth = 2.2f,
                    )
                    // Rampa do portão até a avenida
                    drawLine(
                        color = Color(0xFF38BDF8),
                        start = toScreen(g.gateWorldX, g.gateWorldZ),
                        end = toScreen(g.roadEntryWorldX, g.roadEntryWorldZ),
                        strokeWidth = max(3f, pxPerUnit * 0.5f),
                        cap = StrokeCap.Round,
                    )
                }

                BrazilMapCatalog.companyYards.forEach { y ->
                    if (y.centerWorldX < minVisWx - 10f || y.centerWorldX > maxVisWx + 10f ||
                        y.centerWorldZ < minVisWz - 10f || y.centerWorldZ > maxVisWz + 10f
                    ) return@forEach
                    val isDest = y.cityId == destCityId
                    val accent = when {
                        isDest -> Color(0xFF10B981)
                        destCityId == null -> Color(0xFF38BDF8)
                        else -> Color(0xFFF59E0B)
                    }
                    val fwdX = sin(y.facingHeadingRad)
                    val fwdZ = cos(y.facingHeadingRad)
                    val rightX = cos(y.facingHeadingRad)
                    val rightZ = -sin(y.facingHeadingRad)
                    val localToWorld: (Float, Float) -> Pair<Float, Float> = { lx, lz ->
                        (y.centerWorldX + (lx * rightX + lz * fwdX) / 12f) to
                            (y.centerWorldZ + (lx * rightZ + lz * fwdZ) / 12f)
                    }
                    drawRotatedWorldRect(
                        toScreen = ::toScreen,
                        localToWorld = localToWorld,
                        minLx = -y.yardHalfWidthM,
                        maxLx = y.yardHalfWidthM,
                        minLz = -y.yardHalfDepthM,
                        maxLz = y.yardHalfDepthM,
                        fillColor = accent.copy(alpha = 0.22f),
                        strokeColor = accent,
                        strokeWidth = 2.2f,
                    )
                    // Vaga de descarga marcada no chão
                    drawRotatedWorldRect(
                        toScreen = ::toScreen,
                        localToWorld = localToWorld,
                        minLx = -y.spotHalfWidthM,
                        maxLx = y.spotHalfWidthM,
                        minLz = y.spotCenterLocalZ - y.spotHalfLengthM,
                        maxLz = y.spotCenterLocalZ + y.spotHalfLengthM,
                        fillColor = accent.copy(alpha = 0.45f),
                        strokeColor = Color(0xFFFACC15),
                        strokeWidth = 1.6f,
                    )
                    drawLine(
                        color = accent,
                        start = toScreen(y.roadEntryWorldX, y.roadEntryWorldZ),
                        end = toScreen(y.gateWorldX, y.gateWorldZ),
                        strokeWidth = max(3f, pxPerUnit * 0.5f),
                        cap = StrokeCap.Round,
                    )
                }
            }

            // 4. Rodovias curvas do Brasil
            val roadStride = if (zoomFactor >= 8f) 1 else 3
            BrazilMapCatalog.highwayCurves.forEach { hc ->
                if (hc.maxX < minVisWx || hc.minX > maxVisWx || hc.maxZ < minVisWz || hc.minZ > maxVisWz) {
                    return@forEach
                }
                val isDirt = hc.segment.surfaceType == RoadSurfaceType.DIRT_ROAD
                val isBridge = hc.segment.surfaceType == RoadSurfaceType.BRIDGE_DECK
                val casingColor = Color(0xFF0F172A)
                val fillColor = when {
                    isDirt -> Color(0xFFD97706)
                    isBridge -> Color(0xFF38BDF8)
                    hc.segment.surfaceType == RoadSurfaceType.DUAL_HIGHWAY -> Color(0xFF64748B)
                    else -> Color(0xFF475569)
                }
                val roadWidthPx = when {
                    pxPerUnit >= 8f -> max(4f, (if (hc.segment.surfaceType == RoadSurfaceType.DUAL_HIGHWAY) 11.2f else 9.2f) * (pxPerUnit / 12f))
                    pxPerUnit >= 2f -> 5.5f
                    else -> 3.2f
                }

                val path = Path()
                var k = 0
                val last = hc.ptsX.size - 1
                var first = true
                while (k <= last) {
                    val p = toScreen(hc.ptsX[k], hc.ptsZ[k])
                    if (first) {
                        path.moveTo(p.x, p.y)
                        first = false
                    } else {
                        path.lineTo(p.x, p.y)
                    }
                    if (k == last) break
                    k = (k + roadStride).coerceAtMost(last)
                }
                drawPath(path, color = casingColor, style = Stroke(width = roadWidthPx + 2.4f, cap = StrokeCap.Round))
                drawPath(path, color = fillColor, style = Stroke(width = roadWidthPx, cap = StrokeCap.Round))

                // Escudo/código da rodovia em zoom médio
                if (zoomFactor in 2.5f..45f) {
                    val midIdx = hc.ptsX.size / 2
                    val mp = toScreen(hc.ptsX[midIdx], hc.ptsZ[midIdx])
                    if (mp.x in 20f..(size.width - 60f) && mp.y in 20f..(size.height - 20f)) {
                        val tm = textMeasurer.measure(hc.segment.code, labelStyleRoad)
                        drawRoundRect(
                            color = Color(0xDD1E293B),
                            topLeft = Offset(mp.x - tm.size.width * 0.5f - 4f, mp.y - tm.size.height * 0.5f - 2f),
                            size = Size(tm.size.width + 8f, tm.size.height + 4f),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(4f, 4f),
                        )
                        drawText(
                            textLayoutResult = tm,
                            topLeft = Offset(mp.x - tm.size.width * 0.5f, mp.y - tm.size.height * 0.5f),
                        )
                    }
                }
            }

            // 5. Linha de rota ativa até o destino do frete
            if (destYard != null) {
                val truckPt = toScreen(telemetry.worldX, telemetry.worldZ)
                val targetPt = toScreen(destYard.dockSpotWorldX, destYard.dockSpotWorldZ)
                drawLine(
                    color = Color(0xFF10B981),
                    start = truckPt,
                    end = targetPt,
                    strokeWidth = 2.6f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f),
                )
            } else if (destCity != null) {
                drawLine(
                    color = Color(0xFFF59E0B),
                    start = toScreen(telemetry.worldX, telemetry.worldZ),
                    end = toScreen(destCity.worldX, destCity.worldZ),
                    strokeWidth = 2.6f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f),
                )
            }

            // 6. Cidades + rótulos com anti-sobreposição
            val placedLabels = ArrayList<Rect>(32)
            BrazilMapCatalog.cities.forEach { city ->
                if (city.worldX < minVisWx - 20f || city.worldX > maxVisWx + 20f ||
                    city.worldZ < minVisWz - 20f || city.worldZ > maxVisWz + 20f
                ) return@forEach

                val pt = toScreen(city.worldX, city.worldZ)
                val isDest = city.id == destCityId
                val dotRadius = if (zoomFactor >= 25f) 4f else 5.2f
                drawCircle(
                    color = if (isDest) Color(0xFF10B981) else Color(0xFFF8FAFC),
                    radius = dotRadius + 1.8f,
                    center = pt,
                )
                drawCircle(
                    color = if (isDest) Color(0xFF065F46) else Color(0xFF0F172A),
                    radius = dotRadius,
                    center = pt,
                )

                val labelOffsetY = if (zoomFactor >= 45f) -18f else 8f
                val cityText = if (zoomFactor >= 6f) "${city.name} (${city.stateCode})" else city.stateCode
                val measured = textMeasurer.measure(cityText, labelStyleCity)
                val lx = pt.x - measured.size.width * 0.5f
                val ly = pt.y + labelOffsetY
                val rect = Rect(lx - 4f, ly - 2f, lx + measured.size.width + 4f, ly + measured.size.height + 2f)
                val overlaps = placedLabels.any { it.overlaps(rect) }
                if (!overlaps && pt.x in -40f..(size.width + 40f) && pt.y in -40f..(size.height + 40f)) {
                    placedLabels.add(rect)
                    drawRoundRect(
                        color = Color(0xCC0A0F17),
                        topLeft = Offset(rect.left, rect.top),
                        size = Size(rect.width, rect.height),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f, 6f),
                    )
                    drawText(measured, topLeft = Offset(lx, ly))
                }
            }

            // 7. Marcadores de Locais de Interesse (Empresas, Garagens, Postos, Oficinas, Pedágios, Balanças, PRF, Alertas)
            val isFilteredSpecific = activeFilter != MapPoiFilter.ALL
            allPois.forEach { poi ->
                if (!poi.category.matches(activeFilter)) return@forEach
                val showMarker = when {
                    poi.isActiveTarget || poi.id == selectedPoiId -> true
                    isFilteredSpecific -> true
                    poi.category == MapPoiCategory.HAZARD -> zoomFactor >= 14f
                    poi.category == MapPoiCategory.FUEL ||
                        poi.category == MapPoiCategory.TOLL ||
                        poi.category == MapPoiCategory.SCALE ||
                        poi.category == MapPoiCategory.PRF -> zoomFactor >= 4.2f
                    poi.category == MapPoiCategory.GARAGE ||
                        poi.category == MapPoiCategory.COMPANY ||
                        poi.category == MapPoiCategory.WORKSHOP -> zoomFactor >= 10f
                    else -> zoomFactor >= 6f
                }
                if (!showMarker) return@forEach
                if (poi.worldX < minVisWx - 10f || poi.worldX > maxVisWx + 10f ||
                    poi.worldZ < minVisWz - 10f || poi.worldZ > maxVisWz + 10f
                ) return@forEach

                val pt = toScreen(poi.worldX, poi.worldZ)
                val isSel = poi.id == selectedPoiId
                val r = when {
                    isSel -> 13f
                    poi.isActiveTarget -> 11.5f
                    zoomFactor >= 40f -> 10.5f
                    else -> 8.5f
                }

                if (isSel || poi.isActiveTarget) {
                    drawCircle(
                        color = poi.category.color.copy(alpha = 0.28f),
                        radius = r + 6f,
                        center = pt,
                    )
                }
                drawCircle(color = Color(0xFF0A0F14), radius = r + 1.8f, center = pt)
                drawCircle(color = poi.category.color, radius = r, center = pt)

                val badge = textMeasurer.measure(poi.category.badgeText, labelStyleBadge)
                drawText(
                    textLayoutResult = badge,
                    topLeft = Offset(pt.x - badge.size.width * 0.5f, pt.y - badge.size.height * 0.5f),
                )

                // Rótulo detalhado dos locais ao dar zoom na cidade ou selecionar filtro/item
                val showPoiLabel = isSel || poi.isActiveTarget || (zoomFactor >= 36f && poi.category != MapPoiCategory.HAZARD)
                if (showPoiLabel) {
                    val shortName = if (poi.title.length > 26) poi.title.take(24) + "…" else poi.title
                    val tm = textMeasurer.measure(shortName, labelStylePoi)
                    val lx = pt.x - tm.size.width * 0.5f
                    val ly = pt.y + r + 3f
                    val rect = Rect(lx - 4f, ly - 1f, lx + tm.size.width + 4f, ly + tm.size.height + 1f)
                    val overlaps = !isSel && !poi.isActiveTarget && placedLabels.any { it.overlaps(rect) }
                    if (!overlaps) {
                        placedLabels.add(rect)
                        drawRoundRect(
                            color = Color(0xD90A0F17),
                            topLeft = Offset(rect.left, rect.top),
                            size = Size(rect.width, rect.height),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(5f, 5f),
                        )
                        drawText(tm, topLeft = Offset(lx, ly))
                    }
                }
            }

            // 8. Rota GPS personalizada marcada pelo jogador (linha rosa + pino GPS) e prévia de toque
            droppedPin?.let { pin ->
                val p = toScreen(pin.worldX, pin.worldZ)
                drawCircle(color = Color(0x44F43F5E), radius = 16f, center = p)
                drawCircle(color = Color.White, radius = 7.5f, center = p, style = Stroke(width = 2.4f))
                drawCircle(color = Color(0xFFF43F5E), radius = 5.5f, center = p)
            }
            telemetry.gpsWaypoint?.let { wp ->
                val truckScreen = toScreen(telemetry.worldX, telemetry.worldZ)
                val wpScreen = toScreen(wp.worldX, wp.worldZ)
                drawLine(
                    color = Color(0xFFF43F5E),
                    start = truckScreen,
                    end = wpScreen,
                    strokeWidth = 3.2f,
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f),
                )
                drawCircle(color = Color(0x55F43F5E), radius = 19f, center = wpScreen)
                drawCircle(color = Color.White, radius = 11f, center = wpScreen)
                drawCircle(color = Color(0xFFF43F5E), radius = 8.5f, center = wpScreen)
                val pinTm = textMeasurer.measure("GPS", labelStyleCity)
                drawRoundRect(
                    color = Color(0xEE881337),
                    topLeft = Offset(wpScreen.x - pinTm.size.width * 0.5f - 5f, wpScreen.y - 28f),
                    size = Size(pinTm.size.width + 10f, pinTm.size.height + 3f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f, 6f),
                )
                drawText(pinTm, topLeft = Offset(wpScreen.x - pinTm.size.width * 0.5f, wpScreen.y - 26f))
            }

            // 9. Caminhão do jogador (seta direcional exata em coordenadas Norte-acima)
            val truckPt = toScreen(telemetry.worldX, telemetry.worldZ)
            val fwdX = sin(telemetry.headingRad)
            val fwdY = cos(telemetry.headingRad)
            val rightX = -cos(telemetry.headingRad)
            val rightY = sin(telemetry.headingRad)

            drawCircle(color = Color(0x4406B6D4), radius = 18f, center = truckPt)
            val arrow = Path().apply {
                moveTo(truckPt.x + fwdX * 13f, truckPt.y + fwdY * 13f)
                lineTo(truckPt.x - fwdX * 8f + rightX * 9f, truckPt.y - fwdY * 8f + rightY * 9f)
                lineTo(truckPt.x - fwdX * 4f, truckPt.y - fwdY * 4f)
                lineTo(truckPt.x - fwdX * 8f - rightX * 9f, truckPt.y - fwdY * 8f - rightY * 9f)
                close()
            }
            drawPath(arrow, color = Color(0xFF0A0F14), style = Stroke(width = 4f))
            drawPath(arrow, color = Color(0xFFF59E0B))
        }
    }
}

private fun DrawScope.drawRotatedWorldRect(
    toScreen: (Float, Float) -> Offset,
    localToWorld: (Float, Float) -> Pair<Float, Float>,
    minLx: Float,
    maxLx: Float,
    minLz: Float,
    maxLz: Float,
    fillColor: Color,
    strokeColor: Color,
    strokeWidth: Float = 1.2f,
) {
    val p0 = localToWorld(minLx, minLz).let { toScreen(it.first, it.second) }
    val p1 = localToWorld(minLx, maxLz).let { toScreen(it.first, it.second) }
    val p2 = localToWorld(maxLx, maxLz).let { toScreen(it.first, it.second) }
    val p3 = localToWorld(maxLx, minLz).let { toScreen(it.first, it.second) }
    val path = Path().apply {
        moveTo(p0.x, p0.y)
        lineTo(p1.x, p1.y)
        lineTo(p2.x, p2.y)
        lineTo(p3.x, p3.y)
        close()
    }
    drawPath(path, color = fillColor)
    drawPath(path, color = strokeColor, style = Stroke(width = strokeWidth))
}

@Composable
private fun MapQuickButton(
    icon: ImageVector,
    label: String,
    highlighted: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        color = if (highlighted) Color(0xFFF59E0B) else Color(0xDD0F172A),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .border(1.dp, if (highlighted) Color(0xFFFBBF24) else Color(0xFF334155), RoundedCornerShape(10.dp))
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (highlighted) Color(0xFF0A0F14) else Color.White,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                color = if (highlighted) Color(0xFF0A0F14) else Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun MapZoomCircleButton(
    icon: ImageVector,
    description: String,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        color = Color(0xDD0F172A),
        shape = CircleShape,
        modifier = Modifier
            .size(48.dp)
            .border(1.dp, Color(0xFF475569), CircleShape)
            .testTag(testTag),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = description,
                tint = Color.White,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(text = label, color = Color(0xFFCBD5E1), fontSize = 10.sp, fontWeight = FontWeight.Medium)
    }
}
