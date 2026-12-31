package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.OptionalLong;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

class XpRatesTest {
    private final XpRates rates = new XpRates();

    @Test
    void estimateAfterRoundTrip() {
        rates.learn("A", "Mining", 64, 16);
        rates.learn("B", "Mining", 2, 4);
        rates.learn("C", "Fishing", 10, 1);
        var copy = new XpRates();
        copy.restore("bad;D=:5:2;X=Mining:NaN:1;Y=Fishing:a:1;E=Mining:3:0;" + rates.label());
        assertEquals(rates.label(), copy.label());
        var estimate = copy.estimate(Map.of("A", 128L, "B", 3L, "C", 20L, "?", 1L));
        assertEquals(Map.of("Mining", 38.0, "Fishing", 2.0), estimate.totals());
        assertEquals(List.of("?"), estimate.unknown());
    }

    @Test
    void smoothingAndRejection() {
        for (double xp : new double[]{0, -1, Double.NaN, Double.POSITIVE_INFINITY}) {
            assertFalse(rates.learn("A", "Mining", 1, xp));
        }
        assertFalse(rates.learn("A", "Mining", 0, 1));
        assertFalse(rates.learn("A", "Mining", -1, 1));
        for (int i = 1; i <= 6; i++) assertTrue(rates.learn("A", "Mining", 1, i));
        assertEquals(new XpRates.Rate("Mining", 3.6, 5), rates.rate("A").orElseThrow());
        assertFalse(rates.learn("A", "Mining", 1, 37));
        assertFalse(rates.learn("A", "Mining", 1, 0.35));
        rates.learn("B", "Mining", 1, 1);
        rates.learn("B", "Mining", 1, 1);
        assertFalse(rates.learn("B", "Mining", 1, 11));
    }

    @Test
    void aChangedSkillFollowsTheGameAlsoInAnOldSave() {
        rates.restore("ENCHANTED_SUGAR=Alchemy:20.0:5;ENCHANTED_SUGAR_CANE=Alchemy:3000.0:5;COAL=Mining:0.4:5");
        assertTrue(rates.rate("ENCHANTED_SUGAR").isEmpty(), "patch 0.28 made it Farming XP");
        var watch = new CollectWatch(rates, 2000);
        watch.onReading(new MinionStorageReading("Sugar Cane Minion", 1, Map.of("ENCHANTED_SUGAR_CANE", 2L), 2,
                OptionalLong.empty(), OptionalDouble.empty()), 0);
        watch.onReading(new MinionStorageReading("Sugar Cane Minion", 1, Map.of(), 0,
                OptionalLong.empty(), OptionalDouble.empty()), 100);
        watch.onXp("Farming", 5120, 150);
        var sample = watch.settle(3000).orElseThrow();
        assertTrue(rates.learn(sample.id(), sample.skill(), sample.removed(), sample.xp()));
        assertEquals(new XpRates.Rate("Farming", 2560, 1), rates.rate("ENCHANTED_SUGAR_CANE").orElseThrow());
        var next = new XpRates();
        next.restore(rates.label());
        assertEquals(new XpRates.Rate("Farming", 2560, 1), next.rate("ENCHANTED_SUGAR_CANE").orElseThrow());
        assertEquals(new XpRates.Rate("Mining", 0.4, 5), next.rate("COAL").orElseThrow());
    }

    @Test
    void theTableTellsHowFormsCompare() {
        var forms = Map.of("ENDER_PEARL", new RawForm("ENDER_PEARL", 1),
                "ENCHANTED_ENDER_PEARL", new RawForm("ENDER_PEARL", 20),
                "SUGAR_CANE", new RawForm("SUGAR_CANE", 1), "ENCHANTED_SUGAR", new RawForm("SUGAR_CANE", 160),
                "CLAY_BALL", new RawForm("SUGAR_CANE", 2),
                "STRING", new RawForm("STRING", 1), "ENCHANTED_STRING", new RawForm("STRING", 160),
                "NEW_PEARL", new RawForm("ENDER_PEARL", 5));
        rates.learn("ENDER_PEARL", "Combat", 10, 6);
        // 38 against 0.2 in the table, though the recipe takes 160.
        rates.learn("STRING", "Combat", 10, 10);
        assertEquals(190, rates.rate("ENCHANTED_STRING", forms::get).orElseThrow().xpPerItem(), 1e-9);
        assertEquals(12, rates.rate("ENCHANTED_ENDER_PEARL", forms::get).orElseThrow().xpPerItem(), 1e-9);
        assertEquals(3, rates.rate("NEW_PEARL", forms::get).orElseThrow().xpPerItem(), 1e-9);
        rates.learn("SUGAR_CANE", "Farming", 10, 2);
        assertEquals(new XpRates.Rate("Farming", 32, 0), rates.rate("ENCHANTED_SUGAR", forms::get).orElseThrow());
        assertTrue(rates.rate("CLAY_BALL", forms::get).isEmpty(), "that one gives Fishing XP");
    }

    @Test
    void tableUsesTheIdsTheGameSends() {
        assertEquals(250, MinionXpTable.size());
        Map<String, Double> expected = Map.ofEntries(Map.entry("LOG:1", 0.1), Map.entry("RAW_FISH:3", 1.0),
                Map.entry("INK_SACK:4", 0.1), Map.entry("DOUBLE_PLANT:5", 0.2), Map.entry("INK_SACK:3", 0.2),
                Map.entry("ENCHANTED_COCOA", 32.0), Map.entry("CLAY_BALL", 0.1), Map.entry("CLAY", 0.4),
                Map.entry("CARROT_ITEM", 0.1), Map.entry("ENCHANTED_BROWN_MUSHROOM", 48.0), Map.entry("GLASS", 0.0),
                // Corrected in the build script: the wiki's minion pages, 2026-12-28.
                Map.entry("ENCHANTED_ENDER_PEARL", 6.0), Map.entry("ABSOLUTE_ENDER_PEARL", 480.0),
                Map.entry("ENCHANTED_NETHER_STALK", 32.0), Map.entry("MUTANT_NETHER_STALK", 5120.0),
                Map.entry("DOUBLE_PLANT", 0.3),
                // The recipe decides where the wiki's pages disagree: 9 mushrooms, 160 Rabbit Hide, 160 Sponge.
                Map.entry("HUGE_MUSHROOM_1", 2.7), Map.entry("HUGE_MUSHROOM_2", 2.7),
                Map.entry("ENCHANTED_RABBIT_HIDE", 32.0), Map.entry("ENCHANTED_SPONGE", 80.0),
                Map.entry("ENCHANTED_WET_SPONGE", 12800.0));
        for (String id : List.of("DOUBLE_PLANT", "ENCHANTED_SUGAR", "ENCHANTED_SUGAR_CANE")) {
            assertEquals("Farming", MinionXpTable.find(id).orElseThrow().skill(), id);
        }
        expected.forEach((id, xp) -> assertEquals(xp, MinionXpTable.find(id).orElseThrow().xpPerItem(), id));
        assertTrue(MinionXpTable.find("CARROT").isEmpty());
        // What a minion makes and the table lacks stays for the first collection. Copper and Sven name no product.
        assertEquals(List.of("DERELICT_ASHE"), MinionTable.names().stream().map(MinionTable.Minion::product)
                .filter(id -> !id.isEmpty()).filter(id -> MinionXpTable.find(id).isEmpty()).sorted().toList());
    }

    @Test
    void addedProductsGiveWhatTheirMaterialGives() {
        Map<String, List<String>> chains = Map.of("LOG_2", List.of("ENCHANTED_ACACIA_LOG"),
                "COPPER_INGOT", List.of("ENCHANTED_COPPER_INGOT", "ENCHANTED_COPPER_BLOCK"),
                "WHEAT", List.of("ENCHANTED_WHEAT", "ENCHANTED_HAY_BALE"),
                "INK_SACK:3", List.of("ENCHANTED_COCOA", "ENCHANTED_COOKIE"),
                "CLAY_BALL", List.of("ENCHANTED_CLAY_BALL", "ENCHANTED_CLAY_BLOCK"),
                "MAGMA_CREAM", List.of("ENCHANTED_MAGMA_CREAM", "WHIPPED_MAGMA_CREAM"),
                "DOUBLE_PLANT", List.of("ENCHANTED_SUNFLOWER", "COMPACTED_SUNFLOWER"),
                "MOONFLOWER", List.of("ENCHANTED_MOONFLOWER", "COMPACTED_MOONFLOWER"),
                "WILD_ROSE", List.of("ENCHANTED_WILD_ROSE", "COMPACTED_WILD_ROSE"));
        chains.forEach((raw, made) -> {
            var one = MinionXpTable.find(raw).orElseThrow();
            double xp = one.xpPerItem();
            for (String id : made) {
                xp *= 160;
                var rate = MinionXpTable.find(id).orElseThrow();
                assertEquals(xp, rate.xpPerItem(), 0.01, id);
                assertEquals(one.skill(), rate.skill(), id);
                assertTrue(rate.base(), id);
            }
        });
        // An Enchanted Ink Sac takes 80.
        assertEquals(40, MinionXpTable.find("ENCHANTED_INK_SACK").orElseThrow().xpPerItem());
        assertEquals(6400, MinionXpTable.find("ENCHANTED_INK_PUDDLE").orElseThrow().xpPerItem());
    }

    @Test
    void boundedOnLoadAndLearning() {
        rates.restore(IntStream.range(0, 257).mapToObj(i -> i + "=Mining:1:" + (i == 42 ? 1 : 2))
                .collect(Collectors.joining(";")));
        assertEquals(256, rates.size());
        assertTrue(rates.rate("42").isEmpty());
        assertFalse(rates.learn("new", "Mining", 1, 1));
        assertEquals(256, rates.size());
    }
}
