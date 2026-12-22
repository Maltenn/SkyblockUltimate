package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class KuudraPerkPatternsTest {
    @Test
    void titleIsExact() {
        var title = KuudraPerkPatterns.TITLE.compiled().asMatchPredicate();
        assertTrue(title.test("Perk Menu"));
        assertFalse(title.test("Perk Menu 2"));
        assertFalse(title.test("Heart of the Mountain"));
    }

    @Test
    void observedNamesAndUnrecordedTierExamples() {
        for (String name : List.of("Steady Hands", "Bomberman", "Mining Frenzy", "Human Cannonball")) {
            check(name, name);
            check(name + " IV", name); // Hypothetical, no tier suffix recorded yet.
            check("★ " + name + " II", name);
        }
        for (String name : List.of("Elle's Lava Rod", "Elle's Pickaxe", "Auto Revive")) {
            check(name, name);
            assertFalse(KuudraPerkPatterns.PERK.compiled().matcher(name + " II").matches());
            assertFalse(KuudraPerkPatterns.PERK.compiled().matcher("★ " + name).matches());
        }
    }

    private static void check(String item, String expected) {
        var match = KuudraPerkPatterns.PERK.compiled().matcher(item);
        assertTrue(match.matches(), item);
        assertEquals(expected, match.group("perk"));
    }

    @Test
    void unrelatedAndPartialWords() {
        for (String item : List.of("Ballista Mechanic", "Kuudra Slayer", "Fresh Tools", "Revive Dead",
                "Elle", "Elle's Pickaxe II", "Bombermania", "Unsteady Hands", "Steady Heads")) {
            assertFalse(KuudraPerkPatterns.PERK.compiled().matcher(item).matches(), item);
        }
    }
}
