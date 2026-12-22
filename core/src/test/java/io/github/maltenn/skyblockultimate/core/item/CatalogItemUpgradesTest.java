package io.github.maltenn.skyblockultimate.core.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.UpgradeCost;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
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
        assertTrue(service.facts("C").orElseThrow().tier().isEmpty());
        assertTrue(service.facts("D").isEmpty());
    }
}
