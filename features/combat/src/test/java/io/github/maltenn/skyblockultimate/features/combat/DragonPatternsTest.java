package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class DragonPatternsTest {
    @Test
    void placements() {
        for (var pattern : DragonPatterns.ALL) {
            for (String example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches(), example);
        }
        var mine = DragonPatterns.MINE.compiled();
        var other = DragonPatterns.OTHER.compiled();
        assertFalse(mine.matcher("☬ Alex placed a Summoning Eye! (2/8)").matches());
        assertFalse(mine.matcher("☬ You placed a Summoning Eye! Brace yourselves! (7/8)").matches());
        assertFalse(other.matcher("☬ You placed a Summoning Eye! (2/8)").matches());
        assertFalse(other.matcher("☬ Alex placed a Summoning Eye! Brace yourselves! (7/8)").matches());
        var ranked = other.matcher("☬ [MVP+] Alex placed a Summoning Eye! (3/8)");
        assertTrue(ranked.matches());
        assertEquals("Alex", ranked.group("player"));
        assertEquals("3", ranked.group("eyes"));
    }

    @Test
    void sharedSuperiorText() {
        var spawn = AreaBosses.SPAWN.compiled().matcher("☬ The Superior Dragon has spawned!");
        assertTrue(spawn.matches());
        assertEquals("Superior", spawn.group("kind"));
        assertTrue(AreaBosses.DOWN.compiled().matcher("                         SUPERIOR DRAGON DOWN!").matches());
        var tab = AreaBosses.DRAGON_TAB.compiled().matcher("Dragon: (Superior)");
        assertTrue(tab.matches());
        assertEquals("Superior", tab.group("kind"));
    }
}
