package com.xkisaport.modelimporter.model

data class CharacterSourceSite(
    val name: String,
    val url: String,
    val description: String,
    val formats: String,
    val tags: List<String>
)

data class GtaCharacterPreset(
    val modelName: String,
    val label: String,
    val role: CharacterRole,
    val note: String
)

object CharacterCatalog {
    val freeCharacterSites: List<CharacterSourceSite> = listOf(
        CharacterSourceSite(
            name = "Mixamo (Adobe)",
            url = "https://www.mixamo.com/#/?page=1&type=Character",
            description = "Koleksi karakter 3D gratis siap pakai dari Adobe dengan pose-T yang rapi untuk MC maupun NPC.",
            formats = "FBX / OBJ (ekspor Blender ke GLB/OBJ)",
            tags = listOf("MC", "NPC", "Gratis", "T-Pose")
        ),
        CharacterSourceSite(
            name = "Sketchfab Free Characters",
            url = "https://sketchfab.com/search?features=downloadable&q=character&sort_by=-likeCount&type=models",
            description = "Ribuan model 3D karakter gratis dengan filter downloadable, banyak tersedia langsung dalam format GLB/glTF & OBJ.",
            formats = "GLB, glTF, OBJ",
            tags = listOf("MC", "NPC", "GLB", "OBJ")
        ),
        CharacterSourceSite(
            name = "Quaternius (CC0)",
            url = "https://quaternius.com/",
            description = "Paket karakter low-poly CC0 gratis dan ringan untuk FPS stabil di XkiSaPort Android.",
            formats = "GLB, OBJ, FBX",
            tags = listOf("NPC", "Low-Poly", "CC0")
        ),
        CharacterSourceSite(
            name = "OpenGameArt.org 3D Characters",
            url = "https://opengameart.org/art-search-advanced?keys=character&field_art_type_tid%5B%5D=10",
            description = "Aset karakter 3D open-source (CC0/CC-BY) cocok untuk modifikasi ped & NPC GTA: SA.",
            formats = "OBJ, BLEND, GLTF",
            tags = listOf("NPC", "Open-Source")
        ),
        CharacterSourceSite(
            name = "Poly Pizza (Characters)",
            url = "https://poly.pizza/search/character",
            description = "Unduh langsung karakter low-poly format GLB/OBJ tanpa login, ukuran file kecil dan cepat.",
            formats = "GLB, OBJ",
            tags = listOf("NPC", "Low-Poly", "GLB")
        ),
        CharacterSourceSite(
            name = "RigModels",
            url = "https://rigmodels.com/index.php?searchkeyword=character",
            description = "Karakter 3D gratis bergaya realistis maupun anime/game untuk dijadikan skin MC atau NPC.",
            formats = "OBJ, GLB, FBX",
            tags = listOf("MC", "NPC", "Anime")
        ),
        CharacterSourceSite(
            name = "Free3D Character Models",
            url = "https://free3d.com/3d-models/characters",
            description = "Katalog besar karakter manusia, polisi, gangster, dan superhero gratis dalam format OBJ.",
            formats = "OBJ, 3DS, DAE",
            tags = listOf("MC", "NPC", "OBJ")
        ),
        CharacterSourceSite(
            name = "CGTrader Free Characters",
            url = "https://www.cgtrader.com/free-3d-models/character",
            description = "Filter model karakter gratis bertekstur lengkap dari berbagai kreator 3D.",
            formats = "OBJ, GLB, FBX",
            tags = listOf("MC", "NPC", "HD")
        )
    )

    val gtaPresets: List<GtaCharacterPreset> = listOf(
        GtaCharacterPreset("player", "CJ / Protagonis Utama (player)", CharacterRole.MC, "Model dasar MC di player.img / ModLoader"),
        GtaCharacterPreset("truth", "The Truth (truth)", CharacterRole.NPC, "Karakter cerita / Skin Selector"),
        GtaCharacterPreset("fam1", "Grove Street Family 1 (fam1)", CharacterRole.NPC, "NPC gangster Grove Street"),
        GtaCharacterPreset("fam2", "Grove Street Family 2 (fam2)", CharacterRole.NPC, "NPC gangster Grove Street"),
        GtaCharacterPreset("fam3", "Grove Street Family 3 (fam3)", CharacterRole.NPC, "NPC gangster Grove Street"),
        GtaCharacterPreset("ballas1", "Ballas 1 (ballas1)", CharacterRole.NPC, "NPC gangster Ballas"),
        GtaCharacterPreset("lapd1", "Polisi Los Santos (lapd1)", CharacterRole.NPC, "NPC polisi LSPD"),
        GtaCharacterPreset("male01", "Warga Pria Umum (male01)", CharacterRole.NPC, "NPC pejalan kaki pria"),
        GtaCharacterPreset("hfyst", "Warga Wanita Muda (hfyst)", CharacterRole.NPC, "NPC pejalan kaki wanita"),
        GtaCharacterPreset("bmycr", "Warga Pria Casual (bmycr)", CharacterRole.NPC, "NPC jalanan Los Santos")
    )
}
