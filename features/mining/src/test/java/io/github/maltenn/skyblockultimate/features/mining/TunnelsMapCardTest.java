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

class TunnelsMapCardTest {
    private final TunnelsMapModel model = TunnelsMapModel.PREVIEW;

    @Test void rowsAndLabels() {
        assertSame(Element.EMPTY, TunnelsMapCard.render(null, false));
        var compact = (Element.Box) TunnelsMapCard.render(model, false);
        var rows = ((Element.Flow) compact.child()).children();
        assertEquals(2, rows.size());
        assertTrue(rows.getFirst().toString().contains("Onyx"));
        assertTrue(((Element.Flow) rows.getLast()).horizontal());
        var open = (Element.Box) TunnelsMapCard.render(model, true);
        assertTrue(((Element.Flow) open.child()).children().size() <= Ui.MAX_ROWS);
        assertTrue(open.toString().contains("Walked"));
        assertTrue(open.toString().contains("squares"));
        assertTrue(open.toString().contains(" m "));
    }

    @Test void equalWidthsAndMergedRuns() {
        var layout = new ElementLayout(new FixedWidthMeasurer());
        var g = model.local();
        var grid = MapGrid.render(g.cols(), g.rows(), model.size(), g.colors()::get);
        assertEquals(20, grid.children().size());
        for (var line : grid.children()) assertEquals(96, layout.layout(line, Constraints.UNBOUNDED).width());
        assertEquals(1, ((Element.Flow) grid.children().getFirst()).children().size());
    }

    @Test void everyOpenLookKeepsOneWholeGrid() {
        var card = (Element.Box) TunnelsMapCard.render(model, true);
        var wrapped = ((Element.Flow) card.child()).children().get(1);
        var layout = new ElementLayout(new FixedWidthMeasurer(), Ui.MAX_ROWS);
        var compact = new ElementLayout(new FixedWidthMeasurer(), 2, false);
        assertEquals(1, count(compact.folded(card), wrapped));
        var closedLine = new ElementLayout(new FixedWidthMeasurer(), 1, false);
        assertEquals(0, count(closedLine.folded(card), wrapped));
        assertTrue(closedLine.folded(card).toString().contains("Onyx"));
        for (var look : CardLook.values()) {
            var open = MapLookProbe.open(look, layout.folded(card));
            assertEquals(1, count(open, wrapped), look.name());
            assertTrue(layout.layout(open, Constraints.UNBOUNDED).width() >= model.fitted().cols() * model.size());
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
}
