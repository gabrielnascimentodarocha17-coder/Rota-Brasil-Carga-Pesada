package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.graphics.toColorInt
import com.example.data.db.TruckEntity
import com.example.sim.TruckCategory
import com.example.ui.GameUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkshopCustomizationScreen(
    state: GameUiState,
    onSelectTruck: (TruckEntity) -> Unit,
    onBuyOrFinance: (TruckEntity, Boolean) -> Unit,
    onSaveCustomization: (TruckEntity) -> Unit,
    onRepairTruck: (TruckEntity) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val activeTruck = state.activeTruck
    var draftTruck by remember(activeTruck?.id, activeTruck) { mutableStateOf(activeTruck) }
    val scroll = rememberScrollState()

    val paintSwatches = listOf(
        "#1D4ED8" to "Azul BR",
        "#DC2626" to "Vermelho Scania",
        "#047857" to "Verde Rodovia",
        "#D97706" to "Âmbar Estrada",
        "#E2E8F0" to "Branco Gelo",
        "#18181B" to "Preto Fosco",
    )
    val curtainSwatches = listOf(
        "#991B1B" to "Cortina Bordô",
        "#1E3A8A" to "Cortina Azul Marinho",
        "#065F46" to "Cortina Verde Musgo",
        "#D97706" to "Cortina Âmbar",
        "#18181B" to "Cortina Preta",
        "#F8FAFC" to "Cortina Branca",
    )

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
            IconButton(onClick = onBack, modifier = Modifier.testTag("workshop_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
            }
            Column {
                Text("Oficina & Concessionária", style = MaterialTheme.typography.headlineMedium)
                Text("Caixa: R$ ${state.profile.moneyBrl}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
            }
        }

        // Frota e Concessionária
        Text("Caminhões (3/4, Toco, Truck, Cavalos)", style = MaterialTheme.typography.titleLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(state.trucks, key = { it.id }) { truck ->
                val cat = runCatching { TruckCategory.valueOf(truck.categoryName) }.getOrDefault(TruckCategory.TOCO)
                val isSelected = truck.id == state.profile.activeTruckId
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.width(260.dp),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(truck.modelName, style = MaterialTheme.typography.titleMedium)
                        Text("${cat.displayName} • ${cat.horsepower} cv • ${cat.gearCount} marchas", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (truck.isOwned) {
                            Text(
                                text = if (truck.isEmployerTruck) "Caminhão do Patrão" else if (truck.isFinanced) "Financiado" else "Quitado (Próprio)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                            Button(
                                onClick = { onSelectTruck(truck) },
                                enabled = !isSelected,
                                modifier = Modifier.fillMaxWidth().height(44.dp),
                            ) {
                                Text(if (isSelected) "SELECIONADO" else "USAR ESTE")
                            }
                        } else {
                            Text("À vista: R$ ${cat.basePrice}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { onBuyOrFinance(truck, true) },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("Financiar")
                                }
                                Button(
                                    onClick = { onBuyOrFinance(truck, false) },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("Comprar")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Manutenção & Customização do caminhão ativo
        draftTruck?.let { truck ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Manutenção Mecânica (${truck.modelName})", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Motor: ${truck.engineHealth.toInt()}% • Pneus: ${truck.tireHealth.toInt()}% • Suspensão: ${truck.suspensionHealth.toInt()}%",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = { onRepairTruck(truck) },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("repair_truck_button"),
                    ) {
                        Icon(Icons.Default.Build, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("REVISÃO COMPLETA (R$ 480)")
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Customização Estilo Brasileiro", style = MaterialTheme.typography.titleLarge)

                    Text("Pintura da Cabine", style = MaterialTheme.typography.titleMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        paintSwatches.forEach { (hex, label) ->
                            val selected = truck.paintHex.equals(hex, ignoreCase = true)
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex.toColorInt()))
                                    .border(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                        shape = CircleShape,
                                    )
                                    .semantics { contentDescription = label }
                                    .testTag("paint_swatch_$hex")
                                    .clickable { draftTruck = truck.copy(paintHex = hex) },
                            ) {
                                if (selected) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }

                    Text("Cor da Cortina da Cabine", style = MaterialTheme.typography.titleMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        curtainSwatches.forEach { (hex, label) ->
                            val selected = truck.curtainColorHex.equals(hex, ignoreCase = true)
                            val checkTint = if (hex.equals("#18181B", ignoreCase = true) || hex.equals("#1E3A8A", ignoreCase = true) || hex.equals("#991B1B", ignoreCase = true) || hex.equals("#065F46", ignoreCase = true)) {
                                Color.White
                            } else {
                                Color.Black
                            }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex.toColorInt()))
                                    .border(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                        shape = CircleShape,
                                    )
                                    .semantics { contentDescription = label }
                                    .testTag("curtain_swatch_$hex")
                                    .clickable { draftTruck = truck.copy(curtainColorHex = hex) },
                            ) {
                                if (selected) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = checkTint, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = truck.lameiroText,
                        onValueChange = { draftTruck = truck.copy(lameiroText = it.take(28)) },
                        label = { Text("Frase do Lameiro Traseiro") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    OutlinedTextField(
                        value = truck.windshieldSticker,
                        onValueChange = { draftTruck = truck.copy(windshieldSticker = it.take(28)) },
                        label = { Text("Adesivo do Para-brisa") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    CustomToggleRow("Rodoar nos Pneus (menor desgaste)", truck.hasRodoar) {
                        draftTruck = truck.copy(hasRodoar = it)
                    }
                    CustomToggleRow("Tanque Cromado", truck.hasChromeTank) {
                        draftTruck = truck.copy(hasChromeTank = it)
                    }
                    CustomToggleRow("Escapamento Direcionado (ronco grave)", truck.hasDirectedExhaust) {
                        draftTruck = truck.copy(hasDirectedExhaust = it)
                    }
                    CustomToggleRow("Quebra-Mato Frontal", truck.hasBullbar) {
                        draftTruck = truck.copy(hasBullbar = it)
                    }
                    CustomToggleRow("Faróis de Milha no Teto", truck.hasAuxLights) {
                        draftTruck = truck.copy(hasAuxLights = it)
                    }
                    CustomToggleRow("Antenas PX Duplas", truck.hasPxAntenna) {
                        draftTruck = truck.copy(hasPxAntenna = it)
                    }
                    CustomToggleRow("Ventilador Interno na Cabine", truck.hasCabFan) {
                        draftTruck = truck.copy(hasCabFan = it)
                    }
                    CustomToggleRow("GPS Fixado no Painel", truck.hasDashGps) {
                        draftTruck = truck.copy(hasDashGps = it)
                    }
                    CustomToggleRow("Copo Térmico no Painel", truck.hasThermalCup) {
                        draftTruck = truck.copy(hasThermalCup = it)
                    }

                    Button(
                        onClick = { onSaveCustomization(truck) },
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("save_custom_button"),
                    ) {
                        Text("APLICAR NO CAMINHÃO 3D", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomToggleRow(label: String, checked: Boolean, onChanged: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChanged)
    }
}
