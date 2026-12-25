package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class PlayerTagPatterns {
    private PlayerTagPatterns() {}

    /** Source: recordings 2026-12-14 to 2026-12-17 (not committed), SkyHanni MarkedPlayerManager.kt and AdvancedPlayerList.kt; VERIFIED */
    static final TextPattern PLAYER = TextPattern.of("tab.player_tags.player",
            "\\[(?:§.|[0-9,])*[0-9](?:§.)*] +(?:\\[\\w+\\+*] +)?(?<name>[A-Za-z0-9_]{1,16})(?: +.*)?",
            "[290] Skirtwearer ꀾ♲", "[14] ColombianoGood Ⓑ", "[441] Throwpo ♲", "[164] CalMWolfs ᛝ♲",
            "[393] [YOUTUBE] Remittal Σ♲ (Mage XL)", "[218] nightdives", "[328] vayness ☠",
            "[281] [YOUTUBE] Remittal", "[400] HiZe_ ▒", "[318] wings_wacr ᛝ", "[321] botbob21 ᛝ",
            "[42] VoidW_", "[151] Phoenix_325");
    static final List<TextPattern> ALL = List.of(PLAYER);
}
