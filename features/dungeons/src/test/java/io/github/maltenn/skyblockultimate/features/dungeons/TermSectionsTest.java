package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class TermSectionsTest {
    private final TermSections sections = new TermSections();

    private TermSections.Split line(int done, int total, long at) {
        if (!sections.progress("Me", "activated a terminal", done, total)) return null;
        return sections.finishIfReady(at);
    }

    @Test
    void repeatedDeviceLeavesTimerAndCountsAlone() {
        sections.greeting(0);
        line(1, 7, 100);
        assertFalse(sections.progress("Me", "completed a device", 1, 7));
        assertEquals(1, sections.number());
        assertEquals(200, sections.elapsed(200));
        line(1, 7, 210);
        assertEquals(1, sections.mine("me"));
        assertTrue(sections.progress("Me", "completed a device", 2, 7));
        assertEquals(1, sections.number());
        assertEquals(300, sections.elapsed(300));
    }

    @Test
    void fourSections() {
        sections.greeting(0);
        int n = 0;
        for (int total : new int[]{7, 8, 7, 7}) {
            assertEquals(++n, sections.number());
            assertNull(line(1, total, n * 1000 - 500));
            assertNull(line(total, total, n * 1000 - 100));
            assertEquals(n, sections.number());
            if (n < 4) sections.gateDestroyed();
            var split = n == 4 ? sections.coreOpened(4000) : sections.finishIfReady(n * 1000);
            assertEquals(new TermSections.Split(n, 1000), split);
        }
        assertTrue(sections.ended());
        assertEquals(8, sections.mine("me"));
        assertEquals(0, sections.mine("other"));
    }

    @Test
    void lowerCountRecoversMissedBoundary() {
        sections.greeting(0);
        line(6, 7, 100);
        line(6, 8, 150);
        line(7, 8, 180);
        assertEquals(1, sections.number());
        assertEquals(1, sections.mine("me"));
        line(1, 8, 200);
        assertEquals(2, sections.number());
        assertFalse(sections.timed());
        assertEquals(0, sections.elapsed(200));
        line(6, 8, 300);
        line(2, 7, 400);
        line(2, 7, 500);
        assertEquals(3, sections.number());
        assertEquals(0, sections.elapsed(600));
    }

    @Test
    void lateJoinBeforeKnownBoundary() {
        line(7, 7, 100);
        sections.gateDestroyed();
        assertNull(sections.finishIfReady(100));
        line(1, 8, 200);
        sections.gateDestroyed();
        assertEquals(new TermSections.Split(2, 500), line(8, 8, 600));
    }

    @Test
    void joinDuringSecond() {
        line(4, 8, 100);
        assertEquals(2, sections.number());
        sections.gateDestroyed();
        assertNull(line(8, 8, 200));
        assertEquals(0, sections.elapsed(190));
        sections.gateDestroyed();
        assertEquals(new TermSections.Split(3, 500), line(7, 7, 700));
    }

    @Test
    void lowerCountOfTheSameSizeIsTheLastSection() {
        sections.greeting(0);
        line(6, 7, 100);
        line(4, 8, 200);
        line(3, 7, 300);
        assertEquals(3, sections.number());
        line(1, 7, 400);
        assertEquals(4, sections.number());
        assertEquals(4, sections.mine("me"));
        assertNull(line(1, 7, 500));
        assertEquals(4, sections.number());
    }

    @Test
    void sameSizeAfterMissingAWholeSectionStaysUnknown() {
        sections.greeting(0);
        line(6, 7, 100);
        line(1, 7, 200);
        assertEquals(0, sections.number());
        assertFalse(sections.timed());
        line(3, 7, 300);
        line(1, 7, 400);
        assertEquals(4, sections.number());
    }
}
