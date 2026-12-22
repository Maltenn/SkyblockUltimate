package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class RabbitMenuReadTest {
    static final List<String> LORE = List.of("Rabbits Found: 66.9%", "                          386/577",
            "+854 Chocolate per second", "+1.249x Chocolate Multiplier");

    @Test
    void summaryOnlyOnCollectionButton() {
        var button = new MenuItem(50, "minecraft:player_head", Optional.empty(), 1, "Hoppity's Collection", LORE);
        assertNull(RabbitMenuRead.read(new Menu("unknown", "Elsewhere", Optional.empty(), 54, List.of(button))));
        var read = RabbitMenuRead.read(new Menu("chocolate_factory", "Chocolate Factory", Optional.empty(),
                54, List.of(button, head(1, "Test", "Duplicates Found: 1"))));
        assertEquals(new RabbitMenuRead.Summary(386, 577, 66.9, 854L, 1.249), read.summary());
        assertTrue(read.heads().isEmpty());
    }

    private MenuItem head(int slot, String name, String... lore) {
        return new MenuItem(slot, "minecraft:player_head", Optional.empty(), 1, name, List.of(lore));
    }

    @Test
    void pages() {
        for (String title : HoppityCollectionPatterns.COLLECTION_TITLE.examples()) {
            var read = RabbitMenuRead.read(new Menu("unknown", title, Optional.empty(), 54, List.of(
                    head(1, "Test", "Duplicates Found: 1,024", "COMMON RABBIT"),
                    head(2, "Missing", "You cannot find this rabbit until you"),
                    head(3, "Go Back", "Duplicates Found: 0"),
                    new MenuItem(4, "minecraft:glass_pane", Optional.empty(), 1, "Pane", List.of("Duplicates Found: 9")))));
            assertEquals(List.of(new RabbitMenuRead.Head("Test", Rarity.COMMON, true, 1024L),
                    new RabbitMenuRead.Head("Missing", null, false, 0L)), read.heads());
        }
    }
}
