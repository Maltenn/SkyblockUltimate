package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class BeaconPatternsTest {
    private static Menu menu(String title, MenuItem... items) {
        return new Menu(Menu.UNKNOWN, title, Optional.empty(), 54, List.of(items));
    }

    private static MenuItem item(int slot, String name, String lore) {
        return new MenuItem(slot, "minecraft:paper", Optional.empty(), 1, name, List.of(lore));
    }

    @Test
    void examples() {
        for (var pattern : BeaconPatterns.ALL) {
            assertTrue(pattern.examples().size() >= 2);
            for (String line : pattern.examples()) assertTrue(pattern.compiled().matcher(line).matches(), line);
        }
    }

    @Test
    void contentAcrossSlots() {
        var stat = item(13, "Stat", "Boosted Stat: +5 ✯ Magic Find");
        for (int slot : List.of(0, 25, 53)) {
            assertEquals(new BeaconPatterns.Reading(172800L, false, "+5 ✯ Magic Find", 4),
                    BeaconPatterns.read(menu("Beacon", stat, item(slot, "Beacon IV", "§bPower: 2d"))));
        }
        assertEquals(new BeaconPatterns.Reading(7380L, false, null, 5),
                BeaconPatterns.read(menu("Beacon V", item(5, "Fuel", "Power Left: 2h 3m"))));
        assertEquals(12L, BeaconPatterns.read(menu("Beacon", item(11, "Fuel", "Time Left: 12s"))).secondsLeft());
        assertTrue(BeaconPatterns.read(menu("Beacon", item(3, "Fuel", "No power!"))).off());
    }

    @Test
    void unrelatedOrMalformed() {
        for (String line : List.of("Power:", "Power: 9999999999999999999999d", "Power: -1h", "Current Stat: +2")) {
            assertNull(BeaconPatterns.read(menu("Beacon", item(2, "", line))));
        }
        for (String title : List.of("Moonglade Beacon", "Tune Frequency", "Beacon VI")) {
            assertNull(BeaconPatterns.read(menu(title, item(2, "Power", "Power: 2h"))));
        }
    }

    @Test
    void selected() {
        var active = item(31, "Magic Find", "Currently selected!");
        assertEquals("Magic Find", BeaconPatterns.activeStat(menu("Profile Stat Upgrades",
                item(2, "Strength", "Click to select!"), active)));
        assertNull(BeaconPatterns.activeStat(menu("Beacon", active)));
    }
}
