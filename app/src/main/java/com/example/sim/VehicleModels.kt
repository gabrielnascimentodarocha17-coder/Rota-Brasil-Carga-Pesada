package com.example.sim

enum class TruckCategory(
    val displayName: String,
    val basePrice: Long,
    val horsepower: Int,
    val massKg: Float,
    val maxAxleWeightKg: Float,
    val fuelCapacityLiters: Float,
    val gearCount: Int,
    val axleCount: Int,
    val canPullSemiTrailer: Boolean,
) {
    TRES_QUARTOS("3/4 Urbano BR", 145_000L, 175, 4_200f, 8_500f, 150f, 6, 2, false),
    TOCO("Toco 4x2 Rodoviário", 220_000L, 240, 6_400f, 16_000f, 275f, 6, 2, false),
    TRUCK("Truck 6x2 Estradeiro", 340_000L, 330, 8_800f, 23_000f, 400f, 10, 3, false),
    CAVALO_4X2("Cavalo Mecânico 4x2", 490_000L, 460, 7_800f, 41_500f, 600f, 12, 2, true),
    CAVALO_6X4("Cavalo Mecânico 6x4 Pesado", 680_000L, 580, 9_500f, 74_000f, 800f, 16, 3, true),
}

enum class TrailerType(
    val displayName: String,
    val tareMassKg: Float,
    val lengthMeters: Float,
    val isArticulatedDouble: Boolean,
    val requiresCavalo: Boolean,
    val cogHeightMeters: Float,
) {
    NENHUM("Sem Implemento (Chassi)", 0f, 0f, false, false, 1.3f),
    BAU("Carreta Baú Seco", 6_500f, 14.5f, false, true, 2.35f),
    GRANELEIRO("Graneleiro 3 Eixos", 7_200f, 13.8f, false, true, 2.15f),
    CEGONHA("Carreta Cegonha", 8_400f, 18.0f, false, true, 2.65f),
    TANQUE("Tanque Combustível", 6_900f, 13.5f, false, true, 2.05f),
    PRANCHA("Prancha Carga Pesada", 8_100f, 15.0f, false, true, 1.65f),
    BITREM("Bitrem 7 Eixos", 12_800f, 19.8f, true, true, 2.25f),
    RODOTREM("Rodotrem 9 Eixos", 16_400f, 25.0f, true, true, 2.30f),
}

enum class CameraMode(val label: String) {
    CABIN("Cabine"),
    CHASE("Externa"),
    FREE_ORBIT("Livre"),
    PHOTO_MODE("Modo Foto"),
}

enum class ControlMode(val label: String) {
    WHEEL("Volante Virtual"),
    ARROWS("Setas"),
    ACCELEROMETER("Acelerômetro"),
    GAMEPAD("Controle BT / OTG"),
}

enum class TransmissionMode(val label: String) {
    AUTO("Automática"),
    MANUAL("Manual"),
}

enum class DrawDistance(val label: String, val meters: Float) {
    LOW("Curta (Econômica)", 320f),
    MEDIUM("Média", 520f),
    HIGH("Longa (Serra)", 800f),
}

enum class PhotoFilter(val label: String) {
    NORMAL("Natural"),
    SUNSET("Pôr do Sol BR"),
    SEPIA("Sépia Estrada"),
    NIGHT_CONTRAST("Noturno Nítido"),
}

data class TruckCustomization(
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
)

data class FreightOffer(
    val id: String,
    val originCityId: String,
    val destCityId: String,
    val cargoName: String,
    val trailerType: TrailerType,
    val cargoWeightKg: Float,
    val fragilityFactor: Float,
    val distanceKm: Float,
    val rewardBrl: Long,
    val nfeNumber: String,
    val iconicRouteTag: String,
    val isOverweightRisk: Boolean = false,
)
