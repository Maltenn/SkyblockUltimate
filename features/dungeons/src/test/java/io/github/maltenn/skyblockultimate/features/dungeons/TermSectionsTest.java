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

    private TermSections.Split device(int done, int total, long at) {
        return sections.progress("Me", "completed a device", done, total, at);
    }

    @Test
    void earlyDeviceWithTheSameCounterStaysInTheSection() {
        sections.greeting(0);
        assertNull(device(0, 7, 50));
        assertEquals(1, sections.number());
        assertNull(line(1, 7, 100));
        assertNull(device(1, 7, 200));
        assertEquals(1, sections.number());
        assertEquals(300, sections.elapsed(300));
        assertNull(device(2, 7, 400));
        assertEquals(new TermSections.Split(1, 1000), line(7, 7, 1000));
    }

    @Test
    void earlyDeviceWhileTheGateStandsIsNotTheNextSection() {
        sections.greeting(0);
        line(7, 7, 1000);
        assertNull(device(7, 7, 1200));
        assertEquals(2, sections.number());
        assertEquals(500, sections.elapsed(1500));
        assertNull(line(1, 8, 1600));
        assertEquals(new TermSections.Split(2, 1000), line(8, 8, 2000));
    }

    @Test
    void deviceAfterACounterResetStillShowsAMissedBoundary() {
        sections.greeting(0);
        line(5, 7, 100);
        device(1, 8, 200);
        assertEquals(2, sections.number());
        line(3, 8, 300);
        device(1, 7, 400);
        assertEquals(3, sections.number());
        assertEquals(-1, sections.elapsed(500));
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
}
