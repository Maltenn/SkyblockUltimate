package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.ProfileIconPatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProfileIconPatternsTest {
    @Test
    void catalogueAndEnvelopes() {
        var catalog = new PatternCatalog();
        catalog.observed("SkyHanni AdvancedPlayerList.kt, TabListReader.kt, DungeonApi.kt, HypixelData.kt", PLAYER);
        catalog.observed("SkyHanni PlayerChatManager.kt", PUBLIC, CHANNEL, PRIVATE);
        catalog.unverified(STRANDED_ICON);
        for (var pattern : ALL) {
            for (var line : pattern.examples()) assertTrue(catalog.compiled(pattern).matcher(line).matches(), line);
            for (var line : List.of("[NPC] Fetchur: hello", "[BOSS] Livid: ...", "From stash: Wheat",
                    "From stash: Pufferfish", "SB Level: [302] 45/100 XP", "Players (24)")) {
                assertFalse(catalog.compiled(pattern).matcher(line).matches(), line);
            }
        }
    }

    @Test
    void capturesSuffixThroughEmblemsAndDungeonClasses() {
        String[] names = {"Skirtwearer", "ColombianoGood", "Throwpo", "CalMWolfs", "Remittal",
                "nightdives", "vayness", "Remittal"};
        String[] icons = {"♲", "Ⓑ", "♲", "♲", "♲", null, null, null};
        int i = 0;
        for (var line : PLAYER.examples()) {
            var match = PLAYER.compiled().matcher(line);
            assertTrue(match.matches());
            assertEquals(names[i], match.group("name"));
            assertEquals(icons[i++], match.group("icon"));
        }
    }
}
