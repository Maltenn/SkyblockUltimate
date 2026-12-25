package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class DianaLobbyPatterns {
    private DianaLobbyPatterns() {}

    /** VERIFIED in our recordings of 2026-12-14 and 2026-12-17; also SkyHanni AdvancedPlayerList.kt and TabListReader.kt. */
    static final TextPattern PLAYER = TextPattern.of("tab.diana_lobby.player",
            "\\[(?:§.|[0-9,])*[0-9](?:§.)*] +(?:\\[\\w+\\+*] +)?(?<name>\\w{1,16})(?: +.*)?",
            "[290] Skirtwearer ꀾ♲", "[14] ColombianoGood Ⓑ", "[441] Throwpo ♲", "[164] CalMWolfs ᛝ♲",
            "[393] [YOUTUBE] Remittal Σ♲ (Mage XL)", "[218] nightdives", "[328] vayness ☠",
            "[281] [YOUTUBE] Remittal");
}
