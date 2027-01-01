package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.core.item.RecipeRegistry;
import java.util.*;
import org.junit.jupiter.api.Test;

class RecipeStepsTest {
    private static Recipe craft(String key, int made, Object... parts) {
        var inputs = new ArrayList<RecipeStack>();
        for (int i = 0; i < parts.length; i += 2) inputs.add(new RecipeStack((String) parts[i], (Integer) parts[i + 1], i / 2));
        return new Recipe(key + "/" + inputs, RecipeKind.CRAFTING, inputs, List.of(new RecipeStack(key, made, 0)), 0,
                Optional.empty(), Optional.empty(), Optional.empty());
    }

    private static RecipeSteps.Plan plan(Map<String, Long> held, Recipe wanted, Recipe... others) {
        var recipes = new RecipeRegistry(Runnable::run);
        var all = new ArrayList<>(List.of(others));
        all.add(wanted);
        recipes.load(() -> all);
        return new RecipeSteps(recipes, key -> held.getOrDefault(key, 0L), Set.of(), false).most(wanted, Long.MAX_VALUE);
    }

    @Test void whatIsHeldIsNotTakenApartToMakeItself() {
        var gem = craft("GEM", 9, "BLOCK", 1);
        var block = craft("BLOCK", 1, "GEM", 9);
        assertNull(plan(Map.of("BLOCK", 1L), craft("BLADE", 1, "BLOCK", 2), gem, block), "one block is not two");
        assertNull(plan(Map.of("BLOCK", 5L), block, gem), "a block from itself");
        assertEquals(1, plan(Map.of("BLOCK", 1L, "GEM", 9L), craft("BLADE", 1, "BLOCK", 2), gem, block).times());
    }

    @Test void aLineSaysHowManyItemsComeOut() {
        var plan = plan(Map.of("LOG", 3L), craft("TABLE", 1, "PLANK", 6), craft("PLANK", 4, "LOG", 1));
        assertEquals(2, plan.times());
        assertEquals(Map.of("LOG", 3L), plan.used());
        assertEquals(List.of("First 12\u00D7 PLANK"), RecipeSteps.lines(plan, ForgeTime.NORMAL, name -> name));
    }

    @Test void aSharedPartComesAfterWhatItNeeds() {
        // The first ROD is made from the BAR that is held, the second one needs a BAR to be crafted.
        var wanted = craft("SWORD", 1, "ROD", 1, "HILT", 1);
        var plan = plan(Map.of("BAR", 1L, "ORE", 1L), wanted, craft("ROD", 1, "BAR", 1), craft("HILT", 1, "ROD", 1),
                craft("BAR", 1, "ORE", 1));
        assertEquals(List.of("First 1\u00D7 BAR", "Then 2\u00D7 ROD", "Then 1\u00D7 HILT"), RecipeSteps.lines(plan, ForgeTime.NORMAL, name -> name));
    }
}
