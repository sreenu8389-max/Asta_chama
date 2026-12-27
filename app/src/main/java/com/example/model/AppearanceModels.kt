package com.example.model

enum class JiggyAppTheme(
    val title: String,
    val subtitle: String
) {
    HERITAGE_TERRACOTTA("Royal Heritage", "Warm terracotta, cobalt & teak"),
    EMERALD_PALACE("Emerald Marble", "Deep jade marble & antique brass"),
    ROYAL_SAPPHIRE("Midnight Indigo", "Royal sapphire, rose crimson & gold")
}

enum class ThemeModePreference(val label: String) {
    SYSTEM("Auto"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class BoardStyle(
    val title: String,
    val subtitle: String,
    val isPremium: Boolean = false
) {
    CARVED_TEAK_IVORY("Carved Teak & Ivory", "Classic rosewood rim & ivory tiles", isPremium = false),
    GREEN_MARBLE_BRASS("Emerald Marble", "Veined jade marble & antique brass", isPremium = false),
    OBSIDIAN_GOLD("Obsidian & Gold", "Dark slate stone & starlight bevels", isPremium = false),
    SACRED_WATERFALL_TEMPLE(
        "Mahishmati Temple 3D",
        "Carved sandstone, waterfall glow & brass inlays",
        isPremium = true
    ),
    COSMIC_HERO_ARENA(
        "Command Deck 3D",
        "Titanium deck, holo-grid & pulsing arc-core center",
        isPremium = true
    ),
    TURBO_MECHA_SPEEDWAY(
        "Cyber Speedway 3D",
        "Carbon asphalt, neon race chevrons & turbo pit",
        isPremium = true
    )
}

enum class CoinStyle(
    val title: String,
    val subtitle: String,
    val isPremium: Boolean = false,
    val recommendedBoard: BoardStyle? = null
) {
    LACQUERED_CROWN("Royal Guard", "Gold-trimmed army armor & broadsword", isPremium = false),
    FACETED_GEM("Steel Commando", "Platinum visor helm & silver blade", isPremium = false),
    CARVED_WOOD_SHIELD("Heritage Warrior", "Bronze crest armor & battle sword", isPremium = false),
    BULL_RIDER(
        "Trident Bull Rider",
        "Charging bull, swinging Shivlinga mala & walk/run/jump",
        isPremium = true,
        recommendedBoard = BoardStyle.SACRED_WATERFALL_TEMPLE
    ),
    SHIVA_WARRIOR(
        "Shiva Linga Warrior",
        "Epic warrior hoisting sacred Shiva Linga · Waterfall aura",
        isPremium = true,
        recommendedBoard = BoardStyle.SACRED_WATERFALL_TEMPLE
    ),
    COSMIC_HEROES(
        "Super Guardians Pack",
        "4 distinct 3D heroes: Tech Armor, Shield, Hammer & Titan",
        isPremium = true,
        recommendedBoard = BoardStyle.COSMIC_HERO_ARENA
    ),
    MECHA_RACERS(
        "Turbo Mecha Cars",
        "3D supercars w/ nitro flames · Morph to Mecha on 8-jump!",
        isPremium = true,
        recommendedBoard = BoardStyle.TURBO_MECHA_SPEEDWAY
    )
}
