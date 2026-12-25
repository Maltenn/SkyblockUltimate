package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class PityCountTest {
    @Test
    void thresholdsAndPersistence() {
        var count = new PityCount();
        for (int i = 0; i <= 1280; i++) {
            assertEquals(i, count.kills());
            assertEquals(i < 640 ? 1 : 2, count.multiplier());
            assertEquals(i < 750 ? 750 - i : 0, count.left());
            count.kill();
        }
        String saved = count.encode();
        count.spawned();
        assertEquals(0, count.kills());
        count.decode(saved);
        assertEquals(1281, count.kills());
        for (String bad : new String[]{"", "2.5", "abc", "-1", "999999999999999999999"}) {
            count.kill();
            count.decode(bad);
            assertEquals(0, count.kills());
        }
    }
}
