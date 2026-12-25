package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.CatalogFacts;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.Prestige;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.UpgradeCost;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class UpgradeAuditTest {
    private static final String CAN = "This item can be reforged!";
    private final FixedPrices prices = new FixedPrices().bazaar("RECOMBOBULATOR_3000", 7e6, 6e6)
            .bazaar("HOT_POTATO_BOOK", 90_000, 80_000).bazaar("FUMING_POTATO_BOOK", 1.2e6, 1e6)
            .lowestBin("THE_ART_OF_WAR", 5e6);

    /** A sword with five essence stars, one Ruby slot that is always open and one that costs coins and gems. */
    private final ItemUpgrades catalogue = new ItemUpgrades() {
        @Override public List<List<UpgradeCost>> starCosts(String id) {
            return Collections.nCopies(5, List.of(new UpgradeCost(UpgradeCost.Kind.ESSENCE, "ESSENCE_WITHER", 100)));
        }
        @Override public Optional<Prestige> prestige(String id) { return Optional.empty(); }
        @Override public Optional<String> previousTier(String id) { return Optional.empty(); }
        @Override public Map<String, List<UpgradeCost>> gemSlotCosts(String id) {
            return Map.of("RUBY_0", List.of(), "JASPER_0", List.of(
                    new UpgradeCost(UpgradeCost.Kind.COINS, UpgradeCost.COINS, 250_000),
                    new UpgradeCost(UpgradeCost.Kind.ITEM, "FLAWLESS_JASPER_GEM", 4)));
        }
        @Override public Optional<CatalogFacts> facts(String id) {
            return Optional.of(new CatalogFacts("ACCESSORY", Optional.empty(), Optional.empty(), false,
                    id.equals("BOOK_OF_PROGRESSION") ? Optional.of(false) : Optional.empty()));
        }
    };

    private static SkyblockItem item(String fields, String... lore) {
        return ItemReader.read(ItemReader.parseJson("{\"id\":\"TEST\"" + fields + "}"), "Test", List.of(lore), 1)
                .orElseThrow();
    }

    private List<String> missing(SkyblockItem item, ItemUpgrades upgrades) {
        return MissingUpgrades.of(item, MissingUpgrades.type(item), prices, upgrades).stream()
                .map(MissingUpgrades.Missing::label).toList();
    }

    private List<String> text(SkyblockItem item) {
        var lines = UpgradeAudit.lines(item, prices, null, true);
        assertTrue(lines.stream().allMatch(TooltipLine::detail), "all of it waits for Shift");
        return lines.stream().map(TooltipLine::text).toList();
    }

    @Test
    void cheapestFirstWithTotalsAndWhatHasNoPriceLast() {
        var sword = item(",\"hot_potato_count\":8", CAN, "LEGENDARY SWORD");
        assertEquals(List.of("2 Hot Potato Books", "The Art of War", "5 Fuming Potato Books", "Recombobulator", "Reforge"),
                missing(sword, null));
        var lines = text(sword);
        assertEquals("Missing upgrades · 18.2M+", lines.getFirst());
        assertEquals("  2 Hot Potato Books · 180k", lines.get(1));
        assertEquals("  Reforge", lines.get(5));
    }

    @Test
    void ironmanSeesNoMarketCost() {
        prices.valuation(Valuation.NPC);
        var lines = text(item("", CAN, "LEGENDARY SWORD"));
        assertEquals("Missing upgrades", lines.getFirst());
        assertTrue(lines.stream().noneMatch(line -> line.contains("·")), lines.toString());
    }

    /** No accessory's lore offers a reforge (453 of 453 in the item data), so none is missing one. */
    @Test
    void accessoriesTakeNoReforgeButAnEnrichmentFromLegendary() {
        assertEquals(List.of("Recombobulator"), missing(item("", "EPIC ACCESSORY"), null));
        assertEquals(List.of("Enrichment"), missing(item(",\"rarity_upgrades\":1", "LEGENDARY DUNGEON ACCESSORY"), null));
        assertEquals(List.of(), missing(item(",\"rarity_upgrades\":1,\"talisman_enrichment\":\"magic_find\"",
                "MYTHIC ACCESSORY"), null));
    }

    @Test
    void slayerWeaponsEquipmentAndToolsAreGearToo() {
        assertTrue(missing(item("", CAN, "LEGENDARY SLAYER SWORD"), null).contains("The Art of War"));
        assertEquals(List.of("Recombobulator", "Reforge"), missing(item("", CAN, "EPIC NECKLACE"), null));
        assertEquals(List.of("Recombobulator", "3 Farming for Dummies"),
                missing(item(",\"modifier\":\"blessed\",\"farming_for_dummies_count\":2", "EPIC FARMING TOOL"), null));
        assertEquals(List.of("Recombobulator", "5 Polarvoid Books", "2 Silex"),
                missing(item(",\"enchantments\":{\"efficiency\":8}", "EPIC DRILL"), null));
        assertFalse(missing(item(",\"artOfPeaceApplied\":1", "EPIC HELMET"), null).contains("The Art of Peace"));
        assertEquals("", MissingUpgrades.type(item("", "LEGENDARY REFORGE STONE")));
    }

    @Test
    void starsAndGemSlotsFollowTheItemList() {
        prices.bazaar("ESSENCE_WITHER", 1_000, 900).bazaar("FLAWLESS_JASPER_GEM", 1e6, 9e5);
        String done = ",\"rarity_upgrades\":1,\"hot_potato_count\":15,\"art_of_war_count\":1";
        var open = item(done + ",\"upgrade_level\":3", "LEGENDARY DUNGEON SWORD");
        assertEquals(List.of("2 stars", "1 locked gem slot", "1 empty gem slot"), missing(open, catalogue));
        var costs = MissingUpgrades.of(open, "SWORD", prices, catalogue);
        assertEquals(200_000, costs.get(0).coins().orElseThrow());
        assertEquals(4_250_000, costs.get(1).coins().orElseThrow());
        assertEquals(List.of("3 master stars"), missing(item(done + ",\"upgrade_level\":7,\"gems\":{\"RUBY_0\":\"FINE\","
                + "\"JASPER_0\":\"FINE\",\"unlocked_slots\":[\"JASPER_0\"]}", "LEGENDARY DUNGEON SWORD"), catalogue));
    }

    /** They only count in Master Mode: nobody is told to buy the first. */
    @Test
    void masterStarsOnlyOnceBegun() {
        String done = ",\"rarity_upgrades\":1,\"hot_potato_count\":15,\"art_of_war_count\":1,\"gems\":{\"RUBY_0\":\"FINE\","
                + "\"JASPER_0\":\"FINE\",\"unlocked_slots\":[\"JASPER_0\"]}";
        assertEquals(List.of(), missing(item(done + ",\"upgrade_level\":5", "LEGENDARY DUNGEON SWORD"), catalogue));
        assertEquals(List.of("4 master stars"),
                missing(item(done + ",\"upgrade_level\":6", "LEGENDARY DUNGEON SWORD"), catalogue));
    }

    /** Hypixel's item list says which accessories never take a Recombobulator. */
    @Test
    void noRecombobulatorWhereItCannotGo() {
        var book = ItemReader.read(ItemReader.parseJson("{\"id\":\"BOOK_OF_PROGRESSION\"}"), "Book of Progression",
                List.of("EPIC ACCESSORY"), 1).orElseThrow();
        assertFalse(missing(book, catalogue).contains("Recombobulator"));
        assertTrue(missing(book, null).contains("Recombobulator"), "without the list nobody knows");
        assertTrue(missing(item("", "EPIC ACCESSORY"), catalogue).contains("Recombobulator"));
    }

    @Test
    void enchantmentsSplitIntoTableAndBooks() {
        prices.bazaar("ENCHANTMENT_CHAMPION_1", 300_000, 200_000).bazaar("ENCHANTMENT_DIVINE_GIFT_1", 5e6, 4e6);
        var lines = text(item(",\"enchantments\":{\"sharpness\":5,\"prosecute\":5,\"mana_steal\":3}", "LEGENDARY SWORD"));
        String all = String.join("\n", lines);
        String table = all.substring(all.indexOf("from the table"), all.indexOf("from books")).replaceAll("\\s+", " ");
        assertTrue(table.contains("Giant Killer or Titan Killer,"), table);
        assertTrue(table.contains("Looting"), table);
        assertFalse(table.contains("Execute"), "Prosecute rules it out: " + table);
        assertFalse(table.contains("Life Steal") || table.contains("Drain"), "Mana Steal rules them out: " + table);
        assertFalse(table.contains("Sharpness"), table);
        assertTrue(all.contains("Not enchanted: from books · from 5.3M+"), all);
        assertTrue(all.contains("Champion, Divine Gift"), all);
        assertTrue(all.endsWith("an ultimate"), all);
        assertTrue(lines.stream().allMatch(line -> line.length() <= 46), all);
    }

    @Test
    void oneOfManyIsNamedByWhatTheyShare() {
        var book = EnchantBooks.load();
        var helmet = book.open(item("", "EPIC HELMET"), "HELMET").stream().map(EnchantBooks.Choice::label).toList();
        assertTrue(helmet.containsAll(List.of("any Protection", "any Vitality", "Big Brain or Small Brain")), helmet.toString());
        var hoe = book.open(item("", "EPIC FARMING TOOL"), "FARMING TOOL").stream().map(EnchantBooks.Choice::label).toList();
        assertTrue(hoe.contains("any Turbo"), hoe.toString());
        var turbo = item(",\"enchantments\":{\"turbo_wheat\":5}", "EPIC FARMING TOOL");
        assertTrue(book.open(turbo, "FARMING TOOL").stream().noneMatch(c -> c.label().contains("Turbo")));
        assertEquals(List.of(), book.open(item(",\"enchantments\":{\"ultimate_one_for_all\":1}", "EPIC SWORD"), "SWORD"));
        // An old Looting is today's.
        assertTrue(book.open(item(",\"enchantments\":{\"looting\":4}", "EPIC SWORD"), "SWORD").stream()
                .noneMatch(c -> c.label().contains("Looting")));
    }

    /** Both became part of Looting in 0.27.3. */
    @Test
    void nobodyIsToldToAddLuckOrChance() {
        for (String type : List.of("SWORD", "BOW")) {
            var open = EnchantBooks.load().open(item("", "EPIC " + type), type).stream().map(EnchantBooks.Choice::label).toList();
            assertTrue(open.contains("Looting"), open.toString());
            assertFalse(open.contains("Luck") || open.contains("Chance"), open.toString());
        }
    }

    @Test
    void everyRowOfTheTableReads() {
        var books = EnchantBooks.load().books();
        assertTrue(books.size() > 140, "books: " + books.size());
        books.values().forEach(book -> {
            assertTrue(book.top() >= book.table() && book.top() >= book.bazaar(), book.toString());
            assertTrue(books.keySet().containsAll(book.conflicts()), book.toString());
        });
    }
}
