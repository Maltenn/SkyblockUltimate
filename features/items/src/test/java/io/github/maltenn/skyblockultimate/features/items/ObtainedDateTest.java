package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import java.util.*;
import org.junit.jupiter.api.Test;

class ObtainedDateTest {
    private static final java.time.ZoneId ZONE = java.time.ZoneId.of("America/New_York");
    private static final java.time.LocalDate TODAY = java.time.LocalDate.of(2025, 12, 12);

    private Optional<ObtainedDate> read(Object time) {
        var item = ItemReader.read(Map.of("id", "STONE", "timestamp", time), "", List.of(), 1).orElseThrow();
        return ObtainedDate.read(item, TODAY, ZONE);
    }

    @Test
    void localEpochAndBothLegacyClocks() {
        double millis = java.time.Instant.parse("2024-04-13T01:00:00Z").toEpochMilli();
        assertEquals("Obtained 12 Apr 2024 · 1y 8m old", read(millis).orElseThrow().text());
        assertEquals("Obtained 24 Dec 2020 · 4y 11m old", read("12/24/20 11:08 PM").orElseThrow().text());
        assertEquals("Obtained 25 Apr 2020 · 5y 7m old", read("25/04/20 16:38").orElseThrow().text());
    }

    @Test
    void calendarBorders() {
        assertEquals("Obtained 12 Dec 2025 · today", read("12/12/25 00:01").orElseThrow().text());
        assertEquals(0, read("13/12/25 10:00").orElseThrow().days());
        assertTrue(read("07/12/25 12:00").orElseThrow().text().endsWith("5d old"));
        assertTrue(read("31/08/25 12:00").orElseThrow().text().endsWith("3m 12d old"));
        assertTrue(read("12/11/25 12:00").orElseThrow().text().endsWith("1m old"));
        assertTrue(read("12/12/24 12:00").orElseThrow().text().endsWith("1y old"));
    }

    @Test
    void rejectsBadDates() {
        for (Object bad : List.of("garbage", "31/02/20 10:00", "31/12/18 12:10", "14/12/25 00:00",
                "12/12/20 25:00", Double.NaN, Double.POSITIVE_INFINITY, -1)) assertTrue(read(bad).isEmpty());
    }
}
