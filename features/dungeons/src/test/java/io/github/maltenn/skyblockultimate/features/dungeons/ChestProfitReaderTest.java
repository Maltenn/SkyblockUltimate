package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.ChestProfitReader.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ChestProfitReaderTest {
    static MenuItem item(String name, String... lore) {
        return new MenuItem(0, "head", Optional.empty(), 1, name, List.of(lore));
    }

    private Chest reward(String... costs) {
        var lines = new ArrayList<>(List.of("Contents", "Adaptive Blade ✪✪", "Wither Essence x8", "", "Cost"));
        lines.addAll(List.of(costs));
        return icon(item("Wood", lines.toArray(String[]::new))).orElseThrow();
    }

    @Test
    void sectionBoundaries() {
        assertTrue(icon(item("Wood", "FREE")).isEmpty());
        assertTrue(icon(item("Iron", "Contents")).isEmpty());
        var free = reward(" FREE ", "", "100,000 Coins");
        assertEquals(0, free.coins());
        assertEquals("Adaptive Blade", free.drops().getFirst().name());
        assertEquals(8, free.drops().getLast().count());
        assertEquals(2, free.drops().size());
        assertEquals(-1, reward().coins());
        assertEquals(100000, reward("100,000 Coins").coins());
        assertTrue(reward("Already opened!").opened());
        assertTrue(reward("FREE", "", "Requires a Dungeon Chest Key").key());
        assertTrue(reward("Dungeon Chest Key").key());
        assertEquals(0, reward("Dungeon Chest Key").coins());
        for (var c : List.of(reward("Dungeon Chest Key", "500,000 Coins"),
                reward("500,000 Coins", "Dungeon Chest Key"))) {
            assertTrue(c.key());
            assertEquals(500000, c.coins());
        }
    }

    static SkyblockItem stack(String name, int count) {
        return new SkyblockItem("ITEM", Optional.empty(), name, List.of(), count, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    @Test
    void waitsForBothButtons() {
        var items = new ArrayList<>(List.of(item("Wither Essence"), item("Kraken Shard x1")));
        var stacks = List.of(stack("Sword", 2), stack("Reroll Shard", 1));
        for (int i = 0; i < 2; i++) {
            var button = item("Open Reward Chest", "100 Coins", "Dungeon Chest Key");
            var reroll = item("Reroll Chest", "You already rerolled a chest!");
            items.add(i == 0 ? button : reroll);
            assertTrue(open(contents(items, stacks)).isEmpty());
            items.removeLast();
            if (i == 1) {
                items.add(button);
                items.add(reroll);
            }
        }
        var c = open(contents(items, stacks)).orElseThrow();
        assertEquals(3, c.drops().size());
        assertTrue(c.key() && c.rerolled());
        assertEquals(100, c.coins());
        assertEquals(2, c.drops().getLast().count());
        var ranked = ChestProfitLedger.rank(List.of(c), id -> 100, ChestProfitLedger.Options.DEFAULT);
        assertEquals(100, ranked.best().profit());
    }

    private MenuContents contents(List<MenuItem> items, List<SkyblockItem> stacks) {
        return new MenuContents(Optional.of(new Menu(Menu.UNKNOWN, "Gold Chest", Optional.empty(), 54, items)), stacks);
    }
}
