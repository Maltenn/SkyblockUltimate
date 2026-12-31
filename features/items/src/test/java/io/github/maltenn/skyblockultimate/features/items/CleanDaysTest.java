package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Doubt always makes an item younger, never older. */
class CleanDaysTest {
    @TempDir Path folder;
    private Tracker tracker;
    private CleanDays days;
    private long today = 20_000;

    @BeforeEach
    void start() {
        var module = new GeneratedModule().modules().getFirst();
        tracker = ReplayHarness.withServices(folder, InstantSource.system(), new ModuleDescriptor(module.id(), module.dependsOn(), List.of()))
                .services().trackers().tracker(Id.of("items.clean_out"));
        days = new CleanDays(tracker);
        days.day(today);
    }

    private void play(int count, Map<String, Integer> present) {
        for (int i = 0; i < count; i++) {
            days.day(++today);
            days.see(present, true);
        }
    }

    private CleanDays.Age age(String key) { return days.age(Optional.of(key), "ANY"); }

    @Test
    void countsDaysOfPlayingFromTheFirstSightOrTheLastUse() {
        play(3, Map.of("a", 1));
        today += 60;
        play(2, Map.of("a", 1, "b", 1));
        assertEquals(new CleanDays.Age(4, Optional.empty()), age("a"), "a break counts for nothing");
        assertEquals(1, age("b").watched());
        days.use(Set.of("a"));
        play(2, Map.of("a", 1, "b", 1));
        assertEquals(new CleanDays.Age(2, Optional.of(2L)), age("a"));
        days = new CleanDays(tracker);
        assertEquals(new CleanDays.Age(2, Optional.of(2L)), age("a"), "saved");
        assertFalse(days.day(today));
        assertEquals(CleanDays.Age.NEW, age("never"));
    }

    @Test
    void whatIsGoneIsForgotten() {
        play(20, Map.of("a", 1));
        play(CleanDays.GONE, Map.of());
        assertEquals(22, age("a").watched(), "it may be on its way");
        play(1, Map.of());
        play(1, Map.of("a", 1));
        assertEquals(0, age("a").watched());
        assertFalse(tracker.label("items").orElse("").contains("=1,"));
    }

    @Test
    void copiesNobodyCanTellApartAreAsOldAsTheNewest() {
        play(20, Map.of("a", 1));
        play(1, Map.of("a", 2));
        assertEquals(0, age("a").watched());
        play(5, Map.of("a", 1));
        assertEquals(5, age("a").watched());
        // Before the inventory is read there seem to be fewer.
        play(1, Map.of("a", 2));
        days.see(Map.of("a", 1), false);
        play(1, Map.of("a", 2));
        assertEquals(1, age("a").watched());
    }

    /** Worn equipment has no id of its own: every copy of it counts as used. */
    @Test
    void wornEquipmentCountsByItsKind() {
        play(10, Map.of("a", 1));
        days.use(Set.of(CleanDays.worn("GLOVES")));
        play(5, Map.of("a", 1));
        assertEquals(5, days.age(Optional.of("a"), "GLOVES").watched());
        assertEquals(14, days.age(Optional.of("a"), "BELT").watched());
    }

    @Test
    void theListIsBoundedAndLosesTheNewest() {
        play(5, Map.of("old", 1));
        var many = new HashMap<String, Integer>(Map.of("old", 1));
        for (int i = 0; i < CleanDays.MOST + 200; i++) many.put("i" + i, 1);
        play(1, many);
        assertEquals(CleanDays.MOST, tracker.label("items").orElseThrow().split(";").length);
        assertEquals(5, age("old").watched());
    }

    @Test
    void aDamagedSaveNeverMakesAnItemOlder() {
        play(20, Map.of("a", 1));
        String sound = tracker.label("items").orElseThrow();
        for (String broken : List.of("", ";;=;", "a", "a=", "a=1", "a=1,0,21", "a=x,0,21,1", "a=-5,0,21,1", "a=22,0,21,1", "a=1,30,21,1",
                "a=1,0,99999999999999999999,1", "a=1,0,99999999999,1", sound.substring(0, sound.length() - 2))) {
            tracker.setLabel("items", broken);
            days = new CleanDays(tracker);
            assertEquals(CleanDays.Age.NEW, age("a"), broken);
        }
        tracker.setLabel("items", sound);
        for (String broken : List.of("", "=", "x=y", "5", "-3=20000", "900=" + (today - 1))) {
            tracker.setLabel("days", broken);
            days = new CleanDays(tracker);
            days.day(today + 1);
            days.see(Map.of("a", 1), true);
            assertTrue(age("a").watched() <= 20, broken + ": " + age("a"));
            tracker.setLabel("items", sound);
        }
    }
}
