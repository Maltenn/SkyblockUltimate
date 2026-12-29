package io.github.maltenn.skyblockultimate.core.hud;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import org.junit.jupiter.api.Test;

class LevelGrowthTest {
    /** A little more of everything than for the last level of the same kind. */
    private static void more(LevelGrowth less, LevelGrowth more, String what) {
        assertTrue(more.heat() > less.heat(), what);
        assertTrue(more.size() > less.size(), what);
        assertTrue(more.pixels() >= less.pixels(), what);
        assertTrue(more.rings() > less.rings(), what);
        assertTrue(more.light() > less.light(), what);
        assertTrue(more.length() > less.length(), what);
    }

    @Test
    void everyLevelIsMoreThanTheOneBeforeAndTensStandOut() {
        for (int top : new int[] {0, 25, 50, 57, 60}) {
            LevelGrowth plain = null;
            LevelGrowth ten = null;
            for (int level = 1; level < (top == 0 ? 100 : top); level++) {
                var now = LevelGrowth.of(level, top);
                String what = level + " of " + top;
                assertFalse(now.peak(), what);
                if (level % 10 == 0) {
                    more(plain, now, what);
                    if (ten != null) more(ten, now, what);
                    var next = LevelGrowth.of(level + 1, top);
                    if (!next.peak()) assertTrue(now.size() > next.size() && now.length() > next.length(), what);
                    ten = now;
                } else {
                    if (plain != null) more(plain, now, what);
                    plain = now;
                }
            }
        }
    }

    @Test
    void theHighestIsMoreThanAnythingBefore() {
        for (int top : new int[] {25, 50, 57, 60}) {
            var peak = LevelGrowth.of(top, top);
            assertTrue(peak.peak());
            assertEquals(LevelGrowth.PEAK_MS, peak.length());
            for (int level = 1; level < top; level++) {
                more(LevelGrowth.of(level, top), peak, level + " of " + top);
            }
        }
    }

    @Test
    void withoutAKnownHighestItGoesOnAndNeverEnds() {
        assertEquals(2, LevelGrowth.of(300, 0).step());
        assertEquals(1, LevelGrowth.of(310, 0).step());
        more(LevelGrowth.of(290, 0), LevelGrowth.of(300, 0), "a hundred");
        assertTrue(LevelGrowth.of(300, 0).size() > LevelGrowth.of(390, 0).size());
        for (int level : new int[] {0, 1, 60, 500, 100_000}) {
            assertFalse(LevelGrowth.of(level, 0).peak());
            assertTrue(LevelGrowth.of(level, 0).length() < LevelGrowth.PEAK_MS);
        }
        assertEquals(0, LevelGrowth.of(0, 60).heat());
        assertFalse(LevelGrowth.of(61, 60).peak(), "a highest that was raised is no highest");
    }

    @Test
    void whatFliesStaysOnTheBoxesSideOfTheCrosshair() {
        Rect middle = new Rect(480 - 15, 270 - 15, 30, 30);
        for (Rect box : new Rect[] {new Rect(450, 420, 60, 30), new Rect(450, 10, 60, 30), new Rect(20, 250, 60, 30),
                new Rect(850, 250, 60, 30)}) {
            Rect room = MomentPlace.around(960, 540, box);
            assertFalse(room.intersects(middle), box.toString());
            assertTrue(room.contains(box.centerX(), box.centerY()), box.toString());
        }
    }

    @Test
    void theFinaleGathersLandsAndLeaves() {
        var before = MomentMotion.peak(800, false);
        assertEquals(0, before.box());
        assertTrue(before.lit() > 0.9f);
        assertEquals(1, MomentMotion.peak(MomentMotion.PEAK_AT, false).box());
        assertEquals(1, MomentMotion.peak(MomentMotion.PEAK_AT, false).flash());
        assertEquals(0, MomentMotion.peak(LevelGrowth.PEAK_MS, false).alpha());
        assertEquals(MomentMotion.peak(0, true), MomentMotion.peak(3000, true));
        assertEquals(1, MomentMotion.peak(0, true).box());
    }
}
