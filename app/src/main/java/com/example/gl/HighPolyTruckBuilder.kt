package com.example.gl

import com.example.sim.TruckCategory
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Coordenadas exatas de ancoragem para faróis, retrovisores, tanques, escapes,
 * quebra-mato, eixos, quinta roda e interior conforme a categoria do caminhão.
 */
data class TruckRigSpec(
    val isLongNose: Boolean,
    val bodyScale: Float,
    val frontBumperZ: Float,
    val rearLightZ: Float,
    val headlightX: Float,
    val headlightY: Float,
    val headlightZ: Float,
    val turnSignalFrontX: Float,
    val turnSignalFrontY: Float,
    val turnSignalFrontZ: Float,
    val mirrorX: Float,
    val mirrorArmX: Float,
    val mirrorY: Float,
    val mirrorZ: Float,
    val roofMarkerY: Float,
    val roofMarkerZ: Float,
    val auxLightY: Float,
    val auxLightZ: Float,
    val curtainY: Float,
    val curtainZ: Float,
    val tankX: Float,
    val tankZ: Float,
    val tankLen: Float,
    val exhaustX: Float,
    val exhaustZ: Float,
    val bullbarZ: Float,
    val antennaX: Float,
    val antennaZ: Float,
    val wheelRadiusScale: Float,
    val wheelY: Float,
    val frontAxleZ: Float,
    val rearAxle1Z: Float,
    val rearAxle2Z: Float?,
    val fifthWheelZ: Float?,
    val cargoBoxScaleZ: Float,
    val cargoBoxShiftZ: Float,
)

/**
 * Construtor High-Poly multi-peças para caminhões brasileiros:
 * - Cabover moderno Euro/BR (Scania R/S, Volvo FH, Toco, 3/4 e Truck 6x2)
 * - Bicudo Pesado 6x4 clássico com capô longo esculpido e grade cromada vertical
 * - Chassis detalhados com Quinta Roda, Arla 32, cardã, diferencial e bolsas pneumáticas
 * - Freios a disco ventilados + pinça e conjunto Rodoar 3D nas rodas
 */
object HighPolyTruckBuilder {

    fun rigSpec(category: TruckCategory): TruckRigSpec = when (category) {
        TruckCategory.TRES_QUARTOS -> TruckRigSpec(
            isLongNose = false,
            bodyScale = 0.94f,
            frontBumperZ = 2.72f,
            rearLightZ = -3.48f,
            headlightX = 0.86f,
            headlightY = 0.76f,
            headlightZ = 2.71f,
            turnSignalFrontX = 1.07f,
            turnSignalFrontY = 0.78f,
            turnSignalFrontZ = 2.66f,
            mirrorX = 1.32f,
            mirrorArmX = 1.18f,
            mirrorY = 2.26f,
            mirrorZ = 1.90f,
            roofMarkerY = 2.94f,
            roofMarkerZ = 2.18f,
            auxLightY = 3.12f,
            auxLightZ = 1.88f,
            curtainY = 2.48f,
            curtainZ = 2.24f,
            tankX = 0.94f,
            tankZ = -0.35f,
            tankLen = 1.15f,
            exhaustX = 1.08f,
            exhaustZ = 0.16f,
            bullbarZ = 2.86f,
            antennaX = 1.24f,
            antennaZ = 1.86f,
            wheelRadiusScale = 0.86f,
            wheelY = 0.43f,
            frontAxleZ = 1.62f,
            rearAxle1Z = -1.68f,
            rearAxle2Z = null,
            fifthWheelZ = null,
            cargoBoxScaleZ = 0.84f,
            cargoBoxShiftZ = 0.24f,
        )
        TruckCategory.TOCO -> TruckRigSpec(
            isLongNose = false,
            bodyScale = 1.0f,
            frontBumperZ = 2.88f,
            rearLightZ = -4.16f,
            headlightX = 0.92f,
            headlightY = 0.80f,
            headlightZ = 2.87f,
            turnSignalFrontX = 1.14f,
            turnSignalFrontY = 0.82f,
            turnSignalFrontZ = 2.82f,
            mirrorX = 1.38f,
            mirrorArmX = 1.24f,
            mirrorY = 2.40f,
            mirrorZ = 2.02f,
            roofMarkerY = 3.12f,
            roofMarkerZ = 2.34f,
            auxLightY = 3.32f,
            auxLightZ = 2.02f,
            curtainY = 2.62f,
            curtainZ = 2.38f,
            tankX = 1.02f,
            tankZ = -0.32f,
            tankLen = 1.45f,
            exhaustX = 1.16f,
            exhaustZ = 0.18f,
            bullbarZ = 3.04f,
            antennaX = 1.32f,
            antennaZ = 1.98f,
            wheelRadiusScale = 0.96f,
            wheelY = 0.48f,
            frontAxleZ = 1.78f,
            rearAxle1Z = -1.85f,
            rearAxle2Z = null,
            fifthWheelZ = null,
            cargoBoxScaleZ = 1.0f,
            cargoBoxShiftZ = 0f,
        )
        TruckCategory.TRUCK -> TruckRigSpec(
            isLongNose = false,
            bodyScale = 1.0f,
            frontBumperZ = 2.88f,
            rearLightZ = -4.46f,
            headlightX = 0.92f,
            headlightY = 0.80f,
            headlightZ = 2.87f,
            turnSignalFrontX = 1.14f,
            turnSignalFrontY = 0.82f,
            turnSignalFrontZ = 2.82f,
            mirrorX = 1.38f,
            mirrorArmX = 1.24f,
            mirrorY = 2.40f,
            mirrorZ = 2.02f,
            roofMarkerY = 3.12f,
            roofMarkerZ = 2.34f,
            auxLightY = 3.32f,
            auxLightZ = 2.02f,
            curtainY = 2.62f,
            curtainZ = 2.38f,
            tankX = 1.02f,
            tankZ = -0.22f,
            tankLen = 1.55f,
            exhaustX = 1.16f,
            exhaustZ = 0.18f,
            bullbarZ = 3.04f,
            antennaX = 1.32f,
            antennaZ = 1.98f,
            wheelRadiusScale = 0.96f,
            wheelY = 0.48f,
            frontAxleZ = 1.78f,
            rearAxle1Z = -1.65f,
            rearAxle2Z = -2.80f,
            fifthWheelZ = null,
            cargoBoxScaleZ = 1.10f,
            cargoBoxShiftZ = -0.18f,
        )
        TruckCategory.CAVALO_4X2 -> TruckRigSpec(
            isLongNose = false,
            bodyScale = 1.0f,
            frontBumperZ = 2.88f,
            rearLightZ = -3.45f,
            headlightX = 0.92f,
            headlightY = 0.80f,
            headlightZ = 2.87f,
            turnSignalFrontX = 1.14f,
            turnSignalFrontY = 0.82f,
            turnSignalFrontZ = 2.82f,
            mirrorX = 1.38f,
            mirrorArmX = 1.24f,
            mirrorY = 2.40f,
            mirrorZ = 2.02f,
            roofMarkerY = 3.12f,
            roofMarkerZ = 2.34f,
            auxLightY = 3.32f,
            auxLightZ = 2.02f,
            curtainY = 2.62f,
            curtainZ = 2.38f,
            tankX = 1.02f,
            tankZ = -0.45f,
            tankLen = 1.55f,
            exhaustX = 1.16f,
            exhaustZ = 0.18f,
            bullbarZ = 3.04f,
            antennaX = 1.32f,
            antennaZ = 1.98f,
            wheelRadiusScale = 0.96f,
            wheelY = 0.48f,
            frontAxleZ = 1.78f,
            rearAxle1Z = -1.92f,
            rearAxle2Z = null,
            fifthWheelZ = -1.92f,
            cargoBoxScaleZ = 1f,
            cargoBoxShiftZ = 0f,
        )
        TruckCategory.CAVALO_6X4 -> TruckRigSpec(
            isLongNose = true,
            bodyScale = 1.0f,
            frontBumperZ = 3.52f,
            rearLightZ = -3.95f,
            headlightX = 1.04f,
            headlightY = 1.08f,
            headlightZ = 3.34f,
            turnSignalFrontX = 1.06f,
            turnSignalFrontY = 1.36f,
            turnSignalFrontZ = 3.18f,
            mirrorX = 1.38f,
            mirrorArmX = 1.24f,
            mirrorY = 2.36f,
            mirrorZ = 1.96f,
            roofMarkerY = 2.94f,
            roofMarkerZ = 1.74f,
            auxLightY = 3.16f,
            auxLightZ = 1.38f,
            curtainY = 2.58f,
            curtainZ = 1.82f,
            tankX = 1.04f,
            tankZ = -0.15f,
            tankLen = 1.72f,
            exhaustX = 1.18f,
            exhaustZ = -0.35f,
            bullbarZ = 3.68f,
            antennaX = 1.32f,
            antennaZ = 1.94f,
            wheelRadiusScale = 0.96f,
            wheelY = 0.48f,
            frontAxleZ = 2.38f,
            rearAxle1Z = -1.65f,
            rearAxle2Z = -2.85f,
            fifthWheelZ = -2.25f,
            cargoBoxScaleZ = 1f,
            cargoBoxShiftZ = 0f,
        )
    }

    // ---- CABOVER MODERNO HIGH-POLY (EURO / BR) ----

    fun buildCaboverShellRaw(): RawMeshData {
        val mb = MeshBuilder(2400)
        // Base inferior da cabine chanfrada com vincos de porta e frente esculpida
        mb.addBeveledBox(0f, 1.44f, 1.54f, 2.44f, 0.98f, 2.48f, 0.12f, 0.97f, 0.97f, 0.98f, aoBottom = 0.78f, aoTop = 0.99f)
        // Painel frontal inferior levemente projetado (nariz aerodinâmico Scania/Volvo)
        mb.addTaperedBox(0f, 0.96f, 2.74f, 2.34f, 0.20f, 2.26f, 0.14f, 0.90f, topShiftZ = -0.05f, r = 0.96f, g = 0.96f, b = 0.97f, aoBottom = 0.85f, aoTop = 0.99f)
        // Parte superior inclinada da cabine (área do para-brisa panorâmico)
        mb.addTaperedBox(0f, 1.90f, 1.50f, 2.42f, 2.36f, 2.22f, 2.02f, 0.96f, topShiftZ = -0.18f, r = 1.0f, g = 1.0f, b = 1.0f, aoBottom = 0.94f, aoTop = 1.0f)

        // Teto alto (Globetrotter / Streamline) + domo arqueado suave
        mb.addBeveledBox(0f, 2.98f, 1.24f, 2.18f, 0.28f, 1.88f, 0.12f, 1.0f, 1.0f, 1.0f, aoBottom = 0.93f, aoTop = 1.01f)
        mb.addSmoothArchedRoof(0f, 3.10f, 1.24f, 2.00f, 1.72f, 0.18f, 8, 4, 1.0f, 1.0f, 1.0f, aoEdge = 0.94f, aoTop = 1.03f)

        // Aerofólio traseiro de teto + abas laterais aerodinâmicas do leito
        mb.addTaperedBox(0f, 3.00f, 0.56f, 2.22f, 0.78f, 2.06f, 0.42f, 0.42f, topShiftZ = -0.14f, r = 0.94f, g = 0.94f, b = 0.95f, aoBottom = 0.88f, aoTop = 1.0f)
        for (side in floatArrayOf(-1f, 1f)) {
            // Defletores atrás do leito
            mb.addBeveledBox(side * 1.15f, 2.10f, 0.26f, 0.14f, 1.62f, 0.48f, 0.05f, 0.93f, 0.93f, 0.94f)
            // Saias laterais da cabine com recorte do degrau
            mb.addBeveledBox(side * 1.18f, 0.78f, 0.76f, 0.14f, 0.44f, 0.88f, 0.04f, 0.90f, 0.90f, 0.91f)
            // Caixas de roda dianteiras arqueadas em 3 segmentos
            mb.addBeveledBox(side * 1.18f, 1.06f, 1.78f, 0.30f, 0.15f, 0.68f, 0.05f, 0.90f, 0.90f, 0.91f)
            mb.addRotatedBeveledBox(side * 1.18f, 0.94f, 2.22f, 0.30f, 0.14f, 0.44f, 0.04f, 0f, 0.88f, 0.88f, 0.89f)
            mb.addRotatedBeveledBox(side * 1.18f, 0.94f, 1.34f, 0.30f, 0.14f, 0.44f, 0.04f, 0f, 0.88f, 0.88f, 0.89f)
            // Defletores de quina frontais (air curtains)
            mb.addBeveledBox(side * 1.17f, 1.54f, 2.66f, 0.16f, 0.74f, 0.20f, 0.05f, 0.94f, 0.94f, 0.95f)
        }
        return mb.buildRaw()
    }

    fun buildCaboverTrimRaw(): RawMeshData {
        val mb = MeshBuilder(2400)
        // Para-choque dianteiro envolvente + spoiler inferior + degrau central antiderrapante
        mb.addBeveledBox(0f, 0.72f, 2.79f, 2.46f, 0.36f, 0.34f, 0.09f, 0.16f, 0.18f, 0.21f, aoBottom = 0.74f)
        mb.addBeveledBox(0f, 0.48f, 2.77f, 2.36f, 0.16f, 0.28f, 0.04f, 0.10f, 0.11f, 0.13f, aoBottom = 0.70f)
        mb.addBeveledBox(0f, 0.72f, 2.94f, 0.96f, 0.11f, 0.08f, 0.02f, 0.58f, 0.61f, 0.65f)
        mb.addBeveledBox(0f, 0.56f, 2.92f, 0.54f, 0.12f, 0.04f, 0.01f, 0.88f, 0.90f, 0.93f) // Placa dianteira
        mb.addBeveledBox(0f, 0.49f, 2.91f, 1.32f, 0.11f, 0.06f, 0.02f, 0.06f, 0.07f, 0.08f)

        // Grade V-Shape em cascata com moldura cromada + 6 aletas + emblema
        mb.addBeveledBox(0f, 1.46f, 2.74f, 1.84f, 0.86f, 0.10f, 0.04f, 0.20f, 0.22f, 0.26f)
        mb.addBeveledBox(0f, 1.46f, 2.76f, 1.70f, 0.76f, 0.08f, 0.02f, 0.07f, 0.08f, 0.10f)
        for (slat in 0..5) {
            val sy = 1.14f + slat * 0.125f
            val w = 1.54f + slat * 0.028f
            mb.addBeveledBox(0f, sy, 2.79f - slat * 0.005f, w, 0.044f, 0.055f, 0.015f, 0.84f, 0.87f, 0.92f)
        }
        // Emblema frontal cromado em relevo
        mb.addBeveledBox(0f, 1.84f, 2.80f, 0.36f, 0.12f, 0.055f, 0.02f, 0.90f, 0.93f, 0.97f)

        // Ópticas, neblinas, arcos de roda pretos, degraus de embarque, puxadores e retrovisores
        for (side in floatArrayOf(-1f, 1f)) {
            // Bloco do farol embutido + neblina
            mb.addBeveledBox(side * 0.94f, 0.78f, 2.90f, 0.50f, 0.24f, 0.08f, 0.025f, 0.10f, 0.11f, 0.13f)
            mb.addBeveledBox(side * 0.94f, 0.52f, 2.89f, 0.24f, 0.11f, 0.06f, 0.02f, 0.12f, 0.13f, 0.15f)
            // Aba de borracha no contorno do para-lama
            mb.addBeveledBox(side * 1.24f, 1.07f, 1.78f, 0.09f, 0.07f, 0.68f, 0.02f, 0.10f, 0.11f, 0.13f)
            // Degraus de embarque recuados atrás do arco de roda
            mb.addBeveledBox(side * 1.18f, 0.56f, 0.96f, 0.18f, 0.055f, 0.50f, 0.015f, 0.56f, 0.59f, 0.63f)
            mb.addBeveledBox(side * 1.17f, 0.78f, 0.96f, 0.16f, 0.055f, 0.50f, 0.015f, 0.56f, 0.59f, 0.63f)
            // Alça vertical de embarque cromada + maçaneta + friso de porta
            mb.addSmoothCylinderSegment(side * 1.24f, 1.18f, 0.82f, 0.018f, side * 1.24f, 1.72f, 0.82f, 0.018f, 8, 0.80f, 0.83f, 0.87f)
            mb.addBeveledBox(side * 1.23f, 1.54f, 1.16f, 0.055f, 0.08f, 0.22f, 0.015f, 0.14f, 0.15f, 0.17f)
            mb.addBox(side * 1.228f, 1.46f, 1.00f, 0.016f, 0.94f, 0.025f, 0.12f, 0.13f, 0.15f)
            // Defletor de coluna A (limpa-vidros lateral)
            mb.addBeveledBox(side * 1.18f, 2.34f, 2.48f, 0.09f, 0.68f, 0.11f, 0.02f, 0.11f, 0.12f, 0.14f)
        }

        // Snorkel de admissão traseiro do motor
        mb.addBeveledBox(-0.78f, 2.18f, 0.22f, 0.22f, 1.42f, 0.16f, 0.03f, 0.12f, 0.13f, 0.15f)

        // Buzinas marítimas cromadas duplas no teto + quebra-sol aerodinâmico + Interclima arredondado + limpadores
        for (side in floatArrayOf(-0.62f, 0.62f)) {
            mb.addSmoothCylinderSegment(side, 3.24f, 1.28f, 0.028f, side, 3.24f, 1.84f, 0.068f, 14, 0.88f, 0.91f, 0.95f, capStart = true, capEnd = true)
            mb.addBeveledBox(side, 3.19f, 1.54f, 0.05f, 0.06f, 0.12f, 0.01f, 0.16f, 0.18f, 0.20f)
        }
        mb.addBeveledBox(0f, 2.83f, 2.60f, 2.32f, 0.16f, 0.32f, 0.04f, 0.09f, 0.10f, 0.12f)
        mb.addBeveledBox(0f, 3.30f, 1.44f, 0.82f, 0.18f, 0.78f, 0.06f, 0.92f, 0.94f, 0.97f)
        mb.addSmoothArchedRoof(0f, 3.38f, 1.44f, 0.72f, 0.70f, 0.08f, 8, 4, 0.94f, 0.96f, 0.98f)
        mb.addSmoothCylinderSegment(-0.54f, 1.98f, 2.66f, 0.016f, -0.14f, 2.30f, 2.58f, 0.014f, 8, 0.08f, 0.09f, 0.10f)
        mb.addSmoothCylinderSegment(0.18f, 1.98f, 2.66f, 0.016f, 0.60f, 2.30f, 2.58f, 0.014f, 8, 0.08f, 0.09f, 0.10f)
        return mb.buildRaw()
    }

    fun buildCaboverGlassRaw(): RawMeshData {
        val mb = MeshBuilder(320)
        // Para-brisa panorâmico inclinado
        mb.addTaperedBox(0f, 1.98f, 2.66f, 2.18f, 0.08f, 2.02f, 0.08f, 0.80f, topShiftZ = -0.16f, r = 0.11f, g = 0.19f, b = 0.28f, aoBottom = 0.90f, aoTop = 1.0f)
        // Vidros das portas, vigias laterais do leito e vidro traseiro
        for (side in floatArrayOf(-1f, 1f)) {
            mb.addTaperedBox(side * 1.20f, 1.98f, 1.88f, 0.06f, 1.12f, 0.06f, 0.92f, 0.70f, topShiftX = -side * 0.05f, topShiftZ = -0.08f, r = 0.12f, g = 0.20f, b = 0.29f)
            mb.addBeveledBox(side * 1.18f, 2.32f, 0.84f, 0.05f, 0.44f, 0.44f, 0.015f, 0.11f, 0.18f, 0.26f)
        }
        mb.addBeveledBox(0f, 2.34f, 0.30f, 1.32f, 0.36f, 0.05f, 0.015f, 0.11f, 0.18f, 0.26f)
        return mb.buildRaw()
    }

    // ---- BICUDO PESADO 6x4 HIGH-POLY (CAVALO_6X4) ----

    fun buildLongNoseHoodRaw(): RawMeshData {
        val mb = MeshBuilder(900)
        // Capô longo aerodinâmico com caimento suave em direção à grade frontal (+Z = frente)
        mb.addTaperedBox(
            cx = 0f, baseY = 1.18f, cz = 2.58f,
            botSx = 1.74f, botSz = 1.54f,
            topSx = 1.48f, topSz = 1.44f,
            height = 0.82f, topShiftZ = -0.04f,
            r = 0.98f, g = 0.98f, b = 0.99f,
            aoBottom = 0.85f, aoTop = 1.0f,
        )
        // Ressalto central esculpido no capô (power bulge visível de dentro da cabine!)
        mb.addSmoothArchedRoof(0f, 1.98f, 2.56f, 1.44f, 1.42f, 0.11f, 8, 4, 1.0f, 1.0f, 1.0f, aoEdge = 0.94f, aoTop = 1.03f)
        mb.addTaperedBox(0f, 2.02f, 2.54f, 0.62f, 1.38f, 0.44f, 1.30f, 0.07f, r = 0.99f, g = 0.99f, b = 1.0f)

        // Para-lamas dianteiros largos e arqueados acompanhando o capô
        for (side in floatArrayOf(-1f, 1f)) {
            mb.addBeveledBox(side * 1.04f, 1.16f, 2.48f, 0.44f, 0.20f, 1.34f, 0.07f, 0.94f, 0.94f, 0.95f)
            mb.addRotatedBeveledBox(side * 1.04f, 0.98f, 3.16f, 0.44f, 0.22f, 0.46f, 0.06f, 0f, 0.91f, 0.91f, 0.92f)
            mb.addRotatedBeveledBox(side * 1.04f, 0.94f, 1.78f, 0.42f, 0.24f, 0.48f, 0.05f, 0f, 0.88f, 0.88f, 0.89f)
        }
        return mb.buildRaw()
    }

    fun buildLongNoseShellRaw(): RawMeshData {
        val mb = MeshBuilder(1800)
        // Cabine + Leito traseiro (Z = -0.35 .. 1.90) alinhado com a câmera CABIN
        mb.addBeveledBox(0f, 1.44f, 0.84f, 2.42f, 0.98f, 2.20f, 0.12f, 0.97f, 0.97f, 0.98f, aoBottom = 0.78f, aoTop = 0.99f)
        // Parte superior inclinada da cabine (área das portas e para-brisa)
        mb.addTaperedBox(0f, 1.90f, 0.82f, 2.38f, 2.14f, 2.18f, 1.88f, 0.92f, topShiftZ = -0.14f, r = 1.0f, g = 1.0f, b = 1.0f, aoBottom = 0.94f, aoTop = 1.0f)
        // Teto alto do dormitório + domo curvo + aerofólio traseiro
        mb.addBeveledBox(0f, 2.94f, 0.62f, 2.16f, 0.26f, 1.72f, 0.11f, 1.0f, 1.0f, 1.0f, aoBottom = 0.93f, aoTop = 1.01f)
        mb.addSmoothArchedRoof(0f, 3.06f, 0.62f, 1.98f, 1.56f, 0.18f, 8, 4, 1.0f, 1.0f, 1.0f, aoEdge = 0.94f, aoTop = 1.03f)
        mb.addTaperedBox(0f, 2.94f, -0.02f, 2.18f, 0.68f, 2.04f, 0.36f, 0.38f, topShiftZ = -0.12f, r = 0.93f, g = 0.93f, b = 0.94f)
        for (side in floatArrayOf(-1f, 1f)) {
            mb.addBeveledBox(side * 1.15f, 2.08f, -0.22f, 0.14f, 1.56f, 0.42f, 0.05f, 0.92f, 0.92f, 0.93f)
        }
        return mb.buildRaw()
    }

    fun buildLongNoseTrimRaw(): RawMeshData {
        val mb = MeshBuilder(2400)
        // Para-choque rodoviário cromado largo + saia inferior + neblinas
        mb.addBeveledBox(0f, 0.64f, 3.50f, 2.48f, 0.34f, 0.28f, 0.07f, 0.84f, 0.87f, 0.92f, aoBottom = 0.78f)
        mb.addBeveledBox(0f, 0.44f, 3.47f, 2.38f, 0.13f, 0.22f, 0.03f, 0.12f, 0.13f, 0.15f)
        mb.addBeveledBox(0f, 0.56f, 3.63f, 0.54f, 0.12f, 0.04f, 0.01f, 0.90f, 0.92f, 0.95f) // Placa
        for (side in floatArrayOf(-1f, 1f)) {
            mb.addBeveledBox(side * 0.88f, 0.62f, 3.62f, 0.24f, 0.12f, 0.05f, 0.02f, 0.12f, 0.13f, 0.15f)
        }

        // Grade frontal vertical clássica cromada com 9 barras em cascata
        mb.addBeveledBox(0f, 1.48f, 3.34f, 1.44f, 1.10f, 0.16f, 0.05f, 0.86f, 0.89f, 0.94f)
        mb.addSmoothArchedRoof(0f, 2.02f, 3.34f, 1.38f, 0.14f, 0.10f, 6, 2, 0.88f, 0.91f, 0.96f)
        mb.addBeveledBox(0f, 1.48f, 3.37f, 1.24f, 0.92f, 0.12f, 0.02f, 0.08f, 0.09f, 0.11f)
        for (bar in -4..4) {
            mb.addBeveledBox(bar * 0.13f, 1.48f, 3.43f, 0.038f, 0.88f, 0.045f, 0.01f, 0.88f, 0.91f, 0.95f)
        }
        // Emblema cromado no alto da grade + ornamento no nariz do capô
        mb.addBeveledBox(0f, 1.98f, 3.44f, 0.34f, 0.13f, 0.05f, 0.02f, 0.92f, 0.95f, 0.98f)
        mb.addBeveledBox(0f, 2.09f, 3.16f, 0.08f, 0.08f, 0.24f, 0.02f, 0.90f, 0.93f, 0.97f)

        // Faróis duplos embutidos nos para-lamas + entradas de ar laterais + filtros de ar cilíndricos externos
        for (side in floatArrayOf(-1f, 1f)) {
            // Moldura cromada dos faróis duplos no para-lama
            mb.addBeveledBox(side * 1.04f, 1.08f, 3.31f, 0.40f, 0.22f, 0.10f, 0.03f, 0.84f, 0.87f, 0.92f)
            // Brânquias de ventilação na lateral do capô + travas cromadas
            for (v in 0..3) {
                mb.addBeveledBox(side * 0.84f, 1.62f + v * 0.08f, 2.24f, 0.04f, 0.035f, 0.38f, 0.01f, 0.16f, 0.18f, 0.20f)
            }
            mb.addBeveledBox(side * 0.86f, 1.34f, 2.06f, 0.05f, 0.12f, 0.06f, 0.015f, 0.85f, 0.88f, 0.92f)
            // Filtro de ar cilíndrico externo em aço inox (cowl-mounted)
            mb.addSmoothCylinderSegment(side * 1.18f, 1.38f, 1.78f, 0.17f, side * 1.18f, 2.04f, 1.78f, 0.17f, 14, 0.85f, 0.88f, 0.92f, capStart = true, capEnd = true)
            mb.addSmoothCylinderSegment(side * 1.18f, 1.98f, 1.78f, 0.10f, side * 0.98f, 1.92f, 1.78f, 0.10f, 10, 0.14f, 0.15f, 0.17f)
            // Degraus de embarque em alumínio frisado + puxador + maçaneta
            mb.addBeveledBox(side * 1.20f, 0.56f, 1.04f, 0.22f, 0.06f, 0.72f, 0.015f, 0.68f, 0.71f, 0.75f)
            mb.addBeveledBox(side * 1.18f, 0.78f, 1.04f, 0.20f, 0.06f, 0.72f, 0.015f, 0.68f, 0.71f, 0.75f)
            mb.addSmoothCylinderSegment(side * 1.24f, 1.18f, 0.78f, 0.018f, side * 1.24f, 1.72f, 0.78f, 0.018f, 8, 0.82f, 0.85f, 0.89f)
            mb.addBeveledBox(side * 1.23f, 1.54f, 1.12f, 0.055f, 0.08f, 0.22f, 0.015f, 0.84f, 0.87f, 0.92f)
            // Aba de borracha no para-lama dianteiro
            mb.addBeveledBox(side * 1.25f, 1.18f, 2.46f, 0.07f, 0.08f, 1.28f, 0.02f, 0.10f, 0.11f, 0.13f)
        }

        // Buzinas marítimas cromadas no teto + quebra-sol cromado + Interclima de teto
        for (side in floatArrayOf(-0.62f, 0.62f)) {
            mb.addSmoothCylinderSegment(side, 3.20f, 0.72f, 0.028f, side, 3.20f, 1.28f, 0.068f, 14, 0.88f, 0.91f, 0.95f, capStart = true, capEnd = true)
            mb.addBeveledBox(side, 3.15f, 0.98f, 0.05f, 0.06f, 0.12f, 0.01f, 0.16f, 0.18f, 0.20f)
        }
        mb.addBeveledBox(0f, 2.79f, 1.94f, 2.28f, 0.15f, 0.30f, 0.04f, 0.82f, 0.85f, 0.90f)
        mb.addBeveledBox(0f, 3.24f, 0.86f, 0.80f, 0.18f, 0.74f, 0.06f, 0.92f, 0.94f, 0.97f)
        mb.addSmoothArchedRoof(0f, 3.32f, 0.86f, 0.70f, 0.66f, 0.08f, 8, 4, 0.94f, 0.96f, 0.98f)
        return mb.buildRaw()
    }

    fun buildLongNoseGlassRaw(): RawMeshData {
        val mb = MeshBuilder(300)
        // Para-brisa inclinado com coluna central estilizada
        mb.addTaperedBox(0f, 1.98f, 1.88f, 2.12f, 0.08f, 1.96f, 0.08f, 0.74f, topShiftZ = -0.14f, r = 0.11f, g = 0.19f, b = 0.28f, aoBottom = 0.90f, aoTop = 1.0f)
        mb.addBeveledBox(0f, 2.34f, 1.82f, 0.06f, 0.74f, 0.10f, 0.015f, 0.14f, 0.15f, 0.17f)
        for (side in floatArrayOf(-1f, 1f)) {
            mb.addTaperedBox(side * 1.19f, 1.98f, 1.34f, 0.06f, 0.96f, 0.06f, 0.82f, 0.68f, topShiftX = -side * 0.05f, r = 0.12f, g = 0.20f, b = 0.29f)
            mb.addBeveledBox(side * 1.17f, 2.24f, 0.34f, 0.05f, 0.42f, 0.42f, 0.015f, 0.11f, 0.18f, 0.26f)
        }
        return mb.buildRaw()
    }

    // ---- CHASSIS DETALHADOS COM QUINTA RODA, ARLA 32, CARDÃ E PARA-LAMAS ----

    fun buildChassisRaw(
        isLongNose: Boolean,
        isThreeAxle: Boolean,
        isTractor: Boolean,
    ): RawMeshData {
        val mb = MeshBuilder(1600)
        val frontZ = if (isLongNose) 3.25f else 2.68f
        val rearZ = when {
            isLongNose -> -3.95f
            isTractor -> -3.45f
            isThreeAxle -> -4.35f
            else -> -4.12f
        }
        val frameLen = frontZ - rearZ
        val frameMidZ = (frontZ + rearZ) * 0.5f

        // Longarinas estruturais em perfil C
        mb.addBeveledBox(-0.44f, 0.80f, frameMidZ, 0.15f, 0.30f, frameLen, 0.025f, 0.16f, 0.18f, 0.21f)
        mb.addBeveledBox(0.44f, 0.80f, frameMidZ, 0.15f, 0.30f, frameLen, 0.025f, 0.16f, 0.18f, 0.21f)

        // Travessas aparafusadas
        val crossCount = 6
        for (i in 0 until crossCount) {
            val cz = rearZ + 0.35f + i * ((frameLen - 0.8f) / (crossCount - 1))
            mb.addBeveledBox(0f, 0.80f, cz, 0.86f, 0.22f, 0.16f, 0.025f, 0.13f, 0.15f, 0.18f)
        }

        // Eixo dianteiro rígido + barra de direção + eixo cardã + diferenciais traseiros
        val frontAxleZ = if (isLongNose) 2.38f else 1.78f
        val rearAxle1Z = if (isThreeAxle) -1.65f else if (isTractor) -1.92f else -1.85f
        mb.addSmoothCylinderSegment(-0.96f, 0.48f, frontAxleZ, 0.065f, 0.96f, 0.48f, frontAxleZ, 0.065f, 10, 0.18f, 0.20f, 0.22f)
        mb.addSmoothCylinderSegment(0f, 0.68f, frontAxleZ - 0.55f, 0.065f, 0f, 0.54f, rearAxle1Z, 0.065f, 12, 0.22f, 0.24f, 0.28f)
        mb.addSmoothOrganicCluster(0f, 0.52f, rearAxle1Z, 0.26f, 0.25f, 0.28f, 5, 10, 7, 0f, 0.17f, 0.19f, 0.22f)
        if (isThreeAxle) {
            val rearAxle2Z = if (isLongNose) -2.85f else -2.80f
            mb.addSmoothCylinderSegment(0f, 0.54f, rearAxle1Z, 0.058f, 0f, 0.54f, rearAxle2Z, 0.058f, 10, 0.22f, 0.24f, 0.28f)
            mb.addSmoothOrganicCluster(0f, 0.52f, rearAxle2Z, 0.25f, 0.24f, 0.27f, 5, 10, 7, 0f, 0.17f, 0.19f, 0.22f)
        }

        // Caixa de bateria + reservatório de Arla 32 (tampa azul) + 2 reservatórios cilíndricos de ar
        val equipZ = if (isLongNose) 0.35f else 0.42f
        mb.addBeveledBox(-0.74f, 0.72f, equipZ, 0.44f, 0.36f, 0.56f, 0.03f, 0.12f, 0.13f, 0.15f)
        mb.addBeveledBox(-0.74f, 0.72f, equipZ - 0.52f, 0.38f, 0.38f, 0.36f, 0.03f, 0.20f, 0.22f, 0.25f)
        mb.addSmoothCylinderSegment(-0.82f, 0.91f, equipZ - 0.52f, 0.055f, -0.82f, 0.96f, equipZ - 0.52f, 0.055f, 10, 0.10f, 0.42f, 0.92f, capEnd = true)
        mb.addSmoothCylinderSegment(-0.28f, 0.64f, -0.68f, 0.12f, -0.28f, 0.64f, -0.10f, 0.12f, 12, 0.24f, 0.26f, 0.30f, capStart = true, capEnd = true)
        mb.addSmoothCylinderSegment(0.28f, 0.64f, -0.68f, 0.12f, 0.28f, 0.64f, -0.10f, 0.12f, 12, 0.24f, 0.26f, 0.30f, capStart = true, capEnd = true)

        if (isTractor) {
            // Passarela xadrez de alumínio atrás da cabine
            val catwalkZ = if (isLongNose) -0.58f else -0.22f
            mb.addBeveledBox(0f, 0.98f, catwalkZ, 1.10f, 0.06f, 1.04f, 0.02f, 0.62f, 0.65f, 0.70f)

            // Quinta Roda detalhada (berço + prato ferradura chanfrado + alavanca de travamento)
            val fwZ = if (isLongNose) -2.25f else -1.92f
            mb.addBeveledBox(0f, 0.97f, fwZ, 0.96f, 0.07f, 0.92f, 0.02f, 0.14f, 0.15f, 0.17f)
            mb.addSmoothCylinderSegment(0f, 1.00f, fwZ, 0.56f, 0f, 1.09f, fwZ, 0.54f, 16, 0.18f, 0.20f, 0.23f, capEnd = true)
            mb.addBeveledBox(0f, 1.09f, fwZ - 0.34f, 0.16f, 0.04f, 0.44f, 0.01f, 0.06f, 0.07f, 0.08f)
            mb.addSmoothCylinderSegment(0.46f, 1.02f, fwZ + 0.08f, 0.022f, 0.88f, 1.02f, fwZ + 0.08f, 0.022f, 8, 0.78f, 0.24f, 0.18f, capEnd = true)

            // Para-lamas traseiros arqueados (simples 4x2 ou duplo tandem 6x4)
            val fenderZ = if (isThreeAxle) -2.25f else rearAxle1Z
            val fenderLen = if (isThreeAxle) 2.38f else 1.24f
            for (side in floatArrayOf(-1f, 1f)) {
                mb.addSmoothArchedRoof(side * 1.04f, 0.96f, fenderZ, 0.60f, fenderLen, 0.18f, 5, 4, 0.13f, 0.14f, 0.16f, aoEdge = 0.78f, aoTop = 1.0f)
            }
        } else {
            // Para-lamas traseiros para caminhões rígidos (Toco / Truck / 3/4)
            val fenderZ = if (isThreeAxle) -2.22f else rearAxle1Z
            val fenderLen = if (isThreeAxle) 2.35f else 1.26f
            for (side in floatArrayOf(-1f, 1f)) {
                mb.addSmoothArchedRoof(side * 1.04f, 0.96f, fenderZ, 0.60f, fenderLen, 0.17f, 5, 4, 0.13f, 0.14f, 0.16f, aoEdge = 0.78f, aoTop = 1.0f)
            }
        }

        // Barra traseira anti-intrusão homologada + suportes das lanternas
        mb.addBeveledBox(0f, 0.52f, rearZ - 0.08f, 2.28f, 0.18f, 0.12f, 0.025f, 0.80f, 0.82f, 0.86f)
        mb.addBeveledBox(0f, 0.84f, rearZ + 0.02f, 2.36f, 0.26f, 0.10f, 0.02f, 0.10f, 0.11f, 0.13f)
        return mb.buildRaw()
    }

    // ---- BAÚ RÍGIDO HIGH-POLY (3/4, TOCO, TRUCK) ----

    fun buildRigidCargoBoxRaw(): RawMeshData {
        val mb = MeshBuilder(1200)
        // Baú principal de alumínio frisado com teto levemente abaulado + cantoneiras inox
        mb.addBeveledBox(0f, 2.20f, -1.50f, 2.48f, 2.36f, 5.24f, 0.07f, 0.95f, 0.96f, 0.98f)
        mb.addSmoothArchedRoof(0f, 3.37f, -1.50f, 2.40f, 5.14f, 0.13f, 6, 4, 0.90f, 0.92f, 0.95f)
        // Defletor frontal aerodinâmico + moldura frontal inox
        mb.addBeveledBox(0f, 2.26f, 1.13f, 2.34f, 2.12f, 0.08f, 0.03f, 0.88f, 0.90f, 0.93f)
        mb.addBeveledBox(0f, 1.05f, -1.50f, 2.52f, 0.10f, 5.26f, 0.02f, 0.74f, 0.77f, 0.81f)
        mb.addBeveledBox(0f, 3.34f, -1.50f, 2.52f, 0.10f, 5.26f, 0.02f, 0.74f, 0.77f, 0.81f)
        // Costelas externas estruturais
        for (k in -4..4) {
            val zOff = -1.50f + k * 0.56f
            mb.addBeveledBox(-1.25f, 2.20f, zOff, 0.045f, 2.20f, 0.08f, 0.015f, 0.85f, 0.87f, 0.90f)
            mb.addBeveledBox(1.25f, 2.20f, zOff, 0.045f, 2.20f, 0.08f, 0.015f, 0.85f, 0.87f, 0.90f)
        }
        // Portas traseiras com 6 dobradiças, barras cromadas de trava e batentes de doca
        mb.addBeveledBox(0f, 2.20f, -4.13f, 2.36f, 2.24f, 0.06f, 0.02f, 0.82f, 0.84f, 0.87f)
        mb.addSmoothCylinderSegment(-0.42f, 1.12f, -4.17f, 0.028f, -0.42f, 3.28f, -4.17f, 0.028f, 8, 0.74f, 0.77f, 0.82f)
        mb.addSmoothCylinderSegment(0.42f, 1.12f, -4.17f, 0.028f, 0.42f, 3.28f, -4.17f, 0.028f, 8, 0.74f, 0.77f, 0.82f)
        for (hy in floatArrayOf(1.38f, 2.20f, 3.02f)) {
            mb.addBeveledBox(-1.20f, hy, -4.14f, 0.14f, 0.07f, 0.05f, 0.01f, 0.62f, 0.65f, 0.69f)
            mb.addBeveledBox(1.20f, hy, -4.14f, 0.14f, 0.07f, 0.05f, 0.01f, 0.62f, 0.65f, 0.69f)
        }
        // Protetores laterais de ciclista
        for (side in floatArrayOf(-1f, 1f)) {
            mb.addBeveledBox(side * 1.18f, 0.62f, -0.35f, 0.06f, 0.10f, 2.15f, 0.015f, 0.78f, 0.80f, 0.83f)
            mb.addBeveledBox(side * 1.18f, 0.82f, -0.35f, 0.06f, 0.10f, 2.15f, 0.015f, 0.78f, 0.80f, 0.83f)
        }
        return mb.buildRaw()
    }

    // ---- DISCO DE FREIO VENTILADO + PINÇA + SISTEMA RODOAR 3D ----

    fun buildBrakeAssemblyRaw(segments: Int): RawMeshData {
        val mb = MeshBuilder(segments * 12 + 48)
        val xPts = floatArrayOf(-0.025f, -0.025f, 0.025f, 0.025f)
        val rPts = floatArrayOf(0.115f, 0.245f, 0.245f, 0.115f)
        val shades = floatArrayOf(0.65f, 0.92f, 0.92f, 0.65f)
        mb.addLatheX(0f, xPts, rPts, segments, 0.44f, 0.47f, 0.51f, shades)
        // Pinça de freio esportiva/pesada posicionada no topo do disco
        mb.addBeveledBox(0f, 0.205f, 0.08f, 0.08f, 0.095f, 0.14f, 0.015f, 0.78f, 0.16f, 0.12f)
        return mb.buildRaw()
    }

    fun buildRodoarAssemblyRaw(dual: Boolean): RawMeshData {
        val mb = MeshBuilder(160)
        val twoPi = 2f * PI.toFloat()
        val hubX = if (dual) 0.37f else 0.18f
        // Calota distribuidora central vermelha do Rodoar + mangueiras radiais até os bicos
        for (side in floatArrayOf(-1f, 1f)) {
            val sx = side * hubX
            mb.addSmoothCylinderSegment(sx * 0.92f, 0f, 0f, 0.068f, sx + side * 0.032f, 0f, 0f, 0.056f, 10, 0.88f, 0.18f, 0.14f, capEnd = true)
            val spokes = if (dual) 2 else 1
            for (k in 0 until spokes) {
                val a = k * PI.toFloat()
                val ey = cos(a) * 0.21f
                val ez = sin(a) * 0.21f
                mb.addSmoothCylinderSegment(sx + side * 0.01f, 0f, 0f, 0.012f, sx - side * 0.03f, ey, ez, 0.012f, 6, 0.86f, 0.20f, 0.16f)
            }
        }
        // Pequeno anel de acabamento interno
        val step = twoPi / 6f
        for (i in 0 until 6) {
            val a = i * step
            mb.addBox(hubX + 0.025f, cos(a) * 0.042f, sin(a) * 0.042f, 0.01f, 0.014f, 0.014f, 0.92f, 0.94f, 0.96f)
        }
        return mb.buildRaw()
    }
}

class HighPolyTruckGpuSet {
    val caboverShell: MeshBuffer = HighPolyTruckBuilder.buildCaboverShellRaw().toMeshBuffer()
    val caboverTrim: MeshBuffer = HighPolyTruckBuilder.buildCaboverTrimRaw().toMeshBuffer()
    val caboverGlass: MeshBuffer = HighPolyTruckBuilder.buildCaboverGlassRaw().toMeshBuffer()

    val longNoseHood: MeshBuffer = HighPolyTruckBuilder.buildLongNoseHoodRaw().toMeshBuffer()
    val longNoseShell: MeshBuffer = HighPolyTruckBuilder.buildLongNoseShellRaw().toMeshBuffer()
    val longNoseTrim: MeshBuffer = HighPolyTruckBuilder.buildLongNoseTrimRaw().toMeshBuffer()
    val longNoseGlass: MeshBuffer = HighPolyTruckBuilder.buildLongNoseGlassRaw().toMeshBuffer()

    val chassisRigid2Axle: MeshBuffer = HighPolyTruckBuilder.buildChassisRaw(isLongNose = false, isThreeAxle = false, isTractor = false).toMeshBuffer()
    val chassisRigid3Axle: MeshBuffer = HighPolyTruckBuilder.buildChassisRaw(isLongNose = false, isThreeAxle = true, isTractor = false).toMeshBuffer()
    val chassisTractor4x2: MeshBuffer = HighPolyTruckBuilder.buildChassisRaw(isLongNose = false, isThreeAxle = false, isTractor = true).toMeshBuffer()
    val chassisLongNose6x4: MeshBuffer = HighPolyTruckBuilder.buildChassisRaw(isLongNose = true, isThreeAxle = true, isTractor = true).toMeshBuffer()

    val rigidCargoBox: MeshBuffer = HighPolyTruckBuilder.buildRigidCargoBoxRaw().toMeshBuffer()
    val brakeAssembly: MeshBuffer = HighPolyTruckBuilder.buildBrakeAssemblyRaw(28).toMeshBuffer()
    val rodoarSingle: MeshBuffer = HighPolyTruckBuilder.buildRodoarAssemblyRaw(dual = false).toMeshBuffer()
    val rodoarDual: MeshBuffer = HighPolyTruckBuilder.buildRodoarAssemblyRaw(dual = true).toMeshBuffer()

    fun chassisFor(category: TruckCategory): MeshBuffer = when (category) {
        TruckCategory.TRES_QUARTOS, TruckCategory.TOCO -> chassisRigid2Axle
        TruckCategory.TRUCK -> chassisRigid3Axle
        TruckCategory.CAVALO_4X2 -> chassisTractor4x2
        TruckCategory.CAVALO_6X4 -> chassisLongNose6x4
    }

    fun release() {
        caboverShell.release()
        caboverTrim.release()
        caboverGlass.release()
        longNoseHood.release()
        longNoseShell.release()
        longNoseTrim.release()
        longNoseGlass.release()
        chassisRigid2Axle.release()
        chassisRigid3Axle.release()
        chassisTractor4x2.release()
        chassisLongNose6x4.release()
        rigidCargoBox.release()
        brakeAssembly.release()
        rodoarSingle.release()
        rodoarDual.release()
    }
}

private fun RawMeshData.toMeshBuffer(): MeshBuffer = MeshBuffer(vertices, vertexCount)
