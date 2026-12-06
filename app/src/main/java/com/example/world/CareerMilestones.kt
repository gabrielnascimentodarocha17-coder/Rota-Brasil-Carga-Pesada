package com.example.world

import com.example.data.db.CareerProfileEntity
import com.example.data.db.FreightRecordEntity
import com.example.data.db.GarageEntity
import com.example.data.db.HiredDriverEntity
import com.example.data.db.TruckEntity
import kotlin.math.roundToInt

data class CareerRank(
    val title: String,
    val minXp: Int,
    val minFreights: Int,
)

data class RoadAchievement(
    val id: String,
    val title: String,
    val description: String,
    val unlocked: Boolean,
    val progressText: String,
)

data class CareerSnapshot(
    val rankTitle: String,
    val nextRankTitle: String?,
    val xpInLevel: Int,
    val xpPerLevel: Int,
    val xpRatio: Float,
    val achievements: List<RoadAchievement>,
    val unlockedCount: Int,
)

object CareerMilestones {
    const val XP_PER_LEVEL = 900

    val ranks = listOf(
        CareerRank("Aprendiz da Boleia", minXp = 0, minFreights = 0),
        CareerRank("Estradeiro Júnior", minXp = 450, minFreights = 1),
        CareerRank("Estradeiro Sênior", minXp = 1800, minFreights = 4),
        CareerRank("Mestre das Serras", minXp = 4500, minFreights = 9),
        CareerRank("Magnata da Rodovia", minXp = 9000, minFreights = 16),
    )

    fun evaluate(
        profile: CareerProfileEntity,
        trucks: List<TruckEntity>,
        garages: List<GarageEntity>,
        hiredDrivers: List<HiredDriverEntity>,
        freightHistory: List<FreightRecordEntity>,
    ): CareerSnapshot {
        val currentIndex = ranks.indexOfLast {
            profile.xp >= it.minXp && profile.completedFreights >= it.minFreights
        }.coerceAtLeast(0)
        val currentRank = ranks[currentIndex]
        val nextRank = ranks.getOrNull(currentIndex + 1)

        val safeXp = profile.xp.coerceAtLeast(0)
        val xpInLevel = safeXp % XP_PER_LEVEL
        val xpRatio = (xpInLevel.toFloat() / XP_PER_LEVEL.toFloat()).coerceIn(0f, 1f)

        val bestIntegrity = freightHistory.maxOfOrNull { it.integrityPercent } ?: 0
        val ownedGarages = garages.count { it.owned }
        val ownedTrucks = trucks.count { it.isOwned }
        val kmInt = profile.totalKmDriven.roundToInt().coerceAtLeast(0)

        val achievements = listOf(
            RoadAchievement(
                id = "first_freight",
                title = "Primeira Entrega",
                description = "Conclua seu primeiro frete com NF-e emitida no Brasil.",
                unlocked = profile.completedFreights >= 1,
                progressText = "${profile.completedFreights.coerceAtMost(1)}/1 frete",
            ),
            RoadAchievement(
                id = "km_100",
                title = "100 km na Boleia",
                description = "Percorra 100 km reais pelas rodovias e serras nacionais.",
                unlocked = profile.totalKmDriven >= 100f,
                progressText = "${kmInt.coerceAtMost(100)}/100 km",
            ),
            RoadAchievement(
                id = "intact_95",
                title = "Carga Intacta (95%+)",
                description = "Entregue uma carga com 95% ou mais de integridade na balança.",
                unlocked = bestIntegrity >= 95,
                progressText = if (bestIntegrity >= 95) "Melhor: $bestIntegrity%" else "Melhor: $bestIntegrity%/95%",
            ),
            RoadAchievement(
                id = "company_owner",
                title = "Dono de Transportadora",
                description = "Quite o financiamento e registre sua própria transportadora.",
                unlocked = profile.isCompanyOwner,
                progressText = if (profile.isCompanyOwner) "Empresa ativa" else "Autônomo",
            ),
            RoadAchievement(
                id = "fleet_expanded",
                title = "Frota Expandida",
                description = "Adquira 2 garagens estaduais ou 2 caminhões próprios na frota.",
                unlocked = ownedGarages >= 2 || ownedTrucks >= 2,
                progressText = "$ownedGarages garagens • $ownedTrucks caminhões",
            ),
            RoadAchievement(
                id = "team_boss",
                title = "Patrão de Equipe",
                description = "Contrate pelo menos 1 motorista auxiliar para gerar renda passiva.",
                unlocked = hiredDrivers.isNotEmpty(),
                progressText = "${hiredDrivers.size}/1 motorista",
            ),
        )

        return CareerSnapshot(
            rankTitle = currentRank.title,
            nextRankTitle = nextRank?.title,
            xpInLevel = xpInLevel,
            xpPerLevel = XP_PER_LEVEL,
            xpRatio = xpRatio,
            achievements = achievements,
            unlockedCount = achievements.count { it.unlocked },
        )
    }
}
