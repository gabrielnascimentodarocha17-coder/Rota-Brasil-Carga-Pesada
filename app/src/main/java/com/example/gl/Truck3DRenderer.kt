package com.example.gl

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.graphics.toColorInt
import com.example.data.prefs.GameSettings
import com.example.sim.CameraMode
import com.example.sim.HeadlightState
import com.example.sim.PhotoFilter
import com.example.sim.TrailerType
import com.example.sim.TruckCategory
import com.example.sim.TruckCustomization
import com.example.sim.TruckPhysicsEngine
import com.example.sim.WeatherCondition
import com.example.world.BrazilMapCatalog
import com.example.world.ObbSectorStreamer
import com.example.world.RoadStationType
import com.example.world.RoadSurfaceType
import com.example.world.RoadsideStation
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Executors
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private data class WorldLightSource(
    val x: Float,
    val y: Float,
    val z: Float,
    val radius: Float,
    val r: Float,
    val g: Float,
    val b: Float,
    val power: Float,
    val nightOnly: Boolean = true,
    val beaconMode: Int = 0, // 0=estático, 1=PRF polícia (vermelho/azul), 2=alerta âmbar
)

private class TerrainPatchBundle(
    val centerX: Float,
    val centerZ: Float,
    val ecoMode: Boolean,
    val terrainRaw: RawMeshData,
    val roadRaw: RawMeshData,
    val sceneryRaw: RawMeshData,
    val foliageRaw: RawMeshData,
    val bulbsRaw: RawMeshData,
    val buildingsRaw: RawMeshData,
    val roofsRaw: RawMeshData,
    val lights: List<WorldLightSource>,
    val stations: List<RoadsideStation>,
    val yards: List<com.example.world.CompanyYardSpec>,
    val garages: List<com.example.world.GarageYardSpec>,
)

private class MirrorFbo(val width: Int, val height: Int) {
    val fboId: Int
    val colorTexId: Int
    val depthRbId: Int
    val isValid: Boolean

    init {
        val fbos = IntArray(1)
        val texs = IntArray(1)
        val rbs = IntArray(1)
        GLES30.glGenFramebuffers(1, fbos, 0)
        GLES30.glGenTextures(1, texs, 0)
        GLES30.glGenRenderbuffers(1, rbs, 0)

        fboId = fbos[0]
        colorTexId = texs[0]
        depthRbId = rbs[0]

        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, colorTexId)
        GLES30.glTexImage2D(
            GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA, width, height, 0,
            GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null,
        )
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)

        GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, depthRbId)
        GLES30.glRenderbufferStorage(GLES30.GL_RENDERBUFFER, GLES30.GL_DEPTH_COMPONENT16, width, height)

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fboId)
        GLES30.glFramebufferTexture2D(
            GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0,
            GLES30.GL_TEXTURE_2D, colorTexId, 0,
        )
        GLES30.glFramebufferRenderbuffer(
            GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT,
            GLES30.GL_RENDERBUFFER, depthRbId,
        )
        isValid = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) == GLES30.GL_FRAMEBUFFER_COMPLETE

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
        GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, 0)
    }
}

class Truck3DRenderer(
    private val context: Context,
    private val physics: TruckPhysicsEngine,
    private val obbStreamer: ObbSectorStreamer,
) : GLSurfaceView.Renderer {

    private lateinit var shader: ShaderProgram
    private lateinit var boxMesh: MeshBuffer
    private lateinit var beveledBoxMesh: MeshBuffer
    private lateinit var sphereMesh: MeshBuffer
    private lateinit var cylXMesh: MeshBuffer
    private lateinit var cylYMesh: MeshBuffer
    private lateinit var cylZMesh: MeshBuffer
    private lateinit var steeringWheelMesh: MeshBuffer
    private lateinit var mirrorQuadMesh: MeshBuffer
    private lateinit var shadowPatchMesh: MeshBuffer
    private lateinit var vehicleMeshes: HighPolyVehicleMeshes
    private var highPolyTruck: HighPolyTruckGpuSet? = null
    private var pbrAtlas: PbrSurfaceAtlasGpu? = null
    private var humanoidRig: HumanoidRigMeshes? = null
    @Volatile private var vinishCpu: VinishCpuPack? = null
    private var vinishPack: VinishGpuPack? = null
    @Volatile private var isLoadingVinish: Boolean = false
    private var lastPatchHadVinish = false
    private val glbBaseMatrix = FloatArray(16)
    private val glbNodeMatrix = FloatArray(16)

    private var leftMirrorFbo: MirrorFbo? = null
    private var rightMirrorFbo: MirrorFbo? = null

    private var skyDomeMesh: MeshBuffer? = null
    private var lastSkyBucket = -1

    private var terrainMesh: MeshBuffer? = null
    private var roadMesh: MeshBuffer? = null
    private var sceneryMesh: MeshBuffer? = null
    private var foliageMesh: MeshBuffer? = null
    private var streetLampBulbMesh: MeshBuffer? = null
    private var cityBuildingsMesh: MeshBuffer? = null
    private var cityRoofsMesh: MeshBuffer? = null
    private var cachedBatchLights: List<WorldLightSource> = emptyList()
    private var cachedStations: List<RoadsideStation> = emptyList()
    private var cachedYards: List<com.example.world.CompanyYardSpec> = emptyList()
    private var cachedGarages: List<com.example.world.GarageYardSpec> = emptyList()

    private val terrainExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "RotaBrasil-TerrainBuilder").apply { priority = Thread.NORM_PRIORITY - 1 }
    }
    private val vinishExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "RotaBrasil-VinishLoader").apply { priority = Thread.NORM_PRIORITY - 1 }
    }
    @Volatile private var pendingPatch: TerrainPatchBundle? = null
    @Volatile private var isBuildingTerrain: Boolean = false

    private var lastTerrainCenterX = Float.NaN
    private var lastTerrainCenterZ = Float.NaN
    private var lastEcoMode = false

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val orthoMatrix = FloatArray(16)

    private val lightPosRadBuffer = FloatArray(ShaderProgram.MAX_WORLD_LIGHTS * 4)
    private val lightColPowBuffer = FloatArray(ShaderProgram.MAX_WORLD_LIGHTS * 4)
    private val bestLightDistSq = FloatArray(ShaderProgram.MAX_WORLD_LIGHTS)
    private val bestLightIdx = IntArray(ShaderProgram.MAX_WORLD_LIGHTS)

    private var cachedPaintHex: String? = null
    private var cachedCurtainHex: String? = null
    private var cachedPaintRgb = floatArrayOf(0.11f, 0.30f, 0.85f)
    private var cachedCurtainRgb = floatArrayOf(0.82f, 0.12f, 0.14f)

    @Volatile var cameraMode: CameraMode = CameraMode.CABIN
    @Volatile var photoFilter: PhotoFilter = PhotoFilter.NORMAL
    @Volatile var photoFov: Float = 62f
    @Volatile var freeCamOrbitYaw: Float = 0.55f
    @Volatile var freeCamOrbitPitch: Float = 0.22f
    @Volatile var freeCamDistance: Float = 13.5f
    @Volatile var showAuxMirrors: Boolean = true

    @Volatile var settings: GameSettings = GameSettings()
    @Volatile var customization: TruckCustomization = TruckCustomization()
    @Volatile var truckCategory: TruckCategory = TruckCategory.TOCO
    @Volatile var trailerType: TrailerType = TrailerType.NENHUM
    @Volatile var isPaused: Boolean = false

    @Volatile var onSoftwareRendererDetected: (() -> Unit)? = null
    fun isSoftwareRasterizer(): Boolean = isSoftwareRenderer

    @Volatile private var photoCaptureCallback: ((Boolean, String) -> Unit)? = null
    private var viewWidth = 1280
    private var viewHeight = 720
    private var lastFrameNs = System.nanoTime()
    private var wheelSpinDeg = 0f
    private var rainClock = 0f
    private var worldClockSec = 0f
    private var currentNightFactor = 0f
    private var currentDaylight = 1f
    private var sunDirX = 0.4f
    private var sunDirY = 0.8f
    private var sunDirZ = 0.35f
    private var mirrorParity = 0
    private var leftMirrorReady = false
    private var rightMirrorReady = false
    @Volatile private var isSoftwareRenderer = false
    @Volatile private var adaptiveLowPerf = false
    private var slowFrameStreak = 0

    private val maxParticles = 36
    private val pX = FloatArray(maxParticles)
    private val pY = FloatArray(maxParticles)
    private val pZ = FloatArray(maxParticles)
    private val pVx = FloatArray(maxParticles)
    private val pVy = FloatArray(maxParticles)
    private val pVz = FloatArray(maxParticles)
    private val pLife = FloatArray(maxParticles)
    private val pMaxLife = FloatArray(maxParticles)
    private val pSize = FloatArray(maxParticles)
    private val pKind = IntArray(maxParticles) // 0=diesel, 1=poeira terra, 2=spray chuva
    private var pCursor = 0
    private var pEmitAccum = 0f

    fun requestPhotoCapture(onComplete: (Boolean, String) -> Unit) {
        photoCaptureCallback = onComplete
    }

    fun shutdown() {
        terrainExecutor.shutdownNow()
        vinishExecutor.shutdownNow()
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        val rendererName = (GLES30.glGetString(GLES30.GL_RENDERER) ?: "").lowercase()
        val vendorName = (GLES30.glGetString(GLES30.GL_VENDOR) ?: "").lowercase()
        isSoftwareRenderer = rendererName.contains("swiftshader") ||
            rendererName.contains("llvmpipe") ||
            rendererName.contains("lavapipe") ||
            rendererName.contains("mesa") ||
            rendererName.contains("software") ||
            rendererName.contains("android emulator") ||
            rendererName.contains("emulator") ||
            rendererName.contains("goldfish") ||
            rendererName.contains("ranchu") ||
            rendererName.contains("virgl") ||
            rendererName.contains("virtio") ||
            rendererName.contains("gfxstream") ||
            rendererName.contains("venus") ||
            rendererName.contains("subzero") ||
            rendererName.contains("cuttlefish") ||
            (vendorName.contains("google") && rendererName.contains("angle"))

        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_SCISSOR_TEST)
        GLES30.glDisable(GLES30.GL_DITHER)
        shader = ShaderProgram()
        boxMesh = MeshPrimitives.createUnitBox()
        beveledBoxMesh = MeshPrimitives.createBeveledUnitBox(bevel = 0.08f)
        sphereMesh = MeshPrimitives.createUnitSphere()
        cylXMesh = MeshPrimitives.createUnitCylinder(axis = 'X')
        cylYMesh = MeshPrimitives.createUnitCylinder(axis = 'Y')
        cylZMesh = MeshPrimitives.createUnitCylinder(axis = 'Z')
        steeringWheelMesh = MeshPrimitives.createSteeringWheelMesh()
        mirrorQuadMesh = MeshPrimitives.createTexturedQuad(flipHorizontal = true)
        shadowPatchMesh = MeshPrimitives.createShadowPatchMesh()
        vehicleMeshes = HighPolyVehicleMeshes()
        highPolyTruck?.release()
        highPolyTruck = HighPolyTruckGpuSet()
        pbrAtlas?.release()
        pbrAtlas = PbrSurfaceAtlasGpu(isSoftwareRenderer)
        humanoidRig?.release()
        humanoidRig = HumanoidRigMeshes()
        vinishPack?.release()
        vinishPack = null
        val cachedCpu = vinishCpu ?: VinishCpuPack.peekCached()
        if (cachedCpu != null) {
            vinishCpu = cachedCpu
            vinishPack = VinishGpuPack(cachedCpu)
        } else if (!isLoadingVinish && !vinishExecutor.isShutdown) {
            isLoadingVinish = true
            vinishExecutor.execute {
                try {
                    vinishCpu = VinishCpuPack.getOrLoad(context)
                } finally {
                    isLoadingVinish = false
                }
            }
        }
        lastPatchHadVinish = false

        if (isSoftwareRenderer) {
            leftMirrorFbo = null
            rightMirrorFbo = null
            onSoftwareRendererDetected?.invoke()
        } else {
            leftMirrorFbo = MirrorFbo(256, 320)
            rightMirrorFbo = MirrorFbo(256, 320)
        }
        skyDomeMesh = null
        terrainMesh = null
        roadMesh = null
        sceneryMesh = null
        foliageMesh = null
        streetLampBulbMesh = null
        cityBuildingsMesh = null
        cityRoofsMesh = null
        lastSkyBucket = -1
        lastTerrainCenterX = Float.NaN
        lastTerrainCenterZ = Float.NaN
        pendingPatch = null
        isBuildingTerrain = false
        leftMirrorReady = false
        rightMirrorReady = false
        adaptiveLowPerf = false
        slowFrameStreak = 0
        lastFrameNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewWidth = width.coerceAtLeast(1)
        viewHeight = height.coerceAtLeast(1)
        Matrix.orthoM(orthoMatrix, 0, 0f, viewWidth.toFloat(), 0f, viewHeight.toFloat(), -1f, 1f)
    }

    override fun onDrawFrame(gl: GL10?) {
        // Sincronização nativa por VSync no hardware; em renderização por software, evita saturar 100% da CPU do preview
        val nowNs = System.nanoTime()
        val dt = ((nowNs - lastFrameNs) / 1_000_000_000f).coerceIn(0.002f, 0.05f)
        lastFrameNs = nowNs
        worldClockSec += dt

        val eco = settings.ecoMode || isSoftwareRenderer || adaptiveLowPerf

        if (vinishPack == null) {
            vinishCpu?.let { cpu ->
                vinishPack = VinishGpuPack(cpu)
            }
        }
        vinishPack?.beginFrame(if (isSoftwareRenderer) 4 else 6)

        if (!isPaused && cameraMode != CameraMode.PHOTO_MODE) {
            physics.step(dt, settings.trafficDensity, settings.pxChannel)
            val speedMs = physics.state.speedKmh / 3.6f
            wheelSpinDeg = (wheelSpinDeg + (speedMs * dt / 0.48f) * (180f / PI.toFloat())) % 360f
            rainClock = (rainClock + dt * (14f + physics.state.windSpeedKmh * 0.12f)) % 24f
            stepHighPolyParticles(dt)
        }

        // Aplica malhas geradas em background em < 1ms via upload VBO
        pendingPatch?.let { bundle ->
            pendingPatch = null
            applyTerrainPatchBundle(bundle)
        }

        val st = physics.state
        val rebuildDist = if (isSoftwareRenderer) 9.5f else if (eco) 14f else 22f
        val vinishJustReady = vinishCpu != null && !lastPatchHadVinish
        if (!isBuildingTerrain && !terrainExecutor.isShutdown && (
                terrainMesh == null ||
                    lastTerrainCenterX.isNaN() ||
                    lastEcoMode != eco ||
                    vinishJustReady ||
                    hypot(st.worldX - lastTerrainCenterX, st.worldZ - lastTerrainCenterZ) > rebuildDist
                )
        ) {
            isBuildingTerrain = true
            val wx = st.worldX
            val wz = st.worldZ
            val useVinishNow = vinishCpu != null
            lastPatchHadVinish = useVinishNow
            terrainExecutor.execute {
                try {
                    pendingPatch = buildTerrainPatchBundle(wx, wz, eco)
                } finally {
                    isBuildingTerrain = false
                }
            }
        }

        // Iluminação ciclo dia/noite + meteorologia (nuvens, chuva, neblina, raios)
        val dayFrac = st.gameTimeMinutes / 1440f
        val sunAngle = (dayFrac - 0.25f) * 2f * PI.toFloat()
        val sunHeight = sin(sunAngle)
        val isDay = sunHeight > -0.05f
        val stormDim = 1f - st.cloudCoverage * 0.34f - st.rainIntensity * 0.22f
        val daylight = (((sunHeight + 0.16f) / 1.16f).coerceIn(0.07f, 1.0f)) * stormDim
        val golden = (1f - abs(sunHeight) * 4.5f).coerceIn(0f, 1f) * (1f - st.cloudCoverage * 0.65f)
        val tint = st.currentBiome.skyTintRgb

        val flashBoost = st.lightningFlash * 0.42f
        val zenithR = (tint[0] * 0.55f * daylight + golden * 0.14f + flashBoost).coerceAtMost(0.98f)
        val zenithG = (tint[1] * 0.78f * daylight + golden * 0.05f + flashBoost).coerceAtMost(0.98f)
        val zenithB = (tint[2] * 1.05f * daylight + (1f - daylight) * 0.06f + flashBoost * 1.1f).coerceAtMost(0.99f)

        val horizonR = ((tint[0] * 1.12f * daylight) + golden * 0.42f + flashBoost).coerceAtMost(0.96f)
        val horizonG = ((tint[1] * 1.04f * daylight) + golden * 0.20f + flashBoost).coerceAtMost(0.94f)
        val horizonB = ((tint[2] * 0.96f * daylight) + (1f - daylight) * 0.09f + flashBoost * 1.1f).coerceAtMost(0.98f)

        // Fator noturno que aciona postes públicos, prédios, faróis e estrelas
        val astroNight = ((0.16f - sunHeight) / 0.32f).coerceIn(0f, 1f)
        val weatherNight = (st.rainIntensity * 0.52f + st.fogDensity * 0.35f).coerceIn(0f, 0.65f)
        currentNightFactor = maxOf(astroNight, weatherNight).coerceIn(0f, 1f)

        val skyBucket = (st.gameTimeMinutes / 20) * 16 + st.currentBiome.id * 4 + (st.cloudCoverage * 3).toInt()
        if (skyDomeMesh == null || skyBucket != lastSkyBucket) {
            lastSkyBucket = skyBucket
            skyDomeMesh?.release()
            skyDomeMesh = MeshPrimitives.createSkyDome(zenithR, zenithG, zenithB, horizonR, horizonG, horizonB)
        }

        shader.use()
        pbrAtlas?.bind(1, shader.uSurfaceTexLoc)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glUniform1f(shader.uHasSurfaceTexLoc, if (pbrAtlas != null) 1f else 0f)
        sunDirX = cos(sunAngle)
        sunDirY = sunHeight.coerceAtLeast(0.18f)
        sunDirZ = 0.35f
        currentDaylight = daylight
        GLES30.glUniform3f(shader.uSunDirLoc, sunDirX, sunDirY, sunDirZ)
        GLES30.glUniform3f(shader.uSkyColorLoc, zenithR, zenithG, zenithB)
        GLES30.glUniform3f(shader.uHorizonColorLoc, horizonR, horizonG, horizonB)
        val distScale = if (eco) 0.78f else (600f / settings.drawDistance.meters)
        GLES30.glUniform1f(shader.uFogDensityLoc, (0.20f + st.fogDensity * 1.25f) * distScale)
        GLES30.glUniform1f(shader.uAmbientLoc, if (isDay) 0.42f * daylight else 0.14f)
        GLES30.glUniform4f(shader.uWeatherPropsLoc, st.cloudCoverage, st.wetRoadFactor, worldClockSec, st.lightningFlash)
        GLES30.glUniform1f(shader.uNightFactorLoc, currentNightFactor)
        GLES30.glUniform1f(shader.uPerfModeLoc, 0f)

        val headPower = when {
            st.headlights == HeadlightState.HIGH -> 3.4f
            st.headlights == HeadlightState.LOW -> 1.85f
            currentNightFactor > 0.35f -> 0.25f
            else -> 0f
        }
        val truckWorldX = st.worldX * 12f
        val truckWorldZ = st.worldZ * 12f
        val truckWorldY = st.worldY
        GLES30.glUniform3f(shader.uHeadlightPosLoc, truckWorldX, truckWorldY + 1.4f, truckWorldZ)
        GLES30.glUniform3f(shader.uHeadlightDirLoc, sin(st.headingRad), -0.08f, cos(st.headingRad))
        GLES30.glUniform1f(shader.uHeadlightPowerLoc, headPower)

        val mirrorsEnabled = settings.realtimeMirrors && !eco &&
            !st.isWalkingMode && cameraMode != CameraMode.PHOTO_MODE

        val lFbo = leftMirrorFbo
        val rFbo = rightMirrorFbo
        val fboReady = lFbo != null && rFbo != null && lFbo.isValid && rFbo.isValid

        // 1. Passada intercalada dos Espelhos Dinâmicos em FBO (desativada em eco/software para não duplicar custo 3D)
        if (mirrorsEnabled && fboReady && terrainMesh != null) {
            GLES30.glUniform1i(shader.uFilterModeLoc, 0)
            if ((mirrorParity and 1) == 0) {
                renderMirrorIntoFbo(lFbo!!, mirrorSide = -1, horizonR, horizonG, horizonB)
                leftMirrorReady = true
            } else {
                renderMirrorIntoFbo(rFbo!!, mirrorSide = 1, horizonR, horizonG, horizonB)
                rightMirrorReady = true
            }
            mirrorParity++
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        }

        // 2. Renderização Principal da Câmera
        GLES30.glScissor(0, 0, viewWidth, viewHeight)
        GLES30.glViewport(0, 0, viewWidth, viewHeight)
        GLES30.glClearColor(horizonR, horizonG, horizonB, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        val filterCode = if (cameraMode == CameraMode.PHOTO_MODE) photoFilter.ordinal else 0
        GLES30.glUniform1i(shader.uFilterModeLoc, filterCode)
        renderSceneWithCamera(isMirrorPass = false, mirrorSide = 0, width = viewWidth, height = viewHeight)

        // 3. Espelhos Auxiliares Dinâmicos emoldurados nas áreas livres próximas aos cantos superiores do para-brisa
        if (mirrorsEnabled && showAuxMirrors && terrainMesh != null) {
            val mw = (viewWidth * 0.105f).toInt().coerceIn(96, 168)
            val mh = (mw * 1.24f).toInt().coerceAtMost((viewHeight * 0.30f).toInt())
            val my = (viewHeight * 0.50f).toInt()
            val leftOffset = (viewWidth * 0.165f).toInt()
            val rightMargin = (viewWidth * 0.085f).toInt()
            if (fboReady && leftMirrorReady && rightMirrorReady) {
                drawFramedMirrorPip(leftOffset, my, mw, mh, lFbo!!.colorTexId, isLeft = true)
                drawFramedMirrorPip(viewWidth - mw - rightMargin, my, mw, mh, rFbo!!.colorTexId, isLeft = false)
            } else if (!fboReady) {
                renderFallbackMirrorViewport(leftOffset, my, mw, mh, mirrorSide = -1, horizonR, horizonG, horizonB)
                renderFallbackMirrorViewport(viewWidth - mw - rightMargin, my, mw, mh, mirrorSide = 1, horizonR, horizonG, horizonB)
                GLES30.glScissor(0, 0, viewWidth, viewHeight)
                GLES30.glViewport(0, 0, viewWidth, viewHeight)
            }
        }

        photoCaptureCallback?.let { cb ->
            photoCaptureCallback = null
            saveFramebufferToGallery(cb)
        }

        val frameWorkMs = (System.nanoTime() - nowNs) / 1_000_000L
        if (!isSoftwareRenderer && !adaptiveLowPerf && terrainMesh != null) {
            if (frameWorkMs > 42L) {
                slowFrameStreak++
                if (slowFrameStreak >= 12) adaptiveLowPerf = true
            } else {
                slowFrameStreak = 0
            }
        }
        if (isSoftwareRenderer && frameWorkMs < 32L) {
            runCatching { Thread.sleep((32L - frameWorkMs).coerceIn(1L, 30L)) }
        }
    }

    private fun renderMirrorIntoFbo(fbo: MirrorFbo, mirrorSide: Int, bgR: Float, bgG: Float, bgB: Float) {
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fbo.fboId)
        GLES30.glDisable(GLES30.GL_SCISSOR_TEST)
        GLES30.glViewport(0, 0, fbo.width, fbo.height)
        GLES30.glClearColor(bgR, bgG, bgB, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
        renderSceneWithCamera(isMirrorPass = true, mirrorSide = mirrorSide, width = fbo.width, height = fbo.height)
        GLES30.glEnable(GLES30.GL_SCISSOR_TEST)
    }

    private fun renderFallbackMirrorViewport(
        x: Int, y: Int, w: Int, h: Int,
        mirrorSide: Int,
        bgR: Float, bgG: Float, bgB: Float,
    ) {
        GLES30.glScissor(x, y, w, h)
        GLES30.glViewport(x, y, w, h)
        GLES30.glClearColor(bgR, bgG, bgB, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
        renderSceneWithCamera(isMirrorPass = true, mirrorSide = mirrorSide, width = w, height = h)
    }

    private fun drawFramedMirrorPip(x: Int, y: Int, w: Int, h: Int, texId: Int, isLeft: Boolean) {
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glScissor(0, 0, viewWidth, viewHeight)
        GLES30.glViewport(0, 0, viewWidth, viewHeight)

        System.arraycopy(orthoMatrix, 0, vpMatrix, 0, 16)

        val cx = x + w * 0.5f
        val cy = y + h * 0.5f

        // Moldura externa escura metálica do espelho
        drawUiQuad(cx, cy, w + 10f, h + 10f, 0.08f, 0.10f, 0.12f)
        // Friso cromado sutil
        drawUiQuad(cx, cy, w + 4f, h + 4f, 0.48f, 0.53f, 0.58f)

        // Espelho superior principal (imagem dinâmica FBO)
        val mainH = h * 0.72f
        val mainCy = y + h - mainH * 0.5f
        drawTexturedUiQuad(cx, mainCy, w.toFloat(), mainH, texId)

        // Divisória do retrovisor auxiliar grande-angular inferior
        drawUiQuad(cx, y + h * 0.28f, w.toFloat(), 3f, 0.07f, 0.08f, 0.10f)

        // Espelho inferior grande-angular
        val wideH = h * 0.27f
        val wideCy = y + wideH * 0.5f
        drawTexturedUiQuad(cx, wideCy, w.toFloat(), wideH, texId)

        // Aba de suporte lateral do braço do retrovisor
        val armX = if (isLeft) x - 3f else x + w + 3f
        drawUiQuad(armX, cy, 8f, 22f, 0.12f, 0.14f, 0.16f)

        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
    }

    private fun drawUiQuad(cx: Float, cy: Float, w: Float, h: Float, r: Float, g: Float, b: Float) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, cx, cy, 0f)
        Matrix.scaleM(modelMatrix, 0, w, h, 1f)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(shader.uModelLoc, 1, false, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(shader.uMvpLoc, 1, false, mvpMatrix, 0)
        GLES30.glUniform4f(shader.uColorOverrideLoc, r, g, b, 1f)
        GLES30.glUniform4f(shader.uMaterialPropsLoc, 0f, 8f, 1f, 8f)
        mirrorQuadMesh.draw()
    }

    private fun drawTexturedUiQuad(cx: Float, cy: Float, w: Float, h: Float, texId: Int) {
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
        GLES30.glUniform1i(shader.uMirrorTexLoc, 0)

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, cx, cy, 0f)
        Matrix.scaleM(modelMatrix, 0, w, h, 1f)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(shader.uModelLoc, 1, false, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(shader.uMvpLoc, 1, false, mvpMatrix, 0)
        GLES30.glUniform4f(shader.uColorOverrideLoc, 0f, 0f, 0f, 0f)
        GLES30.glUniform4f(shader.uMaterialPropsLoc, 0.4f, 32f, 0f, 5f)
        mirrorQuadMesh.draw()
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
    }

    private fun renderSceneWithCamera(isMirrorPass: Boolean, mirrorSide: Int, width: Int, height: Int) {
        val st = physics.state
        val tx = st.worldX * 12f
        val ty = st.worldY
        val tz = st.worldZ * 12f
        val fwdX = sin(st.headingRad)
        val fwdZ = cos(st.headingRad)
        val rightX = -cos(st.headingRad)
        val rightZ = sin(st.headingRad)

        val isEcoPerf = settings.ecoMode || isSoftwareRenderer || adaptiveLowPerf
        val fov = if (isMirrorPass) 54f else if (cameraMode == CameraMode.PHOTO_MODE) photoFov else 64f
        val far = if (isMirrorPass) 180f else if (isEcoPerf) 250f else (settings.drawDistance.meters + 140f)
        Matrix.perspectiveM(projMatrix, 0, fov, width.toFloat() / height.toFloat(), 0.25f, far)

        var camX = tx
        var camY = ty + 3f
        var camZ = tz

        if (isMirrorPass) {
            val sideOffset = mirrorSide * 1.44f
            camX = tx + rightX * sideOffset + fwdX * 1.35f
            camY = ty + 2.38f
            camZ = tz + rightZ * sideOffset + fwdZ * 1.35f
            val lookX = camX - fwdX * 26f + rightX * (mirrorSide * 1.75f)
            val lookY = camY - 0.65f
            val lookZ = camZ - fwdZ * 26f + rightZ * (mirrorSide * 1.75f)
            Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, lookX, lookY, lookZ, 0f, 1f, 0f)
        } else if (st.isWalkingMode) {
            camX = st.walkerX * 12f
            camZ = st.walkerZ * 12f
            val walkBob = if (abs(physics.walkForwardInput) > 0.1f) abs(sin(worldClockSec * 8.0f)) * 0.045f else 0f
            camY = obbStreamer.sampleTerrainHeight(st.walkerX, st.walkerZ) + 1.72f + walkBob
            val lookX = camX + sin(st.walkerYawRad) * 10f
            val lookZ = camZ + cos(st.walkerYawRad) * 10f
            Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, lookX, camY - 0.1f, lookZ, 0f, 1f, 0f)
        } else {
            when (cameraMode) {
                CameraMode.CABIN -> {
                    camX = tx - rightX * 0.55f + fwdX * 1.05f
                    camY = ty + 2.35f
                    camZ = tz - rightZ * 0.55f + fwdZ * 1.05f
                    val lookX = camX + fwdX * 28f
                    val lookY = camY + sin(st.pitchRad) * 28f - 1.2f
                    val lookZ = camZ + fwdZ * 28f
                    Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, lookX, lookY, lookZ, 0f, 1f, 0f)
                }
                CameraMode.CHASE -> {
                    val back = if (trailerType != TrailerType.NENHUM && st.trailerCoupled) 16.5f else 11.2f
                    camX = tx - fwdX * back
                    camY = ty + 4.9f
                    camZ = tz - fwdZ * back
                    Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, tx, ty + 1.85f, tz, 0f, 1f, 0f)
                }
                CameraMode.FREE_ORBIT, CameraMode.PHOTO_MODE -> {
                    camX = tx + sin(st.headingRad + freeCamOrbitYaw) * freeCamDistance * cos(freeCamOrbitPitch)
                    camY = (ty + 2.2f + sin(freeCamOrbitPitch) * freeCamDistance).coerceAtLeast(ty + 1.1f)
                    camZ = tz + cos(st.headingRad + freeCamOrbitYaw) * freeCamDistance * cos(freeCamOrbitPitch)
                    Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, tx, ty + 1.75f, tz, 0f, 1f, 0f)
                }
            }
        }

        GLES30.glUniform3f(shader.uCameraPosLoc, camX, camY, camZ)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        // Carrega as 12 luzes públicas e de construções mais próximas ao trecho visível
        uploadNearbyWorldLights(camX, camZ, fwdX, fwdZ, isMirrorPass)

        // 0. Domo do Céu com nuvens animadas, estrelas e clarões de relâmpago
        skyDomeMesh?.let { sky ->
            GLES30.glDepthMask(false)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, camX, camY - 12f, camZ)
            val skyScale = far * 0.85f
            Matrix.scaleM(modelMatrix, 0, skyScale, skyScale * 0.7f, skyScale)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(shader.uModelLoc, 1, false, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(shader.uMvpLoc, 1, false, mvpMatrix, 0)
            GLES30.glUniform4f(shader.uColorOverrideLoc, 0f, 0f, 0f, 0f)
            GLES30.glUniform4f(shader.uMaterialPropsLoc, 0f, 8f, 0f, 3f)
            sky.draw()
            GLES30.glDepthMask(true)
        }

        // 1. Terreno com relevo e normais reais (com piso imediato no 1º frame enquanto a malha é gerada em background)
        val activeTerrain = terrainMesh
        if (activeTerrain != null) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(shader.uModelLoc, 1, false, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(shader.uMvpLoc, 1, false, mvpMatrix, 0)
            GLES30.glUniform4f(shader.uColorOverrideLoc, 0f, 0f, 0f, 0f)
            GLES30.glUniform4f(shader.uMaterialPropsLoc, 0.05f, 8f, 0f, 1f)
            activeTerrain.draw()
        } else {
            val gRgb = st.currentBiome.groundRgb
            drawMesh(boxMesh, tx, ty - 0.16f, tz, 360f, 0.24f, 360f, 0f, gRgb[0], gRgb[1], gRgb[2], spec = 0.04f)
            val headingDegFallback = Math.toDegrees(st.headingRad.toDouble()).toFloat()
            drawMesh(boxMesh, tx, ty + 0.04f, tz, 9.6f, 0.10f, 180f, headingDegFallback, 0.16f, 0.18f, 0.21f, spec = 0.14f)
        }

        // 2. Água da Baía de Guanabara sob a Ponte Rio-Niterói
        if (st.worldX in 390f..550f && st.worldZ in 480f..600f) {
            drawMesh(boxMesh, 470f * 12f, -0.8f, 540f * 12f, 1400f, 0.4f, 1000f, 0f, 0.07f, 0.34f, 0.50f, spec = 0.65f, shininess = 54f)
        }

        // 3. Fita contínua da rodovia brasileira + faixas + poças molhadas + defensas
        roadMesh?.let { road ->
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(shader.uModelLoc, 1, false, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(shader.uMvpLoc, 1, false, mvpMatrix, 0)
            GLES30.glUniform4f(shader.uColorOverrideLoc, 0f, 0f, 0f, 0f)
            GLES30.glUniform4f(shader.uMaterialPropsLoc, if (st.wetRoadFactor > 0.2f) 0.45f else 0.12f, 28f, 0f, 2f)
            road.draw()
        }

        // 4. Postes, troncos, rochas e placas rodoviárias brasileiras
        sceneryMesh?.let { props ->
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(shader.uModelLoc, 1, false, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(shader.uMvpLoc, 1, false, mvpMatrix, 0)
            GLES30.glUniform4f(shader.uColorOverrideLoc, 0f, 0f, 0f, 0f)
            GLES30.glUniform4f(shader.uMaterialPropsLoc, 0.08f, 12f, 0f, 0f)
            props.draw()
        }

        // 4a. Copas e vegetação High-Poly dos biomas com sombreamento facetado/orgânico (surfaceMode = 6)
        foliageMesh?.let { foliage ->
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(shader.uModelLoc, 1, false, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(shader.uMvpLoc, 1, false, mvpMatrix, 0)
            GLES30.glUniform4f(shader.uColorOverrideLoc, 0f, 0f, 0f, 0f)
            GLES30.glUniform4f(shader.uMaterialPropsLoc, 0.05f, 10f, 0f, 6f)
            foliage.draw()
        }

        // 4b. Luminárias emissivas nos postes públicos (acesas ao anoitecer / chuva forte)
        streetLampBulbMesh?.let { bulbs ->
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(shader.uModelLoc, 1, false, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(shader.uMvpLoc, 1, false, mvpMatrix, 0)
            GLES30.glUniform4f(shader.uColorOverrideLoc, 0f, 0f, 0f, 0f)
            GLES30.glUniform4f(shader.uMaterialPropsLoc, 0.3f, 20f, currentNightFactor * 1.45f, 0f)
            bulbs.draw()
        }

        // 4c. Edifícios urbanos e telhados/marquises/caixas d'água (surfaceMode = 4 e 0)
        cityBuildingsMesh?.let { buildings ->
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(shader.uModelLoc, 1, false, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(shader.uMvpLoc, 1, false, mvpMatrix, 0)
            GLES30.glUniform4f(shader.uColorOverrideLoc, 0f, 0f, 0f, 0f)
            GLES30.glUniform4f(shader.uMaterialPropsLoc, 0.25f, 24f, 0f, 4f)
            buildings.draw()
        }
        cityRoofsMesh?.let { roofs ->
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(shader.uModelLoc, 1, false, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(shader.uMvpLoc, 1, false, mvpMatrix, 0)
            GLES30.glUniform4f(shader.uColorOverrideLoc, 0f, 0f, 0f, 0f)
            GLES30.glUniform4f(shader.uMaterialPropsLoc, 0.16f, 16f, 0f, 0f)
            roofs.draw()
        }

        // 4d. Sombras direcionais projetadas no solo para veículos e estruturas
        if (settings.shadowsEnabled && !isMirrorPass) {
            drawProjectedGroundShadows(st)
        }

        // 5. Postos, Restaurantes, Pedágios, Balanças, PRF e Docas iluminados
        drawHighwayDecorAndStations(st.worldX, st.worldZ, st.pareSigaRedLight)
        if (!isMirrorPass) {
            drawCitySidewalkPedestrians(st.worldX, st.worldZ)
        }

        // 6. Tráfego IA High-Poly (rodas, cabines, vidros, faróis e lanternas à noite)
        drawAiTrafficVehicles()

        // 7. Caminhão do Jogador High-Poly + Espelhos 3D texturizados + Cockpit 3D + Carreta(s)
        drawPlayerTruckAndTrailer(isMirrorPass = isMirrorPass)

        // 7b. Partículas 3D High-Poly (escape diesel, poeira na terra e spray na pista molhada)
        if (!isMirrorPass) {
            drawHighPolyParticles()
        }

        // 8. Chuva 3D inclinada pelo vento
        if (st.rainIntensity > 0.12f && !isMirrorPass) {
            drawRainStreaks(camX, camY, camZ, fwdX, fwdZ, st.rainIntensity, st.windSpeedKmh, st.windAngleRad)
        }
    }

    private fun uploadNearbyWorldLights(camX: Float, camZ: Float, fwdX: Float, fwdZ: Float, isMirrorPass: Boolean) {
        val isEcoPerf = settings.ecoMode || isSoftwareRenderer || adaptiveLowPerf
        val lookBiasX = if (isMirrorPass) camX - fwdX * 18f else camX + fwdX * 26f
        val lookBiasZ = if (isMirrorPass) camZ - fwdZ * 18f else camZ + fwdZ * 26f
        val maxLights = when {
            isMirrorPass -> 3
            isEcoPerf -> 4
            else -> ShaderProgram.MAX_WORLD_LIGHTS
        }
        var count = 0
        val lights = cachedBatchLights

        for (idx in lights.indices) {
            val l = lights[idx]
            val activeLevel = when {
                l.beaconMode > 0 -> 1f
                l.nightOnly -> currentNightFactor
                else -> (0.35f + currentNightFactor * 0.85f).coerceAtMost(1.2f)
            }
            if (activeLevel <= 0.06f) continue
            val dx = l.x - lookBiasX
            val dz = l.z - lookBiasZ
            val distSq = dx * dx + dz * dz
            if (distSq >= 210f * 210f) continue

            if (count < maxLights || distSq < bestLightDistSq[count - 1]) {
                val limit = if (count < maxLights) count++ else maxLights - 1
                var pos = limit
                while (pos > 0 && bestLightDistSq[pos - 1] > distSq) {
                    bestLightDistSq[pos] = bestLightDistSq[pos - 1]
                    bestLightIdx[pos] = bestLightIdx[pos - 1]
                    pos--
                }
                bestLightDistSq[pos] = distSq
                bestLightIdx[pos] = idx
            }
        }

        for (i in 0 until count) {
            val l = lights[bestLightIdx[i]]
            val base = i * 4
            lightPosRadBuffer[base] = l.x
            lightPosRadBuffer[base + 1] = l.y
            lightPosRadBuffer[base + 2] = l.z
            lightPosRadBuffer[base + 3] = l.radius

            var lr = l.r
            var lg = l.g
            var lb = l.b
            var pow = l.power * (if (l.nightOnly) currentNightFactor else (0.4f + currentNightFactor * 0.8f))

            if (l.beaconMode == 1) {
                val redPhase = sin(worldClockSec * 8.5f) > 0f
                if (redPhase) {
                    lr = 1.0f; lg = 0.14f; lb = 0.12f
                } else {
                    lr = 0.14f; lg = 0.45f; lb = 1.0f
                }
                pow = l.power
            } else if (l.beaconMode == 2) {
                val pulse = 0.35f + 0.65f * abs(sin(worldClockSec * 4.5f))
                pow = l.power * pulse
            }

            lightColPowBuffer[base] = lr
            lightColPowBuffer[base + 1] = lg
            lightColPowBuffer[base + 2] = lb
            lightColPowBuffer[base + 3] = pow
        }

        GLES30.glUniform1i(shader.uLightCountLoc, count)
        if (count > 0) {
            GLES30.glUniform4fv(shader.uLightPosRadiusLoc, count, lightPosRadBuffer, 0)
            GLES30.glUniform4fv(shader.uLightColorPowerLoc, count, lightColPowBuffer, 0)
        }
    }

    private fun drawAiTrafficVehicles() {
        val st = physics.state
        val isEcoPerf = settings.ecoMode || isSoftwareRenderer || adaptiveLowPerf
        val lightsOn = currentNightFactor > 0.22f || st.rainIntensity > 0.25f || st.fogDensity > 0.4f
        val headEmissive = if (lightsOn) 1.25f else 0.15f
        val rawActiveAi = (physics.aiTraffic.size * settings.trafficDensity).toInt().coerceIn(0, physics.aiTraffic.size)
        val activeAi = when {
            isSoftwareRenderer || adaptiveLowPerf -> rawActiveAi.coerceAtMost(6)
            settings.ecoMode -> rawActiveAi.coerceAtMost(8)
            else -> rawActiveAi
        }
        val playerMx = st.worldX * 12f
        val playerMz = st.worldZ * 12f
        val maxDistSq = if (isEcoPerf) 185f * 185f else 280f * 280f

        for (i in 0 until activeAi) {
            val v = physics.aiTraffic[i]
            val vx = v.worldX * 12f
            val vz = v.worldZ * 12f
            val dx = vx - playerMx
            val dz = vz - playerMz
            if (dx * dx + dz * dz > maxDistSq) continue
            val tailEmissive = if (v.braking) 1.75f else if (lightsOn) 0.95f else 0.35f
            val vy = obbStreamer.sampleTerrainHeight(v.worldX, v.worldZ)
            val deg = Math.toDegrees(v.headingRad.toDouble()).toFloat()
            val cr = v.colorRgb[0]; val cg = v.colorRgb[1]; val cb = v.colorRgb[2]

            val aiGlb = vinishPack?.aiVehicle(v.type, v.id)
            if (aiGlb != null) {
                val keepOriginalLivery = aiGlb.name.startsWith("ai_police") ||
                    aiGlb.name.startsWith("ai_ambulance") ||
                    aiGlb.name.startsWith("ai_taxi") ||
                    aiGlb.name.startsWith("ai_school_bus") ||
                    aiGlb.name.startsWith("ai_city_bus") ||
                    aiGlb.name.startsWith("ai_garbage_truck")
                drawGlbModel(
                    model = aiGlb,
                    wx = vx, wy = vy, wz = vz,
                    yawDeg = deg,
                    paintR = cr, paintG = cg, paintB = cb,
                    paintMix = if (keepOriginalLivery) 0f else 0.90f,
                    spinDeg = wheelSpinDeg,
                )
                val halfW = (aiGlb.widthX * 0.36f).coerceIn(0.55f, 1.05f)
                val frontZ = aiGlb.lengthZ * 0.5f - 0.04f
                val rearZ = -aiGlb.lengthZ * 0.5f + 0.04f
                val headY = if (v.type == 0) 0.64f else 0.84f
                val tailY = if (v.type == 0) 0.68f else 0.92f
                drawVehiclePart(vx, vy, vz, deg, -halfW, headY, frontZ, 0.32f, 0.16f, 0.06f, 1.0f, 0.95f, 0.76f, emissive = headEmissive)
                drawVehiclePart(vx, vy, vz, deg, halfW, headY, frontZ, 0.32f, 0.16f, 0.06f, 1.0f, 0.95f, 0.76f, emissive = headEmissive)
                drawVehiclePart(vx, vy, vz, deg, -halfW, tailY, rearZ, 0.32f, 0.16f, 0.06f, 0.96f, 0.12f, 0.10f, emissive = tailEmissive)
                drawVehiclePart(vx, vy, vz, deg, halfW, tailY, rearZ, 0.32f, 0.16f, 0.06f, 0.96f, 0.12f, 0.10f, emissive = tailEmissive)
                continue
            }

            when (v.type) {
                1 -> {
                    // Ônibus rodoviário High-Poly esculpido (fallback)
                    drawVehiclePart(vx, vy, vz, deg, 0f, 0f, 0f, 1f, 1f, 1f, cr, cg, cb, mesh = vehicleMeshes.aiBusBody, spec = 0.48f, shininess = 42f, useColorOverride = true)
                    drawVehiclePart(vx, vy, vz, deg, 0f, 0f, 0f, 1f, 1f, 1f, 1f, 1f, 1f, mesh = vehicleMeshes.aiBusGlass, spec = 0.90f, shininess = 72f, emissive = if (lightsOn) 0.22f else 0f, useColorOverride = false)
                    drawVehiclePart(vx, vy, vz, deg, -0.88f, 0.84f, 5.26f, 0.42f, 0.20f, 0.06f, 1.0f, 0.96f, 0.78f, emissive = headEmissive)
                    drawVehiclePart(vx, vy, vz, deg, 0.88f, 0.84f, 5.26f, 0.42f, 0.20f, 0.06f, 1.0f, 0.96f, 0.78f, emissive = headEmissive)
                    drawVehiclePart(vx, vy, vz, deg, -0.88f, 0.98f, -5.24f, 0.40f, 0.22f, 0.06f, 0.96f, 0.12f, 0.10f, emissive = tailEmissive)
                    drawVehiclePart(vx, vy, vz, deg, 0.88f, 0.98f, -5.24f, 0.40f, 0.22f, 0.06f, 0.96f, 0.12f, 0.10f, emissive = tailEmissive)
                    drawAiWheel(vx, vy, vz, deg, -1.14f, 0.46f, 3.3f, 0.92f)
                    drawAiWheel(vx, vy, vz, deg, 1.14f, 0.46f, 3.3f, 0.92f)
                    drawAiWheel(vx, vy, vz, deg, -1.14f, 0.46f, -3.2f, 0.92f)
                    drawAiWheel(vx, vy, vz, deg, 1.14f, 0.46f, -3.2f, 0.92f)
                }
                2 -> {
                    // Caminhão baú IA High-Poly esculpido (fallback)
                    drawVehiclePart(vx, vy, vz, deg, 0f, 0f, 0f, 1f, 1f, 1f, cr, cg, cb, mesh = vehicleMeshes.aiTruckCab, spec = 0.50f, shininess = 42f, useColorOverride = true)
                    drawVehiclePart(vx, vy, vz, deg, 0f, 0f, 0f, 1f, 1f, 1f, 1f, 1f, 1f, mesh = vehicleMeshes.aiTruckBox, spec = 0.25f, useColorOverride = false)
                    drawVehiclePart(vx, vy, vz, deg, 0f, 1.92f, 3.16f, 1.96f, 0.72f, 0.08f, 0.14f, 0.22f, 0.30f, spec = 0.88f)
                    drawVehiclePart(vx, vy, vz, deg, -0.82f, 0.82f, 3.22f, 0.36f, 0.20f, 0.06f, 1.0f, 0.95f, 0.78f, emissive = headEmissive)
                    drawVehiclePart(vx, vy, vz, deg, 0.82f, 0.82f, 3.22f, 0.36f, 0.20f, 0.06f, 1.0f, 0.95f, 0.78f, emissive = headEmissive)
                    drawVehiclePart(vx, vy, vz, deg, -0.88f, 0.85f, -3.88f, 0.38f, 0.18f, 0.06f, 0.96f, 0.12f, 0.10f, emissive = tailEmissive)
                    drawVehiclePart(vx, vy, vz, deg, 0.88f, 0.85f, -3.88f, 0.38f, 0.18f, 0.06f, 0.96f, 0.12f, 0.10f, emissive = tailEmissive)
                    drawAiWheel(vx, vy, vz, deg, -1.08f, 0.45f, 2.1f, 0.90f)
                    drawAiWheel(vx, vy, vz, deg, 1.08f, 0.45f, 2.1f, 0.90f)
                    drawAiWheel(vx, vy, vz, deg, -1.08f, 0.45f, -2.0f, 0.90f)
                    drawAiWheel(vx, vy, vz, deg, 1.08f, 0.45f, -2.0f, 0.90f)
                }
                else -> {
                    // Carro de passeio High-Poly esculpido (fallback)
                    drawVehiclePart(vx, vy, vz, deg, 0f, 0f, 0f, 1f, 1f, 1f, cr, cg, cb, mesh = vehicleMeshes.aiCarBody, spec = 0.62f, shininess = 52f, useColorOverride = true)
                    drawVehiclePart(vx, vy, vz, deg, 0f, 0f, 0f, 1f, 1f, 1f, 1f, 1f, 1f, mesh = vehicleMeshes.aiCarGlass, spec = 0.92f, shininess = 76f, useColorOverride = false)
                    drawVehiclePart(vx, vy, vz, deg, -0.64f, 0.66f, 2.13f, 0.32f, 0.18f, 0.06f, 1.0f, 0.95f, 0.75f, emissive = headEmissive)
                    drawVehiclePart(vx, vy, vz, deg, 0.64f, 0.66f, 2.13f, 0.32f, 0.18f, 0.06f, 1.0f, 0.95f, 0.75f, emissive = headEmissive)
                    drawVehiclePart(vx, vy, vz, deg, -0.64f, 0.68f, -2.13f, 0.32f, 0.16f, 0.06f, 0.95f, 0.12f, 0.10f, emissive = tailEmissive)
                    drawVehiclePart(vx, vy, vz, deg, 0.64f, 0.68f, -2.13f, 0.32f, 0.16f, 0.06f, 0.95f, 0.12f, 0.10f, emissive = tailEmissive)
                    drawAiWheel(vx, vy, vz, deg, -0.88f, 0.34f, 1.25f, 0.68f)
                    drawAiWheel(vx, vy, vz, deg, 0.88f, 0.34f, 1.25f, 0.68f)
                    drawAiWheel(vx, vy, vz, deg, -0.88f, 0.34f, -1.25f, 0.68f)
                    drawAiWheel(vx, vy, vz, deg, 0.88f, 0.34f, -1.25f, 0.68f)
                }
            }
        }
    }

    private fun drawAiWheel(
        cx: Float, baseY: Float, cz: Float,
        yawDeg: Float, lx: Float, ly: Float, lz: Float, diam: Float,
    ) {
        drawVehiclePart(cx, baseY, cz, yawDeg, lx, ly, lz, diam, diam, diam, 1f, 1f, 1f, mesh = vehicleMeshes.aiTireSingle, spec = 0.14f, useColorOverride = false)
        drawVehiclePart(cx, baseY, cz, yawDeg, lx, ly, lz, diam, diam, diam, 1f, 1f, 1f, mesh = vehicleMeshes.aiRimSingle, spec = 0.75f, useColorOverride = false)
    }

    private fun drawHighwayDecorAndStations(wx: Float, wz: Float, pareSigaRed: Boolean) {
        val stations = cachedStations
        val isEcoPerf = settings.ecoMode || isSoftwareRenderer || adaptiveLowPerf
        val decorBoxMesh = beveledBoxMesh
        val lampGlow = (0.28f + currentNightFactor * 1.15f).coerceAtMost(1.45f)
        val maxRadiusSq = if (isEcoPerf) 18f * 18f else 26f * 26f

        for (i in stations.indices) {
            val s = stations[i]
            val dwx = s.worldX - wx
            val dwz = s.worldZ - wz
            if (dwx * dwx + dwz * dwz > maxRadiusSq) continue
            val sx = s.worldX * 12f
            val sz = s.worldZ * 12f
            val sy = obbStreamer.sampleTerrainHeight(s.worldX, s.worldZ)
            val deg = Math.toDegrees(s.headingRad.toDouble()).toFloat()
            val vPack = vinishPack
            when (s.type) {
                RoadStationType.POSTO -> {
                    val canopy = vPack?.get("station_fuel_canopy")
                    val pump = vPack?.get("station_fuel_pump")
                    val kiosk = vPack?.get("station_kiosk")
                    val pylon = vPack?.get("station_price_pylon")
                    if (canopy != null) {
                        drawGlbModel(canopy, sx, sy, sz, deg, lx = 11.5f, ly = 0f, lz = 0f, localYawDeg = 90f, sx = 1.35f, sy = 1.05f, sz = 1.35f)
                        for (zOff in POSTO_LED_Z_OFFSETS) {
                            drawVehiclePart(sx, sy, sz, deg, 11.5f, 4.95f, zOff, 7.6f, 0.10f, 1.8f, 0.98f, 0.98f, 0.90f, emissive = lampGlow)
                        }
                        if (pump != null) {
                            drawGlbModel(pump, sx, sy, sz, deg, lx = 11.5f, ly = 0.05f, lz = -2.4f, localYawDeg = 90f)
                            drawGlbModel(pump, sx, sy, sz, deg, lx = 11.5f, ly = 0.05f, lz = 2.4f, localYawDeg = 90f)
                        }
                        if (kiosk != null) {
                            drawGlbModel(kiosk, sx, sy, sz, deg, lx = 20.5f, ly = 0f, lz = 0f, localYawDeg = -90f, sx = 2.1f, sy = 1.45f, sz = 2.2f)
                        }
                        if (pylon != null) {
                            drawGlbModel(pylon, sx, sy, sz, deg, lx = 6.5f, ly = 0f, lz = -8.6f, localYawDeg = 90f, sx = 1.0f, sy = 1.15f, sz = 1.0f)
                        }
                    } else {
                        drawVehiclePart(sx, sy, sz, deg, 11.5f, 5.1f, 0f, 13.4f, 0.82f, 18.4f, 0.96f, 0.62f, 0.05f, mesh = decorBoxMesh, spec = 0.35f)
                        drawVehiclePart(sx, sy, sz, deg, 11.5f, 5.65f, 0f, 11.8f, 0.45f, 16.8f, 0.14f, 0.56f, 0.34f, mesh = decorBoxMesh, spec = 0.3f)
                        drawVehiclePart(sx, sy, sz, deg, 11.5f, 5.15f, 0f, 13.5f, 0.24f, 18.5f, 1.0f, 0.88f, 0.45f, emissive = lampGlow * 0.65f)
                        for (zOff in POSTO_LED_Z_OFFSETS) {
                            drawVehiclePart(sx, sy, sz, deg, 11.5f, 4.65f, zOff, 9.2f, 0.12f, 2.2f, 0.98f, 0.98f, 0.90f, emissive = lampGlow)
                        }
                        drawVehiclePart(sx, sy, sz, deg, 11.5f, 2.4f, -6.5f, 0.72f, 4.8f, 0.72f, 0.86f, 0.88f, 0.90f, mesh = cylYMesh, spec = 0.5f)
                        drawVehiclePart(sx, sy, sz, deg, 11.5f, 2.4f, 6.5f, 0.72f, 4.8f, 0.72f, 0.86f, 0.88f, 0.90f, mesh = cylYMesh, spec = 0.5f)
                        drawVehiclePart(sx, sy, sz, deg, 11.5f, 0.22f, 0f, 2.1f, 0.32f, 8.2f, 0.64f, 0.66f, 0.68f, mesh = decorBoxMesh)
                        drawVehiclePart(sx, sy, sz, deg, 11.5f, 1.05f, -2.3f, 1.15f, 1.75f, 0.95f, 0.10f, 0.65f, 0.38f, mesh = decorBoxMesh, spec = 0.4f)
                        drawVehiclePart(sx, sy, sz, deg, 11.5f, 1.05f, 2.3f, 1.15f, 1.75f, 0.95f, 0.90f, 0.18f, 0.14f, mesh = decorBoxMesh, spec = 0.4f)
                        drawRotatedBuildingBox(sx, sy, sz, deg, 21f, 2.8f, 0f, 9f, 5.6f, 15f, 0.24f, 0.28f, 0.34f)
                    }
                    if (dwx * dwx + dwz * dwz < 36f) {
                        drawArticulatedCrewMember(sx, sy, sz, deg, lx = 10.1f, lz = 0.6f, localYawDeg = -90f, role = CrewRole.FUEL_ATTENDANT, clip = HumanoidClip.FUEL_ATTENDANT, phaseOffset = i * 1.1f)
                    }
                }
                RoadStationType.BALANCA, RoadStationType.PEDAGIO, RoadStationType.PRF -> {
                    val tollPlaza = vPack?.get("station_toll_plaza")
                    if (tollPlaza != null) {
                        drawGlbModel(tollPlaza, sx, sy, sz, deg, lx = 0f, ly = 0f, lz = 0f, sx = 0.48f, sy = 0.88f, sz = 0.48f)
                        drawVehiclePart(sx, sy, sz, deg, -2.6f, 4.88f, 0f, 2.4f, 0.12f, 1.2f, 0.94f, 0.97f, 1.0f, emissive = lampGlow)
                        drawVehiclePart(sx, sy, sz, deg, 2.6f, 4.88f, 0f, 2.4f, 0.12f, 1.2f, 0.94f, 0.97f, 1.0f, emissive = lampGlow)
                    } else {
                        val col = when (s.type) {
                            RoadStationType.PRF -> STATION_COL_PRF
                            RoadStationType.PEDAGIO -> STATION_COL_PEDAGIO
                            else -> STATION_COL_BALANCA
                        }
                        drawVehiclePart(sx, sy, sz, deg, 0f, 5.6f, 0f, 16f, 1.35f, 3.8f, col[0], col[1], col[2], mesh = decorBoxMesh, spec = 0.4f)
                        drawVehiclePart(sx, sy, sz, deg, -6.6f, 2.8f, 0f, 1.25f, 5.6f, 2.2f, 0.78f, 0.80f, 0.84f, mesh = decorBoxMesh)
                        drawVehiclePart(sx, sy, sz, deg, 6.6f, 2.8f, 0f, 1.25f, 5.6f, 2.2f, 0.78f, 0.80f, 0.84f, mesh = decorBoxMesh)
                        drawRotatedBuildingBox(sx, sy, sz, deg, 8.8f, 2.0f, 0f, 3.2f, 4.0f, 4.8f, 0.76f, 0.78f, 0.82f)
                    }

                    if (s.type == RoadStationType.PEDAGIO) {
                        val gate = vPack?.get("prop_boom_gate")
                        if (gate != null) {
                            drawGlbModel(gate, sx, sy, sz, deg, lx = -4.2f, ly = 0f, lz = -2.2f)
                        } else {
                            drawVehiclePart(sx, sy, sz, deg, 0f, 1.2f, 0f, 5.5f, 0.16f, 0.16f, 0.95f, 0.22f, 0.15f, mesh = cylXMesh)
                        }
                        drawVehiclePart(sx, sy, sz, deg, -2.6f, 5.4f, -1.95f, 0.7f, 0.7f, 0.1f, 0.12f, 0.96f, 0.36f, mesh = cylZMesh, emissive = 1.0f)
                        drawVehiclePart(sx, sy, sz, deg, 2.6f, 5.4f, -1.95f, 0.7f, 0.7f, 0.1f, 0.12f, 0.96f, 0.36f, mesh = cylZMesh, emissive = 1.0f)
                    } else if (s.type == RoadStationType.PRF) {
                        vPack?.get("ai_police")?.let { cop ->
                            drawGlbModel(cop, sx, sy, sz, deg, lx = 8.4f, ly = 0f, lz = -4.8f, localYawDeg = -18f)
                        }
                        vPack?.get("prop_cones")?.let { cones ->
                            drawGlbModel(cones, sx, sy, sz, deg, lx = 5.4f, ly = 0f, lz = -3.8f)
                        }
                        vPack?.get("prop_barricade")?.let { bar ->
                            drawGlbModel(bar, sx, sy, sz, deg, lx = 6.2f, ly = 0f, lz = 4.2f)
                        }
                        val redOn = sin(worldClockSec * 8.5f) > 0f
                        drawVehiclePart(sx, sy, sz, deg, 8.3f, 4.25f, 0f, 0.56f, 0.38f, 0.62f, if (redOn) 1f else 0.2f, 0.1f, if (redOn) 0.1f else 0.9f, mesh = sphereMesh, emissive = 1.4f)
                        drawVehiclePart(sx, sy, sz, deg, 9.3f, 4.25f, 0f, 0.56f, 0.38f, 0.62f, if (redOn) 0.1f else 0.2f, 0.4f, if (redOn) 0.2f else 1.0f, mesh = sphereMesh, emissive = 1.4f)
                        if (dwx * dwx + dwz * dwz < 36f) {
                            drawArticulatedCrewMember(sx, sy, sz, deg, lx = 6.2f, lz = -1.6f, localYawDeg = -145f, role = CrewRole.PRF_AGENT, clip = HumanoidClip.MARSHAL_SIGNAL, phaseOffset = i * 0.7f)
                        }
                    } else {
                        vPack?.get("prop_jersey_barrier")?.let { jb ->
                            drawGlbModel(jb, sx, sy, sz, deg, lx = -8.6f, ly = 0f, lz = -3.5f, localYawDeg = 90f)
                            drawGlbModel(jb, sx, sy, sz, deg, lx = 8.6f, ly = 0f, lz = -3.5f, localYawDeg = 90f)
                        }
                        vPack?.get("station_kiosk")?.let { kiosk ->
                            drawGlbModel(kiosk, sx, sy, sz, deg, lx = 10.6f, ly = 0f, lz = 0f, localYawDeg = -90f, sx = 1.1f, sy = 1.1f, sz = 1.1f)
                        }
                        if (dwx * dwx + dwz * dwz < 36f) {
                            drawArticulatedCrewMember(sx, sy, sz, deg, lx = 8.4f, lz = -1.2f, localYawDeg = -135f, role = CrewRole.DOCK_MARSHAL, clip = HumanoidClip.MARSHAL_SIGNAL, phaseOffset = i * 0.8f)
                        }
                    }
                }
                RoadStationType.PARE_E_SIGA -> {
                    val r = if (pareSigaRed) 0.98f else 0.10f
                    val g = if (pareSigaRed) 0.12f else 0.92f
                    val amberGlow = 0.4f + 0.9f * abs(sin(worldClockSec * 4.5f))
                    val pSig = vPack?.get("prop_portable_signal")
                    if (pSig != null) {
                        drawGlbModel(pSig, sx, sy, sz, deg, lx = 4.8f, ly = 0f, lz = 0f, localYawDeg = 180f, sx = 1.25f, sy = 1.25f, sz = 1.25f)
                    } else {
                        drawVehiclePart(sx, sy, sz, deg, 4.8f, 1.8f, 0f, 0.25f, 3.6f, 0.25f, 0.25f, 0.25f, 0.28f, mesh = cylYMesh)
                    }
                    drawVehiclePart(sx, sy, sz, deg, 4.8f, 3.35f, -0.15f, 0.68f, 0.78f, 0.68f, r, g, 0.08f, mesh = sphereMesh, emissive = 1.15f)
                    vPack?.get("prop_barricade")?.let { bar ->
                        drawGlbModel(bar, sx, sy, sz, deg, lx = -4.8f, ly = 0f, lz = 0f, sx = 1.2f, sy = 1.2f, sz = 1.2f)
                    } ?: drawVehiclePart(sx, sy, sz, deg, -4.8f, 0.55f, 0f, 2.0f, 1.1f, 0.9f, 0.96f, 0.46f, 0.06f, mesh = decorBoxMesh)
                    vPack?.get("prop_cones")?.let { cones ->
                        drawGlbModel(cones, sx, sy, sz, deg, lx = -3.8f, ly = 0f, lz = 3.2f)
                    }
                    drawVehiclePart(sx, sy, sz, deg, -4.8f, 1.25f, 0f, 0.38f, 0.38f, 0.38f, 1.0f, 0.68f, 0.10f, mesh = sphereMesh, emissive = amberGlow)
                }
                RoadStationType.RADAR -> {
                    drawVehiclePart(sx, sy, sz, deg, 5.4f, 2.6f, 0f, 0.28f, 5.2f, 0.28f, 0.72f, 0.75f, 0.78f, mesh = cylYMesh, spec = 0.6f)
                    drawVehiclePart(sx, sy, sz, deg, 5.4f, 4.9f, 0f, 1.35f, 0.95f, 0.8f, 0.96f, 0.82f, 0.10f, mesh = decorBoxMesh, emissive = 0.55f)
                }
                RoadStationType.BURACO -> {
                    drawVehiclePart(sx, sy, sz, deg, 0f, 0.18f, 0f, 2.8f, 0.14f, 2.4f, 0.16f, 0.11f, 0.08f, mesh = cylYMesh)
                    vPack?.get("prop_cones")?.let { cones ->
                        drawGlbModel(cones, sx, sy, sz, deg, lx = 2.6f, ly = 0f, lz = 0.4f, sx = 0.8f, sy = 0.8f, sz = 0.8f)
                    }
                }
                RoadStationType.OFICINA -> {
                    val workshop = vPack?.get("building_workshop")
                    if (workshop != null) {
                        drawGlbModel(workshop, sx, sy, sz, deg, lx = -13.5f, ly = 0f, lz = 0f, localYawDeg = -90f, sx = 0.72f, sy = 0.95f, sz = 0.68f)
                        vPack.get("prop_tool_chest")?.let { tc ->
                            drawGlbModel(tc, sx, sy, sz, deg, lx = -5.6f, ly = 0f, lz = 4.0f, localYawDeg = 90f)
                        }
                        vPack.get("prop_drum")?.let { drum ->
                            drawGlbModel(drum, sx, sy, sz, deg, lx = -5.6f, ly = 0f, lz = -4.2f)
                        }
                    } else {
                        drawRotatedBuildingBox(sx, sy, sz, deg, -11.5f, 3.6f, 0f, 13f, 7.2f, 18f, 0.26f, 0.34f, 0.42f)
                        drawVehiclePart(sx, sy, sz, deg, -11.5f, 7.4f, 0f, 13.6f, 0.7f, 18.6f, 0.08f, 0.58f, 0.38f, mesh = decorBoxMesh)
                        drawVehiclePart(sx, sy, sz, deg, -4.9f, 2.1f, 0f, 0.18f, 4.2f, 6.2f, 0.12f, 0.15f, 0.18f)
                    }
                    drawVehiclePart(sx, sy, sz, deg, -4.8f, 4.55f, 0f, 0.35f, 0.28f, 4.6f, 1.0f, 0.90f, 0.56f, mesh = decorBoxMesh, emissive = lampGlow)
                    if (dwx * dwx + dwz * dwz < 36f) {
                        drawArticulatedCrewMember(sx, sy, sz, deg, lx = -4.2f, lz = 1.4f, localYawDeg = 90f, role = CrewRole.FUEL_ATTENDANT, clip = HumanoidClip.IDLE_BREATH, phaseOffset = i * 0.6f)
                    }
                }
                RoadStationType.DOCA -> Unit // Renderizada como Pátio completo da empresa em drawCompanyYards()
            }
        }
        drawCompanyYards(wx, wz, lampGlow)
        drawGarageYards(wx, wz, lampGlow)
    }

    private fun drawCompanyYards(wx: Float, wz: Float, lampGlow: Float) {
        val yards = cachedYards
        val st = physics.state
        val destCityId = st.activeOffer?.destCityId
        val pulse = 0.65f + 0.35f * sin(worldClockSec * 4.2f)
        val isEcoPerf = settings.ecoMode || isSoftwareRenderer || adaptiveLowPerf
        val maxRadiusSq = if (isEcoPerf) 18f * 18f else 28f * 28f

        for (i in yards.indices) {
            val y = yards[i]
            val dwx = y.centerWorldX - wx
            val dwz = y.centerWorldZ - wz
            if (dwx * dwx + dwz * dwz > maxRadiusSq) continue

            val cx = y.centerWorldX * 12f
            val cz = y.centerWorldZ * 12f
            val cy = obbStreamer.sampleTerrainHeight(y.centerWorldX, y.centerWorldZ)
            val deg = Math.toDegrees(y.facingHeadingRad.toDouble()).toFloat()

            // Muros perimetrais do pátio (43m x 43m dentro do quarteirão, portão aberto de 14.4m em lz = -21.5)
            drawVehiclePart(cx, cy, cz, deg, -21.5f, 1.5f, 0f, 0.65f, 3.0f, 43.0f, 0.60f, 0.62f, 0.65f)
            drawVehiclePart(cx, cy, cz, deg, 21.5f, 1.5f, 0f, 0.65f, 3.0f, 43.0f, 0.60f, 0.62f, 0.65f)
            drawVehiclePart(cx, cy, cz, deg, 0f, 1.5f, 21.5f, 43.6f, 3.0f, 0.65f, 0.60f, 0.62f, 0.65f)
            drawVehiclePart(cx, cy, cz, deg, -14.35f, 1.5f, -21.5f, 14.3f, 3.0f, 0.65f, 0.60f, 0.62f, 0.65f)
            drawVehiclePart(cx, cy, cz, deg, 14.35f, 1.5f, -21.5f, 14.3f, 3.0f, 0.65f, 0.60f, 0.62f, 0.65f)

            // Pórtico & portão de entrada aberto + guarita
            drawVehiclePart(cx, cy, cz, deg, -7.4f, 3.1f, -21.5f, 1.0f, 6.2f, 1.0f, 0.24f, 0.28f, 0.34f, mesh = beveledBoxMesh)
            drawVehiclePart(cx, cy, cz, deg, 7.4f, 3.1f, -21.5f, 1.0f, 6.2f, 1.0f, 0.24f, 0.28f, 0.34f, mesh = beveledBoxMesh)
            drawVehiclePart(cx, cy, cz, deg, 0f, 6.3f, -21.5f, 16.0f, 1.15f, 1.15f, 0.08f, 0.56f, 0.36f, mesh = beveledBoxMesh, spec = 0.4f)
            val isDest = y.cityId == destCityId
            val isPickupOpen = st.activeOffer == null
            val gateR = when {
                isDest -> 0.14f
                isPickupOpen -> 0.14f
                else -> 0.96f
            }
            val gateG = when {
                isDest -> 0.96f
                isPickupOpen -> 0.82f
                else -> 0.72f
            }
            val gateB = when {
                isDest -> 0.42f
                isPickupOpen -> 0.98f
                else -> 0.16f
            }
            val gateGlow = if (isDest || isPickupOpen) 1.30f * pulse else lampGlow
            drawVehiclePart(cx, cy, cz, deg, -7.4f, 5.5f, -22.1f, 0.55f, 0.55f, 0.32f, gateR, gateG, gateB, mesh = sphereMesh, emissive = gateGlow)
            drawVehiclePart(cx, cy, cz, deg, 7.4f, 5.5f, -22.1f, 0.55f, 0.55f, 0.32f, gateR, gateG, gateB, mesh = sphereMesh, emissive = gateGlow)
            // Galpão logístico vinish.dev + empilhadeira, paletes, caixas e tambores
            val vPack = vinishPack
            val warehouse = vPack?.get("building_warehouse")
            if (warehouse != null) {
                drawGlbModel(warehouse, cx, cy, cz, deg, lx = -1.8f, ly = 0f, lz = 16.6f, sx = 0.44f, sy = 0.72f, sz = 0.13f)
                vPack.get("prop_forklift")?.let { fl ->
                    val animateForklift = dwx * dwx + dwz * dwz < 36f
                    val forkShift = if (animateForklift) sin(worldClockSec * 0.45f + i) * 3.6f else 0f
                    val forkYaw = if (animateForklift && cos(worldClockSec * 0.45f + i) < 0f) 145f else -35f
                    drawGlbModel(fl, cx, cy, cz, deg, lx = 10.5f + forkShift, ly = 0f, lz = 11.4f, localYawDeg = forkYaw)
                }
                vPack.get("prop_pallet_stack")?.let { ps ->
                    drawGlbModel(ps, cx, cy, cz, deg, lx = -13.2f, ly = 0f, lz = 11.4f)
                    drawGlbModel(ps, cx, cy, cz, deg, lx = -16.2f, ly = 0f, lz = -4.5f)
                }
                vPack.get("prop_shipping_crate")?.let { sc ->
                    drawGlbModel(sc, cx, cy, cz, deg, lx = -15.6f, ly = 0f, lz = 3.2f)
                    drawGlbModel(sc, cx, cy, cz, deg, lx = -15.6f, ly = 0f, lz = 8.4f)
                }
                vPack.get("prop_drum")?.let { drum ->
                    drawGlbModel(drum, cx, cy, cz, deg, lx = 15.8f, ly = 0f, lz = 10.5f)
                    drawGlbModel(drum, cx, cy, cz, deg, lx = 16.5f, ly = 0f, lz = -9.5f)
                }
                vPack.get("station_kiosk")?.let { kiosk ->
                    drawGlbModel(kiosk, cx, cy, cz, deg, lx = -10.2f, ly = 0f, lz = -18.8f, localYawDeg = 90f, sx = 0.9f, sy = 0.9f, sz = 0.9f)
                }
            } else {
                drawVehiclePart(cx, cy, cz, deg, 0f, 4.0f, 17.6f, 34.0f, 8.0f, 7.2f, 0.27f, 0.33f, 0.40f, mesh = beveledBoxMesh, spec = 0.25f)
                drawVehiclePart(cx, cy, cz, deg, 0f, 8.15f, 17.6f, 34.8f, 0.65f, 7.8f, 0.08f, 0.58f, 0.38f, mesh = beveledBoxMesh)
                drawVehiclePart(cx, cy, cz, deg, -15.5f, 1.35f, 2.0f, 2.6f, 2.6f, 6.2f, 0.78f, 0.24f, 0.16f, mesh = beveledBoxMesh)
                drawVehiclePart(cx, cy, cz, deg, -15.5f, 1.35f, 9.2f, 2.6f, 2.6f, 6.2f, 0.16f, 0.42f, 0.68f, mesh = beveledBoxMesh)
                drawVehiclePart(cx, cy, cz, deg, -10.2f, 1.8f, -19.2f, 3.2f, 3.4f, 3.8f, 0.78f, 0.80f, 0.84f, mesh = beveledBoxMesh)
            }
            for (dockX in YARD_DOCK_X_OFFSETS) {
                drawVehiclePart(cx, cy, cz, deg, dockX, 4.7f, 13.78f, 4.4f, 0.26f, 0.35f, 1.0f, 0.90f, 0.56f, mesh = beveledBoxMesh, emissive = lampGlow)
            }

            // 4 postes tubulares de refletores do pátio
            for (px in YARD_POLE_X) {
                for (pz in YARD_POLE_Z) {
                    drawVehiclePart(cx, cy, cz, deg, px, 4.8f, pz, 0.28f, 9.6f, 0.28f, 0.66f, 0.70f, 0.74f, mesh = cylYMesh, spec = 0.5f)
                    drawVehiclePart(cx, cy, cz, deg, px * 0.95f, 9.5f, pz, 1.1f, 0.26f, 0.9f, 0.96f, 0.98f, 1.0f, mesh = beveledBoxMesh, emissive = lampGlow)
                }
            }

            // Sinalização dinâmica da vaga demarcada no chão: descarga (destino ativo) ou carregamento (qualquer empresa sem carga)
            if (isDest || isPickupOpen) {
                val parkedOnSpot = if (isDest) st.isParkedOnDestBay else (st.nearbyPickupCityId == y.cityId && st.isOnPickupBay)
                val mr = when {
                    parkedOnSpot -> 0.14f
                    isDest -> 0.98f
                    else -> 0.16f
                }
                val mg = when {
                    parkedOnSpot -> 0.95f
                    isDest -> 0.74f
                    else -> 0.84f
                }
                val mbCol = when {
                    parkedOnSpot -> 0.42f
                    isDest -> 0.08f
                    else -> 1.0f
                }
                val bayGlow = if (parkedOnSpot) 1.45f else (0.75f + 0.55f * pulse)
                val bayZ = y.spotCenterLocalZ
                val hw = y.spotHalfWidthM
                val hl = y.spotHalfLengthM

                drawVehiclePart(cx, cy, cz, deg, -hw, 0.32f, bayZ, 0.26f, 0.08f, hl * 2f, mr, mg, mbCol, emissive = bayGlow)
                drawVehiclePart(cx, cy, cz, deg, hw, 0.32f, bayZ, 0.26f, 0.08f, hl * 2f, mr, mg, mbCol, emissive = bayGlow)
                drawVehiclePart(cx, cy, cz, deg, 0f, 0.33f, bayZ + hl, hw * 2f + 0.3f, 0.10f, 0.38f, mr, mg, mbCol, emissive = bayGlow)
                drawVehiclePart(cx, cy, cz, deg, 0f, 0.33f, bayZ - hl, hw * 2f + 0.3f, 0.10f, 0.32f, mr, mg, mbCol, emissive = bayGlow)

                for (cxOff in floatArrayOf(-hw, hw)) {
                    for (czOff in floatArrayOf(bayZ - hl, bayZ + hl)) {
                        drawVehiclePart(cx, cy, cz, deg, cxOff, 0.75f, czOff, 0.24f, 0.95f, 0.24f, mr, mg, mbCol, emissive = bayGlow)
                    }
                }
                if (!parkedOnSpot) {
                    val bobY = 5.4f + sin(worldClockSec * 3.4f) * 0.45f
                    drawVehiclePart(cx, cy, cz, deg, 0f, bobY, bayZ, 1.35f, 1.35f, 1.35f, mr, mg, mbCol, mesh = sphereMesh, emissive = 1.25f)
                    drawVehiclePart(cx, cy, cz, deg, 0f, bobY - 1.1f, bayZ, 0.45f, 1.0f, 0.45f, mr, mg, mbCol, mesh = cylYMesh, emissive = 1.25f)
                    if (dwx * dwx + dwz * dwz < 25f) {
                        drawArticulatedCrewMember(cx, cy, cz, deg, lx = -hw - 1.4f, lz = bayZ + hl * 0.65f, localYawDeg = 160f, role = CrewRole.DOCK_MARSHAL, clip = HumanoidClip.MARSHAL_SIGNAL, phaseOffset = i * 0.9f)
                    }
                }
            }
        }
    }

    private fun drawGarageYards(wx: Float, wz: Float, lampGlow: Float) {
        val garages = cachedGarages
        val isEcoPerf = settings.ecoMode || isSoftwareRenderer || adaptiveLowPerf
        val maxRadiusSq = if (isEcoPerf) 16f * 16f else 28f * 28f
        for (i in garages.indices) {
            val g = garages[i]
            val dwx = g.centerWorldX - wx
            val dwz = g.centerWorldZ - wz
            if (dwx * dwx + dwz * dwz > maxRadiusSq) continue

            val cx = g.centerWorldX * 12f
            val cz = g.centerWorldZ * 12f
            val cy = obbStreamer.sampleTerrainHeight(g.centerWorldX, g.centerWorldZ)
            val deg = Math.toDegrees(g.facingHeadingRad.toDouble()).toFloat()

            // Muros perimetrais da Garagem (43m x 43m) com portão aberto de 14.4m na saída (+21.5m)
            drawVehiclePart(cx, cy, cz, deg, -21.5f, 1.5f, 0f, 0.65f, 3.0f, 43.0f, 0.56f, 0.60f, 0.66f)
            drawVehiclePart(cx, cy, cz, deg, 21.5f, 1.5f, 0f, 0.65f, 3.0f, 43.0f, 0.56f, 0.60f, 0.66f)
            drawVehiclePart(cx, cy, cz, deg, 0f, 1.5f, -21.5f, 43.6f, 3.0f, 0.65f, 0.56f, 0.60f, 0.66f)
            drawVehiclePart(cx, cy, cz, deg, -14.35f, 1.5f, 21.5f, 14.3f, 3.0f, 0.65f, 0.56f, 0.60f, 0.66f)
            drawVehiclePart(cx, cy, cz, deg, 14.35f, 1.5f, 21.5f, 14.3f, 3.0f, 0.65f, 0.56f, 0.60f, 0.66f)

            // Pórtico azul/âmbar da garagem no portão de saída (+21.5m)
            drawVehiclePart(cx, cy, cz, deg, -7.4f, 3.2f, 21.5f, 1.0f, 6.4f, 1.0f, 0.16f, 0.24f, 0.34f, mesh = beveledBoxMesh)
            drawVehiclePart(cx, cy, cz, deg, 7.4f, 3.2f, 21.5f, 1.0f, 6.4f, 1.0f, 0.16f, 0.24f, 0.34f, mesh = beveledBoxMesh)
            drawVehiclePart(cx, cy, cz, deg, 0f, 6.5f, 21.5f, 16.0f, 1.15f, 1.15f, 0.12f, 0.44f, 0.82f, mesh = beveledBoxMesh, spec = 0.45f)
            drawVehiclePart(cx, cy, cz, deg, -7.4f, 5.5f, 20.9f, 0.55f, 0.55f, 0.32f, 0.22f, 0.78f, 1.0f, mesh = sphereMesh, emissive = 1.15f)
            drawVehiclePart(cx, cy, cz, deg, 7.4f, 5.5f, 20.9f, 0.55f, 0.55f, 0.32f, 0.22f, 0.78f, 1.0f, mesh = sphereMesh, emissive = 1.15f)

            // Oficina, bomba de diesel e ferramentas da garagem (vinish.dev)
            val vPack = vinishPack
            val garageWorkshop = vPack?.get("building_workshop")
            if (garageWorkshop != null) {
                drawGlbModel(garageWorkshop, cx, cy, cz, deg, lx = -17.2f, ly = 0f, lz = -4.0f, localYawDeg = 90f, sx = 1.05f, sy = 0.92f, sz = 0.36f)
                vPack.get("station_fuel_pump")?.let { pump ->
                    drawGlbModel(pump, cx, cy, cz, deg, lx = 13.5f, ly = 0f, lz = -2.0f, localYawDeg = -90f)
                }
                vPack.get("prop_tool_chest")?.let { tc ->
                    drawGlbModel(tc, cx, cy, cz, deg, lx = -10.5f, ly = 0f, lz = -8.0f, localYawDeg = 90f)
                }
                vPack.get("prop_drum")?.let { drum ->
                    drawGlbModel(drum, cx, cy, cz, deg, lx = -10.5f, ly = 0f, lz = 3.0f)
                }
                vPack.get("prop_forklift")?.let { fl ->
                    drawGlbModel(fl, cx, cy, cz, deg, lx = 12.8f, ly = 0f, lz = 7.0f, localYawDeg = -135f)
                }
            } else {
                drawRotatedBuildingBox(cx, cy, cz, deg, -16.2f, 3.2f, -4.0f, 8.2f, 6.4f, 27.6f, 0.24f, 0.30f, 0.38f)
                drawVehiclePart(cx, cy, cz, deg, -16.2f, 6.6f, -4.0f, 9.0f, 0.65f, 28.4f, 0.12f, 0.44f, 0.82f, mesh = beveledBoxMesh)
                for (doorZ in floatArrayOf(-11.0f, -2.0f, 6.0f)) {
                    drawVehiclePart(cx, cy, cz, deg, -12.05f, 2.2f, doorZ, 0.18f, 4.2f, 4.8f, 0.10f, 0.14f, 0.18f)
                }
            }
            for (doorZ in floatArrayOf(-11.0f, -2.0f, 6.0f)) {
                drawVehiclePart(cx, cy, cz, deg, -11.9f, 4.7f, doorZ, 0.25f, 0.26f, 3.8f, 1.0f, 0.90f, 0.58f, mesh = beveledBoxMesh, emissive = lampGlow)
            }

            // Cobertura aberta de estacionamento do caminhão (colunas tubulares fora do corredor central)
            drawVehiclePart(cx, cy, cz, deg, 0f, 6.4f, 2.0f, 9.6f, 0.45f, 16.0f, 0.14f, 0.46f, 0.84f, mesh = beveledBoxMesh, spec = 0.35f)
            drawVehiclePart(cx, cy, cz, deg, -4.6f, 3.2f, -5.2f, 0.38f, 6.4f, 0.38f, 0.72f, 0.75f, 0.78f, mesh = cylYMesh, spec = 0.5f)
            drawVehiclePart(cx, cy, cz, deg, 4.6f, 3.2f, -5.2f, 0.38f, 6.4f, 0.38f, 0.72f, 0.75f, 0.78f, mesh = cylYMesh, spec = 0.5f)
            drawVehiclePart(cx, cy, cz, deg, -4.6f, 3.2f, 9.2f, 0.38f, 6.4f, 0.38f, 0.72f, 0.75f, 0.78f, mesh = cylYMesh, spec = 0.5f)
            drawVehiclePart(cx, cy, cz, deg, 4.6f, 3.2f, 9.2f, 0.38f, 6.4f, 0.38f, 0.72f, 0.75f, 0.78f, mesh = cylYMesh, spec = 0.5f)

            // Refletores nos cantos da garagem
            for (px in floatArrayOf(-19.5f, 19.5f)) {
                for (pz in floatArrayOf(-19.0f, 18.0f)) {
                    drawVehiclePart(cx, cy, cz, deg, px, 4.8f, pz, 0.28f, 9.6f, 0.28f, 0.66f, 0.70f, 0.74f, mesh = cylYMesh, spec = 0.5f)
                    drawVehiclePart(cx, cy, cz, deg, px * 0.95f, 9.5f, pz, 1.1f, 0.26f, 0.9f, 0.94f, 0.97f, 1.0f, mesh = beveledBoxMesh, emissive = lampGlow)
                }
            }
            if (dwx * dwx + dwz * dwz < 25f) {
                drawArticulatedCrewMember(cx, cy, cz, deg, lx = -9.8f, lz = 1.8f, localYawDeg = 85f, role = CrewRole.TRUCK_DRIVER, clip = HumanoidClip.IDLE_BREATH, phaseOffset = i * 0.5f)
            }
        }
    }

    private fun drawCitySidewalkPedestrians(wx: Float, wz: Float) {
        val layouts = BrazilMapCatalog.cityLayouts
        for (i in layouts.indices) {
            val layout = layouts[i]
            val dwx = layout.city.worldX - wx
            val dwz = layout.city.worldZ - wz
            if (dwx * dwx + dwz * dwz > 64f) continue

            val cx = layout.city.worldX * 12f
            val cz = layout.city.worldZ * 12f
            val cy = obbStreamer.sampleTerrainHeight(layout.city.worldX, layout.city.worldZ)
            val deg = Math.toDegrees(layout.headingRad.toDouble()).toFloat()

            // 2 pedestres animados nas calçadas da Av. Central (Mesh2Motion + ActionForge WALK_CYCLE)
            val zWalkA = sin(worldClockSec * 0.24f + i * 1.3f) * 30f
            val yawA = if (cos(worldClockSec * 0.24f + i * 1.3f) >= 0f) 0f else 180f
            drawArticulatedCrewMember(
                wx = cx, wy = cy + 0.27f, wz = cz,
                baseYawDeg = deg,
                lx = -7.6f, lz = zWalkA,
                localYawDeg = yawA,
                role = CrewRole.TRUCK_DRIVER,
                clip = HumanoidClip.WALK_CYCLE,
                phaseOffset = i * 0.7f,
            )

            val zWalkB = sin(worldClockSec * 0.21f + 2.1f + i * 0.9f) * 28f
            val yawB = if (cos(worldClockSec * 0.21f + 2.1f + i * 0.9f) >= 0f) 0f else 180f
            drawArticulatedCrewMember(
                wx = cx, wy = cy + 0.27f, wz = cz,
                baseYawDeg = deg,
                lx = 7.6f, lz = zWalkB,
                localYawDeg = yawB,
                role = CrewRole.FUEL_ATTENDANT,
                clip = HumanoidClip.WALK_CYCLE,
                phaseOffset = 1.8f + i * 0.5f,
            )
            break
        }
    }

    private fun drawRotatedBuildingBox(
        cx: Float, cy: Float, cz: Float,
        yawDeg: Float,
        lx: Float, ly: Float, lz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float,
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, cx, cy, cz)
        Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.translateM(modelMatrix, 0, lx, ly, lz)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(shader.uModelLoc, 1, false, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(shader.uMvpLoc, 1, false, mvpMatrix, 0)
        GLES30.glUniform4f(shader.uColorOverrideLoc, r, g, b, 1f)
        GLES30.glUniform4f(shader.uMaterialPropsLoc, 0.25f, 22f, 0f, 4f)
        beveledBoxMesh.draw()
    }

    private fun drawProjectedGroundShadows(st: com.example.sim.PhysicsTelemetry) {
        val alpha = (0.38f * currentDaylight * (1f - st.cloudCoverage * 0.52f)).coerceIn(0.05f, 0.40f)
        val invSunY = 1f / sunDirY.coerceAtLeast(0.32f)
        val castX = (-sunDirX * invSunY).coerceIn(-1.6f, 1.6f)
        val castZ = (-sunDirZ * invSunY).coerceIn(-1.6f, 1.6f)

        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glDepthMask(false)
        GLES30.glEnable(GLES30.GL_POLYGON_OFFSET_FILL)
        GLES30.glPolygonOffset(-2f, -2f)

        fun drawGroundShadow(wx: Float, wy: Float, wz: Float, yawDeg: Float, sx: Float, sz: Float, heightBias: Float) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, wx + castX * heightBias, wy + 0.26f, wz + castZ * heightBias)
            Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
            Matrix.scaleM(modelMatrix, 0, sx, 1f, sz)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(shader.uModelLoc, 1, false, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(shader.uMvpLoc, 1, false, mvpMatrix, 0)
            GLES30.glUniform4f(shader.uColorOverrideLoc, 0.04f, 0.05f, 0.08f, alpha)
            GLES30.glUniform4f(shader.uMaterialPropsLoc, 0f, 8f, 0f, 7f)
            shadowPatchMesh.draw()
        }

        // Sombra direcional do caminhão do jogador + carreta(s)
        val tx = st.worldX * 12f
        val tz = st.worldZ * 12f
        val headingDeg = Math.toDegrees(st.headingRad.toDouble()).toFloat()
        val truckSpec = HighPolyTruckBuilder.rigSpec(truckCategory)
        val truckLen = when {
            truckSpec.isLongNose -> 8.2f
            truckCategory.canPullSemiTrailer -> 7.2f
            truckCategory == TruckCategory.TRUCK -> 9.4f
            truckCategory == TruckCategory.TRES_QUARTOS -> 7.6f
            else -> 8.8f
        }
        drawGroundShadow(tx, st.worldY, tz, headingDeg, 3.25f, truckLen, 1.05f)

        if (trailerType != TrailerType.NENHUM && st.trailerCoupled) {
            val t1Len = if (trailerType.isArticulatedDouble) 8.6f else trailerType.lengthMeters.coerceAtMost(13.5f)
            val hitchBack = -(truckSpec.fifthWheelZ ?: -2.1f)
            val hitchX = tx - sin(st.headingRad) * hitchBack
            val hitchZ = tz - cos(st.headingRad) * hitchBack
            val t1Cx = hitchX - sin(st.trailer1HeadingRad) * (t1Len * 0.5f)
            val t1Cz = hitchZ - cos(st.trailer1HeadingRad) * (t1Len * 0.5f)
            val t1Deg = Math.toDegrees(st.trailer1HeadingRad.toDouble()).toFloat()
            drawGroundShadow(t1Cx, st.worldY, t1Cz, t1Deg, 3.25f, t1Len + 0.9f, 1.15f)
            if (trailerType.isArticulatedDouble) {
                val t2HitchX = t1Cx - sin(st.trailer1HeadingRad) * (t1Len * 0.5f + 0.8f)
                val t2HitchZ = t1Cz - cos(st.trailer1HeadingRad) * (t1Len * 0.5f + 0.8f)
                val t2Cx = t2HitchX - sin(st.trailer2HeadingRad) * (t1Len * 0.5f)
                val t2Cz = t2HitchZ - cos(st.trailer2HeadingRad) * (t1Len * 0.5f)
                val t2Deg = Math.toDegrees(st.trailer2HeadingRad.toDouble()).toFloat()
                drawGroundShadow(t2Cx, st.worldY, t2Cz, t2Deg, 3.25f, t1Len + 0.9f, 1.15f)
            }
        }

        // Sombras direcionais dos veículos de tráfego próximos
        val activeAi = (physics.aiTraffic.size * settings.trafficDensity).toInt().coerceIn(0, physics.aiTraffic.size)
        for (i in 0 until activeAi) {
            val v = physics.aiTraffic[i]
            val vx = v.worldX * 12f
            val vz = v.worldZ * 12f
            val dx = vx - tx
            val dz = vz - tz
            if (dx * dx + dz * dz > 160f * 160f) continue
            val vy = obbStreamer.sampleTerrainHeight(v.worldX, v.worldZ)
            val deg = Math.toDegrees(v.headingRad.toDouble()).toFloat()
            when (v.type) {
                1 -> drawGroundShadow(vx, vy, vz, deg, 3.1f, 11.4f, 1.1f)
                2 -> drawGroundShadow(vx, vy, vz, deg, 3.0f, 7.8f, 1.0f)
                else -> drawGroundShadow(vx, vy, vz, deg, 2.3f, 4.7f, 0.55f)
            }
        }

        GLES30.glDisable(GLES30.GL_POLYGON_OFFSET_FILL)
        GLES30.glDepthMask(true)
        GLES30.glDisable(GLES30.GL_BLEND)
    }

    private fun drawPlayerTruckAndTrailer(isMirrorPass: Boolean) {
        val st = physics.state
        val tx = st.worldX * 12f
        val ty = st.worldY
        val tz = st.worldZ * 12f
        val headingDeg = Math.toDegrees(st.headingRad.toDouble()).toFloat()
        val pitchDeg = -Math.toDegrees(st.pitchRad.toDouble()).toFloat()
        val rollDeg = Math.toDegrees((st.rollRad + if (st.isTippedOver) 0.95f else 0f).toDouble()).toFloat()
        val steerYawDeg = -Math.toDegrees(st.steerAngleRad.toDouble()).toFloat()

        val paintHex = customization.paintHex
        if (paintHex != cachedPaintHex) {
            cachedPaintHex = paintHex
            cachedPaintRgb = parseHexColor(paintHex)
        }
        val curtainHex = customization.curtainColorHex
        if (curtainHex != cachedCurtainHex) {
            cachedCurtainHex = curtainHex
            cachedCurtainRgb = parseHexColor(curtainHex)
        }
        val paint = cachedPaintRgb
        val curtain = cachedCurtainRgb

        val spec = HighPolyTruckBuilder.rigSpec(truckCategory)
        val hpTruck = highPolyTruck

        // Chassi High-Poly por categoria (Quinta Roda, Arla 32, cardã, diferencial e para-lamas)
        hpTruck?.let { hp ->
            drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, 0f, 0f, 0f, spec.bodyScale, spec.bodyScale, 1f, 1f, 1f, 1f, mesh = hp.chassisFor(truckCategory), spec = 0.36f, shininess = 32f, useColorOverride = false)
        }

        // Lanternas traseiras multi-elemento, setas âmbar e luzes de ré brancas alinhadas ao chassi
        val blinkPhase = sin(worldClockSec * 7.5f) > 0f
        val leftBlinkOn = (st.turnSignal == -1 || st.hazardActive) && blinkPhase
        val rightBlinkOn = (st.turnSignal == 1 || st.hazardActive) && blinkPhase
        val brakeGlow = if (physics.brakeInput > 0.1f && abs(st.speedKmh) > 1.2f) 1.35f else if (currentNightFactor > 0.2f) 0.72f else 0.35f
        val reverseGlow = if (st.gear == -1 && st.engineRunning) 1.40f else 0.10f
        val rearLightZ = spec.rearLightZ
        drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, -0.82f, 0.84f, rearLightZ, 0.36f, 0.17f, 0.08f, 0.95f, 0.12f, 0.10f, emissive = brakeGlow)
        drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, 0.82f, 0.84f, rearLightZ, 0.36f, 0.17f, 0.08f, 0.95f, 0.12f, 0.10f, emissive = brakeGlow)
        // Setas traseiras (em OpenGL: +X é esquerda do motorista, -X é direita)
        drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, 1.08f, 0.84f, rearLightZ, 0.18f, 0.17f, 0.08f, 0.98f, 0.62f, 0.08f, emissive = if (leftBlinkOn) 1.55f else 0.12f)
        drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, -1.08f, 0.84f, rearLightZ, 0.18f, 0.17f, 0.08f, 0.98f, 0.62f, 0.08f, emissive = if (rightBlinkOn) 1.55f else 0.12f)
        // Luzes de ré brancas
        drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, 0.54f, 0.84f, rearLightZ, 0.16f, 0.15f, 0.08f, 0.96f, 0.98f, 1.0f, emissive = reverseGlow)
        drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, -0.54f, 0.84f, rearLightZ, 0.16f, 0.15f, 0.08f, 0.96f, 0.98f, 1.0f, emissive = reverseGlow)

        val lFbo = leftMirrorFbo
        val rFbo = rightMirrorFbo
        val canTexMirror = !isMirrorPass && settings.realtimeMirrors && !settings.ecoMode &&
            leftMirrorReady && rightMirrorReady &&
            lFbo != null && rFbo != null && lFbo.isValid && rFbo.isValid

        if (cameraMode != CameraMode.CABIN || st.isWalkingMode) {
            hpTruck?.let { hp ->
                val bs = spec.bodyScale
                if (spec.isLongNose) {
                    drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, 0f, 0f, 0f, bs, bs, 1f, paint[0], paint[1], paint[2], mesh = hp.longNoseShell, spec = 0.72f, shininess = 62f, useColorOverride = true)
                    drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, 0f, 0f, 0f, bs, bs, 1f, paint[0], paint[1], paint[2], mesh = hp.longNoseHood, spec = 0.76f, shininess = 66f, useColorOverride = true)
                    drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, 0f, 0f, 0f, bs, bs, 1f, 1f, 1f, 1f, mesh = hp.longNoseTrim, spec = 0.66f, shininess = 56f, useColorOverride = false)
                    drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, 0f, 0f, 0f, bs, bs, 1f, 1f, 1f, 1f, mesh = hp.longNoseGlass, spec = 0.96f, shininess = 88f, useColorOverride = false)
                } else {
                    drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, 0f, 0f, 0f, bs, bs, 1f, paint[0], paint[1], paint[2], mesh = hp.caboverShell, spec = 0.72f, shininess = 62f, useColorOverride = true)
                    drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, 0f, 0f, 0f, bs, bs, 1f, 1f, 1f, 1f, mesh = hp.caboverTrim, spec = 0.62f, shininess = 52f, useColorOverride = false)
                    drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, 0f, 0f, 0f, bs, bs, 1f, 1f, 1f, 1f, mesh = hp.caboverGlass, spec = 0.96f, shininess = 88f, useColorOverride = false)
                }
            }

            // Luzes de posição no quebra-sol / teto
            val markerGlow = if (st.headlights != HeadlightState.OFF || currentNightFactor > 0.25f) 1.0f else 0.15f
            for (mx in CAB_MARKER_X_OFFSETS) {
                drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, mx * spec.bodyScale, spec.roofMarkerY, spec.roofMarkerZ, 0.11f, 0.06f, 0.06f, 1.0f, 0.65f, 0.08f, emissive = markerGlow)
            }

            // Faróis duplos com projetores e DRL + neblinas + setas dianteiras alinhados ao modelo
            val headEmissive = when (st.headlights) {
                HeadlightState.OFF -> 0.12f
                HeadlightState.LOW -> 0.98f
                HeadlightState.HIGH -> 1.48f
            }
            for (side in floatArrayOf(-1f, 1f)) {
                val hx = side * spec.headlightX
                drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, hx - side * 0.08f, spec.headlightY, spec.headlightZ, 0.16f, 0.15f, 0.06f, 1.0f, 0.97f, 0.86f, mesh = cylZMesh, emissive = headEmissive)
                drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, hx + side * 0.08f, spec.headlightY, spec.headlightZ, 0.14f, 0.14f, 0.06f, 0.92f, 0.96f, 1.0f, mesh = cylZMesh, emissive = headEmissive * 0.92f)
                if (!spec.isLongNose) {
                    // Filete DRL e farol de neblina inferior no para-choque do cabover
                    drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, hx, spec.headlightY - 0.09f, spec.headlightZ + 0.01f, 0.34f, 0.03f, 0.05f, 0.96f, 0.98f, 1.0f, emissive = if (st.engineRunning) 0.95f else 0.15f)
                    drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, hx, 0.52f * spec.bodyScale, spec.frontBumperZ + 0.02f, 0.16f, 0.08f, 0.05f, 1.0f, 0.95f, 0.78f, emissive = if (st.headlights != HeadlightState.OFF) 0.85f else 0.08f)
                }
            }
            // Setas dianteiras piscantes
            drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, spec.turnSignalFrontX, spec.turnSignalFrontY, spec.turnSignalFrontZ, 0.11f, 0.16f, 0.15f, 1.0f, 0.62f, 0.06f, emissive = if (leftBlinkOn) 1.55f else 0.10f)
            drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, -spec.turnSignalFrontX, spec.turnSignalFrontY, spec.turnSignalFrontZ, 0.11f, 0.16f, 0.15f, 1.0f, 0.62f, 0.06f, emissive = if (rightBlinkOn) 1.55f else 0.10f)

            drawDoorMirrorAssembly(tx, ty, tz, headingDeg, pitchDeg, rollDeg, spec = spec, isLeft = true, texId = if (canTexMirror) lFbo!!.colorTexId else 0)
            drawDoorMirrorAssembly(tx, ty, tz, headingDeg, pitchDeg, rollDeg, spec = spec, isLeft = false, texId = if (canTexMirror) rFbo!!.colorTexId else 0)

            // Cortina interna visível pelo para-brisa
            drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, 0f, spec.curtainY, spec.curtainZ, 1.98f * spec.bodyScale, 0.19f, 0.08f, curtain[0], curtain[1], curtain[2])
        } else if (!isMirrorPass) {
            // Cockpit 3D completo em High-Poly: painel envolvente, bancos anatômicos, cama leito, Rádio PX, volante e retrovisores
            drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, 0f, 0f, 0f, 1f, 1f, 1f, 1f, 1f, 1f, mesh = vehicleMeshes.cabinDash, spec = 0.28f, shininess = 26f, useColorOverride = false)
            drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, 0f, 0f, 0f, 1f, 1f, 1f, 1f, 1f, 1f, mesh = vehicleMeshes.cabinInterior, spec = 0.18f, shininess = 18f, useColorOverride = false)

            // No Bicudo 6x4, exibe o capô longo pintado e o ornamento cromado através do para-brisa!
            if (spec.isLongNose && hpTruck != null) {
                drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, 0f, 0f, 0f, 1f, 1f, 1f, paint[0], paint[1], paint[2], mesh = hpTruck.longNoseHood, spec = 0.76f, shininess = 66f, useColorOverride = true)
                drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, 0f, 2.09f, 3.16f, 0.08f, 0.08f, 0.24f, 0.92f, 0.95f, 0.98f, mesh = beveledBoxMesh, spec = 0.90f, shininess = 80f)
            }

            // Cluster iluminado sob a capela do painel
            drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, 0.55f, 1.76f, 1.66f, 0.48f, 0.15f, 0.05f, 0.08f, 0.78f, 0.55f, emissive = 0.78f)
            val wheelSpin = Math.toDegrees((st.steerAngleRad * 3.5f).toDouble()).toFloat()
            drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, 0.55f, 1.72f, 1.56f, 0.08f, 0.08f, 0.34f, 0.14f, 0.15f, 0.17f, cylZMesh, spec = 0.3f, localPitchDeg = 22f)
            drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, 0.55f, 1.84f, 1.46f, 0.46f, 0.46f, 0.46f, 0.14f, 0.15f, 0.17f, steeringWheelMesh, spec = 0.45f, localPitchDeg = 22f, localRollDeg = -wheelSpin * 0.55f, useColorOverride = false)

            // Colunas A do para-brisa na cor do caminhão + cortina superior + retrovisores externos 3D
            drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, 1.12f, 2.45f, 1.88f, 0.10f, 1.25f, 0.10f, paint[0], paint[1], paint[2])
            drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, -1.12f, 2.45f, 1.88f, 0.10f, 1.25f, 0.10f, paint[0], paint[1], paint[2])
            drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, 0f, 2.94f, 1.88f, 2.22f, 0.16f, 0.10f, curtain[0], curtain[1], curtain[2])

            drawDoorMirrorAssembly(tx, ty, tz, headingDeg, pitchDeg, rollDeg, spec = spec, isLeft = true, texId = if (canTexMirror) lFbo!!.colorTexId else 0)
            drawDoorMirrorAssembly(tx, ty, tz, headingDeg, pitchDeg, rollDeg, spec = spec, isLeft = false, texId = if (canTexMirror) rFbo!!.colorTexId else 0)

            if (customization.hasDashGps) {
                drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, -0.04f, 1.90f, 1.66f, 0.26f, 0.17f, 0.04f, 0.10f, 0.72f, 0.96f, emissive = 0.7f)
            }
            if (customization.hasThermalCup) {
                drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, 0.14f, 1.87f, 1.60f, 0.09f, 0.18f, 0.09f, 0.85f, 0.16f, 0.18f, cylYMesh, spec = 0.6f)
            }
            if (customization.hasCabFan) {
                drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, -0.44f, 2.02f, 1.66f, 0.18f, 0.18f, 0.08f, 0.76f, 0.80f, 0.84f, cylZMesh, spec = 0.55f)
            }
            val wiperOffset = if (st.wipersActive) sin(st.wiperPhase) * 0.35f else 0f
            drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, -0.45f + wiperOffset, 2.15f, 1.92f, 0.04f, 0.48f, 0.04f, 0.05f, 0.05f, 0.05f)
            drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, 0.35f + wiperOffset, 2.15f, 1.92f, 0.04f, 0.48f, 0.04f, 0.05f, 0.05f, 0.05f)
        }

        // Tanques de diesel com cintas de fixação, bocal cromado e estribo integrado
        val tX = spec.tankX
        val tZ = spec.tankZ
        val tLen = spec.tankLen
        if (customization.hasChromeTank) {
            for (side in floatArrayOf(-1f, 1f)) {
                val curLen = if (side > 0f) tLen else tLen * 0.86f
                drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, side * tX, 0.72f, tZ, 0.60f, 0.60f, curLen, 0.86f, 0.89f, 0.93f, cylZMesh, spec = 0.95f, shininess = 86f)
                drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, side * tX, 0.72f, tZ + curLen * 0.5f, 0.60f, 0.60f, 0.26f, 0.88f, 0.91f, 0.95f, sphereMesh, spec = 0.96f, shininess = 88f)
                drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, side * tX, 0.72f, tZ - curLen * 0.5f, 0.60f, 0.60f, 0.26f, 0.88f, 0.91f, 0.95f, sphereMesh, spec = 0.96f, shininess = 88f)
                // Cintas metálicas pretas + bocal de abastecimento cromado
                for (strapOff in floatArrayOf(-curLen * 0.30f, 0f, curLen * 0.30f)) {
                    drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, side * tX, 0.72f, tZ + strapOff, 0.625f, 0.625f, 0.05f, 0.12f, 0.13f, 0.15f, cylZMesh, spec = 0.35f)
                }
                drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, side * (tX + 0.10f), 1.03f, tZ + curLen * 0.28f, 0.12f, 0.07f, 0.12f, 0.90f, 0.93f, 0.97f, cylYMesh, spec = 0.9f)
            }
        } else {
            drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, tX, 0.72f, tZ, 0.54f, 0.54f, tLen * 0.92f, 0.22f, 0.24f, 0.26f, cylZMesh, spec = 0.3f)
            drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, tX, 0.72f, tZ - tLen * 0.28f, 0.56f, 0.56f, 0.045f, 0.10f, 0.11f, 0.13f, cylZMesh)
            drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, tX, 0.72f, tZ + tLen * 0.28f, 0.56f, 0.56f, 0.045f, 0.10f, 0.11f, 0.13f, cylZMesh)
        }

        if (customization.hasDirectedExhaust) {
            for (side in floatArrayOf(-1f, 1f)) {
                drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, side * spec.exhaustX, 2.38f, spec.exhaustZ, 0.14f, 2.55f, 0.14f, 0.85f, 0.89f, 0.93f, cylYMesh, spec = 0.95f, shininess = 86f)
                // Protetor térmico perfurado escuro no trecho médio do escapamento
                drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, side * spec.exhaustX, 1.95f, spec.exhaustZ, 0.175f, 1.15f, 0.175f, 0.24f, 0.26f, 0.30f, cylYMesh, spec = 0.70f)
                // Ponteira chanfrada aberta voltada para trás
                drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, side * spec.exhaustX, 3.68f, spec.exhaustZ - 0.04f, 0.14f, 0.24f, 0.14f, 0.88f, 0.91f, 0.95f, cylYMesh, localPitchDeg = -22f, spec = 0.96f, shininess = 88f)
            }
        }
        if (customization.hasBullbar) {
            val bz = spec.bullbarZ
            drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, 0f, 1.04f, bz, 2.34f, 0.095f, 0.095f, 0.86f, 0.90f, 0.94f, mesh = cylXMesh, spec = 0.92f, shininess = 82f)
            drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, 0f, 0.74f, bz, 2.34f, 0.095f, 0.095f, 0.86f, 0.90f, 0.94f, mesh = cylXMesh, spec = 0.92f, shininess = 82f)
            drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, 0f, 0.56f, bz - 0.02f, 1.24f, 0.075f, 0.075f, 0.86f, 0.90f, 0.94f, mesh = cylXMesh, spec = 0.92f, shininess = 82f)
            drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, -0.68f, 0.88f, bz, 0.095f, 0.62f, 0.095f, 0.86f, 0.90f, 0.94f, mesh = cylYMesh, spec = 0.92f, shininess = 82f)
            drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, 0.68f, 0.88f, bz, 0.095f, 0.62f, 0.095f, 0.86f, 0.90f, 0.94f, mesh = cylYMesh, spec = 0.92f, shininess = 82f)
        }
        if (customization.hasAuxLights) {
            drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, 0f, spec.auxLightY - 0.05f, spec.auxLightZ, 1.88f * spec.bodyScale, 0.075f, 0.075f, 0.84f, 0.87f, 0.91f, mesh = cylXMesh, spec = 0.85f)
            for (lx in AUX_LIGHT_X_OFFSETS) {
                drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, lx * spec.bodyScale, spec.auxLightY + 0.02f, spec.auxLightZ + 0.04f, 0.20f, 0.20f, 0.14f, 1.0f, 0.94f, 0.64f, cylZMesh, emissive = if (st.headlights == HeadlightState.HIGH) 1.35f else 0.30f)
            }
        }
        if (customization.hasPxAntenna) {
            drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, -spec.antennaX, 3.16f, spec.antennaZ, 0.03f, 1.42f, 0.03f, 0.85f, 0.86f, 0.88f, cylYMesh, localRollDeg = 7f, spec = 0.8f)
            drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, spec.antennaX, 3.16f, spec.antennaZ, 0.03f, 1.42f, 0.03f, 0.85f, 0.86f, 0.88f, cylYMesh, localRollDeg = -7f, spec = 0.8f)
        }

        // Lameiro personalizado traseiro chanfrado com faixa refletiva alinhado ao chassi
        val flapZ = rearLightZ + 0.02f
        drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, 0f, 0.44f, flapZ, 2.25f, 0.48f, 0.06f, 0.07f, 0.07f, 0.08f, mesh = beveledBoxMesh)
        drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, 0f, 0.26f, flapZ - 0.03f, 2.12f, 0.08f, 0.02f, 0.95f, 0.62f, 0.08f, emissive = 0.35f)

        // Baú rígido High-Poly para caminhões 3/4, Toco e Truck + portas de doca animadas
        if (!truckCategory.canPullSemiTrailer) {
            hpTruck?.let { hp ->
                drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, 0f, 0f, spec.cargoBoxShiftZ, spec.bodyScale, spec.bodyScale, spec.cargoBoxScaleZ, 1f, 1f, 1f, mesh = hp.rigidCargoBox, spec = 0.38f, shininess = 32f, useColorOverride = false)
            }
            if (st.dockDoorsOpen) {
                drawOpenCargoDoorsAndPallets(tx, ty, tz, headingDeg, pitchDeg, rollDeg, rearZ = rearLightZ - 0.04f, centerY = 2.18f * spec.bodyScale, doorH = 2.20f * spec.bodyScale)
            }
        }

        // Mangueiras pneumáticas e cabo elétrico atrás da cabine (conectadas vs soltas)
        if (truckCategory.canPullSemiTrailer && trailerType != TrailerType.NENHUM) {
            val connected = st.trailerCoupled && st.hosesConnected
            drawAirAndElectricHoses(tx, ty, tz, headingDeg, pitchDeg, rollDeg, connected = connected, baseZ = if (spec.isLongNose) -0.45f else 0.15f)
        }

        // Rodas High-Poly (36 segs + discos de freio + pinça + Rodoar 3D) alinhadas aos eixos da categoria
        val wY = spec.wheelY
        val wScale = spec.wheelRadiusScale
        val frontWheelX = if (spec.isLongNose) 1.12f else 1.12f * spec.bodyScale
        drawTruckWheel(tx, ty, tz, headingDeg, pitchDeg, rollDeg, -frontWheelX, wY, spec.frontAxleZ, steerYawDeg, customization.hasRodoar, dual = false, wheelScale = wScale)
        drawTruckWheel(tx, ty, tz, headingDeg, pitchDeg, rollDeg, frontWheelX, wY, spec.frontAxleZ, steerYawDeg, customization.hasRodoar, dual = false, wheelScale = wScale)
        drawTruckWheel(tx, ty, tz, headingDeg, pitchDeg, rollDeg, -1.04f, wY, spec.rearAxle1Z, 0f, customization.hasRodoar, dual = true, wheelScale = wScale)
        drawTruckWheel(tx, ty, tz, headingDeg, pitchDeg, rollDeg, 1.04f, wY, spec.rearAxle1Z, 0f, customization.hasRodoar, dual = true, wheelScale = wScale)
        spec.rearAxle2Z?.let { rz2 ->
            val tagAxleY = if (st.axleLiftActive && !truckCategory.canPullSemiTrailer) wY + 0.20f else wY
            drawTruckWheel(tx, ty, tz, headingDeg, pitchDeg, rollDeg, -1.04f, tagAxleY, rz2, 0f, customization.hasRodoar, dual = true, wheelScale = wScale)
            drawTruckWheel(tx, ty, tz, headingDeg, pitchDeg, rollDeg, 1.04f, tagAxleY, rz2, 0f, customization.hasRodoar, dual = true, wheelScale = wScale)
        }

        // Semirreboque / Bitrem / Rodotrem detalhado acoplado na Quinta Roda
        if (trailerType != TrailerType.NENHUM && st.trailerCoupled) {
            val t1Len = if (trailerType.isArticulatedDouble) 8.6f else trailerType.lengthMeters.coerceAtMost(13.5f)
            val hitchBack = -(spec.fifthWheelZ ?: -2.1f)
            val hitchX = tx - sin(st.headingRad) * hitchBack
            val hitchZ = tz - cos(st.headingRad) * hitchBack
            val t1CenterX = hitchX - sin(st.trailer1HeadingRad) * (t1Len * 0.5f)
            val t1CenterZ = hitchZ - cos(st.trailer1HeadingRad) * (t1Len * 0.5f)
            val t1Deg = Math.toDegrees(st.trailer1HeadingRad.toDouble()).toFloat()

            drawDetailedTrailer(
                cx = t1CenterX, baseY = ty, cz = t1CenterZ, yawDeg = t1Deg, len = t1Len,
                type = trailerType, hasRodoar = customization.hasRodoar,
                axleLift = st.axleLiftActive,
                dockDoorsOpen = st.dockDoorsOpen && !trailerType.isArticulatedDouble,
                brakeGlow = brakeGlow, reverseGlow = reverseGlow,
                leftBlinkOn = leftBlinkOn, rightBlinkOn = rightBlinkOn,
            )

            if (trailerType.isArticulatedDouble) {
                val t2HitchX = t1CenterX - sin(st.trailer1HeadingRad) * (t1Len * 0.5f + 0.8f)
                val t2HitchZ = t1CenterZ - cos(st.trailer1HeadingRad) * (t1Len * 0.5f + 0.8f)
                val t2CenterX = t2HitchX - sin(st.trailer2HeadingRad) * (t1Len * 0.5f)
                val t2CenterZ = t2HitchZ - cos(st.trailer2HeadingRad) * (t1Len * 0.5f)
                val t2Deg = Math.toDegrees(st.trailer2HeadingRad.toDouble()).toFloat()
                drawDetailedTrailer(
                    cx = t2CenterX, baseY = ty, cz = t2CenterZ, yawDeg = t2Deg, len = t1Len,
                    type = trailerType, hasRodoar = customization.hasRodoar,
                    axleLift = st.axleLiftActive,
                    dockDoorsOpen = false,
                    brakeGlow = brakeGlow, reverseGlow = reverseGlow,
                    leftBlinkOn = leftBlinkOn, rightBlinkOn = rightBlinkOn,
                )
            }
        }
    }

    private fun drawDoorMirrorAssembly(
        tx: Float, ty: Float, tz: Float,
        headingDeg: Float, pitchDeg: Float, rollDeg: Float,
        spec: TruckRigSpec,
        isLeft: Boolean, texId: Int,
    ) {
        val sideSign = if (isLeft) 1f else -1f
        val armX = sideSign * spec.mirrorArmX
        val mirX = sideSign * spec.mirrorX
        val mirY = spec.mirrorY
        val mirZ = spec.mirrorZ
        val mirYaw = sideSign * 14f

        // Braços tubulares aerodinâmicos de fixação
        drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, armX, mirY + 0.18f, mirZ, 0.28f, 0.045f, 0.045f, 0.14f, 0.16f, 0.18f, mesh = cylXMesh, spec = 0.65f)
        drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, armX, mirY - 0.30f, mirZ, 0.28f, 0.045f, 0.045f, 0.14f, 0.16f, 0.18f, mesh = cylXMesh, spec = 0.65f)

        // Carcaça dupla chanfrada: espelho principal + espelho auxiliar grande-angular inferior + repetidor âmbar
        drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, mirX, mirY, mirZ, 0.24f, 0.45f, 0.10f, 0.10f, 0.11f, 0.13f, mesh = beveledBoxMesh, spec = 0.50f, localYawDeg = mirYaw)
        drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, mirX, mirY - 0.32f, mirZ, 0.22f, 0.17f, 0.09f, 0.10f, 0.11f, 0.13f, mesh = beveledBoxMesh, spec = 0.50f, localYawDeg = mirYaw)
        drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, mirX + sideSign * 0.09f, mirY, mirZ + 0.045f, 0.04f, 0.14f, 0.03f, 0.98f, 0.62f, 0.08f, emissive = 0.22f, localYawDeg = mirYaw)

        if (texId != 0) {
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
            GLES30.glUniform1i(shader.uMirrorTexLoc, 0)

            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, tx, ty, tz)
            Matrix.rotateM(modelMatrix, 0, headingDeg, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, pitchDeg, 1f, 0f, 0f)
            Matrix.rotateM(modelMatrix, 0, rollDeg, 0f, 0f, 1f)
            Matrix.translateM(modelMatrix, 0, mirX, mirY, mirZ - 0.048f)
            Matrix.rotateM(modelMatrix, 0, mirYaw, 0f, 1f, 0f)
            Matrix.scaleM(modelMatrix, 0, 0.19f, 0.39f, 1f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(shader.uModelLoc, 1, false, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(shader.uMvpLoc, 1, false, mvpMatrix, 0)
            GLES30.glUniform4f(shader.uColorOverrideLoc, 0f, 0f, 0f, 0f)
            GLES30.glUniform4f(shader.uMaterialPropsLoc, 0.5f, 32f, 0f, 5f)
            mirrorQuadMesh.draw()
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
        } else {
            drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, mirX, mirY, mirZ - 0.046f, 0.19f, 0.39f, 0.02f, 0.48f, 0.56f, 0.64f, spec = 0.95f, shininess = 80f, localYawDeg = mirYaw)
        }
    }

    private fun drawDetailedTrailer(
        cx: Float, baseY: Float, cz: Float,
        yawDeg: Float, len: Float,
        type: TrailerType, hasRodoar: Boolean,
        axleLift: Boolean = false,
        dockDoorsOpen: Boolean = false,
        brakeGlow: Float = 0.45f,
        reverseGlow: Float = 0.10f,
        leftBlinkOn: Boolean = false,
        rightBlinkOn: Boolean = false,
    ) {
        val rearZ = -len * 0.5f - 0.04f
        drawVehiclePart(cx, baseY, cz, yawDeg, -0.84f, 0.88f, rearZ, 0.36f, 0.18f, 0.06f, 0.95f, 0.12f, 0.10f, emissive = brakeGlow)
        drawVehiclePart(cx, baseY, cz, yawDeg, 0.84f, 0.88f, rearZ, 0.36f, 0.18f, 0.06f, 0.95f, 0.12f, 0.10f, emissive = brakeGlow)
        drawVehiclePart(cx, baseY, cz, yawDeg, 1.10f, 0.88f, rearZ, 0.16f, 0.18f, 0.06f, 0.98f, 0.62f, 0.08f, emissive = if (leftBlinkOn) 1.55f else 0.12f)
        drawVehiclePart(cx, baseY, cz, yawDeg, -1.10f, 0.88f, rearZ, 0.16f, 0.18f, 0.06f, 0.98f, 0.62f, 0.08f, emissive = if (rightBlinkOn) 1.55f else 0.12f)
        drawVehiclePart(cx, baseY, cz, yawDeg, 0.56f, 0.88f, rearZ, 0.14f, 0.16f, 0.06f, 0.96f, 0.98f, 1.0f, emissive = reverseGlow)
        drawVehiclePart(cx, baseY, cz, yawDeg, -0.56f, 0.88f, rearZ, 0.14f, 0.16f, 0.06f, 0.96f, 0.98f, 1.0f, emissive = reverseGlow)

        val vPack = vinishPack
        val trailerGlb = vPack?.playerTrailer(type)
        if (trailerGlb != null) {
            val zScale = len / trailerGlb.lengthZ.coerceAtLeast(1f)
            drawGlbModel(
                model = trailerGlb,
                wx = cx, wy = baseY, wz = cz,
                yawDeg = yawDeg,
                sx = 1f, sy = 1f, sz = zScale,
                spinDeg = wheelSpinDeg,
            )
            when (type) {
                TrailerType.PRANCHA -> {
                    vPack.get("cargo_excavator")?.let { exc ->
                        drawGlbModel(
                            model = exc,
                            wx = cx, wy = baseY, wz = cz,
                            yawDeg = yawDeg,
                            lx = 0f, ly = 0.92f, lz = -0.35f * zScale,
                            sx = 0.72f, sy = 0.72f, sz = 0.72f,
                        )
                    }
                }
                TrailerType.CEGONHA -> {
                    val carKeys = arrayOf("ai_sedan", "ai_suv", "ai_sports")
                    for (k in 0..2) {
                        vPack.get(carKeys[k])?.let { car ->
                            val c = CEGONHA_CAR_COLORS[k]
                            val czOff = (k - 1) * 3.8f * zScale
                            drawGlbModel(
                                model = car,
                                wx = cx, wy = baseY, wz = cz,
                                yawDeg = yawDeg,
                                lx = 0f, ly = 2.52f, lz = czOff,
                                sx = 0.86f, sy = 0.86f, sz = 0.86f,
                                paintR = c[0], paintG = c[1], paintB = c[2],
                                paintMix = 0.92f,
                            )
                        }
                    }
                }
                TrailerType.BAU -> {
                    if (dockDoorsOpen) {
                        drawOpenCargoDoorsAndPallets(cx, baseY, cz, yawDeg, 0f, 0f, rearZ = -len * 0.5f - 0.04f, centerY = 2.28f, doorH = 2.40f)
                    }
                }
                else -> Unit
            }
            return
        }

        when (type) {
            TrailerType.TANQUE -> {
                drawVehiclePart(cx, baseY, cz, yawDeg, 0f, 0f, 0f, 1f, 1f, len, 1f, 1f, 1f, mesh = vehicleMeshes.trailerTanqueBody, spec = 0.92f, shininess = 86f, useColorOverride = false)
                drawVehiclePart(cx, baseY, cz, yawDeg, 0f, 0f, 0f, 1f, 1f, len, 1f, 1f, 1f, mesh = vehicleMeshes.trailerTanqueTrim, spec = 0.45f, shininess = 32f, useColorOverride = false)
            }
            TrailerType.PRANCHA -> {
                drawVehiclePart(cx, baseY, cz, yawDeg, 0f, 0f, 0f, 1f, 1f, len, 1f, 1f, 1f, mesh = vehicleMeshes.trailerPranchaDeck, spec = 0.22f, useColorOverride = false)
                drawVehiclePart(cx, baseY, cz, yawDeg, 0f, 0f, 0f, 1f, 1f, 1f, 1f, 1f, 1f, mesh = vehicleMeshes.excavatorYellow, spec = 0.52f, shininess = 46f, useColorOverride = false)
                drawVehiclePart(cx, baseY, cz, yawDeg, 0f, 0f, 0f, 1f, 1f, 1f, 1f, 1f, 1f, mesh = vehicleMeshes.excavatorDark, spec = 0.65f, shininess = 56f, useColorOverride = false)
            }
            TrailerType.CEGONHA -> {
                drawVehiclePart(cx, baseY, cz, yawDeg, 0f, 0f, 0f, 1f, 1f, len, 1f, 1f, 1f, mesh = vehicleMeshes.trailerCegonhaRack, spec = 0.35f, useColorOverride = false)
                for (k in 0..2) {
                    val czOff = (k - 1) * (len * 0.28f)
                    val c = CEGONHA_CAR_COLORS[k]
                    drawVehiclePart(cx, baseY, cz, yawDeg, 0f, 2.68f, czOff, 0.90f, 0.88f, 0.85f, c[0], c[1], c[2], mesh = vehicleMeshes.aiCarBody, spec = 0.62f, shininess = 52f, useColorOverride = true)
                    drawVehiclePart(cx, baseY, cz, yawDeg, 0f, 2.68f, czOff, 0.90f, 0.88f, 0.85f, 1f, 1f, 1f, mesh = vehicleMeshes.aiCarGlass, spec = 0.90f, shininess = 72f, useColorOverride = false)
                }
            }
            TrailerType.GRANELEIRO, TrailerType.BITREM, TrailerType.RODOTREM -> {
                drawVehiclePart(cx, baseY, cz, yawDeg, 0f, 0f, 0f, 1f, 1f, len, 1f, 1f, 1f, mesh = vehicleMeshes.trailerGraneleiroBody, spec = 0.32f, useColorOverride = false)
                drawVehiclePart(cx, baseY, cz, yawDeg, 0f, 0f, 0f, 1f, 1f, len, 1f, 1f, 1f, mesh = vehicleMeshes.trailerGraneleiroTarp, spec = 0.18f, useColorOverride = false)
            }
            else -> {
                drawVehiclePart(cx, baseY, cz, yawDeg, 0f, 0f, 0f, 1f, 1f, len, 1f, 1f, 1f, mesh = vehicleMeshes.trailerBauBody, spec = 0.38f, shininess = 32f, useColorOverride = false)
                drawVehiclePart(cx, baseY, cz, yawDeg, 0f, 0f, 0f, 1f, 1f, len, 1f, 1f, 1f, mesh = vehicleMeshes.trailerBauTrim, spec = 0.45f, useColorOverride = false)
                if (dockDoorsOpen) {
                    drawOpenCargoDoorsAndPallets(cx, baseY, cz, yawDeg, 0f, 0f, rearZ = -len * 0.5f - 0.04f, centerY = 2.28f, doorH = 2.40f)
                }
            }
        }

        for (aIdx in 0..2) {
            val az = when (aIdx) {
                0 -> -len * 0.22f
                1 -> -len * 0.34f
                else -> -len * 0.44f
            }
            val wheelY = if (aIdx == 0 && axleLift) 0.68f else 0.48f
            drawVehicleWheel(cx, baseY, cz, yawDeg, -1.04f, wheelY, az, hasRodoar)
            drawVehicleWheel(cx, baseY, cz, yawDeg, 1.04f, wheelY, az, hasRodoar)
        }
    }

    private fun drawAirAndElectricHoses(
        tx: Float, ty: Float, tz: Float,
        headingDeg: Float, pitchDeg: Float, rollDeg: Float,
        connected: Boolean,
        baseZ: Float = 0.15f,
    ) {
        if (connected) {
            // Mangueiras espirais vermelha (emergência), amarela (serviço) e cabo elétrico azul/preto
            drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, -0.34f, 1.88f, baseZ - 0.40f, 0.06f, 0.06f, 1.52f, 0.88f, 0.16f, 0.14f, cylZMesh, localPitchDeg = 14f)
            drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, 0.0f, 1.84f, baseZ - 0.40f, 0.055f, 0.055f, 1.50f, 0.10f, 0.11f, 0.13f, cylZMesh, localPitchDeg = 16f)
            drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, 0.34f, 1.88f, baseZ - 0.40f, 0.06f, 0.06f, 1.52f, 0.96f, 0.72f, 0.10f, cylZMesh, localPitchDeg = 14f)
        } else {
            // Mangueiras soltas penduradas na torre atrás da cabine
            drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, -0.34f, 1.46f, baseZ + 0.08f, 0.06f, 0.78f, 0.06f, 0.88f, 0.16f, 0.14f, cylYMesh)
            drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, 0.34f, 1.46f, baseZ + 0.08f, 0.06f, 0.78f, 0.06f, 0.96f, 0.72f, 0.10f, cylYMesh)
        }
    }

    private fun drawOpenCargoDoorsAndPallets(
        tx: Float, ty: Float, tz: Float,
        headingDeg: Float, pitchDeg: Float, rollDeg: Float,
        rearZ: Float, centerY: Float, doorH: Float,
    ) {
        // Interior escuro da doca + paletes de madeira e caixas de carga visíveis
        drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, 0f, centerY, rearZ + 0.06f, 2.24f, doorH - 0.14f, 0.08f, 0.08f, 0.09f, 0.11f)
        drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, -0.52f, centerY - doorH * 0.42f, rearZ - 0.10f, 0.88f, 0.16f, 0.56f, 0.68f, 0.48f, 0.24f)
        drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, 0.52f, centerY - doorH * 0.42f, rearZ - 0.10f, 0.88f, 0.16f, 0.56f, 0.68f, 0.48f, 0.24f)
        drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, -0.52f, centerY - doorH * 0.12f, rearZ - 0.08f, 0.76f, 0.92f, 0.52f, 0.76f, 0.58f, 0.34f)
        drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, 0.52f, centerY - doorH * 0.16f, rearZ - 0.08f, 0.72f, 0.76f, 0.50f, 0.16f, 0.44f, 0.74f)
        // Folhas das portas abertas para os lados (~108°)
        drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, -1.36f, centerY, rearZ - 0.52f, 0.08f, doorH, 1.12f, 0.88f, 0.90f, 0.93f, localYawDeg = 18f, spec = 0.35f)
        drawTruckPart(tx, ty, tz, headingDeg, pitchDeg, rollDeg, 1.36f, centerY, rearZ - 0.52f, 0.08f, doorH, 1.12f, 0.88f, 0.90f, 0.93f, localYawDeg = -18f, spec = 0.35f)
    }

    private fun stepHighPolyParticles(dt: Float) {
        for (i in 0 until maxParticles) {
            if (pLife[i] > 0f) {
                pLife[i] -= dt
                pX[i] += pVx[i] * dt
                pY[i] += pVy[i] * dt
                pZ[i] += pVz[i] * dt
                pVy[i] += if (pKind[i] == 0) 0.55f * dt else -1.8f * dt
            }
        }
        val st = physics.state
        pEmitAccum += dt
        if (pEmitAccum < 0.085f) return
        pEmitAccum = 0f

        val tx = st.worldX * 12f
        val ty = st.worldY
        val tz = st.worldZ * 12f
        val fwdX = sin(st.headingRad)
        val fwdZ = cos(st.headingRad)
        val rightX = -cos(st.headingRad)
        val rightZ = sin(st.headingRad)

        fun spawnParticle(x: Float, y: Float, z: Float, vx: Float, vy: Float, vz: Float, life: Float, size: Float, kind: Int) {
            val idx = pCursor
            pCursor = (pCursor + 1) % maxParticles
            pX[idx] = x; pY[idx] = y; pZ[idx] = z
            pVx[idx] = vx; pVy[idx] = vy; pVz[idx] = vz
            pLife[idx] = life; pMaxLife[idx] = life
            pSize[idx] = size; pKind[idx] = kind
        }

        // Fumaça diesel do escapamento quando motor ligado
        if (st.engineRunning && (st.throttleLevel > 0.12f || st.rpm > 900f)) {
            val smokeLife = 0.65f + st.throttleLevel * 0.45f
            val smokeSz = 0.22f + st.throttleLevel * 0.22f
            if (customization.hasDirectedExhaust) {
                val spec = HighPolyTruckBuilder.rigSpec(truckCategory)
                for (side in floatArrayOf(-spec.exhaustX, spec.exhaustX)) {
                    val ex = tx + rightX * side + fwdX * spec.exhaustZ
                    val ez = tz + rightZ * side + fwdZ * spec.exhaustZ
                    spawnParticle(ex, ty + 3.74f, ez, -fwdX * 0.6f, 1.6f + st.throttleLevel * 1.4f, -fwdZ * 0.6f, smokeLife, smokeSz, 0)
                }
            } else {
                val ex = tx - rightX * 0.95f - fwdX * 1.1f
                val ez = tz - rightZ * 0.95f - fwdZ * 1.1f
                spawnParticle(ex, ty + 0.56f, ez, -fwdX * 0.9f, 0.85f + st.throttleLevel, -fwdZ * 0.9f, smokeLife * 0.85f, smokeSz, 0)
            }
        }

        // Poeira na estrada de terra ou spray de água na pista molhada
        val absSpd = abs(st.speedKmh)
        if (absSpd > 16f && !st.isWalkingMode) {
            val isDirt = st.currentSurface == RoadSurfaceType.DIRT_ROAD
            val isWetSpray = !isDirt && st.wetRoadFactor > 0.25f
            if (isDirt || isWetSpray) {
                val rearZOff = if (truckCategory.canPullSemiTrailer) -2.2f else -2.8f
                for (side in floatArrayOf(-1.05f, 1.05f)) {
                    val wx = tx + rightX * side + fwdX * rearZOff
                    val wz = tz + rightZ * side + fwdZ * rearZOff
                    spawnParticle(
                        wx, ty + 0.36f, wz,
                        -fwdX * (absSpd * 0.04f) + side * 0.45f,
                        1.1f + (absSpd / 85f),
                        -fwdZ * (absSpd * 0.04f),
                        0.55f,
                        if (isDirt) 0.36f else 0.28f,
                        if (isDirt) 1 else 2,
                    )
                }
            }
        }
    }

    private fun drawHighPolyParticles() {
        val st = physics.state
        val darkSmoke = (1f - st.throttleLevel * 0.55f) * (st.engineHealth / 100f).coerceIn(0.45f, 1f)
        for (i in 0 until maxParticles) {
            val life = pLife[i]
            if (life <= 0f) continue
            val frac = (1f - life / pMaxLife[i].coerceAtLeast(0.05f)).coerceIn(0f, 1f)
            val s = pSize[i] * (0.85f + frac * 1.65f)
            when (pKind[i]) {
                0 -> {
                    val shade = (0.34f * darkSmoke + frac * 0.22f).coerceIn(0.12f, 0.60f)
                    drawMesh(sphereMesh, pX[i], pY[i], pZ[i], s * 1.15f, s * 0.95f, s * 1.15f, frac * 65f, shade, shade, shade + 0.02f, spec = 0.05f)
                }
                1 -> {
                    drawMesh(sphereMesh, pX[i], pY[i], pZ[i], s * 1.25f, s * 0.80f, s * 1.25f, frac * 50f, 0.62f, 0.42f, 0.26f, spec = 0.03f)
                }
                else -> {
                    drawMesh(sphereMesh, pX[i], pY[i], pZ[i], s * 1.10f, s * 0.85f, s * 1.10f, frac * 45f, 0.76f, 0.84f, 0.92f, spec = 0.28f)
                }
            }
        }
    }

    private fun drawTruckWheel(
        tx: Float, ty: Float, tz: Float,
        headingDeg: Float, pitchDeg: Float, rollDeg: Float,
        lx: Float, ly: Float, lz: Float,
        steerYawDeg: Float, hasRodoar: Boolean,
        dual: Boolean = false,
        wheelScale: Float = 0.96f,
    ) {
        val tireMesh = if (dual) vehicleMeshes.tireDual else vehicleMeshes.tireSingle
        val rimMesh = if (dual) vehicleMeshes.rimDual else vehicleMeshes.rimSingle
        val hpTruck = highPolyTruck

        // Disco de freio ventilado + pinça fixa (esterça, mas não gira com a roda)
        if (hpTruck != null) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, tx, ty, tz)
            Matrix.rotateM(modelMatrix, 0, headingDeg, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, pitchDeg, 1f, 0f, 0f)
            Matrix.rotateM(modelMatrix, 0, rollDeg, 0f, 0f, 1f)
            Matrix.translateM(modelMatrix, 0, lx * 0.88f, ly, lz)
            if (abs(steerYawDeg) > 0.01f) Matrix.rotateM(modelMatrix, 0, steerYawDeg, 0f, 1f, 0f)
            Matrix.scaleM(modelMatrix, 0, wheelScale, wheelScale, wheelScale)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(shader.uModelLoc, 1, false, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(shader.uMvpLoc, 1, false, mvpMatrix, 0)
            GLES30.glUniform4f(shader.uColorOverrideLoc, 0f, 0f, 0f, 0f)
            GLES30.glUniform4f(shader.uMaterialPropsLoc, 0.55f, 42f, 0f, 0f)
            hpTruck.brakeAssembly.draw()
        }

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, tx, ty, tz)
        Matrix.rotateM(modelMatrix, 0, headingDeg, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, pitchDeg, 1f, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, rollDeg, 0f, 0f, 1f)
        Matrix.translateM(modelMatrix, 0, lx, ly, lz)
        if (abs(steerYawDeg) > 0.01f) Matrix.rotateM(modelMatrix, 0, steerYawDeg, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, wheelSpinDeg, 1f, 0f, 0f)
        Matrix.scaleM(modelMatrix, 0, wheelScale, wheelScale, wheelScale)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(shader.uModelLoc, 1, false, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(shader.uMvpLoc, 1, false, mvpMatrix, 0)
        GLES30.glUniform4f(shader.uColorOverrideLoc, 0f, 0f, 0f, 0f)
        GLES30.glUniform4f(shader.uMaterialPropsLoc, 0.14f, 14f, 0f, 0f)
        tireMesh.draw()

        GLES30.glUniform4f(shader.uColorOverrideLoc, 0f, 0f, 0f, 0f)
        GLES30.glUniform4f(shader.uMaterialPropsLoc, 0.82f, 64f, 0f, 0f)
        rimMesh.draw()

        if (hasRodoar) {
            if (hpTruck != null) {
                GLES30.glUniform4f(shader.uMaterialPropsLoc, 0.45f, 32f, 0f, 0f)
                (if (dual) hpTruck.rodoarDual else hpTruck.rodoarSingle).draw()
            } else {
                GLES30.glUniform4f(shader.uColorOverrideLoc, 0.88f, 0.22f, 0.18f, 0.72f)
                rimMesh.draw()
            }
        }
    }

    private fun drawVehicleWheel(
        cx: Float, baseY: Float, cz: Float,
        yawDeg: Float, lx: Float, ly: Float, lz: Float,
        hasRodoar: Boolean,
    ) {
        drawVehiclePart(cx, baseY, cz, yawDeg, lx, ly, lz, 0.94f, 0.94f, 0.94f, 1f, 1f, 1f, mesh = vehicleMeshes.tireDual, spec = 0.12f, useColorOverride = false)
        drawVehiclePart(cx, baseY, cz, yawDeg, lx, ly, lz, 0.94f, 0.94f, 0.94f, 1f, 1f, 1f, mesh = vehicleMeshes.rimDual, spec = 0.78f, useColorOverride = false)
        if (hasRodoar) {
            highPolyTruck?.let { hp ->
                drawVehiclePart(cx, baseY, cz, yawDeg, lx, ly, lz, 0.94f, 0.94f, 0.94f, 1f, 1f, 1f, mesh = hp.rodoarDual, spec = 0.45f, useColorOverride = false)
            }
        }
    }

    private fun drawTruckPart(
        tx: Float, ty: Float, tz: Float,
        headingDeg: Float, pitchDeg: Float, rollDeg: Float,
        lx: Float, ly: Float, lz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float,
        mesh: MeshBuffer = boxMesh,
        spec: Float = 0.25f,
        shininess: Float = 24f,
        emissive: Float = 0f,
        localPitchDeg: Float = 0f,
        localRollDeg: Float = 0f,
        localYawDeg: Float = 0f,
        useColorOverride: Boolean = true,
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, tx, ty, tz)
        Matrix.rotateM(modelMatrix, 0, headingDeg, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, pitchDeg, 1f, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, rollDeg, 0f, 0f, 1f)
        Matrix.translateM(modelMatrix, 0, lx, ly, lz)
        if (abs(localYawDeg) > 0.01f) Matrix.rotateM(modelMatrix, 0, localYawDeg, 0f, 1f, 0f)
        if (abs(localPitchDeg) > 0.01f) Matrix.rotateM(modelMatrix, 0, localPitchDeg, 1f, 0f, 0f)
        if (abs(localRollDeg) > 0.01f) Matrix.rotateM(modelMatrix, 0, localRollDeg, 0f, 0f, 1f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(shader.uModelLoc, 1, false, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(shader.uMvpLoc, 1, false, mvpMatrix, 0)
        GLES30.glUniform4f(shader.uColorOverrideLoc, r, g, b, if (useColorOverride) 1f else 0f)
        GLES30.glUniform4f(shader.uMaterialPropsLoc, spec, shininess, emissive, 0f)
        mesh.draw()
    }

    private fun drawVehiclePart(
        cx: Float, cy: Float, cz: Float,
        yawDeg: Float,
        lx: Float, ly: Float, lz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float,
        mesh: MeshBuffer = boxMesh,
        spec: Float = 0.25f,
        shininess: Float = 28f,
        emissive: Float = 0f,
        useColorOverride: Boolean = true,
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, cx, cy, cz)
        Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.translateM(modelMatrix, 0, lx, ly, lz)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(shader.uModelLoc, 1, false, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(shader.uMvpLoc, 1, false, mvpMatrix, 0)
        GLES30.glUniform4f(shader.uColorOverrideLoc, r, g, b, if (useColorOverride) 1f else 0f)
        GLES30.glUniform4f(shader.uMaterialPropsLoc, spec, shininess, emissive, 0f)
        mesh.draw()
    }

    private fun drawArticulatedCrewMember(
        wx: Float,
        wy: Float,
        wz: Float,
        baseYawDeg: Float,
        lx: Float,
        lz: Float,
        localYawDeg: Float,
        role: CrewRole,
        clip: HumanoidClip,
        phaseOffset: Float = 0f,
    ) {
        val rig = humanoidRig ?: return
        val pose = HumanoidAnimator.evaluate(clip, worldClockSec, phaseOffset)

        fun drawRigPiece(
            mesh: MeshBuffer,
            ox: Float, oy: Float, oz: Float,
            rotXDeg: Float, rotYDeg: Float, rotZDeg: Float,
            sx: Float, sy: Float, sz: Float,
            r: Float, g: Float, b: Float,
            useColor: Boolean = true,
        ) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, wx, wy, wz)
            Matrix.rotateM(modelMatrix, 0, baseYawDeg, 0f, 1f, 0f)
            Matrix.translateM(modelMatrix, 0, lx, 0.68f + pose.torsoBobY, lz)
            Matrix.rotateM(modelMatrix, 0, localYawDeg, 0f, 1f, 0f)
            Matrix.translateM(modelMatrix, 0, ox, oy, oz)
            if (abs(rotYDeg) > 0.01f) Matrix.rotateM(modelMatrix, 0, rotYDeg, 0f, 1f, 0f)
            if (abs(rotXDeg) > 0.01f) Matrix.rotateM(modelMatrix, 0, rotXDeg, 1f, 0f, 0f)
            if (abs(rotZDeg) > 0.01f) Matrix.rotateM(modelMatrix, 0, rotZDeg, 0f, 0f, 1f)
            Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(shader.uModelLoc, 1, false, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(shader.uMvpLoc, 1, false, mvpMatrix, 0)
            GLES30.glUniform4f(shader.uColorOverrideLoc, r, g, b, if (useColor) 1f else 0f)
            GLES30.glUniform4f(shader.uMaterialPropsLoc, 0.16f, 18f, 0f, 0f)
            mesh.draw()
        }

        // Tronco / colete refletivo + cabeça + boné
        drawRigPiece(rig.torsoMesh, 0f, 0f, 0f, pose.torsoLeanDeg, 0f, 0f, 1f, 1f, 1f, role.vestR, role.vestG, role.vestB)
        drawRigPiece(rig.headMesh, 0f, 0.54f, 0f, 0f, pose.headYawDeg, 0f, 1f, 1f, 1f, 1f, 1f, 1f, useColor = false)
        drawRigPiece(beveledBoxMesh, 0f, 0.78f, 0.03f, 0f, pose.headYawDeg, 0f, 0.25f, 0.09f, 0.30f, role.capR, role.capG, role.capB)
        // Braços esquerdo e direito
        drawRigPiece(rig.limbMesh, -0.27f, 0.50f, 0f, pose.leftArmPitchDeg, 0f, 6f, 0.85f, 0.78f, 0.85f, role.vestR * 0.92f, role.vestG * 0.92f, role.vestB * 0.92f)
        drawRigPiece(rig.limbMesh, 0.27f, 0.50f, 0f, pose.rightArmPitchDeg, 0f, pose.rightArmRollDeg, 0.85f, 0.78f, 0.85f, role.vestR * 0.92f, role.vestG * 0.92f, role.vestB * 0.92f)
        // Pernas esquerda e direita
        drawRigPiece(rig.limbMesh, -0.11f, 0.02f, 0f, pose.leftLegPitchDeg, 0f, 0f, 1.05f, 1.0f, 1.05f, role.pantsR, role.pantsG, role.pantsB)
        drawRigPiece(rig.limbMesh, 0.11f, 0.02f, 0f, pose.rightLegPitchDeg, 0f, 0f, 1.05f, 1.0f, 1.05f, role.pantsR, role.pantsG, role.pantsB)
    }

    private fun drawGlbModel(
        model: GlbGpuModel,
        wx: Float,
        wy: Float,
        wz: Float,
        yawDeg: Float,
        pitchDeg: Float = 0f,
        rollDeg: Float = 0f,
        lx: Float = 0f,
        ly: Float = 0f,
        lz: Float = 0f,
        localYawDeg: Float = 0f,
        sx: Float = 1f,
        sy: Float = 1f,
        sz: Float = 1f,
        paintR: Float = 1f,
        paintG: Float = 1f,
        paintB: Float = 1f,
        paintMix: Float = 0f,
        spinDeg: Float = 0f,
        steerDeg: Float = 0f,
        skipWheels: Boolean = false,
        skipSteeringWheel: Boolean = false,
        surfaceMode: Float = 0f,
    ) {
        Matrix.setIdentityM(glbBaseMatrix, 0)
        Matrix.translateM(glbBaseMatrix, 0, wx, wy, wz)
        if (abs(yawDeg) > 0.001f) Matrix.rotateM(glbBaseMatrix, 0, yawDeg, 0f, 1f, 0f)
        if (abs(pitchDeg) > 0.001f) Matrix.rotateM(glbBaseMatrix, 0, pitchDeg, 1f, 0f, 0f)
        if (abs(rollDeg) > 0.001f) Matrix.rotateM(glbBaseMatrix, 0, rollDeg, 0f, 0f, 1f)
        if (abs(lx) > 0.001f || abs(ly) > 0.001f || abs(lz) > 0.001f) {
            Matrix.translateM(glbBaseMatrix, 0, lx, ly, lz)
        }
        if (abs(localYawDeg) > 0.001f) Matrix.rotateM(glbBaseMatrix, 0, localYawDeg, 0f, 1f, 0f)
        if (abs(sx - 1f) > 0.001f || abs(sy - 1f) > 0.001f || abs(sz - 1f) > 0.001f) {
            Matrix.scaleM(glbBaseMatrix, 0, sx, sy, sz)
        }

        for (i in model.nodes.indices) {
            val node = model.nodes[i]
            if (skipWheels && node.isWheel) continue
            if (skipSteeringWheel && node.isSteeringWheel) continue

            Matrix.translateM(glbNodeMatrix, 0, glbBaseMatrix, 0, node.tx, node.ty, node.tz)
            if (node.isWheel) {
                if (node.isFrontWheel && abs(steerDeg) > 0.01f) {
                    Matrix.rotateM(glbNodeMatrix, 0, steerDeg, 0f, 1f, 0f)
                }
                if (abs(spinDeg) > 0.01f) {
                    Matrix.rotateM(glbNodeMatrix, 0, spinDeg, 1f, 0f, 0f)
                }
            } else if (node.isSteeringWheel && abs(steerDeg) > 0.01f) {
                Matrix.rotateM(glbNodeMatrix, 0, -steerDeg * 2.5f, 0f, 0f, 1f)
            }

            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, glbNodeMatrix, 0)
            GLES30.glUniformMatrix4fv(shader.uModelLoc, 1, false, glbNodeMatrix, 0)
            GLES30.glUniformMatrix4fv(shader.uMvpLoc, 1, false, mvpMatrix, 0)

            for (pIdx in node.primitives.indices) {
                val prim = node.primitives[pIdx]
                when (prim.matKind) {
                    GlbMatKind.PAINT -> {
                        if (paintMix > 0.001f) {
                            GLES30.glUniform4f(shader.uColorOverrideLoc, paintR, paintG, paintB, paintMix)
                        } else {
                            GLES30.glUniform4f(shader.uColorOverrideLoc, 0f, 0f, 0f, 0f)
                        }
                        GLES30.glUniform4f(shader.uMaterialPropsLoc, 0.65f, 54f, 0f, surfaceMode)
                    }
                    GlbMatKind.GLASS -> {
                        GLES30.glUniform4f(shader.uColorOverrideLoc, 0f, 0f, 0f, 0f)
                        GLES30.glUniform4f(shader.uMaterialPropsLoc, 0.94f, 80f, 0f, surfaceMode)
                    }
                    GlbMatKind.BODY -> {
                        GLES30.glUniform4f(shader.uColorOverrideLoc, 0f, 0f, 0f, 0f)
                        GLES30.glUniform4f(shader.uMaterialPropsLoc, 0.28f, 26f, 0f, surfaceMode)
                    }
                }
                prim.buffer.draw()
            }
        }
    }

    private fun drawMesh(
        mesh: MeshBuffer,
        wx: Float, wy: Float, wz: Float,
        sx: Float, sy: Float, sz: Float,
        yawDeg: Float,
        r: Float, g: Float, b: Float,
        spec: Float = 0.18f,
        shininess: Float = 16f,
        emissive: Float = 0f,
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, wx, wy, wz)
        if (abs(yawDeg) > 0.01f) Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(shader.uModelLoc, 1, false, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(shader.uMvpLoc, 1, false, mvpMatrix, 0)
        GLES30.glUniform4f(shader.uColorOverrideLoc, r, g, b, 1f)
        GLES30.glUniform4f(shader.uMaterialPropsLoc, spec, shininess, emissive, 0f)
        mesh.draw()
    }

    private fun drawRainStreaks(
        camX: Float, camY: Float, camZ: Float,
        fwdX: Float, fwdZ: Float,
        rainIntensity: Float, windSpeedKmh: Float, windAngleRad: Float,
    ) {
        val count = (40f * rainIntensity).toInt().coerceIn(8, 42)
        val baseX = camX + fwdX * 14f
        val baseZ = camZ + fwdZ * 14f
        val windDriftX = sin(windAngleRad) * (windSpeedKmh * 0.04f)
        val windDriftZ = cos(windAngleRad) * (windSpeedKmh * 0.04f)
        val yawDeg = Math.toDegrees(windAngleRad.toDouble()).toFloat()
        for (i in 0 until count) {
            val phase = ((rainClock + i * 1.43f) % 16f)
            val rx = baseX + sin(i * 2.13f) * 15f - windDriftX * (phase / 16f)
            val rz = baseZ + cos(i * 3.41f) * 15f - windDriftZ * (phase / 16f)
            val ry = camY + 10f - phase
            drawMesh(boxMesh, rx, ry, rz, 0.03f, 1.45f, 0.03f, yawDeg, 0.76f, 0.86f, 0.96f, emissive = 0.28f)
        }
    }

    private fun applyTerrainPatchBundle(bundle: TerrainPatchBundle) {
        terrainMesh?.release()
        roadMesh?.release()
        sceneryMesh?.release()
        foliageMesh?.release()
        streetLampBulbMesh?.release()
        cityBuildingsMesh?.release()
        cityRoofsMesh?.release()

        terrainMesh = bundle.terrainRaw.upload()
        roadMesh = bundle.roadRaw.upload()
        sceneryMesh = bundle.sceneryRaw.upload()
        foliageMesh = bundle.foliageRaw.upload()
        streetLampBulbMesh = bundle.bulbsRaw.upload()
        cityBuildingsMesh = bundle.buildingsRaw.upload()
        cityRoofsMesh = bundle.roofsRaw.upload()

        cachedBatchLights = bundle.lights
        cachedStations = bundle.stations
        cachedYards = bundle.yards
        cachedGarages = bundle.garages
        lastTerrainCenterX = bundle.centerX
        lastTerrainCenterZ = bundle.centerZ
        lastEcoMode = bundle.ecoMode
    }

    private fun buildTerrainPatchBundle(centerWx: Float, centerWz: Float, ecoMode: Boolean): TerrainPatchBundle {
        val centerMetersX = centerWx * 12f
        val centerMetersZ = centerWz * 12f
        val effectiveEco = ecoMode || isSoftwareRenderer || adaptiveLowPerf
        val halfSpan = if (isSoftwareRenderer) 180f else if (effectiveEco) 220f else 280f
        val steps = if (isSoftwareRenderer) 44 else if (effectiveEco) 56 else 72

        // 1. Terreno High-Poly contínuo com normais suaves e micro-relevo no shader
        val terrainRaw = MeshPrimitives.createGroundPatchRaw(
            centerX = centerMetersX,
            centerZ = centerMetersZ,
            halfSpan = halfSpan,
            steps = steps,
            heightSampler = { mx, mz -> obbStreamer.sampleTerrainHeight(mx / 12f, mz / 12f) },
            colorSampler = { mx, mz ->
                val biome = BrazilMapCatalog.classifyBiome(mx / 12f, mz / 12f)
                biome.groundRgb
            },
        )

        val poleBuilder = MeshBuilder(1800)
        val foliageBuilder = MeshBuilder(3200)
        val bulbBuilder = MeshBuilder(600)
        val buildingBuilder = MeshBuilder(2400)
        val roofBuilder = MeshBuilder(1800)
        val collectedLights = ArrayList<WorldLightSource>(48)

        // 2. Rodovias adaptativas + malha urbana de ruas/calçadas + pátios e garagens
        val yards = BrazilMapCatalog.yardsAround(centerWx, centerWz, 32f)
        val garages = BrazilMapCatalog.garagesAround(centerWx, centerWz, 32f)
        val layouts = BrazilMapCatalog.layoutsAround(centerWx, centerWz, 34f)
        val roadRaw = buildRoadRibbonAndStreetlights(
            centerWx, centerWz, halfSpan, effectiveEco,
            layouts, yards, garages,
            poleBuilder, bulbBuilder, collectedLights,
        )

        // 3. Quarteirões urbanos High-Poly com edifícios multi-nível e GLBs detalhados
        val vCpu = vinishCpu
        HighPolySceneryBuilder.buildCityBuildingsAndRoofs(
            centerWx, centerWz, halfSpan, layouts, obbStreamer,
            buildingBuilder, roofBuilder, vCpu,
        ) { lx, ly, lz, rad, lr, lg, lb, pow ->
            collectedLights.add(WorldLightSource(lx, ly, lz, rad, lr, lg, lb, pow, nightOnly = true))
        }

        // 4. Vegetação orgânica High-Poly dos 6 biomas, rochas e placas rodoviárias brasileiras
        HighPolySceneryBuilder.buildBiomeSceneryAndSigns(
            centerMetersX, centerMetersZ, halfSpan,
            layouts, yards, garages, obbStreamer,
            poleBuilder, foliageBuilder, vCpu,
        )

        // 5. Luzes reais das estações rodoviárias próximas, pátios e garagens
        val stations = BrazilMapCatalog.stationsAround(centerWx, centerWz, 32f)
        for (s in stations) {
            val sx = s.worldX * 12f
            val sz = s.worldZ * 12f
            val sy = obbStreamer.sampleTerrainHeight(s.worldX, s.worldZ)
            val fwdX = sin(s.headingRad)
            val fwdZ = cos(s.headingRad)
            val rightX = cos(s.headingRad)
            val rightZ = -sin(s.headingRad)
            when (s.type) {
                RoadStationType.POSTO -> {
                    collectedLights.add(WorldLightSource(sx + rightX * 11.5f, sy + 4.4f, sz + rightZ * 11.5f, 34f, 1.0f, 0.96f, 0.88f, 3.6f, nightOnly = true))
                    collectedLights.add(WorldLightSource(sx + rightX * 16.2f, sy + 3.2f, sz + rightZ * 16.2f, 24f, 1.0f, 0.78f, 0.44f, 2.4f, nightOnly = true))
                }
                RoadStationType.PEDAGIO, RoadStationType.BALANCA -> {
                    collectedLights.add(WorldLightSource(sx, sy + 4.8f, sz, 32f, 0.92f, 0.96f, 1.0f, 3.2f, nightOnly = true))
                }
                RoadStationType.PRF -> {
                    collectedLights.add(WorldLightSource(sx, sy + 4.8f, sz, 30f, 0.94f, 0.96f, 1.0f, 2.8f, nightOnly = true))
                    collectedLights.add(WorldLightSource(sx + rightX * 8.8f, sy + 4.4f, sz + rightZ * 8.8f, 24f, 1.0f, 0.25f, 0.25f, 2.5f, nightOnly = false, beaconMode = 1))
                }
                RoadStationType.OFICINA -> {
                    collectedLights.add(WorldLightSource(sx - rightX * 5.2f, sy + 4.4f, sz - rightZ * 5.2f, 30f, 1.0f, 0.88f, 0.62f, 2.8f, nightOnly = true))
                }
                RoadStationType.PARE_E_SIGA -> {
                    collectedLights.add(WorldLightSource(sx - rightX * 4.8f + fwdX * 0.2f, sy + 1.5f, sz - rightZ * 4.8f + fwdZ * 0.2f, 18f, 1.0f, 0.64f, 0.12f, 2.0f, nightOnly = false, beaconMode = 2))
                }
                else -> Unit
            }
        }
        for (y in yards) {
            val yHeight = obbStreamer.sampleTerrainHeight(y.centerWorldX, y.centerWorldZ)
            collectedLights.add(WorldLightSource(y.dockSpotWorldX * 12f, yHeight + 7.5f, y.dockSpotWorldZ * 12f, 38f, 1.0f, 0.92f, 0.72f, 3.2f, nightOnly = true))
            collectedLights.add(WorldLightSource(y.gateWorldX * 12f, yHeight + 6.0f, y.gateWorldZ * 12f, 28f, 0.92f, 0.98f, 0.88f, 2.6f, nightOnly = true))
        }
        for (g in garages) {
            val gHeight = obbStreamer.sampleTerrainHeight(g.centerWorldX, g.centerWorldZ)
            collectedLights.add(WorldLightSource(g.spawnWorldX * 12f, gHeight + 7.0f, g.spawnWorldZ * 12f, 36f, 0.92f, 0.96f, 1.0f, 3.0f, nightOnly = true))
            collectedLights.add(WorldLightSource(g.gateWorldX * 12f, gHeight + 6.0f, g.gateWorldZ * 12f, 28f, 0.85f, 0.95f, 1.0f, 2.5f, nightOnly = true))
        }

        return TerrainPatchBundle(
            centerX = centerWx,
            centerZ = centerWz,
            ecoMode = ecoMode,
            terrainRaw = terrainRaw,
            roadRaw = roadRaw,
            sceneryRaw = poleBuilder.buildRaw(),
            foliageRaw = foliageBuilder.buildRaw(),
            bulbsRaw = bulbBuilder.buildRaw(),
            buildingsRaw = buildingBuilder.buildRaw(),
            roofsRaw = roofBuilder.buildRaw(),
            lights = collectedLights,
            stations = stations,
            yards = yards,
            garages = garages,
        )
    }

    private fun buildRoadRibbonAndStreetlights(
        centerWx: Float, centerWz: Float, halfSpanMeters: Float,
        effectiveEco: Boolean,
        layouts: List<com.example.world.CityUrbanLayout>,
        yards: List<com.example.world.CompanyYardSpec>,
        garages: List<com.example.world.GarageYardSpec>,
        poleBuilder: MeshBuilder, bulbBuilder: MeshBuilder,
        lightsOut: MutableList<WorldLightSource>,
    ): RawMeshData {
        val mb = MeshBuilder(3600)
        val centerMx = centerWx * 12f
        val centerMz = centerWz * 12f

        for (hc in BrazilMapCatalog.highwayCurves) {
            if (centerWx + 26f < hc.minX || centerWx - 26f > hc.maxX ||
                centerWz + 26f < hc.minZ || centerWz - 26f > hc.maxZ
            ) {
                continue
            }

            val hw = hc.segment
            val activeWorldLen = (hc.tEnd - hc.tStart) * hc.len
            val stepSpacing = 4.5f
            val segSteps = ((activeWorldLen * 12f) / stepSpacing).toInt().coerceIn(40, 1200)
            val roadHalfW = if (hw.surfaceType == RoadSurfaceType.DUAL_HIGHWAY) 5.6f else 4.6f
            val isDirt = hw.surfaceType == RoadSurfaceType.DIRT_ROAD
            val uFlag = if (isDirt) 2.0f else 1.0f
            val baseCol = when (hw.surfaceType) {
                RoadSurfaceType.DIRT_ROAD -> ROAD_COL_DIRT
                RoadSurfaceType.BRIDGE_DECK -> ROAD_COL_BRIDGE
                else -> ROAD_COL_ASPHALT
            }

            var prevValid = false
            var prevLx = 0f; var prevLy = 0f; var prevLz = 0f
            var prevRx = 0f; var prevRy = 0f; var prevRz = 0f
            var prevDistMeters = 0f
            var cumDistMeters = 0f
            var prevCx = 0f; var prevCz = 0f

            for (s in 0..segSteps) {
                val frac = s.toFloat() / segSteps
                val t = hc.tStart + (hc.tEnd - hc.tStart) * frac
                val (wx, wz, hRad) = hc.sampleAt(t)
                val mx = wx * 12f
                val mz = wz * 12f

                if (s > 0) cumDistMeters += hypot(mx - prevCx, mz - prevCz)
                prevCx = mx; prevCz = mz

                val nearCenter = abs(mx - centerMx) <= halfSpanMeters + 38f && abs(mz - centerMz) <= halfSpanMeters + 38f
                if (!nearCenter) {
                    prevValid = false
                    continue
                }

                // Direita do eixo da pista: (-cos(h), sin(h))
                val sideX = -cos(hRad)
                val sideZ = sin(hRad)

                val lx = mx - sideX * roadHalfW
                val lz = mz - sideZ * roadHalfW
                val rx = mx + sideX * roadHalfW
                val rz = mz + sideZ * roadHalfW

                val yCenter = obbStreamer.sampleTerrainHeight(wx, wz)
                val ly = yCenter + 0.24f
                val ry = yCenter + 0.24f

                if (prevValid) {
                    mb.pushVertex(prevLx, prevLy, prevLz, 0f, 1f, 0f, baseCol[0], baseCol[1], baseCol[2], -uFlag, prevDistMeters)
                    mb.pushVertex(lx, ly, lz, 0f, 1f, 0f, baseCol[0], baseCol[1], baseCol[2], -uFlag, cumDistMeters)
                    mb.pushVertex(rx, ry, rz, 0f, 1f, 0f, baseCol[0], baseCol[1], baseCol[2], uFlag, cumDistMeters)

                    mb.pushVertex(prevLx, prevLy, prevLz, 0f, 1f, 0f, baseCol[0], baseCol[1], baseCol[2], -uFlag, prevDistMeters)
                    mb.pushVertex(rx, ry, rz, 0f, 1f, 0f, baseCol[0], baseCol[1], baseCol[2], uFlag, cumDistMeters)
                    mb.pushVertex(prevRx, prevRy, prevRz, 0f, 1f, 0f, baseCol[0], baseCol[1], baseCol[2], uFlag, prevDistMeters)

                    val shW = 1.6f
                    val pLOutX = prevLx - sideX * shW; val pLOutZ = prevLz - sideZ * shW
                    val lOutX = lx - sideX * shW; val lOutZ = lz - sideZ * shW
                    val pROutX = prevRx + sideX * shW; val pROutZ = prevRz + sideZ * shW
                    val rOutX = rx + sideX * shW; val rOutZ = rz + sideZ * shW

                    mb.pushVertex(pLOutX, prevLy - 0.85f, pLOutZ, -sideX, 0.4f, -sideZ, 0.24f, 0.22f, 0.20f, 2f, 0f)
                    mb.pushVertex(lOutX, ly - 0.85f, lOutZ, -sideX, 0.4f, -sideZ, 0.24f, 0.22f, 0.20f, 2f, 0f)
                    mb.pushVertex(lx, ly, lz, -sideX, 0.4f, -sideZ, 0.24f, 0.22f, 0.20f, 2f, 0f)
                    mb.pushVertex(pLOutX, prevLy - 0.85f, pLOutZ, -sideX, 0.4f, -sideZ, 0.24f, 0.22f, 0.20f, 2f, 0f)
                    mb.pushVertex(lx, ly, lz, -sideX, 0.4f, -sideZ, 0.24f, 0.22f, 0.20f, 2f, 0f)
                    mb.pushVertex(prevLx, prevLy, prevLz, -sideX, 0.4f, -sideZ, 0.24f, 0.22f, 0.20f, 2f, 0f)

                    mb.pushVertex(prevRx, prevRy, prevRz, sideX, 0.4f, sideZ, 0.24f, 0.22f, 0.20f, 2f, 0f)
                    mb.pushVertex(rx, ry, rz, sideX, 0.4f, sideZ, 0.24f, 0.22f, 0.20f, 2f, 0f)
                    mb.pushVertex(rOutX, ry - 0.85f, rOutZ, sideX, 0.4f, sideZ, 0.24f, 0.22f, 0.20f, 2f, 0f)
                    mb.pushVertex(prevRx, prevRy, prevRz, sideX, 0.4f, sideZ, 0.24f, 0.22f, 0.20f, 2f, 0f)
                    mb.pushVertex(rOutX, ry - 0.85f, rOutZ, sideX, 0.4f, sideZ, 0.24f, 0.22f, 0.20f, 2f, 0f)
                    mb.pushVertex(pROutX, prevRy - 0.85f, pROutZ, sideX, 0.4f, sideZ, 0.24f, 0.22f, 0.20f, 2f, 0f)

                    if (hw.hasSerraCurves || hw.surfaceType == RoadSurfaceType.BRIDGE_DECK) {
                        // Guard-rail metálico perfilado em dupla nervura ligando os pilares cilíndricos
                        mb.addQuad(
                            prevLx, prevLy + 0.50f, prevLz,
                            lx, ly + 0.50f, lz,
                            lx, ly + 0.68f, lz,
                            prevLx, prevLy + 0.68f, prevLz,
                            0.72f, 0.76f, 0.80f,
                        )
                        mb.addQuad(
                            prevLx, prevLy + 0.68f, prevLz,
                            lx, ly + 0.68f, lz,
                            lx, ly + 0.86f, lz,
                            prevLx, prevLy + 0.86f, prevLz,
                            0.82f, 0.85f, 0.89f,
                        )
                        mb.addQuad(
                            rx, ry + 0.50f, rz,
                            prevRx, prevRy + 0.50f, prevRz,
                            prevRx, prevRy + 0.68f, prevRz,
                            rx, ry + 0.68f, rz,
                            0.72f, 0.76f, 0.80f,
                        )
                        mb.addQuad(
                            rx, ry + 0.68f, rz,
                            prevRx, prevRy + 0.68f, prevRz,
                            prevRx, prevRy + 0.86f, prevRz,
                            rx, ry + 0.86f, rz,
                            0.82f, 0.85f, 0.89f,
                        )
                        if (s % 4 == 0) {
                            poleBuilder.addSmoothCylinderSegment(lx, ly, lz, 0.11f, lx, ly + 0.92f, lz, 0.10f, 8, 0.54f, 0.57f, 0.62f, capEnd = true)
                            poleBuilder.addSmoothCylinderSegment(rx, ry, rz, 0.11f, rx, ry + 0.92f, rz, 0.10f, 8, 0.54f, 0.57f, 0.62f, capEnd = true)
                        }
                    }

                    val hasLighting = hw.surfaceType == RoadSurfaceType.BRIDGE_DECK ||
                        (hw.surfaceType == RoadSurfaceType.DUAL_HIGHWAY && s % 7 == 0)

                    if (hasLighting) {
                        val isBridge = hw.surfaceType == RoadSurfaceType.BRIDGE_DECK && s % 2 == 0
                        if (!isBridge && hw.surfaceType == RoadSurfaceType.BRIDGE_DECK) {
                            // Alterna postes na ponte a cada ~8.4m
                        } else {
                            val sideDir = if (hw.surfaceType == RoadSurfaceType.BRIDGE_DECK || s % 14 == 0) 1f else -1f
                            val poleOffset = roadHalfW + 1.35f
                            val px = mx + sideX * poleOffset * sideDir
                            val pz = mz + sideZ * poleOffset * sideDir
                            val armTipX = px - sideX * 2.1f * sideDir
                            val armTipZ = pz - sideZ * 2.1f * sideDir
                            val poleH = 7.8f

                            val poleSegs = 12
                            val armSegs = 10
                            poleBuilder.addSmoothCylinderSegment(
                                px, yCenter, pz, 0.15f,
                                px, yCenter + poleH * 0.88f, pz, 0.10f,
                                poleSegs, 0.68f, 0.72f, 0.76f, capEnd = false,
                            )
                            poleBuilder.addSmoothCylinderSegment(
                                px, yCenter + poleH * 0.88f, pz, 0.10f,
                                armTipX, yCenter + poleH, armTipZ, 0.07f,
                                armSegs, 0.68f, 0.72f, 0.76f, capEnd = true,
                            )

                            val lr = if (hw.surfaceType == RoadSurfaceType.BRIDGE_DECK) 0.96f else 1.0f
                            val lg = if (hw.surfaceType == RoadSurfaceType.BRIDGE_DECK) 0.95f else 0.74f
                            val lb = if (hw.surfaceType == RoadSurfaceType.BRIDGE_DECK) 0.86f else 0.36f
                            bulbBuilder.addBeveledBox(armTipX, yCenter + poleH - 0.12f, armTipZ, 0.76f, 0.20f, 0.56f, 0.06f, lr, lg, lb)

                            lightsOut.add(
                                WorldLightSource(
                                    x = armTipX, y = yCenter + poleH - 0.4f, z = armTipZ,
                                    radius = 29f, r = lr, g = lg, b = lb, power = 2.3f, nightOnly = true,
                                )
                            )
                        }
                    }
                }

                prevValid = true
                prevLx = lx; prevLy = ly; prevLz = lz
                prevRx = rx; prevRy = ry; prevRz = rz
                prevDistMeters = cumDistMeters
            }
        }

        appendCityStreetsAndSidewalks(
            mb, centerMx, centerMz, halfSpanMeters, effectiveEco,
            layouts, poleBuilder, bulbBuilder, lightsOut,
        )
        appendCompanyYardsGround(mb, centerMx, centerMz, halfSpanMeters, yards)
        appendGarageYardsGround(mb, centerMx, centerMz, halfSpanMeters, garages)
        return mb.buildRaw()
    }

    private fun appendCityStreetsAndSidewalks(
        mb: MeshBuilder,
        centerMx: Float,
        centerMz: Float,
        halfSpanMeters: Float,
        effectiveEco: Boolean,
        layouts: List<com.example.world.CityUrbanLayout>,
        poleBuilder: MeshBuilder,
        bulbBuilder: MeshBuilder,
        lightsOut: MutableList<WorldLightSource>,
    ) {
        val axes = com.example.world.CityUrbanLayout.STREET_AXES_M
        val halfWidths = floatArrayOf(5.0f, 4.5f, 5.6f, 4.5f, 5.0f)
        val blockCenters = com.example.world.CityUrbanLayout.BLOCK_CENTERS_M

        for (layout in layouts) {
            val cMx = layout.city.worldX * 12f
            val cMz = layout.city.worldZ * 12f
            if (abs(cMx - centerMx) > halfSpanMeters + 145f || abs(cMz - centerMz) > halfSpanMeters + 145f) continue

            val fwdX = sin(layout.headingRad)
            val fwdZ = cos(layout.headingRad)
            val rightX = cos(layout.headingRad)
            val rightZ = -sin(layout.headingRad)

            fun toMx(lx: Float, lz: Float): Float = cMx + lx * rightX + lz * fwdX
            fun toMz(lx: Float, lz: Float): Float = cMz + lx * rightZ + lz * fwdZ

            fun pushLocalQuad(
                x0: Float, z0: Float,
                x1: Float, z1: Float,
                x2: Float, z2: Float,
                x3: Float, z3: Float,
                yOff: Float,
                r: Float, g: Float, b: Float,
                u0: Float, v0: Float,
                u1: Float, v1: Float,
            ) {
                val wx0 = toMx(x0, z0); val wz0 = toMz(x0, z0)
                val wx1 = toMx(x1, z1); val wz1 = toMz(x1, z1)
                val wx2 = toMx(x2, z2); val wz2 = toMz(x2, z2)
                val wx3 = toMx(x3, z3); val wz3 = toMz(x3, z3)
                val y0 = obbStreamer.sampleTerrainHeight(wx0 / 12f, wz0 / 12f) + yOff
                val y1 = obbStreamer.sampleTerrainHeight(wx1 / 12f, wz1 / 12f) + yOff
                val y2 = obbStreamer.sampleTerrainHeight(wx2 / 12f, wz2 / 12f) + yOff
                val y3 = obbStreamer.sampleTerrainHeight(wx3 / 12f, wz3 / 12f) + yOff
                mb.pushVertex(wx0, y0, wz0, 0f, 1f, 0f, r, g, b, u0, v0)
                mb.pushVertex(wx1, y1, wz1, 0f, 1f, 0f, r, g, b, u0, v1)
                mb.pushVertex(wx2, y2, wz2, 0f, 1f, 0f, r, g, b, u1, v1)
                mb.pushVertex(wx0, y0, wz0, 0f, 1f, 0f, r, g, b, u0, v0)
                mb.pushVertex(wx2, y2, wz2, 0f, 1f, 0f, r, g, b, u1, v1)
                mb.pushVertex(wx3, y3, wz3, 0f, 1f, 0f, r, g, b, u1, v0)
            }

            // 1. Cruzamentos pavimentados (sem sobreposição / Z-fighting)
            for (ix in axes.indices) {
                val ax = axes[ix]
                val hwx = halfWidths[ix]
                for (iz in axes.indices) {
                    val az = axes[iz]
                    val hwz = halfWidths[iz]
                    pushLocalQuad(
                        ax - hwx, az - hwz,
                        ax - hwx, az + hwz,
                        ax + hwx, az + hwz,
                        ax + hwx, az - hwz,
                        0.242f, 0.14f, 0.16f, 0.19f,
                        0.5f, 0f, 0.5f, 0f,
                    )
                }
            }

            val streetSteps = 7
            val poleSegs = 12
            val armSegs = 10

            // 2. Trechos de ruas N-S entre cruzamentos
            for (ix in axes.indices) {
                val ax = axes[ix]
                val hw = halfWidths[ix]
                for (iz in 0 until axes.size - 1) {
                    val zStart = axes[iz] + halfWidths[iz]
                    val zEnd = axes[iz + 1] - halfWidths[iz + 1]
                    for (s in 0 until streetSteps) {
                        val za = zStart + (zEnd - zStart) * (s.toFloat() / streetSteps)
                        val zb = zStart + (zEnd - zStart) * ((s + 1).toFloat() / streetSteps)
                        pushLocalQuad(
                            ax - hw, za,
                            ax - hw, zb,
                            ax + hw, zb,
                            ax + hw, za,
                            0.242f, 0.15f, 0.17f, 0.20f,
                            -1.0f, za, 1.0f, zb,
                        )
                    }
                    // Poste urbano ao longo da Av. Central e do Anel Viário
                    if (ix == 0 || ix == 2 || ix == 4) {
                        val lampZ = (zStart + zEnd) * 0.5f
                        val lampSide = if (ix == 4) -1f else 1f
                        val pxLocal = ax + (hw + 1.1f) * lampSide
                        val pmx = toMx(pxLocal, lampZ)
                        val pmz = toMz(pxLocal, lampZ)
                        val py = obbStreamer.sampleTerrainHeight(pmx / 12f, pmz / 12f)
                        val armX = toMx(pxLocal - 1.9f * lampSide, lampZ)
                        val armZ = toMz(pxLocal - 1.9f * lampSide, lampZ)
                        val lampModel = vinishCpu?.get("city_street_lamp")
                        if (lampModel != null) {
                            val lampYaw = layout.headingRad + if (lampSide > 0f) PI.toFloat() else 0f
                            lampModel.stampInto(poleBuilder, pmx, py, pmz, yawRad = lampYaw, scaleX = 0.96f, scaleY = 0.96f, scaleZ = 0.96f)
                        } else {
                            poleBuilder.addSmoothCylinderSegment(pmx, py, pmz, 0.14f, pmx, py + 6.7f, pmz, 0.09f, poleSegs, 0.66f, 0.70f, 0.75f)
                            poleBuilder.addSmoothCylinderSegment(pmx, py + 6.7f, pmz, 0.09f, armX, py + 7.5f, armZ, 0.06f, armSegs, 0.66f, 0.70f, 0.75f, capEnd = true)
                        }
                        bulbBuilder.addBeveledBox(armX, py + 7.42f, armZ, 0.72f, 0.20f, 0.54f, 0.06f, 0.96f, 0.95f, 0.86f)
                        lightsOut.add(WorldLightSource(armX, py + 7.1f, armZ, 28f, 0.96f, 0.95f, 0.86f, 2.2f, nightOnly = true))
                    }
                }
            }

            // 3. Trechos de ruas L-O entre cruzamentos
            for (iz in axes.indices) {
                val az = axes[iz]
                val hw = halfWidths[iz]
                for (ix in 0 until axes.size - 1) {
                    val xStart = axes[ix] + halfWidths[ix]
                    val xEnd = axes[ix + 1] - halfWidths[ix + 1]
                    for (s in 0 until streetSteps) {
                        val xa = xStart + (xEnd - xStart) * (s.toFloat() / streetSteps)
                        val xb = xStart + (xEnd - xStart) * ((s + 1).toFloat() / streetSteps)
                        pushLocalQuad(
                            xa, az + hw,
                            xb, az + hw,
                            xb, az - hw,
                            xa, az - hw,
                            0.242f, 0.15f, 0.17f, 0.20f,
                            -1.0f, xa, 1.0f, xb,
                        )
                    }
                    if (iz == 2) {
                        val lampX = (xStart + xEnd) * 0.5f
                        val pmx = toMx(lampX, az + hw + 1.1f)
                        val pmz = toMz(lampX, az + hw + 1.1f)
                        val py = obbStreamer.sampleTerrainHeight(pmx / 12f, pmz / 12f)
                        val armX = toMx(lampX, az + hw - 0.8f)
                        val armZ = toMz(lampX, az + hw - 0.8f)
                        val lampModel = vinishCpu?.get("city_street_lamp")
                        if (lampModel != null) {
                            lampModel.stampInto(poleBuilder, pmx, py, pmz, yawRad = layout.headingRad + (PI.toFloat() * 0.5f), scaleX = 0.96f, scaleY = 0.96f, scaleZ = 0.96f)
                        } else {
                            poleBuilder.addSmoothCylinderSegment(pmx, py, pmz, 0.14f, pmx, py + 6.7f, pmz, 0.09f, poleSegs, 0.66f, 0.70f, 0.75f)
                            poleBuilder.addSmoothCylinderSegment(pmx, py + 6.7f, pmz, 0.09f, armX, py + 7.5f, armZ, 0.06f, armSegs, 0.66f, 0.70f, 0.75f, capEnd = true)
                        }
                        bulbBuilder.addBeveledBox(armX, py + 7.42f, armZ, 0.72f, 0.20f, 0.54f, 0.06f, 0.96f, 0.95f, 0.86f)
                        lightsOut.add(WorldLightSource(armX, py + 7.1f, armZ, 28f, 0.96f, 0.95f, 0.86f, 2.2f, nightOnly = true))
                    }
                }
            }

            // 4. Calçadas de concreto nos quarteirões urbanos (exceto quarteirão da garagem e do pátio de carga)
            val gSteps = 4
            for (ix in 0..3) {
                for (iz in 0..3) {
                    if ((ix == 1 && iz == 2) || (ix == 2 && iz == 1)) continue
                    val bx = blockCenters[ix]
                    val bz = blockCenters[iz]
                    val x0 = bx - 22.4f
                    val x1 = bx + 22.4f
                    val z0 = bz - 22.4f
                    val z1 = bz + 22.4f
                    for (gx in 0 until gSteps) {
                        val xa = x0 + (x1 - x0) * (gx.toFloat() / gSteps)
                        val xb = x0 + (x1 - x0) * ((gx + 1).toFloat() / gSteps)
                        for (gz in 0 until gSteps) {
                            val za = z0 + (z1 - z0) * (gz.toFloat() / gSteps)
                            val zb = z0 + (z1 - z0) * ((gz + 1).toFloat() / gSteps)
                            pushLocalQuad(
                                xa, za,
                                xa, zb,
                                xb, zb,
                                xb, za,
                                0.275f, 0.46f, 0.47f, 0.49f,
                                0.5f, 0f, 0.5f, 0f,
                            )
                        }
                    }
                }
            }
        }
    }

    private fun appendCompanyYardsGround(
        mb: MeshBuilder,
        centerMx: Float,
        centerMz: Float,
        halfSpanMeters: Float,
        yards: List<com.example.world.CompanyYardSpec>,
    ) {
        fun pushQuadMeters(
            x0: Float, z0: Float,
            x1: Float, z1: Float,
            x2: Float, z2: Float,
            x3: Float, z3: Float,
            yOff: Float,
            r: Float, g: Float, b: Float,
        ) {
            val y0 = obbStreamer.sampleTerrainHeight(x0 / 12f, z0 / 12f) + yOff
            val y1 = obbStreamer.sampleTerrainHeight(x1 / 12f, z1 / 12f) + yOff
            val y2 = obbStreamer.sampleTerrainHeight(x2 / 12f, z2 / 12f) + yOff
            val y3 = obbStreamer.sampleTerrainHeight(x3 / 12f, z3 / 12f) + yOff
            mb.pushVertex(x0, y0, z0, 0f, 1f, 0f, r, g, b, 0.5f, 0f)
            mb.pushVertex(x1, y1, z1, 0f, 1f, 0f, r, g, b, 0.5f, 0f)
            mb.pushVertex(x2, y2, z2, 0f, 1f, 0f, r, g, b, 0.5f, 0f)
            mb.pushVertex(x0, y0, z0, 0f, 1f, 0f, r, g, b, 0.5f, 0f)
            mb.pushVertex(x2, y2, z2, 0f, 1f, 0f, r, g, b, 0.5f, 0f)
            mb.pushVertex(x3, y3, z3, 0f, 1f, 0f, r, g, b, 0.5f, 0f)
        }

        for (yard in yards) {
            val yMx = yard.centerWorldX * 12f
            val yMz = yard.centerWorldZ * 12f
            if (abs(yMx - centerMx) > halfSpanMeters + 75f || abs(yMz - centerMz) > halfSpanMeters + 75f) continue

            val fwdX = sin(yard.facingHeadingRad)
            val fwdZ = cos(yard.facingHeadingRad)
            val rightX = cos(yard.facingHeadingRad)
            val rightZ = -sin(yard.facingHeadingRad)

            fun toMetersX(lx: Float, lz: Float): Float = yMx + lx * rightX + lz * fwdX
            fun toMetersZ(lx: Float, lz: Float): Float = yMz + lx * rightZ + lz * fwdZ

            fun pushLocalRect(
                minX: Float, maxX: Float,
                minZ: Float, maxZ: Float,
                yOff: Float,
                r: Float, g: Float, b: Float,
            ) {
                pushQuadMeters(
                    toMetersX(minX, minZ), toMetersZ(minX, minZ),
                    toMetersX(minX, maxZ), toMetersZ(minX, maxZ),
                    toMetersX(maxX, maxZ), toMetersZ(maxX, maxZ),
                    toMetersX(maxX, minZ), toMetersZ(maxX, minZ),
                    yOff, r, g, b,
                )
            }

            // 1. Alça pavimentada ligando a avenida ao portão do pátio
            val entryMx = yard.roadEntryWorldX * 12f
            val entryMz = yard.roadEntryWorldZ * 12f
            val gateMx = yard.gateWorldX * 12f
            val gateMz = yard.gateWorldZ * 12f
            val driveSteps = 3
            for (s in 0 until driveSteps) {
                val t0 = s.toFloat() / driveSteps
                val t1 = (s + 1).toFloat() / driveSteps
                val cx0 = entryMx + (gateMx - entryMx) * t0
                val cz0 = entryMz + (gateMz - entryMz) * t0
                val cx1 = entryMx + (gateMx - entryMx) * t1
                val cz1 = entryMz + (gateMz - entryMz) * t1
                val hw = 6.2f
                pushQuadMeters(
                    cx0 - rightX * hw, cz0 - rightZ * hw,
                    cx1 - rightX * hw, cz1 - rightZ * hw,
                    cx1 + rightX * hw, cz1 + rightZ * hw,
                    cx0 + rightX * hw, cz0 + rightZ * hw,
                    0.246f, 0.18f, 0.20f, 0.23f,
                )
            }

            // 2. Piso pavimentado de concreto do pátio (43m x 43m) em grade 6x6
            val xMin = -yard.yardHalfWidthM
            val xMax = yard.yardHalfWidthM
            val zMin = -yard.yardHalfDepthM
            val zMax = yard.yardHalfDepthM
            val gxSteps = 6
            val gzSteps = 6
            for (iz in 0 until gzSteps) {
                val za = zMin + (zMax - zMin) * (iz.toFloat() / gzSteps)
                val zb = zMin + (zMax - zMin) * ((iz + 1).toFloat() / gzSteps)
                for (ix in 0 until gxSteps) {
                    val xa = xMin + (xMax - xMin) * (ix.toFloat() / gxSteps)
                    val xb = xMin + (xMax - xMin) * ((ix + 1).toFloat() / gxSteps)
                    pushLocalRect(xa, xb, za, zb, 0.255f, 0.23f, 0.25f, 0.28f)
                }
            }

            // 3. Faixa guia tracejada do portão até a vaga demarcada
            for (d in 0 until 3) {
                val dz0 = -18f + d * 4.2f
                pushLocalRect(-0.16f, 0.16f, dz0, dz0 + 2.2f, 0.28f, 0.94f, 0.94f, 0.96f)
            }

            // 4. Marcação retangular da vaga de descarga no chão
            val bayZ = yard.spotCenterLocalZ
            val bw = yard.spotHalfWidthM
            val bl = yard.spotHalfLengthM
            pushLocalRect(-bw + 0.35f, bw - 0.35f, bayZ - bl + 0.35f, bayZ + bl - 0.35f, 0.268f, 0.15f, 0.17f, 0.20f)
            pushLocalRect(-bw - 0.22f, -bw + 0.22f, bayZ - bl, bayZ + bl, 0.288f, 0.98f, 0.78f, 0.08f)
            pushLocalRect(bw - 0.22f, bw + 0.22f, bayZ - bl, bayZ + bl, 0.288f, 0.98f, 0.78f, 0.08f)
            pushLocalRect(-bw - 0.22f, bw + 0.22f, bayZ + bl - 0.30f, bayZ + bl + 0.30f, 0.288f, 0.98f, 0.78f, 0.08f)
            pushLocalRect(-bw - 0.22f, bw + 0.22f, bayZ - bl - 0.24f, bayZ - bl + 0.24f, 0.288f, 0.98f, 0.78f, 0.08f)

            for (k in -1..1) {
                val czStripe = bayZ + k * 4.0f
                pushLocalRect(-bw + 0.7f, bw - 0.7f, czStripe - 0.24f, czStripe + 0.24f, 0.286f, 0.96f, 0.80f, 0.16f)
            }
        }
    }

    private fun appendGarageYardsGround(
        mb: MeshBuilder,
        centerMx: Float,
        centerMz: Float,
        halfSpanMeters: Float,
        garages: List<com.example.world.GarageYardSpec>,
    ) {
        fun pushQuadMeters(
            x0: Float, z0: Float,
            x1: Float, z1: Float,
            x2: Float, z2: Float,
            x3: Float, z3: Float,
            yOff: Float,
            r: Float, g: Float, b: Float,
        ) {
            val y0 = obbStreamer.sampleTerrainHeight(x0 / 12f, z0 / 12f) + yOff
            val y1 = obbStreamer.sampleTerrainHeight(x1 / 12f, z1 / 12f) + yOff
            val y2 = obbStreamer.sampleTerrainHeight(x2 / 12f, z2 / 12f) + yOff
            val y3 = obbStreamer.sampleTerrainHeight(x3 / 12f, z3 / 12f) + yOff
            mb.pushVertex(x0, y0, z0, 0f, 1f, 0f, r, g, b, 0.5f, 0f)
            mb.pushVertex(x1, y1, z1, 0f, 1f, 0f, r, g, b, 0.5f, 0f)
            mb.pushVertex(x2, y2, z2, 0f, 1f, 0f, r, g, b, 0.5f, 0f)
            mb.pushVertex(x0, y0, z0, 0f, 1f, 0f, r, g, b, 0.5f, 0f)
            mb.pushVertex(x2, y2, z2, 0f, 1f, 0f, r, g, b, 0.5f, 0f)
            mb.pushVertex(x3, y3, z3, 0f, 1f, 0f, r, g, b, 0.5f, 0f)
        }

        for (gar in garages) {
            val gMx = gar.centerWorldX * 12f
            val gMz = gar.centerWorldZ * 12f
            if (abs(gMx - centerMx) > halfSpanMeters + 75f || abs(gMz - centerMz) > halfSpanMeters + 75f) continue

            val fwdX = sin(gar.facingHeadingRad)
            val fwdZ = cos(gar.facingHeadingRad)
            val rightX = cos(gar.facingHeadingRad)
            val rightZ = -sin(gar.facingHeadingRad)

            fun toMetersX(lx: Float, lz: Float): Float = gMx + lx * rightX + lz * fwdX
            fun toMetersZ(lx: Float, lz: Float): Float = gMz + lx * rightZ + lz * fwdZ

            fun pushLocalRect(
                minX: Float, maxX: Float,
                minZ: Float, maxZ: Float,
                yOff: Float,
                r: Float, g: Float, b: Float,
            ) {
                pushQuadMeters(
                    toMetersX(minX, minZ), toMetersZ(minX, minZ),
                    toMetersX(minX, maxZ), toMetersZ(minX, maxZ),
                    toMetersX(maxX, maxZ), toMetersZ(maxX, maxZ),
                    toMetersX(maxX, minZ), toMetersZ(maxX, minZ),
                    yOff, r, g, b,
                )
            }

            // 1. Alça pavimentada ligando o portão aberto da garagem à Av. Central
            val gateMx = gar.gateWorldX * 12f
            val gateMz = gar.gateWorldZ * 12f
            val entryMx = gar.roadEntryWorldX * 12f
            val entryMz = gar.roadEntryWorldZ * 12f
            for (s in 0 until 3) {
                val t0 = s.toFloat() / 3
                val t1 = (s + 1).toFloat() / 3
                val cx0 = gateMx + (entryMx - gateMx) * t0
                val cz0 = gateMz + (entryMz - gateMz) * t0
                val cx1 = gateMx + (entryMx - gateMx) * t1
                val cz1 = gateMz + (entryMz - gateMz) * t1
                val hw = 6.2f
                pushQuadMeters(
                    cx0 - rightX * hw, cz0 - rightZ * hw,
                    cx1 - rightX * hw, cz1 - rightZ * hw,
                    cx1 + rightX * hw, cz1 + rightZ * hw,
                    cx0 + rightX * hw, cz0 + rightZ * hw,
                    0.246f, 0.18f, 0.20f, 0.23f,
                )
            }

            // 2. Pátio interno da garagem (43m x 43m)
            val xMin = -gar.yardHalfWidthM
            val xMax = gar.yardHalfWidthM
            val zMin = -gar.yardHalfDepthM
            val zMax = gar.yardHalfDepthM
            for (iz in 0 until 6) {
                val za = zMin + (zMax - zMin) * (iz.toFloat() / 6)
                val zb = zMin + (zMax - zMin) * ((iz + 1).toFloat() / 6)
                for (ix in 0 until 6) {
                    val xa = xMin + (xMax - xMin) * (ix.toFloat() / 6)
                    val xb = xMin + (xMax - xMin) * ((ix + 1).toFloat() / 6)
                    pushLocalRect(xa, xb, za, zb, 0.255f, 0.22f, 0.25f, 0.29f)
                }
            }

            // 3. Faixas azuis/amarelas da vaga de estacionamento do caminhão na garagem
            pushLocalRect(-3.4f, -3.0f, -14.0f, 10.0f, 0.285f, 0.22f, 0.72f, 0.98f)
            pushLocalRect(3.0f, 3.4f, -14.0f, 10.0f, 0.285f, 0.22f, 0.72f, 0.98f)
            for (d in 0 until 3) {
                val dz0 = 11.5f + d * 3.4f
                pushLocalRect(-0.16f, 0.16f, dz0, dz0 + 2.0f, 0.282f, 0.95f, 0.95f, 0.98f)
            }
        }
    }



    private fun parseHexColor(hex: String): FloatArray {
        return runCatching {
            val c = hex.toColorInt()
            floatArrayOf(Color.red(c) / 255f, Color.green(c) / 255f, Color.blue(c) / 255f)
        }.getOrDefault(floatArrayOf(0.11f, 0.30f, 0.85f))
    }

    private fun saveFramebufferToGallery(callback: (Boolean, String) -> Unit) {
        try {
            val w = viewWidth
            val h = viewHeight
            val buf = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.nativeOrder())
            GLES30.glReadPixels(0, 0, w, h, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, buf)
            buf.rewind()
            val pixels = IntArray(w * h)
            buf.asIntBuffer().get(pixels)

            val flipped = IntArray(w * h)
            for (y in 0 until h) {
                val srcRow = y * w
                val dstRow = (h - 1 - y) * w
                for (x in 0 until w) {
                    val rgba = pixels[srcRow + x]
                    val r = rgba and 0xFF
                    val g = (rgba ushr 8) and 0xFF
                    val b = (rgba ushr 16) and 0xFF
                    val a = (rgba ushr 24) and 0xFF
                    flipped[dstRow + x] = (a shl 24) or (r shl 16) or (g shl 8) or b
                }
            }
            val bmp = Bitmap.createBitmap(flipped, w, h, Bitmap.Config.ARGB_8888)
            val filename = "RotaBrasil_${System.currentTimeMillis()}.png"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/RotaBrasil")
                }
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
                }
                bmp.recycle()
                callback(true, "Foto salva na Galeria (Pictures/RotaBrasil)!")
            } else {
                bmp.recycle()
                callback(false, "Não foi possível salvar a foto na galeria.")
            }
        } catch (e: Exception) {
            callback(false, "Erro ao capturar foto: ${e.message}")
        }
    }

    private companion object {
        val POSTO_LED_Z_OFFSETS = floatArrayOf(-5.2f, 0f, 5.2f)
        val CAB_MARKER_X_OFFSETS = floatArrayOf(-0.36f, 0f, 0.36f)
        val AUX_LIGHT_X_OFFSETS = floatArrayOf(-0.65f, -0.22f, 0.22f, 0.65f)
        val CEGONHA_CAR_COLORS = arrayOf(
            floatArrayOf(0.85f, 0.14f, 0.16f),
            floatArrayOf(0.16f, 0.42f, 0.86f),
            floatArrayOf(0.92f, 0.92f, 0.94f),
        )
        val STATION_COL_PRF = floatArrayOf(0.10f, 0.36f, 0.82f)
        val STATION_COL_PEDAGIO = floatArrayOf(0.08f, 0.68f, 0.45f)
        val STATION_COL_BALANCA = floatArrayOf(0.92f, 0.52f, 0.08f)
        val ROAD_COL_DIRT = floatArrayOf(0.50f, 0.27f, 0.14f)
        val ROAD_COL_BRIDGE = floatArrayOf(0.28f, 0.30f, 0.35f)
        val ROAD_COL_ASPHALT = floatArrayOf(0.15f, 0.17f, 0.20f)
        val YARD_DOCK_X_OFFSETS = floatArrayOf(-10f, 0f, 10f)
        val YARD_POLE_X = floatArrayOf(-19.5f, 19.5f)
        val YARD_POLE_Z = floatArrayOf(-19.0f, 12.5f)
    }
}
