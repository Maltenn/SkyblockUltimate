package io.github.maltenn.skyblockultimate.core.item;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import io.github.maltenn.skyblockultimate.api.item.RecipeStack;
import java.io.StringReader;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class RecipeDataTest {
    static final int SIZE = 4242;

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
        assertEquals(java.util.Map.of(RecipeKind.CRAFTING, 2762L, RecipeKind.NPC_SHOP, 1112L,
                RecipeKind.KAT_UPGRADE, 244L, RecipeKind.FORGE, 124L),
                data.recipes().stream().collect(java.util.stream.Collectors.groupingBy(
                        recipe -> recipe.kind(), java.util.stream.Collectors.counting())));
        assertEquals(SIZE, data.recipes().stream().map(r -> r.id()).distinct().count());
    }
}
