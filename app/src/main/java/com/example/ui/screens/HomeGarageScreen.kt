package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.AppScreen
import com.example.ui.GameUiState
import com.example.world.BrazilMapCatalog
import com.example.world.CareerMilestones

@Composable
fun HomeGarageScreen(
    state: GameUiState,
    onNavigate: (AppScreen) -> Unit,
    onDriveToCompany: () -> Unit,
    onDismissToast: () -> Unit,
    onOpenCopilot: () -> Unit = {},
) {
    val city = BrazilMapCatalog.cityById(state.profile.currentCityId)
    val activeTruck = state.activeTruck
    val pendingFines = state.fines.count { !it.paid }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(14.dp),
    ) {
        val isLandscapeWide = maxWidth >= 560.dp
        if (isLandscapeWide) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Coluna esquerda: Hero Banner + Status do Motorista
                Column(
                    modifier = Modifier
                        .weight(1.05f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HeroGarageBanner(state = state, cityName = "${city.name}/${city.stateCode} (${city.biome.displayName})", heightDp = 175)
                    DriverFinanceCard(state = state, pendingFines = pendingFines, activeTruckName = activeTruck?.modelName, activeFuelRatio = if (activeTruck != null) activeTruck.fuelLiters / activeTruck.fuelCapacity else 1f)
                }

                // Coluna direita: Toast + Ações principais + Módulos
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    state.statusToast?.let { msg ->
                        ToastBannerCard(msg = msg, onDismiss = onDismissToast)
                    }
                    PrimaryPlayActions(state = state, onNavigate = onNavigate, onDriveToCompany = onDriveToCompany)
                    CopilotActionButton(onOpenCopilot = onOpenCopilot)
                    SecondaryModuleCards(state = state, onNavigate = onNavigate)
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                HeroGarageBanner(state = state, cityName = "${city.name}/${city.stateCode} (${city.biome.displayName})", heightDp = 195)
                state.statusToast?.let { msg -> ToastBannerCard(msg = msg, onDismiss = onDismissToast) }
                DriverFinanceCard(state = state, pendingFines = pendingFines, activeTruckName = activeTruck?.modelName, activeFuelRatio = if (activeTruck != null) activeTruck.fuelLiters / activeTruck.fuelCapacity else 1f)
                PrimaryPlayActions(state = state, onNavigate = onNavigate, onDriveToCompany = onDriveToCompany)
                CopilotActionButton(onOpenCopilot = onOpenCopilot)
                SecondaryModuleCards(state = state, onNavigate = onNavigate)
            }
        }
    }
}

@Composable
private fun HeroGarageBanner(state: GameUiState, cityName: String, heightDp: Int) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .clip(RoundedCornerShape(18.dp)),
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_garage_hero_1795912297402),
            contentDescription = "Caminhão brasileiro na Serra do Rio do Rastro",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0x330F1418), Color(0xEE0F1418)),
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(color = MaterialTheme.colorScheme.primary, shape = RoundedCornerShape(6.dp)) {
                    Text(
                        text = "OFFLINE 3D • BRASIL",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
                Spacer(Modifier.width(8.dp))
                Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f), shape = RoundedCornerShape(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Icon(Icons.Default.Storage, contentDescription = "OBB Status", tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (state.obbReady) "OBB: ${state.obbSectorsTotal} setores" else "Carregando OBB...",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Text("Rota Brasil: Carga Pesada", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(
                "${state.profile.companyName} • Base: $cityName",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ToastBannerCard(msg: String, onDismiss: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        shape = RoundedCornerShape(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(msg, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.weight(1f))
            OutlinedButton(onClick = onDismiss) { Text("OK") }
        }
    }
}

@Composable
private fun DriverFinanceCard(
    state: GameUiState,
    pendingFines: Int,
    activeTruckName: String?,
    activeFuelRatio: Float,
) {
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
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("SALDO EM CAIXA", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("R$ ${state.profile.moneyBrl}", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.secondary)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("NÍVEL ${state.profile.level} • ${state.profile.completedFreights} FRETES", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    Text(activeTruckName ?: "Sem caminhão", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                }
            }

            // Patente & Progresso de XP + Selos da Estrada
            Row(
                modifier = Modifier.fillMaxWidth().testTag("home_career_rank_row"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(
                        text = career.rankTitle.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.EmojiEvents,
                        contentDescription = "Selos conquistados",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = "${career.unlockedCount}/${career.achievements.size} Selos • ${career.xpInLevel}/${career.xpPerLevel} XP",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            LinearProgressIndicator(
                progress = { career.xpRatio },
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).testTag("home_xp_progress"),
            )

            if (state.profile.loanRemainingBrl > 0L) {
                Text(
                    "Financiamento: R$ ${state.profile.loanRemainingBrl} (Parcela R$ ${state.profile.loanInstallmentBrl})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatusBarMeter("Diesel", activeFuelRatio, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                StatusBarMeter("Energia", (100f - state.profile.fatigue) / 100f, MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
                StatusBarMeter("Saciado", (100f - state.profile.hunger) / 100f, MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
            }

            if (pendingFines > 0) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("$pendingFines multa(s) pendente(s) na PRF/Balança.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun PrimaryPlayActions(
    state: GameUiState,
    onNavigate: (AppScreen) -> Unit,
    onDriveToCompany: () -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
            onClick = { onNavigate(AppScreen.DRIVING) },
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1.1f).height(54.dp).testTag("drive_now_button"),
        ) {
            Icon(Icons.Default.PlayArrow, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text(if (state.activeOffer != null) "CONTINUAR ROTA" else "DIRIGIR LIVRE", style = MaterialTheme.typography.labelLarge)
        }

        Button(
            onClick = onDriveToCompany,
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1.15f).height(54.dp).testTag("freights_button"),
        ) {
            Icon(Icons.Default.LocalShipping, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text(if (state.activeOffer != null) "VER ROTA 3D" else "CARREGAR NA EMPRESA", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun CopilotActionButton(onOpenCopilot: () -> Unit) {
    OutlinedButton(
        onClick = onOpenCopilot,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("home_copilot_button"),
    ) {
        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("Copiloto IA • Dicas de Rota e Diesel")
    }
}

@Composable
private fun SecondaryModuleCards(state: GameUiState, onNavigate: (AppScreen) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        MenuTileCard(
            title = "Oficina & Customização BR",
            subtitle = "Lameiro, rodoar, escapamento, compra e financiamento",
            icon = Icons.Default.Build,
            modifier = Modifier.fillMaxWidth().testTag("workshop_button"),
            onClick = { onNavigate(AppScreen.WORKSHOP) },
        )
        MenuTileCard(
            title = "Transportadora & Finanças",
            subtitle = "Garagens nos estados, motoristas IA, multas e NF-e",
            icon = Icons.Default.Business,
            modifier = Modifier.fillMaxWidth().testTag("company_button"),
            onClick = { onNavigate(AppScreen.COMPANY) },
        )
        MenuTileCard(
            title = "Gráficos, Controles & Áudio",
            subtitle = "FPS (${state.settings.targetFps}), Modo Economia, Volante/OTG, Rádio PX",
            icon = Icons.Default.Settings,
            modifier = Modifier.fillMaxWidth().testTag("settings_button"),
            onClick = { onNavigate(AppScreen.SETTINGS) },
        )
    }
}

@Composable
private fun StatusBarMeter(label: String, ratio: Float, color: Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LinearProgressIndicator(
            progress = { ratio.coerceIn(0f, 1f) },
            color = color,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
        )
    }
}

@Composable
private fun MenuTileCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary)
                }
            }
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
