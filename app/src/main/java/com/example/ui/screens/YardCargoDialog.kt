package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Warehouse
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.sim.FreightOffer
import com.example.world.BrazilMapCatalog

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun YardCargoSelectionDialog(
    companyCityId: String,
    activeTruckLabel: String,
    offers: List<FreightOffer>,
    onSelectOffer: (FreightOffer) -> Unit,
    onDismiss: () -> Unit,
) {
    val originCity = BrazilMapCatalog.cityById(companyCityId)
    val yard = BrazilMapCatalog.yardByCityId(companyCityId)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = Color(0xFF0E151B),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .testTag("yard_cargo_dialog"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Surface(
                            color = Color(0xFF0EA5E9).copy(alpha = 0.18f),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Icon(
                                Icons.Default.Warehouse,
                                contentDescription = "Pátio da Empresa",
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.padding(9.dp).size(22.dp),
                            )
                        }
                        Column {
                            Text(
                                text = yard.companyName,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Doca de Carregamento • ${originCity.name}/${originCity.stateCode} (${originCity.regionName}) • $activeTruckLabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF94A3B8),
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).testTag("close_yard_cargo_dialog"),
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Fechar doca", tint = Color.White)
                    }
                }

                Text(
                    text = "Escolha uma carga disponível nesta empresa para carregar seu caminhão:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFCBD5E1),
                )

                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(offers, key = { it.id }) { offer ->
                        val dest = BrazilMapCatalog.cityById(offer.destCityId)
                        val destYard = BrazilMapCatalog.yardByCityId(offer.destCityId)
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF17212B)),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${originCity.name}/${originCity.stateCode} → ${dest.name}/${dest.stateCode}",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = "Entrega: ${destYard.companyName}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFF94A3B8),
                                        )
                                    }
                                    Surface(
                                        color = Color(0xFF14532D),
                                        shape = RoundedCornerShape(8.dp),
                                    ) {
                                        Text(
                                            text = "R$ ${offer.rewardBrl}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = Color(0xFF4ADE80),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        )
                                    }
                                }

                                Text(
                                    text = "${offer.cargoName} • ${offer.trailerType.displayName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color(0xFF38BDF8),
                                )

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    YardTagChip("${offer.distanceKm.toInt()} km")
                                    YardTagChip("${(offer.cargoWeightKg / 1000f).toInt()}t")
                                    YardTagChip(offer.nfeNumber)
                                    YardTagChip(dest.biome.displayName)
                                    if (offer.isOverweightRisk) {
                                        YardTagChip("Risco Balança", highlightColor = Color(0xFFF59E0B))
                                    }
                                }

                                Text(
                                    text = "Trecho: ${offer.iconicRouteTag}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF94A3B8),
                                )

                                Button(
                                    onClick = { onSelectOffer(offer) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("yard_accept_freight_${offer.id}"),
                                ) {
                                    Icon(Icons.Default.LocalShipping, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("CARREGAR CAMINHÃO PARA ${dest.stateCode}", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun YardTagChip(text: String, highlightColor: Color? = null) {
    Surface(
        color = (highlightColor ?: Color(0xFF334155)).copy(alpha = 0.25f),
        shape = RoundedCornerShape(6.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = highlightColor ?: Color(0xFFE2E8F0),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}
