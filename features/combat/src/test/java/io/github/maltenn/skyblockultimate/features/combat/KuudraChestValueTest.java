package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.KuudraChest.*;
import static io.github.maltenn.skyblockultimate.features.combat.KuudraChestValue.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.core.item.CatalogItemUpgrades;
import io.github.maltenn.skyblockultimate.core.item.ItemCatalog;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import java.nio.charset.StandardCharsets;
import io.github.maltenn.skyblockultimate.api.price.SaleFees;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.skyblock.PetReading;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.*;
import org.junit.jupiter.api.Test;

class KuudraChestValueTest {
    private final FixedPrices prices = new FixedPrices().bazaar(KeyFaction.BARBARIAN.id, 100, 1)
            .bazaar(KeyFaction.MAGE.id, 50, 1).lowestBin(KeyTier.STAR, 10);
    private final KeyBook book = new KeyBook();
    private final Options full = new Options(true, 0, "full");
    private final Options compare = new Options(true, 20, "full", true, null);

    private Result preview(String name, Options options) {
        var chest = lore("Free", KeyTier.HOT, List.of("Contents", name, "Cost", "FREE"));
        return price(chest, prices, book, options);
    }

    @Test
    void catalogWinsAndOnlyCrimsonCounts() throws Exception {
        prices.lowestBin("ESSENCE_CRIMSON", 10);
        for (String id : List.of("MOLTEN_NECKLACE", "MOLTEN_CLOAK", "MOLTEN_BELT", "MOLTEN_BRACELET",
                "RUNIC_STAFF", "HOLLOW_WAND", "TORMENTOR", "KUUDRA_MANDIBLE", "AURORA_BOOTS")) {
            var catalog = ItemCatalog.parse("""
                    {"success":true,"items":[
                      {"id":"%s","material":"STICK","salvages":[
                        {"type":"ESSENCE","essence_type":"CRIMSON","amount":500}]},
                      {"id":"TERROR_BOOTS","material":"STICK","salvages":[
                        {"type":"ESSENCE","essence_type":"WITHER","amount":999}]}]}
                    """.formatted(id).getBytes(StandardCharsets.UTF_8));
            var options = new Options(true, 20, "full", true, new CatalogItemUpgrades(() -> catalog));
            prices.name(id, "Gear").lowestBin(id, 100).name("TERROR_BOOTS", "Terror Boots").lowestBin("TERROR_BOOTS", 1);
            var result = preview("Gear", options);
            assertEquals(5000L, result.salvageNet(), id);
            assertFalse(result.estimated());
            assertNull(preview("Gear §6✪", options).lines().getFirst().salvage());
            assertNull(preview("Terror Boots", options).lines().getFirst().salvage());
        }
    }

    @Test
    void aFeatherWithoutAnNpcPriceDoesNotHideTheChest() {
        prices.name("REWARD", "Reward").npc("REWARD", 5000).lowestBin("REWARD", 9000);
        var chest = lore("Paid", KeyTier.HOT, List.of("Contents", "Reward", "Cost", "Hot Kuudra Key")).afterReroll();
        assertNull(price(chest, prices, book, full).net(), "On the market its price is missing");
        prices.valuation(Valuation.NPC);
        assertNotNull(price(chest, prices, book, full).net());
    }

    @Test
    void colorsExactArmorAndUnknownStars() {
        prices.lowestBin("ESSENCE_CRIMSON", 10).name("CRIMSON_HELMET", "Crimson Helmet")
                .lowestBin("CRIMSON_HELMET", 100);
        assertEquals(1200L, preview("Crimson Helmet", compare).salvageNet());
        var seven = preview("Crimson Helmet §d✪✪§6✪✪✪", compare);
        assertEquals(3080L, seven.salvageNet());
        assertTrue(seven.estimated());
        for (String stars : List.of("✪", "§d✪✪✪✪", "§a✪", "✪§6✪"))
            assertNull(preview("Crimson Helmet " + stars, compare).lines().getFirst().salvage());
        for (var id : List.of("HOT_CRIMSON_HELMET", "BURNING_TERROR_BOOTS", "FIERY_HOLLOW_LEGGINGS",
                "INFERNAL_AURORA_CHESTPLATE", "OTHER_HELMET", "CRIMSON_CLOAK", "MOLTEN_BELT")) {
            prices.name(id, "Gear").lowestBin(id, 1);
            assertNull(preview("Gear", compare).lines().getFirst().salvage());
        }
    }

    @Test
    void saleTiesBonusOnlyFlipAndOneSidedPrices() {
        String id = "FERVOR_BOOTS";
        prices.name(id, "Fervor Boots").lowestBin("ESSENCE_CRIMSON", 10);
        var missing = preview("Fervor Boots", compare);
        assertNull(missing.net());
        assertNull(missing.salvageNet());
        assertEquals(1200L, missing.lines().getFirst().salvage().coins());
        for (int sale : List.of(1200, 1300, 5000)) {
            prices.lowestBin(id, sale);
            var result = preview("Fervor Boots", compare);
            assertEquals((long) sale, result.net());
            assertNull(result.salvageNet());
            assertFalse(KuudraProfitCard.panel(List.of(result), result, sale, 0, OptionalDouble.empty()).toString().contains("salvage"));
        }
        prices.valuation(Valuation.NPC).npc(id, 50);
        var npc = preview("Fervor Boots", compare);
        assertNull(npc.salvageNet());
        assertTrue(KuudraProfitCard.panel(List.of(npc), npc, 50, 0, OptionalDouble.empty()).toString().contains("salvage ~120 essence"));
    }

    /** Armor at 9,830 on the Auction House against 120 essence at 82: the sale loses 1%, the essence 1.25%. */
    @Test
    void sellOrSalvageComparesAfterFees() {
        prices.name("FERVOR_BOOTS", "Fervor Boots").bazaar("ESSENCE_CRIMSON", 90, 82).lowestBin("FERVOR_BOOTS", 9_830);
        var before = preview("Fervor Boots", compare);
        assertEquals(9_840L, before.salvageNet());
        var fees = new Options(true, 20, "full", true, null, true, KuudraFavorites.NONE, new SaleFees(true, 0.0125, 0));
        var after = preview("Fervor Boots", fees);
        assertEquals(9_732L, after.net());
        assertNull(after.salvageNet(), "9,732 against 9,717 after fees");
    }

    @Test
    void mixedChestOnlyReplacesTheCheaperSaleAndPartialStacksHaveNoNet() {
        prices.name("TERROR_BOOTS", "Terror Boots").lowestBin("TERROR_BOOTS", 100)
                .name("CRIMSON_HELMET", "Crimson Helmet").lowestBin("CRIMSON_HELMET", 1_000_000)
                .lowestBin("ESSENCE_CRIMSON", 10);
        var chest = lore("Free", KeyTier.HOT, List.of("Contents", "Terror Boots", "Crimson Helmet",
                "Crimson Essence x2000", "Cost", "FREE"));
        var result = price(chest, prices, book, compare);
        assertEquals(1_024_100L, result.net());
        assertEquals(1_025_200L, result.salvageNet());
        var item = ItemReader.read(Map.of("id", "TERROR_BOOTS"), "Terror Boots", List.of(), 1).orElseThrow();
        var menu = new Menu(Menu.UNKNOWN, "Free Chest", Optional.empty(), 54, List.of());
        var partial = stacks(chest, new MenuContents(Optional.of(menu), List.of(item)));
        var incomplete = price(partial, prices, book, compare);
        assertNull(incomplete.net());
        assertNull(incomplete.salvageNet());
        assertEquals(1, incomplete.lines().size());
    }

    @Test
    void stackStarsOverrideGlyphsAndUpgradesProtectGear() {
        prices.lowestBin("ESSENCE_CRIMSON", 10).lowestBin("HOLLOW_BOOTS", 1);
        for (var extra : List.of(Map.of("attributes", Map.of("speed", 1)), Map.of("attributes", Map.of("speed", 2)),
                Map.of("rarity_upgrades", 1), Map.of("gems", Map.of("JADE_0", "PERFECT")),
                Map.of("enchantments", Map.of("growth", 1)))) {
            var data = new HashMap<String, Object>(extra);
            data.put("id", "HOLLOW_BOOTS");
            data.put("upgrade_level", 7);
            var item = ItemReader.read(data, "Hollow Boots ✪", List.of(), 1).orElseThrow();
            var menu = new Menu(Menu.UNKNOWN, "Free Chest", Optional.empty(), 54, List.of());
            var button = lore("Free", KeyTier.HOT, List.of("Contents", "Hollow Boots", "Cost", "FREE"));
            var result = price(stacks(button, new MenuContents(Optional.of(menu), List.of(item))), prices, book, compare);
            if (extra.equals(Map.of("attributes", Map.of("speed", 1)))) assertEquals(3080L, result.salvageNet());
            else assertNull(result.salvageNet(), extra.toString());
        }
    }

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

    /** A Hero of his faction who has not opened the Emissary yet: 20% off, not the list price. */
    @Test
    void theKeyCostKnowsTheReputation() {
        var chest = lore("Paid", KeyTier.INFERNAL, List.of("Contents", "Aurora Staff", "Cost", "Infernal Kuudra Key"));
        prices.lowestBin("RUNIC_STAFF", 2_700_000);
        var coins = new Options(true, 0, "coins");
        book.widget(KeyFaction.MAGE, 12_000L);
        var result = price(chest, prices, book, coins);
        assertEquals(2_400_000L, result.cost());
        assertEquals(300_000L, result.net());
        assertEquals("usual price · coins only", result.source());
    }

    @Test
    void keyModesAndBlocked() {
        var chest = lore("Paid", null, List.of("Contents", "2 x Aurora Staff", "Cost", "Kuudra Key",
                "Can't open another chest!"));
        assertTrue(chest.blocked());
        prices.lowestBin("RUNIC_STAFF", 500).npc("RUNIC_STAFF", 30);
        var result = price(chest, prices, book, full);
        assertEquals("usual price", result.source());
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
        // Since patch 0.24.2 the essence perk starts at Rare.
        assertEquals(0, bonus(common));
        assertEquals(0, bonus(new PetReading("Kuudra", 100, Rarity.UNCOMMON, 0, 0, 0, null, false, false)));
        var rare = new PetReading("Kuudra", 100, Rarity.RARE, 0, 0, 0, null, false, false);
        assertEquals(15, bonus(rare));
        var free = price(chest, prices, book, new Options(true, bonus(legendary), "full"));
        assertEquals(0L, free.cost());
        assertEquals(1215L, free.net());
        assertEquals(1185L, price(chest, prices, book, new Options(true, bonus(rare) + 2, "full")).net());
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
        assertTrue(KuudraProfitCard.panel(List.of(result), result, 0, 0, OptionalDouble.empty()).toString().contains("Unknown"));
    }
}
