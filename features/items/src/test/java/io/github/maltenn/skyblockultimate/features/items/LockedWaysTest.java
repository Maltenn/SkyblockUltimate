package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress;
import io.github.maltenn.skyblockultimate.core.item.RecipeRegistry;
import io.github.maltenn.skyblockultimate.core.price.CraftGraph;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.time.Duration;
import java.util.*;
import org.junit.jupiter.api.Test;

class LockedWaysTest {
    private final FixedPrices prices = new FixedPrices().bazaar("RAW", 2, 1).npc("RAW", 1);
    private final RecipeRegistry recipes = new RecipeRegistry(Runnable::run);
    private final CraftPlanBook book = new CraftPlanBook();
    private static final PlayerProgress EMPTY = new PlayerProgress(Map.of(), Set.of("Farming"), Map.of());

    private static Recipe make(String key, String input) {
        return new Recipe("make_" + key, RecipeKind.CRAFTING, List.of(new RecipeStack(input, 2, 0)),
                List.of(new RecipeStack(key, 1, 0)), 1, Optional.empty(), Optional.empty(), Optional.empty());
    }

    private static Recipe shop(String key) {
        return new Recipe("buy_" + key, RecipeKind.NPC_SHOP, List.of(), List.of(new RecipeStack(key, 1, 0)),
                40, Optional.empty(), Optional.of("Weaponsmith (NPC)"), Optional.empty());
    }

    private static PlayerProgress progress(int tier, int spider) {
        return new PlayerProgress(Map.of("Mushroom", new PlayerProgress.Collection(tier, 0)), Set.of(),
                Map.of("Spider", spider));
    }

    private void page(String key, boolean locked) {
        var item = new CraftPlanBook.Item(key, Optional.of(key));
        book.save(new CraftPlanBook.Saved(new CraftPlanBook.Recipe(item, 1, List.of(), locked), 1, Map.of()));
    }

    private MuseumRanking.Row donation(PlayerProgress progress, String... keys) {
        var ranking = new MuseumRanking(prices, new CraftGraph(recipes, prices), recipes, new CraftAccess(progress, book));
        return ranking.row(new MuseumChains.Entry(keys[0], 5, "", false, false, List.of(keys)), Set.of(), Set.of());
    }

    private PetRoute.Search search(PlayerProgress progress) {
        var step = new KatTable.Step("BAT;1", Rarity.UNCOMMON, 1000, Duration.ofMinutes(1), List.of());
        return new PetRoute.Search(prices, recipes, new KatTable(Map.of("BAT;0", step)),
                new CraftAccess(progress, book), 50, 3600);
    }

    private void compare(String type, PlayerProgress progress, double expected) {
        String key = type + ";0";
        var search = search(progress);
        assertEquals(expected, search.forGeorge(type, Rarity.COMMON, Set.of(), "").coins().orElse(-1));
        assertEquals(expected, search.routes(type, Rarity.COMMON, Set.of(), null).getFirst().coins().orElse(-1));
        assertEquals(expected < 0 ? Double.POSITIVE_INFINITY : expected, donation(progress, key).price());
    }

    @Test void pagesOverrideTheTableInBothDirections() {
        recipes.load(() -> List.of(make("BAT;0", "RAW"), make("MOSQUITO;0", "RAW")));
        for (String type : List.of("BAT", "MOSQUITO")) {
            String key = type + ";0";
            prices.lowestBin(key, 60);
            compare(type, PlayerProgress.NONE, 5);
            assertEquals(type.equals("BAT") ? "Mushroom III" : "Spider Slayer 7",
                    donation(PlayerProgress.NONE, key).lacking().get(key).check());
            compare(type, progress(2, 6), 60);
            compare(type, progress(3, 7), 5);
            compare(type, progress(4, 8), 5);
            assertEquals("", donation(progress(3, 7), key).lacking().get(key).check());
            page(key, false);
            compare(type, progress(2, 6), 5);
            page(key, true);
            compare(type, progress(3, 7), 60);
        }
    }

    @Test void aMissingCollectionAllowsOnlyRealAlternatives() {
        recipes.load(() -> List.of(make("BAT;0", "RAW")));
        compare("BAT", EMPTY, -1);
        prices.lowestBin("BAT;0", 60);
        compare("BAT", EMPTY, 60);
        var plan = PetScorePlan.find(new PetScore(), 2, search(EMPTY));
        assertTrue(plan.complete());
        assertEquals(1057, plan.coins());
        assertEquals(PetRoute.Source.BUY, plan.actions().getFirst().route().source());
        assertEquals(1, plan.actions().getFirst().route().kat());
        prices.valuation(Valuation.NPC);
        compare("BAT", EMPTY, -1);
        assertEquals("Mushroom III", search(EMPTY).missing("BAT", Rarity.COMMON));
        assertEquals("Mushroom III", search(EMPTY).missing("BAT", Rarity.UNCOMMON));
        assertEquals("", search(EMPTY).missing("BAT", Rarity.RARE));
        assertTrue(donation(EMPTY, "BAT;0").lacking().get("BAT;0").needsRecipe());
    }

    @Test void shopBeatsTheMarketWhenTheCraftIsLocked() {
        recipes.load(() -> List.of(make("BAT;0", "RAW"), shop("BAT;0")));
        prices.lowestBin("BAT;0", 60);
        compare("BAT", EMPTY, 40);
        assertEquals("Weaponsmith", donation(EMPTY, "BAT;0").lacking().get("BAT;0").seller());
    }

    @Test void buyALockedPartOrTheWholePieceAndRankTheSetAgain() {
        recipes.load(() -> List.of(make("BAT;0", "RAW"), make("MIDDLE", "BAT;0"), make("TOP", "MIDDLE")));
        page("TOP", false);
        prices.lowestBin("OTHER", 30);
        assertEquals(23, donation(PlayerProgress.NONE, "TOP").price());
        assertEquals(Double.POSITIVE_INFINITY, donation(EMPTY, "TOP", "OTHER").price());
        prices.lowestBin("BAT;0", 10);
        var row = donation(EMPTY, "TOP");
        assertEquals(43, row.price());
        assertEquals(8.6, row.rate());
        assertTrue(new MuseumGoal("The Hex", 5).line(List.of(row)).endsWith("1 donation, 43"));
        assertTrue(row.lacking().get("TOP").craft());
        assertEquals("Mushroom III", row.lacking().get("TOP").blocked());
        assertEquals(73, donation(EMPTY, "TOP", "OTHER").price());
        assertTrue(MuseumRanking.order("cheapest", false, 0).compare(row, donation(EMPTY, "OTHER")) > 0);
        prices.lowestBin("TOP", 35);
        assertEquals(35, donation(EMPTY, "TOP").price());
        assertFalse(donation(EMPTY, "TOP").lacking().get("TOP").craft());
    }
}
