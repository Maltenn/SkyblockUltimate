package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class MilestoneTableTest {
    @Test
    void allCropsHaveEveryTierAndStopAtMax() {
        assertEquals(13, MilestoneTable.CROPS.size());
        FarmingRate.TOOLS.values().forEach(crop -> assertTrue(MilestoneTable.CROPS.containsKey(crop.name())));
        for (var table : MilestoneTable.CROPS.values()) {
            for (int tier = 1; tier <= 46; tier++) {
                assertEquals(tier - 1, table.progress(table.total(tier) - 1).tier());
                assertEquals(1, table.progress(table.total(tier) - 1).remaining());
                assertEquals(tier, table.progress(table.total(tier)).tier());
            }
            assertEquals(0, table.progress(Long.MAX_VALUE).remaining());
        }
        assertEquals(20_218_410, MilestoneTable.CROPS.get("Wheat").total(46));
        assertEquals(100_967_100, MilestoneTable.CROPS.get("Melon").total(46));
        assertEquals(20_218_760, MilestoneTable.CROPS.get("Moonflower").total(46));
    }
}
