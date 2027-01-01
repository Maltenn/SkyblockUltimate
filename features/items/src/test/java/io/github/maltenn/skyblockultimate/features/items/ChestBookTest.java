package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.IslandChestStock.Chest;
import io.github.maltenn.skyblockultimate.api.item.IslandChestStock.Entry;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.track.TrackerStore;
import io.github.maltenn.skyblockultimate.api.estimate.UpgradeValue;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.StorageStock;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.world.BlockUsed;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.Map;
import java.nio.file.Path;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ChestBookTest {
    private static SkyblockItem sword(String uuid, int books) {
        return new SkyblockItem("A", Optional.of(uuid), "Sword", books == 0 ? List.of() : List.of("* Co-op Soulbound *"),
                1, Optional.empty(), "SWORD", false, Optional.empty(), 0, books, false, Map.of(), Map.of(), List.of(),
                Optional.empty(), Map.of());
    }

    @Test void copiesAndOldReaders() {
        var a = new Vec3(1, 60, 0);
        var use = new BlockUsed("minecraft:chest", a.add(1, 0, 0), 1, Optional.of(a));
        var slots = List.of(new MenuItem(1, "", Optional.of("A"), 1, "Sword", List.of()),
                new MenuItem(53, "", Optional.of("A"), 1, "Sword", List.of()));
        var menu = new Menu("storage_chest", "Large Chest", Optional.empty(), 54, slots);
        var prices = new FixedPrices().bazaar("HOT_POTATO_BOOK", 100, 50);
        var bare = sword("private-one", 0);
        var upgraded = sword("private-two", 2);
        var old = ChestBook.snapshot(use, menu, 1);
        var unknown = ChestBook.snapshot(use, menu, 2, List.of(upgraded), prices, null);
        assertEquals(old.entries(), unknown.entries());
        assertEquals(2, unknown.entries().getFirst().count());
        var chest = ChestBook.snapshot(use, menu, 3, List.of(bare, upgraded), prices, null);
        assertEquals(a, chest.min());
        assertEquals(52, chest.free());
        assertEquals(2, chest.entries().size());
        assertEquals(UpgradeValue.NONE, chest.entries().getFirst().upgrades());
        var second = chest.entries().getLast();
        assertTrue(second.soulbound());
        assertEquals(Optional.of(StorageStock.fingerprint("private-two")), second.fingerprint());
        assertEquals(120, second.upgrades().coins());
        assertTrue(ChestLook.between(old, chest, id -> 500, id -> true, 0).isEmpty());
        var book = new ChestBook();
        book.put(old);
        var loaded = ChestBook.load(book.label());
        assertEquals(List.of(old), loaded.chests());
        loaded.put(chest);
        var legacy = ChestBook.load(loaded.label());
        assertEquals(2, legacy.chests().getFirst().entries().size());
        assertTrue(legacy.chests().getFirst().entries().stream().allMatch(e -> e.fingerprint().isEmpty()));
        assertEquals(List.of(chest), ChestBook.load(loaded.label(), loaded.details()).chests());
        assertEquals(legacy.chests(), ChestBook.load(loaded.label(), loaded.details() + "x").chests());
        assertEquals(List.of(old), ChestBook.load(book.label(), loaded.details()).chests());
    }

    @Test void upgradedDoublesShareOneBudget() {
        var book = new ChestBook();
        for (int i = 0; i < 256; i++) {
            var chest = mixed(i);
            var entries = chest.entries().stream().map(e -> new Entry(e.id(), e.name(), 1, -1, e.id(),
                    Optional.of(StorageStock.fingerprint(e.name() + chest.min())), true, new UpgradeValue(123456.5, 2))).toList();
            book.put(new Chest(chest.min(), chest.max(), 0, i, entries));
        }
        assertTrue(book.label().length() + book.details().length() <= ChestBook.LIMIT);
        assertTrue(book.chests().getFirst().seenMillis() > 0);
        assertEquals(255, book.chests().getLast().seenMillis());
        assertEquals(book.chests(), ChestBook.load(book.label(), book.details()).chests());
    }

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
