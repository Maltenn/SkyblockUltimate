package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.GoblinPatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.regex.Matcher;
import org.junit.jupiter.api.Test;

class GoblinPatternsTest {
    private static Matcher match(TextPattern pattern, String line) {
        var matcher = pattern.compiled().matcher(line);
        assertTrue(matcher.matches(), line);
        return matcher;
    }

    @Test
    void examplesAndCaptures() {
        for (var pattern : ALL) pattern.examples().forEach(line -> match(pattern, line));
        assertEquals("GOBLIN RAID", match(EVENT_NAME, "Event: GOBLIN RAID").group("event"));
        assertEquals("Goblin Raid", match(EVENT_WIDGET, "Mining Event: Goblin Raid").group("event"));
        assertEquals("Goblin Burrows", match(EVENT_ZONE, "Zone: Goblin Burrows").group("zone"));
        assertEquals("1,240", match(RAID_REMAINING, "Remaining: 1,240 goblins").group("left"));
        var kills = match(RAID_KILLS, "Your kills: 1,085 ☠ (+10)");
        assertEquals("1,085", kills.group("kills"));
        assertEquals("10", kills.group("gained"));
        assertNull(match(RAID_KILLS, "Your kills: 85 ☠").group("gained"));
        assertEquals("5m 30s", match(EVENT_ENDS, "Ends in: 5m 30s").group("duration"));
        assertEquals("Diamond", match(GOLDEN_GOBLIN, "Diamond Goblin").group("kind"));
    }

    @Test
    void excludesOtherEventsAndCommissions() {
        assertFalse(RAID_REMAINING.compiled().matcher("Remaining: 80 Tasty Mithril").matches());
        assertFalse(RAID_REMAINING.compiled().matcher("Remaining: FULL").matches());
        assertFalse(EVENT_NAME.compiled().matcher("Event: Fishing Festival").matches());
        assertFalse(GOLDEN_GOBLIN.compiled().matcher("Goblin").matches());
        assertFalse(GOLDEN_GOBLIN.compiled().matcher("Golden Goblin Slayer").matches());
    }
}
