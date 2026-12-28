package io.github.maltenn.skyblockultimate.core.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Facts in columns, and the one number of a card (round 17). */
class ColumnRowsTest {
    private final ElementLayout layout = new ElementLayout(new FixedWidthMeasurer());

    private static final Element ENTRY = Ui.columns("Boss entry", Ui.value("7.2s"), Ui.key("−3.10s", Tone.SUCCESS));
    private static final Element OPEN = Ui.columns("Blood open", Ui.value("1m 24.5s"), Ui.value("−0.50s", Tone.SUCCESS));
    private static final Element ONE = Ui.columns("Next", Ui.value("best 83s"));

    /** The right edges of every row of columns, the last column first. */
    private static List<List<Float>> edges(LayoutNode node, float x) {
        List<List<Float>> out = new ArrayList<>();
        for (int i = 0; i < node.children().size(); i++) {
            LayoutNode child = node.children().get(i);
            float at = x + node.childX()[i];
            if (child.element() instanceof Element.Columns && child.children().size() > 1) {
                List<Float> row = new ArrayList<>();
                for (int c = child.children().size() - 1; c > 0; c--) {
                    row.add(at + child.childX()[c] + child.children().get(c).width());
                }
                out.add(row);
            }
            out.addAll(edges(child, at));
        }
        return out;
    }

    private static boolean overlaps(LayoutNode node) {
        if (node.element() instanceof Element.Columns) {
            for (int i = 1; i < node.children().size(); i++) {
                if (node.childX()[i] + 0.01f < node.childX()[i - 1] + node.children().get(i - 1).width()) return true;
            }
        }
        return node.children().stream().anyMatch(ColumnRowsTest::overlaps);
    }

    @Test
    void columnsLineUpOverTheWholeCard() {
        Element card = Ui.card(Ui.header("Splits"), List.of(Ui.columnNames("time", "to best"), ENTRY,
                Element.column(Ui.ROW_GAP, List.of(OPEN, ONE))));
        LayoutNode node = layout.layout(card, Constraints.UNBOUNDED);
        var edges = edges(node, 0);
        assertEquals(4, edges.size(), "the names and three rows, one group of them nested");
        for (var row : edges) {
            assertEquals(edges.getFirst().getFirst(), row.getFirst(), 0.01f);
            if (row.size() > 1) assertEquals(edges.getFirst().get(1), row.get(1), 0.01f);
        }
        assertFalse(overlaps(node));
    }

    @Test
    void columnsMoveTogetherThenFallBack() {
        Element card = Ui.card(ENTRY, OPEN);
        float wide = layout.layout(card, Constraints.UNBOUNDED).width();
        LayoutNode closer = layout.layout(card, Constraints.loose(wide - 6, 1000));
        assertEquals(2, edges(closer, 0).size());
        assertFalse(overlaps(closer));
        LayoutNode narrow = layout.forNarrowPanels().layout(card, Constraints.loose(wide - 40, 1000));
        assertEquals(List.of(), edges(narrow, 0), "no room for columns: every row is a sentence again");
        assertTrue(narrow.width() <= wide - 40 + 0.01f);
        String text = ElementText.of(card);
        assertTrue(text.contains("Boss entry") && text.contains("−3.10s"), text);
    }

    @Test
    void anEmptyColumnTakesNoRoom() {
        Element with = Ui.card(Ui.columns("Coal", Ui.value("12"), Ui.value("")), Ui.columns("Iron", Ui.value("3"), Ui.value("")));
        Element without = Ui.card(Ui.columns("Coal", Ui.value("12")), Ui.columns("Iron", Ui.value("3")));
        assertEquals(layout.layout(without, Constraints.UNBOUNDED).width(), layout.layout(with, Constraints.UNBOUNDED).width());
    }

    @Test
    void aClosedCardNamesColumnsOnlyOverSeveralRows() {
        var closed = new ElementLayout(new FixedWidthMeasurer(), 2, false);
        Element names = Ui.columnNames("time", "to best");
        assertEquals(3, edges(closed.layout(Ui.card(names, ENTRY, OPEN, ONE), Constraints.UNBOUNDED), 0).size(),
                "the names are no line of their own");
        assertEquals(1, edges(closed.layout(Ui.card(Ui.header("Splits"), List.of(names, ENTRY, OPEN)),
                Constraints.UNBOUNDED), 0).size(), "nothing to explain over one row");
    }

    private static List<ColorRef> colors(Element e) {
        return switch (e) {
            case Element.Text t -> t.spans().stream().map(Span::color).toList();
            case Element.Box b -> colors(b.child());
            case Element.Flex f -> colors(f.child());
            case Element.Flow f -> f.children().stream().flatMap(c -> colors(c).stream()).toList();
            case Element.Columns c -> c.cells().stream().flatMap(cell -> colors(cell).stream()).toList();
            default -> List.of();
        };
    }

    private static long keys(Element e) {
        return colors(e).stream().filter(ThemeTokens.KEY_VALUE::equals).count();
    }

    @Test
    void theNumberInTheTitleIsTheKeyUnlessARowHasIt() {
        assertEquals(1, keys(Ui.card(Ui.header("Wood", Ui.value("1.2k logs/h")), List.of(Ui.row("Oak", "12")))));
        assertEquals(0, keys(Ui.card(Ui.header("Wood", Ui.value("Paused")), List.of(Ui.row("Oak", "12")))), "a word");
        assertEquals(0, keys(Ui.card(Ui.header("Team", Ui.value("3/4 alive", Tone.DANGER)), List.of())), "its state wins");
        Element marked = Ui.card(Ui.header("Loot", Ui.value("12 chests")), List.of(Ui.keyRow("Profit", "1.2M")));
        assertEquals(1, keys(marked));
        assertTrue(colors(marked).contains(ThemeTokens.TEXT));
    }

    @Test
    void onlyAStateColoursAValue() {
        for (Tone quiet : List.of(Tone.ACCENT, Tone.INFO, Tone.NEUTRAL)) {
            assertEquals(Ui.row("Oak", "12"), Ui.row("Oak", "12", quiet));
            assertEquals(Ui.value("12"), Ui.value("12", quiet));
        }
        assertTrue(colors(Ui.row("Oak", "12", Tone.WARNING)).contains(Tone.WARNING.color()));
        assertTrue(colors(Ui.key("12", Tone.SUCCESS)).contains(Tone.SUCCESS.color()));
        assertEquals(1, keys(Ui.key("12", Tone.ACCENT)));
    }
}
