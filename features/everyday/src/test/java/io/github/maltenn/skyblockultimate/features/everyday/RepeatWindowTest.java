package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.RepeatWindow.Outcome.HIDE_BLANK;
import static io.github.maltenn.skyblockultimate.features.everyday.RepeatWindow.Outcome.HIDE_REPEAT;
import static io.github.maltenn.skyblockultimate.features.everyday.RepeatWindow.Outcome.SHOW;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

class RepeatWindowTest {
    private final RepeatWindow window = new RepeatWindow();
    private final RepeatWindow.Rules defaults = new RepeatWindow.Rules(10, false, false, true, 3, 0);
    private final RepeatWindow.Rules strict = new RepeatWindow.Rules(10, true, true, true, 3, 3);

    private RepeatWindow.Outcome at(long seconds, String line) {
        return window.offer(line, true, TimeUnit.SECONDS.toNanos(seconds), defaults);
    }

    @Test
    void expiresAfterLastSighting() {
        assertEquals(SHOW, at(0, "alpha"));
        assertEquals(SHOW, at(1, "beta"));
        assertEquals(HIDE_REPEAT, at(10, "alpha"));
        assertEquals(SHOW, at(20, "beta"));
        assertEquals(SHOW, at(21, "alpha"));
        assertEquals(1, window.copies());
        assertEquals(0, window.hiddenCount());
    }

    @Test
    void aBlockKeepsItsClosingEdge() {
        assertEquals(SHOW, at(0, "▬".repeat(64)));
        assertEquals(SHOW, at(0, "  REWARDS"));
        assertEquals(SHOW, at(0, "▬".repeat(64)));
    }

    @Test
    void alternatingSpamRenewsBothWindows() {
        assertEquals(SHOW, at(0, "alpha"));
        assertEquals(SHOW, at(3, "beta"));
        assertEquals(HIDE_REPEAT, at(6, "alpha"));
        assertEquals(HIDE_REPEAT, at(9, "beta"));
        assertEquals(HIDE_REPEAT, at(12, "alpha"));
        assertEquals(2, window.hiddenCount());
        assertFalse(window.burst());
    }

    @Test
    void countsShownAndHiddenCopiesAndFiresOncePerWindow() {
        assertEquals(SHOW, at(0, "alpha"));
        assertEquals(SHOW, at(0, "alpha"));
        assertEquals(0, window.hiddenCount());
        assertFalse(window.burst());
        assertEquals(HIDE_REPEAT, window.offer("alpha", true, 1, strict));
        assertEquals(3, window.copies());
        assertEquals(1, window.hiddenCount());
        assertTrue(window.burst());
        assertEquals(HIDE_REPEAT, window.offer("alpha", true, 2, strict));
        assertFalse(window.burst());
        for (int i = 1; i <= 3; i++) {
            window.offer("alpha", true, TimeUnit.SECONDS.toNanos(11) + i, strict);
            assertEquals(i == 3, window.burst());
        }
    }

    @Test
    void exemptionsNeverSeedTheWindow() {
        assertEquals(SHOW, at(0, "   "));
        assertEquals(HIDE_BLANK, window.offer("   ", true, 1, strict));
        for (int i = 0; i < 2; i++) {
            assertEquals(SHOW, window.offer("prompt", false, 2, strict));
            assertEquals(SHOW, window.offer("ok", true, 2, strict));
            assertEquals(0, window.copies());
        }
        assertEquals(SHOW, window.offer("prompt", true, 3, strict));
        assertEquals(SHOW, window.offer("prompt", false, 4, strict));
        assertEquals(HIDE_REPEAT, window.offer("prompt", true, 5, strict));
    }

    @Test
    void evictsLeastRecentlyUsedAfter64DistinctLines() {
        for (int i = 0; i < 64; i++) assertEquals(SHOW, at(0, "line" + i));
        assertEquals(HIDE_REPEAT, at(1, "line0"));
        assertEquals(SHOW, at(1, "line64"));
        assertEquals(HIDE_REPEAT, at(1, "line0"));
        assertEquals(SHOW, at(1, "line1"));
    }
}
