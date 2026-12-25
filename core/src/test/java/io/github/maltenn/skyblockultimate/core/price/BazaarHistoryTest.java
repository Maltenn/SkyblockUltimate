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
    private static final Duration FINE = Duration.ofHours(6), WEEK = Duration.ofDays(7), MONTH = Duration.ofDays(30);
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
        history.sample(Map.of("A", new double[]{buy, sell}), Map.of(), now);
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
        history.sample(Map.of("A", new double[]{1, 2}, "B", new double[]{3, 4}), Map.of(), now);
        now = now.plus(Duration.ofDays(1));
        history.sample(Map.of("B", new double[]{5, 6}), Map.of(), now);
        assertEquals(1, history.read("A", MONTH).size());
        now = now.plus(Duration.ofDays(30));
        history.sample(Map.of("B", new double[]{7, 8}, "C", new double[]{9, 10}), Map.of(), now);
        assertTrue(history.status().contains("2 products"));
        assertTrue(history.read("A", MONTH).isEmpty());
        assertTrue(history.read("C", WEEK).isEmpty());
        assertEquals(6, history.read("B", MONTH).getFirst().sell());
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
            history.sample(all, Map.of(), now);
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
            var worker = pool.submit(() -> history.sample(paused, Map.of(), now));
            try {
                assertTrue(writing.await(5, TimeUnit.SECONDS));
                assertEquals(72, pool.submit(() -> history.read("P0", FINE).size()).get(2, TimeUnit.SECONDS));
            } finally {
                release.countDown();
            }
            worker.get();
        }
        now = now.plusSeconds(300);
        history.sample(Map.of(), Map.of(), now);
        assertEquals(71, history.read("P0", FINE).size());
    }

    @Test void weekVolumesAndClosedDays() throws Exception {
        for (int hour = 0; hour < 50; hour++) {
            now = Instant.ofEpochSecond(hour * 3600L);
            var book = new PackedBook(new double[0], new long[0], 0, 700 + hour, hour < 24 ? 0 : 1400);
            history.sample(Map.of("A", new double[]{hour < 24 ? 10 : 20, 5}), Map.of("A", book), now);
        }
        var days = history.read("A", MONTH);
        assertEquals(2, days.size());
        assertEquals(new PricePoint(Instant.EPOCH, 10, 5, Double.NaN, 711.5), days.getFirst());
        assertEquals(new PricePoint(Instant.ofEpochSecond(86400), 20, 5, 1400, 735.5), days.getLast());
        assertEquals(749, history.read("A", FINE).getLast().soldWeek());
        now = now.plus(Duration.ofDays(20));
        var copy = new BazaarHistory(file, clock);
        copy.load();
        assertTrue(copy.read("A", WEEK).isEmpty());
        // The third day was open when the game stopped. Its hours still count.
        assertEquals(3, copy.read("A", MONTH).size());
        now = now.plus(Duration.ofDays(20));
        copy.load();
        assertTrue(copy.read("A", MONTH).isEmpty());
    }

    @Test void readsTheFirstFileFormat() throws Exception {
        now = Instant.ofEpochSecond(7200);
        try (var out = new DataOutputStream(new GZIPOutputStream(Files.newOutputStream(file)))) {
            out.writeInt(1);
            out.writeLong(3600);
            out.writeInt(2);
            out.writeUTF("A");
            out.writeUTF("B");
            for (int i = 0; i < 72 + 168; i++) {
                boolean set = i == 12 || i == 72;
                out.writeBoolean(set);
                if (!set) continue;
                out.writeLong(i == 12 ? 12 : 0);
                for (float value : new float[]{1, 2, 3, Float.NaN}) out.writeFloat(value);
            }
        }
        history.load();
        assertEquals(List.of(new PricePoint(Instant.ofEpochSecond(3600), 3, Double.NaN)), history.read("B", FINE));
        assertEquals(2, history.read("A", WEEK).size());
        assertEquals(2, history.read("A", WEEK).getFirst().sell());
    }

    @Test void aClockSetBackDoesNotStopTheSaves() throws Exception {
        long week = 7 * 24 * 60;
        add(week, 10, 5);
        byte[] ahead = Files.readAllBytes(file);
        add(60, 11, 5);
        assertFalse(java.util.Arrays.equals(ahead, Files.readAllBytes(file)), "a file from the future is not read at the next start");
        var next = new BazaarHistory(file, clock);
        next.load();
        assertEquals(1, next.read("A", FINE).size());
    }

    @Test void halfWrittenAndForeignFilesAreIgnored() throws Exception {
        for (int i = 0; i < 30; i++) add(i * 60L, 10 + i, 5);
        byte[] whole = Files.readAllBytes(file);
        for (int length = 0; length < whole.length; length += 7) {
            Files.write(file, java.util.Arrays.copyOf(whole, length));
            var copy = new BazaarHistory(file, clock);
            copy.load();
            assertTrue(copy.read("A", WEEK).isEmpty(), "cut at " + length);
        }
        for (int[] header : new int[][] {{2, -1}, {2, Integer.MAX_VALUE}, {3, 0}}) {
            try (var out = new DataOutputStream(new GZIPOutputStream(Files.newOutputStream(file)))) {
                out.writeInt(header[0]);
                out.writeLong(0);
                out.writeInt(header[1]);
            }
            var copy = new BazaarHistory(file, clock);
            copy.load();
            copy.sample(Map.of("B", new double[]{Double.NaN, 1e300}), Map.of(), now);
            assertTrue(copy.read("B", FINE).isEmpty());
        }
    }
}
