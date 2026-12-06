package com.example.gl

import com.example.world.BiomeType
import com.example.world.BrazilMapCatalog
import com.example.world.CityUrbanLayout
import com.example.world.CompanyYardSpec
import com.example.world.GarageYardSpec
import com.example.world.ObbSectorStreamer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * Gerador em segundo plano exclusivamente High-Poly de vegetação, rochas,
 * sinalização rodoviária brasileira e arquitetura urbana para os 6 biomas do Brasil.
 */
object HighPolySceneryBuilder {

    fun buildCityBuildingsAndRoofs(
        centerWx: Float,
        centerWz: Float,
        halfSpanMeters: Float,
        layouts: List<CityUrbanLayout>,
        obbStreamer: ObbSectorStreamer,
        facadeBuilder: MeshBuilder,
        roofBuilder: MeshBuilder,
        vinishCpu: VinishCpuPack? = null,
        onAddLight: (x: Float, y: Float, z: Float, radius: Float, r: Float, g: Float, b: Float, power: Float) -> Unit,
    ) {
        val blockCenters = CityUrbanLayout.BLOCK_CENTERS_M
        val palette = arrayOf(
            floatArrayOf(0.48f, 0.45f, 0.42f), // Concreto claro
            floatArrayOf(0.58f, 0.37f, 0.27f), // Terracota / tijolo
            floatArrayOf(0.64f, 0.59f, 0.48f), // Creme colonial
            floatArrayOf(0.28f, 0.35f, 0.44f), // Azul-ardósia
            floatArrayOf(0.37f, 0.39f, 0.42f), // Grafite urbano
            floatArrayOf(0.56f, 0.49f, 0.35f), // Ocre quente
        )
        val centerMx = centerWx * 12f
        val centerMz = centerWz * 12f
        var glbBuildingCount = 0
        val maxGlbBuildings = 18

        for (layout in layouts) {
            val city = layout.city
            val cMx = city.worldX * 12f
            val cMz = city.worldZ * 12f
            if (abs(cMx - centerMx) > halfSpanMeters + 145f || abs(cMz - centerMz) > halfSpanMeters + 145f) {
                continue
            }
            val baseSeed = city.id.hashCode()
            val yaw = layout.headingRad

            for (ix in 0..3) {
                for (iz in 0..3) {
                    if ((ix == 1 && iz == 2) || (ix == 2 && iz == 1)) continue

                    val bxCenter = blockCenters[ix]
                    val bzCenter = blockCenters[iz]
                    val isDowntown = (ix == 1 || ix == 2) && (iz == 1 || iz == 2)
                    val isOficinaBlock = (ix == 1 && iz == 1)

                    fun placeUrbanBuilding(
                        offX: Float, offZ: Float,
                        w: Float, d: Float, h: Float,
                        seed: Int, addLight: Boolean,
                    ) {
                        val lx = bxCenter + offX
                        val lz = bzCenter + offZ
                        val (bwx, bwz) = layout.localToWorld(lx, lz)
                        val bmx = bwx * 12f
                        val bmz = bwz * 12f
                        if (abs(bmx - centerMx) > halfSpanMeters + 25f ||
                            abs(bmz - centerMz) > halfSpanMeters + 25f
                        ) return
                        val by = obbStreamer.sampleTerrainHeight(bwx, bwz)
                        val col = palette[(seed and 0x7FFFFFFF) % palette.size]
                        val style = (seed ushr 3) and 3

                        // Usa apenas os GLBs mais detalhados (apartamento e escritório > 1200 tris) ou edifícios High-Poly escalonados
                        val cityModelKey = when {
                            isDowntown && h > 18f -> "city_office"
                            h >= 12f -> "city_apartment"
                            else -> "city_apartment"
                        }
                        val allowGlb = glbBuildingCount < maxGlbBuildings && h >= 12f && (isDowntown || (seed and 3) == 0)
                        val glbBuilding = if (allowGlb) vinishCpu?.get(cityModelKey) else null
                        if (glbBuilding != null) {
                            glbBuildingCount++
                            val sx = (w * 0.94f) / glbBuilding.widthX
                            val sy = h / glbBuilding.heightY
                            val sz = (d * 0.94f) / glbBuilding.lengthZ
                            glbBuilding.stampInto(
                                mb = facadeBuilder,
                                wx = bmx,
                                wy = by - 0.18f,
                                wz = bmz,
                                yawRad = yaw + if (offX < -10f) PI.toFloat() * 0.5f else if (offX > 10f) -PI.toFloat() * 0.5f else if (offZ < 0f) PI.toFloat() else 0f,
                                scaleX = sx,
                                scaleY = sy,
                                scaleZ = sz,
                                paintR = col[0],
                                paintG = col[1],
                                paintB = col[2],
                            )
                            if ((seed and 7) == 0) {
                                vinishCpu?.get("city_bus_stop")?.let { busStop ->
                                    val stopZ = if (offZ < 0f) -21.0f else 21.0f
                                    val (swx, swz) = layout.localToWorld(bxCenter + offX, bzCenter + stopZ)
                                    val syGround = obbStreamer.sampleTerrainHeight(swx, swz)
                                    busStop.stampInto(
                                        mb = roofBuilder,
                                        wx = swx * 12f,
                                        wy = syGround + 0.10f,
                                        wz = swz * 12f,
                                        yawRad = yaw + if (offZ < 0f) PI.toFloat() else 0f,
                                        scaleX = 0.85f,
                                        scaleY = 0.85f,
                                        scaleZ = 0.85f,
                                    )
                                }
                            } else if ((seed and 15) == 3) {
                                val propKey = if ((seed and 16) == 0) "prop_pallet_stack" else "prop_shipping_crate"
                                vinishCpu?.get(propKey)?.let { prop ->
                                    val sideOff = if (offZ < 0f) -10.4f else 10.4f
                                    val (pwx, pwz) = layout.localToWorld(bxCenter + offX, bzCenter + offZ + sideOff)
                                    val pyGround = obbStreamer.sampleTerrainHeight(pwx, pwz)
                                    prop.stampInto(
                                        mb = roofBuilder,
                                        wx = pwx * 12f,
                                        wy = pyGround + 0.25f,
                                        wz = pwz * 12f,
                                        yawRad = yaw,
                                        scaleX = 0.85f,
                                        scaleY = 0.85f,
                                        scaleZ = 0.85f,
                                    )
                                }
                            }
                        } else {
                            // Arquitetura High-Poly multi-volumes: embasamento comercial, torre chanfrada, frisos e cobertura equipada
                            val podiumH = (h * 0.24f).coerceIn(3.2f, 5.2f)
                            facadeBuilder.addRotatedBeveledBox(
                                bmx, by + (podiumH * 0.5f) - 0.3f, bmz,
                                w * 1.02f, podiumH + 0.6f, d * 1.02f,
                                bevel = 0.22f,
                                yawRad = yaw,
                                r = col[0] * 0.84f, g = col[1] * 0.84f, b = col[2] * 0.84f,
                            )
                            val upperH = (h - podiumH).coerceAtLeast(3.2f)
                            facadeBuilder.addRotatedBeveledBox(
                                bmx, by + podiumH + upperH * 0.5f, bmz,
                                w * 0.92f, upperH, d * 0.92f,
                                bevel = 0.26f,
                                yawRad = yaw,
                                r = col[0], g = col[1], b = col[2],
                            )
                            // Cornija intermediária chanfrada entre térreo e torre
                            roofBuilder.addRotatedBeveledBox(
                                bmx, by + podiumH + 0.14f, bmz,
                                w * 1.05f, 0.34f, d * 1.05f,
                                bevel = 0.09f,
                                yawRad = yaw,
                                r = 0.72f, g = 0.74f, b = 0.76f,
                            )

                            val topY = by + h
                            when {
                                h < 15f && (style == 0 || style == 1) -> {
                                    val roofR = if ((seed and 1) == 0) 0.62f else 0.36f
                                    val roofG = if ((seed and 1) == 0) 0.28f else 0.38f
                                    val roofB = if ((seed and 1) == 0) 0.19f else 0.42f
                                    roofBuilder.addRotatedGableRoof(
                                        bmx, topY, bmz,
                                        w + 0.6f, d + 0.6f, 2.4f,
                                        yaw, roofR, roofG, roofB,
                                        ridgeAlongZ = (seed and 2) == 0,
                                    )
                                }
                                isDowntown && h > 20f -> {
                                    // Coroamento de torre corporativa + heliponto/ático + antenas cilíndricas
                                    val crownH = 3.4f
                                    facadeBuilder.addRotatedBeveledBox(
                                        bmx, topY + crownH * 0.5f, bmz,
                                        w * 0.70f, crownH, d * 0.70f,
                                        bevel = 0.24f,
                                        yawRad = yaw,
                                        r = col[0] * 0.92f, g = col[1] * 0.92f, b = col[2] * 0.92f,
                                    )
                                    roofBuilder.addRotatedBeveledBox(
                                        bmx, topY + crownH + 0.26f, bmz,
                                        w * 0.44f, 0.55f, d * 0.44f,
                                        bevel = 0.12f,
                                        yawRad = yaw,
                                        r = 0.28f, g = 0.31f, b = 0.36f,
                                    )
                                    roofBuilder.addSmoothCylinderSegment(
                                        bmx, topY + crownH + 0.4f, bmz, 0.08f,
                                        bmx, topY + crownH + 4.8f, bmz, 0.03f,
                                        10, 0.78f, 0.80f, 0.84f, capEnd = true,
                                    )
                                }
                                else -> {
                                    // Platibanda chanfrada + caixa d'água cilíndrica + condensador
                                    roofBuilder.addRotatedBeveledBox(
                                        bmx, topY + 0.32f, bmz,
                                        w * 0.96f, 0.64f, d * 0.96f,
                                        bevel = 0.14f,
                                        yawRad = yaw,
                                        r = col[0] * 0.76f, g = col[1] * 0.76f, b = col[2] * 0.76f,
                                    )
                                    roofBuilder.addSmoothCylinderSegment(
                                        bmx + 1.4f, topY + 0.55f, bmz - 1.0f, 1.05f,
                                        bmx + 1.4f, topY + 2.35f, bmz - 1.0f, 1.02f,
                                        14, 0.20f, 0.44f, 0.76f, capStart = true, capEnd = true,
                                    )
                                    roofBuilder.addRotatedBeveledBox(
                                        bmx - 1.5f, topY + 0.88f, bmz + 1.1f,
                                        1.6f, 0.75f, 1.3f, bevel = 0.10f,
                                        yawRad = yaw, r = 0.66f, g = 0.69f, b = 0.73f,
                                    )
                                }
                            }
                        }

                        if (addLight) {
                            onAddLight(bmx, by + 4.5f, bmz, 28f, 1.0f, 0.86f, 0.58f, 1.7f)
                        }
                    }

                    val blockSeed = baseSeed * 31 + ix * 17 + iz * 53
                    for (slot in intArrayOf(-1, 0, 1)) {
                        val hS = 9f + (((blockSeed + slot * 19) ushr 2) and 7) * (if (isDowntown) 3.2f else 1.8f)
                        val hN = 9f + (((blockSeed + slot * 37) ushr 3) and 7) * (if (isDowntown) 3.0f else 1.7f)
                        val bw = 11.4f + ((blockSeed + slot) and 1) * 1.2f
                        val bd = 9.2f
                        placeUrbanBuilding(slot * 12.6f, -15.4f, bw, bd, hS, blockSeed + slot, slot == 1 && isDowntown)
                        placeUrbanBuilding(slot * 12.6f, 15.4f, bw, bd, hN, blockSeed + slot + 3, false)
                    }
                    for (slot in intArrayOf(-1, 1)) {
                        val hW = 8.5f + (((blockSeed + slot * 41) ushr 4) and 7) * (if (isDowntown) 2.6f else 1.5f)
                        placeUrbanBuilding(-15.4f, slot * 5.6f, 9.0f, 9.6f, hW, blockSeed + slot + 5, false)
                    }
                    if (!isOficinaBlock) {
                        for (slot in intArrayOf(-1, 1)) {
                            val hE = 8.5f + (((blockSeed + slot * 61) ushr 5) and 7) * (if (isDowntown) 2.6f else 1.5f)
                            placeUrbanBuilding(15.4f, slot * 5.6f, 9.0f, 9.6f, hE, blockSeed + slot + 7, false)
                        }
                        val towerH = if (isDowntown) {
                            26f + ((blockSeed ushr 6) and 7) * 3.4f
                        } else {
                            12f + ((blockSeed ushr 6) and 5) * 2.2f
                        }
                        placeUrbanBuilding(0f, 0f, 14.5f, 14.5f, towerH, blockSeed + 2, isDowntown)
                    }
                }
            }
        }
    }

    fun buildBiomeSceneryAndSigns(
        centerMx: Float,
        centerMz: Float,
        halfSpan: Float,
        layouts: List<CityUrbanLayout>,
        yards: List<CompanyYardSpec>,
        garages: List<GarageYardSpec>,
        obbStreamer: ObbSectorStreamer,
        propsBuilder: MeshBuilder,
        foliageBuilder: MeshBuilder,
        vinishCpu: VinishCpuPack? = null,
    ) {
        val cell = 24f
        val startX = floor((centerMx - halfSpan * 0.88f) / cell).toInt()
        val endX = ceil((centerMx + halfSpan * 0.88f) / cell).toInt()
        val startZ = floor((centerMz - halfSpan * 0.88f) / cell).toInt()
        val endZ = ceil((centerMz + halfSpan * 0.88f) / cell).toInt()

        fun stampModel(
            key: String,
            mx: Float, groundY: Float, mz: Float,
            yaw: Float, s: Float,
            builder: MeshBuilder,
            embedY: Float = 0.08f,
        ): Boolean {
            val m = vinishCpu?.get(key) ?: return false
            m.stampInto(
                mb = builder,
                wx = mx,
                wy = groundY,
                wz = mz,
                yawRad = yaw,
                scaleX = s,
                scaleY = s,
                scaleZ = s,
                groundShiftY = -m.minY - embedY,
            )
            return true
        }

        for (iz in startZ..endZ) {
            for (ix in startX..endX) {
                val h = ((ix * 73856093) xor (iz * 19349663))
                if ((h and 3) != 0) continue

                val jitterX = ((h ushr 3) and 0xF) / 16f * cell * 0.72f
                val jitterZ = ((h ushr 7) and 0xF) / 16f * cell * 0.72f
                val mx = ix * cell + jitterX
                val mz = iz * cell + jitterZ
                val wx = mx / 12f
                val wz = mz / 12f

                var insideCity = false
                for (cIdx in layouts.indices) {
                    if (layouts[cIdx].isInsideRing(wx, wz, marginM = 10f)) {
                        insideCity = true
                        break
                    }
                }
                if (insideCity) continue

                val road = BrazilMapCatalog.nearestRoadPoint(wx, wz)
                val distRoadM = road.distanceFromCenter * 12f
                if (distRoadM < 9.2f) continue
                if (yards.any { it.isInsideYard(wx, wz) } || garages.any { it.isInsideYard(wx, wz) }) continue

                val groundY = obbStreamer.sampleTerrainHeight(wx, wz)
                val biome = BrazilMapCatalog.classifyBiome(wx, wz)

                // Placas rodoviárias e pórticos High-Poly
                if (distRoadM in 9.2f..13.5f) {
                    val signKind = (h ushr 12) and 7
                    if (signKind == 0) {
                        if (!stampModel("sign_curve_ahead", mx, groundY, mz, road.roadHeadingRad, 1.25f, propsBuilder, embedY = 0.05f)) {
                            val yaw = road.roadHeadingRad
                            propsBuilder.addSmoothCylinderSegment(mx, groundY, mz, 0.06f, mx, groundY + 2.65f, mz, 0.055f, 12, 0.68f, 0.72f, 0.76f)
                            propsBuilder.addRotatedBeveledBox(mx, groundY + 2.35f, mz, 0.90f, 0.90f, 0.08f, 0.02f, yaw, 0.96f, 0.74f, 0.06f)
                        }
                    } else if (signKind == 1) {
                        if (!stampModel("sign_falling_rocks", mx, groundY, mz, road.roadHeadingRad, 1.25f, propsBuilder, embedY = 0.05f)) {
                            val yaw = road.roadHeadingRad
                            val rx = cos(yaw) * 0.9f
                            val rz = -sin(yaw) * 0.9f
                            propsBuilder.addSmoothCylinderSegment(mx - rx, groundY, mz - rz, 0.065f, mx - rx, groundY + 3.65f, mz - rz, 0.055f, 12, 0.68f, 0.72f, 0.76f)
                            propsBuilder.addSmoothCylinderSegment(mx + rx, groundY, mz + rz, 0.065f, mx + rx, groundY + 3.65f, mz + rz, 0.055f, 12, 0.68f, 0.72f, 0.76f)
                            propsBuilder.addRotatedBeveledBox(mx, groundY + 3.05f, mz, 2.4f, 1.35f, 0.10f, 0.03f, yaw, 0.06f, 0.48f, 0.24f)
                        }
                    } else if (signKind == 2) {
                        val gantry = vinishCpu?.get("sign_gantry")
                        if (gantry != null && (h and 32) == 0) {
                            val gx = road.roadX * 12f
                            val gz = road.roadZ * 12f
                            val gy = obbStreamer.sampleTerrainHeight(road.roadX, road.roadZ)
                            gantry.stampInto(
                                mb = propsBuilder,
                                wx = gx,
                                wy = gy,
                                wz = gz,
                                yawRad = road.roadHeadingRad + (PI.toFloat() * 0.5f),
                                scaleX = 0.58f,
                                scaleY = 0.58f,
                                scaleZ = 0.58f,
                                groundShiftY = -gantry.minY - 0.12f,
                            )
                        } else if (!stampModel("sign_curve_ahead", mx, groundY, mz, road.roadHeadingRad, 1.20f, propsBuilder, embedY = 0.05f)) {
                            val yaw = road.roadHeadingRad
                            propsBuilder.addSmoothCylinderSegment(mx, groundY, mz, 0.06f, mx, groundY + 2.65f, mz, 0.052f, 12, 0.68f, 0.72f, 0.76f)
                            propsBuilder.addRotatedTaperedBox(mx, groundY + 2.00f, mz, 0.04f, 0.08f, 1.04f, 0.08f, 0.52f, yaw, 0.96f, 0.74f, 0.06f)
                        }
                    } else if (signKind == 3) {
                        // Marco Quilométrico DNIT verde/branco chanfrado
                        val yaw = road.roadHeadingRad
                        propsBuilder.addRotatedBeveledBox(mx, groundY + 0.55f, mz, 0.34f, 1.15f, 0.14f, 0.03f, yaw, 0.06f, 0.44f, 0.22f)
                        propsBuilder.addRotatedBeveledBox(mx, groundY + 0.88f, mz, 0.30f, 0.26f, 0.15f, 0.02f, yaw, 0.94f, 0.95f, 0.96f)
                    } else if (signKind == 4) {
                        // Placa R-19 rodoviária circular High-Poly
                        val yaw = road.roadHeadingRad
                        propsBuilder.addSmoothCylinderSegment(mx, groundY, mz, 0.055f, mx, groundY + 2.55f, mz, 0.05f, 12, 0.70f, 0.73f, 0.77f)
                        propsBuilder.addRotatedBeveledBox(mx, groundY + 2.30f, mz, 0.82f, 0.82f, 0.08f, 0.16f, yaw, 0.86f, 0.14f, 0.14f)
                        propsBuilder.addRotatedBeveledBox(mx, groundY + 2.30f, mz, 0.64f, 0.64f, 0.09f, 0.12f, yaw, 0.96f, 0.96f, 0.97f)
                    }
                    continue
                }

                val scale = 0.85f + ((h ushr 14) and 7) * 0.14f
                val yaw = (((h ushr 18) and 0xFF) / 255f) * 2f * PI.toFloat()

                // Vegetação e rochas 100% High-Poly (troncos curvos 12 segs + copas suaves 8x14 + palmeiras arqueadas)
                when (biome) {
                    BiomeType.MATA_ATLANTICA -> {
                        if ((h and 16) == 0) {
                            addMataAtlanticaTree(mx, groundY, mz, scale, h, propsBuilder, foliageBuilder)
                        } else {
                            addSmoothBoulder(mx, groundY, mz, scale * 1.15f, h, 0.36f, 0.35f, 0.33f, foliageBuilder)
                        }
                    }
                    BiomeType.AMAZONIA -> {
                        if ((h and 16) == 0) {
                            addAmazoniaGiantTree(mx, groundY, mz, scale * 1.18f, h, propsBuilder, foliageBuilder)
                        } else {
                            addPalmTree(mx, groundY, mz, scale * 1.08f, yaw, tilt = 0.22f, propsBuilder, foliageBuilder)
                        }
                    }
                    BiomeType.CERRADO -> {
                        when ((h ushr 4) and 3) {
                            0, 1 -> addCerradoTree(mx, groundY, mz, scale, h, propsBuilder, foliageBuilder)
                            2 -> addTermiteMound(mx, groundY, mz, scale, h, propsBuilder)
                            else -> addSmoothBoulder(mx, groundY, mz, scale * 0.95f, h, 0.50f, 0.34f, 0.22f, foliageBuilder)
                        }
                    }
                    BiomeType.CAATINGA -> {
                        if ((h and 16) == 0) {
                            addMandacaruCactus(mx, groundY, mz, scale, yaw, foliageBuilder)
                        } else {
                            addSmoothBoulder(mx, groundY, mz, scale * 1.2f, h, 0.54f, 0.43f, 0.31f, foliageBuilder)
                        }
                    }
                    BiomeType.PAMPAS -> {
                        if ((h and 32) == 0) {
                            addAraucariaTree(mx, groundY, mz, scale * 1.15f, h, propsBuilder, foliageBuilder)
                        } else {
                            addSmoothBoulder(mx, groundY, mz, scale * 0.95f, h, 0.34f, 0.34f, 0.32f, foliageBuilder)
                        }
                    }
                    BiomeType.LITORAL -> {
                        if ((h and 16) == 0) {
                            addPalmTree(mx, groundY, mz, scale * 1.12f, yaw, tilt = 0.58f, propsBuilder, foliageBuilder)
                        } else {
                            addSmoothBoulder(mx, groundY, mz, scale * 1.15f, h, 0.44f, 0.42f, 0.39f, foliageBuilder)
                        }
                    }
                }
            }
        }
    }

    private fun addMataAtlanticaTree(
        mx: Float, groundY: Float, mz: Float, scale: Float, seed: Int,
        trunks: MeshBuilder, foliage: MeshBuilder,
    ) {
        trunks.addSmoothCylinderSegment(
            mx, groundY - 0.25f, mz, 0.44f * scale,
            mx + 0.14f * scale, groundY + 3.9f * scale, mz - 0.08f * scale, 0.22f * scale,
            12, 0.34f, 0.22f, 0.13f, shade0 = 0.62f, shade1 = 0.96f,
        )
        trunks.addSmoothCylinderSegment(
            mx + 0.12f * scale, groundY + 3.1f * scale, mz - 0.06f * scale, 0.18f * scale,
            mx + 0.92f * scale, groundY + 4.9f * scale, mz - 0.45f * scale, 0.09f * scale,
            10, 0.36f, 0.24f, 0.15f,
        )
        trunks.addSmoothCylinderSegment(
            mx + 0.10f * scale, groundY + 3.3f * scale, mz - 0.05f * scale, 0.16f * scale,
            mx - 0.78f * scale, groundY + 4.6f * scale, mz + 0.62f * scale, 0.08f * scale,
            10, 0.36f, 0.24f, 0.15f,
        )
        foliage.addSmoothOrganicCluster(mx, groundY + 4.5f * scale, mz, 2.45f * scale, 1.85f * scale, 2.35f * scale, 8, 14, seed, 0.16f, 0.09f, 0.35f, 0.14f)
        foliage.addSmoothOrganicCluster(mx + 0.95f * scale, groundY + 5.5f * scale, mz - 0.5f * scale, 1.78f * scale, 1.48f * scale, 1.75f * scale, 8, 14, seed + 17, 0.16f, 0.12f, 0.42f, 0.17f)
        foliage.addSmoothOrganicCluster(mx - 0.82f * scale, groundY + 5.1f * scale, mz + 0.68f * scale, 1.62f * scale, 1.40f * scale, 1.60f * scale, 7, 12, seed + 41, 0.15f, 0.08f, 0.39f, 0.15f)
        foliage.addSmoothOrganicCluster(mx + 0.1f * scale, groundY + 6.1f * scale, mz + 0.1f * scale, 1.35f * scale, 1.15f * scale, 1.35f * scale, 6, 12, seed + 73, 0.14f, 0.14f, 0.46f, 0.19f)
    }

    private fun addAmazoniaGiantTree(
        mx: Float, groundY: Float, mz: Float, scale: Float, seed: Int,
        trunks: MeshBuilder, foliage: MeshBuilder,
    ) {
        trunks.addSmoothCylinderSegment(
            mx, groundY - 0.35f, mz, 0.68f * scale,
            mx, groundY + 6.2f * scale, mz, 0.28f * scale,
            14, 0.31f, 0.20f, 0.12f, shade0 = 0.58f, shade1 = 0.96f,
        )
        for (b in 0 until 4) {
            val a = b * (2f * PI.toFloat() / 4f) + (seed and 7) * 0.4f
            trunks.addSmoothCylinderSegment(
                mx + cos(a) * 0.85f * scale, groundY - 0.2f, mz + sin(a) * 0.85f * scale, 0.24f * scale,
                mx + cos(a) * 0.32f * scale, groundY + 1.8f * scale, mz + sin(a) * 0.32f * scale, 0.12f * scale,
                10, 0.29f, 0.19f, 0.11f,
            )
        }
        foliage.addSmoothOrganicCluster(mx, groundY + 6.5f * scale, mz, 3.45f * scale, 2.00f * scale, 3.35f * scale, 8, 16, seed, 0.18f, 0.07f, 0.31f, 0.12f)
        foliage.addSmoothOrganicCluster(mx - 1.15f * scale, groundY + 7.5f * scale, mz + 0.82f * scale, 2.30f * scale, 1.55f * scale, 2.20f * scale, 8, 14, seed + 29, 0.16f, 0.11f, 0.39f, 0.15f)
        foliage.addSmoothOrganicCluster(mx + 1.25f * scale, groundY + 7.2f * scale, mz - 0.75f * scale, 2.05f * scale, 1.40f * scale, 1.95f * scale, 7, 14, seed + 53, 0.15f, 0.09f, 0.36f, 0.14f)
    }

    private fun addCerradoTree(
        mx: Float, groundY: Float, mz: Float, scale: Float, seed: Int,
        trunks: MeshBuilder, foliage: MeshBuilder,
    ) {
        val isIpeAmarelo = (seed and 0xE0) == 0
        val crownR = if (isIpeAmarelo) 0.92f else 0.25f
        val crownG = if (isIpeAmarelo) 0.72f else 0.41f
        val crownB = if (isIpeAmarelo) 0.08f else 0.15f

        val p1x = mx + 0.32f * scale; val p1y = groundY + 1.70f * scale; val p1z = mz - 0.18f * scale
        val p2x = mx + 0.08f * scale; val p2y = groundY + 2.95f * scale; val p2z = mz + 0.12f * scale
        trunks.addSmoothCylinderSegment(mx, groundY - 0.2f, mz, 0.28f * scale, p1x, p1y, p1z, 0.18f * scale, 12, 0.36f, 0.26f, 0.16f, shade0 = 0.65f)
        trunks.addSmoothCylinderSegment(p1x, p1y, p1z, 0.17f * scale, p2x, p2y, p2z, 0.11f * scale, 12, 0.36f, 0.26f, 0.16f)
        trunks.addSmoothCylinderSegment(p1x, p1y, p1z, 0.13f * scale, p1x + 0.75f * scale, p1y + 1.1f * scale, p1z - 0.45f * scale, 0.06f * scale, 10, 0.36f, 0.26f, 0.16f)

        foliage.addSmoothOrganicCluster(p2x, groundY + 3.10f * scale, p2z, 2.25f * scale, 1.12f * scale, 2.05f * scale, 8, 14, seed, 0.18f, crownR, crownG, crownB)
        foliage.addSmoothOrganicCluster(p1x + 0.75f * scale, groundY + 2.85f * scale, p1z - 0.45f * scale, 1.35f * scale, 0.85f * scale, 1.30f * scale, 7, 12, seed + 19, 0.16f, crownR * 0.94f, crownG * 0.96f, crownB)
    }

    private fun addAraucariaTree(
        mx: Float, groundY: Float, mz: Float, scale: Float, seed: Int,
        trunks: MeshBuilder, foliage: MeshBuilder,
    ) {
        trunks.addSmoothCylinderSegment(mx, groundY - 0.2f, mz, 0.36f * scale, mx, groundY + 6.4f * scale, mz, 0.17f * scale, 12, 0.35f, 0.24f, 0.15f, shade0 = 0.62f)
        foliage.addSmoothOrganicCluster(mx, groundY + 6.3f * scale, mz, 3.15f * scale, 0.65f * scale, 3.15f * scale, 7, 16, seed, 0.10f, 0.10f, 0.33f, 0.15f)
        foliage.addSmoothOrganicCluster(mx, groundY + 7.1f * scale, mz, 2.15f * scale, 0.54f * scale, 2.15f * scale, 7, 16, seed + 13, 0.09f, 0.13f, 0.40f, 0.18f)
    }

    private fun addPalmTree(
        mx: Float, groundY: Float, mz: Float, scale: Float, yaw: Float, tilt: Float,
        trunks: MeshBuilder, foliage: MeshBuilder,
    ) {
        val dx = cos(yaw) * tilt * scale
        val dz = sin(yaw) * tilt * scale
        val x1 = mx + dx * 0.22f; val y1 = groundY + 1.5f * scale; val z1 = mz + dz * 0.22f
        val x2 = mx + dx * 0.50f; val y2 = groundY + 3.0f * scale; val z2 = mz + dz * 0.50f
        val x3 = mx + dx * 0.80f; val y3 = groundY + 4.4f * scale; val z3 = mz + dz * 0.80f
        val topX = mx + dx * 1.08f; val topY = groundY + 5.8f * scale; val topZ = mz + dz * 1.08f
        trunks.addSmoothCylinderSegment(mx, groundY - 0.2f, mz, 0.24f * scale, x1, y1, z1, 0.19f * scale, 12, 0.44f, 0.32f, 0.20f, shade0 = 0.64f)
        trunks.addSmoothCylinderSegment(x1, y1, z1, 0.19f * scale, x2, y2, z2, 0.16f * scale, 12, 0.46f, 0.33f, 0.21f)
        trunks.addSmoothCylinderSegment(x2, y2, z2, 0.16f * scale, x3, y3, z3, 0.13f * scale, 12, 0.47f, 0.34f, 0.21f)
        trunks.addSmoothCylinderSegment(x3, y3, z3, 0.13f * scale, topX, topY, topZ, 0.11f * scale, 12, 0.48f, 0.35f, 0.22f)

        val frondCount = 10
        for (f in 0 until frondCount) {
            val fa = yaw + f * (2f * PI.toFloat() / frondCount)
            val fx = cos(fa)
            val fz = sin(fa)
            val sx = -fz * 0.36f * scale
            val sz = fx * 0.36f * scale
            val m1X = topX + fx * 0.90f * scale; val m1Y = topY + 0.52f * scale; val m1Z = topZ + fz * 0.90f * scale
            val m2X = topX + fx * 1.75f * scale; val m2Y = topY + 0.22f * scale; val m2Z = topZ + fz * 1.75f * scale
            val tipX = topX + fx * 2.60f * scale; val tipY = topY - 0.72f * scale; val tipZ = topZ + fz * 2.60f * scale
            foliage.addTriangle(topX, topY, topZ, m1X + sx, m1Y, m1Z + sz, m1X - sx, m1Y, m1Z - sz, 0.14f, 0.48f, 0.17f)
            foliage.addQuad(m1X + sx, m1Y, m1Z + sz, m2X + sx * 0.72f, m2Y, m2Z + sz * 0.72f, m2X - sx * 0.72f, m2Y, m2Z - sz * 0.72f, m1X - sx, m1Y, m1Z - sz, 0.17f, 0.54f, 0.19f)
            foliage.addTriangle(m2X + sx * 0.72f, m2Y, m2Z + sz * 0.72f, tipX, tipY, tipZ, m2X - sx * 0.72f, m2Y, m2Z - sz * 0.72f, 0.20f, 0.58f, 0.21f)
        }
    }

    private fun addMandacaruCactus(
        mx: Float, groundY: Float, mz: Float, scale: Float, yaw: Float,
        foliage: MeshBuilder,
    ) {
        val rx = cos(yaw); val rz = -sin(yaw)
        foliage.addSmoothCylinderSegment(mx, groundY - 0.1f, mz, 0.23f * scale, mx, groundY + 3.35f * scale, mz, 0.19f * scale, 14, 0.18f, 0.46f, 0.20f, shade0 = 0.68f, capEnd = true)
        val rElbowX = mx + rx * 0.72f * scale; val rElbowZ = mz + rz * 0.72f * scale
        foliage.addSmoothCylinderSegment(mx, groundY + 1.60f * scale, mz, 0.14f * scale, rElbowX, groundY + 1.75f * scale, rElbowZ, 0.14f * scale, 12, 0.18f, 0.46f, 0.20f)
        foliage.addSmoothCylinderSegment(rElbowX, groundY + 1.75f * scale, rElbowZ, 0.14f * scale, rElbowX, groundY + 3.05f * scale, rElbowZ, 0.12f * scale, 12, 0.20f, 0.50f, 0.22f, capEnd = true)
        val lElbowX = mx - rx * 0.62f * scale; val lElbowZ = mz - rz * 0.62f * scale
        foliage.addSmoothCylinderSegment(mx, groundY + 1.15f * scale, mz, 0.13f * scale, lElbowX, groundY + 1.28f * scale, lElbowZ, 0.13f * scale, 12, 0.18f, 0.46f, 0.20f)
        foliage.addSmoothCylinderSegment(lElbowX, groundY + 1.28f * scale, lElbowZ, 0.13f * scale, lElbowX, groundY + 2.35f * scale, lElbowZ, 0.11f * scale, 12, 0.20f, 0.50f, 0.22f, capEnd = true)
    }

    private fun addTermiteMound(
        mx: Float, groundY: Float, mz: Float, scale: Float, seed: Int,
        props: MeshBuilder,
    ) {
        props.addSmoothOrganicCluster(mx, groundY + 0.55f * scale, mz, 0.85f * scale, 0.95f * scale, 0.85f * scale, 7, 12, seed, 0.20f, 0.54f, 0.32f, 0.18f, aoBottom = 0.62f)
    }

    private fun addSmoothBoulder(
        mx: Float, groundY: Float, mz: Float, scale: Float, seed: Int,
        r: Float, g: Float, b: Float,
        rockBuilder: MeshBuilder,
    ) {
        rockBuilder.addSmoothOrganicCluster(mx, groundY + 0.38f * scale, mz, 1.45f * scale, 0.88f * scale, 1.18f * scale, 8, 14, seed, 0.24f, r, g, b, aoBottom = 0.56f)
    }
}
