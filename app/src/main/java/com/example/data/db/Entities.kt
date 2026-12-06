package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.sim.TruckCustomization

@Entity(tableName = "career_profile")
data class CareerProfileEntity(
    @PrimaryKey val id: Int = 1,
    val driverName: String = "João Silva",
    val companyName: String = "Autônomo (Frota do Patrão)",
    val isCompanyOwner: Boolean = false,
    val moneyBrl: Long = 18_500L,
    val loanRemainingBrl: Long = 0L,
    val loanInstallmentBrl: Long = 0L,
    val xp: Int = 0,
    val level: Int = 1,
    val fatigue: Float = 12f, // 0..100 (100 = exausto)
    val hunger: Float = 15f,  // 0..100 (100 = faminto)
    val currentCityId: String = "lauro",
    val gameTimeMinutes: Int = 460, // 07:40 da manhã
    val activeTruckId: Int = 1,
    val completedFreights: Int = 0,
    val totalKmDriven: Float = 0f,
    val lastPassiveSyncMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "trucks")
data class TruckEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val modelName: String,
    val categoryName: String,
    val fuelLiters: Float,
    val fuelCapacity: Float,
    val engineHealth: Float = 100f,
    val tireHealth: Float = 100f,
    val suspensionHealth: Float = 100f,
    val headlightBroken: Boolean = false,
    val isOwned: Boolean = false,
    val isFinanced: Boolean = false,
    val isEmployerTruck: Boolean = false,
    val paintHex: String = "#1D4ED8",
    val lameiroText: String = "DEUS É FIEL",
    val hasRodoar: Boolean = false,
    val hasChromeTank: Boolean = false,
    val hasDirectedExhaust: Boolean = false,
    val hasBullbar: Boolean = false,
    val hasAuxLights: Boolean = false,
    val hasPxAntenna: Boolean = true,
    val windshieldSticker: String = "FÉ NA ESTRADA",
    val curtainColorHex: String = "#991B1B",
    val hasCabFan: Boolean = true,
    val hasDashGps: Boolean = true,
    val hasThermalCup: Boolean = true,
) {
    fun toCustomization(): TruckCustomization = TruckCustomization(
        paintHex = paintHex,
        lameiroText = lameiroText,
        hasRodoar = hasRodoar,
        hasChromeTank = hasChromeTank,
        hasDirectedExhaust = hasDirectedExhaust,
        hasBullbar = hasBullbar,
        hasAuxLights = hasAuxLights,
        hasPxAntenna = hasPxAntenna,
        windshieldSticker = windshieldSticker,
        curtainColorHex = curtainColorHex,
        hasCabFan = hasCabFan,
        hasDashGps = hasDashGps,
        hasThermalCup = hasThermalCup,
    )
}

@Entity(tableName = "garages")
data class GarageEntity(
    @PrimaryKey val cityId: String,
    val cityName: String,
    val stateCode: String,
    val regionName: String,
    val priceBrl: Long,
    val owned: Boolean = false,
    val capacity: Int = 3,
)

@Entity(tableName = "hired_drivers")
data class HiredDriverEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val garageCityId: String,
    val truckName: String,
    val skillLevel: Int,
    val dailyIncomeBrl: Long,
    val hiredAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "fines")
data class FineTicketEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val reason: String,
    val amountBrl: Long,
    val locationLabel: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val paid: Boolean = false,
)

@Entity(tableName = "freight_history")
data class FreightRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val originCityName: String,
    val destCityName: String,
    val cargoName: String,
    val trailerTypeName: String,
    val nfeNumber: String,
    val rewardBrl: Long,
    val integrityPercent: Int,
    val completedAtMs: Long = System.currentTimeMillis(),
)
