package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import java.time.Instant;

class CopilotSteadyTest {
    private long now;
    private final CopilotSteady steady = new CopilotSteady(() -> Instant.ofEpochMilli(now));
    private final CopilotRules.Rule high = CopilotRules.RULES.getFirst(), low = CopilotRules.RULES.getLast();

    @Test void fleeting() {
        assertNull(steady.update(high, false));
        now = 399;
        assertNull(steady.update(high, false));
        assertNull(steady.update(null, false));
        now = 500;
        assertNull(steady.update(low, false));
    }

    private void show() {
        steady.update(high, false);
        now = 400;
        assertSame(high, steady.update(high, false));
    }

    @Test void drop() {
        show();
        steady.update(low, true);
        now = 2399;
        assertSame(high, steady.update(low, true));
        now++;
        assertSame(low, steady.update(low, true));
    }

    @Test void expired() {
        show();
        steady.update(low, false);
        now = 800;
        assertSame(low, steady.update(low, false));
        assertNull(steady.update(null, false));
    }
}
