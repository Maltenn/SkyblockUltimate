package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import java.time.*;
import org.junit.jupiter.api.Test;

class KuudraRecordBookTest {
    private static final ZoneId ZONE = ZoneId.of("Pacific/Kiritimati");

    @Test
    void lifetimeAndRollingWindows() {
        for (int n : new int[]{0, 1, 9, 10, 101}) {
            var book = new KuudraRecordBook(5);
            for (int i = 1; i <= n; i++) book.add(new KuudraRecordRun(i, 5, i * 100L, 5, i * 10L), ZONE);
            var s = KuudraRecordBook.read(5, book.encode()).stats(101, ZONE);
            assertEquals(n, s.runs());
            assertEquals(n, s.today());
            assertEquals(n, s.timed());
            assertEquals(50L * n * (n + 1), s.total());
            assertEquals(n == 0 ? -1 : 100, s.best());
            assertEquals(n == 0 ? -1 : 1, s.bestDate());
            assertEquals(n == 0 ? -1 : n * 100, s.latest());
            int endpoints = n + Math.max(1, n - 19);
            assertEquals(n == 0 ? null : endpoints * 50L, s.typical());
            assertEquals(n == 0 ? null : endpoints * 5L, s.chest());
            assertEquals(n < 10 ? null : 500L, s.trend());
            assertEquals(0, s.percent());
            assertEquals(Math.min(n, 5), s.last().size());
            assertEquals(Math.min(n, 100) + 1, book.encode().lines().count());
            book.miss();
            assertEquals(Math.round(100.0 / (n + 1)), book.stats(101, ZONE).percent());
        }
    }

    @Test
    void localMidnightAndUnknowns() {
        long midnight = Instant.parse("2026-12-20T10:00:00Z").toEpochMilli();
        var book = new KuudraRecordBook(1);
        for (int i = 10; i > 0; i--) {
            book.add(new KuudraRecordRun(midnight - i, 1, i, 0, null), ZONE);
            book.add(new KuudraRecordRun(midnight - i, 1, -1, -1, -10L), ZONE);
        }
        book.add(new KuudraRecordRun(midnight, 1, -1, -1, null), ZONE);
        book.add(new KuudraRecordRun(midnight + 1, 1, -1, -1, null), ZONE);
        var s = KuudraRecordBook.read(1, book.encode()).stats(midnight, ZONE);
        assertEquals(1, s.today());
        assertEquals(22, s.runs());
        assertEquals(10, s.timed());
        assertEquals(55, s.total());
        assertEquals(1, s.best());
        assertEquals(5L, s.typical());
        assertEquals(-5L, s.trend());
        assertEquals(-10L, s.chest());
        assertEquals(-1, s.latest());
    }

    @Test
    void damaged() {
        for (String bad : new String[]{"", "1", "2 3 0 0 0 -1 -1 -1 0", "1 -1 0 0 0 -1 -1 -1 0",
                "1 x 0 0 0 -1 -1 -1 0", "1 1 3 1 0 0 1 -1 0", null})
            assertTrue(KuudraRecordBook.read(5, bad).empty());
        var book = KuudraRecordBook.read(5, "1 3 0 0 0 -1 -1 -1 0\n3 -1 -1\n2 x -1\n1 -1 -1");
        assertEquals(2, book.stats(4, ZONE).last().size());
        assertEquals(3, book.stats(4, ZONE).runs());
    }
}
