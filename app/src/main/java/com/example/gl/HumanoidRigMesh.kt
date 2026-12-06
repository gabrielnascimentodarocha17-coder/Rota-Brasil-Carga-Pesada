package com.example.gl

import kotlin.math.sin

/**
 * Clipes procedurais de locomoção e sinalização inspirados no pipeline
 * Mesh2Motion (rig articulado humanoide) + ActionForge (keyframes de movimento).
 */
enum class HumanoidClip {
    IDLE_BREATH,
    WALK_CYCLE,
    MARSHAL_SIGNAL,
    FUEL_ATTENDANT,
}

enum class CrewRole(
    val vestR: Float,
    val vestG: Float,
    val vestB: Float,
    val pantsR: Float,
    val pantsG: Float,
    val pantsB: Float,
    val capR: Float,
    val capG: Float,
    val capB: Float,
) {
    TRUCK_DRIVER(
        vestR = 0.14f, vestG = 0.34f, vestB = 0.68f,
        pantsR = 0.16f, pantsG = 0.22f, pantsB = 0.32f,
        capR = 0.88f, capG = 0.18f, capB = 0.14f,
    ),
    DOCK_MARSHAL(
        vestR = 0.84f, vestG = 0.92f, vestB = 0.14f, // Colete refletivo de doca
        pantsR = 0.15f, pantsG = 0.18f, pantsB = 0.22f,
        capR = 0.95f, capG = 0.62f, capB = 0.08f,
    ),
    FUEL_ATTENDANT(
        vestR = 0.08f, vestG = 0.56f, vestB = 0.32f, // Uniforme verde posto brasileiro
        pantsR = 0.16f, pantsG = 0.20f, pantsB = 0.26f,
        capR = 0.96f, capG = 0.72f, capB = 0.10f,
    ),
    PRF_AGENT(
        vestR = 0.16f, vestG = 0.20f, vestB = 0.28f, // Uniforme PRF + faixa refletiva
        pantsR = 0.14f, pantsG = 0.17f, pantsB = 0.24f,
        capR = 0.12f, capG = 0.16f, capB = 0.24f,
    ),
}

data class HumanoidPose(
    val torsoBobY: Float,
    val torsoLeanDeg: Float,
    val headYawDeg: Float,
    val leftArmPitchDeg: Float,
    val rightArmPitchDeg: Float,
    val rightArmRollDeg: Float,
    val leftLegPitchDeg: Float,
    val rightLegPitchDeg: Float,
)

object HumanoidAnimator {
    fun evaluate(clip: HumanoidClip, timeSec: Float, phaseOffset: Float = 0f): HumanoidPose {
        val t = timeSec + phaseOffset
        return when (clip) {
            HumanoidClip.IDLE_BREATH -> {
                val breath = sin(t * 2.1f)
                HumanoidPose(
                    torsoBobY = breath * 0.015f,
                    torsoLeanDeg = breath * 1.2f,
                    headYawDeg = sin(t * 0.85f) * 14f,
                    leftArmPitchDeg = 4f + breath * 2.5f,
                    rightArmPitchDeg = -4f - breath * 2.5f,
                    rightArmRollDeg = -5f,
                    leftLegPitchDeg = 0f,
                    rightLegPitchDeg = 0f,
                )
            }
            HumanoidClip.WALK_CYCLE -> {
                val stride = sin(t * 5.2f)
                HumanoidPose(
                    torsoBobY = kotlin.math.abs(stride) * 0.045f,
                    torsoLeanDeg = 4.5f,
                    headYawDeg = sin(t * 1.1f) * 6f,
                    leftArmPitchDeg = stride * 28f,
                    rightArmPitchDeg = -stride * 28f,
                    rightArmRollDeg = -6f,
                    leftLegPitchDeg = -stride * 32f,
                    rightLegPitchDeg = stride * 32f,
                )
            }
            HumanoidClip.MARSHAL_SIGNAL -> {
                val wave = sin(t * 4.2f)
                HumanoidPose(
                    torsoBobY = kotlin.math.abs(wave) * 0.025f,
                    torsoLeanDeg = 2f,
                    headYawDeg = sin(t * 1.6f) * 10f,
                    leftArmPitchDeg = 18f + wave * 12f,
                    rightArmPitchDeg = -118f + wave * 34f, // Braço erguido sinalizando vaga/pista
                    rightArmRollDeg = -18f + wave * 14f,
                    leftLegPitchDeg = 4f,
                    rightLegPitchDeg = -4f,
                )
            }
            HumanoidClip.FUEL_ATTENDANT -> {
                val look = sin(t * 1.3f)
                HumanoidPose(
                    torsoBobY = sin(t * 2.3f) * 0.018f,
                    torsoLeanDeg = 2f,
                    headYawDeg = look * 22f,
                    leftArmPitchDeg = -18f + sin(t * 2.0f) * 8f,
                    rightArmPitchDeg = -32f + sin(t * 3.1f) * 16f,
                    rightArmRollDeg = -10f,
                    leftLegPitchDeg = 0f,
                    rightLegPitchDeg = 0f,
                )
            }
        }
    }
}

/**
 * Malha High-Poly anatômica para personagens articulados (motoristas, frentistas, manobristas e PRF).
 */
class HumanoidRigMeshes {
    val torsoMesh: MeshBuffer = buildTorso()
    val headMesh: MeshBuffer = buildHead()
    val limbMesh: MeshBuffer = buildLimb()

    private fun buildTorso(): MeshBuffer {
        val mb = MeshBuilder(420)
        // Tronco anatômico chanfrado com ombros largos, peito esculpido, gola e cinto
        mb.addTaperedBox(
            cx = 0f, baseY = 0.02f, cz = 0f,
            botSx = 0.37f, botSz = 0.21f,
            topSx = 0.46f, topSz = 0.25f,
            height = 0.50f,
            r = 1f, g = 1f, b = 1f,
            aoBottom = 0.80f, aoTop = 1.0f,
        )
        mb.addBeveledBox(0f, 0.33f, 0.02f, 0.44f, 0.24f, 0.23f, 0.055f, 0.98f, 0.98f, 0.99f)
        mb.addSmoothCylinderSegment(-0.22f, 0.45f, 0f, 0.085f, 0.22f, 0.45f, 0f, 0.085f, 12, 0.96f, 0.96f, 0.98f, capStart = true, capEnd = true)
        mb.addBeveledBox(0f, 0.03f, 0f, 0.39f, 0.07f, 0.23f, 0.02f, 0.35f, 0.36f, 0.40f)
        return mb.build()
    }

    private fun buildHead(): MeshBuffer {
        val mb = MeshBuilder(640)
        // Pescoço cilíndrico + cabeça orgânica High-Poly (10x16) em tom de pele
        mb.addSmoothCylinderSegment(0f, -0.04f, 0f, 0.055f, 0f, 0.06f, 0f, 0.052f, 12, 0.84f, 0.66f, 0.52f)
        mb.addSmoothOrganicCluster(
            cx = 0f, cy = 0.135f, cz = 0f,
            rx = 0.115f, ry = 0.138f, rz = 0.124f,
            rings = 10,
            slices = 16,
            seed = 9,
            jitter = 0.015f,
            r = 0.88f, g = 0.70f, b = 0.56f,
        )
        return mb.build()
    }

    private fun buildLimb(): MeshBuffer {
        val mb = MeshBuilder(260)
        mb.addSmoothCylinderSegment(
            x0 = 0f, y0 = 0f, z0 = 0f, r0 = 0.070f,
            x1 = 0f, y1 = -0.34f, z1 = 0f, r1 = 0.058f,
            segments = 14,
            rCol = 1f, gCol = 1f, bCol = 1f,
            shade0 = 1.0f, shade1 = 0.92f,
            capStart = true, capEnd = false,
        )
        mb.addSmoothCylinderSegment(
            x0 = 0f, y0 = -0.34f, z0 = 0f, r0 = 0.058f,
            x1 = 0f, y1 = -0.68f, z1 = 0f, r1 = 0.048f,
            segments = 14,
            rCol = 1f, gCol = 1f, bCol = 1f,
            shade0 = 0.92f, shade1 = 0.82f,
            capStart = false, capEnd = true,
        )
        return mb.build()
    }

    fun release() {
        torsoMesh.release()
        headMesh.release()
        limbMesh.release()
    }
}
