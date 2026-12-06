package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.db.FineTicketEntity
import com.example.data.db.GarageEntity
import com.example.ui.GameUiState
import com.example.world.CareerMilestones
import kotlin.math.roundToInt

@Composable
fun CompanyManagementScreen(
    state: GameUiState,
    onPayLoan: (Boolean) -> Unit,
    onOpenCompany: (String) -> Unit,
    onBuyGarage: (GarageEntity) -> Unit,
    onHireDriver: (String, GarageEntity, String) -> Unit,
    onPayFine: (FineTicketEntity) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    var companyDraftName by remember { mutableStateOf("Expresso Carga Brasil Ltda") }
    var driverDraftName by remember { mutableStateOf("Carlos Eduardo") }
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
            IconButton(onClick = onBack, modifier = Modifier.testTag("company_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
            }
            Column {
                Text("Transportadora & Finanças", style = MaterialTheme.typography.headlineMedium)
                Text("Caixa: R$ ${state.profile.moneyBrl}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
            }
        }

        // Patentes & Conquistas da Estrada (100% dados reais do Room)
        CareerMilestonesCard(state = state)

        // Financiamento ativo
        if (state.profile.loanRemainingBrl > 0L) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Financiamento de Caminhão", style = MaterialTheme.typography.titleLarge)
                    Text("Saldo devedor: R$ ${state.profile.loanRemainingBrl} • Parcela: R$ ${state.profile.loanInstallmentBrl}")
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = { onPayLoan(false) }, modifier = Modifier.weight(1f)) {
                            Text("Pagar Parcela")
                        }
                        Button(onClick = { onPayLoan(true) }, modifier = Modifier.weight(1f)) {
                            Text("Quitar Tudo")
                        }
                    }
                }
            }
        }

        // Abertura da Transportadora Própria
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(16.dp)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!state.profile.isCompanyOwner) {
                    Text("Abrir Própria Transportadora", style = MaterialTheme.typography.titleLarge)
                    Text("Taxa de registro: R$ 25.000 (requer financiamento quitado).", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(
                        value = companyDraftName,
                        onValueChange = { companyDraftName = it },
                        label = { Text("Nome da Transportadora") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = { onOpenCompany(companyDraftName) },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_company_button"),
                    ) {
                        Text("FUNDAR TRANSPORTADORA (R$ 25.000)")
                    }
                } else {
                    Text(state.profile.companyName, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                    Text("Garagens próprias: ${state.garages.count { it.owned }} • Motoristas contratados: ${state.hiredDrivers.size}")
                    val dailyPassive = state.hiredDrivers.sumOf { it.dailyIncomeBrl }
                    Text("Renda passiva estimada da frota: R$ $dailyPassive / ciclo", color = MaterialTheme.colorScheme.secondary)
                }
            }
        }

        // Garagens pelos estados brasileiros & Contratação
        Text("Garagens nos Estados do Brasil", style = MaterialTheme.typography.titleLarge)
        if (state.profile.isCompanyOwner) {
            OutlinedTextField(
                value = driverDraftName,
                onValueChange = { driverDraftName = it },
                label = { Text("Nome para próximo motorista contratado") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        state.garages.forEach { garage ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), shape = RoundedCornerShape(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${garage.cityName}/${garage.stateCode}", style = MaterialTheme.typography.titleMedium)
                        Text("${garage.regionName} • Capacidade ${garage.capacity} caminhões", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (!garage.owned) {
                        Button(onClick = { onBuyGarage(garage) }) {
                            Text("R$ ${garage.priceBrl / 1000}k")
                        }
                    } else {
                        Button(
                            onClick = { onHireDriver(driverDraftName, garage, "Bruto 24.280 Frota") },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                        ) {
                            Text("Contratar (12k)")
                        }
                    }
                }
            }
        }

        // Multas da PRF & Balanças
        val unpaid = state.fines.filter { !it.paid }
        if (unpaid.isNotEmpty()) {
            Text("Multas Pendentes (PRF / Balança / Radar)", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.error)
            unpaid.forEach { fine ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer), shape = RoundedCornerShape(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(fine.reason, style = MaterialTheme.typography.titleMedium)
                            Text(fine.locationLabel, style = MaterialTheme.typography.bodyMedium)
                        }
                        Button(onClick = { onPayFine(fine) }) {
                            Text("Pagar R$ ${fine.amountBrl}")
                        }
                    }
                }
            }
        }

        // Histórico de Notas Fiscais
        if (state.freightHistory.isNotEmpty()) {
            Text("Últimas Notas Fiscais Entregues", style = MaterialTheme.typography.titleLarge)
            state.freightHistory.take(8).forEach { rec ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(12.dp)) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("${rec.originCityName} → ${rec.destCityName}", style = MaterialTheme.typography.titleMedium)
                        Text("${rec.cargoName} (${rec.nfeNumber}) • Integridade ${rec.integrityPercent}% • +R$ ${rec.rewardBrl}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun CareerMilestonesCard(state: GameUiState) {
    val career = remember(
        state.profile,
        state.trucks,
        state.garages,
        state.hiredDrivers,
        state.freightHistory,
    ) {
        CareerMilestones.evaluate(
            profile = state.profile,
            trucks = state.trucks,
            garages = state.garages,
            hiredDrivers = state.hiredDrivers,
            freightHistory = state.freightHistory,
        )
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().testTag("career_milestones_card"),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.EmojiEvents,
                        contentDescription = "Patente e conquistas",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(22.dp),
                    )
                    Column {
                        Text("Patentes & Conquistas da Estrada", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "Nível ${state.profile.level} • ${career.rankTitle} • ${state.profile.totalKmDriven.roundToInt()} km rodados",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(
                        text = "${career.unlockedCount}/${career.achievements.size} Selos",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            LinearProgressIndicator(
                progress = { career.xpRatio },
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
            )
            Text(
                text = career.nextRankTitle?.let {
                    "XP no nível: ${career.xpInLevel}/${career.xpPerLevel} • Próxima patente: $it"
                } ?: "Patente máxima da rodovia alcançada (${state.profile.xp} XP total)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                career.achievements.forEach { ach ->
                    Surface(
                        color = if (ach.unlocked) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("achievement_item_${ach.id}"),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (ach.unlocked) Icons.Default.CheckCircle else Icons.Default.Lock,
                                contentDescription = if (ach.unlocked) "Conquistado" else "Bloqueado",
                                tint = if (ach.unlocked) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = ach.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = ach.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = ach.progressText,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (ach.unlocked) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
