package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.foraging.ParkQuestPatterns.*;

import org.junit.jupiter.api.Test;

class ParkQuestPatternsTest {
    @Test
    void wholeLinesAndCaptures() {
        assertEquals(5, ALL.size());
        for (var pattern : ALL) for (String line : pattern.examples()) {
            var m = pattern.compiled().matcher(line);
            assertTrue(m.matches(), line);
            if (pattern != PROGRESS) assertTrue(ParkQuestChain.lookup(m.group("quest")).isPresent());
        }
        var gate = GATE_CHAT.compiled().matcher("You must complete the The Rebuild Quest to use this!");
        assertTrue(gate.matches());
        assertEquals("The Rebuild", gate.group("quest"));
        var progress = PROGRESS.compiled().matcher(" (1,024/2k)");
        assertTrue(progress.matches());
        assertEquals("1,024", progress.group("have"));
        assertEquals("2k", progress.group("need"));
    }

    @Test
    void unrelated() {
        assertFalse(GATE_CHAT.compiled().matcher("You must complete the Into the Woods Quest").matches());
        assertFalse(GATE_TAG.compiled().matcher("Requires Shen's Regalia").matches());
        assertFalse(GATE_TAG.compiled().matcher("☠ Requires Wolf Slayer 8.").matches());
        var task = TASK_DONE.compiled().matcher("✔ Complete Campfire Trials. (14/5)");
        assertTrue(task.matches());
        assertTrue(ParkQuestChain.lookup(task.group("quest")).isEmpty());
    }
}
