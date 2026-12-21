package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class DianaLobbyPatterns {
    private DianaLobbyPatterns() {}

    /** OBSERVED, SkyHanni AdvancedPlayerList.kt and TabListReader.kt. */
    static final TextPattern PLAYER = TextPattern.of("tab.diana_lobby.player",
            "\\[(?:§.|[0-9,])*[0-9](?:§.)*] +(?:\\[\\w+\\+*] +)?(?<name>\\w{1,16})(?: +.*)?",
            "[290] Skirtwearer ꀾ♲", "[14] ColombianoGood Ⓑ", "[441] Throwpo ♲", "[164] CalMWolfs ᛝ♲",
            "[393] [YOUTUBE] Remittal Σ♲ (Mage XL)", "[218] nightdives", "[328] vayness ☠",
            "[281] [YOUTUBE] Remittal");
}
