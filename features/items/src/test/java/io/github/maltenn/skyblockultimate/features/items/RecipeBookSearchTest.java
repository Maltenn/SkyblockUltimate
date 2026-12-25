package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.core.item.RecipeRegistry;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.*;
import org.junit.jupiter.api.Test;

class RecipeBookSearchTest {
    private final RecipeRegistry recipes = new RecipeRegistry(Runnable::run);
    private final FixedPrices prices = new FixedPrices().name("NECRON_BLADE", "Unrefined Blade");
    private final RecipeBookSearch index;

    RecipeBookSearchTest() {
        recipes.loadBundled();
        index = RecipeBookSearch.index(recipes, prices);
    }

    private List<String> find(String text) {
        return index.find(RecipeBookCommand.run(text)).keys();
    }

    @Test void namesIdsAndRanks() {
        assertEquals("NECRON_BLADE", index.find(RecipeBookCommand.run("unrefined blade")).exact());
        assertTrue(find("blade necron").contains("NECRON_BLADE"));
        assertTrue(find("hyper").indexOf("HYPERION") < find("hyper").indexOf("INFERNO_HYPERGOLIC_BLAZE_ROD"));
        assertTrue(find("no such thing here").isEmpty());
        assertTrue(find("").size() > 2000);
        assertSame(index, RecipeBookSearch.index(recipes, prices));
        prices.name("NECRON_BLADE", "New Blade");
        assertEquals("New Blade", RecipeBookSearch.index(recipes, prices).name("NECRON_BLADE"));
    }

    @Test void kindsUsesAndSpecialNames() {
        assertEquals("Frog (Common)", index.name("FROG;0"));
        assertEquals("Phoenix (Very Special)", index.name("PHOENIX;8"));
        assertEquals("Bogged Shard", index.name("SHARD_SEA_ARCHER"));
        assertEquals("Looting VII Book", index.name("ENCHANTMENT_LOOTING_NEW_7"));
        assertEquals("Growth VII Book", index.name("ENCHANTMENT_GROWTH_7"));
        assertEquals("Speed V Potion", index.name("POTION_SPEED;5"));
        for (String key : find("")) assertFalse(RecipeBook.name(prices, key).matches(".*[_;].*"), key);
        assertTrue(find("@npc frog common").contains("FROG;0"));
        assertTrue(find("@kat uses:FROG;0").contains("FROG;0"));
        assertTrue(find("@forge amber material").contains("AMBER_MATERIAL"));
        assertFalse(find("@kat hyperion").contains("HYPERION"));
        assertTrue(find("@craft uses:necron_blade").contains("NECRON_BLADE"));
    }

    @Test void boundedSuggestionsRetainFilters() {
        assertEquals(20, index.suggest("").size());
        assertTrue(index.suggest("@craft uses:unrefined").contains("@craft uses:Unrefined Blade"));
        assertTrue(index.suggest("@forge amber").stream().allMatch(s -> s.startsWith("@forge ")));
    }
}
