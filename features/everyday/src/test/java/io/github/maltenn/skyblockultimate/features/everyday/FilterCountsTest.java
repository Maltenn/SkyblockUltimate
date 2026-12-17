package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FilterCountsTest {
    @Test
    void batchesChangesAndBoundsLastLine() {
        var counts = new FilterCounts();
        assertFalse(counts.takeDirty());
        counts.hide("ads", "Someone: selling");
        counts.hide("warping", "Warping...");
        counts.hide("ads", "a".repeat(145));
        assertEquals(3, counts.total());
        assertEquals(2, counts.hidden("ads"));
        assertEquals(1, counts.hidden("warping"));
        assertEquals(0, counts.hidden("heals"));
        assertEquals("ads", counts.lastCategory());
        assertEquals("a".repeat(120), counts.lastLine());
        assertTrue(counts.takeDirty());
        assertFalse(counts.takeDirty());
        counts.hide("blank_lines", "");
        assertEquals("", counts.lastLine());
        assertTrue(counts.takeDirty());
    }
}
