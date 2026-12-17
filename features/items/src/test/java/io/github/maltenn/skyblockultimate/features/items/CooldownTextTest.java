package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CooldownTextTest {
    @Test
    void roundsUpAndFitsTheSlot() {
        assertEquals("1s", CooldownText.left(1));
        assertEquals("1s", CooldownText.left(1000));
        assertEquals("2s", CooldownText.left(1001));
        assertEquals("59s", CooldownText.left(59000));
        assertEquals("1m", CooldownText.left(60000));
        assertEquals("2m", CooldownText.left(61000));
        assertEquals("1h", CooldownText.left(3600000));
        assertTrue(CooldownText.left(Long.MAX_VALUE).length() <= 4);
    }
}
