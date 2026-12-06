package com.example.data

import com.example.data.db.CareerProfileEntity
import com.example.data.db.FineTicketEntity
import com.example.data.db.FreightRecordEntity
import com.example.data.db.GameDao
import com.example.data.db.GarageEntity
import com.example.data.db.HiredDriverEntity
import com.example.data.db.TruckEntity
import com.example.sim.FreightOffer
import com.example.sim.TrailerType
import com.example.sim.TruckCategory
import com.example.world.BrazilMapCatalog
import kotlinx.coroutines.flow.Flow
import kotlin.math.hypot
import kotlin.math.roundToLong

class GameRepository(private val dao: GameDao) {

    val profileFlow: Flow<CareerProfileEntity?> = dao.observeProfile()
    val trucksFlow: Flow<List<TruckEntity>> = dao.observeTrucks()
    val garagesFlow: Flow<List<GarageEntity>> = dao.observeGarages()
    val hiredDriversFlow: Flow<List<HiredDriverEntity>> = dao.observeHiredDrivers()
    val finesFlow: Flow<List<FineTicketEntity>> = dao.observeFines()
    val freightHistoryFlow: Flow<List<FreightRecordEntity>> = dao.observeFreightHistory()

    suspend fun ensureSeeded() {
        if (dao.getProfileOnce() == null) {
            dao.upsertProfile(CareerProfileEntity())
        }
        if (dao.getTrucksOnce().isEmpty()) {
            // Caminhão inicial do patrão (Toco) + catálogo de caminhões disponíveis para financiar/comprar
            dao.insertTruck(
                TruckEntity(
                    modelName = "Estrela 1318 Toco (Patrão)",
                    categoryName = TruckCategory.TOCO.name,
                    fuelLiters = 220f,
                    fuelCapacity = TruckCategory.TOCO.fuelCapacityLiters,
                    isOwned = true,
                    isEmployerTruck = true,
                    paintHex = "#D97706",
                    lameiroText = "FROTA SÃO CRISTÓVÃO",
                )
            )
            dao.insertTruck(
                TruckEntity(
                    modelName = "Urbano 9.160 (3/4 Usado)",
                    categoryName = TruckCategory.TRES_QUARTOS.name,
                    fuelLiters = 150f,
                    fuelCapacity = TruckCategory.TRES_QUARTOS.fuelCapacityLiters,
                    isOwned = false,
                    paintHex = "#E2E8F0",
                    lameiroText = "DEVAGAR SE VAI LONGE",
                )
            )
            dao.insertTruck(
                TruckEntity(
                    modelName = "Bruto 24.280 Truck 6x2",
                    categoryName = TruckCategory.TRUCK.name,
                    fuelLiters = 400f,
                    fuelCapacity = TruckCategory.TRUCK.fuelCapacityLiters,
                    isOwned = false,
                    paintHex = "#1D4ED8",
                    hasRodoar = true,
                    lameiroText = "NA PRESSÃO DO FRETE",
                )
            )
            dao.insertTruck(
                TruckEntity(
                    modelName = "Bandeirante R450 Cavalo 4x2",
                    categoryName = TruckCategory.CAVALO_4X2.name,
                    fuelLiters = 600f,
                    fuelCapacity = TruckCategory.CAVALO_4X2.fuelCapacityLiters,
                    isOwned = false,
                    paintHex = "#DC2626",
                    hasChromeTank = true,
                    hasAuxLights = true,
                    lameiroText = "SÓ DEUS SABE",
                )
            )
            dao.insertTruck(
                TruckEntity(
                    modelName = "Titan V8 580 Cavalo 6x4",
                    categoryName = TruckCategory.CAVALO_6X4.name,
                    fuelLiters = 800f,
                    fuelCapacity = TruckCategory.CAVALO_6X4.fuelCapacityLiters,
                    isOwned = false,
                    paintHex = "#047857",
                    hasChromeTank = true,
                    hasDirectedExhaust = true,
                    hasRodoar = true,
                    hasBullbar = true,
                    hasAuxLights = true,
                    lameiroText = "REI DA SERRA BR",
                )
            )
        }
        if (dao.getGaragesOnce().isEmpty()) {
            val initialGarages = listOf(
                GarageEntity("cwb", "Curitiba", "PR", "Sul", 180_000L, owned = false),
                GarageEntity("spo", "São Paulo", "SP", "Sudeste", 240_000L, owned = false),
                GarageEntity("rio", "Rio de Janeiro", "RJ", "Sudeste", 230_000L, owned = false),
                GarageEntity("bhz", "Belo Horizonte", "MG", "Sudeste", 190_000L, owned = false),
                GarageEntity("poa", "Porto Alegre", "RS", "Sul", 185_000L, owned = false),
                GarageEntity("gyn", "Goiânia", "GO", "Centro-Oeste", 170_000L, owned = false),
                GarageEntity("ssa", "Salvador", "BA", "Nordeste", 175_000L, owned = false),
                GarageEntity("rec", "Recife", "PE", "Nordeste", 165_000L, owned = false),
                GarageEntity("bel", "Belém", "PA", "Norte", 160_000L, owned = false),
                GarageEntity("mao", "Manaus", "AM", "Norte", 200_000L, owned = false),
            )
            dao.upsertGarages(initialGarages)
        }
    }

    suspend fun syncPassiveIncome(): Long {
        val profile = dao.getProfileOnce() ?: return 0L
        val drivers = dao.getHiredDriversOnce()
        if (drivers.isEmpty()) return 0L

        val now = System.currentTimeMillis()
        val elapsedMinutes = ((now - profile.lastPassiveSyncMs) / 60_000L).coerceIn(0L, 1440L)
        if (elapsedMinutes < 1L) return 0L

        // A cada 1 minuto offline rende uma fração proporcional da diária dos motoristas contratados
        val earned = drivers.sumOf { (it.dailyIncomeBrl * elapsedMinutes) / 20L }
        if (earned > 0L) {
            dao.upsertProfile(
                profile.copy(
                    moneyBrl = profile.moneyBrl + earned,
                    lastPassiveSyncMs = now,
                )
            )
        }
        return earned
    }

    suspend fun getProfile(): CareerProfileEntity = dao.getProfileOnce() ?: CareerProfileEntity()

    suspend fun saveProfile(profile: CareerProfileEntity) = dao.upsertProfile(profile)

    suspend fun updateTruck(truck: TruckEntity) = dao.updateTruck(truck)

    suspend fun recordFine(reason: String, amountBrl: Long, locationLabel: String) {
        dao.insertFine(
            FineTicketEntity(
                reason = reason,
                amountBrl = amountBrl,
                locationLabel = locationLabel,
            )
        )
    }

    suspend fun payFine(fine: FineTicketEntity): Boolean {
        val profile = dao.getProfileOnce() ?: return false
        if (profile.moneyBrl < fine.amountBrl || fine.paid) return false
        dao.markFinePaid(fine.id)
        dao.upsertProfile(profile.copy(moneyBrl = profile.moneyBrl - fine.amountBrl))
        return true
    }

    suspend fun financeOrBuyTruck(truck: TruckEntity, financed: Boolean): String? {
        val profile = dao.getProfileOnce() ?: return "Perfil não encontrado"
        val category = runCatching { TruckCategory.valueOf(truck.categoryName) }.getOrDefault(TruckCategory.TOCO)
        val price = if (financed) (category.basePrice * 0.80).roundToLong() else category.basePrice
        val downPayment = if (financed) (price * 0.15).roundToLong() else price

        if (financed && profile.loanRemainingBrl > 0L) {
            return "Quite seu financiamento atual antes de financiar outro caminhão."
        }
        if (profile.moneyBrl < downPayment) {
            return "Saldo insuficiente. Necessário R$ $downPayment."
        }

        val remainingDebt = if (financed) price - downPayment else 0L
        val installment = if (financed) (remainingDebt / 8L).coerceAtLeast(3_500L) else 0L

        dao.updateTruck(truck.copy(isOwned = true, isFinanced = financed))
        dao.upsertProfile(
            profile.copy(
                moneyBrl = profile.moneyBrl - downPayment,
                loanRemainingBrl = profile.loanRemainingBrl + remainingDebt,
                loanInstallmentBrl = if (financed) installment else profile.loanInstallmentBrl,
                activeTruckId = truck.id,
            )
        )
        return null
    }

    suspend fun payLoanInstallment(fullPayoff: Boolean): String? {
        val profile = dao.getProfileOnce() ?: return "Perfil indisponível"
        if (profile.loanRemainingBrl <= 0L) return "Nenhum financiamento em aberto"
        val payment = if (fullPayoff) {
            profile.loanRemainingBrl
        } else {
            profile.loanInstallmentBrl.coerceAtMost(profile.loanRemainingBrl)
        }
        if (profile.moneyBrl < payment) return "Saldo insuficiente para pagar R$ $payment"
        val left = (profile.loanRemainingBrl - payment).coerceAtLeast(0L)
        dao.upsertProfile(
            profile.copy(
                moneyBrl = profile.moneyBrl - payment,
                loanRemainingBrl = left,
                loanInstallmentBrl = if (left == 0L) 0L else profile.loanInstallmentBrl,
            )
        )
        return null
    }

    suspend fun openTransportCompany(companyName: String): String? {
        val profile = dao.getProfileOnce() ?: return "Perfil indisponível"
        if (profile.isCompanyOwner) return null
        if (profile.loanRemainingBrl > 0L) return "Quite o financiamento do caminhão primeiro!"
        val fee = 25_000L
        if (profile.moneyBrl < fee) return "Taxa de registro da transportadora: R$ $fee"
        dao.upsertProfile(
            profile.copy(
                isCompanyOwner = true,
                companyName = companyName.ifBlank { "Transportadora Brasil Sul" },
                moneyBrl = profile.moneyBrl - fee,
            )
        )
        return null
    }

    suspend fun buyGarage(garage: GarageEntity): String? {
        val profile = dao.getProfileOnce() ?: return "Perfil indisponível"
        if (!profile.isCompanyOwner) return "Abra sua própria transportadora primeiro."
        if (garage.owned) return "Garagem já pertence à frota."
        if (profile.moneyBrl < garage.priceBrl) return "Saldo insuficiente (R$ ${garage.priceBrl})."
        dao.updateGarage(garage.copy(owned = true))
        dao.upsertProfile(profile.copy(moneyBrl = profile.moneyBrl - garage.priceBrl))
        return null
    }

    suspend fun hireVirtualDriver(name: String, garage: GarageEntity, truckName: String): String? {
        val profile = dao.getProfileOnce() ?: return "Perfil indisponível"
        if (!garage.owned) return "Compre a garagem de ${garage.cityName} primeiro."
        val hiringFee = 12_000L
        if (profile.moneyBrl < hiringFee) return "Contratação custa R$ $hiringFee."
        dao.insertHiredDriver(
            HiredDriverEntity(
                name = name,
                garageCityId = garage.cityId,
                truckName = truckName,
                skillLevel = 2,
                dailyIncomeBrl = 4_800L,
            )
        )
        dao.upsertProfile(profile.copy(moneyBrl = profile.moneyBrl - hiringFee))
        return null
    }

    suspend fun completeFreight(
        offer: FreightOffer,
        cargoIntegrity: Float,
        kmDriven: Float,
        fatigue: Float? = null,
        hunger: Float? = null,
        gameTimeMinutes: Int? = null,
    ): Long {
        val profile = dao.getProfileOnce() ?: return 0L
        val origin = BrazilMapCatalog.cityById(offer.originCityId)
        val dest = BrazilMapCatalog.cityById(offer.destCityId)
        val integrityRatio = (cargoIntegrity / 100f).coerceIn(0.35f, 1f)
        val gross = (offer.rewardBrl * integrityRatio).roundToLong()
        // Motorista empregado ganha 48% de comissão; dono ganha 100%
        val netPayout = if (profile.isCompanyOwner || profile.loanRemainingBrl > 0L) {
            gross
        } else {
            (gross * 0.48).roundToLong()
        }

        // Deduz parcela automática se houver financiamento ativo
        val autoInstallment = if (profile.loanRemainingBrl > 0L) {
            profile.loanInstallmentBrl.coerceAtMost(profile.loanRemainingBrl).coerceAtMost(netPayout / 2)
        } else 0L

        val newLoan = (profile.loanRemainingBrl - autoInstallment).coerceAtLeast(0L)
        val newXp = profile.xp + (offer.distanceKm.toInt() / 2) + 120
        val newLevel = 1 + newXp / 900

        dao.insertFreightHistory(
            FreightRecordEntity(
                originCityName = "${origin.name}/${origin.stateCode}",
                destCityName = "${dest.name}/${dest.stateCode}",
                cargoName = offer.cargoName,
                trailerTypeName = offer.trailerType.displayName,
                nfeNumber = offer.nfeNumber,
                rewardBrl = netPayout - autoInstallment,
                integrityPercent = cargoIntegrity.toInt().coerceIn(0, 100),
            )
        )

        dao.upsertProfile(
            profile.copy(
                moneyBrl = profile.moneyBrl + netPayout - autoInstallment,
                loanRemainingBrl = newLoan,
                loanInstallmentBrl = if (newLoan == 0L) 0L else profile.loanInstallmentBrl,
                xp = newXp,
                level = newLevel,
                currentCityId = offer.destCityId,
                completedFreights = profile.completedFreights + 1,
                totalKmDriven = profile.totalKmDriven + kmDriven,
                fatigue = fatigue ?: profile.fatigue,
                hunger = hunger ?: profile.hunger,
                gameTimeMinutes = gameTimeMinutes ?: profile.gameTimeMinutes,
            )
        )
        return netPayout - autoInstallment
    }

    fun generateFreightOffers(fromCityId: String, truckCategory: TruckCategory): List<FreightOffer> {
        val origin = BrazilMapCatalog.cityById(fromCityId)
        val availableTrailers = if (truckCategory.canPullSemiTrailer) {
            listOf(
                TrailerType.BAU,
                TrailerType.GRANELEIRO,
                TrailerType.CEGONHA,
                TrailerType.TANQUE,
                TrailerType.PRANCHA,
                TrailerType.BITREM,
                TrailerType.RODOTREM,
            )
        } else {
            listOf(TrailerType.NENHUM)
        }

        val candidates = BrazilMapCatalog.cities.filter { it.id != origin.id }
            .sortedBy { hypot(it.worldX - origin.worldX, it.worldZ - origin.worldZ) }

        val n = candidates.size
        val picks = listOfNotNull(
            candidates.getOrNull(0),
            candidates.getOrNull(1),
            candidates.getOrNull(3),
            candidates.getOrNull(n / 3),
            candidates.getOrNull(n / 2),
            candidates.getOrNull((n * 2) / 3),
            candidates.getOrNull((n - 3).coerceAtLeast(0)),
            candidates.lastOrNull(),
            BrazilMapCatalog.cityById("spo").takeIf { it.id != origin.id },
            BrazilMapCatalog.cityById("rio").takeIf { it.id != origin.id },
            BrazilMapCatalog.cityById("mao").takeIf { it.id != origin.id },
        ).distinctBy { it.id }.take(9)

        val originYard = BrazilMapCatalog.yardByCityId(origin.id)
        return picks.mapIndexed { idx, dest ->
            val worldDist = hypot(dest.worldX - origin.worldX, dest.worldZ - origin.worldZ)
            val km = (worldDist * 1.45f).coerceAtLeast(35f)
            val trailer = availableTrailers[idx % availableTrailers.size]
            val (cargo, weight, fragility, risk) = when (trailer) {
                TrailerType.NENHUM -> Quad("Hortifrúti & Carga Fracionada", 5_400f, 1.35f, idx % 4 == 2)
                TrailerType.BAU -> Quad("Eletrodomésticos & Peças", 18_500f, 1.45f, false)
                TrailerType.GRANELEIRO -> Quad("Soja a Granel Safra BR", 28_000f, 0.70f, idx % 3 == 1)
                TrailerType.CEGONHA -> Quad("Veículos 0km (Cegonha)", 21_000f, 1.65f, false)
                TrailerType.TANQUE -> Quad("Diesel S10 / Etanol", 26_000f, 1.25f, false)
                TrailerType.PRANCHA -> Quad("Escavadeira & Maquinário", 34_000f, 0.85f, idx % 2 == 1)
                TrailerType.BITREM -> Quad("Milho & Fertilizantes", 38_000f, 0.75f, true)
                TrailerType.RODOTREM -> Quad("Celulose / Minério Pesado", 49_000f, 0.65f, true)
            }
            val multiplier = if (trailer.isArticulatedDouble) 22L else if (trailer == TrailerType.NENHUM) 11L else 16L
            val reward = (km.toLong() * multiplier) + 1_250L
            val tag = dest.iconicLandmark ?: origin.iconicLandmark ?: "${originYard.companyName} → ${dest.regionName}"
            FreightOffer(
                id = "fr_${origin.id}_${dest.id}_$idx",
                originCityId = origin.id,
                destCityId = dest.id,
                cargoName = cargo,
                trailerType = trailer,
                cargoWeightKg = weight,
                fragilityFactor = fragility,
                distanceKm = km,
                rewardBrl = reward,
                nfeNumber = "NF-e ${352600 + idx * 417}-${dest.stateCode}",
                iconicRouteTag = tag,
                isOverweightRisk = risk,
            )
        }
    }
}

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
