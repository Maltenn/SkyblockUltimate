package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class TerracottaPotsTest {
    @Test
    void vanillaBlockIds() {
        assertEquals(40, TerracottaPots.IDS.size());
        assertTrue(TerracottaPots.IDS.contains("minecraft:flower_pot"));
        assertEquals(39, TerracottaPots.IDS.stream().filter(s -> s.startsWith("minecraft:potted_")).count());
    }
}
