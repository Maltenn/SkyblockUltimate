package io.github.maltenn.skyblockultimate.features.everyday.profile;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import org.junit.jupiter.api.Test;

import io.github.maltenn.skyblockultimate.api.skyblock.*;

class SkillReadersTest {
    private static SkillReaders.Skill menu(String name, String... lore) {
        return SkillReaders.menu(new MenuItem(1, "paper", Optional.empty(), 1, name, List.of(lore))).orElseThrow();
    }

    @Test void catalogueExamples() {
        for (var p : ProfilePatterns.ALL) for (String example : p.examples()) {
            assertTrue(p.compiled().matcher(example).matches(), example);
            if (p.key().value().startsWith("tab.")) assertTrue(SkillReaders.tab(example).isPresent());
            else if (p == NetWorthPatterns.SOULBOUND)
                assertTrue(NetWorthPatterns.bound(NetWorthTest.item("A", null, List.of(example), Map.of())));
            else if (p == ProfilePatterns.MENU) menu(example);
            else if (p == ProfilePatterns.COUNTER) assertTrue(menu("Mining LIV", example).percent() > 0);
            else if (p == ProfilePatterns.TOTAL)
                assertTrue(SkillXp.menu(new MenuItem(1, "paper", Optional.empty(), 1, "Foraging LVII",
                        List.of("Max Skill level reached!", example))).orElseThrow().total() > 1e8);
            else assertTrue(menu("Mining LIV", example).max());
        }
        assertEquals(54, menu("Mining LIV").level());
        assertEquals(24, menu("Taming XXIV").level());
        assertTrue(SkillReaders.tab(" Farming 60: MAX").orElseThrow().max());
        assertEquals(25, SkillReaders.tab(" Mining: 500/2k").orElseThrow().percent());
        assertEquals(23.1, SkillReaders.tab("Mining 45: 23.1").orElseThrow().percent());
        assertEquals(-1, menu("Hunting I", "5,183,244/0").percent());
        assertTrue(SkillReaders.tab("Some 5: MAX").isEmpty());
    }

    @Test void actionDoesNotInventALevelAndAverageNeedsAllTen() {
        var xp = new SkillXpGained("Mining", 2, OptionalDouble.of(5), OptionalDouble.of(10), OptionalDouble.empty());
        assertEquals(-1, SkillReaders.action(xp, null).level());
        assertEquals(50, SkillReaders.action(xp, menu("Mining II")).percent());
        // Taming at its cap reads 6,428.9% in the live recording of 2026-12-14
        var capped = new SkillXpGained("Taming", 2, OptionalDouble.empty(), OptionalDouble.empty(), OptionalDouble.of(6428.9));
        assertEquals(100, SkillReaders.action(capped, menu("Taming LI")).percent());
        var skills = new HashMap<String, SkillReaders.Skill>();
        skills.put("Social", menu("Social X"));
        for (String name : SkillReaders.COUNTED) {
            assertTrue(SkillReaders.average(skills).isEmpty());
            skills.put(name, menu(name + " II", "50/100"));
        }
        assertEquals(2.5, SkillReaders.average(skills).orElseThrow());
        // one skill at its cap: level 2 with a full bar counts as 2, not 3
        skills.put("Taming", menu("Taming II", "100/100"));
        assertEquals(2.45, SkillReaders.average(skills).orElseThrow(), 1e-9);
    }
}
