package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class StartsWithTest {
    private static MenuItem item(int slot, String name) {
        return new MenuItem(slot, "minecraft:stone", Optional.empty(), 3, name, List.of());
    }

    private static Menu menu(int slots, MenuItem... items) {
        return new Menu("terminal_starts_with", "What starts with: 'S'?", Optional.of("S"), slots, List.of(items));
    }

    @Test
    void matchesOncePerStackAndSeparatesCompletedCopies() {
        var board = StartsWith.read(menu(54, item(10, "Stone"), item(11, "Sugar Cane"),
                item(12, "sea lantern"), item(13, "Apple"), item(14, " ★ §aSand"),
                new MenuItem(15, "minecraft:stone", Optional.empty(), 1, "Stone", List.of(), true),
                new MenuItem(16, "minecraft:red_stained_glass_pane", Optional.empty(), 1, "Stop", List.of()),
                item(0, "Stone"), item(9, "Stone"), item(17, "Stone"), item(46, "Stone"))).orElseThrow();
        assertEquals('S', board.letter());
        assertEquals(List.of(10, 11, 12, 14), board.targets());
        assertEquals(List.of(15), board.done());
        assertEquals(List.of(13), board.others());
    }

    @Test
    void borderFollowsMenuHeight() {
        assertTrue(StartsWith.read(menu(54)).isEmpty());
        assertEquals(List.of(34), StartsWith.read(menu(45, item(34, "Stone"), item(35, "Stone"),
                item(37, "Stone"))).orElseThrow().targets());
    }

    @Test
    void nativeGlintIsNotAClick() {
        // Odin StartsWithHandler.kt: items that always glint stay targets until clicked.
        var star = new MenuItem(10, "minecraft:nether_star", Optional.empty(), 1, "Star", List.of(), true);
        var apple = new MenuItem(11, "minecraft:enchanted_golden_apple", Optional.empty(), 1, "Golden Apple", List.of(), true);
        var clicked = new MenuItem(12, "minecraft:stone", Optional.empty(), 1, "Stone", List.of(), true);
        var board = StartsWith.read(menu(54, star, apple, clicked)).orElseThrow();
        assertEquals(List.of(10), board.targets());
        assertEquals(List.of(12), board.done());
        assertEquals(List.of(11), board.others());
    }
}
