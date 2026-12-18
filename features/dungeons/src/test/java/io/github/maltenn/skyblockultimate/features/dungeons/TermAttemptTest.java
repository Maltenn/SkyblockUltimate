package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class TermAttemptTest {
    private final TermAttempt attempt = new TermAttempt();

    private long finish(long now) {
        return attempt.finish("Me", "ME", "activated a terminal", now)
                .map(TermAttempt.Finish::millis).orElse(-1L);
    }

    @Test
    void confirmationBeforeCloseOnlyCountsOnce() {
        attempt.open(TermKind.ORDER, 100);
        assertTrue(attempt.finish("", "Me", "activated a terminal", 300).isEmpty());
        assertTrue(attempt.finish("Me", "You", "activated a terminal", 400).isEmpty());
        assertTrue(attempt.finish("Me", "Me", "activated a lever", 500).isEmpty());
        assertTrue(attempt.finish("Me", "Me", "completed a device", 600).isEmpty());
        assertEquals(600, finish(700));
        attempt.close(800);
        assertEquals(-1, finish(900));
    }

    @Test
    void closeBeforeConfirmation() {
        attempt.open(TermKind.ORDER, 0);
        attempt.close(600);
        assertEquals(600, finish(2100));
        attempt.open(TermKind.ORDER, 3000);
        attempt.close(3600);
        assertEquals(-1, finish(5101));
    }

    @Test
    void reopen() {
        attempt.open(TermKind.COLOR, 0);
        attempt.close(1000);
        assertFalse(attempt.open(TermKind.COLOR, 1400));
        assertEquals(2000, finish(2000));
        attempt.open(TermKind.COLOR, 3000);
        attempt.close(4000);
        assertTrue(attempt.open(TermKind.COLOR, 4700));
        assertEquals(500, finish(5200));
        attempt.open(TermKind.COLOR, 6000);
        attempt.close(6500);
        assertTrue(attempt.open(TermKind.PANES, 6600));
    }
}
