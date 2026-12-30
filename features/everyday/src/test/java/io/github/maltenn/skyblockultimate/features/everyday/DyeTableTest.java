package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.features.everyday.DyeTable.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class DyeTableTest {
    @Test void everyDyeSaysHowToGetIt() {
        assertEquals(70, DyeTable.ALL.size());
        var keys = new HashSet<String>();
        for (Dye dye : DyeTable.ALL) {
            boolean played = dye.way() == Way.PLAY || dye.way() == Way.COINS;
            assertEquals(played, !dye.sources().isEmpty(), dye.name());
            assertEquals(dye.way() == Way.BUY, dye.cost() > 0, dye.name());
            assertFalse(dye.from().isEmpty(), dye.name());
            if (played) assertFalse(dye.unit().isEmpty(), dye.name());
            if (dye.mix()) {
                assertTrue(dye.perHour() > 0, dye.name());
                assertEquals(100, dye.sources().stream().mapToDouble(Source::per).sum(), 1.5, dye.name());
            }
            for (Source source : dye.sources()) {
                assertTrue(keys.add(source.key()), source.key());
                assertTrue(source.oneIn() >= 400, source.key());
                assertEquals(dye.meter().isPresent(), source.xp() > 0, source.key());
            }
        }
    }

    @Test void vincentsDyesAreInTheTable() {
        for (int year = DyeYears.FIRST; year < DyeYears.FIRST + 80; year++) {
            for (String name : DyeYears.of(year).keySet()) assertTrue(DyeTable.byName(name + " Dye").isPresent(), name);
        }
    }

    /** What his menu said in these years: 2×, 2×, 3×. */
    @Test void theRotationMatchesTheYearsOnRecord() {
        var seen = Map.of(518, "Treasure, Periwinkle, Pearlescent", 519, "Dark Purple, Flame, Nyanza", 520, "Sangria, Necron, Brick Red",
                526, "Emerald, Pelt, Pearlescent", 531, "Mango, Mythological, Cyclamen", 532, "Treasure, Fossil, Frostbitten",
                533, "Midnight, Cyclamen, Celadon", 534, "Brass, Emerald, Frostbitten", 535, "Aquamarine, Celeste, Matcha");
        seen.forEach((year, names) -> {
            assertEquals(names, String.join(", ", DyeYears.of(year).keySet()), "Year " + year);
            assertEquals(List.of(2, 2, 3), List.copyOf(DyeYears.of(year).values()));
        });
        assertEquals(Map.of(), DyeYears.of(300));
        assertEquals(new DyeYears.Next(536, 3), DyeYears.next("Archfiend", 535).orElseThrow());
        assertTrue(DyeYears.next("Pure Black", 535).isEmpty());
    }
}
