package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.core.hud.CardLook;
import io.github.maltenn.skyblockultimate.core.hud.MapLookProbe;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import java.util.List;

class HollowsMapCardTest {
    private final HollowsMapModel model = HollowsMapModel.PREVIEW;

    @Test void rowsAndLabels() {
        assertSame(Element.EMPTY, HollowsMapCard.render(null, false));
        var compact = (Element.Box) HollowsMapCard.render(model, false);
        var rows = ((Element.Flow) compact.child()).children();
        assertEquals(2, rows.size());
        assertTrue(rows.getFirst().toString().contains("Amber"));
        assertTrue(((Element.Flow) rows.getLast()).horizontal());
        var open = (Element.Box) HollowsMapCard.render(model, true);
        assertTrue(((Element.Flow) open.child()).children().size() <= Ui.MAX_ROWS);
        assertTrue(open.toString().contains("Search Goblin Holdout"));
        assertTrue(open.toString().contains("Fairy Grotto") && open.toString().contains("about "));
        var empty = new HollowsMapModel(model.zones(), model.walked(), List.of(), -1, 99, "↑",
                HollowsZone.JUNGLE, false, "", 3, null, "", true, HollowsMapModel.NORTH_UP);
        assertFalse(HollowsMapCard.render(empty, true).toString().contains("Search"));
    }

    @Test void equalWidthsAndMergedRuns() {
        var layout = new ElementLayout(new FixedWidthMeasurer());
        var grid = HollowsMapCard.grid(new HollowsMapModel(model.zones(), model.walked(), model.pins(), model.compass(), model.player(),
                model.heading(), model.here(), false, "", 3, model.search(), model.missing(), true, HollowsMapModel.NORTH_UP));
        assertEquals(32, grid.children().size());
        var node = layout.layout(grid, Constraints.UNBOUNDED);
        assertEquals(96, node.width());
        assertEquals(96, node.height());
        for (var line : grid.children()) assertEquals(96, layout.layout(line, Constraints.UNBOUNDED).width());
        var first = (Element.Flow) grid.children().getFirst();
        assertEquals(2, first.children().size());
        assertEquals(48, ((Element.Bar) first.children().getFirst()).width());
    }

    @Test void everyOpenLookKeepsOneWholeGrid() {
        var card = (Element.Box) HollowsMapCard.render(model, true);
        var wrapped = ((Element.Flow) card.child()).children().get(1);
        var layout = new ElementLayout(new FixedWidthMeasurer(), Ui.MAX_ROWS);
        var compact = new ElementLayout(new FixedWidthMeasurer(), 2, false);
        assertEquals(1, count(compact.folded(card), wrapped));
        var closedLine = new ElementLayout(new FixedWidthMeasurer(), 1, false);
        assertEquals(0, count(closedLine.folded(card), wrapped));
        assertTrue(closedLine.folded(card).toString().contains("Amber"));
        for (var look : CardLook.values()) {
            var open = MapLookProbe.open(look, layout.folded(card));
            assertEquals(1, count(open, wrapped), look.name());
            assertTrue(layout.layout(open, Constraints.UNBOUNDED).width() >= 96);
        }
    }

    private int count(Element e, Element wrapped) {
        if (wrapped.equals(e)) return 1;
        return switch (e) {
            case Element.Flow f -> f.children().stream().mapToInt(c -> count(c, wrapped)).sum();
            case Element.Stack s -> s.children().stream().mapToInt(c -> count(c, wrapped)).sum();
            case Element.Box b -> count(b.child(), wrapped);
            case Element.Flex f -> count(f.child(), wrapped);
            default -> 0;
        };
    }

    @Test void theCavesKeepTheMapsSizeAtEverySetting() {
        var layout = new ElementLayout(new FixedWidthMeasurer());
        for (int size = 2; size <= 5; size++) {
            var grid = HollowsMapCard.grid(new HollowsMapModel(model.zones(), model.walked(), model.pins(), -1, model.player(), "", model.here(),
                    false, "", size, null, "", true, HollowsMapModel.NORTH_UP, model.terrain()));
            var node = layout.layout(grid, Constraints.UNBOUNDED);
            assertEquals(32 * size, node.width());
            assertEquals(32 * size, node.height());
            for (var line : grid.children()) assertEquals(32 * size, layout.layout(line, Constraints.UNBOUNDED).width());
        }
    }
}
