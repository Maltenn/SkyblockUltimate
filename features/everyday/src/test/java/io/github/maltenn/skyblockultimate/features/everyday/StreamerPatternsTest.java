package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import static io.github.maltenn.skyblockultimate.features.everyday.StreamerPatterns.*;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;

class StreamerPatternsTest {
    static final List<String> NEGATIVE = List.of("Bits: 1,234", "Purse: 1,234,567", "Piggy: 950", "Area: Hub",
            "Server: ", "Sending a visit request...", "Warping...", "Finding player...",
            "[NPC] Name: x: 12, y: 70, z: -30", "[BOSS] Name: 12 70 -30", "From stash: Pufferfish",
            "SB Level: [302] 45/100 XP", "Summer 12", "10:40pm ☀");

    @Test void observed() {
        var catalog = new PatternCatalog();
        catalog.observed("SkyHanni ScoreboardPattern.kt lobbycode, DungeonApi.kt room, Coleweight streamer.js", SIDEBAR);
        catalog.observed("SkyHanni ServerRestartTitle.kt", CLOSING);
        catalog.observed("SkyHanni TabWidget.kt SERVER, Skyblocker ServerWidget.java", TAB);
        catalog.observed("SkyHanni ChatFilter.kt, Coleweight markingLobbies.js", SENDING, REQUEST);
        catalog.observed("SkyHanni ChatFilter.kt, ScoreboardPattern.kt", TOKEN);
        catalog.observed("SkyHanni PlayerChatManager.kt, RareMobWaypointShare.kt, VanquisherWaypointShare.kt, SBO WaypointManager.kt",
                CHANNEL, PRIVATE, PUBLIC, COORDS);
        for (var key : ALL) {
            for (String line : NEGATIVE) assertFalse(catalog.compiled(key).matcher(line).matches(), line);
            for (String line : key.examples()) {
                var m = catalog.compiled(key).matcher(line);
                assertTrue(m.matches(), line);
                if (key == CHANNEL || key == PRIVATE || key == PUBLIC)
                    assertEquals(line.substring(line.indexOf(": ") + 2), m.group("message"));
            }
        }
        var room = SIDEBAR.compiled().matcher("11/15/24 m4F 830,-420");
        assertTrue(room.matches());
        assertEquals("830,-420", room.group("room"));
        assertEquals("11/15/24", room.group("date"));
        assertEquals("m4F", room.group("server"));
        var closing = CLOSING.compiled().matcher("Server closing: 03:11m77A");
        assertTrue(closing.matches());
        assertEquals("03:11", closing.group("time"));
        for (String text : List.of("12 70", "1,234,567", "03:11", "12/14/26", "[302]"))
            assertFalse(COORDS.compiled().matcher(text).find());
        assertFalse(TOKEN.compiled().matcher("mining minion mini m Mithril").find());
    }
}
