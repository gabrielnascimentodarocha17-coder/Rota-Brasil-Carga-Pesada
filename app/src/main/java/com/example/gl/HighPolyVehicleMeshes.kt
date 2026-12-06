package com.example.gl

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Fábrica pura de malhas 3D High-Poly (sem modo low-poly) para cabine interna,
 * pneus radiais 36 segmentos, rodas Alcoa 32 segmentos, carretas rodoviárias e tráfego IA.
 */
object HighPolyVehicleMeshFactory {

    fun buildCabinDashRaw(): RawMeshData {
        val mb = MeshBuilder(1400)
        // Corpo envolvente chanfrado do painel dianteiro (+X lado motorista, -X passageiro)
        mb.addBeveledBox(0f, 1.50f, 1.84f, 2.26f, 0.52f, 0.62f, 0.07f, 0.13f, 0.14f, 0.17f, aoBottom = 0.74f, aoTop = 0.99f)
        // Revestimento superior soft-touch + friso escovado horizontal
        mb.addBeveledBox(0f, 1.76f, 1.88f, 2.20f, 0.05f, 0.54f, 0.02f, 0.10f, 0.11f, 0.13f)
        mb.addBeveledBox(0f, 1.62f, 1.53f, 2.18f, 0.03f, 0.02f, 0.008f, 0.56f, 0.59f, 0.64f)
        // Capela/viseira curva suave sobre o painel de instrumentos do motorista (+X = +0.55)
        mb.addBeveledBox(0.55f, 1.81f, 1.74f, 0.68f, 0.12f, 0.34f, 0.04f, 0.10f, 0.11f, 0.13f)
        mb.addSmoothArchedRoof(0.55f, 1.86f, 1.74f, 0.64f, 0.32f, 0.075f, 8, 3, 0.11f, 0.12f, 0.14f)
        // Coifa da coluna de direção + hastes cilíndricas de seta e retarder
        mb.addBeveledBox(0.55f, 1.67f, 1.54f, 0.16f, 0.16f, 0.24f, 0.03f, 0.11f, 0.12f, 0.14f)
        mb.addSmoothCylinderSegment(0.60f, 1.73f, 1.50f, 0.012f, 0.78f, 1.75f, 1.50f, 0.010f, 10, 0.12f, 0.13f, 0.15f)
        mb.addSmoothCylinderSegment(0.50f, 1.73f, 1.50f, 0.012f, 0.34f, 1.75f, 1.50f, 0.010f, 10, 0.12f, 0.13f, 0.15f)
        // Console central com saídas de ar, botões giratórios e tela multimídia
        mb.addBeveledBox(0.06f, 1.54f, 1.66f, 0.38f, 0.44f, 0.32f, 0.04f, 0.16f, 0.18f, 0.21f)
        mb.addBeveledBox(0.06f, 1.44f, 1.49f, 0.24f, 0.16f, 0.03f, 0.01f, 0.07f, 0.09f, 0.12f)
        for (vx in floatArrayOf(-0.02f, 0.14f, 0.96f, -0.88f)) {
            mb.addBeveledBox(vx, 1.68f, 1.54f, 0.12f, 0.09f, 0.04f, 0.01f, 0.07f, 0.08f, 0.09f)
        }
        // Console inferior + coifa + alavanca cilíndrica do câmbio + manopla ergonômica + porta-copos
        mb.addBeveledBox(0.16f, 1.05f, 1.38f, 0.30f, 0.42f, 0.68f, 0.04f, 0.11f, 0.12f, 0.14f)
        mb.addTaperedBox(0.16f, 1.24f, 1.32f, 0.18f, 0.18f, 0.08f, 0.08f, 0.12f, r = 0.09f, g = 0.10f, b = 0.12f)
        mb.addSmoothCylinderSegment(0.16f, 1.24f, 1.32f, 0.018f, 0.16f, 1.56f, 1.32f, 0.015f, 12, 0.72f, 0.75f, 0.80f)
        mb.addSmoothOrganicCluster(0.16f, 1.59f, 1.32f, 0.042f, 0.048f, 0.042f, 6, 12, 3, 0f, 0.18f, 0.20f, 0.24f)
        // Pedais de freio, acelerador e embreagem chanfrados
        mb.addBeveledBox(0.46f, 1.12f, 1.64f, 0.10f, 0.12f, 0.04f, 0.01f, 0.25f, 0.27f, 0.30f)
        mb.addBeveledBox(0.32f, 1.10f, 1.64f, 0.06f, 0.15f, 0.04f, 0.01f, 0.25f, 0.27f, 0.30f)
        mb.addBeveledBox(0.62f, 1.12f, 1.64f, 0.09f, 0.12f, 0.04f, 0.01f, 0.25f, 0.27f, 0.30f)
        return mb.buildRaw()
    }

    fun buildCabinInteriorRaw(): RawMeshData {
        val mb = MeshBuilder(1600)
        // Bancos anatômicos High-Poly com abas laterais, encosto esculpido e apoio de cabeça
        for (sx in floatArrayOf(0.55f, -0.55f)) {
            mb.addBeveledBox(sx, 1.22f, 1.02f, 0.56f, 0.16f, 0.56f, 0.045f, 0.20f, 0.22f, 0.26f)
            mb.addBeveledBox(sx, 1.67f, 0.78f, 0.48f, 0.74f, 0.18f, 0.055f, 0.22f, 0.24f, 0.28f)
            mb.addBeveledBox(sx - 0.23f, 1.64f, 0.83f, 0.08f, 0.56f, 0.14f, 0.025f, 0.18f, 0.20f, 0.24f)
            mb.addBeveledBox(sx + 0.23f, 1.64f, 0.83f, 0.08f, 0.56f, 0.14f, 0.025f, 0.18f, 0.20f, 0.24f)
            mb.addBeveledBox(sx, 2.14f, 0.73f, 0.25f, 0.20f, 0.13f, 0.04f, 0.16f, 0.18f, 0.21f)
        }
        // Cama/beliche traseiro do leito com colchão e travesseiro
        mb.addBeveledBox(0f, 1.28f, 0.22f, 2.08f, 0.22f, 0.74f, 0.05f, 0.24f, 0.26f, 0.32f)
        mb.addBeveledBox(0.76f, 1.44f, 0.22f, 0.42f, 0.10f, 0.52f, 0.03f, 0.84f, 0.84f, 0.86f)
        // Forros internos das portas, grades de alto-falante, apoios de braço acolchoados e colunas B
        for (side in floatArrayOf(-1f, 1f)) {
            mb.addBeveledBox(side * 1.16f, 1.48f, 1.45f, 0.10f, 0.88f, 1.18f, 0.025f, 0.15f, 0.16f, 0.19f)
            mb.addBeveledBox(side * 1.11f, 1.24f, 1.64f, 0.03f, 0.20f, 0.22f, 0.01f, 0.08f, 0.09f, 0.11f)
            mb.addBeveledBox(side * 1.09f, 1.62f, 1.42f, 0.10f, 0.08f, 0.52f, 0.025f, 0.22f, 0.24f, 0.28f)
            mb.addBeveledBox(side * 1.12f, 2.25f, 0.78f, 0.14f, 1.45f, 0.22f, 0.03f, 0.16f, 0.17f, 0.20f)
        }
        // Teto interno e console superior com Rádio PX & tacógrafo
        mb.addBeveledBox(0f, 3.04f, 1.34f, 2.24f, 0.08f, 1.32f, 0.02f, 0.62f, 0.61f, 0.58f)
        mb.addBeveledBox(0f, 2.95f, 1.76f, 2.04f, 0.18f, 0.38f, 0.04f, 0.14f, 0.15f, 0.18f)
        mb.addBeveledBox(0.18f, 2.91f, 1.68f, 0.30f, 0.09f, 0.18f, 0.015f, 0.08f, 0.52f, 0.32f)
        // Quebra-sóis internos dobrados
        mb.addBeveledBox(0.55f, 2.85f, 1.88f, 0.72f, 0.16f, 0.04f, 0.015f, 0.46f, 0.45f, 0.43f)
        mb.addBeveledBox(-0.55f, 2.85f, 1.88f, 0.72f, 0.16f, 0.04f, 0.015f, 0.46f, 0.45f, 0.43f)
        return mb.buildRaw()
    }

    /**
     * Pneu radial High-Poly revolucionado em até 36 segmentos com flanco abaulado,
     * ombros chanfrados e sulcos longitudinais na banda de rodagem.
     */
    fun buildTireRaw(dual: Boolean, segments: Int = 36): RawMeshData {
        val offsets = if (dual) floatArrayOf(-0.20f, 0.20f) else floatArrayOf(0f)
        val halfW = if (dual) 0.155f else 0.172f
        val profileX = floatArrayOf(
            -halfW * 0.90f,
            -halfW * 1.06f,
            -halfW * 0.98f,
            -halfW * 0.80f,
            -halfW * 0.30f,
            -halfW * 0.22f,
            0f,
            halfW * 0.22f,
            halfW * 0.30f,
            halfW * 0.80f,
            halfW * 0.98f,
            halfW * 1.06f,
            halfW * 0.90f,
        )
        val profileR = floatArrayOf(
            0.275f,
            0.375f,
            0.462f,
            0.498f,
            0.503f,
            0.489f,
            0.504f,
            0.489f,
            0.503f,
            0.498f,
            0.462f,
            0.375f,
            0.275f,
        )
        val profileShades = floatArrayOf(
            0.84f, 0.94f, 0.92f, 0.88f, 0.90f, 0.72f, 0.92f, 0.72f, 0.90f, 0.88f, 0.92f, 0.94f, 0.84f,
        )
        val mb = MeshBuilder(segments * (profileX.size - 1) * 6 * offsets.size)
        for (ox in offsets) {
            mb.addLatheX(ox, profileX, profileR, segments, 0.12f, 0.125f, 0.14f, profileShades)
        }
        return mb.buildRaw()
    }

    /**
     * Roda em prato profundo Alcoa High-Poly (32 segmentos) com cubo torneado,
     * 10 furos de ventilação e 10 porcas cromadas.
     */
    fun buildRimRaw(dual: Boolean, segments: Int = 32, includeNuts: Boolean = true): RawMeshData {
        val outerX = if (dual) 0.355f else 0.165f
        val innerX = if (dual) -0.355f else -0.165f
        val dishX = outerX * 0.56f
        val innerDishX = innerX * 0.56f
        val profileX = floatArrayOf(
            innerX,
            innerX * 0.92f,
            innerDishX,
            innerDishX * 0.85f,
            dishX * 0.85f,
            dishX,
            outerX * 0.92f,
            outerX,
        )
        val profileR = floatArrayOf(
            0.280f,
            0.245f,
            0.135f,
            0.095f,
            0.095f,
            0.135f,
            0.245f,
            0.280f,
        )
        val profileShades = floatArrayOf(
            0.82f, 0.88f, 0.80f, 0.76f, 0.82f, 0.90f, 0.96f, 0.92f,
        )
        val mb = MeshBuilder(segments * (profileX.size - 1) * 6 + if (includeNuts) 560 else 140)
        mb.addLatheX(0f, profileX, profileR, segments, 0.86f, 0.89f, 0.93f, profileShades)
        mb.addSmoothCylinderSegment(innerX * 0.96f, 0f, 0f, 0.105f, outerX * 0.98f, 0f, 0f, 0.105f, 20, 0.72f, 0.75f, 0.80f, capStart = true, capEnd = true)
        if (includeNuts) {
            val twoPi = 2f * PI.toFloat()
            val nutX = outerX * 0.68f
            for (n in 0 until 10) {
                val a = (n.toFloat() / 10f) * twoPi
                val ny = cos(a) * 0.185f
                val nz = sin(a) * 0.185f
                mb.addSmoothCylinderSegment(nutX - 0.03f, ny, nz, 0.017f, nutX + 0.045f, ny, nz, 0.015f, 8, 0.92f, 0.94f, 0.97f, capEnd = true)
                val va = a + (twoPi / 20f)
                val vy = cos(va) * 0.228f
                val vz = sin(va) * 0.228f
                mb.addSmoothCylinderSegment(outerX * 0.74f, vy, vz, 0.022f, outerX * 0.86f, vy, vz, 0.022f, 8, 0.07f, 0.08f, 0.10f, capEnd = true)
            }
        }
        return mb.buildRaw()
    }

    // ---- CARRETAS HIGH-POLY NORMALIZADAS EM COMPRIMENTO Z = [-0.5 .. +0.5] ----

    fun buildTrailerBauBodyRaw(): RawMeshData {
        val mb = MeshBuilder(960)
        mb.addBeveledBox(0f, 2.28f, 0f, 2.48f, 2.52f, 1.0f, 0.06f, 0.94f, 0.95f, 0.97f)
        mb.addSmoothArchedRoof(0f, 3.53f, 0f, 2.42f, 0.99f, 0.14f, 8, 4, 0.89f, 0.91f, 0.94f)
        // Unidade termoking frigorífica dianteira esculpida
        mb.addBeveledBox(0f, 2.92f, 0.525f, 1.38f, 0.92f, 0.09f, 0.03f, 0.92f, 0.94f, 0.96f)
        mb.addBeveledBox(0f, 2.92f, 0.57f, 0.82f, 0.52f, 0.03f, 0.01f, 0.14f, 0.16f, 0.19f)
        return mb.buildRaw()
    }

    fun buildTrailerBauTrimRaw(): RawMeshData {
        val mb = MeshBuilder(900)
        mb.addBeveledBox(0f, 0.94f, 0f, 2.22f, 0.22f, 0.97f, 0.03f, 0.16f, 0.18f, 0.20f)
        mb.addBeveledBox(0f, 0.54f, -0.495f, 2.28f, 0.16f, 0.04f, 0.015f, 0.82f, 0.84f, 0.86f)
        for (i in -5..5) {
            val z = i * 0.088f
            mb.addBeveledBox(-1.25f, 2.28f, z, 0.04f, 2.42f, 0.012f, 0.005f, 0.83f, 0.85f, 0.88f)
            mb.addBeveledBox(1.25f, 2.28f, z, 0.04f, 2.42f, 0.012f, 0.005f, 0.83f, 0.85f, 0.88f)
        }
        // Longarinas e sapatas de apoio + protetores laterais + barras traseiras de trava
        for (side in floatArrayOf(-1f, 1f)) {
            mb.addBeveledBox(side * 1.18f, 0.62f, 0.06f, 0.06f, 0.24f, 0.44f, 0.015f, 0.78f, 0.80f, 0.83f)
            mb.addBeveledBox(side * 0.78f, 0.55f, 0.34f, 0.14f, 0.72f, 0.03f, 0.01f, 0.14f, 0.15f, 0.17f)
        }
        mb.addSmoothCylinderSegment(-0.44f, 1.10f, -0.508f, 0.025f, -0.44f, 3.44f, -0.508f, 0.025f, 12, 0.58f, 0.60f, 0.64f)
        mb.addSmoothCylinderSegment(0.44f, 1.10f, -0.508f, 0.025f, 0.44f, 3.44f, -0.508f, 0.025f, 12, 0.58f, 0.60f, 0.64f)
        return mb.buildRaw()
    }

    fun buildTrailerGraneleiroBodyRaw(): RawMeshData {
        val mb = MeshBuilder(900)
        mb.addBeveledBox(0f, 1.85f, 0f, 2.46f, 1.54f, 1.0f, 0.05f, 0.84f, 0.23f, 0.17f)
        for (i in -5..5) {
            val z = i * 0.092f
            mb.addBeveledBox(-1.25f, 1.86f, z, 0.06f, 1.58f, 0.014f, 0.005f, 0.16f, 0.18f, 0.20f)
            mb.addBeveledBox(1.25f, 1.86f, z, 0.06f, 1.58f, 0.014f, 0.005f, 0.16f, 0.18f, 0.20f)
        }
        mb.addBeveledBox(0f, 2.66f, 0f, 2.50f, 0.12f, 1.01f, 0.025f, 0.64f, 0.42f, 0.22f)
        mb.addBeveledBox(0f, 0.92f, 0f, 2.12f, 0.20f, 0.96f, 0.025f, 0.14f, 0.16f, 0.18f)
        return mb.buildRaw()
    }

    fun buildTrailerGraneleiroTarpRaw(): RawMeshData {
        val mb = MeshBuilder(960)
        mb.addSmoothArchedRoof(
            cx = 0f, baseY = 2.71f, cz = 0f,
            width = 2.50f, length = 1.01f, archHeight = 0.52f,
            stepsX = 10, stepsZ = 8,
            r = 0.12f, g = 0.44f, b = 0.24f,
            aoEdge = 0.84f, aoTop = 1.05f,
        )
        for (i in -4..4) {
            mb.addSmoothArchedRoof(
                cx = 0f, baseY = 2.725f, cz = i * 0.11f,
                width = 2.52f, length = 0.014f, archHeight = 0.52f,
                stepsX = 10, stepsZ = 1,
                r = 0.15f, g = 0.16f, b = 0.18f,
                aoEdge = 0.88f, aoTop = 1.0f,
            )
        }
        return mb.buildRaw()
    }

    fun buildTrailerTanqueBodyRaw(): RawMeshData {
        val segments = 36
        val profileZ = floatArrayOf(-0.545f, -0.535f, -0.518f, -0.494f, 0.494f, 0.518f, 0.535f, 0.545f)
        val profileRx = floatArrayOf(0.0f, 0.58f, 0.96f, 1.18f, 1.18f, 0.96f, 0.58f, 0.0f)
        val profileRy = floatArrayOf(0.0f, 0.52f, 0.86f, 1.06f, 1.06f, 0.86f, 0.52f, 0.0f)
        val shades = floatArrayOf(0.82f, 0.86f, 0.92f, 0.98f, 0.98f, 0.93f, 0.87f, 0.84f)
        val mb = MeshBuilder(segments * (profileZ.size - 1) * 6)
        mb.addLatheZ(2.14f, profileZ, profileRx, profileRy, segments, 0.90f, 0.92f, 0.96f, shades)
        return mb.buildRaw()
    }

    fun buildTrailerTanqueTrimRaw(): RawMeshData {
        val mb = MeshBuilder(820)
        mb.addBeveledBox(0f, 3.22f, 0f, 0.72f, 0.08f, 0.78f, 0.02f, 0.24f, 0.26f, 0.30f)
        for (zOff in floatArrayOf(-0.24f, 0f, 0.24f)) {
            mb.addSmoothCylinderSegment(0f, 3.20f, zOff, 0.22f, 0f, 3.38f, zOff, 0.19f, 24, 0.74f, 0.77f, 0.80f, capEnd = true)
        }
        for (zBand in floatArrayOf(-0.34f, 0f, 0.34f)) {
            mb.addBeveledBox(0f, 1.12f, zBand, 2.38f, 0.16f, 0.03f, 0.01f, 0.16f, 0.18f, 0.20f)
        }
        mb.addSmoothCylinderSegment(-0.22f, 1.26f, -0.52f, 0.025f, -0.22f, 3.22f, -0.52f, 0.025f, 12, 0.78f, 0.80f, 0.84f)
        mb.addSmoothCylinderSegment(0.22f, 1.26f, -0.52f, 0.025f, 0.22f, 3.22f, -0.52f, 0.025f, 12, 0.78f, 0.80f, 0.84f)
        for (step in 0..5) {
            val sy = 1.45f + step * 0.30f
            mb.addSmoothCylinderSegment(-0.22f, sy, -0.52f, 0.018f, 0.22f, sy, -0.52f, 0.018f, 10, 0.78f, 0.80f, 0.84f)
        }
        return mb.buildRaw()
    }

    fun buildTrailerPranchaDeckRaw(): RawMeshData {
        val mb = MeshBuilder(420)
        mb.addBeveledBox(0f, 1.10f, 0f, 2.58f, 0.30f, 1.0f, 0.04f, 0.38f, 0.32f, 0.16f)
        mb.addBeveledBox(0f, 1.44f, 0.42f, 2.44f, 0.40f, 0.15f, 0.03f, 0.22f, 0.24f, 0.27f)
        for (tx in floatArrayOf(-0.85f, 0f, 0.85f)) {
            mb.addBeveledBox(tx, 1.26f, -0.05f, 0.56f, 0.05f, 0.76f, 0.01f, 0.54f, 0.38f, 0.20f)
        }
        mb.addBeveledBox(-0.75f, 1.65f, -0.49f, 0.60f, 0.94f, 0.08f, 0.02f, 0.86f, 0.52f, 0.08f)
        mb.addBeveledBox(0.75f, 1.65f, -0.49f, 0.60f, 0.94f, 0.08f, 0.02f, 0.86f, 0.52f, 0.08f)
        return mb.buildRaw()
    }

    fun buildExcavatorYellowRaw(): RawMeshData {
        val mb = MeshBuilder(760)
        mb.addBeveledBox(0f, 2.18f, -0.35f, 2.14f, 0.92f, 2.42f, 0.10f, 0.96f, 0.70f, 0.06f)
        mb.addBeveledBox(0f, 2.18f, -1.66f, 2.10f, 0.82f, 0.52f, 0.16f, 0.92f, 0.66f, 0.05f)
        mb.addBeveledBox(0.55f, 3.16f, -0.05f, 0.94f, 1.18f, 1.32f, 0.08f, 0.96f, 0.72f, 0.08f)
        mb.addSmoothCylinderSegment(-0.35f, 2.28f, 0.25f, 0.20f, -0.35f, 2.86f, 2.25f, 0.16f, 14, 0.94f, 0.68f, 0.06f)
        mb.addSmoothCylinderSegment(-0.35f, 2.86f, 2.25f, 0.15f, -0.35f, 1.72f, 2.55f, 0.12f, 14, 0.94f, 0.68f, 0.06f)
        return mb.buildRaw()
    }

    fun buildExcavatorDarkRaw(): RawMeshData {
        val mb = MeshBuilder(600)
        for (side in floatArrayOf(-0.88f, 0.88f)) {
            mb.addBeveledBox(side, 1.48f, -0.35f, 0.54f, 0.46f, 3.45f, 0.09f, 0.14f, 0.15f, 0.17f)
            mb.addSmoothCylinderSegment(side - 0.24f, 1.48f, 1.35f, 0.25f, side + 0.24f, 1.48f, 1.35f, 0.25f, 18, 0.16f, 0.17f, 0.19f, capStart = true, capEnd = true)
            mb.addSmoothCylinderSegment(side - 0.24f, 1.48f, -2.05f, 0.25f, side + 0.24f, 1.48f, -2.05f, 0.25f, 18, 0.16f, 0.17f, 0.19f, capStart = true, capEnd = true)
        }
        mb.addSmoothCylinderSegment(-0.35f, 2.02f, 0.45f, 0.055f, -0.35f, 2.58f, 1.45f, 0.045f, 12, 0.82f, 0.86f, 0.90f)
        mb.addBeveledBox(0.55f, 3.12f, 0.64f, 0.82f, 0.90f, 0.07f, 0.02f, 0.13f, 0.21f, 0.29f)
        mb.addBeveledBox(-0.35f, 1.56f, 2.68f, 0.72f, 0.54f, 0.66f, 0.07f, 0.18f, 0.20f, 0.22f)
        return mb.buildRaw()
    }

    fun buildCegonhaRackRaw(): RawMeshData {
        val mb = MeshBuilder(560)
        for (side in floatArrayOf(-1.16f, 1.16f)) {
            mb.addBeveledBox(side, 1.25f, 0f, 0.12f, 0.22f, 0.96f, 0.02f, 0.86f, 0.32f, 0.12f)
            mb.addBeveledBox(side, 2.86f, 0f, 0.12f, 0.20f, 0.96f, 0.02f, 0.86f, 0.32f, 0.12f)
            for (p in -2..2) {
                mb.addBeveledBox(side, 2.06f, p * 0.21f, 0.12f, 1.80f, 0.03f, 0.01f, 0.82f, 0.28f, 0.10f)
            }
        }
        mb.addBeveledBox(0f, 2.74f, 0f, 2.38f, 0.12f, 0.94f, 0.02f, 0.26f, 0.28f, 0.31f)
        mb.addBeveledBox(0f, 1.18f, 0f, 2.32f, 0.12f, 0.94f, 0.02f, 0.26f, 0.28f, 0.31f)
        return mb.buildRaw()
    }

    // ---- TRÁFEGO IA HIGH-POLY ----

    fun buildAiCarBodyRaw(): RawMeshData {
        val mb = MeshBuilder(1200)
        // Carroceria inferior esculpida com capô e porta-malas chanfrados
        mb.addBeveledBox(0f, 0.56f, 0f, 1.82f, 0.52f, 4.30f, 0.10f, 0.97f, 0.97f, 0.98f, aoBottom = 0.76f, aoTop = 1.0f)
        // Capô dianteiro com caimento aerodinâmico
        mb.addSmoothArchedRoof(0f, 0.81f, 1.38f, 1.56f, 1.42f, 0.08f, 8, 4, 0.98f, 0.98f, 0.99f)
        // Cabine/teto afunilado com arcos suaves + coluna C
        mb.addTaperedBox(
            cx = 0f, baseY = 0.82f, cz = -0.22f,
            botSx = 1.66f, botSz = 2.38f,
            topSx = 1.36f, topSz = 1.52f,
            height = 0.54f, topShiftZ = -0.14f,
            r = 1.0f, g = 1.0f, b = 1.0f,
            aoBottom = 0.92f, aoTop = 1.0f,
        )
        mb.addSmoothArchedRoof(0f, 1.35f, -0.36f, 1.34f, 1.50f, 0.08f, 8, 4, 1.0f, 1.0f, 1.0f)
        // Arcos de roda, grade frontal, para-choques e retrovisores
        for (side in floatArrayOf(-1f, 1f)) {
            mb.addSmoothArchedRoof(side * 0.88f, 0.52f, 1.35f, 0.18f, 0.72f, 0.08f, 4, 3, 0.90f, 0.90f, 0.92f)
            mb.addSmoothArchedRoof(side * 0.88f, 0.52f, -1.35f, 0.18f, 0.72f, 0.08f, 4, 3, 0.90f, 0.90f, 0.92f)
            mb.addBeveledBox(side * 0.93f, 0.92f, 0.62f, 0.16f, 0.10f, 0.12f, 0.025f, 0.16f, 0.18f, 0.20f)
        }
        mb.addBeveledBox(0f, 0.56f, 2.13f, 0.94f, 0.22f, 0.08f, 0.025f, 0.12f, 0.13f, 0.15f)
        mb.addBeveledBox(0f, 0.34f, 2.12f, 1.80f, 0.22f, 0.18f, 0.05f, 0.18f, 0.19f, 0.21f)
        mb.addBeveledBox(0f, 0.36f, -2.12f, 1.80f, 0.24f, 0.18f, 0.05f, 0.18f, 0.19f, 0.21f)
        return mb.buildRaw()
    }

    fun buildAiCarGlassRaw(): RawMeshData {
        val mb = MeshBuilder(240)
        mb.addTaperedBox(0f, 0.86f, 0.84f, 1.50f, 0.08f, 1.28f, 0.08f, 0.49f, topShiftZ = -0.34f, r = 0.11f, g = 0.19f, b = 0.28f)
        mb.addTaperedBox(0f, 0.86f, -1.32f, 1.46f, 0.08f, 1.26f, 0.08f, 0.47f, topShiftZ = 0.26f, r = 0.11f, g = 0.19f, b = 0.28f)
        for (side in floatArrayOf(-1f, 1f)) {
            mb.addTaperedBox(side * 0.78f, 0.88f, -0.24f, 0.06f, 1.88f, 0.06f, 1.36f, 0.43f, topShiftX = -side * 0.09f, r = 0.12f, g = 0.20f, b = 0.29f)
        }
        return mb.buildRaw()
    }

    fun buildAiBusBodyRaw(): RawMeshData {
        val mb = MeshBuilder(1100)
        mb.addBeveledBox(0f, 1.80f, 0f, 2.52f, 2.74f, 10.6f, 0.16f, 0.96f, 0.96f, 0.97f, aoBottom = 0.78f, aoTop = 1.0f)
        mb.addSmoothArchedRoof(0f, 3.15f, -0.08f, 2.24f, 10.2f, 0.22f, 10, 5, 0.94f, 0.95f, 0.98f)
        mb.addBeveledBox(0f, 3.45f, -0.55f, 1.48f, 0.24f, 3.25f, 0.07f, 0.86f, 0.88f, 0.91f)
        mb.addBeveledBox(0f, 0.56f, 5.26f, 2.46f, 0.34f, 0.18f, 0.06f, 0.18f, 0.20f, 0.23f)
        mb.addBeveledBox(0f, 1.15f, 5.25f, 1.56f, 0.30f, 0.08f, 0.03f, 0.12f, 0.14f, 0.17f)
        for (side in floatArrayOf(-1f, 1f)) {
            mb.addSmoothArchedRoof(side * 1.24f, 0.86f, 3.3f, 0.18f, 1.06f, 0.12f, 4, 3, 0.16f, 0.17f, 0.19f)
            mb.addSmoothArchedRoof(side * 1.24f, 0.86f, -3.2f, 0.18f, 1.06f, 0.12f, 4, 3, 0.16f, 0.17f, 0.19f)
        }
        return mb.buildRaw()
    }

    fun buildAiBusGlassRaw(): RawMeshData {
        val mb = MeshBuilder(240)
        mb.addTaperedBox(0f, 1.62f, 5.14f, 2.28f, 0.08f, 2.18f, 0.08f, 1.28f, topShiftZ = -0.14f, r = 0.11f, g = 0.18f, b = 0.27f)
        mb.addBeveledBox(0f, 2.24f, -0.22f, 2.54f, 0.96f, 8.85f, 0.025f, 0.11f, 0.18f, 0.27f)
        return mb.buildRaw()
    }

    fun buildAiTruckCabRaw(): RawMeshData {
        val mb = MeshBuilder(760)
        mb.addBeveledBox(0f, 1.56f, 2.15f, 2.34f, 2.02f, 2.14f, 0.12f, 0.96f, 0.96f, 0.97f)
        mb.addSmoothArchedRoof(0f, 2.56f, 2.05f, 2.08f, 1.76f, 0.22f, 8, 4, 0.92f, 0.93f, 0.94f)
        mb.addBeveledBox(0f, 0.66f, 3.17f, 2.36f, 0.32f, 0.24f, 0.06f, 0.16f, 0.18f, 0.20f)
        mb.addBeveledBox(0f, 1.38f, 3.21f, 1.66f, 0.72f, 0.08f, 0.03f, 0.10f, 0.12f, 0.14f)
        mb.addBeveledBox(0f, 2.20f, 3.20f, 2.10f, 0.72f, 0.08f, 0.03f, 0.11f, 0.19f, 0.28f)
        return mb.buildRaw()
    }

    fun buildAiTruckBoxRaw(): RawMeshData {
        val mb = MeshBuilder(640)
        mb.addBeveledBox(0f, 2.02f, -1.35f, 2.44f, 2.28f, 5.08f, 0.07f, 0.92f, 0.93f, 0.95f)
        mb.addSmoothArchedRoof(0f, 3.15f, -1.35f, 2.34f, 4.98f, 0.12f, 8, 4, 0.88f, 0.90f, 0.93f)
        mb.addBeveledBox(0f, 0.72f, -1.35f, 2.14f, 0.34f, 4.95f, 0.03f, 0.16f, 0.18f, 0.20f)
        for (k in -3..3) {
            val zOff = -1.35f + k * 0.68f
            mb.addBeveledBox(-1.23f, 2.02f, zOff, 0.04f, 2.16f, 0.07f, 0.01f, 0.84f, 0.86f, 0.89f)
            mb.addBeveledBox(1.23f, 2.02f, zOff, 0.04f, 2.16f, 0.07f, 0.01f, 0.84f, 0.86f, 0.89f)
        }
        return mb.buildRaw()
    }
}

/**
 * Conjunto High-Poly residente na GPU para rodas (36 segs / 32 segs Alcoa),
 * interior completo do cockpit, carretas e tráfego rodoviário IA.
 */
class HighPolyVehicleMeshes {
    val cabinDash: MeshBuffer = HighPolyVehicleMeshFactory.buildCabinDashRaw().upload()
    val cabinInterior: MeshBuffer = HighPolyVehicleMeshFactory.buildCabinInteriorRaw().upload()

    val tireSingle: MeshBuffer = HighPolyVehicleMeshFactory.buildTireRaw(dual = false, segments = 36).upload()
    val rimSingle: MeshBuffer = HighPolyVehicleMeshFactory.buildRimRaw(dual = false, segments = 32, includeNuts = true).upload()
    val tireDual: MeshBuffer = HighPolyVehicleMeshFactory.buildTireRaw(dual = true, segments = 36).upload()
    val rimDual: MeshBuffer = HighPolyVehicleMeshFactory.buildRimRaw(dual = true, segments = 32, includeNuts = true).upload()
    val aiTireSingle: MeshBuffer = HighPolyVehicleMeshFactory.buildTireRaw(dual = false, segments = 24).upload()
    val aiRimSingle: MeshBuffer = HighPolyVehicleMeshFactory.buildRimRaw(dual = false, segments = 20, includeNuts = true).upload()

    val trailerBauBody: MeshBuffer = HighPolyVehicleMeshFactory.buildTrailerBauBodyRaw().upload()
    val trailerBauTrim: MeshBuffer = HighPolyVehicleMeshFactory.buildTrailerBauTrimRaw().upload()
    val trailerGraneleiroBody: MeshBuffer = HighPolyVehicleMeshFactory.buildTrailerGraneleiroBodyRaw().upload()
    val trailerGraneleiroTarp: MeshBuffer = HighPolyVehicleMeshFactory.buildTrailerGraneleiroTarpRaw().upload()
    val trailerTanqueBody: MeshBuffer = HighPolyVehicleMeshFactory.buildTrailerTanqueBodyRaw().upload()
    val trailerTanqueTrim: MeshBuffer = HighPolyVehicleMeshFactory.buildTrailerTanqueTrimRaw().upload()
    val trailerPranchaDeck: MeshBuffer = HighPolyVehicleMeshFactory.buildTrailerPranchaDeckRaw().upload()
    val excavatorYellow: MeshBuffer = HighPolyVehicleMeshFactory.buildExcavatorYellowRaw().upload()
    val excavatorDark: MeshBuffer = HighPolyVehicleMeshFactory.buildExcavatorDarkRaw().upload()
    val trailerCegonhaRack: MeshBuffer = HighPolyVehicleMeshFactory.buildCegonhaRackRaw().upload()

    val aiCarBody: MeshBuffer = HighPolyVehicleMeshFactory.buildAiCarBodyRaw().upload()
    val aiCarGlass: MeshBuffer = HighPolyVehicleMeshFactory.buildAiCarGlassRaw().upload()
    val aiBusBody: MeshBuffer = HighPolyVehicleMeshFactory.buildAiBusBodyRaw().upload()
    val aiBusGlass: MeshBuffer = HighPolyVehicleMeshFactory.buildAiBusGlassRaw().upload()
    val aiTruckCab: MeshBuffer = HighPolyVehicleMeshFactory.buildAiTruckCabRaw().upload()
    val aiTruckBox: MeshBuffer = HighPolyVehicleMeshFactory.buildAiTruckBoxRaw().upload()

    fun release() {
        cabinDash.release()
        cabinInterior.release()
        tireSingle.release()
        rimSingle.release()
        tireDual.release()
        rimDual.release()
        aiTireSingle.release()
        aiRimSingle.release()
        trailerBauBody.release()
        trailerBauTrim.release()
        trailerGraneleiroBody.release()
        trailerGraneleiroTarp.release()
        trailerTanqueBody.release()
        trailerTanqueTrim.release()
        trailerPranchaDeck.release()
        excavatorYellow.release()
        excavatorDark.release()
        trailerCegonhaRack.release()
        aiCarBody.release()
        aiCarGlass.release()
        aiBusBody.release()
        aiBusGlass.release()
        aiTruckCab.release()
        aiTruckBox.release()
    }
}
