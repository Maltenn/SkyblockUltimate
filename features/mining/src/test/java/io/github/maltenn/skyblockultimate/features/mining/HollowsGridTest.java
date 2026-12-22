package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class HollowsGridTest {
    @Test void boundedAndReversible() {
        assertEquals(0, HollowsGrid.cell(-50));
        assertEquals(0, HollowsGrid.cell(202));
        assertEquals(16, HollowsGrid.cell(513));
        assertEquals(31, HollowsGrid.cell(823.9));
        assertEquals(31, HollowsGrid.cell(824));
        assertEquals(31, HollowsGrid.cell(1000));
        for (int i = 0; i < 32; i++) assertEquals(i, HollowsGrid.cell(HollowsGrid.centre(i)));
    }

    @Test void countsUniqueSamplesAndFloors() {
        var grid = new HollowsGrid();
        assertEquals(0, grid.percent());
        for (int i = 0; i < 11; i++) {
            grid.mark(i);
            grid.mark(i);
            assertEquals(i == 10 ? 1 : 0, grid.percent());
        }
        assertEquals(11, grid.count());
    }
}
