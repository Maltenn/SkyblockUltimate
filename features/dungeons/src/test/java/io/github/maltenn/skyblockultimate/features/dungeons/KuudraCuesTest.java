package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.KuudraCues.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class KuudraCuesTest {
    @Test
    void wholeLinesOnly() {
        for (var cue : List.of(START, READY, SUPPLIES, STUN, LAIR, DOWN, TIER)) {
            for (String example : cue.examples()) {
                assertTrue(cue.compiled().matcher(example).matches());
                assertFalse(cue.compiled().matcher("[MVP+] Alex: " + example).find());
            }
        }
        assertFalse(DOWN.compiled().matcher("KUUDRA DOWN! gg").find());
        assertFalse(START.compiled().matcher("[NPC] Elle: ARGH!").find());
        assertTrue(STUN.compiled().matcher("That looks like it hurt!").matches());
        assertTrue(STUN.compiled().matcher("[MVP+] Alex destroyed one of Kuudra's pods!").matches());
        assertTrue(LAIR.compiled().matcher("[NPC] Elle: What just happened? Is this it?").matches());
    }

    @Test
    void tierAndRoutes() {
        for (String icon : List.of(" ⏣ ", "✦ ", "")) {
            assertEquals("5", DungeonText.find(List.of(icon + "Kuudra's Hollow (T5)"), TIER)
                    .orElseThrow().group("tier"));
        }
        assertTrue(DungeonText.find(List.of("Kuudra's Hollow (T6)", "Kuudra's Hollow"), TIER).isEmpty());
        for (int tier = 1; tier <= 5; tier++) {
            var steps = route(tier);
            assertEquals(tier < 3 ? List.of("Supplies", "Build", "Kill")
                    : tier < 5 ? List.of("Supplies", "Build", "Stun", "Kill")
                    : List.of("Supplies", "Build", "Stun", "Damage", "Lair"),
                    steps.stream().map(SplitCues.Step::name).toList());
            assertSame(DOWN, steps.getLast().cue());
        }
    }
}
