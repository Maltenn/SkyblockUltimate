package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class TermSectionsTest {
    private final TermSections sections = new TermSections();

    private TermSections.Split line(int done, int total, long at) {
        return sections.progress("Me", "activated a terminal", done, total, at);
    }

    @Test
    void fourSections() {
        sections.greeting(0);
        int n = 0;
        for (int total : new int[]{7, 8, 7, 7}) {
            assertEquals(++n, sections.number());
            assertNull(line(1, total, n * 1000 - 500));
            assertEquals(new TermSections.Split(n, 1000), line(total, total, n * 1000));
        }
        assertTrue(sections.ended());
        assertEquals(8, sections.mine("me"));
        assertEquals(0, sections.mine("other"));
    }

    @Test
    void missingBoundary() {
        sections.greeting(0);
        line(6, 7, 100);
        line(1, 8, 200);
        assertEquals(2, sections.number());
        assertEquals(-1, line(8, 8, 300).millis());
        line(2, 7, 400);
        line(2, 7, 500);
        assertEquals(4, sections.number());
        assertEquals(-1, sections.elapsed(600));
    }

    @Test
    void lateJoinBeforeKnownBoundary() {
        line(7, 7, 100);
        line(1, 8, 200);
        assertEquals(new TermSections.Split(2, 500), line(8, 8, 600));
    }

    @Test
    void joinDuringSecond() {
        line(4, 8, 100);
        assertEquals(2, sections.number());
        assertEquals(-1, line(8, 8, 200).millis());
        assertEquals(new TermSections.Split(3, 500), line(7, 7, 700));
    }

    private TermSections.Split device(int done, int total, long at) {
        return sections.progress("Me", "completed a device", done, total, at);
    }

    @Test
    void earlyDeviceRepeatsTheCounter() {
        sections.greeting(0);
        assertNull(device(0, 7, 50));
        line(1, 7, 100);
        assertNull(device(1, 7, 200));
        assertEquals(1, sections.number());
        assertEquals(200, sections.elapsed(200));
        assertEquals(new TermSections.Split(1, 700), line(7, 7, 700));
        assertNull(device(7, 7, 750));
        assertEquals(2, sections.number());
        assertEquals(new TermSections.Split(2, 300), line(8, 8, 1000));
        assertNull(device(8, 8, 1050));
        assertEquals(3, sections.number());
        assertEquals(500, sections.elapsed(1500));
    }

    @Test
    void deviceStillShowsAMissedBoundary() {
        sections.greeting(0);
        line(1, 7, 100);
        device(1, 8, 200);
        assertEquals(2, sections.number());
        line(3, 8, 300);
        device(3, 7, 400);
        assertEquals(3, sections.number());
        line(4, 7, 500);
        device(1, 7, 600);
        assertEquals(4, sections.number());
    }
}
