package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import java.time.Duration;
import java.time.Instant;

class ReadySessionTest {
    private final ReadySession session = new ReadySession(Duration.ofMinutes(1));

    @Test
    void boundaries() {
        var t = Instant.EPOCH;
        assertTrue(session.cast(t, "hub", "", "a"));
        assertFalse(session.cast(t.plusSeconds(60), "hub", "", "a"));
        t = t.plusSeconds(121);
        assertTrue(session.cast(t, "hub", "", "a"));
        assertTrue(session.cast(t, "dynamic", "", "a"));
        assertTrue(session.cast(t, "dynamic", "", "b"));
        assertTrue(session.cast(t, "dynamic", "pond", "b"));
        session.reset();
        assertTrue(session.cast(t, "dynamic", "pond", "b"));
    }

    @Test
    void warningLimits() {
        for (var issue : Issue.values()) {
            assertTrue(session.shouldWarn(issue, "a"));
            assertFalse(session.shouldWarn(issue, "a"));
            assertEquals(issue == Issue.ARMOR || issue == Issue.BAIT_SACK, session.shouldWarn(issue, "b"));
        }
        assertFalse(session.toolWarned("one"));
        assertTrue(session.toolWarned("one"));
        assertFalse(session.toolWarned("two"));
        session.reset();
        assertFalse(session.toolWarned("one"));
    }
}
