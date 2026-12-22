package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.GreatSpookPatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;

class GreatSpookPatternsTest {
    @Test
    void catalogue() {
        var catalog = new PatternCatalog();
        String source = "SkyHanni TheGreatSpook.kt event.greatspook.";
        catalog.observed(source + "chat.math.colorless", MATH);
        catalog.observed(source + "chat.speaking.colorless", SPEAKING);
        catalog.observed(source + "mob.spawn.colorless", SPAWN);
        catalog.observed("SkyHanni SkyblockStat.kt stats.tablist.no-color.fear", FEAR);
        for (var pattern : List.of(MATH, SPEAKING, SPAWN, FEAR)) {
            var compiled = catalog.compiled(pattern);
            for (String example : pattern.examples()) assertTrue(compiled.matcher(example).matches(), example);
        }
        assertFalse(MATH.compiled().matcher("QUICK MATHS! Solve:").matches());
        assertFalse(MATH.compiled().matcher("[MVP+] Steve: QUICK MATHS! Solve: 1+1").matches());
        assertFalse(SPEAKING.compiled().matcher("[FEAR] Public Speaking Demon: hello").matches());
        assertFalse(SPAWN.compiled().matcher("A Primal Fear has been summoned!").matches());
        assertFalse(FEAR.compiled().matcher("[NPC] Fear Mongerer: Fear: 7").matches());
        assertTrue(FEAR.compiled().matcher(" Fear: 1,200 bonus").matches());
    }

    @Test
    void arithmetic() {
        assertEquals("80", answer("(10*2)+12*5").orElseThrow());
        assertEquals("132", answer("12x11").orElseThrow());
        assertEquals("3.5", answer("7/2").orElseThrow());
        assertEquals("12", answer("2×3X2").orElseThrow());
        assertEquals("2", answer("1.9999999999").orElseThrow());
        for (String invalid : List.of("2^999999", "1+a", "1/0", "ans", "1+", "1k", " ")) {
            assertTrue(answer(invalid).isEmpty(), invalid);
        }
    }
}
