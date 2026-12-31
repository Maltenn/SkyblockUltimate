package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.GuardianPatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class GuardianPatternsTest {
    @Test
    void examples() {
        for (var pattern : ALL) for (var example : pattern.examples()) {
            assertTrue(pattern.compiled().matcher(example).matches(), example);
            pattern.anchor().ifPresent(anchor -> assertTrue(example.contains(anchor)));
        }
    }

    @Test
    void namesAndFrames() {
        for (String name : List.of("Chaos Guardian 950❤", " Laser Guardian 1.25B❤ ",
                "Healthy Guardian 850K❤", "[Lv120] \uE099 Reinforced Guardian 1,250/2M\uE010")) {
            assertTrue(TAG.compiled().matcher(name).matches(), name);
        }
        for (String name : List.of("Rogue Guardian 500k❤", "Elder Guardian 2M❤",
                "[Lv10] ⚓♃ Sea Guardian 4,250/5,000", "Guardian Defender 30k❤",
                "Healthy Guardian", "Player: Laser Guardian 1M❤")) {
            assertFalse(TAG.compiled().matcher(name).matches(), name);
        }
        var boss = PROFESSOR.compiled().matcher("\uE011 [Lv120] ﴾ The Professor 950/1.2m\uE010 ﴿");
        assertTrue(boss.matches());
        assertEquals("1.2m", boss.group("max"));
        assertTrue(PROFESSOR.compiled().matcher("The Professor 3M❤").matches());
        assertFalse(PROFESSOR.compiled().matcher("The Professor").matches());
        assertFalse(PROFESSOR.compiled().matcher("[BOSS] The Professor: ...").matches());
    }

    @Test
    void sidebar() {
        for (String line : List.of("  - Chaos 1  ", "- Healthy 1.2M❤", "- Laser 850k", "- Reinforced", "- Chaos ❤"))
            assertTrue(SIDEBAR.compiled().matcher(line).matches(), line);
        for (String line : List.of("[M] Chaos 7,361❤", "- Chaos Guardian", " - Rogue 1M", "Cleared: 90% (275)"))
            assertFalse(SIDEBAR.compiled().matcher(line).matches(), line);
    }

    @Test
    void amounts() {
        Map.of("1.2M", 1200000, "850k", 850000, "950", 950, "1,200", 1200, "120M", 120000000,
                "1B", 1000000000, "1m", 1000000, "0.5b", 500000000)
                .forEach((text, expected) -> assertEquals(expected.longValue(), health(text)));
    }
}
