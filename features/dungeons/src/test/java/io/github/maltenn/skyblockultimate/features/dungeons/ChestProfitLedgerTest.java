package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.ChestProfitLedger.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.ChestProfitReader.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ChestProfitLedgerTest {
    private final FixedPrices prices = new FixedPrices().bazaar("DUNGEON_CHEST_KEY", 20, 10)
            .bazaar("KISMET_FEATHER", 70, 50).name("A", "Apple").lowestBin("A", 100);
    private final Market quotes = market(prices, Options.DEFAULT);

    private Chest chest(String tier, double coins, String... lines) {
        return new Chest(tier, Arrays.stream(lines).map(ChestProfitReader::drop).toList(), coins, false, false, false);
    }

    private Result single(String name) {
        return rank(List.of(chest("Wood", 0, name)), quotes, Options.DEFAULT).rows().getFirst();
    }

    @Test
    void aliasesAndLivePriority() {
        Map.ofEntries(
                Map.entry("Adaptive Blade", "STONE_BLADE"),
                Map.entry("Spirit Shortbow", "ITEM_SPIRIT_BOW"),
                Map.entry("Spirit Boots", "THORNS_BOOTS"),
                Map.entry("Spirit Stone", "SPIRIT_DECOY"),
                Map.entry("Warped Stone", "AOTE_STONE"),
                Map.entry("Necromancer's Brooch", "NECROMANCER_BROOCH"),
                Map.entry("Sadan's Brooch", "SADAN_BROOCH"),
                Map.entry("Giant's Sword", "GIANTS_SWORD"),
                Map.entry("Necron's Handle", "NECRON_HANDLE"),
                Map.entry("Wither Cloak Sword", "WITHER_CLOAK"),
                Map.entry("Necron Dye", "DYE_NECRON"),
                Map.entry("Livid Dye", "DYE_LIVID"),
                Map.entry("Shadow Warp", "SHADOW_WARP_SCROLL"),
                Map.entry("Wither Shield", "WITHER_SHIELD_SCROLL"),
                Map.entry("Implosion", "IMPLOSION_SCROLL"),
                Map.entry("Master Skull - Tier 3", "MASTER_SKULL_TIER_3"),
                Map.entry("Dungeon Disc", "DUNGEON_DISC_1"),
                Map.entry("Clown Disc", "DUNGEON_DISC_2"),
                Map.entry("Watcher Disc", "DUNGEON_DISC_3"),
                Map.entry("Old Disc", "DUNGEON_DISC_4"),
                Map.entry("Necron Disc", "DUNGEON_DISC_5")).forEach((name, id) -> {
            prices.lowestBin(id, 123);
            assertEquals(123, single(name).profit(), name);
        });
        prices.name("A", "Adaptive Blade");
        assertEquals(100, single("Adaptive Blade").profit());
    }

    @Test
    void lootKeys() {
        for (String enchant : List.of("Bank", "Combo", "No Pain No Gain", "Wisdom", "Last Stand", "Rend",
                "Legion", "Swarm", "One For All", "Soul Eater", "Ultimate Wise", "Ultimate Jerry", "Thunderlord")) {
            String prefix = enchant.startsWith("Ultimate") || enchant.equals("Thunderlord") ? "" : "ULTIMATE_";
            prices.bazaar("ENCHANTMENT_" + prefix + enchant.toUpperCase(java.util.Locale.ROOT).replace(' ', '_') + "_2", 30, 25);
            assertEquals(25, single("Enchanted Book (" + enchant + " II)").profit());
        }
        prices.bazaar("SHARD_APEX_DRAGON", 40, 30).bazaar("ESSENCE_WITHER", 5, 4);
        assertEquals(30, single("Apex Dragon Shard").profit());
        assertEquals(60, single("Apex Dragon Shard x2").profit());
        assertEquals(4, single("Wither Essence").profit());
        assertEquals(32, single("Wither Essence x8").profit());
        prices.lowestBin("SPIRIT;3", 500).lowestBin("SPIRIT;4", 300);
        var pet = single("[Lvl 1] Spirit");
        assertEquals(300, pet.profit());
        assertEquals(Status.MINIMUM, pet.lines().getFirst().status());
    }

    @Test
    void incompleteAndNoMarket() {
        for (String name : List.of("Dungeon Disc", "Enchanted Book (Ultimate Jerry I)", "Enchanted Book (Bank II)",
                "Enchanted Book (Combo I)", "Enchanted Book (No Pain No Gain I)",
                "Enchanted Book (Feather Falling VI)", "Enchanted Book (Infinite Quiver VII)")) {
            assertTrue(single(name).complete());
            assertEquals(Status.NO_MARKET, single(name).lines().getFirst().status());
        }
        prices.lowestBin("DUNGEON_DISC_1", 99);
        assertEquals(99, single("Dungeon Disc").profit());
        assertEquals(230400, single("Apple x2,304").profit());
        for (String name : List.of("Apple x-1", "Apple x2305", "Apple x9999999999999999999999", "Apple x0",
                "Enchanted Book (Infinite Quiver V)", "New Drop")) assertFalse(single(name).complete(), name);
        var unknown = rank(List.of(chest("Wood", -1, "Apple")), quotes, Options.DEFAULT);
        assertNull(unknown.best());
        assertEquals("Unknown", ChestProfitCard.profit(unknown.rows().getFirst()));
        assertTrue(ChestProfitCard.slot(unknown.rows().getFirst()).isEmpty());
    }

    @Test
    void missingQuotesAndLosses() {
        var both = List.of(chest("Wood", 150, "Apple"), chest("Gold", 200, "Apple"));
        var losses = rank(both, quotes, Options.DEFAULT);
        assertNull(losses.best());
        assertTrue(ChestProfitCard.panel(losses, "F1", null, true, false).toString().contains("Nothing worth opening"));
        var missing = new Chest("Wood", List.of(drop("Apple")), 0, true, false, true);
        var partial = rank(List.of(missing), id -> -1, Options.DEFAULT);
        assertNull(partial.best());
        assertFalse(partial.rows().getFirst().knownCost());
        assertFalse(ChestProfitCard.panel(partial, "F1", null, true, false).toString().contains("Nothing worth opening"));
        for (var boss : List.of("Maxor", "Goldor", "Storm")) {
            String fish = boss + " the Fish";
            prices.name(boss.toUpperCase(java.util.Locale.ROOT) + "_THE_FISH", fish);
            assertEquals(Status.NO_MARKET, single(fish).lines().getFirst().status());
        }
    }

    @Test
    void rankingAndMargin() {
        var chests = List.of(chest("Gold", 110, "Apple x2"), chest("Wood", 10, "Apple"),
                chest("Diamond", 0, "Apple x10", "Unknown"));
        var ranking = rank(chests, quotes, Options.DEFAULT);
        assertEquals("Wood", ranking.best().tier());
        assertEquals("Gold", ranking.second().tier());
        assertEquals("1k+", ChestProfitCard.profit(ranking.rows().getLast()));
        // A second chest takes a key, and a key is bought: 20, not the 10 a sale brings.
        for (long margin : List.of(70L, 71L)) {
            var options = new Options(true, false, true, true, true, margin);
            assertEquals(margin == 70, rank(chests, quotes, options).second() != null);
        }
        assertNull(rank(List.of(chest("Wood", 110, "Apple")), quotes, Options.DEFAULT).best());
        var opened = new Chest("Gold", List.of(drop("Apple x3")), 0, false, true, false);
        var remaining = rank(List.of(opened, chests.get(1)), quotes, Options.DEFAULT);
        assertEquals(70, remaining.best().profit());
        assertEquals(remaining.best(), remaining.second());
        var strict = new Options(true, false, true, true, true, 71);
        assertNull(rank(List.of(opened, chests.get(1)), quotes, strict).second());
    }

    @Test
    void rerollAndPriceSwitches() {
        prices.averageBin("A", 99, 60);
        var used = new Chest("Wood", List.of(drop("Apple")), 0, true, false, true);
        var ranking = rank(List.of(used), quotes, Options.DEFAULT);
        assertEquals(-30, ranking.rows().getFirst().profit(), "60 for the apple, 20 for the key, 70 for the feather");
        assertEquals(20, ranking.rows().getFirst().key());
        assertEquals(70, ranking.rows().getFirst().feather());
        assertEquals(70, ranking.featherPrice());
        assertFalse(ranking.hint(ranking.rows().getFirst(), 100, true));
        var off = new Options(false, true, false, false, false, 0);
        var direct = rank(List.of(used), market(prices, off), off);
        assertEquals(80, direct.best().profit());
        // A profile that cannot trade buys neither.
        prices.npc("A", 25);
        var own = rank(List.of(used), market(prices, Options.DEFAULT, true, io.github.maltenn.skyblockultimate.api.price.SaleFees.NONE),
                Options.DEFAULT);
        assertEquals(25, own.best().profit());
        var plain = rank(List.of(chest("Gold", 0, "Apple", "Undead Essence x10")), quotes, off);
        assertEquals(60, plain.best().profit());
        assertTrue(plain.hint(plain.best(), 61, true));
        assertFalse(plain.hint(plain.best(), 60, true));
        assertFalse(plain.hint(plain.best(), 61, false));
    }
}
