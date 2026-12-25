package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.item.ItemKeyPressed;
import io.github.maltenn.skyblockultimate.core.item.RecipeRegistry;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Over the recipes the mod ships. */
class CompactRecipeTest {
    private final RecipeRegistry recipes = new RecipeRegistry(Runnable::run);
    private final FixedPrices prices = new FixedPrices().name("COBBLESTONE", "Cobblestone");

    CompactRecipeTest() {
        recipes.loadBundled();
        for (String product : List.of("ENCHANTED_COBBLESTONE", "ENCHANTED_CARROT", "SIMPLE_CARROT_CANDY", "ENCHANTED_SUGAR",
                "ENCHANTED_PAPER", "FINE_RUBY_GEM", "ENCHANTED_LEATHER", "ENCHANTED_DIAMOND", "ENCHANTED_DIAMOND_BLOCK",
                "ENCHANTED_ENDER_PEARL", "ENCHANTED_BIRCH_LOG", "MOIL_LOG", "DIAMOND")) prices.bazaar(product, 2, 1);
    }

    private Optional<String> press(String id) {
        var item = ItemReader.read(Map.of("id", id), "Any name", List.of(), 1).orElseThrow();
        return CompactRecipe.resolve(new ItemKeyPressed("compact", Optional.of(item), item.name(), List.of(),
                Optional.of("Mining Sack")), prices, recipes);
    }

    private Optional<String> icon(String name) {
        return CompactRecipe.resolve(new ItemKeyPressed("compact", Optional.empty(), name, List.of(),
                Optional.of("Mining Sack")), prices, recipes);
    }

    @Test
    void aMaterialLeadsToItsCompactForm() {
        assertEquals(Optional.of("viewrecipe ENCHANTED_COBBLESTONE"), press("COBBLESTONE"));
        assertEquals(Optional.of("viewrecipe ENCHANTED_COBBLESTONE"), icon("Cobblestone"), "a sack row has no id");
        assertEquals(Optional.of("viewrecipe ENCHANTED_DIAMOND_BLOCK"), press("ENCHANTED_DIAMOND"));
        assertEquals(Optional.of("viewrecipe ENCHANTED_DIAMOND"), press("DIAMOND_BLOCK"), "nine from 160");
        assertEquals(Optional.of("viewrecipe FINE_RUBY_GEM"), press("FLAWED_RUBY_GEM"), "not Enchanted by name");
        assertEquals(Optional.of("viewrecipe ENCHANTED_ENDER_PEARL"), press("ENDER_PEARL"), "only 20");
    }

    @Test
    void otherThingsMadeOfItAreNotMeant() {
        assertEquals(Optional.of("viewrecipe ENCHANTED_CARROT"), press("CARROT_ITEM"), "candy takes more carrots");
        assertEquals(Optional.of("viewrecipe ENCHANTED_SUGAR"), press("SUGAR_CANE"), "paper too");
        assertEquals(Optional.of("viewrecipe ENCHANTED_LEATHER"), press("LEATHER"), "nor a backpack");
        assertEquals(Optional.of("viewrecipe ENCHANTED_BIRCH_LOG"), press("LOG:2"));
    }

    @Test
    void whatHasNoneSendsNothing() {
        assertEquals(Optional.of(""), press("HYPERION"));
        assertEquals(Optional.of(""), press("ENCHANTED_DIAMOND_BLOCK"), "a sword and armor are no compact form");
        assertEquals(Optional.of(""), press("CACTUS"), "not on this Bazaar");
        assertEquals(Optional.empty(), press("SKYBLOCK_MENU"));
        assertEquals(Optional.empty(), icon("Close"));
    }
}
