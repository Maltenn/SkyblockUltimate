package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.SetBookTest.item;
import static io.github.maltenn.skyblockultimate.features.items.TuningReading.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.*;
import org.junit.jupiter.api.Test;

class TuningReadingTest {
    static Menu stats(MenuItem... items) {
        return new Menu("stats_tuning", "Stats Tuning", Optional.empty(), 54, List.of(items));
    }

    static Menu maxwell(MenuItem... items) {
        return new Menu("thaumaturgy", "Accessory Bag Thaumaturgy", Optional.empty(), 54, List.of(items));
    }

    static MenuItem strength(int points) {
        return item(10, "❁ Strength", "Stat has: " + points + " points", "You have: 1,347 + 68 ❁");
    }

    static MenuItem summary(int points) {
        return item(11, "Stats Tuning", "Unassigned Points: " + points + "!!!");
    }

    @Test void statsAndMissingAmounts() {
        var r = read(stats(strength(34), item(20, "✎ Intelligence", "Stat has: 0 points",
                "You have: 812 + ... ✎"), summary(3))).orElseThrow();
        assertEquals(2, r.stats().size());
        assertEquals(34, r.stats().get("strength").points().orElseThrow());
        assertEquals(68, r.stats().get("strength").bonus().orElseThrow());
        assertEquals(0, r.stats().get("intelligence").points().orElseThrow());
        assertTrue(r.stats().get("intelligence").bonus().isEmpty());
        assertEquals(3, r.unassigned().orElseThrow());
        assertEquals("crit_damage", key("☠ Crit Damage"));
    }

    @Test void glyphIconsRemovedByMenuCleaning() {
        // Live since the stat icon update: the icon is a private-use glyph that menu cleaning removes.
        var r = read(stats(item(10, "Strength", "Stat has: 34 points", "You have: 1,347 + 68"), summary(3)))
                .orElseThrow();
        assertEquals(68, r.stats().get("strength").bonus().orElseThrow());
        assertEquals("", r.stats().get("strength").icon());
        var m = read(maxwell(item(12, "Icon", "Your tuning:", "+34 Strength", "+20\uE001 Attack Speed"))).orElseThrow();
        assertEquals(Map.of("strength", 34.0, "attack_speed", 20.0), m.current());
        assertEquals("Attack Speed", TuningCard.label(m.rounded().get("attack_speed")));
    }

    @Test void loadStopsAtBlankAndSelectionCanBeSeparate() {
        var r = read(stats(item(13, "Load", "You are loading:", "Strength: 34", "Crit Damage: 20", "",
                "Click to load!", "Health: 4", "Currently selected!"))).orElseThrow();
        assertEquals(1, r.templates().size());
        var t = r.templates().getFirst();
        assertTrue(t.selected());
        assertEquals(2, t.lines().size());
        assertEquals(20, t.lines().getLast().points().orElseThrow());
        var other = read(stats(item(13, "Load", "You are loading:", "Health: unknown"),
                item(14, "Icon", "Currently selected!"))).orElseThrow();
        assertTrue(other.templates().getFirst().lines().getFirst().points().isEmpty());
        assertTrue(other.templates().getLast().selected());
        assertEquals(Set.of(13), other.loads());
    }

    @Test void anySlotAndOnlyFirstBlock() {
        var r = read(maxwell(item(12, "Icon", " Your tuning: ", "+34❁ Strength", "end", "+20⚔ Attack Speed"),
                item(51, "Icon", "Your tuning:", "+7☣ Crit Chance"), summary(3))).orElseThrow();
        assertEquals(Map.of("strength", 34.0), r.current());
        assertEquals(3, r.unassigned().orElseThrow());
        assertTrue(read(stats()).isEmpty());
        assertTrue(read(new Menu("unknown", "Stats Tuning", Optional.empty(), 54, List.of(summary(3)))).isEmpty());
    }
}
