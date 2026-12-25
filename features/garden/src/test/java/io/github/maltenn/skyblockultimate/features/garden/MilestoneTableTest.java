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
        assertEquals(101_092_050, MilestoneTable.CROPS.get("Melon").total(46));
        assertEquals(20_218_760, MilestoneTable.CROPS.get("Moonflower").total(46));
    }

    /** Marc's menus of 2026-12-14: tier, collected in all, and collected since that tier. */
    @Test
    void liveMenusMatchEveryCrop() {
        check("Wheat", 23, 2_246_153, 277_743);
        check("Carrot", 22, 6_002_421, 957_921);
        check("Potato", 45, 64_849_230, 1_204_730);
        check("Pumpkin", 21, 1_229_779, 161_369);
        check("Melon", 21, 5_571_748, 229_698);
        check("Sugar Cane", 20, 1_929_906, 443_086);
        check("Cactus", 19, 1_371_772, 384_952);
        check("Cocoa Beans", 21, 3_197_876, 32_386);
        check("Mushroom", 23, 2_189_183, 220_773);
        check("Nether Wart", 21, 4_204_076, 1_038_586);
        check("Moonflower", 35, 11_675_148, 256_388);
        check("Sunflower", 30, 8_000_208, 581_798);
        check("Wild Rose", 22, 3_756_986, 820_166);
        for (int tier = 1; tier <= 46; tier++) {
            assertEquals(5 * MilestoneTable.CROPS.get("Wheat").total(tier), MilestoneTable.CROPS.get("Melon").total(tier));
        }
    }

    private static void check(String crop, int tier, long count, long since) {
        assertEquals(count - since, MilestoneTable.CROPS.get(crop).total(tier), crop);
        assertEquals(tier, MilestoneTable.CROPS.get(crop).progress(count).tier(), crop);
    }
}
