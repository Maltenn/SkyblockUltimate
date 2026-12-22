package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import java.util.*;
import org.junit.jupiter.api.Test;

class BreakerReadingTest {
    static SkyblockItem tool(String... lines) {
        return ItemReader.read(Map.of("id", "DUNGEONBREAKER"), "Breaker", List.of(lines), 1).orElseThrow();
    }

    @Test
    void firstShortLineOnCorrectItem() {
        var tower = ItemReader.read(Map.of("id", "TIME_TOWER"), "Tower", List.of("Charges: 2/3"), 1);
        assertTrue(tower.flatMap(BreakerReading::read).isEmpty());
        assertEquals(new BreakerReading.Charges(17, 20), BreakerReading.read(tool(
                "Charges: 2/3" + " ".repeat(88), "Charges: 17/20⸕", "Charges: 9/20")).orElseThrow());
    }

    @Test
    void malformedCountsAreUnknown() {
        for (var line : List.of("Charges: 0/0", "Charges: 21/20", "Charges: 1/9999999999999999999999")) {
            assertTrue(BreakerReading.read(tool(line)).isEmpty());
        }
    }
}
