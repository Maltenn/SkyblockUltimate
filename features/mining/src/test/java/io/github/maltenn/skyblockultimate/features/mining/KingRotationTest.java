package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;

class KingRotationTest {
    @Test
    void monthBoundary() {
        assertEquals("Brammor", KingRotation.kingOn(1));
        assertEquals("Grandan", KingRotation.kingOn(7));
        assertEquals("Brammor", KingRotation.kingOn(8));
        var slots = KingRotation.upcoming(SkyblockCalendar.startOfDay(30).plusSeconds(123), 3);
        assertEquals(List.of("Emkam", "Grandan", "Brammor"), slots.stream().map(KingRotation.Slot::king).toList());
        for (int i = 0; i < slots.size(); i++) {
            var slot = slots.get(i);
            assertEquals(KingRotation.kingOn(30 + i), slot.king());
            assertEquals(SkyblockCalendar.startOfDay(30 + i), slot.start());
            assertEquals(slot.start().plusSeconds(1200), slot.end());
        }
    }

    @Test
    void missingAfterLongGap() {
        var met = new HashSet<>(KingRotation.KINGS);
        var now = SkyblockCalendar.startOfDay(25);
        assertTrue(KingRotation.nextMissing(now, met).isEmpty());
        met.remove("Redros");
        assertEquals(now.plusSeconds(9 * 1200), KingRotation.nextMissing(now, met).orElseThrow().start());
    }
}
