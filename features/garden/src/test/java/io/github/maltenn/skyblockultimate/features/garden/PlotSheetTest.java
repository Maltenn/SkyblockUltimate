package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.garden.PlotCostTable.Group.*;
import static io.github.maltenn.skyblockultimate.features.garden.PlotSheet.Status.*;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class PlotSheetTest {
    static PlotSheet capture() {
        return PlotSheet.read(new Menu("unknown", "Configure Plots", Optional.empty(), 54,
                PlotBookTest.capture().items())).orElseThrow();
    }

    @Test void recorded() {
        var sheet = capture();
        assertEquals(24, sheet.entries().size());
        assertEquals(5, sheet.locked().size());
        for (String n : List.of("21", "22", "23", "24", "17")) {
            var plot = sheet.entries().get(n);
            assertEquals(LOCKED_COMPOST, plot.status());
            assertTrue(plot.levelMet());
            assertEquals(n.equals("17") ? 5 : 7, plot.level().orElseThrow());
            assertEquals(PlotSheet.Cost.of("Compost Bundle", n.equals("17") ? 7 : 8), plot.cost().orElseThrow());
        }
        assertEquals(GREENHOUSE, sheet.entries().get("1").status());
        assertEquals("CLEARED", sheet.entries().get("5").name());
        assertEquals(OPEN, sheet.entries().get("18").status());
        assertEquals(4, sheet.owned(A));
        assertEquals(4, sheet.owned(B));
        assertEquals(11, sheet.owned(C));
        assertEquals(0, sheet.owned(D));
        assertTrue(sheet.mismatches().isEmpty());
    }

    private PlotSheet one(String... lines) {
        var item = new MenuItem(2, "oak_button", Optional.empty(), 1, "Plot - Test", List.of(lines));
        return PlotSheet.read(new Menu("unknown", "Configure Plots", Optional.empty(), 54, List.of(item))).orElseThrow();
    }

    @Test void uncertainLore() {
        assertTrue(PlotSheet.read(new Menu("unknown", "Desk", Optional.empty(), 54, List.of())).isEmpty());
        var unmet = one("✖ Garden Level VII", "Cost:", "Compost x64", "You need more Compost to unlock this!");
        var entry = unmet.locked().getFirst();
        assertEquals(LOCKED_LEVEL, entry.status());
        assertEquals(7, entry.level().orElseThrow());
        assertEquals(64, entry.cost().orElseThrow().compost().orElseThrow());
        assertEquals(List.of(entry), unmet.mismatches());
        assertEquals(READY, one("✔ Garden Level 7", "Cost:", "Compost Bundle x8").locked().getFirst().status());
        assertEquals(READY, one("Cost:", "Compost x2", "Click to unlock!").locked().getFirst().status());
        var unknown = one("Cost:", "Magic Beans x1,234").locked().getFirst();
        assertEquals(LOCKED, unknown.status());
        assertEquals("Magic Beans", unknown.cost().orElseThrow().item());
        assertEquals(1234, unknown.cost().orElseThrow().amount());
        assertTrue(unknown.cost().orElseThrow().compost().isEmpty());
        for (String junk : List.of("", "Compost x99999999999999999999", "Cost:", "Compost x0")) {
            assertTrue(one("✔ Garden Level 9999999999999", "Cost:", junk).locked().getFirst().cost().isEmpty());
        }
    }
}
