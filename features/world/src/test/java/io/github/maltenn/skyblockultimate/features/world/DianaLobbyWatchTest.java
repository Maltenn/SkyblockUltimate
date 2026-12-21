package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.features.world.DianaLobbyWatch.*;
import java.util.*;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class DianaLobbyWatchTest {
    private final DianaLobbyWatch watch = new DianaLobbyWatch();
    private final Rules rules = new Rules(4, 60, 180);

    private Snapshot read(long ms, String... names) {
        return watch.update(ms, List.of(names), "Me", null, Optional::of, rules);
    }

    @Test
    void baselineFlickerAndReturns() {
        read(0);
        read(10000, "a");
        assertEquals(0, read(14999, "a", "b", "c", "d").recent().size());
        assertEquals(4, read(15000).players());
        assertEquals(4, read(16000, "e").players());
        assertEquals(4, read(17000, "A", "B", "C", "D").players());
        assertEquals(4, read(18000, "e").players());
        assertEquals(1, read(19000, "e").players());
        var back = read(20000, "Me", "a", "E", "e");
        assertEquals(List.of("e"), back.recent());
        assertEquals(2, back.strangers());
        assertEquals(3, back.players());
    }

    @Test
    void exactEdgeCooldownAndRearm() {
        read(0, "Me");
        assertFalse(read(5000, "a", "b", "c").fire());
        var edge = read(65000, "a", "b", "c", "d");
        assertTrue(edge.fire());
        assertEquals(60, edge.seconds());
        assertFalse(read(66000, "d", "e", "f", "g").fire());
        assertFalse(read(244999, "h", "i", "j").fire());
        assertTrue(read(245000, "h", "i", "j", "k").fire());
    }

    @Test
    void continuousTrafficAtHalfDoesNotRearm() {
        read(0, "Me");
        assertTrue(read(5000, "a", "b", "c", "d").fire());
        for (int i = 1; i <= 5; i++)
            assertFalse(read(5000 + i * 50000, "a" + i, "b" + i, "c" + i, "d" + i).fire());
    }

    @Test
    void splitAndBackwardClock() {
        read(0, "Me");
        read(5000, "a", "b");
        assertEquals(2, read(65001, "c", "d").recent().size());
        assertFalse(read(64000, "c", "d", "e", "f").fire());
        assertFalse(read(66000, "c", "d", "e", "f").fire());
    }

    @Test
    void pendingResolutionTimeoutAndPartyChanges() {
        read(0, "Me");
        var ids = new HashMap<String, String>();
        ids.put("a", "1");
        ids.put("b", "2");
        ids.put("c", "3");
        ids.put("d", "4");
        var rows = List.of("Me", "a", "b", "c", "d", "late", "unknown");
        var party = Set.of("4", "5");
        var s = watch.update(5000, rows, "Me", party, n -> Optional.ofNullable(ids.get(n)), rules);
        assertFalse(s.fire());
        assertEquals(3, s.strangers());
        ids.put("late", "5");
        assertFalse(watch.update(7999, null, "Me", party, n -> Optional.ofNullable(ids.get(n)), rules).fire());
        assertTrue(watch.update(8000, null, "Me", party, n -> Optional.empty(), rules).fire());
        var changed = watch.update(9000, null, "Me", Set.of("1", "4", "5"), n -> Optional.empty(), rules);
        assertEquals(List.of("unknown", "c", "b"), changed.recent());
    }

    @Test
    void bounded() {
        var names = IntStream.range(0, 201).mapToObj(i -> "p" + i).toArray(String[]::new);
        assertEquals(200, read(0, names).players());
        assertEquals(0, read(5000, names).recent().size());
    }
}
