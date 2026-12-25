package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class DeskPestReadTest {
    private static final Menu RECORDED = menu("Configure Plots", PlotBookTest.capture().items());

    private static Menu menu(String title, List<MenuItem> items) {
        return new Menu(Menu.UNKNOWN, title, Optional.empty(), 54, items);
    }

    @Test void recordedPlotsMatchByNumber() {
        var read = DeskPestRead.read(RECORDED, Set.of("3", "5", "6", "7", "13", "15", "16")).orElseThrow();
        assertEquals(8, read.total());
        assertEquals(List.of(12, 23, 14, 30, 3, 11, 15),
                read.infested().stream().map(DeskPestRead.Plot::slot).toList());
        var top = read.top().orElseThrow();
        assertEquals(new DeskPestRead.Plot(12, "5", "CLEARED", 2, false), top);
        assertEquals("5 · CLEARED", DeskPestRead.label(top));
        assertEquals("3", DeskPestRead.label(read.infested().get(1)));
        assertTrue(read.tabOnly().isEmpty());
        assertFalse(read.mismatch());
    }

    @Test void compareBothDirectionsOnlyWhenTabKnown() {
        var extra = DeskPestRead.read(RECORDED, Set.of("3", "5", "6", "7", "9", "13", "15", "16")).orElseThrow();
        assertEquals(List.of(new DeskPestRead.Plot(4, "9", "9", 0, false)), extra.tabOnly());
        assertTrue(extra.mismatch());
        assertTrue(DeskPestRead.read(RECORDED, Set.of("3", "5", "6", "7", "15", "16")).orElseThrow().mismatch());
        assertFalse(DeskPestRead.read(RECORDED, Set.of()).orElseThrow().mismatch());
    }

    @Test void requiresPlotIconsAndTitle() {
        assertTrue(DeskPestRead.read(menu("Configure Plots", List.of()), Set.of()).isEmpty());
        assertTrue(DeskPestRead.read(menu("Desk", RECORDED.items()), Set.of()).isEmpty());
    }

    @Test void firstLoreMatchAndSpacing() {
        var menu = menu("Configure Plots", List.of(
                new MenuItem(12, "grass_block", Optional.empty(), 1, "Plot - 5",
                        List.of(" This plot has 5  Pests! ", "This plot has 2 Pests!")),
                new MenuItem(23, "grass_block", Optional.empty(), 1, "Plot - 3", List.of("This plot has 1 Pest!"))));
        var read = DeskPestRead.read(menu, Set.of()).orElseThrow();
        assertEquals(5, read.top().orElseThrow().pests());
        assertEquals(6, read.total());
    }
}
