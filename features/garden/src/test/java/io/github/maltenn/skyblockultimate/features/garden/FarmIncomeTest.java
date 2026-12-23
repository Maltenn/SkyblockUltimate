package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.PetReading;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class FarmIncomeTest {
    private final FarmIncome income = new FarmIncome(new HashMap<>());
    private final FixedPrices prices = new FixedPrices().npc("SEEDS", 1).npc("ENCHANTED_SEEDS", 320)
            .npc("RED_MUSHROOM", 4).npc("BROWN_MUSHROOM", 6).npc("CROPIE", 100).name("CROPIE", "Cropie");
    private final PetReading cow = PetReading.identity("Mooshroom Cow", 50, false);

    private FarmIncome.Split quote() {
        return income.quote(10_000, 0, 36_000, 2, "Wheat", 4, prices, "npc",
                new FarmIncome.Options(true, true, true, true));
    }

    private void farm(String crop) {
        income.tool(crop, 0);
        income.harvest(0, 8000);
        income.harvest(8000, 10_000);
    }

    private FarmIncome.Split planted(String crop, boolean replenish, double bps, double price) {
        income.tool(crop, 0, replenish);
        return income.quote(10_000, 0, 36_000, price, crop, bps, prices, "npc",
                new FarmIncome.Options(true, true, true, true));
    }

    @Test void onlySelfPlantedCropsLoseCounterIncomeWithReplenish() {
        for (String crop : List.of("Carrot", "Potato", "Nether Wart", "Cocoa Beans", "Sunflower", "Moonflower", "Wild Rose")) {
            var net = planted(crop, true, 4, 2.5);
            assertEquals(new FarmIncome.Part(54_000, true), net.crop(), crop);
            assertEquals(36_000, net.replanting(), crop);
            assertEquals(54_000, net.total(), crop);
            assertTrue(net.estimated());
            assertEquals(90_000, planted(crop, false, 4, 2.5).total(), crop);
        }
        for (String crop : List.of("Sugar Cane", "Cactus", "Melon", "Pumpkin", "Mushroom")) {
            var net = planted(crop, true, 4, 2);
            assertEquals(72_000, net.total(), crop);
            assertFalse(net.estimated());
            assertEquals(0, net.replanting());
        }
    }

    @Test void noGuessOrNegativePartWhenRatesOrPricesAreMissingOrSmall() {
        assertEquals(72_000, planted("Carrot", true, 0, 2).total());
        var missing = planted("Carrot", true, 4, -1);
        assertEquals(List.of("Carrot"), missing.missing());
        assertEquals(0, missing.replanting());
        var capped = planted("Carrot", true, 20, 2);
        assertEquals(0, capped.total());
        assertEquals(72_000, capped.replanting());
        assertTrue(capped.estimated());
        assertEquals(72_000, planted("Wheat", true, 20, 2).total());
        assertEquals(180_000, planted("Wheat", true, 0, 2).total());
    }

    @Test void measuredSeedSummaryAlreadyIncludesPlanting() {
        income.tool("Wheat", 0, true);
        income.sack(Map.of(), 10, 0);
        income.harvest(0, 10_000);
        income.sack(Map.of(FarmIncome.Drop.SEED, 10L), 10, 10_000);
        assertEquals(new FarmIncome.Part(7200, false), quote().seeds());
        assertEquals(0, quote().replanting());
    }

    @Test void steadyPurseReplacesEstimateAndFiltersOtherMoney() {
        income.tool("Carrot", 0);
        income.reforge(true, 0);
        income.purse(900, false, 900);
        income.harvest(0, 1000);
        income.purse(5, false, 1000);
        income.purse(100, true, 2100);
        income.purse(1, false, 2200);
        income.purse(100_000, false, 2300);
        income.pest(2400);
        income.purse(5000, false, 2500);
        income.purse(500, false, 6000);
        assertEquals(new FarmIncome.Part(7200, true), quote().bountiful());
        income.harvest(1000, 9000);
        income.purse(7, false, 9000);
        assertEquals(new FarmIncome.Part(4320, false), quote().bountiful());
        income.reforge(false, 9500);
        assertEquals(72_000, quote().total());
        income.reforge(true, 9900);
        assertTrue(quote().estimated());
    }

    @Test void cowUsesOnlyBreaksAndLevelUntilRealDrops() {
        farm("Sugar Cane");
        assertEquals(72_000, quote().total());
        income.pet(cow, 0);
        assertEquals(new FarmIncome.Part(36_000, true), quote().mooshroom());
        income.inventory("ENCHANTED_BROWN_MUSHROOM", 1, 10_000);
        assertEquals(new FarmIncome.Part(345_600, false), quote().mooshroom());
        income.pet(PetReading.identity("", 0, true), 10_000);
        assertEquals(72_000, quote().total());
        income.pet(cow, 10_000);
        assertTrue(quote().estimated());
        income.pet(PetReading.identity("Elephant", 100, false), 10_000);
        assertEquals(72_000, quote().total());
        income.pet(cow, 10_000);
        farm("Mushroom");
        income.inventory("RED_MUSHROOM", 1, 10_000);
        assertEquals(72_000, quote().total());
    }

    @Test void wheatOnlyUsesOneSeedPriceAndDeductsReplantingOnlyFromTheEstimate() {
        farm("Wheat");
        assertEquals(108_000, quote().seeds().coins());
        assertEquals(0, quote().replanting());
        income.tool("Wheat", 0, true);
        income.harvest(0, 10_000);
        assertEquals(28_800, quote().replanting());
        assertEquals(new FarmIncome.Part(79_200, true), quote().seeds());
        income.inventory("ENCHANTED_SEEDS", 1, 10_000);
        income.inventory("SEEDS", 2, 10_000);
        assertEquals(new FarmIncome.Part(116_640, false), quote().seeds());
        assertEquals(0, quote().replanting());
        prices.npc("SEEDS", 3);
        assertEquals(174_960, quote().seeds().coins());
        farm("Potato");
        income.inventory("SEEDS", 10, 10_000);
        assertEquals(72_000, quote().total());
    }

    @Test void sackNetsInventoryAndSlugAndPricesColoursSeparately() {
        income.pet(cow, 0);
        income.tool("Carrot", 0);
        income.sack(Map.of(FarmIncome.Drop.RED, 500L), 30, 0);
        income.harvest(0, 5000);
        income.pest(5000);
        income.exclude("ENCHANTED_RED_MUSHROOM", 1, 5000);
        income.inventory("ENCHANTED_RED_MUSHROOM", 1, 5000);
        income.harvest(5000, 9000);
        income.inventory("RED_MUSHROOM", 4, 9000);
        income.sack(Map.of(FarmIncome.Drop.RED, 164L, FarmIncome.Drop.BROWN, 2L), 10, 10_000);
        assertEquals(new FarmIncome.Part(10_080, false), quote().mooshroom());
    }

    @Test void feverLootEitherSideOfAnInventoryUpdateAndPurseOutliersAreExcluded() {
        income.tool("Wheat", 0);
        income.reforge(true, 0);
        income.harvest(0, 5000);
        income.purse(5, false, 5000);
        income.exclude("ENCHANTED_SEEDS", 4, 5000);
        income.inventory("ENCHANTED_SEEDS", 4, 5100);
        income.harvest(5000, 9000);
        income.purse(5000, false, 9000);
        income.inventory("ENCHANTED_SEEDS", 3, 9100);
        income.exclude("ENCHANTED_SEEDS", 3, 9200);
        assertTrue(quote().seeds().estimated());
        assertTrue(quote().bountiful().estimated());
        income.harvest(9000, 39_000);
        var resumed = income.quote(39_000, 9000, 36_000, 2, "Wheat", 0,
                new FixedPrices(), "npc", new FarmIncome.Options(true, true, true, true));
        assertEquals(List.of("Seeds"), resumed.missing());
        assertEquals(79_200, resumed.total());
    }

    @Test void olderInventoryMovedLaterIsNotAnotherHarvest() {
        income.tool("Wheat", 0);
        income.sack(Map.of(), 10, 0);
        income.harvest(0, 4000);
        income.inventory("SEEDS", 160, 4000);
        income.sack(Map.of(), 5, 5000);
        income.removed("SEEDS", 160);
        income.harvest(4000, 10_000);
        income.sack(Map.of(FarmIncome.Drop.SEED, 161L), 5, 10_000);
        assertEquals(new FarmIncome.Part(115_920, false), quote().seeds());
    }

    @Test void sackSummariesOfAnyLengthGiveTheSameSteadyRate() {
        for (int every : new int[] {5_000, 17_000, 29_900, 30_050}) {
            var steady = new FarmIncome(new HashMap<>());
            steady.tool("Wheat", 0);
            int next = every, summaries = 0;
            for (long now = 1000; now <= 200_000; now += 50) {
                steady.harvest(now - 50, now);
                if (now >= next) {
                    steady.sack(Map.of(FarmIncome.Drop.SEED, every / 100L), Math.round(every / 1000f), now);
                    next += every;
                    summaries++;
                }
                // The first summary is the baseline.
                if (summaries < 2) continue;
                var seeds = steady.quote(now, now - 30_000, 36_000, 0, "Wheat", 4, prices, "npc",
                        new FarmIncome.Options(true, true, true, true)).seeds();
                String when = "every " + every + " ms at " + now;
                assertFalse(seeds.estimated(), when);
                // Ten seeds a second at two coins, less the unread time before the first summary.
                assertTrue(seeds.coins() <= 73_000, when + ": " + seeds);
                if (summaries > 8 || summaries > 3 && every > 10_000) assertTrue(seeds.coins() >= 71_000, when + ": " + seeds);
            }
        }
    }

    @Test void rareRateUsesActiveTimeForThatCropAndRepricesMissingItems() {
        farm("Carrot");
        income.rare("Cropie", 10_000);
        income.rare("Dung", 10_000);
        assertEquals(List.of("Dung"), quote().missing());
        assertEquals(108_000, quote().total());
        prices.name("DUNG", "Dung").npc("DUNG", 10);
        assertEquals(111_600, quote().total());
        farm("Potato");
        assertEquals(72_000, quote().total());
        farm("Carrot");
        assertEquals(91_800, quote().total());
    }
}
