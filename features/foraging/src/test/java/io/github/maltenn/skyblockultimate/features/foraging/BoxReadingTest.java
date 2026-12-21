package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class BoxReadingTest {
    private MenuItem icon(int slot, String name, String... lore) {
        return new MenuItem(slot, "minecraft:player_head", Optional.empty(), 1, name, List.of(lore));
    }

    @Test void readsOnlyOwnedShards() {
        var items = List.of(new MenuItem(1, "minecraft:glass_pane", Optional.empty(), 1, "", List.of()),
                icon(2, "Search", "Current Search: bat"), icon(3, "Sort"), icon(4, "Mystery Shard", "E12"),
                icon(5, "Cinderbat Shard x3", "Owned: 1,212 Shards", "R1", "Agility IV (Combat)",
                        "Syphon 3 more Shards to level up!", "Requires Hunting Level 10"),
                icon(6, "Bat Shards", "Owned: 1 Shard", "MAXED", "EPIC SHARD"),
                icon(7, "Bad", "Owned: 9999999999999999999999 Shards"));
        var menu = new Menu("unknown", "(2/4) Hunting Box", Optional.empty(), 54, items);
        var read = BoxReading.read(menu, TextPattern::compiled).orElseThrow();
        assertTrue(read.searching());
        assertEquals(2, read.page());
        assertEquals(4, read.pages());
        assertEquals(1, read.skipped());
        assertEquals(2, read.shards().size());
        var first = read.shards().getFirst();
        assertEquals("Cinderbat", first.name());
        assertEquals("SHARD_CINDER_BAT", first.id());
        assertEquals(1212, first.owned());
        assertEquals(4, first.level());
        assertTrue(first.locked());
        assertEquals(3, first.need().orElseThrow());
        assertEquals(ShardLevels.Rarity.RARE, first.rarity().orElseThrow());
        assertEquals("Bat", read.shards().getLast().name());
        assertTrue(read.shards().getLast().maxed());
        assertTrue(BoxReading.read(new Menu("unknown", "Bazaar", Optional.empty(), 54, items),
                TextPattern::compiled).isEmpty());
    }

    @Test void rarityFromSkyblockerAlignmentLine() {
        // Skyblocker AttributesDebug.java: Hunting Box lore "RARITY FAMILY SHARD (ID code)".
        var menu = new Menu("unknown", "Hunting Box", Optional.empty(), 54, List.of(
                icon(10, "Water Snake Shard", "Owned: 4 Shards", "RARE WATER SHARD (ID R4)")));
        var shard = BoxReading.read(menu, TextPattern::compiled).orElseThrow().shards().getFirst();
        assertEquals(ShardLevels.Rarity.RARE, shard.rarity().orElseThrow());
    }
}
