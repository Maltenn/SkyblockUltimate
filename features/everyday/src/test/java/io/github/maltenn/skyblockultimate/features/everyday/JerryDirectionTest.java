package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import org.junit.jupiter.api.Test;

class JerryDirectionTest {
    private static final Vec3 FEET = new Vec3(0, 0, 0);

    private String word(float yaw, double y) {
        return JerryDirection.word(FEET, new Vec3(0, y, 10), new Look(yaw, 0));
    }

    @Test
    void sectorsAndArrows() {
        String[] expected = {"↑ ahead", "↗ ahead right", "→ right", "↘ behind right",
                "↓ behind", "↙ behind left", "← left", "↖ ahead left"};
        for (int i = 0; i < 8; i++) assertEquals(expected[i], JerryDirection.display(word(-45 * i, 0)));
        assertEquals("right", JerryDirection.word(FEET, new Vec3(-1, 0, 0), new Look(0, 0)));
        assertEquals("ahead", word(-22.49f, 0));
        assertEquals("ahead right", word(-22.51f, 0));
        assertEquals("behind", word(179, 0));
        assertEquals("behind", word(-179, 0));
        assertEquals("ahead", JerryDirection.word(FEET, new Vec3(0.1, 0, -10), new Look(179, 0)));
    }

    @Test
    void heightAndFallbacks() {
        assertEquals("↑ ahead up", JerryDirection.display(word(0, 5)));
        assertEquals("ahead", word(0, 3));
        assertEquals("ahead down", word(0, -4));
        assertEquals("north-east up", JerryDirection.word(FEET, new Vec3(1, 4, -1), null));
        assertEquals("north", JerryDirection.word(FEET, new Vec3(0, 0, -1), null));
        assertNull(JerryDirection.word(null, FEET, null));
    }
}
