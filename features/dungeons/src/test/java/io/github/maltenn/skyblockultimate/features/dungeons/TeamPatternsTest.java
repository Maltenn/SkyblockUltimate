package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class TeamPatternsTest {
    @Test
    void examplesAndSidebar() {
        for (var pattern : TeamPatterns.ALL) {
            assertTrue(pattern.examples().size() >= 2);
            for (String example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches());
        }
        var rows = TeamSidebar.read(List.of("[H] Ash 24,180❤", "[A] Oak 1.2k", "[M] Elm DEAD",
                "[T] Bay [Lvl38]", "[B] Sun 254", "Cleared: 45% (210)", "Time Elapsed: 2m 10s",
                "The Catacombs (F7)", "Keys: ■ 1", "Purse: 123,456"));
        assertEquals(5, rows.size());
        assertEquals(24180, rows.get(0).health().orElseThrow());
        assertEquals(1200, rows.get(1).health().orElseThrow());
        assertTrue(rows.get(2).dead());
        assertEquals(38, rows.get(3).level().orElseThrow());
        assertEquals(254, rows.get(4).health().orElseThrow());
    }

    @Test
    void chatAndExtras() {
        var line = TeamPatterns.REVIVED.compiled().matcher("❣ Ash was revived by Bay!");
        assertTrue(line.matches());
        assertEquals("Bay", line.group("by"));
        assertTrue(line.reset("You were revived").matches());
        assertNull(line.group("by"));
        assertTrue(line.reset("Oak has been revived with a stone!").matches());
        assertFalse(line.reset("Party > [MVP+] Name: I got revived").matches());
        assertTrue(TeamPatterns.ULT.compiled().matcher("  Ult Cooldown: 23s").matches());
        assertTrue(TeamPatterns.STONES.compiled().matcher(" Revives: 2").matches());
        // The tab lines Skyblocker captured (DungeonsTabPlaceholder).
        var ult = TeamPatterns.ULT.compiled().matcher(" Ultimate: N/A");
        assertTrue(ult.matches());
        assertEquals("N/A", ult.group("value"));
        var stones = TeamPatterns.STONES.compiled().matcher(" Revive Stones: 0");
        assertTrue(stones.matches());
        assertEquals("0", stones.group("count"));
    }
}
