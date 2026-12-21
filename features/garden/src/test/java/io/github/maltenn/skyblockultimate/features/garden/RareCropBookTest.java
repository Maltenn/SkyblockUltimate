package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RareCropBookTest {
    private Tracker tracker;

    @BeforeEach void setup(@TempDir Path folder) {
        var store = ReplayHarness.withServices(folder, () -> Instant.EPOCH).services().trackers();
        store.setProfile(Optional.of("test"));
        tracker = store.tracker(Id.of("garden.rare_crops"));
    }

    @Test void gapsFollowEachKeyAcrossSessions() {
        var book = new RareCropBook(tracker, true);
        assertNull(book.since(0));
        tracker.add("breaks", 10);
        assertNull(book.crop("Cropie", 0).previous());
        assertNull(book.panel(0, 1, true, false).crops().getFirst().best());
        tracker.add("breaks", 2);
        book.crop("Squash", 1000);
        book.tier("Rare", 48, 2000);
        tracker.add("breaks", 8);
        assertEquals(new RareCropBook.Gap(3000, 10), book.crop("Cropie", 3000).previous());
        assertEquals(new RareCropBook.Gap(2000, 8), book.tier("Rare", 24, 4000).previous());
        assertEquals(72, tracker.total("tier_items.Rare"));
        assertEquals(2, tracker.session("tier.Rare"));
        assertEquals(3, tracker.total("crops"));
        tracker.add("breaks", 4);
        book.crop("Cropie", 5000);
        tracker.add("breaks", 3);
        book.reset();
        book = new RareCropBook(tracker, true);
        assertEquals(new RareCropBook.Gap(720000, 3), book.since(725000));
        assertNull(book.panel(725000, 4, true, false));
        var panel = book.panel(725000, 4, true, true);
        assertEquals(new RareCropBook.Row("Cropie", 0, 3L, book.since(725000), 10L, 9), panel.crops().getFirst());
        assertEquals(15, panel.crops().getLast().since().breaks());
        assertEquals(8, panel.tiers().getFirst().best());
    }

    @Test void rankingAndLimit() {
        var book = new RareCropBook(tracker, true);
        for (String name : List.of("C", "C", "C", "B", "B", "A")) book.crop(name, 0);
        book.reset();
        for (String name : List.of("D", "E", "E", "A", "B", "D")) book.crop(name, 1000);
        book.tier("Rare", 1, 2000);
        book.tier("Uncommon", 3, 3000);
        var panel = book.panel(3000, 4, true, false);
        assertEquals(List.of("D", "E", "B", "A"), panel.crops().stream().map(RareCropBook.Row::name).toList());
        assertEquals(2, panel.tiers().size());
        assertTrue(book.panel(3000, 1, false, false).tiers().isEmpty());
    }

    @Test void anonymousSessionDoesNotUseLabels() {
        var book = new RareCropBook(tracker, false);
        book.crop("New", 1);
        assertTrue(tracker.label("last").isEmpty());
        assertTrue(tracker.label("keys").isEmpty());
        assertTrue(tracker.label("time.crop.New").isEmpty());
        assertNull(book.total("crops"));
        assertEquals(1, book.session("crops"));
        book.reset();
        assertNull(book.since(2));
    }
}
