package io.github.maltenn.skyblockultimate.core.price;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.price.PricePoint;
import java.io.DataOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.zip.GZIPOutputStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BazaarHistoryTest {
    private static final Duration FINE = Duration.ofHours(6), WEEK = Duration.ofDays(7);
    private Instant now = Instant.EPOCH;
    private final Clock clock = new Clock() {
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return Clock.fixed(now, zone); }
        @Override public Instant instant() { return now; }
    };
    @TempDir Path folder;
    private Path file;
    private BazaarHistory history;

    @BeforeEach void init() {
        file = folder.resolve("bazaar_history.bin");
        history = new BazaarHistory(file, clock);
    }

    private void add(long minute, double buy, double sell) {
        now = Instant.ofEpochSecond(60 * minute);
        history.sample(Map.of("A", new double[]{buy, sell}), now);
    }

    @Test void replacementGapsSidesAndClosedHourMedian() {
        add(0, 99, 99);
        add(4, 10, 3);
        add(10, 20000, 0);
        add(50, 12, 7);
        var fine = history.read("A", FINE);
        assertEquals(3, fine.size());
        assertEquals(new PricePoint(Instant.EPOCH, 10, 3), fine.getFirst());
        assertTrue(Double.isNaN(fine.get(1).sell()));
        assertTrue(history.read("A", WEEK).isEmpty());
        add(60, 0, 5);
        assertEquals(List.of(new PricePoint(Instant.EPOCH, 12, 5)), history.read("A", FINE.plusSeconds(1)));
        add(360, 5, 1);
        assertEquals(4, history.read("A", FINE).size());
        assertEquals(600, history.read("A", FINE).getFirst().at().getEpochSecond());
        assertTrue(Double.isNaN(history.read("A", WEEK).getLast().buy()));
        add(168 * 60, 1, 2);
        assertEquals(Instant.EPOCH, history.read("A", WEEK).getFirst().at());
        add(169 * 60, 1, 2);
        assertEquals(3600, history.read("A", WEEK).getFirst().at().getEpochSecond());
        assertTrue(history.read("missing", WEEK).isEmpty());
    }

    @Test void saveScheduleReloadAndExpiry() throws Exception {
        add(0, 10, 0);
        byte[] first = Files.readAllBytes(file);
        add(10, 11, 5);
        assertArrayEquals(first, Files.readAllBytes(file));
        add(30, 12, 4);
        assertFalse(java.util.Arrays.equals(first, Files.readAllBytes(file)));
        add(60, 13, 7);
        var copy = new BazaarHistory(file, clock);
        copy.load();
        assertEquals(history.read("A", FINE), copy.read("A", FINE));
        assertEquals(history.read("A", WEEK), copy.read("A", WEEK));
        now = now.plus(Duration.ofDays(8));
        copy.load();
        assertTrue(copy.read("A", WEEK).isEmpty());
        assertTrue(copy.read("A", FINE).isEmpty());
    }

    @Test void retiredIndexOnlyReclaimedAfterLastSampleRollsOff() {
        history.sample(Map.of("A", new double[]{1, 2}, "B", new double[]{3, 4}), now);
        now = now.plusSeconds(3600);
        history.sample(Map.of("B", new double[]{5, 6}), now);
        assertEquals(1, history.read("A", WEEK).size());
        now = now.plus(WEEK);
        history.sample(Map.of("B", new double[]{7, 8}, "C", new double[]{9, 10}), now);
        assertTrue(history.status().contains("2 products"));
        assertTrue(history.read("A", WEEK).isEmpty());
        assertTrue(history.read("C", WEEK).isEmpty());
        assertEquals(6, history.read("B", WEEK).getFirst().sell());
    }

    @Test void corruptAndOldFilesIgnored() throws Exception {
        add(0, 7, 1);
        var copy = new BazaarHistory(file, clock);
        byte[] data = Files.readAllBytes(file);
        data[data.length - 1] ^= 1;
        Files.write(file, data);
        copy.load();
        assertTrue(copy.read("A", FINE).isEmpty());
        try (var out = new DataOutputStream(new GZIPOutputStream(Files.newOutputStream(file)))) {
            out.writeInt(0);
        }
        copy.load();
        assertTrue(copy.read("A", FINE).isEmpty());
    }

    @Test void fullFeedBoundedAndReadsDuringWrite() throws Exception {
        Map<String, double[]> all = new HashMap<>();
        for (int i = 0; i < 2300; i++) all.put("P" + i, new double[]{10, 9});
        for (int i = 0; i < 75; i++) {
            now = Instant.ofEpochSecond(i * 300L);
            history.sample(all, now);
        }
        assertEquals(72, history.read("P2299", FINE).size());
        var writing = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var paused = new HashMap<>(all) {
            @Override public java.util.Set<String> keySet() {
                writing.countDown();
                try {
                    assertTrue(release.await(5, TimeUnit.SECONDS));
                } catch (InterruptedException e) {
                    throw new AssertionError(e);
                }
                return super.keySet();
            }
        };
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            var worker = pool.submit(() -> history.sample(paused, now));
            try {
                assertTrue(writing.await(5, TimeUnit.SECONDS));
                assertEquals(72, pool.submit(() -> history.read("P0", FINE).size()).get(2, TimeUnit.SECONDS));
            } finally {
                release.countDown();
            }
            worker.get();
        }
        now = now.plusSeconds(300);
        history.sample(Map.of(), now);
        assertEquals(71, history.read("P0", FINE).size());
    }
}
