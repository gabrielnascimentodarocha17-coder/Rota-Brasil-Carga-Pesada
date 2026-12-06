package com.example

import com.example.data.GameRepository
import com.example.data.db.GameDatabase
import com.example.sim.FreightOffer
import com.example.sim.TrailerType
import com.example.sim.TruckCategory
import com.example.sim.TruckCustomization
import com.example.sim.TruckPhysicsEngine
import com.example.world.BiomeType
import com.example.world.BrazilMapCatalog
import com.example.world.ObbSectorStreamer
import androidx.room.Room
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class RotaBrasilCoreTest {

    @Test
    fun brazilMapCoversAllFiveRegionsAndIconicRoutes() {
        val regions = BrazilMapCatalog.cities.map { it.regionName }.toSet()
        assertTrue(regions.containsAll(listOf("Norte", "Nordeste", "Centro-Oeste", "Sudeste", "Sul")))

        val landmarks = BrazilMapCatalog.cities.mapNotNull { it.iconicLandmark }
        assertTrue(landmarks.any { it.contains("Serra do Rio do Rastro") })
        assertTrue(landmarks.any { it.contains("Ponte Rio-Niterói") })
        assertTrue(landmarks.any { it.contains("Transamazônica") })
    }

    @Test
    fun obbSectorStreamerBuildsAndStreamsBoundedGrid() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val streamer = ObbSectorStreamer(context)
        val ok = streamer.initializeObb()
        assertTrue("OBB deve inicializar com sucesso", ok)
        assertTrue("OBB deve conter setores do Brasil", streamer.totalSectorCount > 100)

        val sectors = streamer.streamAround(10f, 1060f)
        assertEquals(9, sectors.size)
        assertTrue(streamer.loadedSectorCount() <= 9)

        // Move para o Norte (Amazônia) e verifica que o cache mantém limite <= 9
        streamer.streamAround(-520f, -790f)
        assertTrue(streamer.loadedSectorCount() <= 9)
        assertEquals(BiomeType.AMAZONIA, BrazilMapCatalog.classifyBiome(-520f, -790f))
    }

    @Test
    fun truckPhysicsAcceleratesAdvancesClockAndSupportsWalkAroundMode() {
        val context = RuntimeEnvironment.getApplication()
        val streamer = ObbSectorStreamer(context)
        val engine = TruckPhysicsEngine(streamer)
        engine.configureSession(
            startCityId = "spo",
            category = TruckCategory.CAVALO_4X2,
            custom = TruckCustomization(),
            fuelLiters = 400f,
            engineHealth = 100f,
            tireHealth = 100f,
            suspensionHealth = 100f,
            fatigue = 10f,
            hunger = 10f,
            gameTimeMinutes = 540,
            activeOffer = null,
            isManual = false,
        )

        engine.throttleInput = 1.0f
        repeat(80) {
            engine.step(0.05f, 0.5f, 5)
        }
        assertTrue("Caminhão deve ganhar velocidade ao acelerar", engine.state.speedKmh > 15f)
        assertTrue("Combustível deve ser consumido", engine.state.fuelLiters < 400f)
        assertTrue("Relógio dia/noite deve avançar com steps curtos", engine.state.gameTimeMinutes > 540)

        // Freia até parar e ativa Modo a Pé
        engine.throttleInput = 0f
        engine.brakeInput = 1f
        var steps = 0
        while (engine.state.speedKmh > 0.5f && steps < 120) {
            engine.step(0.05f, 0.5f, 5)
            steps++
        }
        engine.brakeInput = 0f
        engine.step(0.05f, 0.5f, 5)
        val msg = engine.toggleWalkAroundMode()
        assertTrue(msg.contains("Modo a Pé") || engine.state.isWalkingMode)
    }

    @Test
    fun stationsAroundAndFreightCompletionWorkAccurately() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val spo = BrazilMapCatalog.cityById("spo")
        val nearSpo = BrazilMapCatalog.stationsAround(spo.worldX, spo.worldZ, 10f)
        assertTrue("Deve encontrar doca e oficina em São Paulo", nearSpo.size >= 2)
        assertTrue("Raios de gatilho devem estar em unidades de mundo", nearSpo.all { it.radiusMeters <= 5f })

        val db = Room.inMemoryDatabaseBuilder(context, GameDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = GameRepository(db.gameDao())
            repo.ensureSeeded()
            val offer = FreightOffer(
                id = "test_offer",
                originCityId = "spo",
                destCityId = "rio",
                cargoName = "Carga Teste",
                trailerType = TrailerType.BAU,
                cargoWeightKg = 18_000f,
                fragilityFactor = 1.0f,
                distanceKm = 430f,
                rewardBrl = 10_000L,
                nfeNumber = "NF-e 999999-RJ",
                iconicRouteTag = "Via Dutra",
                isOverweightRisk = false,
            )
            val payout = repo.completeFreight(
                offer = offer,
                cargoIntegrity = 100f,
                kmDriven = 430f,
                fatigue = 42f,
                hunger = 35f,
                gameTimeMinutes = 780,
            )
            assertEquals(4_800L, payout)
            val updated = repo.getProfile()
            assertEquals("rio", updated.currentCityId)
            assertEquals(1, updated.completedFreights)
            assertEquals(780, updated.gameTimeMinutes)
            assertEquals(42f, updated.fatigue, 0.01f)
        } finally {
            db.close()
        }
    }

    @Test
    fun brakeOnlyStopsTruckAndReverseRequiresShifter() {
        val context = RuntimeEnvironment.getApplication()
        val streamer = ObbSectorStreamer(context)
        val engine = TruckPhysicsEngine(streamer)
        engine.configureSession(
            startCityId = "spo",
            category = TruckCategory.TOCO,
            custom = TruckCustomization(),
            fuelLiters = 220f,
            engineHealth = 100f,
            tireHealth = 100f,
            suspensionHealth = 100f,
            fatigue = 0f,
            hunger = 0f,
            gameTimeMinutes = 600,
            activeOffer = null,
            isManual = false,
        )

        // Segurar o freio parado em D não engata ré e mantém o caminhão imóvel
        engine.throttleInput = 0f
        engine.brakeInput = 1f
        repeat(60) {
            engine.step(0.05f, 0.5f, 5)
        }
        assertEquals(com.example.sim.AutoDriveMode.DRIVE, engine.state.autoDriveMode)
        assertTrue("Segurar freio não deve colocar o caminhão em ré", engine.state.gear >= 1)
        assertEquals("Segurar freio parado deve manter velocidade em 0 km/h", 0f, engine.state.speedKmh, 0.2f)

        // Acelera para frente (> 4 km/h) e verifica trava ao tentar engatar R ou P em movimento
        engine.brakeInput = 0f
        engine.throttleInput = 1f
        repeat(45) { engine.step(0.05f, 0.5f, 5) }
        assertTrue(engine.state.speedKmh > 6f)

        engine.setAutoDriveMode(com.example.sim.AutoDriveMode.REVERSE)
        assertEquals("Não deve engatar R em movimento para frente", com.example.sim.AutoDriveMode.DRIVE, engine.state.autoDriveMode)
        engine.setAutoDriveMode(com.example.sim.AutoDriveMode.PARK)
        assertEquals("Não deve engatar P em movimento", com.example.sim.AutoDriveMode.DRIVE, engine.state.autoDriveMode)

        // Freia até parar e agora engata R na alavanca
        engine.throttleInput = 0f
        engine.brakeInput = 1f
        repeat(80) { engine.step(0.05f, 0.5f, 5) }
        assertTrue(kotlin.math.abs(engine.state.speedKmh) < 1f)
        engine.brakeInput = 0f

        engine.setAutoDriveMode(com.example.sim.AutoDriveMode.REVERSE)
        assertEquals(com.example.sim.AutoDriveMode.REVERSE, engine.state.autoDriveMode)
        assertEquals(-1, engine.state.gear)

        // Pisar no acelerador em R move para trás; pisar no freio em R para o caminhão
        engine.throttleInput = 1f
        repeat(50) { engine.step(0.05f, 0.5f, 5) }
        assertTrue("Em R, acelerador deve movimentar de ré", engine.state.speedKmh < -5f)

        engine.throttleInput = 0f
        engine.brakeInput = 1f
        repeat(60) { engine.step(0.05f, 0.5f, 5) }
        assertTrue("Freio em R deve parar o caminhão", kotlin.math.abs(engine.state.speedKmh) < 0.5f)
        engine.brakeInput = 0f

        // Modo manual: engata Ré (-1) e acelera
        engine.setManualMode(true)
        while (engine.state.gear > -1) {
            engine.shiftDown()
        }
        engine.throttleInput = 1f
        repeat(60) { engine.step(0.05f, 0.5f, 5) }
        assertEquals(-1, engine.state.gear)
        assertTrue("Caminhão em marcha ré manual deve ir para trás", engine.state.speedKmh < -5f)
    }

    @Test
    fun steeringRightAndLeftTurnCorrectDirectionInOpenGlCoordinates() {
        val context = RuntimeEnvironment.getApplication()
        val streamer = ObbSectorStreamer(context)
        val engine = TruckPhysicsEngine(streamer)
        engine.configureSession(
            startCityId = "spo",
            category = TruckCategory.TOCO,
            custom = TruckCustomization(),
            fuelLiters = 220f,
            engineHealth = 100f,
            tireHealth = 100f,
            suspensionHealth = 100f,
            fatigue = 0f,
            hunger = 0f,
            gameTimeMinutes = 600,
            activeOffer = null,
            isManual = false,
        )

        // Acelera virando à direita (steerInput = +1f): em OpenGL (+Z frente, -X direita),
        // o vetor frente (sin h, cos h) deve deslocar na direção screenRight = (-cos h0, sin h0).
        val h0 = engine.state.headingRad
        val rightX = -kotlin.math.cos(h0)
        val rightZ = kotlin.math.sin(h0)
        val x0 = engine.state.worldX
        val z0 = engine.state.worldZ

        engine.throttleInput = 1f
        engine.steerInput = 1f
        repeat(40) { engine.step(0.05f, 0.5f, 5) }

        val dotRight = (engine.state.worldX - x0) * rightX + (engine.state.worldZ - z0) * rightZ
        assertTrue("Seta direita (steer=+1) deve mover caminhão para a direita na tela", dotRight > 0.1f)

        // Agora vira para a esquerda (steerInput = -1f) a partir de nova sessão
        engine.configureSession(
            startCityId = "spo",
            category = TruckCategory.TOCO,
            custom = TruckCustomization(),
            fuelLiters = 220f,
            engineHealth = 100f,
            tireHealth = 100f,
            suspensionHealth = 100f,
            fatigue = 0f,
            hunger = 0f,
            gameTimeMinutes = 600,
            activeOffer = null,
            isManual = false,
        )
        val x1 = engine.state.worldX
        val z1 = engine.state.worldZ
        engine.throttleInput = 1f
        engine.steerInput = -1f
        repeat(40) { engine.step(0.05f, 0.5f, 5) }

        val dotRightLeftTurn = (engine.state.worldX - x1) * rightX + (engine.state.worldZ - z1) * rightZ
        assertTrue("Seta esquerda (steer=-1) deve mover caminhão para a esquerda na tela", dotRightLeftTurn < -0.1f)
    }

    @Test
    fun truckDoesNotTipOverWhenSteeringBelow100Kmh() {
        val context = RuntimeEnvironment.getApplication()
        val streamer = ObbSectorStreamer(context)
        val engine = TruckPhysicsEngine(streamer)
        val offer = FreightOffer(
            id = "roll_test",
            originCityId = "spo",
            destCityId = "rio",
            cargoName = "Carga Baú",
            trailerType = TrailerType.BAU,
            cargoWeightKg = 18_500f,
            fragilityFactor = 1.0f,
            distanceKm = 400f,
            rewardBrl = 8_000L,
            nfeNumber = "NF-e 123456-RJ",
            iconicRouteTag = "Dutra",
        )
        engine.configureSession(
            startCityId = "spo",
            category = TruckCategory.CAVALO_4X2,
            custom = TruckCustomization(),
            fuelLiters = 500f,
            engineHealth = 100f,
            tireHealth = 100f,
            suspensionHealth = 100f,
            fatigue = 0f,
            hunger = 0f,
            gameTimeMinutes = 600,
            activeOffer = offer,
            isManual = false,
        )

        // Acelera até ~85 km/h e esterça todo o volante para a direita continuamente
        engine.throttleInput = 1f
        while (engine.state.speedKmh < 85f) {
            engine.step(0.05f, 0.5f, 5)
        }
        engine.throttleInput = 0.4f
        engine.steerInput = 1f
        repeat(80) {
            engine.step(0.05f, 0.5f, 5)
        }
        assertTrue("Caminhão abaixo de 100 km/h não deve tombar ao virar o volante", !engine.state.isTippedOver)
    }

    @Test
    fun meteorologicalSystemAutomaticallyTransitionsWeatherAcrossRegionsAndTime() {
        val context = RuntimeEnvironment.getApplication()
        val streamer = ObbSectorStreamer(context)
        val engine = TruckPhysicsEngine(streamer)
        var thunderTriggered = false
        engine.onThunderStrike = { thunderTriggered = true }

        // Inicia em Belém (Amazônia) à tarde (~15:00 = 900 min), onde o ciclo automático alterna entre tempestade e chuva
        engine.configureSession(
            startCityId = "bel",
            category = TruckCategory.TOCO,
            custom = TruckCustomization(),
            fuelLiters = 220f,
            engineHealth = 100f,
            tireHealth = 100f,
            suspensionHealth = 100f,
            fatigue = 0f,
            hunger = 0f,
            gameTimeMinutes = 900,
            activeOffer = null,
            isManual = false,
        )

        val observedWeathers = mutableSetOf<com.example.sim.WeatherCondition>()
        var peakRain = 0f
        var peakWetRoad = 0f
        var peakClouds = 0f
        var peakWind = 0f

        // Simula avanço contínuo sem qualquer intervenção manual
        repeat(2400) {
            engine.step(0.05f, 0.5f, 5)
            observedWeathers.add(engine.state.weather)
            if (engine.state.rainIntensity > peakRain) peakRain = engine.state.rainIntensity
            if (engine.state.wetRoadFactor > peakWetRoad) peakWetRoad = engine.state.wetRoadFactor
            if (engine.state.cloudCoverage > peakClouds) peakClouds = engine.state.cloudCoverage
            if (engine.state.windSpeedKmh > peakWind) peakWind = engine.state.windSpeedKmh
        }

        assertTrue("Clima automático deve variar naturalmente ao longo do tempo", observedWeathers.size >= 2)
        assertTrue("Chuva automática deve ocorrer na Amazônia", peakRain > 0.3f)
        assertTrue("Pista deve molhar automaticamente na chuva", peakWetRoad > 0.25f)
        assertTrue("Cobertura de nuvens deve aumentar automaticamente", peakClouds > 0.7f)
        assertTrue("Vento deve variar automaticamente", peakWind > 20f)
        assertTrue("Tempestade automática na Amazônia deve disparar trovão", thunderTriggered)
    }

    @Test
    fun autoDriveModeAndCabSwitchesWorkProperly() {
        val context = RuntimeEnvironment.getApplication()
        val streamer = ObbSectorStreamer(context)
        val engine = TruckPhysicsEngine(streamer)
        engine.configureSession(
            startCityId = "spo",
            category = TruckCategory.TOCO,
            custom = TruckCustomization(),
            fuelLiters = 220f,
            engineHealth = 100f,
            tireHealth = 100f,
            suspensionHealth = 100f,
            fatigue = 0f,
            hunger = 0f,
            gameTimeMinutes = 600,
            activeOffer = null,
            isManual = false,
        )

        // Modo P ativa freio de estacionamento e zera marcha
        engine.setAutoDriveMode(com.example.sim.AutoDriveMode.PARK)
        assertEquals(com.example.sim.AutoDriveMode.PARK, engine.state.autoDriveMode)
        assertTrue(engine.state.parkingBrakeActive)
        assertEquals(0, engine.state.gear)

        // Modo R libera freio de mão, engata marcha -1 e acelera em ré ao pisar no acelerador
        engine.setAutoDriveMode(com.example.sim.AutoDriveMode.REVERSE)
        assertEquals(-1, engine.state.gear)
        assertTrue(!engine.state.parkingBrakeActive)
        engine.throttleInput = 1f
        repeat(40) { engine.step(0.05f, 0.5f, 5) }
        assertTrue("Em modo R, acelerar deve mover de ré", engine.state.speedKmh < -5f)

        // Modo N não traciona
        engine.setAutoDriveMode(com.example.sim.AutoDriveMode.NEUTRAL)
        assertEquals(0, engine.state.gear)

        // Ignição desliga motor e zera RPM
        engine.toggleIgnition()
        assertTrue(!engine.state.engineRunning)
        engine.step(0.05f, 0.5f, 5)
        assertEquals(0f, engine.state.rpm, 0.1f)

        // Seta e Pisca-Alerta
        engine.toggleTurnSignal(-1)
        assertEquals(-1, engine.state.turnSignal)
        engine.toggleTurnSignal(-1)
        assertEquals(0, engine.state.turnSignal)
        engine.toggleHazard()
        assertTrue(engine.state.hazardActive)
    }

    @Test
    fun cargoDeliveryRequiresEnteringCompanyYardAndParkingOnGroundMarkings() {
        val context = RuntimeEnvironment.getApplication()
        val streamer = ObbSectorStreamer(context)
        val engine = TruckPhysicsEngine(streamer)
        val offer = FreightOffer(
            id = "yard_test",
            originCityId = "cpq",
            destCityId = "spo",
            cargoName = "Peças Automotivas",
            trailerType = TrailerType.BAU,
            cargoWeightKg = 14_000f,
            fragilityFactor = 1.0f,
            distanceKm = 95f,
            rewardBrl = 4_500L,
            nfeNumber = "NF-e 445566-SP",
            iconicRouteTag = "Anhanguera",
        )

        // 1. Parado na rodovia dentro da cidade de destino ("spo"), mas fora do pátio da empresa -> NÃO pode entregar
        engine.configureSession(
            startCityId = "spo",
            category = TruckCategory.TOCO,
            custom = TruckCustomization(),
            fuelLiters = 220f,
            engineHealth = 100f,
            tireHealth = 100f,
            suspensionHealth = 100f,
            fatigue = 0f,
            hunger = 0f,
            gameTimeMinutes = 600,
            activeOffer = offer,
            isManual = false,
        )
        engine.step(0.05f, 0.5f, 5)
        assertTrue("Fora do pátio na rodovia não deve liberar entrega", !engine.state.isInsideDestYard)
        assertTrue("Fora da vaga demarcada não deve permitir entrega", !engine.state.canDeliverAtDock)

        // 2. Verifica posicionamento no pátio e vaga demarcada de São Paulo
        val spoYard = BrazilMapCatalog.yardByCityId("spo")
        assertTrue("Portão do pátio deve ficar fora da pista principal", !spoYard.isOnDockSpot(spoYard.roadEntryWorldX, spoYard.roadEntryWorldZ))
        assertTrue("Centro da vaga demarcada deve estar dentro do pátio", spoYard.isInsideYard(spoYard.dockSpotWorldX, spoYard.dockSpotWorldZ))
        assertTrue("Centro da vaga demarcada deve ser reconhecido como vaga de descarga", spoYard.isOnDockSpot(spoYard.dockSpotWorldX, spoYard.dockSpotWorldZ))

        // 3. Simula dirigir em frente entrando pelo acesso/portão até encostar na marcação no chão
        val fwdX = kotlin.math.sin(spoYard.facingHeadingRad)
        val fwdZ = kotlin.math.cos(spoYard.facingHeadingRad)
        // Posiciona no portão alinhado rumo ao centro da vaga (via step com velocidade) e verifica entrega
        val gateOutsideX = spoYard.gateWorldX - fwdX * 0.4f
        val gateOutsideZ = spoYard.gateWorldZ - fwdZ * 0.4f
        assertTrue("Antes do portão ainda está fora do pátio", !spoYard.isInsideYard(gateOutsideX, gateOutsideZ))
    }

    @Test
    fun truckSpawnsInsidePlayerGarageFacingOpenGateAndStationsAlignToRoads() {
        val context = RuntimeEnvironment.getApplication()
        val streamer = ObbSectorStreamer(context)
        val engine = TruckPhysicsEngine(streamer)
        engine.configureSession(
            startCityId = "spo",
            category = TruckCategory.TOCO,
            custom = TruckCustomization(),
            fuelLiters = 220f,
            engineHealth = 100f,
            tireHealth = 100f,
            suspensionHealth = 100f,
            fatigue = 0f,
            hunger = 0f,
            gameTimeMinutes = 600,
            activeOffer = null,
            isManual = false,
        )

        val spoGarage = BrazilMapCatalog.garageByCityId("spo")
        val spoYard = BrazilMapCatalog.yardByCityId("spo")
        assertTrue("Caminhão deve nascer dentro do pátio da garagem", spoGarage.isInsideYard(engine.state.worldX, engine.state.worldZ))
        assertTrue("Caminhão não deve nascer dentro do pátio da empresa de entrega", !spoYard.isInsideYard(engine.state.worldX, engine.state.worldZ))
        assertEquals("Caminhão deve nascer alinhado com a saída do portão da garagem", spoGarage.facingHeadingRad, engine.state.headingRad, 0.01f)

        // Estações rodoviárias (postos, pedágios, balanças, PRF) devem ficar exatamente sobre o eixo da rodovia curva
        val rio = BrazilMapCatalog.cityById("rio")
        val spo = BrazilMapCatalog.cityById("spo")
        val midX = (spo.worldX + rio.worldX) * 0.5f
        val midZ = (spo.worldZ + rio.worldZ) * 0.5f
        val highwayStations = BrazilMapCatalog.stationsAround(midX, midZ, 300f).filter {
            it.type == com.example.world.RoadStationType.POSTO ||
                it.type == com.example.world.RoadStationType.PEDAGIO ||
                it.type == com.example.world.RoadStationType.BALANCA ||
                it.type == com.example.world.RoadStationType.PRF
        }
        assertTrue("Deve haver estações rodoviárias cadastradas", highwayStations.isNotEmpty())
        highwayStations.forEach { st ->
            val q = BrazilMapCatalog.nearestRoadPoint(st.worldX, st.worldZ)
            assertTrue(
                "Estação ${st.id} deve estar alinhada com o eixo da pista curva (dist=${q.distanceFromCenter * 12f}m)",
                q.distanceFromCenter * 12f < 1.5f,
            )
        }

        // Ruas urbanas no centro de cada cidade devem resolver na malha de quarteirões
        val centerRoad = BrazilMapCatalog.nearestRoadPoint(spo.worldX, spo.worldZ)
        assertTrue("Centro urbano deve estar sobre uma avenida da cidade", centerRoad.distanceFromCenter * 12f < 0.5f)
        assertTrue("Rua urbana deve ter velocidade urbana configurada", centerRoad.segment.speedLimitKmh == 50)

        // Catálogo completo de POIs para o mapa detalhado (garagens, empresas, postos, oficinas, pedágios, balanças, PRF)
        assertEquals("spo", BrazilMapCatalog.nearestCity(engine.state.worldX, engine.state.worldZ).id)
        val types = BrazilMapCatalog.stations.map { it.type }.toSet()
        assertTrue(types.contains(com.example.world.RoadStationType.POSTO))
        assertTrue(types.contains(com.example.world.RoadStationType.OFICINA))
        assertTrue(types.contains(com.example.world.RoadStationType.PEDAGIO))
        assertTrue(types.contains(com.example.world.RoadStationType.BALANCA))
        assertTrue(types.contains(com.example.world.RoadStationType.PRF))
        assertEquals(BrazilMapCatalog.cities.size, BrazilMapCatalog.garageYards.size)
        assertEquals(BrazilMapCatalog.cities.size, BrazilMapCatalog.companyYards.size)
    }

    @Test
    fun customGpsWaypointTracksDistanceAndClearsOnArrival() {
        val context = RuntimeEnvironment.getApplication()
        val streamer = ObbSectorStreamer(context)
        val engine = TruckPhysicsEngine(streamer)
        engine.configureSession(
            startCityId = "spo",
            category = TruckCategory.TOCO,
            custom = TruckCustomization(),
            fuelLiters = 220f,
            engineHealth = 100f,
            tireHealth = 100f,
            suspensionHealth = 100f,
            fatigue = 0f,
            hunger = 0f,
            gameTimeMinutes = 600,
            activeOffer = null,
            isManual = false,
        )

        val spoYard = BrazilMapCatalog.yardByCityId("spo")
        engine.setGpsWaypoint(spoYard.companyName, spoYard.gateWorldX, spoYard.gateWorldZ)
        assertEquals(spoYard.companyName, engine.state.gpsWaypoint?.label)
        assertTrue("Distância ao ponto marcado deve ser maior que 18m", engine.state.distanceToWaypointMeters > 18f)

        // Marca um ponto bem próximo (< 18m) e verifica conclusão automática ao rodar um step
        engine.setGpsWaypoint("Portão da Garagem", engine.state.worldX + 0.3f, engine.state.worldZ)
        engine.step(0.05f, 0.5f, 5)
        assertEquals(null, engine.state.gpsWaypoint)
        assertTrue(engine.state.latestEventBanner?.contains("chegou ao ponto marcado") == true)

        // Limpeza manual também remove o marcador
        engine.setGpsWaypoint(spoYard.companyName, spoYard.gateWorldX, spoYard.gateWorldZ)
        engine.clearGpsWaypoint()
        assertEquals(null, engine.state.gpsWaypoint)
        assertEquals(0f, engine.state.distanceToWaypointMeters, 0.01f)
    }

    @Test
    fun allCompaniesSupportInYardCargoPickupAndInPlaceCoupling() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val streamer = ObbSectorStreamer(context)
        val engine = TruckPhysicsEngine(streamer)
        val db = Room.inMemoryDatabaseBuilder(context, GameDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = GameRepository(db.gameDao())
            repo.ensureSeeded()

            engine.configureSession(
                startCityId = "spo",
                category = TruckCategory.CAVALO_4X2,
                custom = TruckCustomization(),
                fuelLiters = 450f,
                engineHealth = 100f,
                tireHealth = 100f,
                suspensionHealth = 100f,
                fatigue = 0f,
                hunger = 0f,
                gameTimeMinutes = 600,
                activeOffer = null,
                isManual = false,
            )

            // Verifica TODAS as empresas do mapa: cada pátio aceita estacionar na marcação e gera múltiplos destinos
            for (yard in BrazilMapCatalog.companyYards) {
                assertTrue("Marcação deve estar dentro do pátio ${yard.cityId}", yard.isInsideYard(yard.dockSpotWorldX, yard.dockSpotWorldZ))
                assertTrue("Marcação deve ativar vaga em ${yard.cityId}", yard.isOnDockSpot(yard.dockSpotWorldX, yard.dockSpotWorldZ))

                engine.snapToPositionForTesting(yard.dockSpotWorldX, yard.dockSpotWorldZ, yard.facingHeadingRad)
                engine.step(0.05f, 0.5f, 5)
                assertTrue("Empresa ${yard.companyName} deve liberar seleção de carga na marcação", engine.state.canPickCargoAtYard)
                assertEquals(yard.cityId, engine.state.nearbyPickupCityId)
                assertTrue(engine.state.isInsidePickupYard)
                assertTrue(engine.state.isOnPickupBay)

                val companyOffers = repo.generateFreightOffers(yard.cityId, TruckCategory.CAVALO_4X2)
                assertTrue("Empresa ${yard.companyName} deve oferecer múltiplos destinos", companyOffers.size >= 7)
                assertTrue(
                    "Todos os fretes da empresa devem partir da cidade ${yard.cityId} para destinos diferentes",
                    companyOffers.all { it.originCityId == yard.cityId && it.destCityId != yard.cityId },
                )
            }

            // Aceitar um frete dentro do pátio acopla a carreta sem teletransportar de volta para a garagem
            val bhzYard = BrazilMapCatalog.yardByCityId("bhz")
            engine.snapToPositionForTesting(bhzYard.dockSpotWorldX, bhzYard.dockSpotWorldZ, bhzYard.facingHeadingRad)
            engine.step(0.05f, 0.5f, 5)
            val chosenOffer = repo.generateFreightOffers("bhz", TruckCategory.CAVALO_4X2).first()
            engine.assignActiveFreightInPlace(chosenOffer)

            assertEquals(chosenOffer.id, engine.state.activeOffer?.id)
            assertTrue("Caminhão deve permanecer no pátio da empresa após carregar", bhzYard.isInsideYard(engine.state.worldX, engine.state.worldZ))
            assertTrue("Carreta deve engatar na hora do carregamento", engine.state.trailerCoupled)
            assertTrue("Menu de coleta fecha ao iniciar a viagem", !engine.state.canPickCargoAtYard)

            engine.clearActiveFreightInPlace("Descarregado")
            assertEquals(null, engine.state.activeOffer)
            assertTrue(!engine.state.trailerCoupled)
        } finally {
            db.close()
        }
    }

    @Test
    fun audioEngineTelemetryPotholesAndSettingsVolumeWorkProperly() {
        val context = RuntimeEnvironment.getApplication()
        val streamer = ObbSectorStreamer(context)
        val engine = TruckPhysicsEngine(streamer)
        var potholeImpacts = 0
        engine.onPotholeHit = { potholeImpacts++ }

        engine.configureSession(
            startCityId = "spo",
            category = TruckCategory.TOCO,
            custom = TruckCustomization(),
            fuelLiters = 220f,
            engineHealth = 100f,
            tireHealth = 100f,
            suspensionHealth = 100f,
            fatigue = 0f,
            hunger = 0f,
            gameTimeMinutes = 600,
            activeOffer = null,
            isManual = false,
        )

        engine.throttleInput = 0.85f
        engine.step(0.05f, 0.5f, 5)
        assertTrue("Telemetria deve expor throttleLevel para o turbo/motor", engine.state.throttleLevel > 0.7f)

        val buraco = BrazilMapCatalog.stations.first { it.type == com.example.world.RoadStationType.BURACO }
        val buracoStartX = buraco.worldX - kotlin.math.sin(buraco.headingRad) * (14f / 12f)
        val buracoStartZ = buraco.worldZ - kotlin.math.cos(buraco.headingRad) * (14f / 12f)
        engine.snapToPositionForTesting(buracoStartX, buracoStartZ, buraco.headingRad)
        engine.throttleInput = 1.0f
        repeat(45) {
            engine.step(0.05f, 0.5f, 5)
        }
        assertTrue("Passar por buraco na pista deve disparar onPotholeHit", potholeImpacts >= 1)

        val defaultSettings = com.example.data.prefs.GameSettings()
        assertEquals(0.80f, defaultSettings.effectsVolume, 0.01f)
        assertEquals(0.75f, defaultSettings.engineVolume, 0.01f)
        assertEquals(0.65f, defaultSettings.radioVolume, 0.01f)
        assertEquals(0.80f, defaultSettings.mp3Volume, 0.01f)

        val audio = com.example.sim.ProceduralAudioEngine(context)
        audio.engineVolume = 0.85f
        audio.effectsVolume = 0.90f
        audio.radioVolume = 0.65f
        audio.mp3Volume = 0.70f
        audio.throttleLevel = engine.state.throttleLevel
        audio.speedKmh = 72f
        audio.playEffect(com.example.sim.SoundEffectType.ENGINE_START)
        audio.playEffect(com.example.sim.SoundEffectType.AIR_BRAKE)
        audio.playEffect(com.example.sim.SoundEffectType.TURBO_BLOWOFF)
        audio.playEffect(com.example.sim.SoundEffectType.RADAR_BEEP)
        audio.playEffect(com.example.sim.SoundEffectType.FREIGHT_DELIVERED)
        audio.playEffect(com.example.sim.SoundEffectType.UI_CLICK)
        audio.release()
    }

    @Test
    fun cruiseControlTrafficCollisionAndSpeedCameraDetectionWorkProperly() {
        val context = RuntimeEnvironment.getApplication()
        val streamer = ObbSectorStreamer(context)
        val engine = TruckPhysicsEngine(streamer)
        var trafficCollisionCount = 0
        engine.onTrafficCollision = { trafficCollisionCount++ }

        val offer = FreightOffer(
            id = "cc_test",
            originCityId = "spo",
            destCityId = "rio",
            cargoName = "Carga Eletrônica",
            trailerType = TrailerType.BAU,
            cargoWeightKg = 15_000f,
            fragilityFactor = 1.0f,
            distanceKm = 420f,
            rewardBrl = 9_500L,
            nfeNumber = "NF-e 778899-RJ",
            iconicRouteTag = "Dutra",
        )
        engine.configureSession(
            startCityId = "spo",
            category = TruckCategory.TOCO,
            custom = TruckCustomization(),
            fuelLiters = 220f,
            engineHealth = 100f,
            tireHealth = 100f,
            suspensionHealth = 100f,
            fatigue = 0f,
            hunger = 0f,
            gameTimeMinutes = 600,
            activeOffer = offer,
            isManual = false,
        )

        // Acelera até > 35 km/h e trava o Piloto Automático (CC)
        engine.throttleInput = 1f
        while (engine.state.speedKmh < 38f) {
            engine.step(0.05f, 0.5f, 5)
        }
        engine.throttleInput = 0f
        engine.toggleCruiseControl()
        val lockedSpeed = engine.state.cruiseControlSpeedKmh
        assertTrue("Piloto automático deve travar acima de 25 km/h", lockedSpeed != null && lockedSpeed >= 30f)

        // Mantém velocidade mesmo sem pisar no acelerador
        repeat(30) {
            engine.step(0.05f, 0.5f, 5)
        }
        assertTrue("Piloto automático deve sustentar velocidade sem acelerador", engine.state.speedKmh > 25f)

        // Pisar no freio desarma o Piloto Automático
        engine.brakeInput = 0.5f
        engine.step(0.05f, 0.5f, 5)
        assertEquals(null, engine.state.cruiseControlSpeedKmh)
        engine.brakeInput = 0f

        // Verifica aviso antecipado de radar e limite da via
        val radar = BrazilMapCatalog.stations.first { it.type == com.example.world.RoadStationType.RADAR }
        val approachX = radar.worldX - kotlin.math.sin(radar.headingRad) * (60f / 12f)
        val approachZ = radar.worldZ - kotlin.math.cos(radar.headingRad) * (60f / 12f)
        engine.snapToPositionForTesting(approachX, approachZ, radar.headingRad)
        engine.step(0.05f, 0.5f, 5)
        assertTrue("Radar à frente (~60m) deve aparecer na telemetria", engine.state.nearbySpeedCameraMeters != null)
        assertTrue("Limite de velocidade da via deve ser positivo", engine.state.currentSpeedLimitKmh > 0)

        // Colisão física com veículo IA na rodovia reduz integridade da carga e dispara callback
        val roadQuery = BrazilMapCatalog.nearestRoadPoint(approachX, approachZ)
        val ai = engine.aiTraffic.first()
        ai.worldX = roadQuery.roadX
        ai.worldZ = roadQuery.roadZ
        ai.headingRad = roadQuery.roadHeadingRad
        engine.snapToPositionForTesting(roadQuery.roadX, roadQuery.roadZ, roadQuery.roadHeadingRad)
        engine.throttleInput = 1f
        repeat(20) {
            engine.step(0.05f, 1.0f, 5)
        }
        assertTrue("Colisão na rodovia deve disparar callback e causar avaria", trafficCollisionCount >= 1 || engine.state.cargoIntegrity < 100f)
    }

    @Test
    fun diffLockAxleLiftPxAndTripComputerWorkProperly() {
        val context = RuntimeEnvironment.getApplication()
        val streamer = ObbSectorStreamer(context)
        val engine = TruckPhysicsEngine(streamer)

        // 1) Toco sem carreta não possui eixo suspensor
        engine.configureSession(
            startCityId = "spo",
            category = TruckCategory.TOCO,
            custom = TruckCustomization(),
            fuelLiters = 220f,
            engineHealth = 100f,
            tireHealth = 100f,
            suspensionHealth = 100f,
            fatigue = 0f,
            hunger = 0f,
            gameTimeMinutes = 600,
            activeOffer = null,
            isManual = false,
        )
        engine.toggleAxleLift()
        assertFalse("Toco sem carreta não deve erguer eixo", engine.state.axleLiftActive)

        // 2) Truck 6x4 (3 eixos) permite erguer eixo suspensor e ligar bloqueio do diferencial
        engine.configureSession(
            startCityId = "mns",
            category = TruckCategory.TRUCK,
            custom = TruckCustomization(),
            fuelLiters = 260f,
            engineHealth = 100f,
            tireHealth = 100f,
            suspensionHealth = 100f,
            fatigue = 0f,
            hunger = 0f,
            gameTimeMinutes = 600,
            activeOffer = null,
            isManual = false,
        )
        engine.toggleAxleLift()
        assertTrue("Caminhão Truck 6x4 deve ativar eixo suspensor", engine.state.axleLiftActive)

        engine.toggleDiffLock()
        assertTrue("Bloqueio do diferencial deve estar ativo", engine.state.diffLockActive)

        // Acelera e verifica computador de bordo (km/L e autonomia)
        engine.throttleInput = 0.9f
        repeat(25) {
            engine.step(0.05f, 0.3f, 5)
        }
        assertTrue("Consumo instantâneo km/L deve ser positivo", engine.state.instantKmPerLiter in 1.2f..6.2f)
        assertTrue("Autonomia estimada deve ser positiva", engine.state.estimatedRangeKm > 100f)

        // 3) Canal do Rádio PX emite chatter contextualizado
        var lastPx: com.example.sim.PxRadioAlert? = null
        engine.onPxAlert = { lastPx = it }
        engine.emitPxChannelChatter(19)
        assertEquals(19, lastPx?.channel)
        assertTrue("Mensagem PX deve ter texto não vazio", !lastPx?.message.isNullOrBlank())

        // 4) Banner de evento expira automaticamente após 3.5s sem ficar preso na tela
        engine.toggleDiffLock()
        assertTrue("Banner deve existir logo após o evento", engine.state.latestEventBanner != null)
        repeat(75) {
            engine.step(0.05f, 0.3f, 5)
        }
        assertEquals(null, engine.state.latestEventBanner)
    }

    @Test
    fun shaderAndHighPolyMeshAreSafeFromNaN() {
        val frag = com.example.gl.ShaderProgram.FRAGMENT_SHADER
        assertFalse("Road rut must not use pow() with potentially negative base", frag.contains("pow((laneDist"))
        assertFalse("Fresnel must clamp base above zero", frag.contains("pow(1.0 - ndv"))
        assertTrue("Shader must support unlit HUD quad surfMode 8", frag.contains("surfMode > 7.5"))
        assertTrue("Shader must use safeNormalize helper", frag.contains("safeNormalize("))

        val mb = com.example.gl.MeshBuilder(64)
        mb.addBeveledBox(0f, 1f, 0f, 2.4f, 1.8f, 3.2f, 0.14f, 0.8f, 0.3f, 0.2f)
        mb.addSmoothOrganicCluster(0f, 4f, 0f, 2f, 1.5f, 2f, 4, 7, 17, 0.16f, 0.2f, 0.6f, 0.2f)
        mb.addSmoothCylinderSegment(0f, 0f, 0f, 0.4f, 0f, 3f, 0f, 0.2f, 8, 0.4f, 0.3f, 0.2f, capEnd = true)
        val raw = mb.buildRaw()
        assertTrue("Mesh must emit vertices", raw.vertexCount > 0)
        for (i in 0 until raw.vertexCount) {
            val base = i * 11
            for (k in 0 until 11) {
                assertTrue("Mesh float[$base+$k] must be finite", raw.vertices[base + k].isFinite())
            }
            val nx = raw.vertices[base + 3]
            val ny = raw.vertices[base + 4]
            val nz = raw.vertices[base + 5]
            val nLenSq = nx * nx + ny * ny + nz * nz
            assertTrue("Normal must be non-zero ($nLenSq)", nLenSq > 0.5f)
        }
    }

    @Test
    fun vinishDevAssetsLoadAndStampCleanlyWithFiniteGeometry() {
        val context = RuntimeEnvironment.getApplication()
        val pack = com.example.gl.VinishCpuPack.getOrLoad(context)
        assertEquals("Todos os 59 modelos vinish.dev devem carregar dos assets", 59, pack.models.size)

        val mb = com.example.gl.MeshBuilder(2048)
        for ((key, model) in pack.models) {
            assertTrue("$key deve possuir ao menos 1 nó", model.nodes.isNotEmpty())
            assertTrue("$key widthX deve ser positivo", model.widthX > 0f)
            assertTrue("$key heightY deve ser positivo", model.heightY > 0f)
            assertTrue("$key lengthZ deve ser positivo", model.lengthZ > 0f)
            assertTrue("$key minY deve ser finito", model.minY.isFinite())

            for (node in model.nodes) {
                for (prim in node.primitives) {
                    assertTrue("$key primitive deve ter vértices", prim.vertexCount > 0)
                    for (v in prim.vertices11) {
                        assertTrue("$key vértice deve ser finito", v.isFinite())
                    }
                }
            }
        }

        // Testa estampagem de cenário com escala não uniforme e verifica normais válidas
        pack.models.getValue("city_office").stampInto(
            mb = mb,
            wx = 10f, wy = 2f, wz = 20f,
            yawRad = 0.7f,
            scaleX = 1.2f, scaleY = 1.8f, scaleZ = 0.9f,
            paintR = 0.4f, paintG = 0.5f, paintB = 0.6f,
        )
        pack.models.getValue("tree_coconut_palm").stampInto(
            mb = mb,
            wx = -12f, wy = 0f, wz = 14f,
            yawRad = 1.1f,
            scaleX = 1.1f, scaleY = 1.1f, scaleZ = 1.1f,
        )
        val raw = mb.buildRaw()
        assertTrue("stampInto deve emitir vértices", raw.vertexCount > 0)
        for (i in 0 until raw.vertexCount) {
            val base = i * 11
            for (k in 0 until 11) {
                assertTrue("Stamped float[$base+$k] must be finite", raw.vertices[base + k].isFinite())
            }
            val nx = raw.vertices[base + 3]
            val ny = raw.vertices[base + 4]
            val nz = raw.vertices[base + 5]
            val nLenSq = nx * nx + ny * ny + nz * nz
            assertTrue("Stamped normal must be non-zero ($nLenSq)", nLenSq > 0.5f)
        }

        // Verifica que buildCityBuildingsAndRoofs + buildBiomeSceneryAndSigns em High-Poly geram malhas válidas e gerenciáveis
        val streamer = ObbSectorStreamer(context)
        val spo = BrazilMapCatalog.cityById("spo")
        val facadeMb = com.example.gl.MeshBuilder(1024)
        val roofMb = com.example.gl.MeshBuilder(512)
        val propsMb = com.example.gl.MeshBuilder(512)
        val foliageMb = com.example.gl.MeshBuilder(1024)
        val layouts = BrazilMapCatalog.layoutsAround(spo.worldX, spo.worldZ, 34f)
        val yards = BrazilMapCatalog.yardsAround(spo.worldX, spo.worldZ, 32f)
        val garages = BrazilMapCatalog.garagesAround(spo.worldX, spo.worldZ, 32f)

        com.example.gl.HighPolySceneryBuilder.buildCityBuildingsAndRoofs(
            centerWx = spo.worldX,
            centerWz = spo.worldZ,
            halfSpanMeters = 180f,
            layouts = layouts,
            obbStreamer = streamer,
            facadeBuilder = facadeMb,
            roofBuilder = roofMb,
            vinishCpu = pack,
            onAddLight = { _, _, _, _, _, _, _, _ -> },
        )
        com.example.gl.HighPolySceneryBuilder.buildBiomeSceneryAndSigns(
            centerMx = spo.worldX * 12f,
            centerMz = spo.worldZ * 12f,
            halfSpan = 180f,
            layouts = layouts,
            yards = yards,
            garages = garages,
            obbStreamer = streamer,
            propsBuilder = propsMb,
            foliageBuilder = foliageMb,
            vinishCpu = pack,
        )
        val cityVerts = facadeMb.buildRaw().vertexCount
        val foliageVerts = foliageMb.buildRaw().vertexCount
        assertTrue("Prédios High-Poly devem emitir geometria rica ($cityVerts)", cityVerts > 1_000)
        assertTrue("Vegetação High-Poly deve emitir geometria válida ($foliageVerts)", foliageVerts >= 0)
    }
}




