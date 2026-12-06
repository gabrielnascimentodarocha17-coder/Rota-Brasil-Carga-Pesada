package com.example.sim

import com.example.world.BiomeType
import com.example.world.BrazilMapCatalog
import com.example.world.ObbSectorStreamer
import com.example.world.RoadStationType
import com.example.world.RoadSurfaceType
import com.example.world.RoadsideStation
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

enum class HeadlightState(val label: String) {
    OFF("Apagado"),
    LOW("Baixo"),
    HIGH("Alto"),
}

enum class AutoDriveMode(val code: String) {
    PARK("P"),
    REVERSE("R"),
    NEUTRAL("N"),
    DRIVE("D"),
}

enum class WeatherCondition(val label: String) {
    CLEAR("Céu Limpo"),
    PARTLY_CLOUDY("Parcialmente Nublado"),
    OVERCAST("Nublado"),
    HEAT_HAZE("Calor Seco"),
    MIST_FOG("Serração / Neblina"),
    LIGHT_RAIN("Chuva Leve"),
    HEAVY_RAIN("Chuva Forte"),
    THUNDERSTORM("Tempestade"),
}

data class AiTrafficVehicle(
    val id: Int,
    var worldX: Float,
    var worldZ: Float,
    var headingRad: Float,
    var speedKmh: Float,
    val type: Int, // 0=carro, 1=ônibus, 2=caminhão
    val colorRgb: FloatArray,
    var laneSign: Float = 1f, // +1=faixa direita, -1=faixa contrária
    var braking: Boolean = false,
)

data class PxRadioAlert(
    val id: Int,
    val channel: Int,
    val senderName: String,
    val message: String,
)

data class GpsWaypoint(
    val label: String,
    val worldX: Float,
    val worldZ: Float,
)

data class PhysicsTelemetry(
    val worldX: Float = 10f,
    val worldZ: Float = 1060f,
    val worldY: Float = 0f,
    val headingRad: Float = 0f,
    val pitchRad: Float = 0f,
    val rollRad: Float = 0f,
    val steerAngleRad: Float = 0f,
    val speedKmh: Float = 0f,
    val throttleLevel: Float = 0f,
    val rpm: Float = 720f,
    val gear: Int = 1, // -1 = Ré, 0 = Neutro, 1..N
    val autoDriveMode: AutoDriveMode = AutoDriveMode.DRIVE,
    val engineRunning: Boolean = true,
    val isManualTransmission: Boolean = false,
    val engineBrakeActive: Boolean = false,
    val parkingBrakeActive: Boolean = true,
    val headlights: HeadlightState = HeadlightState.LOW,
    val turnSignal: Int = 0, // -1 = esquerda, 0 = desligado, 1 = direita
    val hazardActive: Boolean = false,
    val wipersActive: Boolean = false,
    val wiperPhase: Float = 0f,
    val trailerCoupled: Boolean = true,
    val trailer1HeadingRad: Float = 0f,
    val trailer2HeadingRad: Float = 0f,
    val hosesConnected: Boolean = true,
    val dockDoorsOpen: Boolean = false,
    val isWalkingMode: Boolean = false,
    val walkerX: Float = 10f,
    val walkerZ: Float = 1060f,
    val walkerYawRad: Float = 0f,
    val isTippedOver: Boolean = false,
    val isBoggedInMud: Boolean = false,
    val pareSigaRedLight: Boolean = false,
    val rolloverRisk: Float = 0f, // 0..1
    val cargoIntegrity: Float = 100f,
    val fuelLiters: Float = 220f,
    val fuelCapacity: Float = 275f,
    val engineHealth: Float = 100f,
    val tireHealth: Float = 100f,
    val suspensionHealth: Float = 100f,
    val fatigue: Float = 12f,
    val hunger: Float = 15f,
    val gameTimeMinutes: Int = 460,
    val currentBiome: BiomeType = BiomeType.MATA_ATLANTICA,
    val currentHighwayLabel: String = "SC-390 • Serra do Rio do Rastro",
    val currentSurface: RoadSurfaceType = RoadSurfaceType.SINGLE_HIGHWAY,
    val weather: WeatherCondition = WeatherCondition.MIST_FOG,
    val cloudCoverage: Float = 0.35f,
    val rainIntensity: Float = 0f,
    val wetRoadFactor: Float = 0f,
    val fogDensity: Float = 0.2f,
    val windSpeedKmh: Float = 10f,
    val windAngleRad: Float = 0.45f,
    val ambientTempC: Int = 22,
    val lightningFlash: Float = 0f,
    val nearbyStation: RoadsideStation? = null,
    val destinationCityName: String? = null,
    val destYardName: String? = null,
    val distanceToDestKm: Float = 0f,
    val isInsideDestYard: Boolean = false,
    val isParkedOnDestBay: Boolean = false,
    val distToDestBayMeters: Float = 0f,
    val canDeliverAtDock: Boolean = false,
    val nearbyPickupCityId: String? = null,
    val nearbyPickupYardName: String? = null,
    val isInsidePickupYard: Boolean = false,
    val isOnPickupBay: Boolean = false,
    val distToPickupBayMeters: Float = 0f,
    val canPickCargoAtYard: Boolean = false,
    val loadedObbSectors: Int = 0,
    val activeOffer: FreightOffer? = null,
    val gpsWaypoint: GpsWaypoint? = null,
    val distanceToWaypointMeters: Float = 0f,
    val cruiseControlSpeedKmh: Float? = null,
    val currentSpeedLimitKmh: Int = 80,
    val nearbySpeedCameraMeters: Float? = null,
    val diffLockActive: Boolean = false,
    val axleLiftActive: Boolean = false,
    val roadGradePercent: Int = 0,
    val instantKmPerLiter: Float = 3.2f,
    val estimatedRangeKm: Float = 700f,
    val latestEventBanner: String? = null,
)

class TruckPhysicsEngine(
    private val obbStreamer: ObbSectorStreamer,
) {
    var state = PhysicsTelemetry()
        private set

    val aiTraffic = mutableListOf<AiTrafficVehicle>()

    // Entradas contínuas do jogador
    @Volatile var steerInput: Float = 0f // -1..1
    @Volatile var throttleInput: Float = 0f // 0..1
    @Volatile var brakeInput: Float = 0f // 0..1
    @Volatile var walkForwardInput: Float = 0f // -1..1
    @Volatile var walkStrafeInput: Float = 0f // -1..1
    @Volatile var walkYawDelta: Float = 0f

    private var truckCategory = TruckCategory.TOCO
    private var trailerType = TrailerType.NENHUM
    private var customization = TruckCustomization()
    private var lastCheckedStationId: String? = null
    private var stationCooldownSec = 0f
    private var pxTimerSec = 14f
    private var pareSigaClock = 0f
    private var sessionKmDriven = 0f
    private var gameTimeFloat = 460f
    private var rolloverHoldSec = 0f
    private var weatherClockSec = 0f
    private var lightningTimerSec = 9f
    private var currentCloudCoverage = 0.30f
    private var currentRainIntensity = 0f
    private var currentWetRoad = 0f
    private var currentFogDensity = 0.20f
    private var currentWindKmh = 10f
    private var currentWindAngle = 0.45f
    private var currentLightningFlash = 0f
    private var activeWaypoint: GpsWaypoint? = null
    private var aiCollisionCooldownSec = 0f
    private var smoothedKmPerLiter = 3.2f
    private var lastTrackedBannerText: String? = null
    private var eventBannerRemainingSec = 0f

    var onFineTriggered: ((reason: String, amountBrl: Long, location: String) -> Unit)? = null
    var onPxAlert: ((PxRadioAlert) -> Unit)? = null
    var onTollPaid: ((amountBrl: Long, plazaName: String) -> Unit)? = null
    var onThunderStrike: ((intensity: Float) -> Unit)? = null
    var onPotholeHit: ((impact: Float) -> Unit)? = null
    var onTrafficCollision: ((severity: Float) -> Unit)? = null

    fun configureSession(
        startCityId: String,
        category: TruckCategory,
        custom: TruckCustomization,
        fuelLiters: Float,
        engineHealth: Float,
        tireHealth: Float,
        suspensionHealth: Float,
        fatigue: Float,
        hunger: Float,
        gameTimeMinutes: Int,
        activeOffer: FreightOffer?,
        isManual: Boolean,
    ) {
        truckCategory = category
        customization = custom
        trailerType = activeOffer?.trailerType ?: TrailerType.NENHUM
        val city = BrazilMapCatalog.cityById(startCityId)
        val garage = BrazilMapCatalog.garageByCityId(startCityId)
        val roadInfo = BrazilMapCatalog.nearestRoadPoint(garage.roadEntryWorldX, garage.roadEntryWorldZ)
        val y = obbStreamer.sampleTerrainHeight(garage.spawnWorldX, garage.spawnWorldZ)
        sessionKmDriven = 0f
        lastCheckedStationId = null
        gameTimeFloat = gameTimeMinutes.toFloat()
        rolloverHoldSec = 0f
        weatherClockSec = 0f
        lightningTimerSec = 7f
        currentCloudCoverage = if (city.biome == BiomeType.MATA_ATLANTICA || city.biome == BiomeType.PAMPAS) 0.45f else 0.25f
        currentRainIntensity = 0f
        currentWetRoad = 0f
        currentFogDensity = city.biome.baseFogDensity * 0.45f
        currentWindKmh = 10f
        currentLightningFlash = 0f
        activeWaypoint = null

        state = PhysicsTelemetry(
            worldX = garage.spawnWorldX,
            worldZ = garage.spawnWorldZ,
            worldY = y,
            headingRad = garage.facingHeadingRad,
            trailer1HeadingRad = garage.facingHeadingRad,
            trailer2HeadingRad = garage.facingHeadingRad,
            trailerCoupled = trailerType != TrailerType.NENHUM,
            hosesConnected = trailerType != TrailerType.NENHUM,
            isManualTransmission = isManual,
            fuelLiters = fuelLiters.coerceIn(0f, category.fuelCapacityLiters),
            fuelCapacity = category.fuelCapacityLiters,
            engineHealth = engineHealth,
            tireHealth = tireHealth,
            suspensionHealth = suspensionHealth,
            fatigue = fatigue,
            hunger = hunger,
            gameTimeMinutes = gameTimeMinutes,
            currentBiome = city.biome,
            currentHighwayLabel = "${roadInfo.segment.code} • ${city.name}/${city.stateCode}",
            currentSurface = RoadSurfaceType.DUAL_HIGHWAY,
            activeOffer = activeOffer,
            destinationCityName = activeOffer?.let { BrazilMapCatalog.cityById(it.destCityId).name },
            destYardName = activeOffer?.let { BrazilMapCatalog.yardByCityId(it.destCityId).companyName },
            parkingBrakeActive = false,
            autoDriveMode = AutoDriveMode.DRIVE,
            engineRunning = true,
            turnSignal = 0,
            hazardActive = false,
            diffLockActive = false,
            axleLiftActive = false,
            roadGradePercent = 0,
            instantKmPerLiter = 3.2f,
            estimatedRangeKm = fuelLiters.coerceIn(0f, category.fuelCapacityLiters) * 3.2f,
            latestEventBanner = "${garage.title}: caminhão pronto no pátio, saia pelo portão para a avenida.",
        )
        smoothedKmPerLiter = 3.2f
        lastTrackedBannerText = state.latestEventBanner
        eventBannerRemainingSec = 3.5f
        spawnAiTraffic(garage.roadEntryWorldX, garage.roadEntryWorldZ, roadInfo.roadHeadingRad)
    }

    private fun spawnAiTraffic(cx: Float, cz: Float, heading: Float) {
        aiTraffic.clear()
        val colors = listOf(
            floatArrayOf(0.85f, 0.85f, 0.88f),
            floatArrayOf(0.72f, 0.14f, 0.14f),
            floatArrayOf(0.14f, 0.34f, 0.72f),
            floatArrayOf(0.92f, 0.68f, 0.12f),
            floatArrayOf(0.18f, 0.52f, 0.36f),
        )
        for (i in 0 until 10) {
            val laneSign = if (i % 2 == 0) 1f else -1f
            val distWorld = (56f + i * 32f) / 12f
            val laneOffset = (laneSign * 2.5f) / 12f
            val nx = -cos(heading) * laneOffset
            val nz = sin(heading) * laneOffset
            val candX = cx + sin(heading) * distWorld + nx
            val candZ = cz + cos(heading) * distWorld + nz
            val road = BrazilMapCatalog.nearestRoadPoint(candX, candZ)
            val rNx = -cos(road.roadHeadingRad) * laneOffset
            val rNz = sin(road.roadHeadingRad) * laneOffset
            aiTraffic.add(
                AiTrafficVehicle(
                    id = i,
                    worldX = road.roadX + rNx,
                    worldZ = road.roadZ + rNz,
                    headingRad = if (laneSign > 0f) road.roadHeadingRad else road.roadHeadingRad + PI.toFloat(),
                    speedKmh = 46f + (i % 4) * 9f,
                    type = i % 3,
                    colorRgb = colors[i % colors.size],
                    laneSign = laneSign,
                )
            )
        }
    }

    fun setManualMode(manual: Boolean) {
        state = state.copy(isManualTransmission = manual)
    }

    fun setAutoDriveMode(mode: AutoDriveMode) {
        val spd = state.speedKmh
        when {
            mode == AutoDriveMode.PARK && abs(spd) > 4.0f -> {
                state = state.copy(latestEventBanner = "Freie até quase parar para engatar P (Estacionamento).")
                return
            }
            mode == AutoDriveMode.REVERSE && spd > 4.0f -> {
                state = state.copy(latestEventBanner = "Freie o caminhão até quase parar para engatar a Ré (R).")
                return
            }
            mode == AutoDriveMode.DRIVE && spd < -4.0f -> {
                state = state.copy(latestEventBanner = "Freie o caminhão até parar antes de engatar D.")
                return
            }
        }
        val nextParking = mode == AutoDriveMode.PARK
        val nextGear = when (mode) {
            AutoDriveMode.PARK, AutoDriveMode.NEUTRAL -> 0
            AutoDriveMode.REVERSE -> -1
            AutoDriveMode.DRIVE -> if (state.gear <= 0) 1 else state.gear
        }
        state = state.copy(
            autoDriveMode = mode,
            parkingBrakeActive = nextParking,
            gear = nextGear,
        )
    }

    fun toggleIgnition() {
        val next = !state.engineRunning
        state = state.copy(
            engineRunning = next,
            latestEventBanner = if (next) "Motor diesel ligado!" else "Ignição desligada.",
        )
    }

    fun toggleTurnSignal(dir: Int) {
        val next = if (state.turnSignal == dir) 0 else dir
        state = state.copy(turnSignal = next)
    }

    fun toggleHazard() {
        state = state.copy(hazardActive = !state.hazardActive)
    }

    fun shiftUp() {
        val maxGear = truckCategory.gearCount
        val next = (state.gear + 1).coerceAtMost(maxGear)
        state = state.copy(gear = next)
    }

    fun shiftDown() {
        val next = (state.gear - 1).coerceAtLeast(-1)
        state = state.copy(gear = next)
    }

    fun toggleEngineBrake() {
        state = state.copy(engineBrakeActive = !state.engineBrakeActive)
    }

    fun toggleDiffLock() {
        val next = !state.diffLockActive
        state = state.copy(
            diffLockActive = next,
            latestEventBanner = if (next) {
                "Bloqueio do diferencial (BLOQ) ativado: tração máxima na lama e serra!"
            } else {
                "Bloqueio do diferencial desligado."
            },
        )
    }

    fun toggleAxleLift() {
        if (truckCategory.axleCount < 3 && (!state.trailerCoupled || trailerType == TrailerType.NENHUM)) {
            state = state.copy(latestEventBanner = "Eixo suspensor disponível para caminhão Truck/6x4 ou carreta engatada.")
            return
        }
        val next = !state.axleLiftActive
        val cargoKg = state.activeOffer?.cargoWeightKg ?: 0f
        val banner = when {
            next && cargoKg >= 16_000f -> "Eixo suspensor erguido! Atenção: carga pesada exige cuidado na balança."
            next -> "Eixo suspensor erguido: menor desgaste de pneus e economia de diesel."
            else -> "Eixo suspensor baixado para apoio total no asfalto."
        }
        state = state.copy(
            axleLiftActive = next,
            latestEventBanner = banner,
        )
    }

    fun emitPxChannelChatter(channel: Int) {
        val roadQuery = BrazilMapCatalog.nearestRoadPoint(state.worldX, state.worldZ)
        emitSimulatedPxMessage(channel, roadQuery.segment.code, state.weather, state.nearbyStation)
    }

    fun toggleCruiseControl() {
        if (state.cruiseControlSpeedKmh != null) {
            state = state.copy(
                cruiseControlSpeedKmh = null,
                latestEventBanner = "Piloto automático (CC) desligado.",
            )
            return
        }
        if (!state.engineRunning || state.parkingBrakeActive || state.gear < 1) {
            state = state.copy(latestEventBanner = "Engate Drive (D) e ligue o motor para usar o Piloto Automático.")
            return
        }
        if (state.speedKmh < 25f) {
            state = state.copy(latestEventBanner = "Acelere acima de 25 km/h para ativar o Piloto Automático.")
            return
        }
        val locked = state.speedKmh.coerceIn(30f, 100f)
        state = state.copy(
            cruiseControlSpeedKmh = locked,
            latestEventBanner = "Piloto automático (CC) travado em ${locked.toInt()} km/h.",
        )
    }

    fun toggleParkingBrake() {
        val nextPark = !state.parkingBrakeActive
        val nextMode = if (!state.isManualTransmission) {
            if (nextPark) AutoDriveMode.PARK
            else if (state.autoDriveMode == AutoDriveMode.PARK) AutoDriveMode.DRIVE
            else state.autoDriveMode
        } else {
            state.autoDriveMode
        }
        val nextGear = if (!state.isManualTransmission && !nextPark && nextMode == AutoDriveMode.DRIVE && state.gear <= 0) {
            1
        } else {
            state.gear
        }
        state = state.copy(
            parkingBrakeActive = nextPark,
            autoDriveMode = nextMode,
            gear = nextGear,
        )
    }

    fun cycleHeadlights() {
        val next = when (state.headlights) {
            HeadlightState.OFF -> HeadlightState.LOW
            HeadlightState.LOW -> HeadlightState.HIGH
            HeadlightState.HIGH -> HeadlightState.OFF
        }
        state = state.copy(headlights = next)
    }

    fun toggleWipers() {
        state = state.copy(wipersActive = !state.wipersActive)
    }

    fun toggleCoupleTrailer(): String {
        if (trailerType == TrailerType.NENHUM) return "Este caminhão está rodando no chassi sem carreta."
        if (abs(state.speedKmh) > 3f) return "Pare o caminhão antes de engatar/desengatar."
        val next = !state.trailerCoupled
        state = state.copy(
            trailerCoupled = next,
            hosesConnected = if (next) state.hosesConnected else false,
            latestEventBanner = if (next) "Pino-rei engatado! Conecte as mangueiras a pé." else "Carreta desengatada no pátio.",
        )
        return state.latestEventBanner!!
    }

    fun toggleWalkAroundMode(): String {
        if (!state.isWalkingMode && abs(state.speedKmh) > 3f) {
            return "Pare o caminhão e puxe o freio de mão para sair da cabine."
        }
        val enteringWalk = !state.isWalkingMode
        state = if (enteringWalk) {
            val sideX = state.worldX - cos(state.headingRad) * 2.4f
            val sideZ = state.worldZ + sin(state.headingRad) * 2.4f
            state.copy(
                isWalkingMode = true,
                parkingBrakeActive = true,
                walkerX = sideX,
                walkerZ = sideZ,
                walkerYawRad = state.headingRad,
                latestEventBanner = "Modo a Pé ativo: inspecione mangueiras, bomba ou doca.",
            )
        } else {
            walkForwardInput = 0f
            walkStrafeInput = 0f
            walkYawDelta = 0f
            state.copy(
                isWalkingMode = false,
                latestEventBanner = "De volta à cabine.",
            )
        }
        return state.latestEventBanner!!
    }

    fun connectOrDisconnectHoses(): String {
        if (!state.trailerCoupled) return "Engate a carreta primeiro."
        val next = !state.hosesConnected
        state = state.copy(
            hosesConnected = next,
            latestEventBanner = if (next) "Mangueiras de ar e freio conectadas!" else "Mangueiras desconectadas.",
        )
        return state.latestEventBanner!!
    }

    fun toggleDockDoors(): String {
        val next = !state.dockDoorsOpen
        state = state.copy(
            dockDoorsOpen = next,
            latestEventBanner = if (next) "Portas do baú/implemento abertas na doca." else "Portas trancadas e lacradas.",
        )
        return state.latestEventBanner!!
    }

    fun refuelFull(): Float {
        val missing = (state.fuelCapacity - state.fuelLiters).coerceAtLeast(0f)
        state = state.copy(
            fuelLiters = state.fuelCapacity,
            latestEventBanner = "Tanque cheio! +${missing.toInt()}L de Diesel S10.",
        )
        return missing
    }

    fun restAndEat() {
        gameTimeFloat = (gameTimeFloat + 360f) % 1440f
        state = state.copy(
            fatigue = 0f,
            hunger = 0f,
            gameTimeMinutes = gameTimeFloat.toInt(),
            latestEventBanner = "Descanso e refeição no posto concluídos! Energia 100%.",
        )
    }

    fun recoverTippedTruck() {
        rolloverHoldSec = 0f
        val road = BrazilMapCatalog.nearestRoadPoint(state.worldX, state.worldZ)
        state = state.copy(
            worldX = road.roadX,
            worldZ = road.roadZ,
            headingRad = road.roadHeadingRad,
            rollRad = 0f,
            speedKmh = 0f,
            isTippedOver = false,
            parkingBrakeActive = true,
            cargoIntegrity = (state.cargoIntegrity - 22f).coerceAtLeast(10f),
            suspensionHealth = (state.suspensionHealth - 15f).coerceAtLeast(10f),
            latestEventBanner = "Guincho acionado! Carga sofreu avaria no tombamento.",
        )
    }

    fun repairAllMechanical() {
        state = state.copy(
            engineHealth = 100f,
            tireHealth = 100f,
            suspensionHealth = 100f,
            latestEventBanner = "Revisão completa na oficina: motor, pneus e molas 100%.",
        )
    }

    fun clearBanner() {
        lastTrackedBannerText = null
        eventBannerRemainingSec = 0f
        state = state.copy(latestEventBanner = null)
    }

    fun setGpsWaypoint(label: String, worldX: Float, worldZ: Float) {
        val wp = GpsWaypoint(label = label, worldX = worldX, worldZ = worldZ)
        activeWaypoint = wp
        val distM = hypot(worldX - state.worldX, worldZ - state.worldZ) * 12f
        state = state.copy(
            gpsWaypoint = wp,
            distanceToWaypointMeters = distM,
            latestEventBanner = "Rota GPS marcada: $label",
        )
    }

    fun clearGpsWaypoint() {
        activeWaypoint = null
        state = state.copy(
            gpsWaypoint = null,
            distanceToWaypointMeters = 0f,
        )
    }

    fun assignActiveFreightInPlace(offer: FreightOffer) {
        trailerType = offer.trailerType
        val hasTrailer = offer.trailerType != TrailerType.NENHUM
        val destCity = BrazilMapCatalog.cityById(offer.destCityId)
        val destYard = BrazilMapCatalog.yardByCityId(offer.destCityId)
        val distKm = hypot(destCity.worldX - state.worldX, destCity.worldZ - state.worldZ) * 1.45f
        val wp = activeWaypoint
        if (wp != null && hypot(wp.worldX - state.worldX, wp.worldZ - state.worldZ) * 12f < 350f) {
            activeWaypoint = null
        }
        state = state.copy(
            activeOffer = offer,
            trailerCoupled = hasTrailer,
            hosesConnected = hasTrailer,
            trailer1HeadingRad = state.headingRad,
            trailer2HeadingRad = state.headingRad,
            cargoIntegrity = 100f,
            destinationCityName = destCity.name,
            destYardName = destYard.companyName,
            distanceToDestKm = distKm,
            isInsideDestYard = false,
            isParkedOnDestBay = false,
            distToDestBayMeters = destYard.distanceToDockSpotMeters(state.worldX, state.worldZ),
            canDeliverAtDock = false,
            nearbyPickupCityId = null,
            nearbyPickupYardName = null,
            isInsidePickupYard = false,
            isOnPickupBay = false,
            distToPickupBayMeters = 0f,
            canPickCargoAtYard = false,
            gpsWaypoint = activeWaypoint,
            distanceToWaypointMeters = activeWaypoint?.let { hypot(it.worldX - state.worldX, it.worldZ - state.worldZ) * 12f } ?: 0f,
            latestEventBanner = "Carga engatada: ${offer.cargoName} → ${destCity.name}/${destCity.stateCode} (${offer.distanceKm.toInt()} km)!",
        )
    }

    fun clearActiveFreightInPlace(banner: String) {
        trailerType = TrailerType.NENHUM
        state = state.copy(
            activeOffer = null,
            trailerCoupled = false,
            hosesConnected = false,
            destinationCityName = null,
            destYardName = null,
            distanceToDestKm = 0f,
            isInsideDestYard = false,
            isParkedOnDestBay = false,
            distToDestBayMeters = 0f,
            canDeliverAtDock = false,
            latestEventBanner = banner,
        )
    }

    fun step(dtSec: Float, trafficDensity: Float, pxChannel: Int) {
        val dt = dtSec.coerceIn(0.001f, 0.05f)
        if (stationCooldownSec > 0f) stationCooldownSec -= dt
        pareSigaClock += dt
        val pareSigaRed = (pareSigaClock % 18f) < 9f

        // Avança ciclo de dia/noite (1 segundo real = ~1.5 minutos de jogo)
        gameTimeFloat = (gameTimeFloat + dt * 1.5f) % 1440f
        val nextMin = gameTimeFloat.toInt()

        // Atualiza limpador de para-brisa
        val nextWiperPhase = if (state.wipersActive) {
            (state.wiperPhase + dt * 3.2f) % (2f * PI.toFloat())
        } else 0f

        // Atualiza temporizador de expiração automática do banner de evento (3.5s)
        var eventBanner = state.latestEventBanner
        if (eventBanner != null) {
            if (eventBanner != lastTrackedBannerText) {
                lastTrackedBannerText = eventBanner
                eventBannerRemainingSec = 3.5f
            } else {
                eventBannerRemainingSec -= dt
                if (eventBannerRemainingSec <= 0f) {
                    eventBanner = null
                    lastTrackedBannerText = null
                    eventBannerRemainingSec = 0f
                }
            }
        } else {
            lastTrackedBannerText = null
            eventBannerRemainingSec = 0f
        }

        // Modo a Pé
        if (state.isWalkingMode) {
            val nextYaw = state.walkerYawRad - walkYawDelta * dt * 2.2f
            val walkSpeed = 4.2f
            val moveFwd = walkForwardInput * walkSpeed * dt
            val moveSide = walkStrafeInput * walkSpeed * dt
            val wx = state.walkerX + sin(nextYaw) * moveFwd + cos(nextYaw) * moveSide
            val wz = state.walkerZ + cos(nextYaw) * moveFwd - sin(nextYaw) * moveSide
            // Mantém o caminhoneiro próximo ao pátio/caminhão (até 35m)
            val dx = wx - state.worldX
            val dz = wz - state.worldZ
            val dist = hypot(dx, dz)
            val clampedX = if (dist > 35f) state.worldX + dx * (35f / dist) else wx
            val clampedZ = if (dist > 35f) state.worldZ + dz * (35f / dist) else wz
            val nearStation = findNearbyStation(clampedX, clampedZ)
            state = state.copy(
                walkerX = clampedX,
                walkerZ = clampedZ,
                walkerYawRad = nextYaw,
                wiperPhase = nextWiperPhase,
                pareSigaRedLight = pareSigaRed,
                nearbyStation = nearStation,
                latestEventBanner = eventBanner,
            )
            return
        }

        if (state.isTippedOver) {
            state = state.copy(
                speedKmh = 0f,
                rpm = 0f,
                pareSigaRedLight = pareSigaRed,
                latestEventBanner = eventBanner,
            )
            return
        }

        // Consulta estrada, pátios/garagens próximos e bioma atuais
        val roadQuery = BrazilMapCatalog.nearestRoadPoint(state.worldX, state.worldZ)
        val nearbyYards = BrazilMapCatalog.yardsAround(state.worldX, state.worldZ, 12f)
        val nearbyGarages = BrazilMapCatalog.garagesAround(state.worldX, state.worldZ, 12f)
        val insideAnyYard = nearbyYards.any { it.isInsideYard(state.worldX, state.worldZ) } ||
            nearbyGarages.any { it.isInsideYard(state.worldX, state.worldZ) }
        val biome = BrazilMapCatalog.classifyBiome(state.worldX, state.worldZ)
        val surface = if (insideAnyYard) RoadSurfaceType.DUAL_HIGHWAY else roadQuery.segment.surfaceType

        // Clima regional dinâmico 100% automático com transição suave, vento, piso molhado e trovoadas
        weatherClockSec += dt
        val weather = computeRegionalWeather(biome, nextMin, weatherClockSec)
        val targetClouds = when (weather) {
            WeatherCondition.CLEAR, WeatherCondition.HEAT_HAZE -> 0.14f
            WeatherCondition.PARTLY_CLOUDY -> 0.46f
            WeatherCondition.MIST_FOG -> 0.64f
            WeatherCondition.OVERCAST -> 0.84f
            WeatherCondition.LIGHT_RAIN -> 0.88f
            WeatherCondition.HEAVY_RAIN -> 0.96f
            WeatherCondition.THUNDERSTORM -> 1.0f
        }
        val targetRain = when (weather) {
            WeatherCondition.LIGHT_RAIN -> 0.36f
            WeatherCondition.HEAVY_RAIN -> 0.80f
            WeatherCondition.THUNDERSTORM -> 1.0f
            else -> 0f
        }
        val targetFog = when (weather) {
            WeatherCondition.MIST_FOG -> 0.62f
            WeatherCondition.THUNDERSTORM -> 0.44f
            WeatherCondition.HEAVY_RAIN -> 0.36f
            WeatherCondition.LIGHT_RAIN -> 0.22f
            WeatherCondition.OVERCAST -> 0.16f
            WeatherCondition.HEAT_HAZE -> 0.12f
            else -> biome.baseFogDensity * 0.35f
        }
        val targetWind = when (weather) {
            WeatherCondition.THUNDERSTORM -> 54f
            WeatherCondition.HEAVY_RAIN -> 36f
            WeatherCondition.LIGHT_RAIN -> 22f
            WeatherCondition.OVERCAST -> 18f
            WeatherCondition.MIST_FOG -> 7f
            else -> 11f
        }
        val wLerp = (dt * 0.65f).coerceAtMost(1f)
        currentCloudCoverage += (targetClouds - currentCloudCoverage) * wLerp
        currentRainIntensity += (targetRain - currentRainIntensity) * (dt * 0.85f).coerceAtMost(1f)
        currentFogDensity += (targetFog - currentFogDensity) * wLerp
        currentWindKmh += (targetWind - currentWindKmh) * wLerp
        currentWindAngle = (currentWindAngle + dt * 0.04f) % (2f * PI.toFloat())

        // Pista molhada acumula rápido na chuva e seca gradualmente após parar
        currentWetRoad = if (currentRainIntensity > 0.08f) {
            (currentWetRoad + dt * 0.12f * currentRainIntensity).coerceAtMost(1f)
        } else {
            val dryRate = if (weather == WeatherCondition.HEAT_HAZE) 0.055f else 0.025f
            (currentWetRoad - dt * dryRate).coerceAtLeast(0f)
        }

        // Relâmpagos e trovões durante tempestades
        currentLightningFlash = (currentLightningFlash - dt * 3.6f).coerceAtLeast(0f)
        if (weather == WeatherCondition.THUNDERSTORM) {
            lightningTimerSec -= dt
            if (lightningTimerSec <= 0f) {
                lightningTimerSec = 5.5f + Random.nextFloat() * 8.5f
                currentLightningFlash = 1.0f
                onThunderStrike?.invoke(0.75f + Random.nextFloat() * 0.25f)
            }
        }

        // Temperatura regional considerando hora do dia e resfriamento por chuva/nuvens
        val dayCurve = sin(((nextMin / 1440f) - 0.28f) * 2f * PI.toFloat())
        val tempFloat = biome.ambientTempC + dayCurve * 4.5f - currentRainIntensity * 5.0f - currentCloudCoverage * 2.2f
        val ambientTempC = tempFloat.toInt().coerceIn(4, 43)

        val rainLevel = currentRainIntensity
        val fogLevel = currentFogDensity

        // Massa total e declive da serra
        val hasLoadOnChassisOrTrailer = state.activeOffer != null && (state.trailerCoupled || trailerType == TrailerType.NENHUM)
        val cargoMass = if (hasLoadOnChassisOrTrailer) (state.activeOffer?.cargoWeightKg ?: 0f) else 0f
        val trailerMass = if (state.trailerCoupled) trailerType.tareMassKg else 0f
        val totalMassKg = truckCategory.massKg + trailerMass + cargoMass

        val speedMs = state.speedKmh / 3.6f
        val aheadX = state.worldX + sin(state.headingRad) * 0.8f
        val aheadZ = state.worldZ + cos(state.headingRad) * 0.8f
        val currentH = obbStreamer.sampleTerrainHeight(state.worldX, state.worldZ)
        val aheadH = obbStreamer.sampleTerrainHeight(aheadX, aheadZ)
        val slopeSin = ((aheadH - currentH) / (0.8f * 12f)).coerceIn(-0.35f, 0.35f)
        val pitchRad = atan2(aheadH - currentH, 0.8f * 12f)

        // Risco de atoleiro leve em terra molhada + redução de aderência no asfalto molhado + bloqueio do diferencial
        val inMud = surface == RoadSurfaceType.DIRT_ROAD && (currentRainIntensity > 0.35f || currentWetRoad > 0.55f)
        val wetGripFactor = 1f - currentWetRoad * 0.14f
        val mudGrip = if (state.diffLockActive) 0.90f else 0.62f
        val mudRollMult = if (state.diffLockActive) 1.30f else 2.4f
        val axleLiftRollMult = if (state.axleLiftActive && cargoMass < 16_000f) 0.86f else 1f
        val surfaceGrip = (if (inMud) surface.grip * mudGrip else surface.grip) * wetGripFactor
        val rollingCoeff = (if (inMud) surface.rollingResistance * mudRollMult else surface.rollingResistance * (1f + currentWetRoad * 0.08f)) * axleLiftRollMult

        // Força motriz considerando ignição, P-R-N-D, piloto automático e saúde do motor (freio nunca aciona ré)
        val hasFuel = state.fuelLiters > 0.1f
        val hosesReady = !state.trailerCoupled || trailerType == TrailerType.NENHUM || state.hosesConnected
        val canDrive = state.engineRunning && hasFuel && !state.parkingBrakeActive && hosesReady

        var nextGear = state.gear
        val nextAutoMode = state.autoDriveMode
        val effectiveBrake = brakeInput
        var nextCruiseSpeed = state.cruiseControlSpeedKmh
        if (!canDrive || effectiveBrake > 0.08f || nextGear <= 0 || (!state.isManualTransmission && nextAutoMode != AutoDriveMode.DRIVE)) {
            nextCruiseSpeed = null
        }

        var effectiveThrottle = if (canDrive) throttleInput else 0f
        if (nextCruiseSpeed != null && canDrive && throttleInput < 0.05f && effectiveBrake < 0.05f) {
            val speedErr = nextCruiseSpeed - state.speedKmh
            effectiveThrottle = ((speedErr * 0.09f) + 0.28f).coerceIn(0f, 0.92f)
        }

        if (!state.isManualTransmission) {
            when (nextAutoMode) {
                AutoDriveMode.PARK, AutoDriveMode.NEUTRAL -> {
                    nextGear = 0
                    effectiveThrottle = 0f
                }
                AutoDriveMode.REVERSE -> {
                    nextGear = -1
                    effectiveThrottle = if (canDrive) throttleInput else 0f
                }
                AutoDriveMode.DRIVE -> {
                    if (nextGear <= 0) nextGear = 1
                }
            }
        }

        val gearRatio = when {
            nextGear < 0 -> -3.2f
            nextGear == 0 -> 0f
            else -> (truckCategory.gearCount.toFloat() / nextGear.toFloat()).coerceIn(0.75f, 4.5f)
        }
        val engineHealthMult = (state.engineHealth / 100f).coerceIn(0.45f, 1f)
        val diffLockTorqueBoost = if (state.diffLockActive) 1.18f else 1f
        val maxPowerWatts = truckCategory.horsepower * 735.5f * engineHealthMult * diffLockTorqueBoost
        val driveForceN = if (nextGear == 0) {
            0f
        } else {
            val basePull = (maxPowerWatts / maxOf(abs(speedMs), 3.2f)) * effectiveThrottle * (gearRatio / 2.2f)
            if (nextGear < 0) -abs(basePull) * 0.7f else basePull
        }

        // Resistências: gravidade na serra, rolamento, arrasto, freio de pé, freio motor e freio de mão
        val opposingDir = if (speedMs > 0.05f) 1f else if (speedMs < -0.05f) -1f else 0f
        val gravityForceN = totalMassKg * 9.81f * slopeSin
        val rollingForceN = totalMassKg * 9.81f * rollingCoeff * opposingDir
        val dragForceN = 0.5f * 1.225f * 6.8f * speedMs * abs(speedMs)
        val serviceBrakeN = effectiveBrake * totalMassKg * 7.2f * surfaceGrip
        val engineBrakeN = if (state.engineBrakeActive && effectiveThrottle < 0.1f && speedMs > 2f) {
            totalMassKg * 2.1f
        } else 0f
        val parkingBrakeN = if (state.parkingBrakeActive) totalMassKg * 9.5f else 0f

        val totalResistN = rollingForceN + dragForceN + (serviceBrakeN + engineBrakeN + parkingBrakeN) * opposingDir

        val netForceN = driveForceN - gravityForceN - totalResistN
        val accelMs2 = netForceN / totalMassKg
        var nextSpeedMs = speedMs + accelMs2 * dt

        // Impede deslizamento invertido ou cruzamento de zero ao frear até parar
        if ((effectiveBrake > 0.05f || state.parkingBrakeActive) && effectiveThrottle < 0.05f && speedMs * nextSpeedMs < 0f) {
            nextSpeedMs = 0f
        }
        if (abs(speedMs) < 0.25f && abs(driveForceN - gravityForceN) < (serviceBrakeN + parkingBrakeN + 500f)) {
            nextSpeedMs = 0f
        }
        val mudMaxMult = if (inMud) (if (state.diffLockActive) 0.85f else 0.55f) else 1f
        val maxSpeedMs = (118f / 3.6f) * mudMaxMult
        nextSpeedMs = nextSpeedMs.coerceIn(-25f / 3.6f, maxSpeedMs)
        val nextSpeedKmh = nextSpeedMs * 3.6f

        // Câmbio automático inteligente
        if (!state.isManualTransmission && nextAutoMode == AutoDriveMode.DRIVE && nextGear >= 0) {
            if (nextSpeedKmh < 1f && effectiveBrake > 0.4f && effectiveThrottle < 0.05f) {
                nextGear = 1
            } else {
                val ratio = (abs(nextSpeedKmh) / 105f).coerceIn(0f, 1f)
                nextGear = (1 + (ratio * (truckCategory.gearCount - 1)).toInt()).coerceIn(1, truckCategory.gearCount)
            }
        }

        // Rotação do motor (RPM)
        val targetRpm = if (!state.engineRunning) {
            0f
        } else if (nextGear == 0) {
            700f + throttleInput * 1450f
        } else {
            val gearSpan = 105f / truckCategory.gearCount
            val localVel = abs(nextSpeedKmh) % (gearSpan * 1.15f)
            (780f + (localVel / (gearSpan * 1.15f)) * 1350f + effectiveThrottle * 280f).coerceIn(680f, 2400f)
        }

        // Direção sensível à velocidade e estabilidade lateral realista (evita tombamento abaixo de 100 km/h)
        val speedFactor = abs(nextSpeedKmh) / 20f
        val diffSteerMult = if (state.diffLockActive) 0.86f else 1f
        val maxSteerAtSpeed = ((0.54f / (1f + speedFactor * speedFactor * 0.55f)) * diffSteerMult).coerceIn(0.045f, 0.54f)
        val targetSteer = steerInput * maxSteerAtSpeed
        val steerResponse = if (abs(nextSpeedKmh) > 40f) 4.2f else 6.8f
        val steerRate = (targetSteer - state.steerAngleRad) * (dt * steerResponse).coerceAtMost(1f)
        val nextSteer = state.steerAngleRad + steerRate

        val wheelBase = if (truckCategory.canPullSemiTrailer) 4.4f else 5.0f
        // No sistema de coordenadas OpenGL (+Z frente, -X direita), virar à direita (steer > 0) reduz headingRad
        val yawRate = if (abs(nextSpeedMs) > 0.15f) -(nextSpeedMs / wheelBase) * sin(nextSteer) else 0f
        val nextHeading = state.headingRad + yawRate * dt

        // Força centrífuga vs Centro de Gravidade (COG)
        val lateralAccel = abs(nextSpeedMs * yawRate)
        val cog = if (state.trailerCoupled) trailerType.cogHeightMeters else 1.35f
        val rolloverThreshold = 9.81f * (2.25f / cog).coerceIn(0.90f, 1.60f) * (state.suspensionHealth / 100f).coerceIn(0.70f, 1f)
        val rolloverRisk = (lateralAccel / rolloverThreshold).coerceIn(0f, 1.25f)
        val targetRoll = (nextSpeedMs * yawRate * 0.032f).coerceIn(-0.26f, 0.26f)
        val nextRoll = state.rollRad + (targetRoll - state.rollRad) * (dt * 5f).coerceAtMost(1f)

        if (rolloverRisk > 1.05f && abs(nextSpeedKmh) > 95f) {
            rolloverHoldSec += dt
        } else {
            rolloverHoldSec = (rolloverHoldSec - dt * 2f).coerceAtLeast(0f)
        }
        val tipped = rolloverHoldSec >= 0.65f

        // Avanço no mundo (1 unidade = 12 metros) + colisão com muros e galpão dos pátios e garagens (portão aberto livre)
        val deltaWorld = (nextSpeedMs * dt) / 12f
        var nextX = state.worldX + sin(nextHeading) * deltaWorld
        var nextZ = state.worldZ + cos(nextHeading) * deltaWorld
        for (yard in nearbyYards) {
            val (prevLx, prevLz) = yard.toLocalMeters(state.worldX, state.worldZ)
            var (lx, lz) = yard.toLocalMeters(nextX, nextZ)
            var hitWall = false

            if (lz in -21.5f..22.5f) {
                if (lx in -23.0f..-19.9f) {
                    lx = if (prevLx >= -21.5f) -19.9f else -23.0f
                    hitWall = true
                } else if (lx in 19.9f..23.0f) {
                    lx = if (prevLx <= 21.5f) 19.9f else 23.0f
                    hitWall = true
                }
            }
            // Muro frontal com portão aberto de 14.4m no centro (-7.2m..+7.2m)
            if (kotlin.math.abs(lx) in 7.2f..22.2f && lz in -23.2f..-19.8f) {
                lz = if (prevLz >= -21.5f) -19.8f else -23.2f
                hitWall = true
            }
            // Parede frontal do galpão logístico no fundo do pátio (lz = +13.5m)
            if (kotlin.math.abs(lx) <= 17.8f && lz in 12.2f..22.0f) {
                lz = if (prevLz <= 14.0f) 12.2f else 22.0f
                hitWall = true
            }

            if (hitWall) {
                val fwdX = sin(yard.facingHeadingRad)
                val fwdZ = cos(yard.facingHeadingRad)
                val rightX = cos(yard.facingHeadingRad)
                val rightZ = -sin(yard.facingHeadingRad)
                nextX = yard.centerWorldX + (lx * rightX + lz * fwdX) / 12f
                nextZ = yard.centerWorldZ + (lx * rightZ + lz * fwdZ) / 12f
                nextSpeedMs *= 0.2f
            }
        }
        for (gar in nearbyGarages) {
            val (prevLx, prevLz) = gar.toLocalMeters(state.worldX, state.worldZ)
            var (lx, lz) = gar.toLocalMeters(nextX, nextZ)
            var hitWall = false

            if (lz in -22.2f..22.2f) {
                if (lx in -23.0f..-19.9f) {
                    lx = if (prevLx >= -21.5f) -19.9f else -23.0f
                    hitWall = true
                } else if (lx in 19.9f..23.0f) {
                    lx = if (prevLx <= 21.5f) 19.9f else 23.0f
                    hitWall = true
                }
            }
            // Muro dos fundos fechado (-21.5m) e muro frontal (+21.5m) com portão aberto de 14.4m (-7.2m..+7.2m)
            if (kotlin.math.abs(lx) <= 22.2f && lz in -23.2f..-19.8f) {
                lz = if (prevLz >= -21.5f) -19.8f else -23.2f
                hitWall = true
            }
            if (kotlin.math.abs(lx) in 7.2f..22.2f && lz in 19.8f..23.2f) {
                lz = if (prevLz <= 21.5f) 19.8f else 23.2f
                hitWall = true
            }
            // Escritório/oficina lateral da garagem (lx in [-20.5..-12.0], lz in [-18..+10])
            if (lx in -20.5f..-11.6f && lz in -18.5f..10.5f) {
                if (prevLx >= -12.0f) {
                    lx = -11.6f
                } else if (prevLz <= -18.0f) {
                    lz = -18.5f
                } else {
                    lz = 10.5f
                }
                hitWall = true
            }

            if (hitWall) {
                val fwdX = sin(gar.facingHeadingRad)
                val fwdZ = cos(gar.facingHeadingRad)
                val rightX = cos(gar.facingHeadingRad)
                val rightZ = -sin(gar.facingHeadingRad)
                nextX = gar.centerWorldX + (lx * rightX + lz * fwdX) / 12f
                nextZ = gar.centerWorldZ + (lx * rightZ + lz * fwdZ) / 12f
                nextSpeedMs *= 0.2f
            }
        }
        val finalSpeedKmh = nextSpeedMs * 3.6f
        val deltaKm = abs(nextSpeedMs * dt) / 1000f
        sessionKmDriven += deltaKm

        // Articulação da carreta e bitrem/rodotrem
        val trailer1H = if (state.trailerCoupled) {
            val diff = normalizeAngle(nextHeading - state.trailer1HeadingRad)
            state.trailer1HeadingRad + diff * (abs(deltaWorld) * 1.4f).coerceIn(0f, 1f)
        } else state.trailer1HeadingRad

        val trailer2H = if (state.trailerCoupled && trailerType.isArticulatedDouble) {
            val diff = normalizeAngle(trailer1H - state.trailer2HeadingRad)
            state.trailer2HeadingRad + diff * (abs(deltaWorld) * 1.2f).coerceIn(0f, 1f)
        } else trailer1H

        // Consumo de diesel, fadiga, fome, desgaste de pneus (menor com Rodoar / eixo erguido) e computador de bordo
        val diffFuelMult = if (state.diffLockActive) 1.08f else 1f
        val liftFuelMult = if (state.axleLiftActive && cargoMass < 16_000f) 0.94f else 1f
        val fuelBurn = if (!state.engineRunning) 0f else (0.004f + effectiveThrottle * 0.014f * (totalMassKg / 18_000f)) * diffFuelMult * liftFuelMult * dt
        val nextFuel = (state.fuelLiters - fuelBurn).coerceAtLeast(0f)
        val nextFatigue = (state.fatigue + dt * 0.14f).coerceAtMost(100f)
        val nextHunger = (state.hunger + dt * 0.10f).coerceAtMost(100f)
        val baseTireWear = if (customization.hasRodoar) 0.04f else 0.08f
        val liftTireMult = if (state.axleLiftActive && cargoMass < 16_000f) 0.72f else 1f
        val nextTire = (state.tireHealth - deltaKm * baseTireWear * liftTireMult).coerceAtLeast(5f)
        val nextEngine = (state.engineHealth - deltaKm * 0.03f).coerceAtLeast(10f)

        val roadGradePct = (slopeSin * 100f).toInt()
        if (abs(nextSpeedMs) > 2f && fuelBurn > 0f) {
            val rawKmL = ((abs(nextSpeedMs) / 1000f) / (fuelBurn / dt) * 1.45f).coerceIn(1.2f, 6.2f)
            smoothedKmPerLiter += (rawKmL - smoothedKmPerLiter) * (dt * 1.8f).coerceAtMost(1f)
        }
        val estimatedRange = (nextFuel * smoothedKmPerLiter).coerceAtLeast(0f)

        // Estações próximas, radar, buracos, balança, pedágio, Pare-e-Siga
        val nearStation = findNearbyStation(nextX, nextZ)
        var nextCargoIntegrity = state.cargoIntegrity
        var nextSuspension = state.suspensionHealth

        if (nearStation != null && nearStation.id != lastCheckedStationId && stationCooldownSec <= 0f) {
            var consumed = true
            when (nearStation.type) {
                RoadStationType.RADAR -> {
                    if (abs(nextSpeedKmh) > nearStation.speedLimitKmh + 5) {
                        val fine = 293L
                        onFineTriggered?.invoke(
                            "Excesso de velocidade (${nextSpeedKmh.toInt()} km/h em radar de ${nearStation.speedLimitKmh})",
                            fine,
                            nearStation.title,
                        )
                        eventBanner = "MULTA! Radar captou ${nextSpeedKmh.toInt()} km/h (Limite ${nearStation.speedLimitKmh})."
                    } else {
                        consumed = false
                    }
                }
                RoadStationType.BURACO -> {
                    if (abs(nextSpeedKmh) > 35f) {
                        val impact = ((abs(nextSpeedKmh) - 25f) * 0.18f).coerceIn(2f, 14f)
                        nextSuspension = (nextSuspension - impact).coerceAtLeast(10f)
                        val cargoDmg = impact * (state.activeOffer?.fragilityFactor ?: 1f)
                        nextCargoIntegrity = (nextCargoIntegrity - cargoDmg).coerceAtLeast(0f)
                        onPotholeHit?.invoke(impact)
                        eventBanner = "Buraco na pista! Suspensão -${impact.toInt()}% | Carga -${cargoDmg.toInt()}%."
                    } else {
                        consumed = false
                    }
                }
                RoadStationType.BALANCA -> {
                    val isNight = nextMin >= 1080 || nextMin < 360
                    if (isNight && state.headlights == HeadlightState.OFF) {
                        onFineTriggered?.invoke("Farol apagado à noite em posto fiscal", 195L, nearStation.title)
                        eventBanner = "Posto Fiscal: Multado por farol apagado à noite!"
                    } else if (state.activeOffer?.isOverweightRisk == true && totalMassKg > truckCategory.maxAxleWeightKg) {
                        onFineTriggered?.invoke("Excesso de peso por eixo na balança", 580L, nearStation.title)
                        eventBanner = "Balança: Excesso de peso por eixo detectado! Multa R$ 580."
                    } else {
                        eventBanner = "Balança & NF-e conferidas: Peso e documentação liberados!"
                    }
                }
                RoadStationType.PRF -> {
                    if (state.fatigue > 80f) {
                        onFineTriggered?.invoke("Motorista dirigindo além do limite de descanso", 240L, nearStation.title)
                        eventBanner = "PRF: Tempo de direção excedido! Pare no posto para descansar."
                    } else {
                        eventBanner = "Polícia Rodoviária: Fiscalização OK, boa viagem!"
                    }
                }
                RoadStationType.PEDAGIO -> {
                    onTollPaid?.invoke(nearStation.tollFeeBrl, nearStation.title)
                    eventBanner = "Pedágio ${nearStation.title}: R$ ${nearStation.tollFeeBrl} debitado."
                }
                RoadStationType.PARE_E_SIGA -> {
                    if (pareSigaRed && abs(nextSpeedKmh) > 15f) {
                        onFineTriggered?.invoke("Avanço de sinal vermelho em obra Pare e Siga", 293L, nearStation.title)
                        eventBanner = "Obra Pare e Siga: Sinal fechado! Multa aplicada."
                    } else {
                        eventBanner = "Trecho em obras: respeite a sinalização Pare e Siga."
                    }
                }
                else -> consumed = false
            }
            if (consumed) {
                lastCheckedStationId = nearStation.id
                stationCooldownSec = 6f
            }
        }

        // Atualiza Tráfego IA ao redor e resolve colisões físicas na rodovia
        if (aiCollisionCooldownSec > 0f) aiCollisionCooldownSec -= dt
        val collisionImpact = updateAiTraffic(
            dt = dt,
            truckX = nextX,
            truckZ = nextZ,
            truckHeading = nextHeading,
            truckSpeedKmh = finalSpeedKmh,
            insideAnyYard = insideAnyYard,
            density = trafficDensity,
        )
        var resolvedSpeedKmh = finalSpeedKmh
        var nextEngineHealth = nextEngine
        if (collisionImpact != null) {
            nextX = collisionImpact.correctedX
            nextZ = collisionImpact.correctedZ
            resolvedSpeedKmh = collisionImpact.correctedSpeedKmh
            nextCruiseSpeed = null
            val cargoHit = collisionImpact.severity * 9f * (state.activeOffer?.fragilityFactor ?: 1f)
            val suspHit = collisionImpact.severity * 7f
            val engHit = collisionImpact.severity * 5f
            nextCargoIntegrity = (nextCargoIntegrity - cargoHit).coerceAtLeast(0f)
            nextSuspension = (nextSuspension - suspHit).coerceAtLeast(10f)
            nextEngineHealth = (nextEngineHealth - engHit).coerceAtLeast(10f)
            onTrafficCollision?.invoke(collisionImpact.severity)
            eventBanner = if (state.activeOffer != null) {
                "Colisão na pista! Carga -${cargoHit.toInt()}% • Reduza e mantenha distância."
            } else {
                "Colisão com veículo na pista! Lataria e suspensão avariadas."
            }
        }

        // Alerta antecipado de radar próximo à frente (~140m)
        val fwdX = sin(nextHeading)
        val fwdZ = cos(nextHeading)
        var radarAlertDistM: Float? = null
        val nearbyStationsSearch = BrazilMapCatalog.stationsAround(nextX, nextZ, 12.5f)
        for (stItem in nearbyStationsSearch) {
            if (stItem.type == RoadStationType.RADAR) {
                val dx = stItem.worldX - nextX
                val dz = stItem.worldZ - nextZ
                val dot = dx * fwdX + dz * fwdZ
                val distM = hypot(dx, dz) * 12f
                if (dot > 0f && distM in 22f..145f) {
                    if (radarAlertDistM == null || distM < radarAlertDistM) {
                        radarAlertDistM = distM
                    }
                }
            }
        }

        // Alertas periódicos do Rádio PX offline
        pxTimerSec -= dt
        if (pxTimerSec <= 0f) {
            pxTimerSec = 22f + Random.nextFloat() * 14f
            emitSimulatedPxMessage(pxChannel, roadQuery.segment.code, weather, nearStation)
        }

        // Distância até o destino e verificação obrigatória de entrada no pátio + parada na vaga demarcada
        val destCity = state.activeOffer?.let { BrazilMapCatalog.cityById(it.destCityId) }
        val destYard = destCity?.let { BrazilMapCatalog.yardByCityId(it.id) }
        val distDestKm = if (destCity != null) {
            hypot(destCity.worldX - nextX, destCity.worldZ - nextZ) * 1.45f
        } else 0f
        val isInDestYard = destYard != null && destYard.isInsideYard(nextX, nextZ)
        val trailerWorldX = nextX - sin(trailer1H) * (7.2f / 12f)
        val trailerWorldZ = nextZ - cos(trailer1H) * (7.2f / 12f)
        val isOnDestBay = destYard != null && isInDestYard && (
            destYard.isOnDockSpot(nextX, nextZ) ||
                (state.trailerCoupled && trailerType != TrailerType.NENHUM && destYard.isOnDockSpot(trailerWorldX, trailerWorldZ))
            )
        val distToBayM = destYard?.distanceToDockSpotMeters(nextX, nextZ) ?: 0f
        val canDeliver = destYard != null && isInDestYard && isOnDestBay && abs(resolvedSpeedKmh) < 2.5f

        // Sem carga ativa: qualquer empresa próxima permite entrar no pátio, parar na marcação e escolher fretes
        val pickupYard = if (state.activeOffer == null) {
            BrazilMapCatalog.yardsAround(nextX, nextZ, 22f).minByOrNull { it.distanceToDockSpotMeters(nextX, nextZ) }
        } else null
        val isInPickupYard = pickupYard != null && pickupYard.isInsideYard(nextX, nextZ)
        val isOnPickupSpot = pickupYard != null && isInPickupYard && pickupYard.isOnDockSpot(nextX, nextZ)
        val distToPickupBayM = pickupYard?.distanceToDockSpotMeters(nextX, nextZ) ?: 0f
        val canPickCargo = pickupYard != null && isInPickupYard && isOnPickupSpot && abs(resolvedSpeedKmh) < 2.5f

        val wp = activeWaypoint
        var wpDistM = if (wp != null) hypot(wp.worldX - nextX, wp.worldZ - nextZ) * 12f else 0f
        if (wp != null && wpDistM < 18f) {
            activeWaypoint = null
            wpDistM = 0f
            eventBanner = "Você chegou ao ponto marcado no GPS: ${wp.label}!"
        }

        if (eventBanner != null && eventBanner != lastTrackedBannerText) {
            lastTrackedBannerText = eventBanner
            eventBannerRemainingSec = 3.5f
        }

        val roadLabel = "${roadQuery.segment.code} • ${roadQuery.segment.name}"
        state = state.copy(
            worldX = nextX,
            worldZ = nextZ,
            worldY = currentH,
            headingRad = nextHeading,
            pitchRad = pitchRad,
            rollRad = nextRoll,
            steerAngleRad = nextSteer,
            speedKmh = resolvedSpeedKmh,
            throttleLevel = effectiveThrottle,
            rpm = targetRpm,
            gear = nextGear,
            autoDriveMode = nextAutoMode,
            wiperPhase = nextWiperPhase,
            trailer1HeadingRad = trailer1H,
            trailer2HeadingRad = trailer2H,
            isTippedOver = tipped,
            isBoggedInMud = inMud,
            pareSigaRedLight = pareSigaRed,
            rolloverRisk = rolloverRisk,
            cargoIntegrity = nextCargoIntegrity,
            fuelLiters = nextFuel,
            engineHealth = nextEngineHealth,
            tireHealth = nextTire,
            suspensionHealth = nextSuspension,
            fatigue = nextFatigue,
            hunger = nextHunger,
            gameTimeMinutes = nextMin,
            currentBiome = biome,
            currentHighwayLabel = roadLabel,
            currentSurface = surface,
            weather = weather,
            cloudCoverage = currentCloudCoverage,
            rainIntensity = rainLevel,
            wetRoadFactor = currentWetRoad,
            fogDensity = fogLevel,
            windSpeedKmh = currentWindKmh,
            windAngleRad = currentWindAngle,
            ambientTempC = ambientTempC,
            lightningFlash = currentLightningFlash,
            nearbyStation = nearStation,
            destinationCityName = destCity?.name,
            destYardName = destYard?.companyName,
            distanceToDestKm = distDestKm,
            isInsideDestYard = isInDestYard,
            isParkedOnDestBay = isOnDestBay,
            distToDestBayMeters = distToBayM,
            canDeliverAtDock = canDeliver,
            nearbyPickupCityId = pickupYard?.cityId,
            nearbyPickupYardName = pickupYard?.companyName,
            isInsidePickupYard = isInPickupYard,
            isOnPickupBay = isOnPickupSpot,
            distToPickupBayMeters = distToPickupBayM,
            canPickCargoAtYard = canPickCargo,
            loadedObbSectors = obbStreamer.loadedSectorCount(),
            gpsWaypoint = activeWaypoint,
            distanceToWaypointMeters = wpDistM,
            cruiseControlSpeedKmh = nextCruiseSpeed,
            currentSpeedLimitKmh = roadQuery.segment.speedLimitKmh,
            nearbySpeedCameraMeters = radarAlertDistM,
            roadGradePercent = roadGradePct,
            instantKmPerLiter = smoothedKmPerLiter,
            estimatedRangeKm = estimatedRange,
            latestEventBanner = eventBanner,
        )
    }

    fun getSessionKmDriven(): Float = sessionKmDriven

    @androidx.annotation.VisibleForTesting
    internal fun snapToPositionForTesting(wx: Float, wz: Float, heading: Float) {
        state = state.copy(
            worldX = wx,
            worldZ = wz,
            headingRad = heading,
            trailer1HeadingRad = heading,
            trailer2HeadingRad = heading,
            speedKmh = 0f,
        )
    }

    private data class TrafficCollisionResult(
        val correctedX: Float,
        val correctedZ: Float,
        val correctedSpeedKmh: Float,
        val severity: Float,
    )

    private fun updateAiTraffic(
        dt: Float,
        truckX: Float,
        truckZ: Float,
        truckHeading: Float,
        truckSpeedKmh: Float,
        insideAnyYard: Boolean,
        density: Float,
    ): TrafficCollisionResult? {
        val activeCount = (aiTraffic.size * density).toInt().coerceIn(0, aiTraffic.size)
        var collisionResult: TrafficCollisionResult? = null
        val truckFwdX = sin(truckHeading)
        val truckFwdZ = cos(truckHeading)

        for (i in 0 until activeCount) {
            val v = aiTraffic[i]
            val baseTargetSpeed = when (v.type) {
                1 -> 62f // Ônibus
                2 -> 56f // Caminhão
                else -> 68f // Carro
            } + (i % 3) * 4f

            // Verifica veículo à frente ou caminhão do jogador na mesma faixa para frear suavemente
            val dxPlayer = truckX - v.worldX
            val dzPlayer = truckZ - v.worldZ
            val distPlayerM = hypot(dxPlayer, dzPlayer) * 12f
            val fwdDotPlayer = (dxPlayer * sin(v.headingRad) + dzPlayer * cos(v.headingRad)) * 12f
            val latDistPlayer = abs(-dxPlayer * cos(v.headingRad) + dzPlayer * sin(v.headingRad)) * 12f
            var shouldBrake = fwdDotPlayer in 4f..26f && latDistPlayer < 2.8f

            if (!shouldBrake) {
                for (j in 0 until activeCount) {
                    if (j == i) continue
                    val other = aiTraffic[j]
                    val dxO = other.worldX - v.worldX
                    val dzO = other.worldZ - v.worldZ
                    val fwdO = (dxO * sin(v.headingRad) + dzO * cos(v.headingRad)) * 12f
                    val latO = abs(-dxO * cos(v.headingRad) + dzO * sin(v.headingRad)) * 12f
                    if (fwdO in 4f..22f && latO < 2.4f && abs(normalizeAngle(other.headingRad - v.headingRad)) < 0.7f) {
                        shouldBrake = true
                        break
                    }
                }
            }

            v.braking = shouldBrake
            val targetSpeed = if (shouldBrake) 12f else baseTargetSpeed
            v.speedKmh += (targetSpeed - v.speedKmh) * (dt * if (shouldBrake) 3.8f else 1.6f).coerceAtMost(1f)

            // Avança e acompanha exatamente o traçado curvo da rodovia
            val stepWorld = ((v.speedKmh / 3.6f) * dt) / 12f
            val candX = v.worldX + sin(v.headingRad) * stepWorld
            val candZ = v.worldZ + cos(v.headingRad) * stepWorld
            val road = BrazilMapCatalog.nearestRoadPoint(candX, candZ)
            if (road.distanceFromCenter < 3.5f) {
                val desiredH = if (v.laneSign > 0f) road.roadHeadingRad else road.roadHeadingRad + PI.toFloat()
                val hDiff = normalizeAngle(desiredH - v.headingRad)
                v.headingRad = normalizeAngle(v.headingRad + hDiff * (dt * 4.5f).coerceAtMost(1f))
                val laneOffsetWorld = (v.laneSign * 2.55f) / 12f
                val targetX = road.roadX - cos(road.roadHeadingRad) * laneOffsetWorld
                val targetZ = road.roadZ + sin(road.roadHeadingRad) * laneOffsetWorld
                v.worldX = candX + (targetX - candX) * (dt * 4.2f).coerceAtMost(1f)
                v.worldZ = candZ + (targetZ - candZ) * (dt * 4.2f).coerceAtMost(1f)
            } else {
                v.worldX = candX
                v.worldZ = candZ
            }

            // Colisão física real com o caminhão do jogador na pista
            val hitRadiusM = when (v.type) {
                1 -> 5.8f
                2 -> 5.2f
                else -> 4.3f
            }
            if (!insideAnyYard && distPlayerM < hitRadiusM) {
                val nx = if (distPlayerM > 0.1f) dxPlayer / (distPlayerM / 12f) else truckFwdX
                val nz = if (distPlayerM > 0.1f) dzPlayer / (distPlayerM / 12f) else truckFwdZ
                val pushWorld = ((hitRadiusM - distPlayerM) + 0.6f) / 12f
                val corrX = truckX + nx * pushWorld * 0.6f
                val corrZ = truckZ + nz * pushWorld * 0.6f
                v.worldX -= nx * pushWorld * 0.6f
                v.worldZ -= nz * pushWorld * 0.6f
                v.speedKmh *= 0.3f
                v.braking = true

                val relSpeedKmh = abs(truckSpeedKmh - v.speedKmh * cos(normalizeAngle(v.headingRad - truckHeading)))
                if (aiCollisionCooldownSec <= 0f && (relSpeedKmh > 6f || abs(truckSpeedKmh) > 6f)) {
                    aiCollisionCooldownSec = 1.4f
                    val severity = (relSpeedKmh / 65f).coerceIn(0.20f, 1.25f)
                    collisionResult = TrafficCollisionResult(
                        correctedX = corrX,
                        correctedZ = corrZ,
                        correctedSpeedKmh = truckSpeedKmh * 0.35f,
                        severity = severity,
                    )
                }
            }

            // Recicla veículos que ficaram muito distantes atrás ou longe demais
            if (hypot(v.worldX - truckX, v.worldZ - truckZ) > 95f) {
                val spawnDistWorld = ((if (v.laneSign > 0f) 48f else 72f) + (i * 14f)) / 12f
                val roadGuess = BrazilMapCatalog.nearestRoadPoint(truckX + truckFwdX * spawnDistWorld, truckZ + truckFwdZ * spawnDistWorld)
                val side = (v.laneSign * 2.55f) / 12f
                v.worldX = roadGuess.roadX - cos(roadGuess.roadHeadingRad) * side
                v.worldZ = roadGuess.roadZ + sin(roadGuess.roadHeadingRad) * side
                v.headingRad = if (v.laneSign > 0f) roadGuess.roadHeadingRad else roadGuess.roadHeadingRad + PI.toFloat()
                v.speedKmh = baseTargetSpeed
                v.braking = false
            }
        }
        return collisionResult
    }

    private fun findNearbyStation(wx: Float, wz: Float): RoadsideStation? =
        BrazilMapCatalog.nearestStationWithin(wx, wz)

    private fun computeRegionalWeather(biome: BiomeType, timeMin: Int, weatherClockSec: Float): WeatherCondition {
        val phase = ((timeMin / 90) + (weatherClockSec / 45f).toInt()) % 8
        val isMorning = timeMin in 300..540
        val isAfternoon = timeMin in 810..1110
        return when (biome) {
            BiomeType.CAATINGA -> when (phase) {
                7 -> WeatherCondition.PARTLY_CLOUDY
                else -> if (timeMin in 540..1050) WeatherCondition.HEAT_HAZE else WeatherCondition.CLEAR
            }
            BiomeType.AMAZONIA -> when (phase) {
                0, 4 -> if (isAfternoon) WeatherCondition.THUNDERSTORM else WeatherCondition.HEAVY_RAIN
                1, 5 -> WeatherCondition.LIGHT_RAIN
                2 -> WeatherCondition.OVERCAST
                else -> WeatherCondition.PARTLY_CLOUDY
            }
            BiomeType.PAMPAS, BiomeType.MATA_ATLANTICA -> when {
                isMorning && (phase % 2 == 0) -> WeatherCondition.MIST_FOG
                phase == 2 -> WeatherCondition.LIGHT_RAIN
                phase == 5 -> WeatherCondition.HEAVY_RAIN
                phase == 6 -> WeatherCondition.THUNDERSTORM
                phase == 3 -> WeatherCondition.OVERCAST
                phase == 1 -> WeatherCondition.PARTLY_CLOUDY
                else -> WeatherCondition.CLEAR
            }
            BiomeType.LITORAL -> when (phase) {
                2 -> WeatherCondition.LIGHT_RAIN
                6 -> WeatherCondition.HEAVY_RAIN
                3, 7 -> WeatherCondition.PARTLY_CLOUDY
                else -> WeatherCondition.CLEAR
            }
            BiomeType.CERRADO -> when (phase) {
                4 -> WeatherCondition.PARTLY_CLOUDY
                6 -> if (isAfternoon) WeatherCondition.THUNDERSTORM else WeatherCondition.OVERCAST
                else -> WeatherCondition.CLEAR
            }
        }
    }

    private fun emitSimulatedPxMessage(
        channel: Int,
        roadCode: String,
        weather: WeatherCondition,
        nearStation: RoadsideStation?,
    ) {
        val msgs = listOf(
            "QAP positivo! Pista molhada na $roadCode, cuidado na descida da serra.",
            "Atenção turma do trecho: obra Pare e Siga mais à frente na $roadCode.",
            "Balança e PRF abertas no km seguinte, confere a nota e o farol baixo!",
            "Alguém no QRA? Tem radar móvel escondido depois da curva, tira o pé!",
            "Chuva apertando no trecho, quem tá de bitrem segura no freio motor.",
            if (nearStation != null) "Movimento tranquilo aqui perto de ${nearStation.title}." else "Posto com diesel barato e restaurante bom logo adiante!",
        )
        val handles = listOf("Tubarão-PR", "Gaúcho da Serra", "Mineiro 1113", "Baiano da 116", "Corujão SP", "Nortista BR-230")
        onPxAlert?.invoke(
            PxRadioAlert(
                id = (System.currentTimeMillis() and 0xFFFF).toInt(),
                channel = channel,
                senderName = handles.random(),
                message = msgs.random(),
            )
        )
    }

    private fun normalizeAngle(a: Float): Float {
        var r = a
        while (r > PI) r -= (2f * PI.toFloat())
        while (r < -PI) r += (2f * PI.toFloat())
        return r
    }
}
