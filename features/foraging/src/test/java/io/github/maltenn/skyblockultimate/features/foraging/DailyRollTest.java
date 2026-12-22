package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class DailyRollTest {
    private static final Instant NEXT = SkyblockCalendar.startOfDay(101);
    private static final DailyRoll TODAY = new DailyRoll("sweep", "+10 Sweep", 100, false, false);

    @Test void statesAndLabels() {
        var off = new DailyRoll("unknown", "", -1, true, false);
        var locked = new DailyRoll("unknown", "", -1, false, true);
        assertEquals("unknown", DailyRoll.EMPTY.state(NEXT));
        assertEquals("off", off.state(NEXT));
        assertEquals("locked", locked.state(NEXT));
        assertEquals("active", TODAY.state(NEXT.minusSeconds(1)));
        assertEquals("stale", TODAY.state(NEXT));
        for (var roll : List.of(TODAY, off, locked, DailyRoll.EMPTY,
                new DailyRoll("unknown", "a|b 30%", 123, false, false)))
            assertEquals(roll, DailyRoll.restore(roll.save()));
        assertEquals(DailyRoll.EMPTY, DailyRoll.restore(null));
        for (String bad : List.of("", "1|sweep", "x|fig|false|true|abc", "1|bad|false|false|abc",
                "1|fig|true|true|abc", "1|fig|false|bad|abc", "1|fig|false|false|"))
            assertEquals(DailyRoll.EMPTY, DailyRoll.restore(bad));
    }

    @Test void earlyChatBeatsMenu() {
        assertEquals(100, DailyRoll.chatDay(NEXT.minusSeconds(90).minusNanos(1)));
        assertEquals(101, DailyRoll.chatDay(NEXT.minusSeconds(90)));
        assertEquals(101, DailyRoll.chatDay(NEXT));
        var early = new DailyRoll("fig", "+50 Fig Fortune", 101, false, false);
        assertEquals("unknown", early.state(NEXT.minusSeconds(91)));
        assertEquals("active", early.state(NEXT.minusSeconds(90)));
        assertEquals(early, early.menu(TODAY));
        assertEquals(early, TODAY.menu(early));
    }
}
