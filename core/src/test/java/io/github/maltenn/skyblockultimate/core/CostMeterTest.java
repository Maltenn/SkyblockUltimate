package io.github.maltenn.skyblockultimate.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import io.github.maltenn.skyblockultimate.api.Id;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class CostMeterTest {
    private static final Id OUTER = Id.of("test.outer");
    private static final Id INNER = Id.of("test.inner");
    private long now;

    @AfterEach
    void stop() {
        CostMeter.stop();
    }

    @Test
    void chargesEachOwnerForItsOwnPart() {
        CostMeter meter = CostMeter.start(new CostMeter(() -> now, () -> now * 10));
        now += 100; // nobody's
        Id before = CostMeter.enter(OUTER);
        now += 5;
        Id outer = CostMeter.enter(INNER);
        now += 7;
        CostMeter.leave(outer);
        now += 2;
        CostMeter.leave(before);
        now += 100;
        assertEquals(List.of(new CostMeter.Cost(OUTER, 1, 7, 70), new CostMeter.Cost(INNER, 1, 7, 70)),
                meter.costs("").stream().sorted((a, b) -> b.owner().compareTo(a.owner())).toList());
    }

    @Test
    void keepsKindsOfWorkApart() {
        CostMeter meter = CostMeter.start(new CostMeter(() -> now, () -> 0));
        meter.work("tick");
        CostMeter.leave(CostMeter.enter(OUTER));
        assertEquals(1, meter.costs("tick").size());
        assertEquals(List.of(), meter.costs(""));
    }

    @Test
    void doesNothingWhenOff() {
        assertNull(CostMeter.enter(OUTER));
        CostMeter.leave(null);
    }
}
