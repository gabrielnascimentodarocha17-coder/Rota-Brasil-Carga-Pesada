package com.example

import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.firebase.CopilotAiViewModel
import com.example.firebase.configureAppCheck
import com.example.sim.ControllerInputHandler
import com.example.ui.AppScreen
import com.example.ui.GameViewModel
import com.example.ui.screens.CompanyManagementScreen
import com.example.ui.screens.CopilotAiDialog
import com.example.ui.screens.DrivingScreen
import com.example.ui.screens.FreightMarketScreen
import com.example.ui.screens.HomeGarageScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WorkshopCustomizationScreen
import com.example.ui.theme.RotaBrasilTheme

class MainActivity : ComponentActivity() {

    private var activeControllerInput: ControllerInputHandler? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // App Check required for Firebase AI Logic calls (Copiloto IA)
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            RotaBrasilTheme {
                RotaBrasilApp(
                    onRegisterController = { activeControllerInput = it },
                )
            }
        }
    }

    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        if (activeControllerInput?.handleGenericMotionEvent(ev) == true) {
            return true
        }
        return super.dispatchGenericMotionEvent(ev)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (event != null && activeControllerInput?.handleKeyEvent(event) == true) {
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if (event != null && activeControllerInput?.handleKeyEvent(event) == true) {
            return true
        }
        return super.onKeyUp(keyCode, event)
    }
}

@Composable
private fun RotaBrasilApp(
    onRegisterController: (ControllerInputHandler?) -> Unit,
) {
    val gameViewModel: GameViewModel = viewModel()
    val copilotViewModel: CopilotAiViewModel = viewModel()

    val uiState by gameViewModel.uiState.collectAsStateWithLifecycle()
    val copilotState by copilotViewModel.uiState.collectAsStateWithLifecycle()

    var showCopilotDialog by remember { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(gameViewModel) {
        onRegisterController(gameViewModel.controllerInput)
        onDispose { onRegisterController(null) }
    }

    DisposableEffect(lifecycleOwner, gameViewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> gameViewModel.audioEngine.onAppResume()
                Lifecycle.Event.ON_PAUSE -> gameViewModel.audioEngine.onAppPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    when (uiState.currentScreen) {
        AppScreen.HOME -> HomeGarageScreen(
            state = uiState,
            onNavigate = { gameViewModel.navigateTo(it) },
            onDriveToCompany = { gameViewModel.driveToCompanyYard() },
            onDismissToast = { gameViewModel.clearToast() },
            onOpenCopilot = { showCopilotDialog = true },
        )
        AppScreen.DRIVING -> DrivingScreen(
            viewModel = gameViewModel,
            state = uiState,
            telemetryFlow = gameViewModel.telemetry,
            onExitToGarage = { gameViewModel.navigateTo(AppScreen.HOME) },
            onOpenCopilot = { showCopilotDialog = true },
        )
        AppScreen.FREIGHTS -> FreightMarketScreen(
            state = uiState,
            onAcceptOffer = { gameViewModel.startWithFreight(it) },
            onRefresh = { gameViewModel.refreshFreightOffers() },
            onBack = { gameViewModel.navigateTo(AppScreen.HOME) },
        )
        AppScreen.WORKSHOP -> WorkshopCustomizationScreen(
            state = uiState,
            onSelectTruck = { gameViewModel.selectActiveTruck(it) },
            onBuyOrFinance = { t, fin -> gameViewModel.buyOrFinanceTruck(t, fin) },
            onSaveCustomization = { gameViewModel.saveTruckCustomization(it) },
            onRepairTruck = { gameViewModel.repairTruckInGarage(it) },
            onBack = { gameViewModel.navigateTo(AppScreen.HOME) },
        )
        AppScreen.COMPANY -> CompanyManagementScreen(
            state = uiState,
            onPayLoan = { gameViewModel.payLoan(it) },
            onOpenCompany = { gameViewModel.openCompany(it) },
            onBuyGarage = { gameViewModel.buyGarage(it) },
            onHireDriver = { n, g, tr -> gameViewModel.hireDriver(n, g, tr) },
            onPayFine = { gameViewModel.payFine(it) },
            onBack = { gameViewModel.navigateTo(AppScreen.HOME) },
        )
        AppScreen.SETTINGS -> SettingsScreen(
            settings = uiState.settings,
            hasGamepadConnected = gameViewModel.controllerInput.hasConnectedController(),
            onUpdateSettings = { gameViewModel.updateSettings(it) },
            onBack = { gameViewModel.navigateTo(AppScreen.HOME) },
        )
    }

    if (showCopilotDialog) {
        val activeTruck = uiState.activeTruck
        val contextSummary = buildString {
            append("Cidade=${uiState.profile.currentCityId}, ")
            append("Saldo=R$${uiState.profile.moneyBrl}, ")
            append("Nível=${uiState.profile.level}, ")
            append("Caminhão=${activeTruck?.modelName ?: "Toco"}, ")
            append("Diesel=${activeTruck?.fuelLiters?.toInt() ?: 0}L/${activeTruck?.fuelCapacity?.toInt() ?: 220}L, ")
            append("Fadiga=${uiState.profile.fatigue.toInt()}%, ")
            if (uiState.currentScreen == AppScreen.DRIVING) {
                val telemetry = gameViewModel.telemetry.value
                append("Rodovia=${telemetry.currentHighwayLabel}, Clima=${telemetry.weather.label}, Vel=${telemetry.speedKmh.toInt()}km/h")
            } else {
                append("Na garagem (${uiState.profile.completedFreights} fretes concluídos)")
            }
        }
        CopilotAiDialog(
            uiState = copilotState,
            contextSummary = contextSummary,
            onAsk = { prompt -> copilotViewModel.askCopilot(prompt, contextSummary) },
            onDismiss = { showCopilotDialog = false },
        )
    }
}
