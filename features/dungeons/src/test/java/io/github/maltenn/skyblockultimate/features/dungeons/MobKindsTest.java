package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class MobKindsTest {
    @Test
    void tags() {
        for (var pattern : MobKinds.ALL) {
            assertTrue(pattern.examples().size() >= 2);
            for (String example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches());
        }
        var star = MobKinds.STARRED.compiled().asMatchPredicate();
        assertTrue(star.test("✯ Zombie"));
        assertTrue(star.test("[Lv80] ✯ Zombie"));
        assertTrue(star.test("✯ Zombie 1,200/2,000❤"));
        assertTrue(star.test("[Lv80] ☠ ✯ Zombie 1M❤"));
        assertFalse(star.test("[Lv80] Zombie 1M❤"));
        assertFalse(star.test("\uE084\uE083 Crypt Lurker 1M❤"));
        assertFalse(star.test("☠ Voidgloom Seraph 15M❤"));
        assertFalse(star.test("✯ 100,000 ✯"));
        assertFalse(star.test("Party > Sky: ✯ Zombie"));
        assertFalse(star.test("✯ Sky: clear"));
    }
}
