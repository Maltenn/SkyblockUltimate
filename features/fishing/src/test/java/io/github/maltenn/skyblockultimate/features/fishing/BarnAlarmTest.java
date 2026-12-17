package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class BarnAlarmTest {
    private final BarnAlarm alarm = new BarnAlarm();
    private final BarnCycle cycle = new BarnCycle();
    private BarnAlarm.Limits limits = new BarnAlarm.Limits(3, 5, 30, 10, true, true, true, true, true);

    private List<String> check(int count, long time, long first, long left) {
        cycle.update(Collections.nCopies(count, BarnCycleTest.creature(true, first, left)),
                List.of(), Instant.EPOCH.plusSeconds(time));
        return alarm.check(cycle, limits, false).stream().map(BarnAlarm.Alarm::kind).toList();
    }

    @Test
    void risingEdgesAndDoubleHook() {
        assertEquals(List.of("near_cap"), check(2, 0, 0, 50));
        assertTrue(check(2, 1, 0, 49).isEmpty());
        assertEquals(List.of("cap"), check(4, 2, 0, 48));
        assertEquals(List.of("total"), check(5, 3, 0, 47));
        assertTrue(check(5, 4, 0, 46).isEmpty());
        assertTrue(check(2, 5, 0, 45).isEmpty());
        check(1, 6, 0, 44);
        assertEquals(List.of("cap"), check(3, 7, 0, 43));
    }

    @Test
    void cycleAndCreatureWarnings() {
        assertEquals(List.of("time"), check(1, 30, 0, 20));
        assertEquals(List.of("despawn"), check(1, 40, 0, 10));
        assertTrue(check(1, 41, 0, 9).isEmpty());
        assertEquals(List.of("despawn"), check(1, 42, 1, 9));
        check(0, 43, 0, 0);
        check(0, 46, 0, 0);
        assertEquals(List.of("time"), check(1, 80, 50, 20));
    }

    @Test
    void switchesZeroAndTitleGap() {
        limits = new BarnAlarm.Limits(3, 5, 30, 10, false, false, false, false, false);
        assertTrue(check(2, 31, 0, 5).isEmpty());
        assertTrue(check(5, 32, 0, 4).isEmpty());
        limits = new BarnAlarm.Limits(3, 0, 30, 10, false, false, false, true, false);
        assertTrue(check(5, 33, 0, 3).isEmpty());
        assertTrue(alarm.allowTitle(Instant.EPOCH));
        assertFalse(alarm.allowTitle(Instant.EPOCH.plusMillis(1999)));
        assertTrue(alarm.allowTitle(Instant.EPOCH.plusSeconds(2)));
    }
}
