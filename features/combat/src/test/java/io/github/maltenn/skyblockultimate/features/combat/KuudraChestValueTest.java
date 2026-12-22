package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.KuudraChest.*;
import static io.github.maltenn.skyblockultimate.features.combat.KuudraChestValue.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.skyblock.PetReading;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.*;
import org.junit.jupiter.api.Test;

class KuudraChestValueTest {
    private final FixedPrices prices = new FixedPrices().bazaar(KeyFaction.BARBARIAN.id, 100, 1)
            .bazaar(KeyFaction.MAGE.id, 50, 1).lowestBin(KeyTier.STAR, 10);
    private final KeyBook book = new KeyBook();
    private final Options full = new Options(true, 0, "full");

    @Test
    void shopAndSpecialDrops() {
        book.learn(new KeyShop.Reading(KeyFaction.BARBARIAN,
                Map.of(KeyTier.INFERNAL, new KeyShop.Offer(2_300_000, 75, 3, true))));
        var chest = lore("Paid", KeyTier.INFERNAL, List.of("Contents:", "Crimson Essence x250", "Kuudra Teeth x2",
                "Apex Dragon Shard", "Enchanted Book (Strong Vitality III)", "Crimson Chestplate ✪✪✪",
                "Reroll Shard", "", "Cost", "Infernal Kuudra Key", "Already opened!"));
        assertTrue(chest.opened());
        prices.lowestBin("ESSENCE_CRIMSON", 10).lowestBin("KUUDRA_TEETH", 7).lowestBin("SHARD_APEX_DRAGON", 50)
                .lowestBin("ENCHANTMENT_STRONG_MANA_3", 500).name("ARMOR", "Crimson Chestplate")
                .lowestBin("ARMOR", 3_000_000);
        var result = price(chest, prices, KeyBook.decode(book.encode()), full);
        assertEquals(3_003_064L, result.value());
        assertEquals(2_307_530L, result.cost());
        assertEquals(695_534L, result.net());
        assertEquals("your shop", result.source());
        assertEquals(5, result.lines().size());
        assertEquals("Crimson Chestplate", result.lines().getFirst().name());
    }

    @Test
    void keyModesAndBlocked() {
        var chest = lore("Paid", null, List.of("Contents", "2 x Aurora Staff", "Cost", "Kuudra Key",
                "Can't open another chest!"));
        assertTrue(chest.blocked());
        prices.lowestBin("RUNIC_STAFF", 500).npc("RUNIC_STAFF", 30);
        var result = price(chest, prices, book, full);
        assertEquals("~ default", result.source());
        assertEquals(-199120L, result.net());
        assertEquals(1000L, price(chest, prices, book, new Options(true, 0, "off")).net());
        assertEquals(-199000L, price(chest, prices, book, new Options(true, 0, "coins")).net());
        prices.valuation(Valuation.NPC);
        var npc = price(chest, prices, book, full);
        assertTrue(npc.source().contains("coins only"));
        assertEquals(-199940L, npc.net());
        assertEquals(200000d, book.keyCost(KeyTier.BASIC, prices));
    }

    @Test
    void freePetAndExtraOnlyBoostCrimson() {
        var chest = lore("Free", KeyTier.HOT, List.of("Contents", "Crimson Essence x1,000", "Wither Essence",
                "Heavy Pearl", "Cost", "FREE", "Click to open!"));
        prices.lowestBin("ESSENCE_CRIMSON", 1).lowestBin("ESSENCE_WITHER", 10).lowestBin("HEAVY_PEARL", 5);
        var legendary = new PetReading("Kuudra", 100, Rarity.LEGENDARY, 0, 0, 0, null, true, false);
        var common = new PetReading("Kuudra", 50, Rarity.COMMON, 0, 0, 0, null, false, false);
        assertEquals(20, bonus(legendary));
        assertEquals(5, bonus(common));
        var free = price(chest, prices, book, new Options(true, bonus(legendary), "full"));
        assertEquals(0L, free.cost());
        assertEquals(1215L, free.net());
        assertEquals(1085L, price(chest, prices, book, new Options(true, bonus(common) + 2, "full")).net());
        assertEquals(5L, price(chest, prices, book, new Options(false, 0, "full")).net());
    }

    @Test
    void missingPriceIsNamedAndNotSummed() {
        var chest = lore("Free", KeyTier.HOT, List.of("Contents", "Unknown", "Crimson Essence", "Cost", "FREE"));
        var result = price(chest, prices, book, full);
        assertFalse(result.complete());
        assertNull(result.net());
        assertNull(result.value());
        assertTrue(result.lines().isEmpty());
        assertEquals(List.of("Unknown", "Crimson Essence"), result.missing());
        assertTrue(KuudraProfitCard.panel(List.of(result), result, 0).toString().contains("Unknown"));
    }
}
