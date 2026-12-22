package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import java.util.*;
import org.junit.jupiter.api.Test;

class DrillPartsTest {
    static SkyblockItem drill(List<String> lore, boolean module) {
        var data = new HashMap<String, Object>();
        data.put("id", "DIVAN_DRILL");
        data.put("drill_fuel", 9748);
        data.put("enchantments", Map.of("efficiency", 10));
        if (module) data.put("drill_part_upgrade_module", "blue_cheese");
        return ItemReader.read(data, "", lore, 1).orElseThrow();
    }

    static final List<String> FULL = List.of("Efficiency X", "", "Perfectly-Cut Fuel Tank",
            "100,000 Max Fuel Capacity", "-10% Pickaxe Ability Cooldown", "",
            "Amber-Polished Drill Engine", "+600\ue015 Mining Speed", "+100\ue053 Mining Fortune",
            "Requires Heart of the Mountain", "Tier 9.", "", "Blue Cheese Goblin Omelette Part",
            "Boosts unique perks.", "", "Fuel: 9,748/10k", "", "MYTHIC DRILL", "", "Seller: Example");

    private static final List<String> EMPTY = List.of("Fuel Tank: Not Installed",
            "Increases fuel capacity with part", "installed.", "", "Drill Engine: Not Installed",
            "Increases \ue015 Mining Speed with part", "installed.", "", "Upgrade Module: Not Installed",
            "Applies a passive upgrade with part", "installed.", "", "Apply Drill Parts to this Drill by",
            "talking to a Drill Mechanic!", "", "Fuel: 3,000/3k", "", "MYTHIC DRILL");

    @Test
    void recordedMithrilAndSpicyOmelette() {
        // testkit live 2026-12-14-menus
        var lore = List.of("Mithril-Infused Fuel Tank", "10,000 Max Fuel Capacity",
                "-2% Pickaxe Ability Cooldown", "", "Titanium Drill Engine", "+150\ue015 Mining Speed",
                "+15\ue053 Mining Fortune", "", "Spicy Goblin Omelette Module",
                "Earn +20% Powder from all sources.", "", "Fuel: 9,748/10k");
        var edit = DrillParts.edit(drill(lore, true), false).orElseThrow();
        assertEquals(10, edit.to());
        assertEquals("Mithril-Infused Fuel Tank · 10k · -2% cooldown", edit.lines().getFirst().plain());
        assertEquals("Titanium Drill Engine · +150\ue015 · +15\ue053", edit.lines().get(1).plain());
        assertEquals("Spicy Goblin Omelette Module", edit.lines().getLast().plain());
    }

    @Test
    void keepsNumbersRequirementFuelAndAuction() {
        var item = drill(FULL, true);
        var edit = DrillParts.edit(item, false).orElseThrow();
        assertEquals(2, edit.from());
        assertEquals(14, edit.to());
        assertEquals("Perfectly-Cut Fuel Tank · 100k · -10% cooldown", edit.lines().get(0).plain());
        assertEquals("Amber-Polished Drill Engine · +600\ue015 · +100\ue053", edit.lines().get(1).plain());
        assertEquals(LoreLine.original(9), edit.lines().get(2));
        assertEquals(LoreLine.original(10), edit.lines().get(3));
        assertEquals(FULL.get(12), edit.lines().get(4).plain());
        assertTrue(DrillParts.edit(item, true).isEmpty());
    }

    @Test
    void emptyWithHintAndModuleOnly() {
        var edit = DrillParts.edit(drill(EMPTY, false), false).orElseThrow();
        assertEquals(14, edit.to());
        assertEquals(1, edit.lines().size());
        assertEquals("No drill parts", edit.lines().getFirst().plain());
        var lore = new ArrayList<>(EMPTY);
        lore.set(8, "Sunny Side Goblin Egg Part");
        var lines = DrillParts.edit(drill(lore, true), false).orElseThrow().lines();
        assertEquals(lore.get(8), lines.getFirst().plain());
        assertEquals("Missing: fuel tank, engine", lines.getLast().plain());
    }

    @Test
    void preservesUnknownStatsAndRejectsMergedFuelParagraph() {
        var lore = new ArrayList<>(FULL);
        lore.set(3, "Other stat: 42");
        assertEquals(LoreLine.original(3), DrillParts.edit(drill(lore, true), false).orElseThrow().lines().get(1));
        lore.remove(14);
        assertTrue(DrillParts.edit(drill(lore, true), false).isEmpty());
    }

    @Test
    void unexpectedLayoutsAreUntouched() {
        assertTrue(DrillParts.edit(drill(FULL, false), false).isEmpty());
        var lore = new ArrayList<>(FULL);
        Collections.swap(lore, 2, 6);
        assertTrue(DrillParts.edit(drill(lore, true), false).isEmpty());
        assertTrue(DrillParts.edit(drill(FULL.subList(0, 12), true), false).isEmpty());
    }
}
