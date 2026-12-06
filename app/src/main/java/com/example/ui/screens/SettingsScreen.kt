package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.prefs.GameSettings
import com.example.sim.ControlMode
import com.example.sim.DrawDistance
import com.example.sim.TransmissionMode
import com.example.world.AssetEcosystemCatalog

@Composable
fun SettingsScreen(
    settings: GameSettings,
    hasGamepadConnected: Boolean,
    onUpdateSettings: ((GameSettings) -> GameSettings) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val scroll = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(scroll)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
            }
            Text("Gráficos, Controles & Áudio", style = MaterialTheme.typography.headlineMedium)
        }

        // Controles & Câmbio
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(16.dp)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Direção e Câmbio", style = MaterialTheme.typography.titleLarge)
                Text(
                    if (hasGamepadConnected) "Controle Bluetooth/USB OTG detectado!" else "Selecione o método de direção preferido:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ControlMode.entries.take(2).forEach { mode ->
                        FilterChip(
                            selected = settings.controlMode == mode,
                            onClick = { onUpdateSettings { it.copy(controlMode = mode) } },
                            label = { Text(mode.label) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ControlMode.entries.drop(2).forEach { mode ->
                        FilterChip(
                            selected = settings.controlMode == mode,
                            onClick = { onUpdateSettings { it.copy(controlMode = mode) } },
                            label = { Text(mode.label) },
                        )
                    }
                }

                Text("Transmissão", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TransmissionMode.entries.forEach { tr ->
                        FilterChip(
                            selected = settings.transmissionMode == tr,
                            onClick = { onUpdateSettings { it.copy(transmissionMode = tr) } },
                            label = { Text(tr.label) },
                        )
                    }
                }
            }
        }

        // Gráficos e Economia Térmica
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(16.dp)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Gráficos 3D & Desempenho", style = MaterialTheme.typography.titleLarge)

                Text("Distância de Visão", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DrawDistance.entries.forEach { dd ->
                        FilterChip(
                            selected = settings.drawDistance == dd,
                            onClick = { onUpdateSettings { it.copy(drawDistance = dd) } },
                            label = { Text(dd.label) },
                        )
                    }
                }

                Text("Trava de FPS", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(30, 60, 120).forEach { fps ->
                        FilterChip(
                            selected = settings.targetFps == fps,
                            onClick = { onUpdateSettings { it.copy(targetFps = fps) } },
                            label = { Text("$fps FPS") },
                        )
                    }
                }

                SettingSwitch("Sombras Dinâmicas", settings.shadowsEnabled) { v ->
                    onUpdateSettings { it.copy(shadowsEnabled = v) }
                }
                SettingSwitch("Retrovisores em Tempo Real", settings.realtimeMirrors) { v ->
                    onUpdateSettings { it.copy(realtimeMirrors = v) }
                }
                SettingSwitch("Modo Economia (Viagens Longas sem Esquentar)", settings.ecoMode) { v ->
                    onUpdateSettings { it.copy(ecoMode = v) }
                }

                Text("Densidade de Tráfego IA: ${(settings.trafficDensity * 100).toInt()}%")
                Slider(
                    value = settings.trafficDensity,
                    onValueChange = { v -> onUpdateSettings { it.copy(trafficDensity = v) } },
                )
            }
        }

        // Mixer de Áudio
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(16.dp)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Mixer de Áudio da Cabine & Menus", style = MaterialTheme.typography.titleLarge)
                Text("Motor Diesel & Turbo: ${(settings.engineVolume * 100).toInt()}%")
                Slider(
                    value = settings.engineVolume,
                    onValueChange = { v -> onUpdateSettings { it.copy(engineVolume = v) } },
                    modifier = Modifier.testTag("slider_engine_volume"),
                )
                Text("Efeitos (Cabine, Freio a Ar, Carreta, Pista & Botões): ${(settings.effectsVolume * 100).toInt()}%")
                Slider(
                    value = settings.effectsVolume,
                    onValueChange = { v -> onUpdateSettings { it.copy(effectsVolume = v) } },
                    modifier = Modifier.testTag("slider_effects_volume"),
                )
                Text("Rádio PX (Canal ${settings.pxChannel}) & Clima: ${(settings.radioVolume * 100).toInt()}%")
                Slider(
                    value = settings.radioVolume,
                    onValueChange = { v -> onUpdateSettings { it.copy(radioVolume = v) } },
                    modifier = Modifier.testTag("slider_radio_volume"),
                )
                Text("Player MP3 Local: ${(settings.mp3Volume * 100).toInt()}%")
                Slider(
                    value = settings.mp3Volume,
                    onValueChange = { v -> onUpdateSettings { it.copy(mp3Volume = v) } },
                    modifier = Modifier.testTag("slider_mp3_volume"),
                )
            }
        }

        // Ecossistema 3D, Texturas PBR, Rigs & Sinalização
        var showEcosystem by remember { mutableStateOf(false) }
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clickable { showEcosystem = !showEcosystem }
                        .testTag("ecosystem_sources_toggle"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Ecossistema 3D, PBR & Animações", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "${AssetEcosystemCatalog.sources.size} plataformas integradas (CC BY 4.0 / CC0 / Domínio Público)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                    Icon(
                        imageVector = if (showEcosystem) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (showEcosystem) "Recolher fontes" else "Expandir fontes",
                    )
                }

                AnimatedVisibility(visible = showEcosystem) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AssetEcosystemCatalog.sources.forEachIndexed { idx, src ->
                            if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = src.platformName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        shape = RoundedCornerShape(8.dp),
                                    ) {
                                        Text(
                                            text = src.licenseLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = "${src.categoryLabel} • ${src.engineIntegration}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = src.inGameRole,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, onChanged: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChanged)
    }
}
