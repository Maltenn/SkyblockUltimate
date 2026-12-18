package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class ServerAgeTest {
    @Test void bounds() {
        var old = new ServerAge.Reading(500, 0);
        assertEquals(ServerAge.UNKNOWN, ServerAge.compare(null, old));
        assertEquals(ServerAge.UNKNOWN, ServerAge.compare(old, null));
        assertEquals(ServerAge.RESTARTED, ServerAge.compare(old, new ServerAge.Reading(499, 10000)));
        for (long ticks : new long[]{500, 510, 700, 904})
            assertEquals(ServerAge.SAME, ServerAge.compare(old, new ServerAge.Reading(ticks, 10000)));
        assertEquals(ServerAge.RESTARTED, ServerAge.compare(old, new ServerAge.Reading(905, 10000)));
    }
}
