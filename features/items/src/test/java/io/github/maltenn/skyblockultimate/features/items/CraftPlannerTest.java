package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import static io.github.maltenn.skyblockultimate.features.items.CraftPlanBook.*;
import static io.github.maltenn.skyblockultimate.features.items.CraftPlanner.*;

import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;

class CraftPlannerTest {
    private final CraftPlanBook book = new CraftPlanBook();
    private final Map<String, Stock> held = new HashMap<>();
    private final Map<String, Double> prices = new HashMap<>();

    private Item item(String name) {
        return new Item(name, Optional.of(name + "_ID"));
    }

    private Material input(String name, long amount) {
        return new Material(item(name), amount, false);
    }

    private Recipe save(String name, int output, boolean locked, Material... inputs) {
        var recipe = new Recipe(item(name), output, List.of(inputs), locked);
        book.save(new Saved(recipe, 1, Map.of()));
        return recipe;
    }

    private CraftPlanner planner(Valuation mode) {
        return new CraftPlanner(book, i -> held.getOrDefault(i.name(), new Stock(0, "", "")),
                name -> name.equals("Alias") ? Optional.of("A_ID") : Optional.empty(),
                id -> prices.containsKey(id) ? OptionalDouble.of(prices.get(id)) : OptionalDouble.empty(), mode, true);
    }

    private Plan plan(String targets, int depth) {
        return planner(Valuation.MARKET).plan(PinList.parse(targets), depth);
    }

    @Test
    void reserveOutputAndShareMaterialsInPinOrder() {
        save("A", 3, false, input("Ice", 4));
        save("B", 1, false, input("Ice", 5));
        held.put("A", new Stock(2, "", ""));
        held.put("Ice", new Stock(9, "", ""));
        var plan = plan("a_id:7; b", 0);
        assertEquals(2, plan.targets().getFirst().crafts());
        assertTrue(plan.targets().getFirst().ready());
        assertEquals(4, plan.targets().getLast().missing().getFirst().units());
        assertTrue(plan("Alias:2", 0).targets().getFirst().done());
        assertEquals(3, plan("A", 0).targets().getFirst().goal());
        assertFalse(plan("Unknown", 0).targets().getFirst().resolved());
    }

    @Test
    void leftoversOfALargerCraftAreUsed() {
        save("Plank", 4, false, input("Log", 1));
        save("Stick", 1, false, input("Plank", 1));
        save("Bowl", 1, false, input("Plank", 3));
        // One log makes the plank of the stick and the three planks of the bowl.
        assertEquals(1, plan("Stick; Bowl", 1).missing().stream().mapToLong(Missing::units).sum());
        // The planks made beyond the goal are free, the goal itself is not.
        assertEquals(1, plan("Plank:1; Bowl", 1).missing().stream().mapToLong(Missing::units).sum());
        assertEquals(2, plan("Plank:2; Bowl", 1).missing().stream().mapToLong(Missing::units).sum());
    }

    @Test
    void expandOnlyTheShortfallAndStopAtCycle() {
        save("A", 1, false, input("B", 7));
        save("B", 2, false, input("C", 3));
        save("C", 1, false, input("A", 1));
        held.put("B", new Stock(2, "", ""));
        assertEquals(5, plan("A", 0).missing().getFirst().units());
        assertEquals(9, plan("A", 1).missing().getFirst().units());
        assertEquals("A", plan("A", 3).missing().getFirst().item().name());
        held.put("A", new Stock(1, "", ""));
        var ready = plan("A:2", 2);
        assertFalse(ready.targets().getFirst().ready()); // A was already reserved by the goal.
        held.put("C", new Stock(9, "~", ""));
        var target = plan("A:2", 2).targets().getFirst();
        assertTrue(target.ready());
        assertEquals(Map.of("B", 3L), target.first());
    }

    @Test
    void lockedChildAndUnopenedTarget() {
        save("A", 1, false, input("B", 1));
        save("B", 1, true, input("C", 1));
        held.put("C", new Stock(1, "", ""));
        assertEquals(List.of("B"), plan("A", 1).targets().getFirst().locks());
        book.replace("Ice", List.of(new CraftPlanUnlocks.Unlock("B", "Ice", "X", OptionalDouble.of(70.8), false, "", false),
                new CraftPlanUnlocks.Unlock("Z", "Ice", "X", OptionalDouble.of(70.8), false, "", false)));
        var plan = plan("A; Z", 1);
        assertEquals(List.of("Ice X · 70.8%"), plan.targets().getFirst().locks());
        assertFalse(plan.targets().getFirst().ready());
        assertEquals("unlocks at Ice X · 70.8%", plan.targets().getLast().hint());
        save("B", 1, false, input("C", 1));
        assertTrue(plan("A", 1).targets().getFirst().ready());
    }

    @Test
    void priorityAgeAndCertainty() {
        var recipe = save("A", 1, false, input("Ice", 1));
        var ice = item("Ice");
        var saved = new Saved(recipe, 100, Map.of(ice, 50L));
        book.save(saved);
        var inventory = Map.of(0, ItemReader.read(Map.of("id", "Ice_ID"), "Ice", List.of(), 3).orElseThrow());
        for (boolean exact : List.of(true, false)) {
            var sacks = new SackStock(List.of(new SackStock.Entry("Ice", ice.id(), 8, exact, 1)));
            assertEquals(new Stock(50, "", ""), stock(book, saved, inventory, sacks, 60100, 2).apply(ice));
            assertEquals(new Stock(11, exact ? "" : "~", ""), stock(book, null, inventory, sacks, 60100, 2).apply(ice));
        }
        assertEquals(new Stock(50, "~", "1m"), stock(book, null, inventory, null, 60100, 2).apply(ice));
        assertEquals(new Stock(3, "?", ""), stock(book, null, inventory, null, 60101, 1).apply(ice));
        assertEquals(new Stock(0, "?", ""), stock(book, null, null, null, 60100, 0).apply(ice));
        for (String mark : List.of("?")) {
            held.put("Ice", new Stock(4, mark, ""));
            assertFalse(plan("A", 1).targets().getFirst().ready());
        }
    }

    @Test
    void priceAllLeavesOrNoneAndGuardOverflow() {
        save("A", 1, false, input("B", 3), input("C", 4));
        prices.put("B_ID", 2.0);
        assertEquals("no price: C", plan("A", 1).cost().hint());
        prices.put("C_ID", 3.0);
        assertEquals(18, plan("A", 1).cost().coins().orElseThrow());
        var npc = planner(Valuation.NPC).plan(PinList.parse("A"), 1);
        assertTrue(npc.cost().coins().isEmpty());
        assertEquals("no Bazaar on this profile", npc.cost().hint());
        var huge = plan("A:" + Long.MAX_VALUE, 1);
        assertEquals(Long.MAX_VALUE, huge.missing().stream().map(Missing::units).reduce(0L, CraftPlanner::add));
    }

    @Test
    void presetsUseOriginalStockAndCapAtFour() {
        var recipe = save("A", 1, false, input("B", 2), input("C", 1));
        held.put("B", new Stock(128, "", ""));
        held.put("C", new Stock(64, "", ""));
        var presets = planner(Valuation.MARKET).presets(recipe, PinList.parse("64, 1k, bad, 3, 4, 5"));
        assertEquals(1, presets.errors());
        assertEquals(4, presets.rows().size());
        assertTrue(presets.rows().getFirst().ready());
        assertEquals("Short 1.9k B +1 more", presets.rows().get(1).status());
        held.put("C", new Stock(64, "?", ""));
        assertEquals("open your sacks once", planner(Valuation.MARKET).presets(recipe, PinList.parse("64")).rows().getFirst().status());
    }

    @Test
    void theForgeAsksForCoinsToo() {
        // Divan's Drill costs 50M at the Forge besides its materials.
        var drill = new Recipe(item("Drill"), 1, List.of(input("Alloy", 1)), false, true, 50_000_000);
        book.save(new Saved(drill, 1, Map.of()));
        prices.put("Alloy_ID", 300_000_000d);
        assertEquals(350_000_000, plan("Drill", 0).cost().coins().orElse(0));
        held.put("Alloy", new Stock(1, "", ""));
        assertEquals(50_000_000, plan("Drill", 0).cost().coins().orElse(0));
    }
}
