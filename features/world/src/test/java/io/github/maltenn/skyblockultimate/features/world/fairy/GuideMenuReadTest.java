package io.github.maltenn.skyblockultimate.features.world.fairy;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class GuideMenuReadTest {
    private static MenuItem item(String name, String... lore) {
        return new MenuItem(1, "minecraft:player_head", Optional.empty(), 1, name, List.of(lore));
    }

    /** Island names as SkyHanni's IslandType and the live guide have them, and the other names of three of them. */
    @Test void renamedIslands() {
        for (var name : Map.of("Moonglade Marsh", "galatea", "Galatea", "galatea", "Critter Safari", "safari",
                "Safari", "safari", "Gold Mine", "gold_mine", "Golemforge", "gold_mine", "The End", "the_end").entrySet()) {
            var menu = new Menu("fairy_souls", "Fairy Souls Guide", Optional.empty(), 54,
                    List.of(item(name.getKey(), "Fairy Souls: 1/4")));
            assertEquals(Map.of(name.getValue(), new GuideMenuRead.Count(1, 4)), GuideMenuRead.read(menu).counts());
        }
        assertEquals("Moonglade Marsh", GuideMenuRead.name("galatea"));
        assertEquals("Golemforge", GuideMenuRead.name("gold_mine"));
        assertEquals("Safari", GuideMenuRead.name("safari"));
        assertEquals("somewhere_new", GuideMenuRead.name("somewhere_new"));
    }

    @Test void firstLineOfGuideOnly() {
        var items = List.of(item("Hub", "Fairy Souls: 0/81"), item("The Park", "Fairy Souls: 3/12"),
                item("Unknown", "Fairy Souls: 11/11"), item("Go Back", "Fairy Souls: 1/1"),
                item("Close", "Fairy Souls: 1/1"), item("Dwarven Mines", "", "Fairy Souls: 11/11"),
                new MenuItem(2, "minecraft:gray_stained_glass_pane", Optional.empty(), 1, "Hub",
                        List.of("Fairy Souls: 11/11")));
        var result = GuideMenuRead.read(new Menu("fairy_souls", "Fairy Souls Guide", Optional.empty(), 54, items));
        assertEquals(Map.of("hub", new GuideMenuRead.Count(0, 81),
                "the_park", new GuideMenuRead.Count(3, 12)), result.counts());
        assertEquals(1, result.skipped());
        assertTrue(GuideMenuRead.read(new Menu("other", "", Optional.empty(), 54, items)).counts().isEmpty());
    }
}
