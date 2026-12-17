package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PlotCountsTest {
    private static final Set<String> PLOTS = PlotCounts.parse(" A, B , C, A");
    private static final Map<String, Integer> SEEN = Map.of("B", 1, "C", 2, "D", 4);

    @Test
    void totalAndRemainder() {
        assertEquals(List.of(new PlotCounts.Count("A", 5, true)), PlotCounts.resolve(Set.of("A"), 5, "", 0,
                SEEN, Set.of(), Map.of(), 0));
        var counts = PlotCounts.resolve(PLOTS, 5, "A", 2, SEEN, Set.of("B"), Map.of(), 0);
        assertEquals(List.of(new PlotCounts.Count("A", 2, true), new PlotCounts.Count("B", 1, true),
                new PlotCounts.Count("C", 2, true)), counts);
    }

    @Test
    void coverageAndMenuFreshness() {
        var cell = new PlotGrid.Cell(3, 2);
        assertFalse(cell.covered(new Vec3(96, 66, 0), 40)); // Even the centre is 68 blocks from corners.
        assertTrue(cell.covered(new Vec3(96, 66, 0), 68));
        var menu = Map.of("B", new PlotCounts.Reading(2, 0));
        var counts = PlotCounts.resolve(PLOTS, 7, "", 0, SEEN, Set.of(), menu, 59_999);
        assertEquals(new PlotCounts.Count("B", 2, true), counts.get(1));
        assertEquals(new PlotCounts.Count("C", 2, false), counts.getLast());
        assertFalse(PlotCounts.resolve(PLOTS, 7, "", 0, SEEN, Set.of(), menu, 60_000).get(1).exact());
    }

    @Test
    void inconsistentReadingsReserveOneAndNeverExceedTotal() {
        var counts = PlotCounts.resolve(PLOTS, 4, "A", 2, SEEN, Set.of(),
                Map.of("B", new PlotCounts.Reading(2, 0)), 1);
        assertEquals(new PlotCounts.Count("C", 1, false), counts.getLast());
        assertEquals(4, counts.stream().mapToInt(PlotCounts.Count::pests).sum());
        assertEquals(1, PlotCounts.resolve(PLOTS, 1, "", 0, SEEN, Set.of(), Map.of(), 0).size());
    }
}
