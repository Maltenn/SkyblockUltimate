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
            assertEquals(List.of(new RabbitMenuRead.Head("Test", Rarity.COMMON, true, 1024L, null),
                    new RabbitMenuRead.Head("Missing", null, false, 0L, null)), read.heads());
        }
    }

    /** SkyHanni: a missing rabbit is a dye, and its lines are wrapped. */
    @Test
    void whatAMissingRabbitIsTiedTo() {
        var read = RabbitMenuRead.read(new Menu("unknown", "(3/17) Hoppity's Collection", Optional.empty(), 54, List.of(
                dye(1, "Eisen", "Deep Caverns Resident", "", "You have not found this rabbit yet!"),
                dye(2, "Miner", "You cannot find this rabbit until you", "meet the requirement.", "",
                        "✖ Requirement 3/15", "Find 15 unique egg", "locations in the Deep", "Caverns.", "",
                        "Current Hotspot: The End"),
                dye(3, "Kiwi Kiss", "✖ Requirement 651/1,000", "Reach something else.", "",
                        "You have not found this rabbit yet!"),
                head(4, "Pearl", "The End Resident", "Duplicates Found: 2"))));
        assertEquals(3, read.page());
        assertEquals(17, read.pages());
        assertEquals(List.of(new RabbitMenuRead.Tie("Deep Caverns", null, null, 0, 0),
                new RabbitMenuRead.Tie(null, "The End", "Deep Caverns", 3, 15)),
                read.heads().subList(0, 2).stream().map(RabbitMenuRead.Head::tie).toList());
        assertNull(read.heads().get(2).tie());
        assertNull(read.heads().get(3).tie(), "a found rabbit needs no island");
    }

    private MenuItem dye(int slot, String name, String... lore) {
        return new MenuItem(slot, "minecraft:gray_dye", Optional.empty(), 1, name, List.of(lore));
    }
}
