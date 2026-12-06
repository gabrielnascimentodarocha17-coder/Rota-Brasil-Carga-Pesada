package com.example.world

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

enum class BiomeType(
    val id: Int,
    val displayName: String,
    val regionName: String,
    val groundRgb: FloatArray,
    val hillRgb: FloatArray,
    val skyTintRgb: FloatArray,
    val baseRainChance: Float,
    val baseFogDensity: Float,
    val ambientTempC: Int,
) {
    MATA_ATLANTICA(
        id = 0,
        displayName = "Mata Atlântica",
        regionName = "Sudeste / Sul",
        groundRgb = floatArrayOf(0.14f, 0.34f, 0.16f),
        hillRgb = floatArrayOf(0.09f, 0.24f, 0.12f),
        skyTintRgb = floatArrayOf(0.45f, 0.65f, 0.85f),
        baseRainChance = 0.38f,
        baseFogDensity = 0.25f,
        ambientTempC = 22,
    ),
    CERRADO(
        id = 1,
        displayName = "Cerrado",
        regionName = "Centro-Oeste",
        groundRgb = floatArrayOf(0.42f, 0.38f, 0.18f),
        hillRgb = floatArrayOf(0.34f, 0.27f, 0.14f),
        skyTintRgb = floatArrayOf(0.55f, 0.72f, 0.90f),
        baseRainChance = 0.18f,
        baseFogDensity = 0.08f,
        ambientTempC = 31,
    ),
    CAATINGA(
        id = 2,
        displayName = "Caatinga",
        regionName = "Nordeste",
        groundRgb = floatArrayOf(0.55f, 0.43f, 0.25f),
        hillRgb = floatArrayOf(0.46f, 0.32f, 0.18f),
        skyTintRgb = floatArrayOf(0.72f, 0.76f, 0.85f),
        baseRainChance = 0.06f,
        baseFogDensity = 0.03f,
        ambientTempC = 36,
    ),
    AMAZONIA(
        id = 3,
        displayName = "Amazônia",
        regionName = "Norte",
        groundRgb = floatArrayOf(0.10f, 0.29f, 0.13f),
        hillRgb = floatArrayOf(0.07f, 0.21f, 0.09f),
        skyTintRgb = floatArrayOf(0.42f, 0.58f, 0.72f),
        baseRainChance = 0.65f,
        baseFogDensity = 0.30f,
        ambientTempC = 30,
    ),
    PAMPAS(
        id = 4,
        displayName = "Pampas",
        regionName = "Sul",
        groundRgb = floatArrayOf(0.24f, 0.42f, 0.19f),
        hillRgb = floatArrayOf(0.18f, 0.32f, 0.16f),
        skyTintRgb = floatArrayOf(0.50f, 0.64f, 0.78f),
        baseRainChance = 0.35f,
        baseFogDensity = 0.45f,
        ambientTempC = 14,
    ),
    LITORAL(
        id = 5,
        displayName = "Litoral",
        regionName = "Costa Atlântica",
        groundRgb = floatArrayOf(0.62f, 0.56f, 0.38f),
        hillRgb = floatArrayOf(0.16f, 0.36f, 0.22f),
        skyTintRgb = floatArrayOf(0.40f, 0.68f, 0.92f),
        baseRainChance = 0.28f,
        baseFogDensity = 0.16f,
        ambientTempC = 28,
    );

    companion object {
        fun fromId(id: Int): BiomeType = entries.firstOrNull { it.id == id } ?: MATA_ATLANTICA
    }
}

enum class RoadSurfaceType(val label: String, val grip: Float, val rollingResistance: Float) {
    DUAL_HIGHWAY("Rodovia Duplicada", 1.0f, 0.011f),
    SINGLE_HIGHWAY("Pista Simples", 0.94f, 0.013f),
    DIRT_ROAD("Terra / Barro", 0.68f, 0.035f),
    BRIDGE_DECK("Ponte / Viaduto", 0.98f, 0.011f),
}

enum class RoadStationType(val label: String) {
    POSTO("Posto de Combustível & Restaurante"),
    BALANCA("Balança de Pesagem & Posto Fiscal"),
    PEDAGIO("Praça de Pedágio"),
    PRF("Posto Polícia Rodoviária Federal"),
    DOCA("Doca de Carga / Descarga"),
    OFICINA("Oficina Mecânica Rodoviária"),
    PARE_E_SIGA("Obra na Pista: Pare e Siga"),
    RADAR("Lombada Eletrônica / Radar"),
    BURACO("Trecho Esburacado"),
}

data class BrazilianCity(
    val id: String,
    val name: String,
    val stateCode: String,
    val regionName: String,
    val biome: BiomeType,
    val worldX: Float,
    val worldZ: Float,
    val iconicLandmark: String? = null,
)

data class HighwaySegment(
    val id: String,
    val code: String,
    val name: String,
    val fromCityId: String,
    val toCityId: String,
    val surfaceType: RoadSurfaceType,
    val hasSerraCurves: Boolean,
    val speedLimitKmh: Int,
)

data class RoadsideStation(
    val id: String,
    val type: RoadStationType,
    val title: String,
    val worldX: Float,
    val worldZ: Float,
    val radiusMeters: Float = 26f,
    val speedLimitKmh: Int = 60,
    val tollFeeBrl: Long = 28L,
    val headingRad: Float = 0f,
)

data class CompanyYardSpec(
    val cityId: String,
    val companyName: String,
    val centerWorldX: Float,
    val centerWorldZ: Float,
    val gateWorldX: Float,
    val gateWorldZ: Float,
    val dockSpotWorldX: Float,
    val dockSpotWorldZ: Float,
    val roadEntryWorldX: Float,
    val roadEntryWorldZ: Float,
    val facingHeadingRad: Float,
    val yardHalfWidthM: Float = 21.5f,
    val yardHalfDepthM: Float = 21.5f,
    val spotCenterLocalZ: Float = 1.5f,
    val spotHalfWidthM: Float = 3.2f,
    val spotHalfLengthM: Float = 8.0f,
) {
    fun toLocalMeters(wx: Float, wz: Float): Pair<Float, Float> {
        val fwdX = sin(facingHeadingRad)
        val fwdZ = cos(facingHeadingRad)
        val rightX = cos(facingHeadingRad)
        val rightZ = -sin(facingHeadingRad)
        val dxM = (wx - centerWorldX) * 12f
        val dzM = (wz - centerWorldZ) * 12f
        val localX = dxM * rightX + dzM * rightZ
        val localZ = dxM * fwdX + dzM * fwdZ
        return localX to localZ
    }

    fun isInsideYard(wx: Float, wz: Float): Boolean {
        val (lx, lz) = toLocalMeters(wx, wz)
        return abs(lx) <= yardHalfWidthM - 0.8f &&
            lz in -(yardHalfDepthM - 0.5f)..13.8f
    }

    fun isOnDockSpot(wx: Float, wz: Float): Boolean {
        val (lx, lz) = toLocalMeters(wx, wz)
        val minZ = spotCenterLocalZ - spotHalfLengthM
        val maxZ = spotCenterLocalZ + spotHalfLengthM + 1.5f
        return abs(lx) <= spotHalfWidthM && lz in minZ..maxZ
    }

    fun distanceToDockSpotMeters(wx: Float, wz: Float): Float =
        hypot((dockSpotWorldX - wx) * 12f, (dockSpotWorldZ - wz) * 12f)
}

data class GarageYardSpec(
    val cityId: String,
    val title: String,
    val centerWorldX: Float,
    val centerWorldZ: Float,
    val gateWorldX: Float,
    val gateWorldZ: Float,
    val spawnWorldX: Float,
    val spawnWorldZ: Float,
    val roadEntryWorldX: Float,
    val roadEntryWorldZ: Float,
    val facingHeadingRad: Float,
    val yardHalfWidthM: Float = 21.5f,
    val yardHalfDepthM: Float = 21.5f,
) {
    fun toLocalMeters(wx: Float, wz: Float): Pair<Float, Float> {
        val fwdX = sin(facingHeadingRad)
        val fwdZ = cos(facingHeadingRad)
        val rightX = cos(facingHeadingRad)
        val rightZ = -sin(facingHeadingRad)
        val dxM = (wx - centerWorldX) * 12f
        val dzM = (wz - centerWorldZ) * 12f
        val localX = dxM * rightX + dzM * rightZ
        val localZ = dxM * fwdX + dzM * fwdZ
        return localX to localZ
    }

    fun isInsideYard(wx: Float, wz: Float): Boolean {
        val (lx, lz) = toLocalMeters(wx, wz)
        return abs(lx) <= yardHalfWidthM - 0.6f &&
            abs(lz) <= yardHalfDepthM - 0.5f
    }
}

data class CityUrbanLayout(
    val city: BrazilianCity,
    val headingRad: Float,
    val primaryHighway: HighwaySegment,
) {
    val ringHalfMeters: Float = 112f
    val blockPitchMeters: Float = 56f

    private val fwdX = sin(headingRad)
    private val fwdZ = cos(headingRad)
    private val rightX = cos(headingRad)
    private val rightZ = -sin(headingRad)

    fun toLocalMeters(wx: Float, wz: Float): Pair<Float, Float> {
        val dxM = (wx - city.worldX) * 12f
        val dzM = (wz - city.worldZ) * 12f
        return (dxM * rightX + dzM * rightZ) to (dxM * fwdX + dzM * fwdZ)
    }

    fun localToWorld(lxM: Float, lzM: Float): Pair<Float, Float> {
        val wx = city.worldX + (lxM * rightX + lzM * fwdX) / 12f
        val wz = city.worldZ + (lxM * rightZ + lzM * fwdZ) / 12f
        return wx to wz
    }

    fun isInsideRing(wx: Float, wz: Float, marginM: Float = 0f): Boolean {
        val (lx, lz) = toLocalMeters(wx, wz)
        return max(abs(lx), abs(lz)) <= (ringHalfMeters + marginM)
    }

    fun nearestStreetPoint(wx: Float, wz: Float): RoadQueryResult {
        val (lx, lz) = toLocalMeters(wx, wz)
        val clampedX = lx.coerceIn(-ringHalfMeters, ringHalfMeters)
        val clampedZ = lz.coerceIn(-ringHalfMeters, ringHalfMeters)

        var bestDistM = Float.MAX_VALUE
        var bestLx = clampedX
        var bestLz = clampedZ
        var bestHeading = headingRad

        for (ax in STREET_AXES_M) {
            val d = hypot(lx - ax, lz - clampedZ)
            if (d < bestDistM) {
                bestDistM = d
                bestLx = ax
                bestLz = clampedZ
                bestHeading = headingRad
            }
        }
        for (az in STREET_AXES_M) {
            val d = hypot(lx - clampedX, lz - az)
            if (d < bestDistM) {
                bestDistM = d
                bestLx = clampedX
                bestLz = az
                bestHeading = headingRad + (PI.toFloat() * 0.5f)
            }
        }

        val (rx, rz) = localToWorld(bestLx, bestLz)
        return RoadQueryResult(
            segment = primaryHighway.copy(
                surfaceType = RoadSurfaceType.DUAL_HIGHWAY,
                name = "Centro Urbano • ${city.name}/${city.stateCode}",
                speedLimitKmh = 50,
            ),
            distanceFromCenter = bestDistM / 12f,
            roadX = rx,
            roadZ = rz,
            roadHeadingRad = bestHeading,
        )
    }

    companion object {
        val STREET_AXES_M = floatArrayOf(-112f, -56f, 0f, 56f, 112f)
        val BLOCK_CENTERS_M = floatArrayOf(-84f, -28f, 28f, 84f)
    }
}

object BrazilMapCatalog {
    // Escala de jogo: 1 unidade de mundo = 12 metros (trechos compactados para viagens envolventes)
    val cities: List<BrazilianCity> = listOf(
        // Sul
        BrazilianCity("poa", "Porto Alegre", "RS", "Sul", BiomeType.PAMPAS, -40f, 1280f),
        BrazilianCity("fln", "Florianópolis", "SC", "Sul", BiomeType.LITORAL, 85f, 990f),
        BrazilianCity("lauro", "Serra do Rio do Rastro", "SC", "Sul", BiomeType.MATA_ATLANTICA, 10f, 1060f, "Serra do Rio do Rastro (284 curvas)"),
        BrazilianCity("cwb", "Curitiba", "PR", "Sul", BiomeType.MATA_ATLANTICA, 30f, 760f, "BR-116 Régis Bittencourt"),
        BrazilianCity("ldn", "Londrina", "PR", "Sul", BiomeType.MATA_ATLANTICA, -90f, 640f),
        // Sudeste
        BrazilianCity("spo", "São Paulo", "SP", "Sudeste", BiomeType.MATA_ATLANTICA, 150f, 560f, "Rodoanel / Marginal"),
        BrazilianCity("cpq", "Campinas", "SP", "Sudeste", BiomeType.CERRADO, 120f, 470f),
        BrazilianCity("rio", "Rio de Janeiro", "RJ", "Sudeste", BiomeType.LITORAL, 430f, 540f, "Ponte Rio-Niterói & Serra das Araras"),
        BrazilianCity("nit", "Niterói", "RJ", "Sudeste", BiomeType.LITORAL, 510f, 540f, "Ponte Rio-Niterói"),
        BrazilianCity("bhz", "Belo Horizonte", "MG", "Sudeste", BiomeType.CERRADO, 360f, 290f),
        BrazilianCity("vix", "Vitória", "ES", "Sudeste", BiomeType.LITORAL, 620f, 340f),
        // Centro-Oeste
        BrazilianCity("cgr", "Campo Grande", "MS", "Centro-Oeste", BiomeType.CERRADO, -310f, 480f),
        BrazilianCity("gyn", "Goiânia", "GO", "Centro-Oeste", BiomeType.CERRADO, -40f, 140f),
        BrazilianCity("bsb", "Brasília", "DF", "Centro-Oeste", BiomeType.CERRADO, 90f, 70f),
        BrazilianCity("cgb", "Cuiabá", "MT", "Centro-Oeste", BiomeType.CERRADO, -420f, 40f),
        // Nordeste
        BrazilianCity("ssa", "Salvador", "BA", "Nordeste", BiomeType.LITORAL, 730f, -120f),
        BrazilianCity("fesa", "Feira de Santana", "BA", "Nordeste", BiomeType.CAATINGA, 670f, -160f),
        BrazilianCity("rec", "Recife", "PE", "Nordeste", BiomeType.LITORAL, 940f, -380f),
        BrazilianCity("for", "Fortaleza", "CE", "Nordeste", BiomeType.CAATINGA, 830f, -660f),
        BrazilianCity("slz", "São Luís", "MA", "Nordeste", BiomeType.LITORAL, 450f, -720f),
        // Norte
        BrazilianCity("pmw", "Palmas", "TO", "Norte", BiomeType.CERRADO, 110f, -260f),
        BrazilianCity("bel", "Belém", "PA", "Norte", BiomeType.AMAZONIA, 220f, -760f),
        BrazilianCity("itb", "Itaituba (Transamazônica)", "PA", "Norte", BiomeType.AMAZONIA, -240f, -680f, "BR-230 Transamazônica (Barro)"),
        BrazilianCity("mao", "Manaus", "AM", "Norte", BiomeType.AMAZONIA, -520f, -790f),
        BrazilianCity("pvh", "Porto Velho", "RO", "Norte", BiomeType.AMAZONIA, -760f, -240f),
        BrazilianCity("bvb", "Boa Vista", "RR", "Norte", BiomeType.AMAZONIA, -580f, -1120f),
    )

    val highways: List<HighwaySegment> = listOf(
        HighwaySegment("h1", "BR-116", "Porto Alegre - Serra do Rio do Rastro", "poa", "lauro", RoadSurfaceType.SINGLE_HIGHWAY, true, 80),
        HighwaySegment("h2", "SC-390", "Serra do Rio do Rastro - Florianópolis", "lauro", "fln", RoadSurfaceType.SINGLE_HIGHWAY, true, 60),
        HighwaySegment("h3", "BR-101", "Florianópolis - Curitiba", "fln", "cwb", RoadSurfaceType.DUAL_HIGHWAY, false, 90),
        HighwaySegment("h4", "BR-116", "Régis Bittencourt (Curitiba - São Paulo)", "cwb", "spo", RoadSurfaceType.DUAL_HIGHWAY, true, 80),
        HighwaySegment("h5", "BR-116", "Via Dutra & Serra das Araras (SP - Rio)", "spo", "rio", RoadSurfaceType.DUAL_HIGHWAY, true, 90),
        HighwaySegment("h6", "BR-101", "Ponte Rio-Niterói", "rio", "nit", RoadSurfaceType.BRIDGE_DECK, false, 80),
        HighwaySegment("h7", "BR-101", "Niterói - Vitória", "nit", "vix", RoadSurfaceType.SINGLE_HIGHWAY, false, 80),
        HighwaySegment("h8", "BR-040", "Rio - Belo Horizonte", "rio", "bhz", RoadSurfaceType.DUAL_HIGHWAY, true, 80),
        HighwaySegment("h9", "BR-381", "Fernão Dias (São Paulo - BH)", "spo", "bhz", RoadSurfaceType.DUAL_HIGHWAY, true, 80),
        HighwaySegment("h10", "BR-050", "Campinas - Goiânia - Brasília", "cpq", "gyn", RoadSurfaceType.DUAL_HIGHWAY, false, 90),
        HighwaySegment("h11", "BR-060", "Goiânia - Brasília", "gyn", "bsb", RoadSurfaceType.DUAL_HIGHWAY, false, 100),
        HighwaySegment("h12", "BR-364", "São Paulo - Campo Grande - Cuiabá", "spo", "cgr", RoadSurfaceType.SINGLE_HIGHWAY, false, 80),
        HighwaySegment("h13", "BR-163", "Campo Grande - Cuiabá", "cgr", "cgb", RoadSurfaceType.SINGLE_HIGHWAY, false, 80),
        HighwaySegment("h14", "BR-116", "BH - Feira de Santana - Salvador", "bhz", "fesa", RoadSurfaceType.SINGLE_HIGHWAY, false, 80),
        HighwaySegment("h15", "BR-324", "Feira de Santana - Salvador", "fesa", "ssa", RoadSurfaceType.DUAL_HIGHWAY, false, 90),
        HighwaySegment("h16", "BR-101", "Salvador - Recife", "ssa", "rec", RoadSurfaceType.SINGLE_HIGHWAY, false, 80),
        HighwaySegment("h17", "BR-116", "Recife - Fortaleza", "rec", "for", RoadSurfaceType.SINGLE_HIGHWAY, false, 80),
        HighwaySegment("h18", "BR-222", "Fortaleza - São Luís", "for", "slz", RoadSurfaceType.SINGLE_HIGHWAY, false, 80),
        HighwaySegment("h19", "BR-153", "Brasília - Palmas - Belém", "bsb", "pmw", RoadSurfaceType.SINGLE_HIGHWAY, false, 80),
        HighwaySegment("h20", "BR-010", "Palmas - Belém", "pmw", "bel", RoadSurfaceType.SINGLE_HIGHWAY, false, 80),
        HighwaySegment("h21", "BR-230", "Transamazônica (Belém - Itaituba)", "bel", "itb", RoadSurfaceType.DIRT_ROAD, true, 60),
        HighwaySegment("h22", "BR-319", "Itaituba - Manaus", "itb", "mao", RoadSurfaceType.DIRT_ROAD, false, 60),
        HighwaySegment("h23", "BR-319", "Manaus - Porto Velho", "mao", "pvh", RoadSurfaceType.DIRT_ROAD, false, 60),
        HighwaySegment("h24", "BR-364", "Porto Velho - Cuiabá", "pvh", "cgb", RoadSurfaceType.SINGLE_HIGHWAY, false, 80),
        HighwaySegment("h25", "BR-174", "Manaus - Boa Vista", "mao", "bvb", RoadSurfaceType.SINGLE_HIGHWAY, false, 80),
        HighwaySegment("h26", "BR-376", "Curitiba - Londrina - Campo Grande", "cwb", "ldn", RoadSurfaceType.DUAL_HIGHWAY, false, 90),
        HighwaySegment("h27", "BR-267", "Londrina - Campo Grande", "ldn", "cgr", RoadSurfaceType.SINGLE_HIGHWAY, false, 80),
        HighwaySegment("h28", "SP-348", "São Paulo - Campinas", "spo", "cpq", RoadSurfaceType.DUAL_HIGHWAY, false, 90),
    )

    private val cityMap: Map<String, BrazilianCity> = cities.associateBy { it.id }

    class HighwayCurve(
        val segment: HighwaySegment,
        val from: BrazilianCity,
        val to: BrazilianCity,
        val dx: Float,
        val dz: Float,
        val len: Float,
        val nx: Float,
        val nz: Float,
        val tStart: Float,
        val tEnd: Float,
        val ptsX: FloatArray,
        val ptsZ: FloatArray,
        val ptsHeading: FloatArray,
        val minX: Float,
        val maxX: Float,
        val minZ: Float,
        val maxZ: Float,
    ) {
        fun sampleAt(t: Float): Triple<Float, Float, Float> {
            val ct = t.coerceIn(0f, 1f)
            val curveOffset = if (segment.hasSerraCurves) {
                sin(ct * PI.toFloat() * 6f) * 14f
            } else {
                sin(ct * PI.toFloat() * 2f) * 4f
            }
            val dtCurve = if (segment.hasSerraCurves) {
                cos(ct * PI.toFloat() * 6f) * PI.toFloat() * 6f * 14f
            } else {
                cos(ct * PI.toFloat() * 2f) * PI.toFloat() * 2f * 4f
            }
            val px = from.worldX + dx * ct + nx * curveOffset
            val pz = from.worldZ + dz * ct + nz * curveOffset
            val tx = dx + nx * dtCurve
            val tz = dz + nz * dtCurve
            return Triple(px, pz, atan2(tx, tz))
        }
    }

    val cityLayouts: List<CityUrbanLayout> by lazy {
        cities.map { city ->
            val primary = highways.firstOrNull { it.fromCityId == city.id || it.toCityId == city.id } ?: highways.first()
            val otherId = if (primary.fromCityId == city.id) primary.toCityId else primary.fromCityId
            val other = cityById(otherId)
            val heading = atan2(other.worldX - city.worldX, other.worldZ - city.worldZ)
            CityUrbanLayout(city = city, headingRad = heading, primaryHighway = primary)
        }
    }

    private val layoutMap: Map<String, CityUrbanLayout> by lazy {
        cityLayouts.associateBy { it.city.id }
    }

    fun layoutByCityId(cityId: String): CityUrbanLayout = layoutMap[cityId] ?: cityLayouts.first()

    fun layoutsAround(worldX: Float, worldZ: Float, radius: Float = 45f): List<CityUrbanLayout> {
        val radiusSq = radius * radius
        val out = ArrayList<CityUrbanLayout>(2)
        for (i in cityLayouts.indices) {
            val l = cityLayouts[i]
            val dx = l.city.worldX - worldX
            val dz = l.city.worldZ - worldZ
            if (dx * dx + dz * dz <= radiusSq) {
                out.add(l)
            }
        }
        return out
    }

    val highwayCurves: List<HighwayCurve> by lazy {
        highways.mapNotNull { hw ->
            val a = cityById(hw.fromCityId)
            val b = cityById(hw.toCityId)
            val dx = b.worldX - a.worldX
            val dz = b.worldZ - a.worldZ
            val len = hypot(dx, dz)
            if (len < 1f) return@mapNotNull null
            val nx = -dz / len
            val nz = dx / len
            val layoutA = layoutByCityId(a.id)
            val layoutB = layoutByCityId(b.id)

            fun pointAt(t: Float): Pair<Float, Float> {
                val off = if (hw.hasSerraCurves) sin(t * PI.toFloat() * 6f) * 14f else sin(t * PI.toFloat() * 2f) * 4f
                return (a.worldX + dx * t + nx * off) to (a.worldZ + dz * t + nz * off)
            }

            // Encontra o ponto exato onde a rodovia toca o Anel Viário (112m) de A e de B
            var tStart = (9.33f / len).coerceIn(0.01f, 0.35f)
            var lo = 0f
            var hi = 0.45f
            repeat(18) {
                val mid = (lo + hi) * 0.5f
                val (px, pz) = pointAt(mid)
                if (layoutA.isInsideRing(px, pz)) lo = mid else hi = mid
            }
            tStart = hi

            lo = 0.55f
            hi = 1f
            repeat(18) {
                val mid = (lo + hi) * 0.5f
                val (px, pz) = pointAt(mid)
                if (layoutB.isInsideRing(px, pz)) hi = mid else lo = mid
            }
            val tEnd = lo.coerceAtLeast(tStart + 0.02f)

            val sampleCount = 65
            val ptsX = FloatArray(sampleCount)
            val ptsZ = FloatArray(sampleCount)
            val ptsH = FloatArray(sampleCount)
            var minX = Float.MAX_VALUE
            var maxX = -Float.MAX_VALUE
            var minZ = Float.MAX_VALUE
            var maxZ = -Float.MAX_VALUE

            for (i in 0 until sampleCount) {
                val frac = i.toFloat() / (sampleCount - 1)
                val t = tStart + (tEnd - tStart) * frac
                val off = if (hw.hasSerraCurves) sin(t * PI.toFloat() * 6f) * 14f else sin(t * PI.toFloat() * 2f) * 4f
                val dtOff = if (hw.hasSerraCurves) cos(t * PI.toFloat() * 6f) * PI.toFloat() * 6f * 14f else cos(t * PI.toFloat() * 2f) * PI.toFloat() * 2f * 4f
                val px = a.worldX + dx * t + nx * off
                val pz = a.worldZ + dz * t + nz * off
                val tx = dx + nx * dtOff
                val tz = dz + nz * dtOff
                ptsX[i] = px
                ptsZ[i] = pz
                ptsH[i] = atan2(tx, tz)
                if (px < minX) minX = px
                if (px > maxX) maxX = px
                if (pz < minZ) minZ = pz
                if (pz > maxZ) maxZ = pz
            }

            HighwayCurve(
                segment = hw,
                from = a,
                to = b,
                dx = dx,
                dz = dz,
                len = len,
                nx = nx,
                nz = nz,
                tStart = tStart,
                tEnd = tEnd,
                ptsX = ptsX,
                ptsZ = ptsZ,
                ptsHeading = ptsH,
                minX = minX - 16f,
                maxX = maxX + 16f,
                minZ = minZ - 16f,
                maxZ = maxZ + 16f,
            )
        }
    }

    fun cityById(id: String): BrazilianCity = cityMap[id] ?: cities.first()

    private val companyPrefixes = listOf(
        "TransBrasil Logística",
        "Expresso Rodoviário",
        "Porto Seco & Cargas",
        "Atacadão Distribuidora",
        "Sul-América Fretes",
        "Central de Cargas",
    )

    // Pátio da empresa destinatária dentro do quarteirão urbano (+28m, -28m), voltado para a Av. Transversal Central (lz = 0)
    val companyYards: List<CompanyYardSpec> by lazy {
        cityLayouts.mapIndexed { idx, layout ->
            val city = layout.city
            val (cx, cz) = layout.localToWorld(28f, -28f)
            // facingHeadingRad aponta para dentro do pátio (-fwd da cidade, de lz = -6.5 até lz = -49.5)
            val facing = layout.headingRad + PI.toFloat()
            val fwdX = sin(facing)
            val fwdZ = cos(facing)
            val gateOff = 21.5f / 12f
            val spotOff = 1.5f / 12f
            val (roadX, roadZ) = layout.localToWorld(28f, 0f)
            val prefix = companyPrefixes[idx % companyPrefixes.size]
            CompanyYardSpec(
                cityId = city.id,
                companyName = "$prefix ${city.name}",
                centerWorldX = cx,
                centerWorldZ = cz,
                gateWorldX = cx - fwdX * gateOff,
                gateWorldZ = cz - fwdZ * gateOff,
                dockSpotWorldX = cx + fwdX * spotOff,
                dockSpotWorldZ = cz + fwdZ * spotOff,
                roadEntryWorldX = roadX,
                roadEntryWorldZ = roadZ,
                facingHeadingRad = facing,
            )
        }
    }

    // Garagem própria do jogador dentro do quarteirão (-28m, +28m), com portão aberto direto para a Av. Central (lx = 0)
    val garageYards: List<GarageYardSpec> by lazy {
        cityLayouts.map { layout ->
            val city = layout.city
            val (cx, cz) = layout.localToWorld(-28f, 28f)
            // Aponta em direção à Av. Central (+right da cidade)
            val facing = layout.headingRad + (PI.toFloat() * 0.5f)
            val fwdX = sin(facing)
            val fwdZ = cos(facing)
            val gateOff = 21.5f / 12f
            val spawnOff = 2.5f / 12f
            val (roadX, roadZ) = layout.localToWorld(0f, 28f)
            GarageYardSpec(
                cityId = city.id,
                title = "Garagem ${city.name}/${city.stateCode}",
                centerWorldX = cx,
                centerWorldZ = cz,
                gateWorldX = cx + fwdX * gateOff,
                gateWorldZ = cz + fwdZ * gateOff,
                spawnWorldX = cx + fwdX * spawnOff,
                spawnWorldZ = cz + fwdZ * spawnOff,
                roadEntryWorldX = roadX,
                roadEntryWorldZ = roadZ,
                facingHeadingRad = facing,
            )
        }
    }

    private val yardMap: Map<String, CompanyYardSpec> by lazy {
        companyYards.associateBy { it.cityId }
    }

    private val garageMap: Map<String, GarageYardSpec> by lazy {
        garageYards.associateBy { it.cityId }
    }

    fun yardByCityId(cityId: String): CompanyYardSpec = yardMap[cityId] ?: companyYards.first()

    fun garageByCityId(cityId: String): GarageYardSpec = garageMap[cityId] ?: garageYards.first()

    fun yardsAround(worldX: Float, worldZ: Float, radius: Float = 45f): List<CompanyYardSpec> {
        val radiusSq = radius * radius
        val result = ArrayList<CompanyYardSpec>(4)
        for (i in companyYards.indices) {
            val y = companyYards[i]
            val dx = y.centerWorldX - worldX
            val dz = y.centerWorldZ - worldZ
            if (dx * dx + dz * dz <= radiusSq) {
                result.add(y)
            }
        }
        return result
    }

    fun garagesAround(worldX: Float, worldZ: Float, radius: Float = 45f): List<GarageYardSpec> {
        val radiusSq = radius * radius
        val result = ArrayList<GarageYardSpec>(4)
        for (i in garageYards.indices) {
            val g = garageYards[i]
            val dx = g.centerWorldX - worldX
            val dz = g.centerWorldZ - worldZ
            if (dx * dx + dz * dz <= radiusSq) {
                result.add(g)
            }
        }
        return result
    }

    private val allStations: List<RoadsideStation> by lazy {
        val list = ArrayList<RoadsideStation>(highwayCurves.size * 3 + cities.size * 2)
        highwayCurves.forEachIndexed { idx, hc ->
            val hw = hc.segment
            val t1 = (hc.tStart + (hc.tEnd - hc.tStart) * 0.28f)
            val (p1x, p1z, h1) = hc.sampleAt(t1)
            list.add(
                RoadsideStation(
                    id = "posto_${hw.id}",
                    type = RoadStationType.POSTO,
                    title = "Posto Graal / Paradouro ${hw.code}",
                    worldX = p1x,
                    worldZ = p1z,
                    radiusMeters = 3.6f,
                    headingRad = h1,
                )
            )

            val tMid = (hc.tStart + hc.tEnd) * 0.5f
            val (midX, midZ, hMid) = hc.sampleAt(tMid)
            val stationType = when {
                hw.surfaceType == RoadSurfaceType.DIRT_ROAD -> RoadStationType.PARE_E_SIGA
                idx % 3 == 0 -> RoadStationType.BALANCA
                idx % 3 == 1 -> RoadStationType.PEDAGIO
                else -> RoadStationType.PRF
            }
            list.add(
                RoadsideStation(
                    id = "chk_${hw.id}",
                    type = stationType,
                    title = "${stationType.label} (${hw.code})",
                    worldX = midX,
                    worldZ = midZ,
                    radiusMeters = 2.8f,
                    speedLimitKmh = hw.speedLimitKmh,
                    headingRad = hMid,
                )
            )

            val t2 = (hc.tStart + (hc.tEnd - hc.tStart) * 0.72f)
            val (p2x, p2z, h2) = hc.sampleAt(t2)
            val hazard = if (hw.surfaceType == RoadSurfaceType.DIRT_ROAD || idx % 2 == 0) {
                RoadStationType.BURACO
            } else {
                RoadStationType.RADAR
            }
            list.add(
                RoadsideStation(
                    id = "haz_${hw.id}",
                    type = hazard,
                    title = "${hazard.label} ${hw.code}",
                    worldX = p2x,
                    worldZ = p2z,
                    radiusMeters = 2.0f,
                    speedLimitKmh = 60,
                    headingRad = h2,
                )
            )
        }
        cityLayouts.forEach { layout ->
            val city = layout.city
            val yard = yardByCityId(city.id)
            // Doca dentro do pátio da empresa, exatamente na vaga demarcada no chão
            list.add(
                RoadsideStation(
                    id = "doca_${city.id}",
                    type = RoadStationType.DOCA,
                    title = "${yard.companyName} (${city.name}/${city.stateCode})",
                    worldX = yard.dockSpotWorldX,
                    worldZ = yard.dockSpotWorldZ,
                    radiusMeters = 2.2f,
                    headingRad = yard.facingHeadingRad,
                )
            )
            // Oficina dentro do quarteirão (-28m, -28m) alinhada com a Av. Central (lx = 0)
            val (ofX, ofZ) = layout.localToWorld(-2.2f, -28f)
            list.add(
                RoadsideStation(
                    id = "oficina_${city.id}",
                    type = RoadStationType.OFICINA,
                    title = "Oficina Diesel ${city.name}",
                    worldX = ofX,
                    worldZ = ofZ,
                    radiusMeters = 3.0f,
                    headingRad = layout.headingRad,
                )
            )
        }
        list
    }

    val stations: List<RoadsideStation>
        get() = allStations

    fun nearestCity(worldX: Float, worldZ: Float): BrazilianCity {
        var best = cities.first()
        var bestDistSq = Float.MAX_VALUE
        for (i in cities.indices) {
            val c = cities[i]
            val dx = c.worldX - worldX
            val dz = c.worldZ - worldZ
            val dSq = dx * dx + dz * dz
            if (dSq < bestDistSq) {
                bestDistSq = dSq
                best = c
            }
        }
        return best
    }

    fun stationsAround(worldX: Float, worldZ: Float, radius: Float = 45f): List<RoadsideStation> {
        val radiusSq = radius * radius
        val result = ArrayList<RoadsideStation>(8)
        for (i in allStations.indices) {
            val s = allStations[i]
            val dx = s.worldX - worldX
            val dz = s.worldZ - worldZ
            if (dx * dx + dz * dz <= radiusSq) {
                result.add(s)
            }
        }
        return result
    }

    fun nearestStationWithin(worldX: Float, worldZ: Float): RoadsideStation? {
        var best: RoadsideStation? = null
        var bestDistSq = Float.MAX_VALUE
        for (i in allStations.indices) {
            val s = allStations[i]
            val dx = s.worldX - worldX
            val dz = s.worldZ - worldZ
            val dSq = dx * dx + dz * dz
            val r = s.radiusMeters
            if (dSq <= r * r && dSq < bestDistSq) {
                bestDistSq = dSq
                best = s
            }
        }
        return best
    }

    fun nearestRoadPoint(wx: Float, wz: Float): RoadQueryResult {
        var bestResult: RoadQueryResult? = null
        var bestDist = Float.MAX_VALUE

        // 1. Verifica malha de ruas urbanas das cidades próximas
        for (i in cityLayouts.indices) {
            val layout = cityLayouts[i]
            val dx = layout.city.worldX - wx
            val dz = layout.city.worldZ - wz
            if (dx * dx + dz * dz <= 16f * 16f) {
                val res = layout.nearestStreetPoint(wx, wz)
                if (res.distanceFromCenter < bestDist) {
                    bestDist = res.distanceFromCenter
                    bestResult = res
                }
            }
        }

        // 2. Verifica segmentos exatos das rodovias curvas (entre os anéis viários das cidades)
        for (i in highwayCurves.indices) {
            val hc = highwayCurves[i]
            if (wx < hc.minX || wx > hc.maxX || wz < hc.minZ || wz > hc.maxZ) continue
            val ptsX = hc.ptsX
            val ptsZ = hc.ptsZ
            val ptsH = hc.ptsHeading
            for (k in 0 until ptsX.size - 1) {
                val ax = ptsX[k]; val az = ptsZ[k]
                val bx = ptsX[k + 1]; val bz = ptsZ[k + 1]
                val sdx = bx - ax; val sdz = bz - az
                val lenSq = sdx * sdx + sdz * sdz
                val t = if (lenSq > 1e-5f) (((wx - ax) * sdx + (wz - az) * sdz) / lenSq).coerceIn(0f, 1f) else 0f
                val px = ax + sdx * t
                val pz = az + sdz * t
                val d = hypot(wx - px, wz - pz)
                if (d < bestDist) {
                    bestDist = d
                    val h = if (lenSq > 1e-5f) atan2(sdx, sdz) else ptsH[k]
                    bestResult = RoadQueryResult(
                        segment = hc.segment,
                        distanceFromCenter = d,
                        roadX = px,
                        roadZ = pz,
                        roadHeadingRad = h,
                    )
                }
            }
        }

        return bestResult ?: RoadQueryResult(
            segment = highways.first(),
            distanceFromCenter = 999f,
            roadX = wx,
            roadZ = wz,
            roadHeadingRad = 0f,
        )
    }

    fun classifyBiome(wx: Float, wz: Float): BiomeType {
        if (wz < -420f) return BiomeType.AMAZONIA
        if (wx > 540f && wz < -50f) return BiomeType.CAATINGA
        if (wx > 380f && wz >= -50f) return BiomeType.LITORAL
        if (wz > 920f) return BiomeType.PAMPAS
        if (wx < 180f && wz in -420f..500f) return BiomeType.CERRADO
        return BiomeType.MATA_ATLANTICA
    }

    fun terrainHeight(wx: Float, wz: Float): Float {
        // Ponte Rio-Niterói sobre a Baía de Guanabara (elevada sobre nível da água 0m)
        if (wx in 425f..515f && wz in 515f..565f) {
            val bridgeSpan = sin(((wx - 430f) / 80f).coerceIn(0f, 1f) * Math.PI.toFloat())
            return 2.5f + bridgeSpan * 10f
        }
        // Serra do Rio do Rastro (SC)
        val rastro = exp(-((wx - 10f) * (wx - 10f) + (wz - 1060f) * (wz - 1060f)) / 6500f) * 46f
        // Serra das Araras (RJ)
        val araras = exp(-((wx - 380f) * (wx - 380f) + (wz - 545f) * (wz - 545f)) / 4200f) * 34f
        val biome = classifyBiome(wx, wz)
        val amp = when (biome) {
            BiomeType.MATA_ATLANTICA -> 7.5f
            BiomeType.CERRADO -> 4.0f
            BiomeType.CAATINGA -> 3.0f
            BiomeType.AMAZONIA -> 2.0f
            BiomeType.PAMPAS -> 3.5f
            BiomeType.LITORAL -> 1.8f
        }
        val waves = sin(wx * 0.035f) * cos(wz * 0.035f) * amp
        return rastro + araras + waves
    }
}

data class RoadQueryResult(
    val segment: HighwaySegment,
    val distanceFromCenter: Float,
    val roadX: Float,
    val roadZ: Float,
    val roadHeadingRad: Float,
)
