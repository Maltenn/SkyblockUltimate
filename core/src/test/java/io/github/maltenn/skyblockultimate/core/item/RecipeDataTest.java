package io.github.maltenn.skyblockultimate.core.item;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import io.github.maltenn.skyblockultimate.api.item.RecipeStack;
import java.io.StringReader;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class RecipeDataTest {
    static final int SIZE = 4229;

    @Test
    void readsEachKindAndSkipsBadRows() {
        var data = RecipeData.parse(new StringReader("""
                {"notice":"MIT","recipes":[
                  ["crafting",["SWORD",1],[["ENCHANTMENT_SHARPNESS_5",1,7]],0],
                  null, ["wrong"], ["forge",["X",-1],[],0],
                  ["forge",["PLATE",2],[["IRON",16,0]],0,7200],
                  ["npc_shop",["STONE",1],[],40,null,"Merchant"],
                  ["katgrade",["FROG;1",1],[["FROG;0",1,0]],200,3600]
                ]}
                """));
        assertEquals("MIT", data.notice());
        assertEquals(3, data.skipped());
        var rows = data.recipes();
        assertEquals(4, rows.size());
        assertEquals(new RecipeStack("ENCHANTMENT_SHARPNESS_5", 1, 7), rows.getFirst().inputs().getFirst());
        assertEquals(Duration.ofHours(2), rows.get(1).time().orElseThrow());
        assertEquals("Merchant", rows.get(2).where().orElseThrow());
        assertEquals(RecipeKind.KAT_UPGRADE, rows.getLast().kind());
        assertEquals("FROG;1", rows.getLast().outputs().getFirst().key());
        assertEquals(200, rows.getLast().coins());
        assertEquals(Duration.ofHours(1), rows.getLast().time().orElseThrow());
        assertEquals(1, RecipeData.parse(new StringReader("{")).skipped());
    }

    @Test
    void bundledCatalogue() {
        var data = RecipeData.bundled();
        assertTrue(data.notice().contains("Copyright (c) 2020 Moulberry"));
        assertEquals(0, data.skipped());
        assertEquals(SIZE, data.recipes().size());
        assertEquals(java.util.Map.of(RecipeKind.CRAFTING, 2750L, RecipeKind.NPC_SHOP, 1112L,
                RecipeKind.KAT_UPGRADE, 244L, RecipeKind.FORGE, 123L),
                data.recipes().stream().collect(java.util.stream.Collectors.groupingBy(
                        recipe -> recipe.kind(), java.util.stream.Collectors.counting())));
        assertEquals(SIZE, data.recipes().stream().map(r -> r.id()).distinct().count());
        // The cheapest group of pets costs the same at Kat, whatever NEU has for two of them.
        for (String pet : java.util.List.of("CHICKEN", "HORSE", "SILVERFISH", "ZOMBIE"))
            assertEquals(java.util.List.of(500.0, 2500.0, 5000.0, 10000.0), java.util.stream.IntStream.rangeClosed(1, 4)
                    .mapToObj(tier -> data.recipes().stream().filter(r -> r.kind() == RecipeKind.KAT_UPGRADE
                            && r.outputs().getFirst().key().equals(pet + ";" + tier)).findFirst().orElseThrow())
                    .map(r -> (double) r.coins()).toList(), pet);
    }

    private static java.util.List<io.github.maltenn.skyblockultimate.api.item.Recipe> of(RecipeKind kind, String key) {
        return RecipeData.bundled().recipes().stream()
                .filter(r -> r.kind() == kind && r.outputs().getFirst().key().equals(key)).toList();
    }

    /** What tools/recipes/build_recipes.py corrects for patch 0.28. A rebuild that loses it stops here. */
    @Test
    void correctionsStay() {
        var rows = RecipeData.bundled().recipes();
        assertTrue(rows.stream().noneMatch(r -> r.outputs().getFirst().key().startsWith("FISHING_GENERATOR_")));
        assertTrue(of(RecipeKind.FORGE, "CRYSTAL_HOLLOWS_TRAVEL_SCROLL").isEmpty());
        for (String pet : java.util.List.of("GOLEM;0", "COPPER_GOLEM;0")) {
            var parts = of(RecipeKind.NPC_SHOP, pet).getFirst().inputs().stream().map(RecipeStack::key).toList();
            assertTrue(parts.contains("GOLEMHEART") && !parts.contains("GOLEMHEART_CHAMBER"), pet + parts);
        }
        assertEquals(100_000, of(RecipeKind.NPC_SHOP, "ABIPHONE_BASIC").getFirst().coins());
    }

    @Test
    void everyForgeRecipeSaysItsTier() {
        var rows = RecipeData.bundled().recipes().stream().filter(r -> r.kind() == RecipeKind.FORGE).toList();
        for (var row : rows) assertTrue(row.requirement().orElse("").matches("Needs HotM ([2-9]|10)"), row.toString());
        java.util.Map.of("REFINED_TITANIUM", 2, "GOLDEN_PLATE", 3, "MITHRIL_BELT", 2, "PERFECT_JASPER_GEM", 5,
                "PERFECT_ONYX_GEM", 7, "PRECURSOR_DRONE;4", 4, "BASE_CAMP_TRAVEL_SCROLL", 7, "DIVAN_PENDANT", 10).forEach((key, tier) ->
                assertEquals("Needs HotM " + tier, of(RecipeKind.FORGE, key).getFirst().requirement().orElseThrow(), key));
    }
}
