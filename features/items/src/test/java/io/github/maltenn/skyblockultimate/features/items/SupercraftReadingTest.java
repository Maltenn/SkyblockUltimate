package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.SupercraftPatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SupercraftReadingTest {
    private static MenuItem stack(int slot, String name, String id, int count) {
        return new MenuItem(slot, "item", Optional.ofNullable(id), count, name, List.of());
    }

    private static Optional<SupercraftReading.Reading> read(String title, String name, List<String> lore, MenuItem... grid) {
        var stacks = new ArrayList<>(List.of(grid));
        stacks.add(new MenuItem(32, "pickaxe", Optional.empty(), 1, name, lore));
        return SupercraftReading.read(new Menu("unknown", title, Optional.empty(), 54, stacks),
                n -> Optional.of("lookup"), TextPattern::compiled);
    }

    @Test
    void gridOverridesSelectedAmount() {
        String dust = "Enchanted Glowstone Dust";
        var r = read("Glowstone Recipe", "Supercraft", List.of(HAVE.examples().getFirst(), "Recipe not unlocked!", "other"),
                stack(10, dust, "DUST", 12), stack(11, dust, "DUST", 10), stack(30, "Alias", "DUST", 10),
                stack(12, "Ore", null, 2), stack(21, "Ore", null, 5), stack(25, "Glowstone", "OUT", 4),
                stack(23, "Crafting Table", null, 1)).orElseThrow();
        assertTrue(r.locked());
        assertEquals("Glowstone", r.item());
        assertEquals("OUT", r.itemId().orElseThrow());
        assertEquals(4, r.perCraft());
        assertEquals(2, r.ingredients().size());
        var first = r.ingredients().getFirst();
        assertEquals(32, first.perCraft());
        assertEquals(177889, first.have().orElseThrow());
        assertEquals(5559, first.gameTimes().orElseThrow());
        assertEquals(7, r.ingredients().getLast().perCraft());
        assertTrue(r.ingredients().getLast().have().isEmpty());
    }

    @Test
    void loreOnly() {
        var r = read("X Recipe", "Supercraft", List.of("✔ 3,000/2,223 Dust", AMOUNT.examples().getFirst())).orElseThrow();
        assertEquals(1111, r.setAmount().orElseThrow());
        assertEquals(3, r.ingredients().getFirst().perCraft());
        assertEquals("lookup", r.itemId().orElseThrow());
        var raw = read("X Recipe", "Supercraft", List.of(SHORT.examples().getFirst())).orElseThrow();
        assertEquals(32, raw.ingredients().getFirst().perCraft());
        assertEquals(12, raw.ingredients().getFirst().have().orElseThrow());
    }

    @Test
    void requiresRecipeButtonAndIngredients() {
        assertTrue(read("X Recipes", "Supercraft", HAVE.examples()).isEmpty());
        assertTrue(read("X Recipe", "Other", HAVE.examples()).isEmpty());
        assertTrue(read("X Recipe", "Supercraft", List.of("other")).isEmpty());
    }
}
