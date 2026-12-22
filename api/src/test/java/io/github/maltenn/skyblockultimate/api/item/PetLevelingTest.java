package io.github.maltenn.skyblockultimate.api.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import org.junit.jupiter.api.Test;

class PetLevelingTest {
    @Test
    void storedTierSelectsTheCurve() {
        checkTier(Rarity.COMMON, 100, 5_624_785);
        checkTier(Rarity.UNCOMMON, 175, 8_644_220);
        checkTier(Rarity.RARE, 275, 12_626_665);
        checkTier(Rarity.EPIC, 440, 18_608_500);
        checkTier(Rarity.LEGENDARY, 660, 25_353_230);
        checkTier(Rarity.MYTHIC, 660, 25_353_230);
    }

    private static void checkTier(Rarity tier, int first, int max) {
        PetLeveling curve = new PetLeveling("ENDER_DRAGON", tier);
        assertEquals(100, curve.cap());
        assertEquals(first, curve.cost(1));
        assertEquals(max, curve.totalFor(100));
        checkBoundaries(curve);
    }

    private static void checkBoundaries(PetLeveling curve) {
        int total = 0;
        int max = curve.totalFor(curve.cap());
        for (int level = 1; level < curve.cap(); level++) {
            int cost = curve.cost(level);
            assertEquals(total, curve.totalFor(level));
            if (cost == 0) continue; // A hatched dragon skips level 100.
            assertEquals(new PetLeveling.Progress(level, 0, cost, max - total, 0), curve.levelAt(total));
            total += cost;
            assertEquals(new PetLeveling.Progress(level, cost - 0.25, cost, max - total + 0.25, 0),
                    curve.levelAt(total - 0.25));
        }
        assertEquals(0, curve.cost(curve.cap()));
        assertEquals(new PetLeveling.Progress(curve.cap(), 0, 0, 0, 0), curve.levelAt(max));
        assertEquals(new PetLeveling.Progress(curve.cap(), 0, 0, 0, 3_400_000.5), curve.levelAt(max + 3_400_000.5));
    }

    @Test
    void bingoUsesCommonCostsEvenAtHigherTiers() {
        PetLeveling bingo = new PetLeveling("BINGO", Rarity.EPIC);
        assertEquals(2, bingo.levelAt(100).level());
        assertEquals(5_624_785, bingo.totalFor(100));
    }

    @Test
    void dragonsContinuePastTheFirstMilestoneByTypeId() {
        for (String type : List.of("GOLDEN_DRAGON", "JADE_DRAGON", "ROSE_DRAGON")) {
            PetLeveling dragon = new PetLeveling(type, Rarity.LEGENDARY);
            assertEquals(200, dragon.cap());
            assertEquals(25_353_230, dragon.totalFor(100));
            assertEquals(0, dragon.cost(100));
            assertEquals(5_555, dragon.cost(101));
            assertEquals(1_886_700, dragon.cost(102));
            assertEquals(1_886_700, dragon.cost(199));
            assertEquals(210_255_385, dragon.totalFor(200));
            assertEquals(99, dragon.levelAt(25_353_229.5).level());
            assertEquals(new PetLeveling.Progress(101, 0, 5_555, 184_902_155, 0), dragon.levelAt(25_353_230));
            checkBoundaries(dragon);
        }
        assertEquals(100, new PetLeveling("Golden Dragon", Rarity.LEGENDARY).cap());
    }

    @Test
    void rejectsInvalidTotalsAndTargets() {
        PetLeveling curve = new PetLeveling("CAT", Rarity.COMMON);
        assertThrows(IllegalArgumentException.class, () -> curve.totalFor(0));
        assertThrows(IllegalArgumentException.class, () -> curve.totalFor(101));
        assertThrows(IllegalArgumentException.class, () -> curve.levelAt(-1));
        assertThrows(IllegalArgumentException.class, () -> curve.levelAt(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> curve.levelAt(Double.POSITIVE_INFINITY));
    }
}
