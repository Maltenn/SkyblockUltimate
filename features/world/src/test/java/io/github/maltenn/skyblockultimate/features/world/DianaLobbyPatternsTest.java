package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.DianaLobbyPatterns.PLAYER;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;

class DianaLobbyPatternsTest {
    @Test
    void onlyPlayers() {
        var catalog = new PatternCatalog();
        catalog.observed("SkyHanni AdvancedPlayerList.kt, TabListReader.kt", PLAYER);
        var pattern = catalog.compiled(PLAYER);
        var expected = List.of("Skirtwearer", "ColombianoGood", "Throwpo", "CalMWolfs", "Remittal",
                "nightdives", "vayness", "Remittal");
        assertEquals(expected.size(), PLAYER.examples().size());
        int i = 0;
        for (String row : PLAYER.examples()) {
            var m = pattern.matcher(row);
            assertTrue(m.matches(), row);
            assertEquals(expected.get(i++), m.group("name"));
        }
        assertTrue(pattern.matcher("[§a1,234§r]  [MVP++]  Example_1 \uE03E").matches());
        for (String row : List.of("", "Area:", "Players (24)", "SB Level: [302] 45/100 XP", "[3] !!!"))
            assertFalse(pattern.matcher(row).matches(), row);
    }
}
