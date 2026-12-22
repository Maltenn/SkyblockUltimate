package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class MinionMenuReadingTest {
    static MenuItem slot(int index, String name, String... lore) {
        return new MenuItem(index, "minecraft:stone", Optional.empty(), 1, name, List.of(lore), false);
    }

    private static MinionMenuReading read(MenuItem... slots) {
        return MinionMenuReading.read(new Menu("minion", "Snow Minion IV", Optional.of("Snow Minion"),
                54, List.of(slots))).orElseThrow();
    }

    @Test void thousandsSeparator() {
        assertEquals(1013, read(slot(1, "Stats", "Time Between Actions: 1,013s")).current().time().orElseThrow());
    }

    @Test
    void readsBothStatsEvenWhenUpgradeComesFirst() {
        for (int index : List.of(2, 38)) {
            var data = read(slot(index, "Snow Minion V", "Time Between Actions: 12.5s", "Max Storage: 1,024",
                    "You still need 64 more", "  of Enchanted Snow Block."),
                    slot(4, "Stats", "Time Between Actions: 14s", "Max Storage: 64"));
            assertEquals("Snow Minion", data.name());
            assertEquals(4, data.tier());
            assertEquals(14, data.current().time().orElseThrow());
            assertEquals(64, data.current().storage().orElseThrow());
            assertEquals(12.5, data.next().time().orElseThrow());
            assertEquals(1024, data.next().storage().orElseThrow());
            assertEquals(new MinionMenuReading.Need("Enchanted Snow Block", 64), data.need().orElseThrow());
            assertFalse(data.ready());
        }
    }

    @Test
    void wrapsWithinMaterialName() {
        var data = read(slot(15, "Upgrade", "You still need 1,024 more of Enchanted", "  Snow Block."));
        assertEquals(new MinionMenuReading.Need("Enchanted Snow Block", 1024), data.need().orElseThrow());
    }

    @Test
    void requiresPositiveEvidenceOfNextTier() {
        assertFalse(read().hasData());
        assertFalse(read(slot(5, "Stats", "Max Storage: 64")).ready());
        assertTrue(read(slot(9, "Upgrade", "Max Storage: 128")).ready());
        var odd = read(slot(1, "Upgrade", "You need 999999999999999999999 more Snow.",
                "Max Storage: 999999999999999999999", "Time Between Actions: 0s", "?", ""));
        assertFalse(odd.hasData());
        assertFalse(odd.ready());
    }
}
