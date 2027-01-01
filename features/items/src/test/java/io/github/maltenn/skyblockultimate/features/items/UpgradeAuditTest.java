package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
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
        return text(item, true, 0);
    }

    private List<String> text(SkyblockItem item, boolean enchants, long purse) {
        var lines = UpgradeAudit.lines(item, prices, null, enchants, purse);
        assertTrue(lines.stream().allMatch(TooltipLine::detail), "all of it waits for Shift");
        return lines.stream().map(TooltipLine::text).toList();
    }

    @Test
    void mostGainPerCoinFirstWithTotals() {
        var sword = item(",\"hot_potato_count\":8", CAN, "LEGENDARY SWORD");
        assertEquals(List.of("Reforge", "2 Hot Potato Books", "5 Fuming Potato Books", "Recombobulator", "The Art of War"),
                missing(sword, null));
        assertEquals(List.of("Missing upgrades · 18.2M · purse: first 2 of 5", "  Reforge · 500 a roll",
                "  2 Hot Potato Books · +1.5% damage · 180k", "  5 Fuming Potato Books · +3.7% damage · 6M",
                "  Recombobulator · +3.2% damage · 7M", "  The Art of War · +0.5% damage · 5M"), text(sword, false, 3_000_000));
        assertEquals("Missing upgrades · 18.2M · purse: all 5", text(sword, false, 20_000_000).getFirst());
        assertEquals("Missing upgrades · 18.2M", text(sword, false, 100).getFirst());
        assertEquals("Missing upgrades · 18.2M+", text(sword).getFirst(), "what has no price is not free");
    }

    /** Ten Hot ones come first in the game, whatever they cost. */
    @Test
    void nothingStandsBeforeWhatItNeeds() {
        prices.bazaar("HOT_POTATO_BOOK", 1e6, 9e5);
        assertEquals(List.of("10 Hot Potato Books", "5 Fuming Potato Books"),
                missing(item(",\"modifier\":\"sharp\"", "LEGENDARY SWORD"), null).stream().filter(s -> s.contains("Potato")).toList());
    }

    /** From 20M on a part nobody can rate is for a finished item, and never in the sum. */
    @Test
    void theDearOnesWaitInOneLine() {
        prices.bazaar("RECOMBOBULATOR_3000", 25e6, 24e6);
        assertEquals(List.of("Missing upgrades", "  Last: Recombobulator 25M"), text(item("", "RARE ACCESSORY"), false, 0));
    }

    @Test
    void ironmanSeesNoMarketCost() {
        prices.valuation(Valuation.NPC);
        var lines = text(item("", CAN, "LEGENDARY SWORD"));
        assertEquals("Missing upgrades", lines.getFirst());
        // The blacksmith's fee and the player's own choice are no market prices.
        assertTrue(lines.stream().noneMatch(line -> line.contains("·") && !line.endsWith("a roll") && !line.matches(".* · \\+[0-9.]+% [a-zA-Z ]+")
                && !line.endsWith("your choice")), lines.toString());
        assertTrue(lines.contains("  Reforge · 500 a roll"), lines.toString());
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
        assertEquals(List.of("Reforge", "Recombobulator"), missing(item("", CAN, "EPIC NECKLACE"), null));
        assertEquals(List.of("Recombobulator", "3 Farming for Dummies"),
                missing(item(",\"modifier\":\"blessed\",\"farming_for_dummies_count\":2", "EPIC FARMING TOOL"), null));
        assertEquals(List.of("Recombobulator", "Amber-Polished Drill Engine", "Divan's Powder Coating",
                        "Sunny Side Goblin Omelette", "Auspicious reforge", "5 Polarvoid Books", "2 Silex", "Fuel tank"),
                missing(item(",\"enchantments\":{\"efficiency\":8}", "EPIC DRILL"), null));
        assertFalse(missing(item(",\"artOfPeaceApplied\":1", "EPIC HELMET"), null).contains("The Art of Peace"));
        assertEquals("", MissingUpgrades.type(item("", "LEGENDARY REFORGE STONE")));
    }

    @Test
    void starsAndGemSlotsFollowTheItemList() {
        prices.bazaar("ESSENCE_WITHER", 1_000, 900).bazaar("FLAWLESS_JASPER_GEM", 1e6, 9e5);
        String done = ",\"rarity_upgrades\":1,\"hot_potato_count\":15,\"art_of_war_count\":1";
        var open = item(done + ",\"upgrade_level\":3", "LEGENDARY DUNGEON SWORD");
        assertEquals(List.of("1 locked gem slot", "2 stars, 200 Wither", "1 empty gem slot"), missing(open, catalogue));
        var costs = MissingUpgrades.of(open, "SWORD", prices, catalogue);
        assertEquals(200_000, costs.get(1).coins().orElseThrow());
        assertEquals(4_250_000, costs.get(0).coins().orElseThrow());
        assertTrue(costs.get(2).coins().isEmpty(), "no price is not free");
        prices.bazaar("FINE_RUBY_GEM", 25_000, 20_000);
        var gem = MissingUpgrades.of(open, "SWORD", prices, catalogue).getFirst();
        assertEquals("1 empty gem slot", gem.label());
        assertEquals(25_000, gem.coins().orElseThrow());
        assertEquals(Map.of("FINE_RUBY_GEM", 1L), gem.parts());
        assertEquals(List.of("Flawless Jasper", "Flawless Ruby", "3 master stars"), missing(item(done + ",\"upgrade_level\":7,\"gems\":{\"RUBY_0\":\"FINE\","
                + "\"JASPER_0\":\"FINE\",\"unlocked_slots\":[\"JASPER_0\"]}", "LEGENDARY DUNGEON SWORD"), catalogue));
    }

    /** They only count in Master Mode: nobody is told to buy the first. */
    @Test
    void masterStarsOnlyOnceBegun() {
        String done = ",\"rarity_upgrades\":1,\"hot_potato_count\":15,\"art_of_war_count\":1,\"gems\":{\"RUBY_0\":\"FINE\","
                + "\"JASPER_0\":\"FINE\",\"unlocked_slots\":[\"JASPER_0\"]}";
        assertEquals(List.of("Flawless Jasper", "Flawless Ruby"), missing(item(done + ",\"upgrade_level\":5", "LEGENDARY DUNGEON SWORD"), catalogue));
        assertEquals(List.of("Flawless Jasper", "Flawless Ruby", "4 master stars"),
                missing(item(done + ",\"upgrade_level\":6", "LEGENDARY DUNGEON SWORD"), catalogue));
    }

    private MissingUpgrades.Missing of(SkyblockItem item, String start) {
        String type = MissingUpgrades.type(item);
        var steps = MissingUpgrades.unsorted(item, type, prices, null);
        steps.addAll(EnchantSteps.of(item, type, prices).steps());
        return MissingUpgrades.sorted(steps, prices).stream().filter(s -> s.label().startsWith(start)).findFirst().orElse(null);
    }

    /** What Marc asked for on 2026-12-30: cheap and useless comes last or not at all. */
    @Test
    void aDearStepThatDoesMoreStandsBeforeACheapOne() {
        prices.bazaar("ENCHANTMENT_SHARPNESS_6", 100_000, 90_000).bazaar("ENCHANTMENT_SCAVENGER_5", 1_000, 900)
                .bazaar("ENCHANTMENT_CUBISM_6", 5e6, 4e6).bazaar("RECOMBOBULATOR_3000", 7e6, 6e6);
        var sword = item(",\"modifier\":\"sharp\",\"enchantments\":{\"sharpness\":5,\"scavenger\":4,\"cubism\":5}", "LEGENDARY SWORD");
        assertNull(of(sword, "Scavenger"), "coins from mobs are not worth a book");
        double sharpness = of(sword, "Sharpness VI").value(true), recombobulator = of(sword, "Recombobulator").value(true);
        assertTrue(sharpness > recombobulator && recombobulator > of(sword, "Cubism VI").value(true));
        var lines = text(sword);
        assertTrue(lines.getLast().endsWith("of little use left out"), lines.toString());
    }

    /** What hits harder does nothing for a sword that is there to teleport. */
    @Test
    void aTeleportSwordTakesOnlyWhatHelpsItTeleport() {
        prices.bazaar("TRANSMISSION_TUNER", 20_000, 19_000).name("TRANSMISSION_TUNER", "Transmission Tuner");
        var sword = ItemReader.read(ItemReader.parseJson("{\"id\":\"ASPECT_OF_THE_VOID\",\"enchantments\":{\"ultimate_wise\":4}}"),
                "Aspect of the Void", List.of("Damage: +120", "Strength: +100", "EPIC SWORD"), 1).orElseThrow();
        assertEquals(List.of("4 Transmission Tuners"), missing(sword, null));
        var enchants = EnchantSteps.of(sword, "SWORD", prices);
        assertEquals(List.of(), enchants.table());
        assertEquals(List.of("Ultimate Wise V"), MissingUpgrades.sorted(enchants.steps(), prices).stream()
                .map(MissingUpgrades.Missing::label).toList());
    }

    /** A gem is raised a quality at a time, and the best gem for the job goes into an empty slot, not the cheapest. */
    @Test
    void gemsForTheJobAndTheNextQuality() {
        prices.bazaar("FLAWLESS_RUBY_GEM", 2e6, 1e6);
        var plate = item(",\"rarity_upgrades\":1,\"hot_potato_count\":15,\"modifier\":\"ancient\",\"gems\":{\"RUBY_0\":\"FINE\","
                + "\"RUBY_1\":\"FINE\"}", "Health: +300", "Defense: +200", "MYTHIC CHESTPLATE");
        var rubies = of(plate, "2 Flawless Ruby");
        assertEquals(4e6, rubies.coins().orElseThrow());
        assertEquals(Map.of("FLAWLESS_RUBY_GEM", 2L), rubies.parts());
        assertTrue(rubies.does().endsWith("defense"), rubies.does());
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
    void tableEnchantsAreFreeAndBooksHaveAPrice() {
        prices.bazaar("ENCHANTMENT_CHAMPION_1", 300_000, 200_000).bazaar("ENCHANTMENT_DIVINE_GIFT_1", 5e6, 4e6);
        var blade = item(",\"enchantments\":{\"sharpness\":4,\"prosecute\":5,\"mana_steal\":3}", "LEGENDARY SWORD");
        var steps = EnchantSteps.of(blade, "SWORD", prices);
        assertTrue(steps.table().containsAll(List.of("Sharpness V", "Giant Killer or Titan Killer", "Looting")), steps.toString());
        assertTrue(steps.table().stream().noneMatch(s -> s.contains("Execute") || s.contains("Life Steal")
                || s.contains("Drain") || s.contains("Mana Steal")), "ruled out: " + steps.table());
        var byLabel = new java.util.HashMap<String, MissingUpgrades.Missing>();
        steps.steps().forEach(step -> byLabel.put(step.label(), step));
        assertEquals("300k", byLabel.get("Champion").price(true));
        assertEquals(0, byLabel.get("Champion").gain().orElseThrow().percent(), "XP makes nobody hit harder");
        assertEquals("your choice", byLabel.get("An ultimate enchantment").price(true));
        // Nobody offers it: a buy order at one coin is no price.
        prices.bazaar("ENCHANTMENT_DIVINE_GIFT_1", 0, 1);
        assertTrue(EnchantSteps.of(blade, "SWORD", prices).steps().stream().anyMatch(s -> s.label().equals("Divine Gift")
                && s.price(true).equals("no price")));
        assertTrue(steps.steps().stream().allMatch(s -> s.coins().isEmpty() || s.coins().getAsDouble() > 0));
        var lines = text(blade);
        assertTrue(lines.get(1).startsWith("  From the table: "), lines.toString());
        assertTrue(lines.get(1).endsWith("more"), lines.toString());
        assertTrue(lines.stream().allMatch(line -> line.length() <= 50), lines.toString());
        assertTrue(lines.size() <= 9, lines.toString());
    }

    private MissingUpgrades.Missing step(String enchant, int level, String type) {
        var steps = EnchantSteps.of(item(",\"enchantments\":{\"" + enchant + "\":" + level + "}", "EPIC " + type), type, prices);
        String name = EnchantBooks.load().find(enchant).orElseThrow().name() + " ";
        return steps.steps().stream().filter(s -> s.label().startsWith(name)).findFirst().orElse(null);
    }

    /** Every way to the next level, and the cheapest wins. */
    @Test
    void nextLevelTheCheapestWay() {
        prices.bazaar("ENCHANTMENT_PROTECTION_6", 3e6, 2e6).bazaar("ENCHANTMENT_PROTECTION_7", 90e6, 80e6);
        var six = step("protection", 5, "HELMET");
        assertEquals("Protection VI", six.label());
        assertEquals(Map.of("ENCHANTMENT_PROTECTION_6", 1L), six.parts());
        assertEquals(90e6, step("protection", 6, "HELMET").coins().orElseThrow(), "two VI books never make a VII");
        assertEquals(null, step("protection", 7, "HELMET"), "at its top");

        // One more book of the level it has, itself cheaper as two lower ones.
        prices.bazaar("ENCHANTMENT_ULTIMATE_WISE_5", 40e6, 39e6).bazaar("ENCHANTMENT_ULTIMATE_WISE_4", 12e6, 11e6);
        var wise = step("ultimate_wise", 4, "SWORD");
        assertEquals("Ultimate Wise V (1 IV book)", wise.text(true));
        assertEquals("Ultimate Wise V", wise.text(false));
        assertEquals(12e6, wise.coins().orElseThrow());
        prices.bazaar("ENCHANTMENT_ULTIMATE_WISE_3", 5e6, 4e6);
        assertEquals("Ultimate Wise V (2 III books)", step("ultimate_wise", 4, "SWORD").text(true));
        assertEquals(Map.of("ENCHANTMENT_ULTIMATE_WISE_3", 2L), step("ultimate_wise", 4, "SWORD").parts());

        // The last level comes from an item of its own.
        assertTrue(step("critical", 6, "SWORD").coins().isEmpty());
        prices.bazaar("POINTY_EYE", 8e6, 7e6);
        assertEquals("Critical VII (Pointy Eye)", step("critical", 6, "SWORD").text(true));
        assertEquals("Turbo-Wheat VI", step("turbo_wheat", 5, "FARMING TOOL").label());
        assertTrue(step("turbo_wheat", 5, "FARMING TOOL").coins().isEmpty());
        prices.bazaar("TURBO_GOURD", 2e6, 1e6);
        assertEquals(Map.of("TURBO_GOURD", 1L), step("turbo_wheat", 5, "FARMING TOOL").parts());

        // By use, not by books, and what the game merged into Looting.
        assertEquals(null, step("champion", 1, "SWORD"));
        assertEquals(null, step("luck", 5, "SWORD"));
    }

    @Test
    void ironmanGetsTheNextBookWithoutAMarketRoute() {
        prices.bazaar("ENCHANTMENT_ULTIMATE_WISE_3", 5e6, 4e6).valuation(Valuation.NPC);
        var wise = step("ultimate_wise", 4, "SWORD");
        assertEquals(Map.of("ENCHANTMENT_ULTIMATE_WISE_5", 1L), wise.parts());
        assertTrue(wise.coins().isEmpty());
        assertEquals("", wise.price(false));
    }

    /** Malik has to make it a dungeon item first. */
    @Test
    void noStarsBeforeAnItemIsMadeADungeonItem() {
        var convertible = new ItemUpgrades() {
            @Override public List<List<UpgradeCost>> starCosts(String id) { return catalogue.starCosts(id); }
            @Override public Optional<Prestige> prestige(String id) { return Optional.empty(); }
            @Override public Optional<String> previousTier(String id) { return Optional.empty(); }
            // As Hypixel's list has the Arack: a price for the step, and no Catacombs level.
            @Override public boolean dungeonConvertible(String id) { return true; }
        };
        // As it has the Axe of the Shredded: a Catacombs level and five stars, and no such step.
        var asItIs = new ItemUpgrades() {
            @Override public List<List<UpgradeCost>> starCosts(String id) { return catalogue.starCosts(id); }
            @Override public Optional<Prestige> prestige(String id) { return Optional.empty(); }
            @Override public Optional<String> previousTier(String id) { return Optional.empty(); }
            @Override public java.util.OptionalInt catacombsLevel(String id) { return java.util.OptionalInt.of(25); }
        };
        assertEquals(List.of("1 star, 100 Wither", "4 more stars, 400 Wither"),
                missing(item("", "EPIC SWORD"), asItIs).stream().filter(s -> s.contains("star")).toList());
        assertTrue(MissingUpgrades.listsStars(item("", "EPIC SWORD"), asItIs));
        assertTrue(missing(item("", "EPIC BOW"), convertible).stream().noneMatch(s -> s.contains("star")));
        assertEquals(List.of("3 stars, 300 Wither", "2 more stars, 200 Wither"),
                missing(item("", "EPIC DUNGEON BOW"), convertible).stream().filter(s -> s.contains("star")).toList());
        assertFalse(MissingUpgrades.listsStars(item("", "EPIC BOW"), convertible));
        assertTrue(MissingUpgrades.listsStars(item("", "EPIC DUNGEON BOW"), convertible));
    }

    private static SkyblockItem named(String id, String fields, String... lore) {
        return ItemReader.read(ItemReader.parseJson("{\"id\":\"" + id + "\"" + fields + "}"), id, List.of(lore), 1).orElseThrow();
    }

    private List<String> offered(SkyblockItem item) {
        return EnchantSteps.of(item, MissingUpgrades.type(item), prices).steps().stream().map(MissingUpgrades.Missing::label).toList();
    }

    /** Cheapest first put Pesterminator and Ice Cold on top of a damage set, one click from the buy list. */
    @Test
    void aPieceLacksOnlyTheBooksOfItsOwnJob() {
        for (String book : List.of("PESTERMINATOR_1", "ICE_COLD_1", "FOREST_PLEDGE_3", "SCUBA_1", "GREEN_THUMB_1", "TRUE_PROTECTION_1")) {
            prices.bazaar("ENCHANTMENT_" + book, 20_000, 10_000);
        }
        var damage = offered(named("X", "", "Strength: +40", "Crit Damage: +30%", "LEGENDARY CHESTPLATE"));
        assertTrue(damage.contains("True Protection"), damage.toString());
        for (String other : List.of("Pesterminator", "Ice Cold", "Forest Pledge", "Scuba")) {
            assertFalse(damage.contains(other), other + " on a damage piece: " + damage);
        }
        var farming = offered(named("X", "", "Farming Fortune: +35", "LEGENDARY CHESTPLATE"));
        assertTrue(farming.contains("Pesterminator") && !farming.contains("Ice Cold") && !farming.contains("Scuba"), farming.toString());
        assertTrue(offered(named("X", "", "Mining Speed: +80", "LEGENDARY CHESTPLATE")).contains("Ice Cold"));
        assertTrue(offered(named("X", "", "Foraging Fortune: +30", "LEGENDARY CHESTPLATE")).contains("Forest Pledge"));
        assertFalse(offered(named("X", "", "Strength: +10", "EPIC NECKLACE")).contains("Green Thumb"));
        assertTrue(offered(named("X", "", "Farming Fortune: +5", "EPIC NECKLACE")).contains("Green Thumb"));
        // What the player put on is theirs: its next level is still named.
        prices.bazaar("ENCHANTMENT_PESTERMINATOR_3", 90_000, 80_000);
        assertTrue(offered(named("X", ",\"enchantments\":{\"pesterminator\":2}", "Strength: +40", "LEGENDARY CHESTPLATE"))
                .contains("Pesterminator III"));
    }

    /** The table gives Looting V to tools too, as the game does. Bought levels are for what finishes mobs. */
    @Test
    void noBoughtLootingOnATool() {
        prices.bazaar("ENCHANTMENT_LOOTING_NEW_6", 3e6, 2e6);
        for (String tool : List.of("DRILL", "PICKAXE", "AXE", "FISHING ROD")) {
            assertNull(step("looting_new", 5, tool), tool);
            assertTrue(EnchantSteps.of(item("", "EPIC " + tool), tool, prices).table().contains("Looting"), tool);
        }
        for (String weapon : List.of("SWORD", "BOW", "LONGSWORD")) assertEquals("Looting VI", step("looting_new", 5, weapon).label());
    }

    /** The cheapest Turbo book of all is one for another crop. */
    @Test
    void theTurboBookIsTheOneOfTheToolsCrop() {
        prices.bazaar("ENCHANTMENT_TURBO_CACTUS_1", 1_000, 900).bazaar("ENCHANTMENT_TURBO_WHEAT_1", 50_000, 40_000);
        var wheat = EnchantSteps.of(named("THEORETICAL_HOE_WHEAT_3", "", "LEGENDARY FARMING TOOL"), "FARMING TOOL", prices).steps()
                .stream().filter(s -> s.label().contains("Turbo")).toList();
        assertEquals(1, wheat.size());
        assertEquals("Turbo-Wheat", wheat.getFirst().label());
        assertEquals(Map.of("ENCHANTMENT_TURBO_WHEAT_1", 1L), wheat.getFirst().parts());
        var any = EnchantSteps.of(named("BASIC_GARDENING_HOE", "", "COMMON FARMING TOOL"), "FARMING TOOL", prices).steps()
                .stream().filter(s -> s.label().contains("Turbo")).toList();
        assertEquals(1, any.size());
        assertTrue(any.getFirst().parts().isEmpty() && any.getFirst().coins().isEmpty(), "nothing to buy by guess: " + any);
    }

    /** An accessory is recombobulated for Accessory Power: none is gained above Legendary, and Special ones have none. */
    @Test
    void noRecombobulatorWhereItGainsNothing() {
        assertEquals(List.of("Recombobulator"), missing(item("", "RARE ACCESSORY"), null));
        assertTrue(missing(item("", "LEGENDARY ACCESSORY"), null).contains("Recombobulator"));
        assertFalse(missing(item("", "MYTHIC ACCESSORY"), null).contains("Recombobulator"));
        assertFalse(missing(item("", "SPECIAL ACCESSORY"), null).contains("Recombobulator"));
        assertFalse(missing(item("", "VERY SPECIAL HELMET"), null).contains("Recombobulator"));
        assertTrue(missing(item("", "SPECIAL HELMET"), null).contains("Recombobulator"), "armor still gains stats");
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
