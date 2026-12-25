package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.MilestonePatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class MilestonePatternsTest {
    @Test
    void examplesAndGroups() {
        for (var pattern : ALL) for (String line : pattern.examples())
            assertTrue(pattern.compiled().matcher(line).matches(), line);
        var m = LINE.compiled().matcher(LINE.examples().get(1));
        assertTrue(m.matches());
        assertEquals("Tank", m.group("class"));
        assertEquals("❷", m.group("step"));
        assertEquals("tanked and dealt", m.group("verb"));
        assertEquals("180,000", m.group("amount"));
        assertEquals("16s", m.group("time"));
        var tab = TAB.compiled().matcher(" Your Milestone: ?  ");
        assertTrue(tab.matches());
        assertEquals("?", tab.group("value"));
        for (var p : List.of(OWN_DAMAGE, OWN_HEALING)) {
            var record = p.compiled().matcher(p.examples().getLast());
            assertTrue(record.matches());
            assertEquals("(NEW RECORD!)", record.group("record"));
        }
        assertTrue(DAMAGE.compiled().matcher(" Team Damage Dealt: 5❤   ").matches());
        assertTrue(HEALING.compiled().matcher("Team Healing Done: 12.5k  ").matches());
    }

    @Test
    void variants() {
        for (int i = 0; i < 9; i++) for (char first : new char[]{'1', '❶', '①'}) {
            String glyph = String.valueOf((char) (first + i));
            assertEquals(i + 1, step(glyph).orElseThrow());
            assertTrue(TAB.compiled().matcher("Your Milestone: " + glyph).matches());
            assertTrue(LINE.compiled().matcher("  mage Milestone " + glyph
                    + ": You have dealt 1.25B Total Damage so far! 01m 07s").matches());
        }
        // SkyHanni takes any text after "so far!", so an unknown time must not lose the milestone.
        var odd = LINE.compiled().matcher("Mage Milestone ❷: You have dealt 300,000 Total Damage so far! 1:07");
        assertTrue(odd.matches());
        assertNull(odd.group("time"));
        assertTrue(step("\uE123").isEmpty());
        assertTrue(LINE.compiled().matcher("Mage Milestone \uE123: You have dealt 1M Total Damage so far!").matches());
        assertTrue(TAB.compiled().matcher("Your Milestone: unknown").matches());
    }

    @Test
    void rejects() {
        String line = LINE.examples().getFirst();
        for (String bad : List.of("Party > Bob: " + line, "Guild > Bob: " + line, "[NPC] Mort: " + line,
                line.replace("Mage", "Wizard"), "Mage Milestone ❷", "Milestone: ?", "Crop Milestones:",
                "Damage Dealt: 5", "Healing Done: 5", "Total Damage: 5", "Party > Bob: Total Damage as Mage: 5",
                "Healing: 5", "+10 Experience"))
            for (var p : ALL) assertFalse(p.compiled().matcher(bad).matches(), bad);
    }
}
