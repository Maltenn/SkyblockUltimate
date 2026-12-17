package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.Box;
import org.junit.jupiter.api.Test;

class PlotGridTest {
    private final PlotGrid grid = new PlotGrid();

    @Test
    void roundTripAndEdges() {
        String[] numbers = "21 13 9 14 22 15 5 1 6 16 10 2 B 3 11 17 7 4 8 18 23 19 12 20 24".split(" ");
        for (int i = 0; i < numbers.length; i++) {
            if (i == 12) continue;
            String plot = numbers[i];
            assertEquals(new PlotGrid.Cell(i % 5, i / 5), grid.cell(plot).orElseThrow());
            Vec3 p = grid.centre(plot, 66);
            assertEquals(plot, grid.plotAt(p.x(), p.z()).orElseThrow());
        }
        assertTrue(grid.plotAt(0, 0).isEmpty());
        assertTrue(grid.plotAt(-241, 0).isEmpty());
        assertTrue(grid.plotAt(0, 240).isEmpty());
        assertEquals("1", grid.plotAt(-48, -96).orElseThrow());
        assertEquals("5", grid.plotAt(Math.nextDown(-48.0), -96).orElseThrow());
        assertEquals(new Vec3(0, 66, -96), grid.centre("1", 66));
        assertEquals(new Vec3(192, 68, 192), grid.centre("24", 68));
        assertEquals(new Box(new Vec3(-48, 66, -144), new Vec3(48, 78, -48)), grid.box("1", 66, 12));
        assertEquals(new Box(new Vec3(144, 66, 144), new Vec3(240, 78, 240)), grid.box("24", 66, 12));
    }

    @Test
    void learnsOnlyInside() {
        grid.learn("1", 49, 0);
        assertEquals("table", grid.layout());
        grid.learn("1", 0, -96);
        assertEquals("confirmed", grid.layout());
        grid.learn("1", 51, 0);
        assertEquals("corrected", grid.layout());
        assertEquals("1", grid.plotAt(96, 0).orElseThrow());
        assertEquals(new PlotGrid.Cell(3, 2), grid.cell("1").orElseThrow());
        assertTrue(grid.cell("Beans").isEmpty());
        grid.learn("Beans", 192, 0);
        assertEquals("Beans", grid.plotAt(192, 0).orElseThrow());
    }
}
