package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.GameRepository
import com.example.data.db.CareerProfileEntity
import com.example.data.db.FineTicketEntity
import com.example.data.db.FreightRecordEntity
import com.example.data.db.GameDatabase
import com.example.data.db.GarageEntity
import com.example.data.db.HiredDriverEntity
import com.example.data.db.TruckEntity
import com.example.data.prefs.GameSettings
import com.example.data.prefs.GameSettingsStore
import com.example.sim.CameraMode
import com.example.sim.ControlMode
import com.example.sim.ControllerInputHandler
import com.example.sim.DrawDistance
import com.example.sim.FreightOffer
import com.example.sim.PhysicsTelemetry
import com.example.sim.ProceduralAudioEngine
import com.example.sim.PxRadioAlert
import com.example.sim.SoundEffectType
import com.example.sim.TransmissionMode
import com.example.sim.TruckCategory
import com.example.sim.TruckPhysicsEngine
import com.example.world.RoadSurfaceType
import com.example.world.ObbSectorStreamer
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class AppScreen {
    HOME,
    DRIVING,
    FREIGHTS,
    WORKSHOP,
    COMPANY,
    SETTINGS,
}

data class FreightDeliverySummary(
    val cargoName: String,
    val originCityLabel: String,
    val destCityLabel: String,
    val nfeNumber: String,
    val kmDriven: Float,
    val integrityPercent: Int,
    val grossRewardBrl: Long,
    val driverShareBrl: Long,
    val loanDeductedBrl: Long,
    val netEarnedBrl: Long,
    val xpGained: Int,
    val newLevel: Int,
)

data class GameUiState(
    val currentScreen: AppScreen = AppScreen.HOME,
    val profile: CareerProfileEntity = CareerProfileEntity(),
    val trucks: List<TruckEntity> = emptyList(),
    val garages: List<GarageEntity> = emptyList(),
    val hiredDrivers: List<HiredDriverEntity> = emptyList(),
    val fines: List<FineTicketEntity> = emptyList(),
    val freightHistory: List<FreightRecordEntity> = emptyList(),
    val settings: GameSettings = GameSettings(),
    val offers: List<FreightOffer> = emptyList(),
    val activeOffer: FreightOffer? = null,
    val obbReady: Boolean = false,
    val obbName: String = "",
    val obbSectorsTotal: Int = 0,
    val statusToast: String? = null,
    val pxAlert: PxRadioAlert? = null,
    val mp3TrackTitle: String = "Sem música selecionada",
    val isMp3Playing: Boolean = false,
    val lastDeliverySummary: FreightDeliverySummary? = null,
) {
    val activeTruck: TruckEntity?
        get() = trucks.firstOrNull { it.id == profile.activeTruckId } ?: trucks.firstOrNull()
}

class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val db = GameDatabase.getInstance(application)
    private val repository = GameRepository(db.gameDao())
    private val settingsStore = GameSettingsStore(application)

    val obbStreamer = ObbSectorStreamer(application)
    val physicsEngine = TruckPhysicsEngine(obbStreamer)
    val audioEngine = ProceduralAudioEngine(application)
    val controllerInput = ControllerInputHandler(application)

    private val currentScreen = MutableStateFlow(AppScreen.HOME)
    private val activeOffer = MutableStateFlow<FreightOffer?>(null)
    private val offers = MutableStateFlow<List<FreightOffer>>(emptyList())
    private val obbMeta = MutableStateFlow(Triple(false, "", 0))
    private val statusToast = MutableStateFlow<String?>(null)
    private val pxAlert = MutableStateFlow<PxRadioAlert?>(null)
    private val mp3Meta = MutableStateFlow("Sem música selecionada" to false)
    private val deliverySummary = MutableStateFlow<FreightDeliverySummary?>(null)
    private var pxAutoClearJob: kotlinx.coroutines.Job? = null
    private var toastAutoClearJob: kotlinx.coroutines.Job? = null

    private val _telemetry = MutableStateFlow(PhysicsTelemetry())
    val telemetry: StateFlow<PhysicsTelemetry> = _telemetry.asStateFlow()

    val uiState: StateFlow<GameUiState> = combine(
        currentScreen,
        repository.profileFlow,
        repository.trucksFlow,
        repository.garagesFlow,
        repository.hiredDriversFlow,
        repository.finesFlow,
        repository.freightHistoryFlow,
        settingsStore.settingsFlow,
        offers,
        activeOffer,
        obbMeta,
        statusToast,
        pxAlert,
        mp3Meta,
        deliverySummary,
    ) { arr ->
        val screen = arr[0] as AppScreen
        val profile = (arr[1] as CareerProfileEntity?) ?: CareerProfileEntity()
        @Suppress("UNCHECKED_CAST")
        val trucks = arr[2] as List<TruckEntity>
        @Suppress("UNCHECKED_CAST")
        val garages = arr[3] as List<GarageEntity>
        @Suppress("UNCHECKED_CAST")
        val drivers = arr[4] as List<HiredDriverEntity>
        @Suppress("UNCHECKED_CAST")
        val fines = arr[5] as List<FineTicketEntity>
        @Suppress("UNCHECKED_CAST")
        val history = arr[6] as List<FreightRecordEntity>
        val settings = arr[7] as GameSettings
        @Suppress("UNCHECKED_CAST")
        val offerList = arr[8] as List<FreightOffer>
        val currentOffer = arr[9] as FreightOffer?
        @Suppress("UNCHECKED_CAST")
        val obb = arr[10] as Triple<Boolean, String, Int>
        val toast = arr[11] as String?
        val px = arr[12] as PxRadioAlert?
        @Suppress("UNCHECKED_CAST")
        val mp3 = arr[13] as Pair<String, Boolean>
        val summary = arr[14] as FreightDeliverySummary?

        GameUiState(
            currentScreen = screen,
            profile = profile,
            trucks = trucks,
            garages = garages,
            hiredDrivers = drivers,
            fines = fines,
            freightHistory = history,
            settings = settings,
            offers = offerList,
            activeOffer = currentOffer,
            obbReady = obb.first,
            obbName = obb.second,
            obbSectorsTotal = obb.third,
            statusToast = toast,
            pxAlert = px,
            mp3TrackTitle = mp3.first,
            isMp3Playing = mp3.second,
            lastDeliverySummary = summary,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GameUiState())

    init {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.Default) {
            com.example.world.BrazilMapCatalog.cityLayouts
            com.example.world.BrazilMapCatalog.highwayCurves
            com.example.world.BrazilMapCatalog.garageYards
            com.example.world.BrazilMapCatalog.companyYards
            com.example.world.BrazilMapCatalog.stationsAround(0f, 0f, 1f)
        }
        viewModelScope.launch {
            repository.ensureSeeded()
            val earnedPassive = repository.syncPassiveIncome()
            if (earnedPassive > 0L) {
                postStatusToast("Sua frota rendeu R$ $earnedPassive enquanto você esteve fora!")
            }
            val ok = obbStreamer.initializeObb()
            obbMeta.value = Triple(ok, obbStreamer.obbFileName, obbStreamer.totalSectorCount)
            refreshFreightOffers()
        }

        audioEngine.startSynth(viewModelScope)

        physicsEngine.onFineTriggered = { reason, amount, loc ->
            audioEngine.playEffect(SoundEffectType.RADAR_BEEP)
            viewModelScope.launch {
                repository.recordFine(reason, amount, loc)
            }
        }
        physicsEngine.onTollPaid = { amount, _ ->
            audioEngine.playEffect(SoundEffectType.TOLL_CHIME)
            viewModelScope.launch {
                val p = repository.getProfile()
                repository.saveProfile(p.copy(moneyBrl = (p.moneyBrl - amount).coerceAtLeast(0L)))
            }
        }
        physicsEngine.onPxAlert = { alert ->
            postPxAlert(alert)
            audioEngine.triggerPxStaticBurst()
        }
        physicsEngine.onThunderStrike = { intensity ->
            audioEngine.triggerThunder(intensity)
        }
        physicsEngine.onPotholeHit = {
            audioEngine.playEffect(SoundEffectType.POTHOLE_THUD)
        }
        physicsEngine.onTrafficCollision = {
            audioEngine.playEffect(SoundEffectType.POTHOLE_THUD)
            audioEngine.playEffect(SoundEffectType.AIR_BRAKE)
        }

        controllerInput.onGamepadShiftUp = { physicsEngine.shiftUp() }
        controllerInput.onGamepadShiftDown = { physicsEngine.shiftDown() }
        controllerInput.onGamepadHorn = { pressed -> audioEngine.hornPressed = pressed }
        controllerInput.onGamepadHeadlights = { physicsEngine.cycleHeadlights() }

        // Loop leve de sincronização de telemetria, áudio completo (motor + efeitos), OBB streaming e entradas externas
        viewModelScope.launch {
            var lastObbSx = Int.MIN_VALUE
            var lastObbSz = Int.MIN_VALUE
            var prevDriving = false
            var prevEngineRunning = true
            var prevParkingBrake = false
            var prevGear = 1
            var prevTrailerCoupled = false
            var prevHosesConnected = false
            var prevDockDoorsOpen = false
            var prevDiffLock = false
            var prevAxleLift = false
            var prevBrakeHard = false
            var lastSignalTickMs = 0L
            var lastReverseBeepMs = 0L
            while (isActive) {
                if (currentScreen.value == AppScreen.DRIVING) {
                    val st = physicsEngine.state
                    _telemetry.value = st
                    val s = uiState.value.settings
                    audioEngine.isDrivingActive = !st.isWalkingMode && st.engineRunning
                    audioEngine.currentRpm = st.rpm
                    audioEngine.throttleLevel = st.throttleLevel
                    audioEngine.speedKmh = st.speedKmh
                    audioEngine.surfaceIsDirt = (st.currentSurface == RoadSurfaceType.DIRT_ROAD)
                    audioEngine.engineBrakeOn = st.engineBrakeActive
                    audioEngine.directedExhaust = uiState.value.activeTruck?.hasDirectedExhaust == true
                    audioEngine.engineVolume = s.engineVolume
                    audioEngine.effectsVolume = s.effectsVolume
                    audioEngine.radioVolume = s.radioVolume
                    audioEngine.rainIntensity = st.rainIntensity

                    val now = System.currentTimeMillis()
                    if (!prevDriving) {
                        prevDriving = true
                        prevEngineRunning = st.engineRunning
                        prevParkingBrake = st.parkingBrakeActive
                        prevGear = st.gear
                        prevTrailerCoupled = st.trailerCoupled
                        prevHosesConnected = st.hosesConnected
                        prevDockDoorsOpen = st.dockDoorsOpen
                        prevDiffLock = st.diffLockActive
                        prevAxleLift = st.axleLiftActive
                        prevBrakeHard = false
                    } else {
                        if (!prevEngineRunning && st.engineRunning) {
                            audioEngine.playEffect(SoundEffectType.ENGINE_START)
                        } else if (prevEngineRunning && !st.engineRunning) {
                            audioEngine.playEffect(SoundEffectType.ENGINE_STOP)
                        }
                        if (prevParkingBrake != st.parkingBrakeActive) {
                            audioEngine.playEffect(SoundEffectType.AIR_BRAKE)
                        }
                        if (prevGear != st.gear && st.engineRunning) {
                            audioEngine.playEffect(SoundEffectType.GEAR_SHIFT)
                        }
                        val brakeHard = physicsEngine.brakeInput > 0.55f
                        if (prevBrakeHard && physicsEngine.brakeInput < 0.08f && kotlin.math.abs(st.speedKmh) < 12f) {
                            audioEngine.playEffect(SoundEffectType.AIR_BRAKE)
                        }
                        prevBrakeHard = brakeHard
                        if (prevTrailerCoupled != st.trailerCoupled) {
                            audioEngine.playEffect(SoundEffectType.TRAILER_COUPLE)
                        }
                        if (prevHosesConnected != st.hosesConnected) {
                            audioEngine.playEffect(SoundEffectType.HOSE_CONNECT)
                        }
                        if (prevDockDoorsOpen != st.dockDoorsOpen) {
                            audioEngine.playEffect(SoundEffectType.GEAR_SHIFT)
                        }
                        if (prevDiffLock != st.diffLockActive) {
                            audioEngine.playEffect(SoundEffectType.GEAR_SHIFT)
                        }
                        if (prevAxleLift != st.axleLiftActive) {
                            audioEngine.playEffect(SoundEffectType.AIR_BRAKE)
                        }
                        prevEngineRunning = st.engineRunning
                        prevParkingBrake = st.parkingBrakeActive
                        prevGear = st.gear
                        prevTrailerCoupled = st.trailerCoupled
                        prevHosesConnected = st.hosesConnected
                        prevDockDoorsOpen = st.dockDoorsOpen
                        prevDiffLock = st.diffLockActive
                        prevAxleLift = st.axleLiftActive
                    }

                    if ((st.turnSignal != 0 || st.hazardActive) && now - lastSignalTickMs >= 420L) {
                        lastSignalTickMs = now
                        audioEngine.playEffect(SoundEffectType.TURN_SIGNAL_TICK)
                    }
                    if (st.gear == -1 && st.engineRunning && !st.isWalkingMode && now - lastReverseBeepMs >= 740L) {
                        lastReverseBeepMs = now
                        audioEngine.playEffect(SoundEffectType.REVERSE_BEEP)
                    }

                    val mode = s.controlMode
                    if (mode == ControlMode.ACCELEROMETER) {
                        physicsEngine.steerInput = controllerInput.accelSteer
                    } else if (mode == ControlMode.GAMEPAD || controllerInput.hasConnectedController()) {
                        if (controllerInput.gamepadSteer != 0f) physicsEngine.steerInput = controllerInput.gamepadSteer
                        if (controllerInput.gamepadThrottle > 0.05f) physicsEngine.throttleInput = controllerInput.gamepadThrottle
                        if (controllerInput.gamepadBrake > 0.05f) physicsEngine.brakeInput = controllerInput.gamepadBrake
                    }
                    val sx = kotlin.math.floor(st.worldX / 120f).toInt()
                    val sz = kotlin.math.floor(st.worldZ / 120f).toInt()
                    if (sx != lastObbSx || sz != lastObbSz || obbStreamer.loadedSectorCount() < 9) {
                        lastObbSx = sx
                        lastObbSz = sz
                        obbStreamer.streamAround(st.worldX, st.worldZ)
                    }
                } else {
                    prevDriving = false
                    lastObbSx = Int.MIN_VALUE
                    lastObbSz = Int.MIN_VALUE
                    audioEngine.isDrivingActive = false
                    audioEngine.rainIntensity = 0f
                    audioEngine.effectsVolume = uiState.value.settings.effectsVolume
                }
                val title = audioEngine.currentTrackTitle
                val playing = audioEngine.isMp3Playing
                if (mp3Meta.value.first != title || mp3Meta.value.second != playing) {
                    mp3Meta.value = title to playing
                }
                delay(if (currentScreen.value == AppScreen.DRIVING) 90L else 220L)
            }
        }
    }

    fun navigateTo(screen: AppScreen) {
        audioEngine.playEffect(SoundEffectType.UI_CLICK)
        if (screen == AppScreen.FREIGHTS) {
            refreshFreightOffers()
        }
        if (screen == AppScreen.DRIVING) {
            startDrivingSession(activeOffer.value)
        } else if (currentScreen.value == AppScreen.DRIVING) {
            persistDrivingProgress()
            controllerInput.unregisterAccelerometer()
        }
        currentScreen.value = screen
    }

    fun playUiClick() {
        audioEngine.playEffect(SoundEffectType.UI_CLICK)
    }

    fun startWithFreight(offer: FreightOffer) {
        audioEngine.playEffect(SoundEffectType.CARGO_LOADED)
        activeOffer.value = offer
        startDrivingSession(offer)
        currentScreen.value = AppScreen.DRIVING
    }

    fun driveToCompanyYard() {
        audioEngine.playEffect(SoundEffectType.UI_CLICK)
        val cityId = uiState.value.profile.currentCityId
        if (currentScreen.value != AppScreen.DRIVING) {
            startDrivingSession(activeOffer.value)
            currentScreen.value = AppScreen.DRIVING
        }
        if (activeOffer.value == null) {
            val yard = com.example.world.BrazilMapCatalog.yardByCityId(cityId)
            physicsEngine.setGpsWaypoint(yard.companyName, yard.gateWorldX, yard.gateWorldZ)
            _telemetry.value = physicsEngine.state
        }
    }

    fun getOffersForCompanyCity(cityId: String): List<FreightOffer> {
        val cat = uiState.value.activeTruck?.let {
            runCatching { TruckCategory.valueOf(it.categoryName) }.getOrDefault(TruckCategory.TOCO)
        } ?: TruckCategory.TOCO
        return repository.generateFreightOffers(cityId, cat)
    }

    fun acceptFreightInYard(offer: FreightOffer) {
        activeOffer.value = offer
        physicsEngine.assignActiveFreightInPlace(offer)
        _telemetry.value = physicsEngine.state
        if (offer.trailerType != com.example.sim.TrailerType.NENHUM) {
            audioEngine.playEffect(SoundEffectType.TRAILER_COUPLE)
        }
        audioEngine.playEffect(SoundEffectType.CARGO_LOADED)
        val destCity = com.example.world.BrazilMapCatalog.cityById(offer.destCityId)
        postStatusToast("Carga ${offer.cargoName} carregada para ${destCity.name}/${destCity.stateCode}!")
    }

    private fun startDrivingSession(offer: FreightOffer?) {
        val state = uiState.value
        val truck = state.activeTruck
        physicsEngine.steerInput = 0f
        physicsEngine.throttleInput = 0f
        physicsEngine.brakeInput = 0f
        physicsEngine.walkForwardInput = 0f
        physicsEngine.walkStrafeInput = 0f
        physicsEngine.walkYawDelta = 0f
        audioEngine.hornPressed = false
        audioEngine.engineVolume = state.settings.engineVolume
        audioEngine.effectsVolume = state.settings.effectsVolume
        audioEngine.radioVolume = state.settings.radioVolume
        audioEngine.updateMp3Volume(state.settings.mp3Volume)
        audioEngine.playEffect(SoundEffectType.ENGINE_START)
        val category = truck?.let {
            runCatching { TruckCategory.valueOf(it.categoryName) }.getOrDefault(TruckCategory.TOCO)
        } ?: TruckCategory.TOCO
        physicsEngine.configureSession(
            startCityId = offer?.originCityId ?: state.profile.currentCityId,
            category = category,
            custom = truck?.toCustomization() ?: com.example.sim.TruckCustomization(),
            fuelLiters = truck?.fuelLiters ?: category.fuelCapacityLiters,
            engineHealth = truck?.engineHealth ?: 100f,
            tireHealth = truck?.tireHealth ?: 100f,
            suspensionHealth = truck?.suspensionHealth ?: 100f,
            fatigue = state.profile.fatigue,
            hunger = state.profile.hunger,
            gameTimeMinutes = state.profile.gameTimeMinutes,
            activeOffer = offer,
            isManual = state.settings.transmissionMode == TransmissionMode.MANUAL,
        )
        _telemetry.value = physicsEngine.state
        if (state.settings.controlMode == ControlMode.ACCELEROMETER) {
            controllerInput.registerAccelerometer()
        }
        viewModelScope.launch {
            obbStreamer.streamAround(physicsEngine.state.worldX, physicsEngine.state.worldZ)
        }
    }

    private fun persistDrivingProgress() {
        val st = physicsEngine.state
        val truck = uiState.value.activeTruck
        val km = physicsEngine.getSessionKmDriven()
        viewModelScope.launch {
            if (truck != null) {
                repository.updateTruck(
                    truck.copy(
                        fuelLiters = st.fuelLiters,
                        engineHealth = st.engineHealth,
                        tireHealth = st.tireHealth,
                        suspensionHealth = st.suspensionHealth,
                    )
                )
            }
            val profile = repository.getProfile()
            val nearestCityId = if (activeOffer.value == null) {
                com.example.world.BrazilMapCatalog.nearestCity(st.worldX, st.worldZ).id
            } else {
                profile.currentCityId
            }
            repository.saveProfile(
                profile.copy(
                    currentCityId = nearestCityId,
                    fatigue = st.fatigue,
                    hunger = st.hunger,
                    gameTimeMinutes = st.gameTimeMinutes,
                    totalKmDriven = profile.totalKmDriven + km,
                )
            )
            if (nearestCityId != profile.currentCityId) {
                refreshFreightOffers(overrideCityId = nearestCityId)
            }
        }
    }

    fun refuelAtStation() {
        val liters = physicsEngine.refuelFull()
        audioEngine.playEffect(SoundEffectType.REFUEL_CLICK)
        val cost = (liters * 6.15f).toLong()
        viewModelScope.launch {
            val p = repository.getProfile()
            repository.saveProfile(p.copy(moneyBrl = (p.moneyBrl - cost).coerceAtLeast(0L)))
            postStatusToast("Abastecido +${liters.toInt()}L de Diesel S10 (R$ $cost).")
        }
    }

    fun restAndEatAtStation() {
        val mealCost = 45L
        physicsEngine.restAndEat()
        audioEngine.playEffect(SoundEffectType.TOLL_CHIME)
        viewModelScope.launch {
            val p = repository.getProfile()
            repository.saveProfile(p.copy(moneyBrl = (p.moneyBrl - mealCost).coerceAtLeast(0L), fatigue = 0f, hunger = 0f))
            postStatusToast("Refeição e descanso no posto (R$ $mealCost). Disposição 100%!")
        }
    }

    fun repairAtStation() {
        val cost = 650L
        viewModelScope.launch {
            val p = repository.getProfile()
            if (p.moneyBrl < cost) {
                audioEngine.playEffect(SoundEffectType.RADAR_BEEP)
                postStatusToast("Saldo insuficiente para revisão rápida (R$ $cost).")
                return@launch
            }
            physicsEngine.repairAllMechanical()
            audioEngine.playEffect(SoundEffectType.WORKSHOP_WRENCH)
            repository.saveProfile(p.copy(moneyBrl = p.moneyBrl - cost))
            uiState.value.activeTruck?.let {
                repository.updateTruck(it.copy(engineHealth = 100f, tireHealth = 100f, suspensionHealth = 100f))
            }
            postStatusToast("Oficina: caminhão revisado (R$ $cost).")
        }
    }

    fun deliverActiveFreight() {
        val offer = activeOffer.value ?: return
        val st = physicsEngine.state
        val truck = uiState.value.activeTruck
        val km = physicsEngine.getSessionKmDriven()
        viewModelScope.launch {
            val beforeProfile = repository.getProfile()
            val integrityRatio = (st.cargoIntegrity / 100f).coerceIn(0.35f, 1f)
            val gross = kotlin.math.round(offer.rewardBrl * integrityRatio).toLong()
            val driverShare = if (beforeProfile.isCompanyOwner || beforeProfile.loanRemainingBrl > 0L) {
                gross
            } else {
                kotlin.math.round(gross * 0.48).toLong()
            }
            val xpGain = (offer.distanceKm.toInt() / 2) + 120

            if (truck != null) {
                repository.updateTruck(
                    truck.copy(
                        fuelLiters = st.fuelLiters,
                        engineHealth = st.engineHealth,
                        tireHealth = st.tireHealth,
                        suspensionHealth = st.suspensionHealth,
                    )
                )
            }
            val net = repository.completeFreight(
                offer = offer,
                cargoIntegrity = st.cargoIntegrity,
                kmDriven = km,
                fatigue = st.fatigue,
                hunger = st.hunger,
                gameTimeMinutes = st.gameTimeMinutes,
            )
            val afterProfile = repository.getProfile()
            val origin = com.example.world.BrazilMapCatalog.cityById(offer.originCityId)
            val dest = com.example.world.BrazilMapCatalog.cityById(offer.destCityId)
            deliverySummary.value = FreightDeliverySummary(
                cargoName = offer.cargoName,
                originCityLabel = "${origin.name}/${origin.stateCode}",
                destCityLabel = "${dest.name}/${dest.stateCode}",
                nfeNumber = offer.nfeNumber,
                kmDriven = km.coerceAtLeast(1f),
                integrityPercent = st.cargoIntegrity.toInt().coerceIn(0, 100),
                grossRewardBrl = gross,
                driverShareBrl = driverShare,
                loanDeductedBrl = (driverShare - net).coerceAtLeast(0L),
                netEarnedBrl = net,
                xpGained = xpGain,
                newLevel = afterProfile.level,
            )
            activeOffer.value = null
            physicsEngine.clearActiveFreightInPlace(
                "Frete entregue! Nota Fiscal baixada: +R$ $net. Siga livre ou pegue outra carga na empresa."
            )
            _telemetry.value = physicsEngine.state
            audioEngine.playEffect(SoundEffectType.FREIGHT_DELIVERED)
            refreshFreightOffers(overrideCityId = offer.destCityId)
            postStatusToast("Frete entregue! Nota Fiscal baixada: +R$ $net.")
        }
    }

    fun dismissDeliverySummary() {
        audioEngine.playEffect(SoundEffectType.UI_CLICK)
        deliverySummary.value = null
    }

    fun cyclePxChannel() {
        val channels = listOf(5, 9, 19, 28)
        val cur = uiState.value.settings.pxChannel
        val next = channels[(channels.indexOf(cur) + 1) % channels.size]
        audioEngine.playEffect(SoundEffectType.UI_CLICK)
        audioEngine.triggerPxStaticBurst()
        updateSettings { it.copy(pxChannel = next) }
        physicsEngine.emitPxChannelChatter(next)
    }

    fun refreshFreightOffers(overrideCityId: String? = null) {
        val state = uiState.value
        val cat = state.activeTruck?.let {
            runCatching { TruckCategory.valueOf(it.categoryName) }.getOrDefault(TruckCategory.TOCO)
        } ?: TruckCategory.TOCO
        offers.value = repository.generateFreightOffers(overrideCityId ?: state.profile.currentCityId, cat)
    }

    fun selectActiveTruck(truck: TruckEntity) {
        if (!truck.isOwned) return
        audioEngine.playEffect(SoundEffectType.UI_CLICK)
        viewModelScope.launch {
            val p = repository.getProfile()
            repository.saveProfile(p.copy(activeTruckId = truck.id))
            refreshFreightOffers(overrideCityId = p.currentCityId)
            postStatusToast("${truck.modelName} selecionado na garagem.")
        }
    }

    fun buyOrFinanceTruck(truck: TruckEntity, financed: Boolean) {
        viewModelScope.launch {
            val err = repository.financeOrBuyTruck(truck, financed)
            audioEngine.playEffect(if (err == null) SoundEffectType.CARGO_LOADED else SoundEffectType.RADAR_BEEP)
            postStatusToast(
                err ?: if (financed) {
                    "Financiamento aprovado! ${truck.modelName} agora é seu."
                } else {
                    "Compra à vista concluída: ${truck.modelName}!"
                },
            )
        }
    }

    fun saveTruckCustomization(updated: TruckEntity) {
        audioEngine.playEffect(SoundEffectType.WORKSHOP_WRENCH)
        viewModelScope.launch {
            repository.updateTruck(updated)
            postStatusToast("Customização salva no caminhão!")
        }
    }

    fun repairTruckInGarage(truck: TruckEntity) {
        val cost = 480L
        viewModelScope.launch {
            val p = repository.getProfile()
            if (p.moneyBrl < cost) {
                audioEngine.playEffect(SoundEffectType.RADAR_BEEP)
                postStatusToast("Saldo insuficiente para oficina (R$ $cost).")
                return@launch
            }
            audioEngine.playEffect(SoundEffectType.WORKSHOP_WRENCH)
            repository.saveProfile(p.copy(moneyBrl = p.moneyBrl - cost))
            repository.updateTruck(truck.copy(engineHealth = 100f, tireHealth = 100f, suspensionHealth = 100f, headlightBroken = false))
            postStatusToast("Manutenção completa concluída (R$ $cost)!")
        }
    }

    fun payLoan(full: Boolean) {
        viewModelScope.launch {
            val err = repository.payLoanInstallment(full)
            audioEngine.playEffect(if (err == null) SoundEffectType.TOLL_CHIME else SoundEffectType.RADAR_BEEP)
            postStatusToast(err ?: if (full) "Financiamento quitado com sucesso!" else "Parcela do financiamento paga.")
        }
    }

    fun openCompany(name: String) {
        viewModelScope.launch {
            val err = repository.openTransportCompany(name)
            audioEngine.playEffect(if (err == null) SoundEffectType.CARGO_LOADED else SoundEffectType.RADAR_BEEP)
            postStatusToast(err ?: "Transportadora registrada! Agora compre garagens pelo Brasil.")
        }
    }

    fun buyGarage(garage: GarageEntity) {
        viewModelScope.launch {
            val err = repository.buyGarage(garage)
            audioEngine.playEffect(if (err == null) SoundEffectType.CARGO_LOADED else SoundEffectType.RADAR_BEEP)
            postStatusToast(err ?: "Garagem de ${garage.cityName}/${garage.stateCode} adquirida!")
        }
    }

    fun hireDriver(name: String, garage: GarageEntity, truckName: String) {
        viewModelScope.launch {
            val err = repository.hireVirtualDriver(name, garage, truckName)
            audioEngine.playEffect(if (err == null) SoundEffectType.TOLL_CHIME else SoundEffectType.RADAR_BEEP)
            postStatusToast(err ?: "Motorista $name contratado! Renda passiva ativada.")
        }
    }

    fun payFine(fine: FineTicketEntity) {
        viewModelScope.launch {
            val ok = repository.payFine(fine)
            audioEngine.playEffect(if (ok) SoundEffectType.TOLL_CHIME else SoundEffectType.RADAR_BEEP)
            postStatusToast(if (ok) "Multa quitada." else "Saldo insuficiente para pagar multa.")
        }
    }

    fun updateSettings(transform: (GameSettings) -> GameSettings) {
        viewModelScope.launch {
            val next = settingsStore.updateSettings(transform)
            physicsEngine.setManualMode(next.transmissionMode == TransmissionMode.MANUAL)
            audioEngine.engineVolume = next.engineVolume
            audioEngine.effectsVolume = next.effectsVolume
            audioEngine.radioVolume = next.radioVolume
            audioEngine.updateMp3Volume(next.mp3Volume)
        }
    }

    fun onMp3FilesPicked(uris: List<Uri>) {
        if (uris.isNotEmpty()) {
            audioEngine.setMp3Playlist(uris)
            mp3Meta.value = audioEngine.currentTrackTitle to audioEngine.isMp3Playing
            postStatusToast("${uris.size} música(s) MP3 carregadas no som da cabine!")
        }
    }

    private fun postStatusToast(message: String) {
        statusToast.value = message
        toastAutoClearJob?.cancel()
        toastAutoClearJob = viewModelScope.launch {
            delay(4500L)
            if (statusToast.value == message) {
                statusToast.value = null
            }
        }
    }

    private fun postPxAlert(alert: PxRadioAlert) {
        pxAlert.value = alert
        pxAutoClearJob?.cancel()
        pxAutoClearJob = viewModelScope.launch {
            delay(4500L)
            if (pxAlert.value == alert) {
                pxAlert.value = null
            }
        }
    }

    fun clearToast() {
        toastAutoClearJob?.cancel()
        statusToast.value = null
    }

    fun clearPxAlert() {
        pxAutoClearJob?.cancel()
        pxAlert.value = null
    }

    override fun onCleared() {
        pxAutoClearJob?.cancel()
        toastAutoClearJob?.cancel()
        controllerInput.unregisterAccelerometer()
        audioEngine.release()
        super.onCleared()
    }
}
