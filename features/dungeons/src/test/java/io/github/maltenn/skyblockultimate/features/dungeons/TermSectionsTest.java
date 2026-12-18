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
}
