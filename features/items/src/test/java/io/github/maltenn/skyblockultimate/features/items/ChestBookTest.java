package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.IslandChestStock.Chest;
import io.github.maltenn.skyblockultimate.api.item.IslandChestStock.Entry;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.track.TrackerStore;
import java.nio.file.Path;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ChestBookTest {
    private static Chest mixed(int x) {
        var entries = new ArrayList<Entry>();
        for (int i = 0; i < 54; i++) {
            entries.add(new Entry("ENCHANTED_DIAMOND_BLOCK_" + i, "✪" + "a".repeat(93) + (10 + i), 64));
        }
        var min = new Vec3(x, 60, -12);
        return new Chest(min, min.add(0, 0, 1), 0, x, entries);
    }

    @Test void byteBoundAndTrackerCost(@TempDir Path folder) {
        var book = new ChestBook();
        book.put(mixed(0));
        int single = book.label().length();
        for (int i = 1; i < 100; i++) book.put(mixed(i));
        String full = book.label();
        assertTrue(full.length() <= ChestBook.LIMIT && full.length() + single > ChestBook.LIMIT);
        assertTrue(book.chests().size() < 100);
        assertEquals(mixed(99), book.chests().getLast());
        assertEquals(book.chests(), ChestBook.load(full).chests());
        assertEquals(book.chests(), ChestBook.load(full + ".bad").chests());
        assertTrue(ChestBook.load(full).acknowledgeTrim());

        ClientThread thread = new ClientThread();
        thread.bindToCurrentThread();
        var store = new TrackerStore(thread, InstantSource.system(), folder, ignored -> {}, message -> fail(message));
        store.setProfile(Optional.of("Apple"));
        var tracker = store.tracker(Id.of("items.island_chests"));
        long[] times = new long[21];
        // Measure encoding and the synchronous JSON snapshot only. No disk executor runs here.
        for (int i = -5; i < times.length; i++) {
            var next = mixed(100 + i + 5);
            long start = System.nanoTime();
            book.put(next);
            tracker.setLabel("chests", book.label());
            for (int tick = 0; tick < TrackerStore.SAVE_DELAY_TICKS; tick++) store.tick();
            if (i >= 0) times[i] = System.nanoTime() - start;
        }
        Arrays.sort(times);
        System.out.println("Mixed double " + single + ", full " + full.length() + ", count " + book.chests().size()
                + ", median ns " + times[10] + ", p95 ns " + times[19]);
    }

    @Test void damagedAndOversizeSnapshots() {
        for (String label : List.of("bad", "1-.*", "1-.AA", "1-." + "a".repeat(ChestBook.LIMIT))) {
            assertTrue(ChestBook.load(label).chests().isEmpty());
        }
    }
}
