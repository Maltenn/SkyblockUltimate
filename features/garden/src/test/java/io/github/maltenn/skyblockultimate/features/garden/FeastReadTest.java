package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class FeastReadTest {
    private static MenuItem crop(int slot, String name, String... lore) {
        return new MenuItem(slot, "minecraft:head", Optional.empty(), 1, name, List.of(lore));
    }

    private static Menu menu(String title) {
        return new Menu(Menu.UNKNOWN, title, Optional.empty(), 54, List.of(
                crop(51, "Melon"), crop(4, "Wheat", "Will be in-season in 20h!"),
                crop(25, "Carrot"), crop(47, "Potato", "Out of season until the next Feast!"),
                crop(6, "Pumpkin"), crop(8, "Cactus", "Will be in-season in 13m!"),
                crop(0, "Mushroom"), crop(3, "Cocoa Beans", "Will be in-season in 1d 2h!"), crop(7, "Close")));
    }

    @Test void titlesAndShuffledSlots() {
        for (String title : FarmEventPatterns.MAIN.examples()) {
            assertEquals(List.of("Melon", "Carrot", "Pumpkin", "Mushroom"), FeastRead.current(menu(title)));
            assertTrue(FeastRead.next(menu(title)).isEmpty());
        }
        assertTrue(FeastRead.current(menu("All Crops")).isEmpty());
        var times = FeastRead.next(menu("All Crops"));
        assertEquals(4, times.size());
        assertEquals(OptionalLong.empty(), times.get("Potato"));
        assertEquals(OptionalLong.of(72000), times.get("Wheat"));
        assertEquals(OptionalLong.of(780), times.get("Cactus"));
        assertEquals(OptionalLong.of(93600), times.get("Cocoa Beans"));
    }
}
