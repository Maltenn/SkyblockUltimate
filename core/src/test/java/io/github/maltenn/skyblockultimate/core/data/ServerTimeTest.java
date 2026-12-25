package io.github.maltenn.skyblockultimate.core.data;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Optional;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class ServerTimeTest {
    private static final Instant START = Instant.parse("2026-12-24T12:00:00.500Z");
    /** What really passed, and how far the PC clock is from it. */
    private long realMs;
    private long offMs;
    private final ServerTime time = new ServerTime(() -> START.plusMillis(realMs + offMs), () -> realMs * 1_000_000);

    /** An answer that takes 200 ms; its date is {@code staleMs} old. */
    private void answer(String host, long staleMs, String age) {
        answer(host, staleMs, age, 200);
    }

    private void answer(String host, long staleMs, String age, long tookMs) {
        var sent = time.now();
        realMs += tookMs;
        var made = START.plusMillis(realMs - tookMs / 2 - staleMs);
        time.answer(host, Optional.of(DateTimeFormatter.RFC_1123_DATE_TIME.format(made.atOffset(ZoneOffset.UTC))),
                Optional.ofNullable(age), sent);
        realMs += 7_000;
    }

    private void answers() {
        answer("a", 0, null);
        answer("b", 0, "0");
        answer("a", 0, null);
    }

    @Test
    void aRightClockIsNeverCalledWrong() {
        for (int i = 0; i < 20; i++) {
            answer(i % 2 == 0 ? "a" : "b", 0, null);
            if (i > 1) assertEquals(OptionalLong.of(0), time.offSeconds());
        }
    }

    @Test
    void needsThreeAnswersFromTwoHosts() {
        offMs = 12_000;
        for (int i = 0; i < 5; i++) answer("a", 0, null);
        assertEquals(OptionalLong.empty(), time.offSeconds());
        answer("b", 0, null);
        assertEquals(OptionalLong.of(10), time.offSeconds());
    }

    @Test
    void aSlowClockIsBelowZeroEvenWhenEveryAnswerIsCached() {
        offMs = -30_000;
        answers();
        assertEquals(OptionalLong.of(-29), time.offSeconds());
        for (int i = 0; i < 10; i++) answer(i % 2 == 0 ? "a" : "b", 0, "1400");
        assertEquals(OptionalLong.of(-29), time.offSeconds());
    }

    @Test
    void oneServerWithAWrongClockIsNotBelieved() {
        answer("a", -40_000, null);
        answer("b", 0, null);
        answer("a", -40_000, null);
        assertEquals(OptionalLong.of(0), time.offSeconds());
    }

    @Test
    void anOldDateDoesNotMakeThePcFast() {
        // Seen live: GitHub sent the same date for 20 seconds, without an Age.
        answer("a", 21_000, null);
        answer("a", 25_000, null);
        answer("b", 7_000, "7");
        assertEquals(OptionalLong.of(0), time.offSeconds());
        for (int i = 0; i < 20; i++) answer(i % 2 == 0 ? "a" : "b", 1_400_000, "1400");
        assertEquals(OptionalLong.empty(), time.offSeconds(), "old answers cannot tell");
    }

    @Test
    void aFastClockShowsThroughAFewSecondsInACache() {
        offMs = 60_000;
        answer("a", 0, null);
        answer("b", 0, "3");
        answer("b", 3_000, "3");
        assertEquals(OptionalLong.of(56), time.offSeconds());
    }

    @Test
    void slowDownloadsDoNotCount() {
        for (int i = 0; i < 6; i++) answer(i % 2 == 0 ? "a" : "b", 0, null, 9_000);
        assertEquals(OptionalLong.empty(), time.offSeconds());
        for (int i = 0; i < 6; i++) answer(i % 2 == 0 ? "a" : "b", 0, null, 4_900);
        assertEquals(OptionalLong.of(0), time.offSeconds());
    }

    @Test
    void startsOverAtOnceWhenTheClockWasSet() {
        offMs = 60_000;
        answers();
        assertEquals(OptionalLong.of(58), time.offSeconds());
        offMs = 0;
        assertEquals(OptionalLong.empty(), time.offSeconds(), "before the next download");
        answers();
        assertEquals(OptionalLong.of(0), time.offSeconds());
    }

    @Test
    void aClockSetDuringADownloadDoesNotCount() {
        var sent = time.now();
        offMs = 3_600_000;
        for (String host : new String[] {"a", "b", "c", "d"}) {
            time.answer(host, Optional.of("Thu, 24 Dec 2026 12:00:00 GMT"), Optional.empty(), sent);
        }
        assertEquals(OptionalLong.empty(), time.offSeconds());
    }

    @Test
    void unreadableAnswersDoNotCount() {
        for (String host : new String[] {"a", "b", "c", "d"}) {
            time.answer(host, Optional.of("yesterday"), Optional.empty(), time.now());
            time.answer(host, Optional.of("Thu, 24 Dec 2026 12:00:00 GMT"), Optional.of("soon"), time.now());
            time.answer(host, Optional.empty(), Optional.empty(), time.now());
        }
        assertEquals(OptionalLong.empty(), time.offSeconds());
    }
}
