package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;

class PillarWatchTest {
    private final PillarWatch watch = new PillarWatch();
    private final Vec3 origin = new Vec3(0, 0, 0);
    private final Instant start = Instant.EPOCH;

    private PillarWatch.Pillar read(String text, int x, long millis, Vec3 boss) {
        return watch.update(List.of(new NameTag(1, text, origin.add(x, 0, 0))), Optional.ofNullable(boss),
                Optional.of(origin), start.plusMillis(millis)).active().getFirst();
    }

    @Test
    void plainText() {
        var pattern = PillarWatch.PILLAR;
        for (String tag : pattern.examples()) assertTrue(pattern.compiled().matcher(tag).matches());
        for (String tag : List.of("03:59", "12 Hits", "ASHEN ♨8")) {
            assertFalse(pattern.compiled().matcher(tag).matches());
        }
    }

    @Test
    void repeatedTagsAndClicksDoNotRestartSeconds() {
        assertEquals(7, read("7s 8 hits", 1, 0, null).seconds());
        assertEquals(6.7, read("7s 8 hits", 1, 300, null).seconds());
        assertEquals(6.5, read("7s 7 hits", 1, 500, null).seconds());
        assertEquals(6, watch.tick(start.plusMillis(1200)).active().getFirst().seconds());
        assertFalse(read("3s 8 hits", 1, 1300, null).behind());
        assertTrue(watch.tick(start.plusMillis(1700)).active().getFirst().behind());
        assertFalse(read("3s 2 hits", 1, 1800, null).behind());
    }

    @Test
    void distanceEstimate() {
        Vec3 boss = origin.add(30, 0, 0);
        assertTrue(read("7s 8 hits", 46, 0, boss).own());
        assertFalse(read("7s 8 hits", 1, 100, null).own());
        assertTrue(read("3s 2 hits", 30, 4000, null).own());
        assertFalse(read("3s 2 hits", 30, 4001, null).own());
        assertTrue(read("3s 2 hits", 8, 4100, null).own());
        assertFalse(read("3s 2 hits", 9, 4200, null).own());
    }

    @Test
    void eachOutcomeOnce() {
        for (String text : List.of("1s 1 hit", "4s 3 hits", "1s 0 hits")) {
            read("3s 2 hits", 1, 0, null);
            var last = List.of(new NameTag(1, text, origin));
            var result = watch.update(last, Optional.empty(), Optional.of(origin), start);
            if (text.contains("0 hits")) {
                assertTrue(result.ended().getFirst().broken());
                assertTrue(watch.update(last, Optional.empty(), Optional.of(origin), start).ended().isEmpty());
            } else {
                assertTrue(result.ended().isEmpty());
                var end = watch.update(List.of(), Optional.empty(), Optional.empty(), start);
                assertEquals(text.startsWith("4"), end.ended().getFirst().broken());
            }
            assertTrue(watch.update(List.of(), Optional.empty(), Optional.empty(), start).ended().isEmpty());
        }
    }

    @Test
    void cappedAndExpiresWithoutReads() {
        List<NameTag> tags = new ArrayList<>();
        for (int i = 0; i < 15; i++) tags.add(new NameTag(i, "2s 1 hit", origin));
        assertEquals(8, watch.update(tags, Optional.empty(), Optional.of(origin), start).active().size());
        assertEquals(8, watch.tick(start.plusMillis(1999)).active().size());
        var timeout = watch.tick(start.plusSeconds(2));
        assertEquals(8, timeout.ended().size());
        assertFalse(timeout.ended().getFirst().broken());
        assertTrue(watch.tick(start.plusSeconds(3)).ended().isEmpty());
    }
}
