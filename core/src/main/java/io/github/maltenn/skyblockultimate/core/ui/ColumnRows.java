package io.github.maltenn.skyblockultimate.core.ui;

import io.github.maltenn.skyblockultimate.api.ui.Align;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Rows of facts in columns ({@link Element.Columns}). Every fact ends at the right edge of its column, and all rows of
 * a card share the widths, so a counting time moves nothing beside it but its own first digit. In less width the
 * columns first move together; then all rows fall back to one value with dots, and the narrow panel wraps it.
 */
final class ColumnRows {
    /** Between two columns, and before the first. */
    private static final float GAP = 9;
    /** The least that still reads as two columns. */
    private static final float MIN_GAP = 5;

    private ColumnRows() {
    }

    /** What the rows of one card need: the widest label, and the widest fact of each column from the right. */
    record Grid(float label, float[] widths) {
        /** The grid of all rows among {@code rows} and the groups in them, or null when there are none. */
        static Grid of(TextMeasurer measurer, ElementLayout layout, List<Element> rows) {
            if (!any(rows)) return null;
            float[] widths = new float[Element.Columns.MOST];
            float[] label = {0};
            measure(measurer, layout, rows, widths, label);
            return new Grid(label[0], widths);
        }

        private static boolean any(List<Element> rows) {
            for (int i = 0; i < rows.size(); i++) {
                Element row = rows.get(i);
                if (row instanceof Element.Columns
                        || row instanceof Element.Flow flow && !flow.horizontal() && any(flow.children())) return true;
            }
            return false;
        }

        private static void measure(TextMeasurer measurer, ElementLayout layout, List<Element> rows, float[] widths, float[] label) {
            for (Element element : rows) {
                if (element instanceof Element.Columns row) {
                    int n = row.cells().size();
                    for (int i = 0; i < n; i++) {
                        int fromRight = n - 1 - i;
                        widths[fromRight] = Math.max(widths[fromRight], NarrowRows.width(measurer, row.cells().get(i)));
                    }
                    label[0] = Math.max(label[0], layout.layout(row.label(), Constraints.UNBOUNDED).width());
                } else if (element instanceof Element.Flow flow && !flow.horizontal()) {
                    measure(measurer, layout, flow.children(), widths, label);
                }
            }
        }

        private float width(float gap) {
            float width = label + gap * filled();
            for (float w : widths) width += w;
            return width;
        }

        /** Columns with anything in them: one that is empty in every row takes no space. */
        private int filled() {
            int filled = 0;
            for (float w : widths) if (w > 0) filled++;
            return filled;
        }

        /** The space before each column in this width, or 0 when they do not fit. */
        private float gap(float max) {
            float spare = max - width(0) + NarrowRows.SLACK;
            int gaps = Math.max(1, filled());
            return spare >= GAP * gaps ? GAP : spare >= MIN_GAP * gaps ? spare / gaps : 0;
        }
    }

    static LayoutNode layout(ElementLayout layout, TextMeasurer measurer, Element.Columns row, Grid grid, Constraints c) {
        float gap = grid.gap(c.maxWidth());
        if (gap == 0) {
            LayoutNode joined = layout.layout(joined(row), c);
            return new LayoutNode(row, joined.width(), joined.height(), List.of(joined), LayoutNode.ORIGIN, LayoutNode.ORIGIN);
        }
        float width = c.clampWidth(grid.width(gap));
        int n = row.cells().size();
        List<LayoutNode> nodes = new ArrayList<>(n + 1);
        float[] xs = new float[n + 1];
        float[] ys = new float[n + 1];
        nodes.add(layout.layout(row.label(), Constraints.UNBOUNDED));
        float right = width;
        for (int i = 0; i < n; i++) nodes.add(layout.layout(row.cells().get(i), Constraints.UNBOUNDED));
        for (int i = n; i > 0; i--) {
            xs[i] = right - nodes.get(i).width();
            if (grid.widths[n - i] > 0) right -= grid.widths[n - i] + gap;
        }
        float height = 0;
        for (LayoutNode node : nodes) height = Math.max(height, node.height());
        height = c.clampHeight(height);
        for (int i = 0; i <= n; i++) ys[i] = (height - nodes.get(i).height()) / 2;
        return new LayoutNode(row, width, height, nodes, xs, ys);
    }

    /** The row as any other: the label, and its facts with dots between them. */
    private static Element joined(Element.Columns row) {
        List<Span> facts = new ArrayList<>();
        for (Element.Text cell : row.cells()) {
            if (cell.spans().stream().allMatch(span -> span.text().isBlank())) continue;
            if (!facts.isEmpty()) facts.add(Span.of(" \u00b7 ", ThemeTokens.HUD_LABEL));
            facts.addAll(cell.spans());
        }
        Element.Text style = row.cells().getFirst();
        Element label = row.label() instanceof Element.Empty ? new Element.Spacer(0, 0) : row.label();
        return new Element.Flow(true, Arrays.asList(label, new Element.Flex(new Element.Spacer(Ui.LABEL_GAP, 0), 1),
                new Element.Text(facts, style.color(), style.shadow(), style.scale())), 0, Align.CENTER);
    }
}
