package io.github.maltenn.skyblockultimate.core.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.UpgradeCost;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class CatalogItemUpgradesTest {
    @Test
    void officialCostsAndReverseLinks() throws Exception {
        try (var in = getClass().getResourceAsStream("/upgrades.json")) {
            var catalog = ItemCatalog.parse(in.readAllBytes());
            assertEquals(0, catalog.skipped());
            var upgrades = new CatalogItemUpgrades(() -> catalog);
            assertEquals(3350, upgrades.starCosts("hyperion").stream().flatMap(List::stream)
                    .filter(c -> c.id().equals("ESSENCE_WITHER")).mapToInt(UpgradeCost::amount).sum());
            assertEquals(10, upgrades.starCosts("FIRE_VEIL_WAND").size());
            assertEquals("CRIMSON_CHESTPLATE", upgrades.previousTier("HOT_CRIMSON_CHESTPLATE").orElseThrow());
            var prestige = upgrades.prestige("CRIMSON_CHESTPLATE").orElseThrow();
            assertEquals("HOT_CRIMSON_CHESTPLATE", prestige.nextId());
            assertEquals(List.of(new UpgradeCost(UpgradeCost.Kind.ESSENCE, "ESSENCE_CRIMSON", 150),
                    new UpgradeCost(UpgradeCost.Kind.ITEM, "KUUDRA_TEETH", 10)), prestige.costs());
        }
    }

    @Test
    void badRowsDoNotRenumberLaterStarsOrLoseItems() throws Exception {
        var catalog = ItemCatalog.parse("""
                {"items":[{"id":"X","material":"STONE","upgrade_costs":[false,[
                  {"type":"ITEM","amount":2},{"type":"ITEM","item_id":"Y","amount":1.5},
                  {"type":"COINS","amount":1},{"type":"ITEM","item_id":"Y","amount":2}]],
                  "prestige":{"item_id":"Z","costs":false}},
                  {"id":"Y","material":"STONE","upgrade_costs":1}]}
                """.getBytes(StandardCharsets.UTF_8));
        assertEquals(6, catalog.skipped());
        assertEquals(2, catalog.size());
        var upgrades = new CatalogItemUpgrades(() -> catalog);
        assertTrue(upgrades.previousTier("Z").isEmpty());
        assertEquals(List.of(List.of(), List.of(new UpgradeCost(UpgradeCost.Kind.ITEM, "Y", 2))),
                upgrades.starCosts("X"));
    }

    /** Fields as SkyHanni EliteItemResourceJson.kt and NeuEssenceCostJson.kt read them. */
    @Test
    void theCatacombsLevelOfAConvertedItem() throws Exception {
        var catalog = ItemCatalog.parse("""
                {"items":[
                  {"id":"ASPECT_OF_THE_DRAGON","material":"DIAMOND_SWORD","catacombs_requirements":[
                    {"type":"DUNGEON_SKILL","dungeon_type":"CATACOMBS","level":12}]},
                  {"id":"SPIRIT_MASK","material":"SKULL_ITEM","catacombs_requirements":[
                    {"type":"DUNGEON_TIER","dungeon_type":"MASTER_CATACOMBS","tier":4},
                    {"type":"DUNGEON_SKILL","dungeon_type":"CATACOMBS","level":15}]},
                  {"id":"ODD","material":"STICK","catacombs_requirements":[{"type":"DUNGEON_SKILL","level":"x"}, 3]},
                  {"id":"STICK","material":"STICK"}]}
                """.getBytes(StandardCharsets.UTF_8));
        assertEquals(0, catalog.skipped());
        var upgrades = new CatalogItemUpgrades(() -> catalog);
        assertEquals(12, upgrades.catacombsLevel("aspect_of_the_dragon").orElseThrow());
        assertEquals(15, upgrades.catacombsLevel("SPIRIT_MASK").orElseThrow());
        assertTrue(upgrades.catacombsLevel("ODD").isEmpty());
        assertTrue(upgrades.catacombsLevel("STICK").isEmpty());
    }

    /** The two fields do not come together: the Arack has only the price, the Axe of the Shredded only the level. */
    @Test
    void whichItemsMalikConverts() throws Exception {
        var catalog = ItemCatalog.parse("""
                {"items":[
                  {"id":"ARACK","material":"IRON_SWORD","can_auction":true,
                    "dungeon_item_conversion_cost":{"essence_type":"SPIDER","amount":30}},
                  {"id":"AXE_OF_THE_SHREDDED","material":"DIAMOND_AXE","catacombs_requirements":[
                    {"type":"DUNGEON_SKILL","dungeon_type":"CATACOMBS","level":25}]},
                  {"id":"LIVID_DAGGER","material":"IRON_SWORD","dungeon_item":true},
                  {"id":"ODD","material":"STICK","dungeon_item_conversion_cost":"x"}]}
                """.getBytes(StandardCharsets.UTF_8));
        var upgrades = new CatalogItemUpgrades(() -> catalog);
        assertTrue(upgrades.dungeonConvertible("arack"));
        assertEquals(Optional.of(true), upgrades.auctionable("ARACK"), "the other flags stay");
        assertFalse(upgrades.dungeonConvertible("AXE_OF_THE_SHREDDED"));
        assertFalse(upgrades.dungeonConvertible("LIVID_DAGGER"));
        assertFalse(upgrades.dungeonConvertible("ODD"));
        assertFalse(upgrades.dungeonConvertible("STICK"));
    }

    private static UpgradeCost gems(String id, int amount) {
        return new UpgradeCost(UpgradeCost.Kind.ITEM, id, amount);
    }

    private static UpgradeCost coins(int amount) {
        return new UpgradeCost(UpgradeCost.Kind.COINS, "COINS", amount);
    }

    /** Fields as SkyHanni EliteItemResourceJson.kt reads them; costs as in NEU gemstonecosts.json. */
    @Test
    void gemSlotsAreNumberedPerTypeInListOrder() throws Exception {
        var catalog = ItemCatalog.parse("""
                {"items":[
                  {"id":"ATOMSPLIT_KATANA","material":"DIAMOND_SWORD","gemstone_slots":[
                    {"slot_type":"JASPER","costs":[{"type":"COINS","coins":50000},
                      {"type":"ITEM","item_id":"FINE_JASPER_GEM","amount":20}]},
                    {"slot_type":"SAPPHIRE","costs":[{"type":"COINS","coins":100000},
                      {"type":"ITEM","item_id":"FINE_SAPPHIRE_GEM","amount":40}]},
                    {"slot_type":"SAPPHIRE","costs":[{"type":"COINS","coins":250000},
                      {"type":"ITEM","item_id":"FLAWLESS_SAPPHIRE_GEM","amount":2}]}]},
                  {"id":"TITANIUM_DRILL_4","material":"PRISMARINE_SHARD","gemstone_slots":[
                    {"slot_type":"AMBER"},{"slot_type":"JADE","costs":[]}]},
                  {"id":"STICK","material":"STICK"}]}
                """.getBytes(StandardCharsets.UTF_8));
        assertEquals(0, catalog.skipped());
        var upgrades = new CatalogItemUpgrades(() -> catalog);
        assertEquals(Map.of("JASPER_0", List.of(coins(50_000), gems("FINE_JASPER_GEM", 20)),
                "SAPPHIRE_0", List.of(coins(100_000), gems("FINE_SAPPHIRE_GEM", 40)),
                "SAPPHIRE_1", List.of(coins(250_000), gems("FLAWLESS_SAPPHIRE_GEM", 2))),
                upgrades.gemSlotCosts("atomsplit_katana"));
        assertEquals(Map.of("AMBER_0", List.of(), "JADE_0", List.of()), upgrades.gemSlotCosts("TITANIUM_DRILL_4"));
        assertTrue(upgrades.gemSlotCosts("STICK").isEmpty());
    }

    @Test
    void unreadableGemSlotsStayUnknownInsteadOfCheap() throws Exception {
        var catalog = ItemCatalog.parse("""
                {"items":[
                  {"id":"A","material":"STONE","gemstone_slots":[
                    {"slot_type":"RUBY","costs":[{"type":"COINS","coins":5},{"type":"DUST","amount":1}]},
                    {"slot_type":"RUBY","costs":[{"type":"COINS","coins":7}]},
                    {"slot_type":"JADE","costs":{}}]},
                  {"id":"B","material":"STONE","gemstone_slots":[{"costs":[]}]},
                  {"id":"C","material":"STONE","gemstone_slots":"none"}]}
                """.getBytes(StandardCharsets.UTF_8));
        assertEquals(3, catalog.size());
        assertEquals(4, catalog.skipped());
        var upgrades = new CatalogItemUpgrades(() -> catalog);
        assertEquals(Map.of("RUBY_1", List.of(coins(7))), upgrades.gemSlotCosts("A"));
        assertTrue(upgrades.gemSlotCosts("B").isEmpty());
        assertTrue(upgrades.gemSlotCosts("C").isEmpty());
    }

    @Test
    void accessoryFacts() throws Exception {
        var catalog = ItemCatalog.parse("""
                {"items":[
                  {"id":"a","material":"STONE","category":"ACCESSORY","tier":"EPIC","origin":"RIFT",
                   "rift_transferrable":true,"can_recombobulate":true},
                  {"id":"B","material":"STONE","category":"ACCESSORY","can_recombobulate":false},
                  {"id":"C","material":"STONE","category":"HATCESSORY","tier":"SUPREME"},
                  {"id":"E","material":"STONE","category":"HATCESSORY","tier":"NOT_A_TIER"},
                  {"id":"D","material":"STONE"}]}
                """.getBytes(StandardCharsets.UTF_8));
        var service = new CatalogItemUpgrades(() -> catalog);
        var a = service.facts("a").orElseThrow();
        assertEquals("ACCESSORY", a.category());
        assertEquals("EPIC", a.tier().orElseThrow().name());
        assertEquals("RIFT", a.origin().orElseThrow());
        assertTrue(a.riftTransferable() && a.recombobulatable().orElseThrow());
        var b = service.facts("B").orElseThrow();
        assertTrue(b.tier().isEmpty());
        assertEquals(false, b.recombobulatable().orElseThrow());
        // Hypixel's list still has the old word for divine.
        assertEquals("DIVINE", service.facts("C").orElseThrow().tier().orElseThrow().name());
        assertTrue(service.facts("E").orElseThrow().tier().isEmpty());
        assertTrue(service.facts("D").isEmpty());
    }

    /** Entries of Hypixel's list on 2026-12-24, shortened to the fields read here. */
    static final String FLAGS = """
            {"success":true,"items":[
              {"material":"PRISMARINE_CRYSTALS","can_auction":false,"name":"Prismapump","id":"PRISMAPUMP"},
              {"material":"COOKIE","can_auction":false,"can_trade":false,"name":"Booster Cookie","id":"BOOSTER_COOKIE"},
              {"material":"ENCHANTED_BOOK","can_auction":false,"name":"Enchanted Book","id":"ENCHANTED_BOOK"},
              {"material":"PRISMARINE_SHARD","can_auction":false,"name":"Attribute Shard","id":"ATTRIBUTE_SHARD"},
              {"material":"NETHER_STAR","can_auction":true,"can_trade":true,"name":"Shuriken","id":"FAKE_SHURIKEN"},
              {"material":"SKULL_ITEM","soulbound":"SOLO","can_auction":false,"can_trade":false,
               "category":"ACCESSORY","name":"Cat Talisman","id":"CAT_TALISMAN"},
              {"material":"CHAINMAIL_HELMET","name":"Netherite Helmet","category":"HELMET","tier":"EPIC",
               "soulbound":"COOP","salvage":{"item_id":"FIRE_SOUL","amount":12},"id":"NETHERITE_HELMET"},
              {"material":"SKULL_ITEM","category":"HELMET","salvageable_from_recipe":true,"id":"MAGMA_LORD_HELMET"},
              {"material":"FISHING_ROD","category":"FISHING_ROD","rarity_salvageable":true,"id":"WINTER_ROD"},
              {"material":"SKULL_ITEM","category":"HELMET","rarity_salvageable":false,"id":"GOLD_THORN_HEAD"},
              {"material":"IRON_INGOT","name":"Iron Ingot","id":"IRON_INGOT"}]}
            """;

    private static CatalogItemUpgrades read(String json) throws Exception {
        var catalog = ItemCatalog.parse(json.getBytes(StandardCharsets.UTF_8));
        return new CatalogItemUpgrades(() -> catalog);
    }

    @Test
    void whatTheListAllowsAndWhatItLeavesOpen() throws Exception {
        var list = read(FLAGS);
        assertEquals(0, list.catalog().get().skipped());
        assertEquals(Optional.of(false), list.auctionable("prismapump"));
        assertEquals(Optional.empty(), list.tradeable("PRISMAPUMP"));
        assertEquals(Optional.of(false), list.tradeable("BOOSTER_COOKIE"));
        assertEquals(Optional.of(true), list.auctionable("FAKE_SHURIKEN"));
        assertEquals(Optional.of(true), list.tradeable("FAKE_SHURIKEN"));
        assertEquals(Optional.of(ItemUpgrades.Binding.SOLO), list.soulbound("CAT_TALISMAN"));
        assertEquals(Optional.of(false), list.auctionable("CAT_TALISMAN"));
        assertEquals(Optional.of(ItemUpgrades.Binding.COOP), list.soulbound("NETHERITE_HELMET"));
        assertEquals(List.of(gems("FIRE_SOUL", 12)), list.salvages("NETHERITE_HELMET"));
        for (String id : List.of("NETHERITE_HELMET", "MAGMA_LORD_HELMET", "WINTER_ROD")) {
            assertTrue(list.salvageable(id), id);
        }
        assertTrue(list.salvages("WINTER_ROD").isEmpty(), "it does not say what that gives");
        for (String id : List.of("GOLD_THORN_HEAD", "IRON_INGOT", "NOT_LISTED")) {
            assertFalse(list.salvageable(id), id);
            assertEquals(Optional.empty(), list.auctionable(id));
            assertEquals(Optional.empty(), list.tradeable(id));
            assertEquals(Optional.empty(), list.soulbound(id));
        }
    }

    @Test
    void malformedFlagsStayUnknownAndKeepTheItem() throws Exception {
        var list = read("""
                {"items":[
                  {"id":"A","material":"STONE","can_auction":"false","can_trade":0,"soulbound":"GUILD",
                   "salvageable_from_recipe":"true","rarity_salvageable":1,"salvages":[],"salvage":{}},
                  {"id":"B","material":"STONE","can_auction":null,"can_trade":[false],"soulbound":true,
                   "salvageable_from_recipe":null,"rarity_salvageable":{},"salvages":"x","salvage":"FIRE_SOUL"},
                  {"id":"C","material":"STONE","can_auction":false,"soulbound":{},
                   "salvage":{"item_id":"FIRE_SOUL","amount":1.5}},
                  {"id":"D","material":"STONE","salvages":[{"type":"SOMETHING_NEW","amount":3}]}]}
                """);
        assertEquals(4, list.catalog().get().size());
        for (String id : List.of("A", "B")) {
            assertEquals(Optional.empty(), list.auctionable(id), id);
            assertEquals(Optional.empty(), list.tradeable(id), id);
            assertEquals(Optional.empty(), list.soulbound(id), id);
            assertFalse(list.salvageable(id), id);
        }
        assertEquals(Optional.of(false), list.auctionable("C"));
        // Returns nobody can read still prove that it can be salvaged.
        for (String id : List.of("C", "D")) {
            assertTrue(list.salvageable(id), id);
            assertTrue(list.salvages(id).isEmpty(), id);
        }
    }
}
