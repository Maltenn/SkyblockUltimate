package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.junit.jupiter.api.Test;

class CropRankingTest {
    @Test
    void speedAndRewardCanDisagree() {
        var counts = Map.of("Wheat", MilestoneTable.CROPS.get("Wheat").total(5) - 100,
                "Carrot", MilestoneTable.CROPS.get("Carrot").total(31) - 100);
        var rates = Map.of("Wheat", 7200L, "Carrot", 3600L);
        var fast = CropRanking.rank(counts, rates, "next_tier", 1).getFirst();
        assertEquals("Wheat", fast.crop());
        assertEquals(50, fast.seconds());
        assertFalse(fast.estimated());
        var rich = CropRanking.rank(counts, rates, "garden_xp", 1).getFirst();
        assertEquals("Carrot", rich.crop());
        assertEquals(10800, rich.xpPerHour());
        assertEquals(50, CropRanking.gardenXp(5));
        assertEquals(300, CropRanking.gardenXp(30));
        assertEquals(300, CropRanking.gardenXp(31));
    }

    @Test
    void oneDropLeadDisappearsOverTwoTiers() {
        var counts = Map.of("Wheat", 29L, "Pumpkin", 20L);
        var rates = Map.of("Wheat", 3600L, "Pumpkin", 7200L);
        assertEquals("Wheat", CropRanking.rank(counts, rates, "next_tier", 1).getFirst().crop());
        var pick = CropRanking.rank(counts, rates, "next_tier", 2).getFirst();
        assertEquals("Pumpkin", pick.crop());
        assertEquals(60, pick.remaining());
        assertEquals(30, pick.seconds());
        assertEquals(30, pick.gardenXp());
    }

    @Test
    void onlyKnownUnfinishedCropsAndNoOverflowTiers() {
        long max = MilestoneTable.CROPS.get("Wheat").total(46);
        var picks = CropRanking.rank(Map.of("Wheat", max, "Pumpkin", max - 1), Map.of("Carrot", 3000L),
                "garden_xp", 5);
        assertEquals(1, picks.size());
        assertEquals("Pumpkin", picks.getFirst().crop());
        assertEquals(46, picks.getFirst().target());
        assertEquals(300, picks.getFirst().gardenXp());
    }

    @Test
    void estimatesAreOptionalAndTiesAlphabetical() {
        var counts = Map.of("Wheat", 0L, "Carrot", 0L);
        var rates = Map.of("Wheat", 72000L);
        var pick = CropRanking.rank(counts, rates, "garden_xp", 1).getFirst();
        assertEquals("Carrot", pick.crop());
        assertTrue(pick.estimated());
        assertEquals(2, pick.seconds());
        assertEquals(24000, pick.xpPerHour());
        var measured = CropRanking.rank(counts, rates, "next_tier", 1, false);
        assertEquals(1, measured.size());
        assertEquals("Wheat", measured.getFirst().crop());
    }
}
