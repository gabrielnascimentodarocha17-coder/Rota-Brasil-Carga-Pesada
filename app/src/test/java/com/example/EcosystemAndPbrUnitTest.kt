package com.example

import com.example.data.db.CareerProfileEntity
import com.example.data.db.FreightRecordEntity
import com.example.data.db.GarageEntity
import com.example.data.db.HiredDriverEntity
import com.example.data.db.TruckEntity
import com.example.gl.CrewRole
import com.example.gl.HighPolyTruckBuilder
import com.example.gl.HighPolyVehicleMeshFactory
import com.example.gl.HumanoidAnimator
import com.example.gl.HumanoidClip
import com.example.gl.MeshBuilder
import com.example.gl.PbrSurfaceTextureData
import com.example.gl.ShaderProgram
import com.example.sim.TruckCategory
import com.example.world.AssetEcosystemCatalog
import com.example.world.CareerMilestones
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EcosystemAndPbrUnitTest {

    @Test
    fun pbrTextureAtlasGeneratesNonUniformRgbaChannels() {
        val size = PbrSurfaceTextureData.TEX_SIZE
        val rgba = PbrSurfaceTextureData.generateRgbaBytes(size)
        assertEquals(size * size * 4, rgba.size)

        var minR = 255
        var maxR = 0
        var minG = 255
        var maxG = 0
        var minB = 255
        var maxB = 0
        var minA = 255
        var maxA = 0
        for (i in rgba.indices step 4) {
            val r = rgba[i].toInt() and 0xFF
            val g = rgba[i + 1].toInt() and 0xFF
            val b = rgba[i + 2].toInt() and 0xFF
            val a = rgba[i + 3].toInt() and 0xFF
            if (r < minR) minR = r
            if (r > maxR) maxR = r
            if (g < minG) minG = g
            if (g > maxG) maxG = g
            if (b < minB) minB = b
            if (b > maxB) maxB = b
            if (a < minA) minA = a
            if (a > maxA) maxA = a
        }

        assertTrue("Canal R (Asfalto) deve ter variação ($minR..$maxR)", maxR - minR >= 40)
        assertTrue("Canal G (Terra) deve ter variação ($minG..$maxG)", maxG - minG >= 40)
        assertTrue("Canal B (Concreto/juntas) deve ter variação ($minB..$maxB)", maxB - minB >= 40)
        assertTrue("Canal A (Micro-rugosidade) deve ter variação ($minA..$maxA)", maxA - minA >= 30)
    }

    @Test
    fun shaderAcesToneMapAndNaNSafetyHold() {
        val frag = ShaderProgram.FRAGMENT_SHADER
        assertTrue("Fragment shader deve declarar uSurfaceTex", frag.contains("uniform sampler2D uSurfaceTex;"))
        assertTrue("Fragment shader deve declarar uHasSurfaceTex", frag.contains("uniform float uHasSurfaceTex;"))
        assertTrue("Fragment shader deve declarar acesToneMap", frag.contains("acesToneMap("))
        assertTrue("Shader deve suportar surfMode > 7.5", frag.contains("surfMode > 7.5"))
        assertTrue("Shader deve usar safeNormalize(", frag.contains("safeNormalize("))
        assertFalse("Road rut sem pow negativo", frag.contains("pow((laneDist"))
        assertFalse("Fresnel sem base negativa", frag.contains("pow(1.0 - ndv"))

        val mb = MeshBuilder(64)
        mb.addBeveledBox(0f, 1f, 0f, 2.4f, 1.8f, 3.2f, 0.14f, 0.8f, 0.3f, 0.2f)
        mb.addSmoothOrganicCluster(0f, 4f, 0f, 2f, 1.5f, 2f, 4, 7, 17, 0.16f, 0.2f, 0.6f, 0.2f)
        mb.addSmoothCylinderSegment(0f, 0f, 0f, 0.4f, 0f, 3f, 0f, 0.2f, 8, 0.4f, 0.3f, 0.2f, capEnd = true)
        val raw = mb.buildRaw()
        assertTrue(raw.vertexCount > 0)
        for (v in raw.vertices) {
            assertTrue(v.isFinite())
        }
    }

    @Test
    fun humanoidRigAnimatorEvaluatesFiniteBoundedPoses() {
        for (clip in HumanoidClip.entries) {
            for (t in listOf(0f, 0.7f, 2.3f, 5.9f)) {
                val pose = HumanoidAnimator.evaluate(clip, t, phaseOffset = 0.5f)
                assertTrue("$clip torsoBobY finito", pose.torsoBobY.isFinite() && abs(pose.torsoBobY) < 0.25f)
                assertTrue("$clip leftArmPitchDeg finito", pose.leftArmPitchDeg.isFinite() && abs(pose.leftArmPitchDeg) <= 180f)
                assertTrue("$clip rightArmPitchDeg finito", pose.rightArmPitchDeg.isFinite() && abs(pose.rightArmPitchDeg) <= 180f)
                assertTrue("$clip legs finitos", pose.leftLegPitchDeg.isFinite() && pose.rightLegPitchDeg.isFinite())
            }
        }
        assertEquals(4, CrewRole.entries.size)
    }

    @Test
    fun assetEcosystemCatalogCoversAll10Platforms() {
        val expectedPlatforms = listOf(
            "Vinish.dev",
            "Mint.gg",
            "3DAssets.dev",
            "1DesignTool",
            "Poly Haven",
            "ambientCG",
            "Kenney",
            "Wikimedia Commons",
            "Mesh2Motion",
            "ActionForge",
        )
        val actualNames = AssetEcosystemCatalog.sources.map { it.platformName }
        assertEquals(expectedPlatforms.size, actualNames.size)
        for (platform in expectedPlatforms) {
            assertTrue("Catálogo deve conter $platform", actualNames.contains(platform))
        }
        for (entry in AssetEcosystemCatalog.sources) {
            assertTrue("${entry.platformName} role deve ser preenchido", entry.inGameRole.isNotBlank())
            assertTrue("${entry.platformName} license deve ser preenchida", entry.licenseLabel.isNotBlank())
            assertTrue("${entry.platformName} category deve ser preenchida", entry.categoryLabel.isNotBlank())
            assertFalse("${entry.platformName} não deve referenciar LowPoly", entry.engineIntegration.contains("LowPoly"))
        }
    }

    @Test
    fun careerMilestonesStarterProfileStartsAtAprendizWithZeroUnlocks() {
        val snapshot = CareerMilestones.evaluate(
            profile = CareerProfileEntity(),
            trucks = listOf(TruckEntity(id = 1, modelName = "Teste", categoryName = "Toco", fuelLiters = 100f, fuelCapacity = 200f, isOwned = false)),
            garages = listOf(GarageEntity("lauro", "Lauro de Freitas", "BA", "Nordeste", 40_000L, owned = false)),
            hiredDrivers = emptyList(),
            freightHistory = emptyList(),
        )

        assertEquals("Aprendiz da Boleia", snapshot.rankTitle)
        assertEquals("Estradeiro Júnior", snapshot.nextRankTitle)
        assertEquals(0, snapshot.xpInLevel)
        assertEquals(0f, snapshot.xpRatio, 0.0001f)
        assertEquals(6, snapshot.achievements.size)
        assertEquals(0, snapshot.unlockedCount)
        assertTrue(snapshot.achievements.none { it.unlocked })
    }

    @Test
    fun careerMilestonesVeteranProfileUnlocksAllSixAchievementsAndMaxRank() {
        val snapshot = CareerMilestones.evaluate(
            profile = CareerProfileEntity(
                isCompanyOwner = true,
                xp = 9_450,
                level = 11,
                completedFreights = 18,
                totalKmDriven = 420.5f,
            ),
            trucks = listOf(
                TruckEntity(id = 1, modelName = "FH 540", categoryName = "Cavalo", fuelLiters = 400f, fuelCapacity = 500f, isOwned = true),
                TruckEntity(id = 2, modelName = "1620", categoryName = "Truck", fuelLiters = 250f, fuelCapacity = 300f, isOwned = true),
            ),
            garages = listOf(
                GarageEntity("lauro", "Lauro de Freitas", "BA", "Nordeste", 40_000L, owned = true),
                GarageEntity("sp", "São Paulo", "SP", "Sudeste", 65_000L, owned = true),
            ),
            hiredDrivers = listOf(
                HiredDriverEntity(id = 1, name = "Carlos", garageCityId = "lauro", truckName = "1620", skillLevel = 2, dailyIncomeBrl = 1_500L),
            ),
            freightHistory = listOf(
                FreightRecordEntity(
                    originCityName = "Lauro/BA",
                    destCityName = "Salvador/BA",
                    cargoName = "Soja",
                    trailerTypeName = "Graneleiro",
                    nfeNumber = "NF-0001",
                    rewardBrl = 4_200L,
                    integrityPercent = 98,
                )
            ),
        )

        assertEquals("Magnata da Rodovia", snapshot.rankTitle)
        assertNull(snapshot.nextRankTitle)
        assertEquals(450, snapshot.xpInLevel)
        assertEquals(0.5f, snapshot.xpRatio, 0.001f)
        assertEquals(6, snapshot.unlockedCount)
        assertTrue(snapshot.achievements.all { it.unlocked })
    }

    @Test
    fun highPolyTruckBuilderProducesFiniteRichMeshesAndAlignedCategorySpecs() {
        val meshes = listOf(
            "caboverShell" to HighPolyTruckBuilder.buildCaboverShellRaw(),
            "caboverTrim" to HighPolyTruckBuilder.buildCaboverTrimRaw(),
            "caboverGlass" to HighPolyTruckBuilder.buildCaboverGlassRaw(),
            "longNoseHood" to HighPolyTruckBuilder.buildLongNoseHoodRaw(),
            "longNoseShell" to HighPolyTruckBuilder.buildLongNoseShellRaw(),
            "longNoseTrim" to HighPolyTruckBuilder.buildLongNoseTrimRaw(),
            "longNoseGlass" to HighPolyTruckBuilder.buildLongNoseGlassRaw(),
            "chassisRigid2Axle" to HighPolyTruckBuilder.buildChassisRaw(isLongNose = false, isThreeAxle = false, isTractor = false),
            "chassisRigid3Axle" to HighPolyTruckBuilder.buildChassisRaw(isLongNose = false, isThreeAxle = true, isTractor = false),
            "chassisTractor4x2" to HighPolyTruckBuilder.buildChassisRaw(isLongNose = false, isThreeAxle = false, isTractor = true),
            "chassisLongNose6x4" to HighPolyTruckBuilder.buildChassisRaw(isLongNose = true, isThreeAxle = true, isTractor = true),
            "rigidCargoBox" to HighPolyTruckBuilder.buildRigidCargoBoxRaw(),
            "brakeAssembly" to HighPolyTruckBuilder.buildBrakeAssemblyRaw(20),
            "rodoarSingle" to HighPolyTruckBuilder.buildRodoarAssemblyRaw(dual = false),
            "rodoarDual" to HighPolyTruckBuilder.buildRodoarAssemblyRaw(dual = true),
        )

        for ((name, raw) in meshes) {
            assertTrue("$name deve ter vértices múltiplos de 3", raw.vertexCount >= 36 && raw.vertexCount % 3 == 0)
            assertEquals(raw.vertexCount * 11, raw.vertices.size)
            for (v in raw.vertices) {
                assertTrue("$name contém valor não-finito", v.isFinite())
            }
        }

        for (cat in TruckCategory.entries) {
            val spec = HighPolyTruckBuilder.rigSpec(cat)
            assertTrue("${cat.name}: frontBumperZ > rearLightZ", spec.frontBumperZ > spec.rearLightZ)
            assertTrue("${cat.name}: frontAxleZ > rearAxle1Z", spec.frontAxleZ > spec.rearAxle1Z)
            assertTrue("${cat.name}: wheelY > 0", spec.wheelY > 0.3f)
            if (cat.canPullSemiTrailer) {
                assertTrue("${cat.name}: fifthWheelZ presente", spec.fifthWheelZ != null)
            }
            if (cat.axleCount >= 3) {
                assertTrue("${cat.name}: 3o eixo presente", spec.rearAxle2Z != null && spec.rearAxle2Z!! < spec.rearAxle1Z)
            }
        }
    }

    @Test
    fun highPolyVehicleMeshFactoryProducesRichHighPolyMeshes() {
        val meshes = listOf(
            "cabinDash" to HighPolyVehicleMeshFactory.buildCabinDashRaw(),
            "cabinInterior" to HighPolyVehicleMeshFactory.buildCabinInteriorRaw(),
            "tireSingle" to HighPolyVehicleMeshFactory.buildTireRaw(dual = false, segments = 36),
            "rimSingle" to HighPolyVehicleMeshFactory.buildRimRaw(dual = false, segments = 32, includeNuts = true),
            "tireDual" to HighPolyVehicleMeshFactory.buildTireRaw(dual = true, segments = 36),
            "rimDual" to HighPolyVehicleMeshFactory.buildRimRaw(dual = true, segments = 32, includeNuts = true),
            "aiTireSingle" to HighPolyVehicleMeshFactory.buildTireRaw(dual = false, segments = 24),
            "aiRimSingle" to HighPolyVehicleMeshFactory.buildRimRaw(dual = false, segments = 20, includeNuts = true),
            "trailerBauBody" to HighPolyVehicleMeshFactory.buildTrailerBauBodyRaw(),
            "trailerBauTrim" to HighPolyVehicleMeshFactory.buildTrailerBauTrimRaw(),
            "trailerGraneleiroBody" to HighPolyVehicleMeshFactory.buildTrailerGraneleiroBodyRaw(),
            "trailerGraneleiroTarp" to HighPolyVehicleMeshFactory.buildTrailerGraneleiroTarpRaw(),
            "trailerTanqueBody" to HighPolyVehicleMeshFactory.buildTrailerTanqueBodyRaw(),
            "trailerTanqueTrim" to HighPolyVehicleMeshFactory.buildTrailerTanqueTrimRaw(),
            "trailerPranchaDeck" to HighPolyVehicleMeshFactory.buildTrailerPranchaDeckRaw(),
            "excavatorYellow" to HighPolyVehicleMeshFactory.buildExcavatorYellowRaw(),
            "excavatorDark" to HighPolyVehicleMeshFactory.buildExcavatorDarkRaw(),
            "trailerCegonhaRack" to HighPolyVehicleMeshFactory.buildCegonhaRackRaw(),
            "aiCarBody" to HighPolyVehicleMeshFactory.buildAiCarBodyRaw(),
            "aiCarGlass" to HighPolyVehicleMeshFactory.buildAiCarGlassRaw(),
            "aiBusBody" to HighPolyVehicleMeshFactory.buildAiBusBodyRaw(),
            "aiBusGlass" to HighPolyVehicleMeshFactory.buildAiBusGlassRaw(),
            "aiTruckCab" to HighPolyVehicleMeshFactory.buildAiTruckCabRaw(),
            "aiTruckBox" to HighPolyVehicleMeshFactory.buildAiTruckBoxRaw(),
        )

        for ((name, raw) in meshes) {
            assertTrue("$name deve ter vértices múltiplos de 3 (${raw.vertexCount})", raw.vertexCount >= 120 && raw.vertexCount % 3 == 0)
            assertEquals(raw.vertexCount * 11, raw.vertices.size)
            for (v in raw.vertices) {
                assertTrue("$name contém valor não-finito", v.isFinite())
            }
        }
        val tireVerts = HighPolyVehicleMeshFactory.buildTireRaw(dual = false, segments = 36).vertexCount
        assertTrue("Pneu 36 segs deve ser High-Poly ($tireVerts verts)", tireVerts >= 2_500)
    }
}
