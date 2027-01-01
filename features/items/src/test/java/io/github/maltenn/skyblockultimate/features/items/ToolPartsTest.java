package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.features.items.MissingUpgrades.Missing;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ToolPartsTest {
    private static final String MITHRIL = "MITHRIL_DRILL_ENGINE";
    private static final String TITANIUM = "TITANIUM_DRILL_ENGINE";
    private static final String RUBY = "RUBY_POLISHED_DRILL_ENGINE";
    private static final String SAPPHIRE = "SAPPHIRE_POLISHED_DRILL_ENGINE";
    private static final String AMBER = "AMBER_POLISHED_DRILL_ENGINE";
    private static final String SUNNY = "GOBLIN_OMELETTE_SUNNY_SIDE";
    private static final String STAR = "STARFALL_SEASONING";
    private final FixedPrices prices = new FixedPrices();

    private static SkyblockItem item(String type, String fields) {
        return ItemReader.read(ItemReader.parseJson("{\"id\":\"TEST\"" + fields + "}"), "Test",
                List.of("EPIC " + type), 1).orElseThrow();
    }

    private static SkyblockItem drill(String engine) {
        return item("DRILL", engine.isEmpty() ? "" : ",\"drill_part_engine\":\"" + engine + "\"");
    }

    private List<Missing> steps(SkyblockItem item, String name) {
        return MissingUpgrades.of(item, item.type(), prices, null).stream()
                .filter(s -> s.label().contains(name)).toList();
    }

    @Test
    void dataOnlyContainsKnownPartsOnce() {
        var ids = new HashSet<String>();
        for (var part : ToolParts.ALL) {
            assertTrue(ids.add(part.id()));
            assertTrue(part.stats().keySet().stream().allMatch(UpgradeWorth::anyJobUses));
        }
        assertEquals(Set.of(MITHRIL, TITANIUM, RUBY, SAPPHIRE, AMBER, SUNNY, STAR, "GOBLIN_OMELETTE",
                "GOBLIN_OMELETTE_BLUE_CHEESE", "GOBLIN_OMELETTE_SPICY", "GOBLIN_OMELETTE_PESTO", "TUNGSTEN_KEYCHAIN",
                "MITHRIL_FUEL_TANK", "TITANIUM_FUEL_TANK", "GEMSTONE_FUEL_TANK", "PERFECTLY_CUT_FUEL_TANK",
                "SPEEDY_LINE", "TITAN_LINE", "TROPHY_LINE"), ids);
    }

    @Test
    void engineOnlyGainsTheDifference() {
        prices.lowestBin(AMBER, 100e6);
        int[] speed = {0, 75, 150, 250, 400};
        int[] fortune = {0, 5, 15, 30, 50};
        int i = 0;
        for (String engine : List.of("", "mithril_drill_engine", TITANIUM, RUBY, SAPPHIRE)) {
            var engines = steps(drill(engine), "Engine");
            assertEquals(1, engines.size());
            assertEquals((600 - speed[i]) * .01 + (100 - fortune[i]) / 21.0,
                    engines.getFirst().gain().orElseThrow().percent(), 1e-8);
            i++;
        }
        for (String id : List.of(AMBER, "FUTURE_ENGINE", "DRILL_ENGINE")) assertTrue(steps(drill(id), "Engine").isEmpty());
        for (String type : List.of("PICKAXE", "GAUNTLET")) {
            var tool = item(type, "");
            for (String name : List.of("Engine", "Fuel tank", "Omelette")) assertTrue(steps(tool, name).isEmpty());
        }
    }

    @Test
    void completeForgeOrTypicalMarketNeverFreeRemoval() {
        var bare = drill("");
        assertEquals("no price", steps(bare, "Engine").getFirst().price(true));
        prices.lowestBin(MITHRIL, 1).averageBin(MITHRIL, 10e6, 9e6).bazaar("DRILL_ENGINE", 2e6, 1);
        assertEquals(9e6, steps(bare, "Engine").getFirst().coins().orElseThrow());
        prices.bazaar("MITHRIL_PLATE", 3e6, 1);
        var forge = steps(bare, "Engine").getFirst();
        assertEquals(7e6, forge.coins().orElseThrow());
        assertEquals(Map.of("DRILL_ENGINE", 2L, "MITHRIL_PLATE", 1L), forge.parts());
        assertTrue(forge.how().contains("Forge, HotM 3"));
        prices.bazaar("MITHRIL_PLATE", 10e6, 1);
        assertEquals(Map.of(MITHRIL, 1L), steps(bare, "Engine").getFirst().parts());
        prices.lowestBin(TITANIUM, 40e6).bazaar("REFINED_TITANIUM", 100, 80);
        assertEquals(40e6, steps(drill(MITHRIL), "Engine").getFirst().coins().orElseThrow());
        var spare = ItemReader.read(ItemReader.parseJson("{\"id\":\"MITHRIL_DRILL_ENGINE\"}"),
                "Mithril-Plated Drill Engine", List.of("RARE"), 1).orElseThrow();
        var plan = GearUpgrades.plan(List.of(drill(MITHRIL)), prices, null, false, OptionalLong.empty(),
                ignored -> StatCaps.NONE, List.of(spare));
        var titanium = plan.rows().getFirst().step();
        assertEquals(4_000_800, titanium.coins().orElseThrow());
        assertEquals(Map.of("DRILL_ENGINE", 2L, "REFINED_TITANIUM", 8L), titanium.parts());
    }

    @Test
    void moduleAndTank() {
        prices.lowestBin(SUNNY, 4e6).lowestBin(STAR, 1e6);
        var bare = drill("");
        assertEquals("your choice", steps(bare, "Fuel tank").getFirst().price(true));
        assertEquals(1, steps(bare, "Seasoning").size());
        assertTrue(steps(bare, "Omelette").isEmpty());
        var equipped = item("DRILL", ",\"drill_part_upgrade_module\":\"goblin_omelette_spicy\","
                + "\"drill_part_fuel_tank\":\"mithril_fuel_tank\"");
        assertTrue(steps(equipped, "Fuel tank").isEmpty());
        // What these do has no score, so stats are not called an upgrade for them.
        for (String module : List.of("GOBLIN_OMELETTE", "GOBLIN_OMELETTE_SPICY", "GOBLIN_OMELETTE_BLUE_CHEESE", "TUNGSTEN_KEYCHAIN")) {
            var worn = item("DRILL", ",\"drill_part_upgrade_module\":\"" + module.toLowerCase(Locale.ROOT) + "\"");
            for (String name : List.of("Seasoning", "Omelette", "module")) assertTrue(steps(worn, name).isEmpty(), module);
        }
        var seasoned = item("DRILL", ",\"drill_module\":\"STARFALL_SEASONING\"");
        assertEquals(40 / 21.0 - .25, steps(seasoned, "Sunny").getFirst().gain().orElseThrow().percent(), 1e-8);
        assertTrue(steps(item("DRILL", ",\"drill_module\":\"unknown\""), "Sunny").isEmpty());
    }

    @Test
    void cappedAndSelfFound() {
        var drill = drill("");
        var caps = new StatCaps(Map.of("mining_speed", new StatCaps.Room(6000, 0),
                "mining_fortune", new StatCaps.Room(2100, 0)), false);
        var plan = GearUpgrades.plan(List.of(drill), prices, null, false, OptionalLong.empty(), ignored -> caps);
        assertTrue(plan.rows().stream().noneMatch(row -> row.label().contains("Engine")));
        prices.lowestBin(MITHRIL, 10).valuation(Valuation.NPC);
        var engine = steps(drill, "Engine").getFirst();
        assertTrue(engine.label().contains("HotM 9"));
        assertTrue(engine.coins().isEmpty());
        assertEquals("", engine.price(false));
    }

    @Test
    void rankAndTotalOnBothSurfaces() {
        prices.lowestBin(MITHRIL, 5e6).lowestBin(AMBER, 200e6).lowestBin(STAR, 1e6)
                .name("POLARVOID_BOOK", "Polarvoid Book").bazaar("POLARVOID_BOOK", 2e6, 1)
                .bazaar("DIVAN_POWDER_COATING", 40e6, 1);
        var drill = drill("");
        var rows = GearUpgrades.plan(List.of(drill), prices, null, false).rows().stream()
                .map(GearUpgrades.Row::step).filter(step -> step.coins().isPresent()).toList();
        assertEquals(List.of("Starfall Seasoning", "Mithril-Plated Drill Engine", "Divan's Powder Coating",
                "5 Polarvoid Books"), rows.stream().map(Missing::label).toList());
        assertEquals(56e6, rows.stream().mapToDouble(s -> s.coins().orElseThrow()).sum());
        assertEquals("first 2 of 4", UpgradeAudit.purse(rows, 6_000_000).orElseThrow());
        assertTrue(UpgradeAudit.lines(drill, prices, null, false, 6_000_000).getFirst().text().contains("56M"));
    }

    @Test
    void emptyLineOnlyAndSpeedPlanner() {
        prices.lowestBin("SPEEDY_LINE", 100).lowestBin("TITAN_LINE", 200).lowestBin("TROPHY_LINE", 300);
        var rod = item("FISHING ROD", "");
        var filled = item("FISHING ROD", ",\"line\":{\"part\":\"SHREDDED_LINE\"}");
        assertEquals(1, steps(rod, "Speedy Line").size());
        var capped = StatCaps.of(Map.of("fishing_speed", 200.0), 200);
        var plan = GearUpgrades.plan(List.of(rod), prices, null, false, OptionalLong.empty(), ignored -> capped);
        assertTrue(plan.rows().stream().anyMatch(row -> row.label().contains("Titan Line")));
        assertFalse(plan.rows().stream().anyMatch(row -> row.label().contains("Speedy Line")));
        assertTrue(steps(filled, "Line").isEmpty());
        var planner = new FishingSteps(prices, null, OptionalLong.empty());
        assertTrue(planner.choices(List.of(rod)).stream().flatMap(List::stream)
                .anyMatch(s -> s.name().equals("Speedy Line") && s.speed() == FishingPlan.units(10)));
        assertFalse(planner.choices(List.of(filled)).stream().flatMap(List::stream)
                .anyMatch(s -> s.name().equals("Speedy Line")));
    }
}
