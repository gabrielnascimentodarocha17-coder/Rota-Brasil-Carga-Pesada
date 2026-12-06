package com.example.ui.screens

import android.opengl.GLSurfaceView
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.Surface
import android.view.SurfaceHolder
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLDisplay
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.gl.Truck3DRenderer
import com.example.sim.CameraMode
import com.example.sim.PhotoFilter
import com.example.sim.PhysicsTelemetry
import com.example.sim.TrailerType
import com.example.sim.TruckCategory
import com.example.ui.FreightDeliverySummary
import com.example.ui.GameUiState
import com.example.ui.GameViewModel
import com.example.world.RoadStationType
import kotlinx.coroutines.flow.StateFlow

@Composable
fun DrivingScreen(
    viewModel: GameViewModel,
    state: GameUiState,
    telemetryFlow: StateFlow<PhysicsTelemetry>,
    onExitToGarage: () -> Unit,
    onOpenCopilot: () -> Unit = {},
) {
    BackHandler(onBack = onExitToGarage)

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val renderer = remember {
        Truck3DRenderer(context, viewModel.physicsEngine, viewModel.obbStreamer)
    }
    val glViewRef = remember { java.util.concurrent.atomic.AtomicReference<GLSurfaceView?>(null) }
    var currentCamera by remember { mutableStateOf(CameraMode.CABIN) }
    var showMapDialog by remember { mutableStateOf(false) }
    var showPauseDialog by remember { mutableStateOf(false) }
    var showYardCargoDialog by remember { mutableStateOf(false) }
    var photoStatus by remember { mutableStateOf<String?>(null) }
    var selectedPhotoFilter by remember { mutableStateOf(PhotoFilter.NORMAL) }
    var photoFov by remember { mutableFloatStateOf(62f) }
    var showAuxMirrors by remember { mutableStateOf(true) }

    val mp3Picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
        onResult = { uris -> viewModel.onMp3FilesPicked(uris) },
    )

    // Sincroniza configurações e customizações com o motor OpenGL
    LaunchedEffect(state.settings, state.activeTruck, state.activeOffer, currentCamera, showPauseDialog, selectedPhotoFilter, photoFov, showAuxMirrors) {
        renderer.settings = state.settings
        state.activeTruck?.let { truck ->
            renderer.customization = truck.toCustomization()
            renderer.truckCategory = runCatching { TruckCategory.valueOf(truck.categoryName) }.getOrDefault(TruckCategory.TOCO)
        }
        renderer.trailerType = state.activeOffer?.trailerType ?: TrailerType.NENHUM
        renderer.cameraMode = currentCamera
        renderer.isPaused = showPauseDialog
        renderer.photoFilter = selectedPhotoFilter
        renderer.photoFov = photoFov
        renderer.showAuxMirrors = showAuxMirrors
    }

    LaunchedEffect(state.settings.ecoMode, state.settings.targetFps) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val surface = glViewRef.get()?.holder?.surface
            if (surface != null && surface.isValid) {
                val targetHz = if (state.settings.ecoMode) 30f else state.settings.targetFps.coerceIn(30, 120).toFloat()
                runCatching {
                    surface.setFrameRate(targetHz, Surface.FRAME_RATE_COMPATIBILITY_FIXED_SOURCE)
                }
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glViewRef.get()?.onResume()
                Lifecycle.Event.ON_PAUSE -> {
                    glViewRef.get()?.onPause()
                    viewModel.physicsEngine.steerInput = 0f
                    viewModel.physicsEngine.throttleInput = 0f
                    viewModel.physicsEngine.brakeInput = 0f
                    viewModel.audioEngine.hornPressed = false
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            glViewRef.get()?.onPause()
            glViewRef.set(null)
            renderer.shutdown()
            viewModel.physicsEngine.steerInput = 0f
            viewModel.physicsEngine.throttleInput = 0f
            viewModel.physicsEngine.brakeInput = 0f
            viewModel.audioEngine.hornPressed = false
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        // Motor 3D OpenGL ES 3.0 isolado das recomposições da telemetria
        AndroidView(
            factory = { ctx ->
                GLSurfaceView(ctx).apply {
                    setEGLContextClientVersion(3)
                    setEGLConfigChooser(SafeEglConfigChooser())
                    preserveEGLContextOnPause = true
                    setRenderer(renderer)
                    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                    holder.addCallback(object : SurfaceHolder.Callback {
                        override fun surfaceCreated(h: SurfaceHolder) {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                val targetHz = if (state.settings.ecoMode) 30f else state.settings.targetFps.coerceIn(30, 120).toFloat()
                                runCatching {
                                    h.surface.setFrameRate(targetHz, Surface.FRAME_RATE_COMPATIBILITY_FIXED_SOURCE)
                                }
                            }
                        }
                        override fun surfaceChanged(h: SurfaceHolder, f: Int, w: Int, ht: Int) = Unit
                        override fun surfaceDestroyed(h: SurfaceHolder) = Unit
                    })
                    glViewRef.set(this)
                    if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        onResume()
                    }
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(currentCamera) {
                    if (currentCamera == CameraMode.FREE_ORBIT || currentCamera == CameraMode.PHOTO_MODE) {
                        detectDragGestures { _, drag ->
                            renderer.freeCamOrbitYaw -= drag.x * 0.008f
                            renderer.freeCamOrbitPitch = (renderer.freeCamOrbitPitch + drag.y * 0.006f).coerceIn(-0.15f, 1.15f)
                        }
                    }
                },
        )

        DrivingHudContent(
            viewModel = viewModel,
            state = state,
            telemetryFlow = telemetryFlow,
            currentCamera = currentCamera,
            showMapDialog = showMapDialog,
            showPauseDialog = showPauseDialog,
            showYardCargoDialog = showYardCargoDialog,
            photoStatus = photoStatus,
            selectedPhotoFilter = selectedPhotoFilter,
            photoFov = photoFov,
            showAuxMirrors = showAuxMirrors,
            onCameraChange = { currentCamera = it },
            onShowMapChange = { showMapDialog = it },
            onShowPauseChange = { showPauseDialog = it },
            onShowYardCargoChange = { showYardCargoDialog = it },
            onPhotoStatusChange = { photoStatus = it },
            onSelectPhotoFilter = { selectedPhotoFilter = it },
            onPhotoFovChange = { photoFov = it },
            onToggleAuxMirrors = { showAuxMirrors = it },
            onPickMp3 = { mp3Picker.launch(arrayOf("audio/mpeg", "audio/*")) },
            onCapturePhoto = {
                glViewRef.get()?.queueEvent {
                    renderer.requestPhotoCapture { _, msg ->
                        mainHandler.post { photoStatus = msg }
                    }
                }
            },
            onOpenCopilot = onOpenCopilot,
            onExitToGarage = onExitToGarage,
        )
    }
}

@Composable
private fun DrivingHudContent(
    viewModel: GameViewModel,
    state: GameUiState,
    telemetryFlow: StateFlow<PhysicsTelemetry>,
    currentCamera: CameraMode,
    showMapDialog: Boolean,
    showPauseDialog: Boolean,
    showYardCargoDialog: Boolean,
    photoStatus: String?,
    selectedPhotoFilter: PhotoFilter,
    photoFov: Float,
    showAuxMirrors: Boolean,
    onCameraChange: (CameraMode) -> Unit,
    onShowMapChange: (Boolean) -> Unit,
    onShowPauseChange: (Boolean) -> Unit,
    onShowYardCargoChange: (Boolean) -> Unit,
    onPhotoStatusChange: (String?) -> Unit,
    onSelectPhotoFilter: (PhotoFilter) -> Unit,
    onPhotoFovChange: (Float) -> Unit,
    onToggleAuxMirrors: (Boolean) -> Unit,
    onPickMp3: () -> Unit,
    onCapturePhoto: () -> Unit,
    onOpenCopilot: () -> Unit,
    onExitToGarage: () -> Unit,
) {
    val telemetry by telemetryFlow.collectAsStateWithLifecycle()
    var autoOpenedPickupCityId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(telemetry.canPickCargoAtYard, telemetry.nearbyPickupCityId, telemetry.isOnPickupBay) {
        if (!telemetry.isOnPickupBay) {
            autoOpenedPickupCityId = null
        } else if (telemetry.canPickCargoAtYard && telemetry.nearbyPickupCityId != null && autoOpenedPickupCityId != telemetry.nearbyPickupCityId) {
            autoOpenedPickupCityId = telemetry.nearbyPickupCityId
            onShowYardCargoChange(true)
        }
    }
    val mirrorsActive = state.settings.realtimeMirrors && showAuxMirrors
    val toggleMirrorsAction: () -> Unit = {
        viewModel.playUiClick()
        if (!state.settings.realtimeMirrors) {
            viewModel.updateSettings { it.copy(realtimeMirrors = true) }
            onToggleAuxMirrors(true)
        } else {
            onToggleAuxMirrors(!showAuxMirrors)
        }
    }

    if (currentCamera == CameraMode.PHOTO_MODE) {
        PhotoModeOverlay(
            selectedFilter = selectedPhotoFilter,
            fov = photoFov,
            statusMsg = photoStatus,
            onSelectFilter = {
                viewModel.playUiClick()
                onSelectPhotoFilter(it)
            },
            onFovChange = onPhotoFovChange,
            onCapture = {
                viewModel.playUiClick()
                onCapturePhoto()
            },
            onClose = {
                viewModel.playUiClick()
                onPhotoStatusChange(null)
                onCameraChange(CameraMode.CHASE)
            },
        )
    } else {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            val isLandscapeWide = maxWidth >= 600.dp

            // Topo: Barra limpa estilo simulador + alertas/estações abaixo sem obstruir para-brisa
            Column(
                modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                RealisticTopTelemetryBar(
                    telemetry = telemetry,
                    state = state,
                    currentCamera = currentCamera,
                    onOpenSettingsMenu = {
                        viewModel.playUiClick()
                        onShowPauseChange(true)
                    },
                    onPause = {
                        viewModel.playUiClick()
                        onShowPauseChange(true)
                    },
                    onCycleCamera = {
                        viewModel.playUiClick()
                        val modes = listOf(CameraMode.CABIN, CameraMode.CHASE, CameraMode.FREE_ORBIT)
                        val nextIdx = (modes.indexOf(currentCamera) + 1) % modes.size
                        onCameraChange(modes[nextIdx])
                    },
                    onOpenPhotoMode = {
                        viewModel.playUiClick()
                        onCameraChange(CameraMode.PHOTO_MODE)
                    },
                    onOpenMap = {
                        viewModel.playUiClick()
                        onShowMapChange(true)
                    },
                )

                DrivingTopStatusPill(
                    telemetry = telemetry,
                    pxAlert = state.pxAlert,
                    onClearBanner = { viewModel.physicsEngine.clearBanner() },
                    onClearPx = { viewModel.clearPxAlert() },
                )
            }

            if (telemetry.isWalkingMode) {
                Column(
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DrivingStationActionRow(
                        telemetry = telemetry,
                        onRefuel = { viewModel.refuelAtStation() },
                        onEatRest = { viewModel.restAndEatAtStation() },
                        onRepair = { viewModel.repairAtStation() },
                        onDeliver = { viewModel.deliverActiveFreight() },
                        onOpenYardCargo = {
                            viewModel.playUiClick()
                            onShowYardCargoChange(true)
                        },
                        onToggleHoses = { viewModel.physicsEngine.connectOrDisconnectHoses() },
                        onToggleDoors = {
                            viewModel.playUiClick()
                            viewModel.physicsEngine.toggleDockDoors()
                        },
                    )
                    WalkAroundControlsBar(
                        onMoveForward = { viewModel.physicsEngine.walkForwardInput = it },
                        onTurn = { viewModel.physicsEngine.walkYawDelta = it },
                        onReturnToCab = {
                            viewModel.playUiClick()
                            viewModel.physicsEngine.toggleWalkAroundMode()
                        },
                    )
                }
            } else if (isLandscapeWide) {
                Box(modifier = Modifier.align(Alignment.BottomStart)) {
                    LeftCabControlCluster(
                        telemetry = telemetry,
                        controlMode = state.settings.controlMode,
                        pxChannel = state.settings.pxChannel,
                        onToggleParkingBrake = { viewModel.physicsEngine.toggleParkingBrake() },
                        onToggleHazard = {
                            viewModel.playUiClick()
                            viewModel.physicsEngine.toggleHazard()
                        },
                        onToggleIgnition = { viewModel.physicsEngine.toggleIgnition() },
                        onCycleHeadlights = {
                            viewModel.playUiClick()
                            viewModel.physicsEngine.cycleHeadlights()
                        },
                        onToggleTurnSignal = { dir ->
                            viewModel.playUiClick()
                            viewModel.physicsEngine.toggleTurnSignal(dir)
                        },
                        onHorn = { pressed -> viewModel.audioEngine.hornPressed = pressed },
                        onToggleWipers = {
                            viewModel.playUiClick()
                            viewModel.physicsEngine.toggleWipers()
                        },
                        onToggleDiffLock = {
                            viewModel.playUiClick()
                            viewModel.physicsEngine.toggleDiffLock()
                        },
                        onCyclePxChannel = {
                            viewModel.playUiClick()
                            viewModel.cyclePxChannel()
                        },
                        onSteer = { viewModel.physicsEngine.steerInput = it },
                    )
                }

                Column(
                    modifier = Modifier.align(Alignment.BottomCenter),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    DrivingStationActionRow(
                        telemetry = telemetry,
                        onRefuel = { viewModel.refuelAtStation() },
                        onEatRest = { viewModel.restAndEatAtStation() },
                        onRepair = { viewModel.repairAtStation() },
                        onDeliver = { viewModel.deliverActiveFreight() },
                        onOpenYardCargo = {
                            viewModel.playUiClick()
                            onShowYardCargoChange(true)
                        },
                        onToggleHoses = { viewModel.physicsEngine.connectOrDisconnectHoses() },
                        onToggleDoors = {
                            viewModel.playUiClick()
                            viewModel.physicsEngine.toggleDockDoors()
                        },
                    )
                    BottomCenterInstrumentCluster(
                        telemetry = telemetry,
                        onOpenMap = {
                            viewModel.playUiClick()
                            onShowMapChange(true)
                        },
                        onToggleWalk = {
                            viewModel.playUiClick()
                            viewModel.physicsEngine.toggleWalkAroundMode()
                        },
                        onToggleCouple = { viewModel.physicsEngine.toggleCoupleTrailer() },
                    )
                }

                Box(modifier = Modifier.align(Alignment.BottomEnd)) {
                    RightCabControlCluster(
                        telemetry = telemetry,
                        mirrorsEnabled = mirrorsActive,
                        onSelectAutoDriveMode = { mode ->
                            viewModel.playUiClick()
                            viewModel.physicsEngine.setAutoDriveMode(mode)
                        },
                        onShiftUp = { viewModel.physicsEngine.shiftUp() },
                        onShiftDown = { viewModel.physicsEngine.shiftDown() },
                        onToggleEngineBrake = {
                            viewModel.playUiClick()
                            viewModel.physicsEngine.toggleEngineBrake()
                        },
                        onToggleCruiseControl = {
                            viewModel.playUiClick()
                            viewModel.physicsEngine.toggleCruiseControl()
                        },
                        onToggleAxleLift = {
                            viewModel.playUiClick()
                            viewModel.physicsEngine.toggleAxleLift()
                        },
                        onToggleMirrors = toggleMirrorsAction,
                        onBrake = { viewModel.physicsEngine.brakeInput = it },
                        onThrottle = { viewModel.physicsEngine.throttleInput = it },
                    )
                }
            } else {
                // Layout responsivo em modo retrato: painel central acima dos clusters laterais
                Column(
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DrivingStationActionRow(
                        telemetry = telemetry,
                        onRefuel = { viewModel.refuelAtStation() },
                        onEatRest = { viewModel.restAndEatAtStation() },
                        onRepair = { viewModel.repairAtStation() },
                        onDeliver = { viewModel.deliverActiveFreight() },
                        onOpenYardCargo = {
                            viewModel.playUiClick()
                            onShowYardCargoChange(true)
                        },
                        onToggleHoses = { viewModel.physicsEngine.connectOrDisconnectHoses() },
                        onToggleDoors = {
                            viewModel.playUiClick()
                            viewModel.physicsEngine.toggleDockDoors()
                        },
                    )
                    BottomCenterInstrumentCluster(
                        telemetry = telemetry,
                        onOpenMap = {
                            viewModel.playUiClick()
                            onShowMapChange(true)
                        },
                        onToggleWalk = {
                            viewModel.playUiClick()
                            viewModel.physicsEngine.toggleWalkAroundMode()
                        },
                        onToggleCouple = { viewModel.physicsEngine.toggleCoupleTrailer() },
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        LeftCabControlCluster(
                            telemetry = telemetry,
                            controlMode = state.settings.controlMode,
                            pxChannel = state.settings.pxChannel,
                            onToggleParkingBrake = { viewModel.physicsEngine.toggleParkingBrake() },
                            onToggleHazard = {
                                viewModel.playUiClick()
                                viewModel.physicsEngine.toggleHazard()
                            },
                            onToggleIgnition = { viewModel.physicsEngine.toggleIgnition() },
                            onCycleHeadlights = {
                                viewModel.playUiClick()
                                viewModel.physicsEngine.cycleHeadlights()
                            },
                            onToggleTurnSignal = { dir ->
                                viewModel.playUiClick()
                                viewModel.physicsEngine.toggleTurnSignal(dir)
                            },
                            onHorn = { pressed -> viewModel.audioEngine.hornPressed = pressed },
                            onToggleWipers = {
                                viewModel.playUiClick()
                                viewModel.physicsEngine.toggleWipers()
                            },
                            onToggleDiffLock = {
                                viewModel.playUiClick()
                                viewModel.physicsEngine.toggleDiffLock()
                            },
                            onCyclePxChannel = {
                                viewModel.playUiClick()
                                viewModel.cyclePxChannel()
                            },
                            onSteer = { viewModel.physicsEngine.steerInput = it },
                        )
                        RightCabControlCluster(
                            telemetry = telemetry,
                            mirrorsEnabled = mirrorsActive,
                            onSelectAutoDriveMode = { mode ->
                                viewModel.playUiClick()
                                viewModel.physicsEngine.setAutoDriveMode(mode)
                            },
                            onShiftUp = { viewModel.physicsEngine.shiftUp() },
                            onShiftDown = { viewModel.physicsEngine.shiftDown() },
                            onToggleEngineBrake = {
                                viewModel.playUiClick()
                                viewModel.physicsEngine.toggleEngineBrake()
                            },
                            onToggleCruiseControl = {
                                viewModel.playUiClick()
                                viewModel.physicsEngine.toggleCruiseControl()
                            },
                            onToggleAxleLift = {
                                viewModel.playUiClick()
                                viewModel.physicsEngine.toggleAxleLift()
                            },
                            onToggleMirrors = toggleMirrorsAction,
                            onBrake = { viewModel.physicsEngine.brakeInput = it },
                            onThrottle = { viewModel.physicsEngine.throttleInput = it },
                        )
                    }
                }
            }
        }
    }

    if (telemetry.isTippedOver) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Caminhão Tombado!") },
            text = { Text("Você entrou forte demais na curva e o conjunto tombou. Acionar guincho rodoviário para voltar à pista?") },
            confirmButton = {
                Button(onClick = {
                    viewModel.playUiClick()
                    viewModel.physicsEngine.recoverTippedTruck()
                }) { Text("Chamar Guincho") }
            },
            dismissButton = {
                OutlinedButton(onClick = onExitToGarage) { Text("Voltar à Garagem") }
            },
        )
    }

    if (showMapDialog) {
        DetailedBrazilMapDialog(
            telemetry = telemetry,
            onSetWaypoint = { label, wx, wz ->
                viewModel.playUiClick()
                viewModel.physicsEngine.setGpsWaypoint(label, wx, wz)
            },
            onClearWaypoint = {
                viewModel.playUiClick()
                viewModel.physicsEngine.clearGpsWaypoint()
            },
            onDismiss = {
                viewModel.playUiClick()
                onShowMapChange(false)
            },
        )
    }

    if (showYardCargoDialog) {
        val pickupCityId = telemetry.nearbyPickupCityId
        if (pickupCityId != null && telemetry.activeOffer == null) {
            val yardOffers = remember(pickupCityId, state.activeTruck?.categoryName) {
                viewModel.getOffersForCompanyCity(pickupCityId)
            }
            val truckLabel = state.activeTruck?.modelName ?: "Caminhão"
            YardCargoSelectionDialog(
                companyCityId = pickupCityId,
                activeTruckLabel = truckLabel,
                offers = yardOffers,
                onSelectOffer = { offer ->
                    viewModel.acceptFreightInYard(offer)
                    onShowYardCargoChange(false)
                },
                onDismiss = {
                    viewModel.playUiClick()
                    onShowYardCargoChange(false)
                },
            )
        }
    }

    if (showPauseDialog) {
        PauseCabMenuDialog(
            telemetry = telemetry,
            state = state,
            mirrorsActive = mirrorsActive,
            onToggleMirrors = toggleMirrorsAction,
            onPickMp3 = {
                viewModel.playUiClick()
                onPickMp3()
            },
            onToggleMp3 = {
                viewModel.playUiClick()
                viewModel.audioEngine.toggleMp3PlayPause()
            },
            onNextMp3 = {
                viewModel.playUiClick()
                viewModel.audioEngine.nextMp3Track()
            },
            onOpenCopilot = {
                viewModel.playUiClick()
                onOpenCopilot()
            },
            onContinue = {
                viewModel.playUiClick()
                onShowPauseChange(false)
            },
            onExitToGarage = {
                onShowPauseChange(false)
                onExitToGarage()
            },
        )
    }

    state.lastDeliverySummary?.let { summary ->
        FreightDeliverySummaryDialog(
            summary = summary,
            onDismiss = {
                viewModel.playUiClick()
                viewModel.dismissDeliverySummary()
            },
        )
    }
}

@Composable
private fun FreightDeliverySummaryDialog(
    summary: FreightDeliverySummary,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("delivery_summary_dialog"),
        icon = {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = "Entrega Concluída",
                tint = Color(0xFF16A34A),
                modifier = Modifier.size(36.dp),
            )
        },
        title = {
            Text("Frete Entregue com Sucesso!")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "${summary.cargoName} (${summary.nfeNumber})",
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    "${summary.originCityLabel} → ${summary.destCityLabel}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        SummaryLine("Distância percorrida", "${summary.kmDriven.toInt()} km")
                        SummaryLine("Integridade da carga", "${summary.integrityPercent}%")
                        SummaryLine("Valor bruto do frete", "R$ ${summary.grossRewardBrl}")
                        if (summary.driverShareBrl < summary.grossRewardBrl) {
                            SummaryLine("Comissão do motorista", "R$ ${summary.driverShareBrl}")
                        }
                        if (summary.loanDeductedBrl > 0L) {
                            SummaryLine("Parcela de financiamento", "- R$ ${summary.loanDeductedBrl}")
                        }
                        SummaryLine("Líquido recebido", "R$ ${summary.netEarnedBrl}", highlight = true)
                        SummaryLine("Experiência", "+${summary.xpGained} XP (Nível ${summary.newLevel})")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("dismiss_delivery_summary_button"),
            ) {
                Text("Continuar Rodando")
            }
        },
    )
}

@Composable
private fun SummaryLine(label: String, value: String, highlight: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            value,
            style = if (highlight) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
            color = if (highlight) Color(0xFF16A34A) else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun DrivingTopStatusPill(
    telemetry: PhysicsTelemetry,
    pxAlert: com.example.sim.PxRadioAlert?,
    onClearBanner: () -> Unit,
    onClearPx: () -> Unit,
) {
    val speedCamMeters = telemetry.nearbySpeedCameraMeters
    val isOverRadar = speedCamMeters != null &&
        kotlin.math.abs(telemetry.speedKmh) > telemetry.currentSpeedLimitKmh + 5f

    val distDestBayM = telemetry.distToDestBayMeters.toInt().coerceAtLeast(0)
    val distPickupBayM = telemetry.distToPickupBayMeters.toInt().coerceAtLeast(0)

    // Exibe no máximo UM aviso compacto na faixa superior, evitando empilhar notificações no meio da tela
    when {
        telemetry.rolloverRisk > 0.72f -> {
            CompactHudPill(
                text = "PERIGO DE TOMBAMENTO! Reduza na curva",
                bgColor = MaterialTheme.colorScheme.error,
                textColor = Color.White,
            )
        }
        speedCamMeters != null -> {
            CompactHudPill(
                text = "Radar à frente (${speedCamMeters.toInt()}m) • Limite ${telemetry.currentSpeedLimitKmh} km/h",
                bgColor = if (isOverRadar) MaterialTheme.colorScheme.error else Color(0xCC0F172A),
                textColor = if (isOverRadar) Color.White else Color(0xFFFDE68A),
            )
        }
        telemetry.isBoggedInMud -> {
            CompactHudPill(
                text = "Atoleiro na pista! Use BLOQ para mais tração",
                bgColor = Color(0xCC92400E),
                textColor = Color.White,
            )
        }
        telemetry.activeOffer != null && !telemetry.canDeliverAtDock && telemetry.isInsideDestYard -> {
            val msg = if (telemetry.isParkedOnDestBay) {
                "Na marcação! Pare o caminhão para descarregar"
            } else {
                "Pátio ${telemetry.destYardName ?: "descarga"}: vaga amarela (${distDestBayM}m)"
            }
            CompactHudPill(
                text = msg,
                bgColor = if (telemetry.isParkedOnDestBay) Color(0xDD15803D) else Color(0xDDB45309),
                textColor = Color.White,
            )
        }
        telemetry.activeOffer == null && !telemetry.canPickCargoAtYard && telemetry.isInsidePickupYard && telemetry.nearbyPickupYardName != null -> {
            val msg = if (telemetry.isOnPickupBay) {
                "Na marcação! Pare para ver fretes de ${telemetry.nearbyPickupYardName}"
            } else {
                "Pátio ${telemetry.nearbyPickupYardName}: vaga azul (${distPickupBayM}m)"
            }
            CompactHudPill(
                text = msg,
                bgColor = Color(0xDD0369A1),
                textColor = Color.White,
            )
        }
        telemetry.latestEventBanner != null -> {
            CompactHudPill(
                text = telemetry.latestEventBanner,
                bgColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
                textColor = MaterialTheme.colorScheme.onPrimaryContainer,
                onDismiss = onClearBanner,
                testTag = "event_banner_pill",
            )
        }
        pxAlert != null -> {
            CompactHudPill(
                text = "PX Ch ${pxAlert.channel} [${pxAlert.senderName}]: ${pxAlert.message}",
                bgColor = Color(0xD9182026),
                textColor = Color.White,
                leadingIcon = Icons.Default.Radio,
                onDismiss = onClearPx,
                testTag = "px_alert_pill",
            )
        }
    }
}

@Composable
private fun CompactHudPill(
    text: String,
    bgColor: Color,
    textColor: Color,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onDismiss: (() -> Unit)? = null,
    testTag: String? = null,
) {
    val pillModifier = Modifier
        .widthIn(max = 460.dp)
        .let { if (testTag != null) it.testTag(testTag) else it }

    val rowContent: @Composable () -> Unit = {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(15.dp),
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (onDismiss != null) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Fechar aviso",
                    tint = textColor,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }

    if (onDismiss != null) {
        Surface(
            onClick = onDismiss,
            color = bgColor,
            shape = RoundedCornerShape(10.dp),
            modifier = pillModifier,
            content = rowContent,
        )
    } else {
        Surface(
            color = bgColor,
            shape = RoundedCornerShape(10.dp),
            modifier = pillModifier,
            content = rowContent,
        )
    }
}

@Composable
private fun DrivingStationActionRow(
    telemetry: PhysicsTelemetry,
    onRefuel: () -> Unit,
    onEatRest: () -> Unit,
    onRepair: () -> Unit,
    onDeliver: () -> Unit,
    onOpenYardCargo: () -> Unit,
    onToggleHoses: () -> Unit,
    onToggleDoors: () -> Unit,
) {
    val st = telemetry.nearbyStation
    val hasStationAction = st?.type == RoadStationType.POSTO || st?.type == RoadStationType.OFICINA
    val hasAnyAction = telemetry.canDeliverAtDock ||
        (telemetry.canPickCargoAtYard && telemetry.activeOffer == null) ||
        telemetry.isWalkingMode ||
        hasStationAction
    if (!hasAnyAction) return

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (telemetry.canDeliverAtDock) {
            Button(
                onClick = onDeliver,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("deliver_cargo_button"),
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("ENTREGAR CARGA NA DOCA")
            }
        }
        if (telemetry.canPickCargoAtYard && telemetry.activeOffer == null) {
            Button(
                onClick = onOpenYardCargo,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("pickup_cargo_button"),
            ) {
                Icon(Icons.Default.LocalShipping, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("VER CARGAS DA EMPRESA")
            }
        }
        if (telemetry.isWalkingMode) {
            Button(
                onClick = onToggleHoses,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                Text(if (telemetry.hosesConnected) "Soltar Mangueiras" else "Engatar Mangueiras")
            }
            Button(
                onClick = onToggleDoors,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                Text(if (telemetry.dockDoorsOpen) "Fechar Baú" else "Abrir Baú")
            }
        }
        when (st?.type) {
            RoadStationType.POSTO -> {
                Button(
                    onClick = onRefuel,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) { Text("Abastecer Diesel") }
                Button(
                    onClick = onEatRest,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) { Text("Restaurante / Dormir") }
            }
            RoadStationType.OFICINA -> {
                Button(
                    onClick = onRepair,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) { Text("Revisão Oficina (R$ 650)") }
            }
            else -> Unit
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PauseCabMenuDialog(
    telemetry: PhysicsTelemetry,
    state: GameUiState,
    mirrorsActive: Boolean,
    onToggleMirrors: () -> Unit,
    onPickMp3: () -> Unit,
    onToggleMp3: () -> Unit,
    onNextMp3: () -> Unit,
    onOpenCopilot: () -> Unit,
    onContinue: () -> Unit,
    onExitToGarage: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onContinue,
        title = { Text("Menu Rápido da Cabine & Pausa") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "${telemetry.currentHighwayLabel}\n" +
                        "Clima: ${telemetry.weather.label} (${telemetry.ambientTempC}°C) • Vento ${telemetry.windSpeedKmh.toInt()} km/h\n" +
                        "Pista Molhada: ${(telemetry.wetRoadFactor * 100).toInt()}% • Bioma: ${telemetry.currentBiome.displayName} • OBB: ${telemetry.loadedObbSectors}x",
                    style = MaterialTheme.typography.bodySmall,
                )

                // Player MP3 agrupado no menu de pausa
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            IconButton(onClick = onPickMp3, modifier = Modifier.size(48.dp).testTag("pause_mp3_pick")) {
                                Icon(Icons.Default.MusicNote, contentDescription = "Selecionar MP3")
                            }
                            Text(
                                text = state.mp3TrackTitle,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                            )
                        }
                        Row {
                            IconButton(onClick = onToggleMp3, modifier = Modifier.size(48.dp).testTag("pause_mp3_toggle")) {
                                Icon(
                                    if (state.isMp3Playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (state.isMp3Playing) "Pausar MP3" else "Tocar MP3",
                                )
                            }
                            IconButton(onClick = onNextMp3, modifier = Modifier.size(48.dp).testTag("pause_mp3_next")) {
                                Icon(Icons.Default.SkipNext, contentDescription = "Próxima música")
                            }
                        }
                    }
                }

                // Controles extras agrupados: Copiloto IA & Espelhos
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    FilterChip(
                        selected = false,
                        onClick = onOpenCopilot,
                        leadingIcon = { Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Copiloto IA") },
                    )
                    FilterChip(
                        selected = mirrorsActive,
                        onClick = onToggleMirrors,
                        leadingIcon = { Icon(Icons.Default.Flip, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(if (mirrorsActive) "Espelhos: ON" else "Espelhos: OFF") },
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onContinue, modifier = Modifier.testTag("resume_driving_button")) {
                Text("Continuar Dirigindo")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onExitToGarage, modifier = Modifier.testTag("exit_to_garage_button")) {
                Text("Sair para Garagem")
            }
        },
    )
}

@Composable
private fun WalkAroundControlsBar(
    onMoveForward: (Float) -> Unit,
    onTurn: (Float) -> Unit,
    onReturnToCab: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HoldButton("GIRAR ◀", onHoldChange = { onTurn(if (it) -1f else 0f) })
            HoldButton("ANDAR ▲", onHoldChange = { onMoveForward(if (it) 1f else 0f) })
            HoldButton("GIRAR ▶", onHoldChange = { onTurn(if (it) 1f else 0f) })
        }
        Button(
            onClick = onReturnToCab,
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            modifier = Modifier.height(54.dp),
        ) {
            Text("SUBIR NA CABINE")
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun HoldButton(
    label: String,
    color: Color = Color(0xCC232E36),
    heightDp: Int = 56,
    onHoldChange: (Boolean) -> Unit,
) {
    Surface(
        color = color,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = heightDp.dp)
            .pointerInteropFilter { ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN,
                    MotionEvent.ACTION_POINTER_DOWN,
                    MotionEvent.ACTION_MOVE -> onHoldChange(true)
                    MotionEvent.ACTION_UP,
                    MotionEvent.ACTION_POINTER_UP,
                    MotionEvent.ACTION_CANCEL -> onHoldChange(false)
                }
                true
            },
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 16.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = Color.White)
        }
    }
}

@Composable
private fun PhotoModeOverlay(
    selectedFilter: PhotoFilter,
    fov: Float,
    statusMsg: String?,
    onSelectFilter: (PhotoFilter) -> Unit,
    onFovChange: (Float) -> Unit,
    onCapture: () -> Unit,
    onClose: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp),
    ) {
        Row(
            modifier = Modifier.align(Alignment.TopStart),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(onClick = onClose) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Sair do Modo Foto")
            }
            statusMsg?.let {
                Spacer(Modifier.width(12.dp))
                Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(8.dp)) {
                    Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(10.dp))
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xCC182026)),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PhotoFilter.entries.forEach { f ->
                        FilterChip(selected = selectedFilter == f, onClick = { onSelectFilter(f) }, label = { Text(f.label) })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("FOV ${fov.toInt()}°", color = Color.White)
                    Slider(value = fov, onValueChange = onFovChange, valueRange = 35f..90f, modifier = Modifier.weight(1f))
                    Button(onClick = onCapture, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)) {
                        Icon(Icons.Default.PhotoCamera, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("FOTOGRAFAR")
                    }
                }
            }
        }
    }
}

private class SafeEglConfigChooser : GLSurfaceView.EGLConfigChooser {
    override fun chooseConfig(egl: EGL10, display: EGLDisplay): EGLConfig {
        val candidateSpecs = arrayOf(
            intArrayOf(
                EGL10.EGL_SURFACE_TYPE, EGL10.EGL_WINDOW_BIT,
                EGL10.EGL_RED_SIZE, 8,
                EGL10.EGL_GREEN_SIZE, 8,
                EGL10.EGL_BLUE_SIZE, 8,
                EGL10.EGL_ALPHA_SIZE, 8,
                EGL10.EGL_DEPTH_SIZE, 16,
                EGL10.EGL_STENCIL_SIZE, 0,
                EGL10.EGL_RENDERABLE_TYPE, 0x0040, // EGL_OPENGL_ES3_BIT_KHR
                EGL10.EGL_NONE,
            ),
            intArrayOf(
                EGL10.EGL_SURFACE_TYPE, EGL10.EGL_WINDOW_BIT,
                EGL10.EGL_RED_SIZE, 8,
                EGL10.EGL_GREEN_SIZE, 8,
                EGL10.EGL_BLUE_SIZE, 8,
                EGL10.EGL_ALPHA_SIZE, 8,
                EGL10.EGL_DEPTH_SIZE, 16,
                EGL10.EGL_STENCIL_SIZE, 0,
                EGL10.EGL_RENDERABLE_TYPE, 4, // EGL_OPENGL_ES2_BIT
                EGL10.EGL_NONE,
            ),
            intArrayOf(
                EGL10.EGL_SURFACE_TYPE, EGL10.EGL_WINDOW_BIT,
                EGL10.EGL_RED_SIZE, 5,
                EGL10.EGL_GREEN_SIZE, 6,
                EGL10.EGL_BLUE_SIZE, 5,
                EGL10.EGL_DEPTH_SIZE, 16,
                EGL10.EGL_RENDERABLE_TYPE, 4,
                EGL10.EGL_NONE,
            ),
            intArrayOf(
                EGL10.EGL_SURFACE_TYPE, EGL10.EGL_WINDOW_BIT,
                EGL10.EGL_DEPTH_SIZE, 16,
                EGL10.EGL_NONE,
            ),
        )

        val numConfig = IntArray(1)
        val configs = arrayOfNulls<EGLConfig>(32)
        for (spec in candidateSpecs) {
            if (egl.eglChooseConfig(display, spec, configs, configs.size, numConfig) && numConfig[0] > 0) {
                for (i in 0 until numConfig[0]) {
                    val cfg = configs[i] ?: continue
                    val depth = getAttr(egl, display, cfg, EGL10.EGL_DEPTH_SIZE)
                    if (depth >= 16) return cfg
                }
                configs[0]?.let { return it }
            }
        }
        throw IllegalArgumentException("No suitable EGLConfig found")
    }

    private fun getAttr(egl: EGL10, display: EGLDisplay, config: EGLConfig, attr: Int): Int {
        val value = IntArray(1)
        return if (egl.eglGetConfigAttrib(display, config, attr, value)) value[0] else 0
    }
}


