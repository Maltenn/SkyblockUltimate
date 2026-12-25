package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.Sidebar;
import java.util.List;
import org.junit.jupiter.api.Test;

class SlayerTrackerTest {
    private static SlayerTracker.Quest quest(String progress) {
        List<String> lines = List.of("Slayer Quest", "Revenant Horror V", progress);
        return SlayerTracker.quest(new Sidebar("SKYBLOCK", lines, List.of(lines), List.of())).orElseThrow();
    }

    /** Issue #507: live sidebar (2026-12-14 recording) shows the XP line without "XP". */
    @Test
    void combatLineWithoutXpGivesProgress() {
        var quest = quest(" (1,777/10k) Combat ");
        assertEquals("Revenant Horror V", quest.boss());
        assertEquals("1,777/10k Combat", quest.progress());
        assertEquals(new SlayerTracker.Progress(1_777, 10_000, false), quest.amount().orElseThrow());
    }

    /** Live on 2026-12-17: the game cut "Combat XP" after its X. */
    @Test
    void aCutOffLastWordStillGivesProgress() {
        for (String cut : List.of("Combat X", "Combat", "Comba", "Comb")) {
            var quest = quest(" (660/6.6k) " + cut);
            assertEquals("660/6.6k Combat", quest.progress());
            assertEquals(new SlayerTracker.Progress(660, 6_600, false), quest.amount().orElseThrow());
        }
    }

    @Test
    void killsAndFullXpLinesStillParse() {
        assertEquals(new SlayerTracker.Progress(722, 1_048, true), quest("722/1,048 Kills").amount().orElseThrow());
        assertEquals(new SlayerTracker.Progress(4_200, 4_800, false),
                quest("(4.2k/4.8k) Combat XP").amount().orElseThrow());
        assertTrue(quest("Slay the boss!").amount().isEmpty());
    }
}
