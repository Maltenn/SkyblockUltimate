package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.features.fishing.AreaCatalog.Area;
import io.github.maltenn.skyblockultimate.features.fishing.AreaCatalog.Drop;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AreaBookTest {
    private final Area crimson = AreaCatalog.byKey("crimson");
    private AreaBook book;
    private Trackers trackers;

    @BeforeEach
    void start(@TempDir Path folder) {
        trackers = ReplayHarness.withServices(folder, () -> Instant.EPOCH).services().trackers();
        book = new AreaBook(trackers.tracker(Id.of("crimson")));
    }

    private Drop drop(String key) {
        return crimson.drops().stream().filter(d -> d.key().equals(key)).findFirst().orElseThrow();
    }

    @Test
    void intervalsAndDoubleHook() {
        var squid = SeaCreatureCatalog.byKey("squid").orElseThrow();
        var thunder = SeaCreatureCatalog.byKey("thunder").orElseThrow();
        assertTrue(book.average("thunder").isEmpty());
        book.caught(crimson, squid, 1);
        var hub = new AreaBook(trackers.tracker(Id.of("hub")));
        hub.caught(AreaCatalog.byKey("hub"), squid, 2);
        assertEquals(1, book.since("thunder"));
        assertEquals(3, book.caught(crimson, thunder, 2));
        assertEquals(0, book.since("thunder"));
        assertEquals(3, book.since("lord_jawbus"));
        assertEquals(1.5, book.average("thunder").orElseThrow());
        assertEquals(2, hub.since("hub_guardian"));
        assertFalse(hub.rows(AreaCatalog.byKey("hub"), 200).since().contains("Reaper"));
    }

    @Test
    void denominatorsAndCoins() {
        Drop vial = drop("radioactive_vial");
        Drop scriptures = drop("bobbin_scriptures");
        assertTrue(book.rate(vial).isEmpty());
        book.caught(crimson, SeaCreatureCatalog.byKey("lord_jawbus").orElseThrow(), 2);
        assertEquals("Vial ×0 · none in 2 · 0.5% chance", book.rows(crimson, 200).drops());
        assertEquals(2, book.dropped(crimson, vial, 1));
        assertEquals("Vial ×1 · 1 in 2 · 0.5% chance", book.rows(crimson, 200).drops());
        book.caught(crimson, SeaCreatureCatalog.byKey("thunder").orElseThrow(), 1);
        assertEquals(3, book.dropped(crimson, scriptures, 1));
        assertEquals(0, book.dropSince(vial));
        assertEquals(0, book.dropSince(scriptures));
        assertEquals(0.5, book.rate(vial).orElseThrow());
        assertEquals(1.0 / 3, book.rate(scriptures).orElseThrow());
        book.coins(200);
        book.coins(-100);
        assertEquals(200, book.tracker().session("coins"));
        book.spent(50);
        book.spent(-20);
        assertEquals(170, book.tracker().session("coins"));
    }
}
