package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.core.item.RecipeRegistry;
import java.util.*;
import org.junit.jupiter.api.Test;

class ShoppingListCardTest {
    @Test void hiddenReadyFilteredAndCut() {
        var f = new ShoppingListPlanTest();
        assertNull(ShoppingListCard.build(f.plan(""), 1, "", ""));
        var plan = f.plan("Bale; Raw");
        assertNull(ShoppingListCard.build(plan, 1, "hub", "dynamic"));
        var card = ShoppingListCard.build(plan, 1, "private_island", "dynamic");
        String text = card.normal().toString();
        assertTrue(text.contains("+1 more"));
        assertFalse(text.contains("Total"));
        assertFalse(text.contains(" · 0"));
        f.held.put("WHEAT", 729L);
        // Three hay bales first, then the big one.
        text = ShoppingListCard.build(f.plan("Bale"), 6, "", "").normal().toString();
        assertTrue(text.contains("Craft first") && !text.contains("Total"), text);
        f.held.put("BALE", 1L);
        assertNull(ShoppingListCard.build(f.plan("Bale"), 6, "", ""));
    }

    @Test void shopCurrencies() {
        var f = new ShoppingListPlanTest();
        f.recipes = new RecipeRegistry(Runnable::run);
        f.recipes.load(() -> List.of(shop("CORE", 3000, 1, "Elizabeth (NPC)"), shop("PACK", 400, 4, "Elizabeth (NPC)")));
        var plan = f.plan("Core; Pack:5; Wheat:10");
        assertEquals(20, plan.cost(), "coins without the shop items");
        var card = ShoppingListCard.build(plan, 6, "", "", id -> OptionalLong.empty());
        String text = card.normal().toString();
        assertTrue(text.contains("×1 · 3,000 Bits"), text);
        assertTrue(text.contains("×5 · 800 Bits"), "two lots of four: " + text);
        assertTrue(text.contains("3,800"), text);
        assertFalse(text.contains("Gather"), text);
        assertTrue(card.details().toString().contains("Core: Elizabeth"), card.details().toString());
        assertFalse(card.details().toString().contains("no price: Core"));
        text = ShoppingListCard.build(plan, 6, "", "", id -> OptionalLong.of(1500)).normal().toString();
        assertTrue(text.contains("1,500/3,800"), text);
    }

    @Test void offersThatAreNoOffer() {
        var f = new ShoppingListPlanTest();
        var coins = new Recipe("coins", RecipeKind.NPC_SHOP, List.of(), List.of(new RecipeStack("COINS", 1, 0)), 50,
                Optional.empty(), Optional.empty(), Optional.empty());
        var motes = new Recipe("motes", RecipeKind.NPC_SHOP, List.of(new RecipeStack("SKYBLOCK_MOTE", 9, 0)),
                List.of(new RecipeStack("BOTH", 1, 0)), 0, Optional.empty(), Optional.empty(), Optional.empty());
        f.recipes = new RecipeRegistry(Runnable::run);
        f.recipes.load(() -> List.of(coins, motes, shop("BOTH", 5, 1, "Shop"), shop("CHEAP", 5, 1, "Dear"),
                shop("CHEAP", 6, 2, "Better (Rift NPC)"), shop("HUGE", Long.MAX_VALUE, 1, "Shop")));
        assertTrue(ShopOffer.find(f.recipes, f.prices, "COINS").isEmpty());
        assertTrue(ShopOffer.find(f.recipes, f.prices, "BOTH").isEmpty(), "two currencies: the player chooses");
        assertTrue(ShopOffer.find(f.recipes, f.prices, "WHEAT").isEmpty());
        assertEquals("Better", ShopOffer.find(f.recipes, f.prices, "CHEAP").orElseThrow().where());
        assertEquals(Long.MAX_VALUE, ShopOffer.find(f.recipes, f.prices, "HUGE").orElseThrow().cost(3));
    }

    private static Recipe shop(String output, long bits, long amount, String where) {
        return new Recipe(where + output, RecipeKind.NPC_SHOP, List.of(new RecipeStack("SKYBLOCK_BIT", bits, 0)),
                List.of(new RecipeStack(output, amount, 0)), 0, Optional.empty(), Optional.of(where), Optional.empty());
    }
}
