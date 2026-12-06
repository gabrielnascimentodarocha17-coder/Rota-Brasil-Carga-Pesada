package com.example.gl

import android.content.Context
import com.example.sim.TrailerType
import com.example.sim.TruckCategory

/**
 * Catálogo central dos 59 modelos 3D reais do site vinish.dev (CC BY 4.0),
 * pré-otimizados em assets/models (GLB) com cores sRGB e pivôs de rodas separados.
 */
class VinishCpuPack private constructor(
    val models: Map<String, GlbCpuModel>,
) {
    fun get(key: String): GlbCpuModel? = models[key]

    fun uploadToGpu(): VinishGpuPack = VinishGpuPack(this, eagerUploadAll = true)

    companion object {
        @Volatile
        private var cached: VinishCpuPack? = null

        private val ASSET_KEYS = listOf(
            // Carretas e cargas High Poly
            "trailer_bau",
            "trailer_graneleiro",
            "trailer_tanque",
            "trailer_prancha",
            "trailer_cegonha",
            "cargo_excavator",
            // Tráfego IA variado
            "ai_sedan",
            "ai_hatch",
            "ai_pickup",
            "ai_suv",
            "ai_taxi",
            "ai_van",
            "ai_sports",
            "ai_police",
            "ai_ambulance",
            "ai_city_bus",
            "ai_school_bus",
            "ai_coach_bus",
            "ai_box_truck",
            "ai_mixer_truck",
            "ai_tow_truck",
            "ai_garbage_truck",
            // Postos, pedágios, oficinas, galpões e obras
            "station_fuel_canopy",
            "station_fuel_pump",
            "station_kiosk",
            "station_price_pylon",
            "station_toll_plaza",
            "prop_boom_gate",
            "prop_jersey_barrier",
            "prop_barricade",
            "prop_cones",
            "prop_portable_signal",
            "building_warehouse",
            "building_workshop",
            "prop_forklift",
            "prop_pallet_stack",
            "prop_shipping_crate",
            "prop_drum",
            "prop_tool_chest",
            // Cidade, rodovia e placas de sinalização
            "city_apartment",
            "city_office",
            "city_bus_stop",
            "city_street_lamp",
            "sign_curve_ahead",
            "sign_falling_rocks",
            "sign_gantry",
        )

        fun peekCached(): VinishCpuPack? = cached

        fun getOrLoad(context: Context): VinishCpuPack {
            cached?.let { return it }
            synchronized(this) {
                cached?.let { return it }
                val appCtx = context.applicationContext ?: context
                val loaded = HashMap<String, GlbCpuModel>(ASSET_KEYS.size)
                for (key in ASSET_KEYS) {
                    GlbModelLoader.loadCpuModel(appCtx, "$key.glb")?.let { model ->
                        loaded[key] = model
                    }
                }
                return VinishCpuPack(loaded).also { cached = it }
            }
        }
    }
}

class VinishGpuPack(
    private val cpuPack: VinishCpuPack,
    eagerUploadAll: Boolean = false,
) {
    private val models = HashMap<String, GlbGpuModel>(cpuPack.models.size)
    private var uploadsThisFrame = 0
    private var frameUploadBudget = 2

    init {
        if (eagerUploadAll) {
            for ((k, cpu) in cpuPack.models) {
                models[k] = cpu.uploadToGpu()
            }
        }
    }

    private val aiCarKeys = arrayOf(
        "ai_sedan",
        "ai_hatch",
        "ai_pickup",
        "ai_suv",
        "ai_taxi",
        "ai_van",
        "ai_sports",
        "ai_police",
        "ai_ambulance",
    )
    private val aiBusKeys = arrayOf(
        "ai_coach_bus",
        "ai_city_bus",
        "ai_school_bus",
    )
    private val aiTruckKeys = arrayOf(
        "ai_box_truck",
        "ai_mixer_truck",
        "ai_tow_truck",
        "ai_garbage_truck",
    )

    fun beginFrame(maxUploads: Int) {
        uploadsThisFrame = 0
        frameUploadBudget = maxUploads.coerceAtLeast(1)
    }

    fun get(key: String): GlbGpuModel? {
        models[key]?.let { return it }
        if (uploadsThisFrame >= frameUploadBudget) return null
        val cpu = cpuPack.get(key) ?: return null
        val gpu = cpu.uploadToGpu()
        models[key] = gpu
        uploadsThisFrame++
        return gpu
    }

    fun playerTrailer(type: TrailerType): GlbGpuModel? {
        val key = when (type) {
            TrailerType.NENHUM -> return null
            TrailerType.BAU -> "trailer_bau"
            TrailerType.GRANELEIRO, TrailerType.BITREM, TrailerType.RODOTREM -> "trailer_graneleiro"
            TrailerType.TANQUE -> "trailer_tanque"
            TrailerType.PRANCHA -> "trailer_prancha"
            TrailerType.CEGONHA -> "trailer_cegonha"
        }
        return get(key)
    }

    fun aiVehicle(type: Int, id: Int): GlbGpuModel? {
        val pool = when (type) {
            1 -> aiBusKeys
            2 -> aiTruckKeys
            else -> aiCarKeys
        }
        val key = pool[(id and 0x7FFFFFFF) % pool.size]
        return get(key)
    }

    fun release() {
        for (m in models.values) {
            m.release()
        }
        models.clear()
    }
}
