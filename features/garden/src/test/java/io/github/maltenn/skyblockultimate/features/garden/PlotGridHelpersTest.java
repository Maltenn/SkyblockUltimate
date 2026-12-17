package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.features.garden.PlotGrid.Cell;
import org.junit.jupiter.api.Test;

class PlotGridHelpersTest {
    @Test
    void tableOrderAndGeometry() {
        var grid = new PlotGrid();
        var cells = PlotGrid.cells();
        assertEquals(24, cells.size());
        int last = -1;
        for (Cell cell : cells) {
            int index = cell.row() * 5 + cell.col();
            assertTrue(index > last);
            last = index;
            String n = PlotGrid.number(cell).orElseThrow();
            assertEquals(cell, grid.cell(n).orElseThrow());
            assertEquals(grid.box(n, 66, 12), PlotGrid.bounds(cell, 66, 12));
        }
        assertEquals("21", PlotGrid.number(cells.getFirst()).orElseThrow());
        assertFalse(cells.contains(new Cell(2, 2)));
        assertTrue(PlotGrid.number(new Cell(2, 2)).isEmpty());
        assertTrue(PlotGrid.number(new Cell(-1, 2)).isEmpty());
        assertTrue(PlotGrid.number(new Cell(0, 5)).isEmpty());
        assertTrue(PlotGrid.locate(0, 0).isEmpty());
        assertTrue(PlotGrid.locate(240, 0).isEmpty());
        assertTrue(PlotGrid.locate(0, -240.1).isEmpty());
    }
}
