package com.example.world

data class AssetSourceEntry(
    val id: String,
    val platformName: String,
    val categoryLabel: String,
    val licenseLabel: String,
    val engineIntegration: String,
    val inGameRole: String,
)

/**
 * Catálogo central das 10 plataformas de criação 3D, texturas PBR, animações esqueléticas,
 * UI vetorial e sinalização brasileira integradas no motor de Rota Brasil: Carga Pesada.
 */
object AssetEcosystemCatalog {
    val sources: List<AssetSourceEntry> = listOf(
        AssetSourceEntry(
            id = "vinish_dev",
            platformName = "Vinish.dev",
            categoryLabel = "Modelos 3D GLB (59 ativos)",
            licenseLabel = "CC BY 4.0",
            engineIntegration = "VinishAssetPack / HighPolySceneryBuilder",
            inGameRole = "Caminhões, carretas, veículos de tráfego IA, postos de combustível, galpões, sinais, árvores e rochas.",
        ),
        AssetSourceEntry(
            id = "mint_gg",
            platformName = "Mint.gg",
            categoryLabel = "Kits 3D Modulares & Props",
            licenseLabel = "CC BY 4.0 / CC0",
            engineIntegration = "HighPolySceneryBuilder",
            inGameRole = "Props modulares de pátio, contêineres, docas logísticas e composições de áreas industriais.",
        ),
        AssetSourceEntry(
            id = "3dassets_dev",
            platformName = "3DAssets.dev",
            categoryLabel = "Biblioteca 3D Cross-Engine",
            licenseLabel = "CC0 / Open Assets",
            engineIntegration = "MeshPrimitives / HighPolyTruckBuilder / HighPolyVehicleMeshes",
            inGameRole = "Referências geométricas de carrocerias, tanques, rodas e barreiras de rodovia.",
        ),
        AssetSourceEntry(
            id = "1designtool",
            platformName = "1DesignTool",
            categoryLabel = "Ícones & Placas Vetoriais",
            licenseLabel = "Uso Livre / Vetor SVG",
            engineIntegration = "res/drawable + DrivingHudComponents",
            inGameRole = "Ícones chanfrados de HUD, painéis de telemetria e badges geométricos de navegação.",
        ),
        AssetSourceEntry(
            id = "poly_haven",
            platformName = "Poly Haven",
            categoryLabel = "PBR & Iluminação HDRI (ACES)",
            licenseLabel = "CC0 1.0 (Domínio Público)",
            engineIntegration = "ShaderProgram + PbrSurfaceTextures",
            inGameRole = "Mapeamento tonal ACES Filmic, iluminação hemisférica HDR e texturas de asfalto/concreto.",
        ),
        AssetSourceEntry(
            id = "ambientcg",
            platformName = "ambientCG",
            categoryLabel = "Materiais PBR & Rugosidade",
            licenseLabel = "CC0 1.0 (Domínio Público)",
            engineIntegration = "PbrSurfaceTextures (Asphalt/Ground/Concrete)",
            inGameRole = "Mapas tileáveis de asfalto agregado, terra vermelha laterítica, juntas de concreto e micro-rugosidade.",
        ),
        AssetSourceEntry(
            id = "kenney",
            platformName = "Kenney",
            categoryLabel = "Game UI & Kit Rodoviário",
            licenseLabel = "CC0 1.0 (Domínio Público)",
            engineIntegration = "DrivingHudComponents + HighPolySceneryBuilder",
            inGameRole = "Estética tátil dos botões do HUD, medidores limpos e módulos de infraestrutura viária.",
        ),
        AssetSourceEntry(
            id = "wikimedia_commons",
            platformName = "Wikimedia Commons",
            categoryLabel = "Sinalização Oficial DNIT / CONTRAN",
            licenseLabel = "Domínio Público / CC BY-SA",
            engineIntegration = "ic_br_highway_shield + RealisticTopTelemetryBar",
            inGameRole = "Escudos rodoviários brasileiros (BR-101, BR-116, SC-390), marcos quilométricos e placas R-19.",
        ),
        AssetSourceEntry(
            id = "mesh2motion",
            platformName = "Mesh2Motion",
            categoryLabel = "Esqueleto Humanoide & Rigs",
            licenseLabel = "MIT / CC0",
            engineIntegration = "HumanoidRigMesh + Truck3DRenderer",
            inGameRole = "Hierarquia articulada de tronco, cabeça, braços e pernas para motoristas, frentistas e agentes PRF.",
        ),
        AssetSourceEntry(
            id = "actionforge",
            platformName = "ActionForge",
            categoryLabel = "Clipes de Animação Procedural",
            licenseLabel = "Open Motion Clips",
            engineIntegration = "HumanoidAnimator (Walk/Signal/Fuel)",
            inGameRole = "Ciclos de caminhada, sinalização de doca de carga, atendimento em postos e respiração em idle.",
        ),
    )

    fun byId(id: String): AssetSourceEntry? = sources.firstOrNull { it.id == id }
}
